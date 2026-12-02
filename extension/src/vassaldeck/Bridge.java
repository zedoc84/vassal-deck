package vassaldeck;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * Liaison avec le plugin Stream Deck « Vassal Deck » (qui écoute sur 127.0.0.1:3016 par défaut).
 * Même protocole que VTT Deck (protocole 2) — défi / réponse HMAC-SHA-256 dans les deux sens, le code ne circule jamais :
 *   plugin → { type: "challenge", nonce }
 *   Vassal → { type: "hello", auth: HMAC(code, "client:" + nonce), cnonce, vassal: {…} }
 *   plugin → { type: "hello", proof: HMAC(code, "server:" + cnonce), keys, devices, language }   (ou « authFailed »)
 * Tant que le plugin n'a pas prouvé qu'il connaît le code, ses messages sont ignorés.
 * Uniquement java.base (Ws.java, javax.crypto) : rien à embarquer, aucun module Java optionnel.
 */
final class Bridge implements Ws.Listener {
  static final int PROTOCOL = 2;
  private static final long AUTH_WAIT_MS = 5000;

  enum Status { OFF, CONNECTING, NO_PLUGIN, NO_CODE, BAD_CODE, BAD_PROOF, REPLACED, READY }

  interface Handler {
    /** Appelé hors du fil Swing : à l'implémentation de repasser sur le fil Swing */
    void onReady(Map<String, Object> hello);

    void onMessage(Map<String, Object> msg);

    void onStatus(Status s);

    Map<String, Object> describeClient();
  }

  private final Handler handler;
  private final ScheduledExecutorService timer = Executors.newSingleThreadScheduledExecutor(r -> {
    final Thread t = new Thread(r, "VassalDeck-bridge");
    t.setDaemon(true);
    return t;
  });
  private final SecureRandom random = new SecureRandom();

  private volatile String code = "";
  private volatile int port = 3016;
  private volatile Ws ws;
  private volatile Status status = Status.OFF;
  private volatile boolean stopped = true;
  private int retry;
  private ScheduledFuture<?> pending;
  private ScheduledFuture<?> authTimer;
  /** « wait » (défi attendu) → « verify » (preuve du plugin attendue) → « ready » */
  private String phase = "wait";
  private String cnonce;
  /** défi reçu avant la fin de Ws.connect() (connexion locale très rapide) */
  private Map<String, Object> earlyChallenge;
  private Ws earlyFrom;

  Bridge(Handler handler) {
    this.handler = handler;
  }

  Status status() {
    return status;
  }

  int port() {
    return port;
  }

  static String normalizeCode(String c) {
    return c == null ? "" : c.toUpperCase().replaceAll("[^A-Z0-9]", "");
  }

  synchronized void configure(String code, int port) {
    this.code = normalizeCode(code);
    this.port = port > 1023 && port < 65536 ? port : 3016;
  }

  synchronized void start() {
    stopped = false;
    retry = 0;
    cancelTimers();
    final Ws old = ws;
    ws = null;
    if (old != null) old.close();
    timer.execute(this::open);
  }

  synchronized void stop() {
    stopped = true;
    cancelTimers();
    final Ws old = ws;
    ws = null;
    if (old != null) old.close();
    setStatus(Status.OFF);
  }

  /** Envoie un message (seulement une fois appairé) */
  boolean send(Map<String, Object> msg) {
    final Ws w = ws;
    if (status != Status.READY || w == null) return false;
    w.sendText(Json.write(msg));
    return true;
  }

  /* ------------------------------------------------------------------ */
  private void setStatus(Status s) {
    if (status == s) return;
    status = s;
    try {
      handler.onStatus(s);
    }
    catch (Throwable t) {
      // l'affichage de l'état ne doit jamais casser la liaison
    }
  }

  private void cancelTimers() {
    if (pending != null) pending.cancel(false);
    if (authTimer != null) authTimer.cancel(false);
    pending = null;
    authTimer = null;
  }

  /** Une tentative de connexion (sur le fil « bridge », jamais sur le fil Swing) */
  private void open() {
    synchronized (this) {
      if (stopped || ws != null) return;
      phase = "wait";
      cnonce = null;
      earlyChallenge = null;
    }
    if (status != Status.NO_CODE && status != Status.BAD_CODE && status != Status.BAD_PROOF) setStatus(Status.CONNECTING);
    final Ws socket;
    try {
      socket = Ws.connect("127.0.0.1", port, 3000, this);
    }
    catch (Exception e) {
      if (status == Status.CONNECTING || status == Status.READY) setStatus(Status.NO_PLUGIN);
      schedule();
      return;
    }
    final Map<String, Object> early;
    synchronized (this) {
      if (stopped) {
        socket.close();
        return;
      }
      ws = socket;
      early = earlyFrom == socket ? earlyChallenge : null;
      earlyChallenge = null;
      earlyFrom = null;
      // pas d'appairage dans les 5 s : ce n'est pas un plugin Vassal Deck (ou il est occupé) → on réessaiera
      authTimer = timer.schedule(() -> {
        if (ws == socket && !"ready".equals(phase)) socket.abort();
      }, AUTH_WAIT_MS, TimeUnit.MILLISECONDS);
    }
    if (early != null) handle(socket, early);
  }

