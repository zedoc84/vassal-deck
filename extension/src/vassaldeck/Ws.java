package vassaldeck;

import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.Locale;

/**
 * Client WebSocket minimal (RFC 6455), uniquement avec java.base.
 *
 * Pourquoi pas java.net.http ? Sous macOS et Windows, Vassal embarque un Java réduit (jlink) qui ne contient
 * que les modules dont ses bibliothèques ont besoin ; java.net.http n'y est aujourd'hui que par hasard (jsoup).
 * Avec java.base seul, l'extension ne dépend d'aucun module optionnel.
 *
 * Pas d'en-tête Origin : le plugin refuse toute connexion qui en porte un (les pages web en envoient toujours).
 */
final class Ws {
  interface Listener {
    void onText(Ws ws, String text);

    void onClose(Ws ws);
  }

  private static final String GUID = "258EAFA5-E914-47DA-95CA-C5AB0DC85B11";
  private static final int MAX_MESSAGE = 8 * 1024 * 1024;
  private static final SecureRandom RANDOM = new SecureRandom();

  private final Socket socket;
  private final InputStream in;
  private final OutputStream out;
  private final Listener listener;
  private volatile boolean closed;

  private Ws(Socket socket, Listener listener) throws IOException {
    this.socket = socket;
    this.in = new BufferedInputStream(socket.getInputStream());
    this.out = socket.getOutputStream();
    this.listener = listener;
  }

  /** Ouvre la connexion et fait la poignée de main ; bloquant (à appeler hors du fil Swing) */
  static Ws connect(String host, int port, int timeoutMs, Listener listener) throws IOException {
    final Socket s = new Socket();
    s.setTcpNoDelay(true);
    s.connect(new InetSocketAddress(host, port), timeoutMs);
    s.setSoTimeout(timeoutMs);
    final Ws ws = new Ws(s, listener);
    try {
      ws.handshake(host, port);
    }
    catch (IOException e) {
      ws.closeSocket();
      throw e;
    }
    s.setSoTimeout(0);
    final Thread t = new Thread(ws::readLoop, "VassalDeck-ws");
    t.setDaemon(true);
    t.start();
    return ws;
  }

  private void handshake(String host, int port) throws IOException {
    final byte[] nonce = new byte[16];
    RANDOM.nextBytes(nonce);
    final String key = Base64.getEncoder().encodeToString(nonce);
    final String req = "GET / HTTP/1.1\r\n"
      + "Host: " + host + ":" + port + "\r\n"
      + "Upgrade: websocket\r\n"
      + "Connection: Upgrade\r\n"
      + "Sec-WebSocket-Key: " + key + "\r\n"
      + "Sec-WebSocket-Version: 13\r\n"
      + "User-Agent: VassalDeck/" + VassalDeck.VERSION + "\r\n\r\n";
    out.write(req.getBytes(StandardCharsets.US_ASCII));
    out.flush();
    // en-têtes de la réponse, jusqu'à la ligne vide
    final ByteArrayOutputStream head = new ByteArrayOutputStream();
    int matched = 0;
    while (matched < 4) {
      final int b = in.read();
      if (b < 0) throw new EOFException("connexion fermée pendant la poignée de main");
      head.write(b);
      matched = (b == (matched % 2 == 0 ? '\r' : '\n')) ? matched + 1 : (b == '\r' ? 1 : 0);
      if (head.size() > 16384) throw new IOException("réponse trop longue");
    }
    final String[] lines = head.toString(StandardCharsets.ISO_8859_1).split("\r\n");
    if (lines.length == 0 || !lines[0].matches("HTTP/1\\.[01] 101.*")) throw new IOException("pas de WebSocket : " + (lines.length > 0 ? lines[0] : "?"));
    String accept = null;
    for (final String l : lines) {
      final int c = l.indexOf(':');
      if (c > 0 && l.substring(0, c).trim().toLowerCase(Locale.ROOT).equals("sec-websocket-accept")) accept = l.substring(c + 1).trim();
    }
    final String expected;
    try {
      expected = Base64.getEncoder().encodeToString(MessageDigest.getInstance("SHA-1").digest((key + GUID).getBytes(StandardCharsets.US_ASCII)));
    }
    catch (Exception e) {
      throw new IOException(e);
    }
    if (!expected.equals(accept)) throw new IOException("Sec-WebSocket-Accept invalide");
  }