  private synchronized void schedule() {
    if (stopped) return;
    if (pending != null) pending.cancel(false);
    // code manquant ou refusé : on réessaie lentement (l'utilisateur peut corriger le code entre-temps)
    final boolean waitingForUser = status == Status.NO_CODE || status == Status.BAD_CODE || status == Status.BAD_PROOF;
    final long delay = waitingForUser ? 15000 : Math.min(30000, 2000L * (1L << Math.min(retry, 4)));
    retry++;
    pending = timer.schedule(this::open, delay, TimeUnit.MILLISECONDS);
  }

  /* ------------------------------------------------------------------ */
  /*  Ws.Listener (fil de lecture de la connexion)                       */
  /* ------------------------------------------------------------------ */
  @Override
  public void onText(Ws socket, String text) {
    final Map<String, Object> msg;
    try {
      msg = Json.map(Json.parse(text));
    }
    catch (RuntimeException e) {
      return;
    }
    synchronized (this) {
      if (ws == null && "challenge".equals(Json.str(msg, "type", ""))) {
        earlyChallenge = msg;
        earlyFrom = socket;
        return;
      }
    }
    handle(socket, msg);
  }

  @Override
  public void onClose(Ws socket) {
    synchronized (this) {
      if (socket != ws) return;
      ws = null;
    }
    if (status == Status.READY || status == Status.CONNECTING) setStatus(Status.NO_PLUGIN);
    schedule();
  }

  private void handle(Ws socket, Map<String, Object> msg) {
    final String type = Json.str(msg, "type", "");
    final String ph;
    synchronized (this) {
      if (socket != ws) return;
      ph = phase;
    }
    if ("wait".equals(ph)) {
      if ("challenge".equals(type)) {
        if (code.length() != 10) {
          setStatus(Status.NO_CODE);
          socket.abort();
          return;
        }
        final String nonce = Json.str(msg, "nonce", "");
        final byte[] b = new byte[16];
        random.nextBytes(b);
        final String cn = hex(b);
        synchronized (this) {
          cnonce = cn;
          phase = "verify";
        }
        final Map<String, Object> hello = Json.obj("type", "hello", "protocol", PROTOCOL, "auth", hmac("client:" + nonce), "cnonce", cn);
        hello.put("vassal", handler.describeClient());
        socket.sendText(Json.write(hello));
      }
      return;
    }
    if ("verify".equals(ph)) {
      if ("authFailed".equals(type)) {
        final String reason = Json.str(msg, "reason", "");
        if ("badCode".equals(reason)) setStatus(Status.BAD_CODE);
        else if ("noCode".equals(reason)) setStatus(Status.NO_CODE);
        socket.abort();
        return;
      }
      if ("hello".equals(type)) {
        if (!sameString(Json.str(msg, "proof", ""), hmac("server:" + cnonce))) {
          setStatus(Status.BAD_PROOF);
          socket.abort();
          return;
        }
        synchronized (this) {
          phase = "ready";
          retry = 0;
          if (authTimer != null) authTimer.cancel(false);
        }
        setStatus(Status.READY);
        handler.onReady(msg);
      }
      return;
    }
    // appairé
    switch (type) {
      case "replaced":
        synchronized (this) {
          stopped = true;
          cancelTimers();
        }
        setStatus(Status.REPLACED);
        socket.close();
        break;
      case "authFailed":
        setStatus(Status.BAD_CODE);
        socket.abort();
        break;
      case "hello":
        handler.onReady(msg);
        break;
      default:
        handler.onMessage(msg);
    }
  }

  /* ------------------------------------------------------------------ */
  /*  HMAC                                                               */
  /* ------------------------------------------------------------------ */
  private String hmac(String message) {
    try {
      final Mac mac = Mac.getInstance("HmacSHA256");
      mac.init(new SecretKeySpec(code.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
      return hex(mac.doFinal(message.getBytes(StandardCharsets.UTF_8)));
    }
    catch (Exception e) {
      throw new IllegalStateException(e);
    }
  }

  private static boolean sameString(String a, String b) {
    return MessageDigest.isEqual(a.getBytes(StandardCharsets.UTF_8), b.getBytes(StandardCharsets.UTF_8));
  }

  private static String hex(byte[] b) {
    final StringBuilder s = new StringBuilder();
    for (final byte x : b) s.append(String.format("%02x", x));
    return s.toString();
  }
}