  /* ------------------------------------------------------------------ */
  /*  Envoi                                                              */
  /* ------------------------------------------------------------------ */
  void sendText(String text) {
    send(0x1, text.getBytes(StandardCharsets.UTF_8));
  }

  /** Trame masquée (obligatoire du client vers le serveur) */
  private synchronized void send(int opcode, byte[] payload) {
    if (closed) return;
    try {
      final int n = payload.length;
      final ByteArrayOutputStream f = new ByteArrayOutputStream(n + 14);
      f.write(0x80 | opcode);
      if (n < 126) f.write(0x80 | n);
      else if (n < 65536) {
        f.write(0x80 | 126);
        f.write(n >>> 8);
        f.write(n);
      }
      else {
        f.write(0x80 | 127);
        for (int k = 7; k >= 0; k--) f.write((int) ((long) n >>> (8 * k)));
      }
      final byte[] mask = new byte[4];
      RANDOM.nextBytes(mask);
      f.write(mask);
      final byte[] masked = new byte[n];
      for (int k = 0; k < n; k++) masked[k] = (byte) (payload[k] ^ mask[k & 3]);
      f.write(masked);
      out.write(f.toByteArray());
      out.flush();
    }
    catch (IOException e) {
      abort();
    }
  }

  /* ------------------------------------------------------------------ */
  /*  Réception                                                          */
  /* ------------------------------------------------------------------ */
  private void readLoop() {
    final ByteArrayOutputStream message = new ByteArrayOutputStream();
    try {
      while (!closed) {
        final int b0 = in.read();
        final int b1 = in.read();
        if (b0 < 0 || b1 < 0) break;
        final boolean fin = (b0 & 0x80) != 0;
        final int opcode = b0 & 0x0f;
        final boolean masked = (b1 & 0x80) != 0;
        long len = b1 & 0x7f;
        if (len == 126) len = (readByte() << 8) | readByte();
        else if (len == 127) {
          len = 0;
          for (int k = 0; k < 8; k++) len = (len << 8) | readByte();
        }
        if (len < 0 || len > MAX_MESSAGE || message.size() + len > MAX_MESSAGE) break;
        final byte[] mask = masked ? readFully(4) : null;
        final byte[] payload = readFully((int) len);
        if (mask != null) for (int k = 0; k < payload.length; k++) payload[k] ^= mask[k & 3];
        switch (opcode) {
          case 0x0: // suite d'un message fragmenté
          case 0x1: // texte
          case 0x2: // binaire (ignoré à la fin)
            message.write(payload);
            if (fin) {
              final byte[] all = message.toByteArray();
              message.reset();
              if (opcode != 0x2) listener.onText(this, new String(all, StandardCharsets.UTF_8));
            }
            break;
          case 0x8: // fermeture : on répond puis on coupe
            send(0x8, payload.length >= 2 ? new byte[] { payload[0], payload[1] } : new byte[0]);
            closed = true;
            break;
          case 0x9: // ping → pong
            send(0xA, payload);
            break;
          default: // pong et autres : ignorés
            break;
        }
      }
    }
    catch (IOException | RuntimeException e) {
      // connexion perdue
    }
    abort();
  }

  private long readByte() throws IOException {
    final int b = in.read();
    if (b < 0) throw new EOFException();
    return b;
  }

  private byte[] readFully(int n) throws IOException {
    final byte[] buf = new byte[n];
    int off = 0;
    while (off < n) {
      final int r = in.read(buf, off, n - off);
      if (r < 0) throw new EOFException();
      off += r;
    }
    return buf;
  }

  /* ------------------------------------------------------------------ */
  /*  Fermeture                                                          */
  /* ------------------------------------------------------------------ */
  /** Fermeture propre (trame de fermeture puis coupure) */
  void close() {
    if (closed) return;
    send(0x8, new byte[] { 0x03, (byte) 0xe8 }); // 1000
    abort();
  }

  /** Coupure immédiate ; prévient l'écouteur une seule fois */
  void abort() {
    final boolean first;
    synchronized (this) {
      first = !closedNotified;
      closedNotified = true;
      closed = true;
    }
    closeSocket();
    if (first) {
      try {
        listener.onClose(this);
      }
      catch (RuntimeException e) {
        // l'écouteur ne doit pas casser la fermeture
      }
    }
  }

  private boolean closedNotified;

  private void closeSocket() {
    try {
      socket.close();
    }
    catch (IOException e) {
      // déjà fermée
    }
  }
}
