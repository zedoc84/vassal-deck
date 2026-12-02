package vassaldeck;

import java.awt.Image;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import javax.swing.AbstractButton;
import javax.swing.Action;
import javax.swing.SwingUtilities;
import javax.swing.Timer;

import VASSAL.build.GameModule;
import VASSAL.build.module.GlobalOptions;
import VASSAL.build.module.properties.GlobalProperty;
import VASSAL.build.module.turn.TurnTracker;

/**
 * La logique des touches : tout ce que fait chaque action, et ce qu'elle affiche.
 * Le plugin Stream Deck ne fait que relayer (comme VTT Deck) ; tout vit ici, sur le fil Swing de Vassal.
 *
 * Actions : button (bouton de la barre d'outils, choisi ou automatique), turn (compteur de tour),
 * property (propriété globale), dice (dés), command (commande nommée / raccourci), map (zoom et défilement),
 * game (annuler, avancer, enregistrer, pages, note), log (dernières lignes du journal).
 */
final class Deck {
  private static final int LONG_PRESS_MS = 500;
  private static final int POLL_MS = 250;

  static final class Key {
    String context;
    String action;
    String controller;
    String device;
    int col = -1;
    int row = -1;
    boolean inMulti;
    Map<String, Object> settings = new LinkedHashMap<>();
    String sig;
    Timer hold;
    boolean longDone;
    /** état local : index choisi à la molette, défilement du journal, mode de la molette de carte… */
    int local;
    String lastDice;
    boolean cleared;
  }

  private final Map<String, Key> keys = new LinkedHashMap<>();
  private final Map<String, int[]> deviceSizes = new HashMap<>();
  final VassalApi api = new VassalApi();
  final Bridge bridge;
  private final Timer poll;
  /** décalage des touches « Bouton Vassal » automatiques (pages) */
  private int slotOffset;

  interface StatusListener {
    void onStatus(Bridge.Status s);
  }

  Deck(StatusListener statusRelay) {
    this.bridge = new Bridge(new Bridge.Handler() {
      @Override
      public void onReady(Map<String, Object> hello) {
        SwingUtilities.invokeLater(() -> Deck.this.onReady0(hello));
      }

      @Override
      public void onMessage(Map<String, Object> msg) {
        SwingUtilities.invokeLater(() -> Deck.this.onMessage0(msg));
      }

      @Override
      public void onStatus(Bridge.Status s) {
        SwingUtilities.invokeLater(() -> {
          if (s != Bridge.Status.READY) {
            for (final Key k : keys.values()) k.sig = null;
          }
          statusRelay.onStatus(s);
        });
      }

      @Override
      public Map<String, Object> describeClient() {
        return Deck.this.describeClient();
      }
    });
    poll = new Timer(POLL_MS, e -> tick());
    poll.setRepeats(true);
  }

  Map<String, Object> describeClient() {
    final Map<String, Object> m = new LinkedHashMap<>();
    try {
      final GameModule g = GameModule.getGameModule();
      m.put("module", g.getGameName());
      m.put("moduleVersion", g.getGameVersion());
      m.put("user", GlobalOptions.getInstance().getPlayerId());
      m.put("vassal", VASSAL.Info.getVersion());
      m.put("extension", VassalDeck.VERSION);
    }
    catch (Throwable t) {
      // infos facultatives
    }
    return m;
  }

  void start() {
    api.rescan();
    poll.start();
    bridge.start();
  }

  void stop() {
    poll.stop();
    bridge.stop();
  }

  void gameSetup() {
    api.rescan();
    slotOffset = 0;
    for (final Key k : keys.values()) {
      k.sig = null;
      k.cleared = false;
      k.lastDice = null;
    }
  }

  /* ------------------------------------------------------------------ */
  /*  Messages du plugin (fil Swing)                                     */
  /* ------------------------------------------------------------------ */
  private void onReady0(Map<String, Object> hello) {
    final String lang = Json.str(hello, "language", null);
    if (lang != null) T.forced = lang.toLowerCase();
    keys.clear();
    deviceSizes.clear();
    for (final Object d : Json.list(hello.get("devices"))) device(Json.map(d));
    for (final Object o : Json.list(hello.get("keys"))) upsert(Json.map(o));
    api.rescan();
    renderAll();
    GameModule.getGameModule().warn(T.t("Vassal Deck : connecté au Stream Deck."));
  }

  private void device(Map<String, Object> d) {
    final Map<String, Object> size = Json.map(d.get("size"));
    deviceSizes.put(Json.str(d, "id", ""), new int[] { (int) Json.num(size, "columns", 0), (int) Json.num(size, "rows", 0) });
  }

  private Key upsert(Map<String, Object> k) {
    final String ctx = Json.str(k, "context", null);
    if (ctx == null) return null;
    Key key = keys.get(ctx);
    if (key == null) {
      key = new Key();
      key.context = ctx;
      keys.put(ctx, key);
    }
    key.action = Json.str(k, "action", "");
    key.controller = Json.str(k, "controller", "Keypad");
    key.device = Json.str(k, "device", "");
    key.inMulti = Json.bool(k, "inMultiAction", false);
    final Map<String, Object> c = Json.map(k.get("coordinates"));
    key.col = (int) Json.num(c, "column", -1);
    key.row = (int) Json.num(c, "row", -1);
    key.settings = Json.map(k.get("settings"));
    return key;
  }

  private void onMessage0(Map<String, Object> msg) {
    final String type = Json.str(msg, "type", "");
    switch (type) {
      case "willAppear":
      case "settings": {
        final Key k = upsert(Json.map(msg.get("key")));
        if (k != null) {
          k.sig = null;
          if ("settings".equals(type)) k.local = 0;
          render(k, true);
          // l'ordre des touches automatiques a pu changer
          if ("button".equals(k.action)) for (final Key o : keys.values()) if ("button".equals(o.action)) o.sig = null;
        }
        break;
      }
      case "willDisappear": {
        final Key k = keys.remove(Json.str(msg, "context", ""));
        if (k != null && "button".equals(k.action)) for (final Key o : keys.values()) if ("button".equals(o.action)) o.sig = null;
        break;
      }
      case "keyDown": keyDown(event(msg)); break;
      case "keyUp": keyUp(event(msg)); break;
      case "dialRotate": dialRotate(event(msg), (int) Json.num(msg, "ticks", 0)); break;
      case "dialDown": dialPress(event(msg)); break;
      case "touchTap": dialPress(event(msg)); break;
      case "dialUp": break;
      case "piRequest": {
        final String what = Json.str(msg, "what", "");
        bridge.send(Json.obj("type", "piData", "what", what, "items", api.piList(what)));
        break;
      }
      case "device": {
        final Map<String, Object> d = Json.map(msg.get("device"));
        if ("connect".equals(Json.str(msg, "event", ""))) device(d);
        for (final Key k : keys.values()) k.sig = null;
        break;
      }
      default:
        break;
    }
  }

  /** Un appui porte les réglages à jour de la touche */
  private Key event(Map<String, Object> msg) {
    final Key k = upsert(msg);
    return k;
  }

  /* ------------------------------------------------------------------ */
  /*  Appuis                                                             */
  /* ------------------------------------------------------------------ */
  /** Actions dont l'appui long fait autre chose : on attend le relâchement (ou 500 ms) */
  private static boolean hasLongPress(Key k) {
    switch (k.action) {
      case "turn":
      case "dice":
      case "log":
        return true;
      case "property":
        return "add".equals(Json.str(k.settings, "onPress", "add"));
      default:
        return false;
    }
  }

  private void keyDown(Key k) {
    if (k == null) return;
    if (!hasLongPress(k)) {
      feedback(k, press(k, false));
      return;
    }
    k.longDone = false;
    if (k.hold != null) k.hold.stop();
    k.hold = new Timer(LONG_PRESS_MS, e -> {
      k.longDone = true;
      feedback(k, press(k, true));
    });
    k.hold.setRepeats(false);
    k.hold.start();
  }

  private void keyUp(Key k) {
    if (k == null || k.hold == null) return;
    k.hold.stop();
    k.hold = null;
    if (!k.longDone) feedback(k, press(k, false));
  }

  private void feedback(Key k, boolean ok) {
    if (!ok) bridge.send(Json.obj("type", "feedback", "context", k.context, "ok", false));
    k.sig = null;
    // le résultat (dés, tour…) arrive après le traitement de la commande par Vassal
    SwingUtilities.invokeLater(() -> render(k, false));
  }

  private boolean press(Key k, boolean longPress) {
    final Map<String, Object> s = k.settings;
    switch (k.action) {
      case "button": {
        final VassalApi.Btn b = buttonFor(k);
        return b != null && VassalApi.click(b.button);
      }
      case "turn": {
        final VassalApi.Item it = api.find(api.turns(), Json.str(s, "turnId", ""));
        if (it == null) return false;
        if (!longPress && "open".equals(Json.str(s, "onPress", "next"))) return VassalApi.click(VassalApi.turnLaunch((TurnTracker) it.ref));
        return VassalApi.turnStep((TurnTracker) it.ref, !longPress);
      }
      case "property": {
        final String mode = Json.str(s, "onPress", "add");
        final String id = Json.str(s, "propId", "");
        if ("set".equals(mode)) return api.propChange(id, null, Json.str(s, "setValue", ""));
        if ("add".equals(mode)) {
          final double step = Json.num(s, "step", 1);
          return api.propChange(id, longPress ? -step : step, null);
        }
        return true;
      }
      case "dice": {
        final VassalApi.Item it = api.find(api.dice(), Json.str(s, "diceId", ""));
        if (it == null) return false;
        if (longPress) {
          k.cleared = true;
          return true;
        }
        k.cleared = false;
        return VassalApi.click(api.launchOf(it.ref));
      }
      case "command":
        return VassalApi.fire(Json.str(s, "named", ""), Json.str(s, "keystroke", ""));
      case "map": {
        final VassalApi.Item it = api.find(api.maps(), Json.str(s, "mapId", ""));
        if (it == null) return false;
        final VASSAL.build.module.Map m = (VASSAL.build.module.Map) it.ref;
        switch (Json.str(s, "op", "zoomIn")) {
          case "zoomOut": return VassalApi.zoom(m, -1);
          case "up": return VassalApi.scroll(m, 0, -1);
          case "down": return VassalApi.scroll(m, 0, 1);
          case "left": return VassalApi.scroll(m, -1, 0);
          case "right": return VassalApi.scroll(m, 1, 0);
          default: return VassalApi.zoom(m, 1);
        }
      }
      case "game":
        return game(k, Json.str(s, "op", "undo"), 1);
      case "log":
        if (longPress) k.local = 0;
        else k.local++;
        return true;
      default:
        return false;
    }
  }

  private boolean game(Key k, String op, int times) {
    switch (op) {
      case "undo":
      case "step": {
        boolean ok = false;
        for (int n = 0; n < times; n++) ok |= VassalApi.runAction(VassalApi.loggerAction("undo".equals(op)));
        return ok;
      }
      case "save":
        return VassalApi.save();
      case "pageNext":
      case "pagePrev":
        return page(k.device, "pageNext".equals(op) ? 1 : -1);
      case "note":
        return VassalApi.chatSend(Json.str(k.settings, "text", ""));
      default:
        return false;
    }
  }

  /** Change de page de boutons automatiques sur un appareil */
  private boolean page(String device, int dir) {
    final int size = autoKeys(device).size();
    final int total = api.slotButtons().size();
    if (size == 0 || total <= size) {
      slotOffset = 0;
      return size > 0;
    }
    slotOffset += dir * size;
    if (slotOffset >= total) slotOffset = 0;
    if (slotOffset < 0) slotOffset = ((total - 1) / size) * size;
    for (final Key o : keys.values()) if ("button".equals(o.action) || "game".equals(o.action)) o.sig = null;
    return true;
  }

  /* ------------------------------------------------------------------ */
  /*  Molettes (Stream Deck + / + XL)                                    */
  /* ------------------------------------------------------------------ */
  private void dialRotate(Key k, int ticks) {
    if (k == null || ticks == 0) return;
    final Map<String, Object> s = k.settings;
    boolean ok = true;
    switch (k.action) {
      case "button": {
        final int n = api.slotButtons().size();
        if (n > 0) k.local = Math.floorMod(k.local + ticks, n);
        break;
      }
      case "turn": {
        final VassalApi.Item it = api.find(api.turns(), Json.str(s, "turnId", ""));
        ok = it != null;
        for (int n = 0; ok && n < Math.min(5, Math.abs(ticks)); n++) ok = VassalApi.turnStep((TurnTracker) it.ref, ticks > 0);
        break;
      }
      case "property":
        ok = api.propChange(Json.str(s, "propId", ""), Json.num(s, "step", 1) * ticks, null);
        break;
      case "dice": {
        final int n = api.dice().size();
        if (n > 0) k.local = Math.floorMod(k.local + ticks, n);
        break;
      }
      case "map": {
        final VassalApi.Item it = api.find(api.maps(), Json.str(s, "mapId", ""));
        if (it == null) {
          ok = false;
          break;
        }
        final VASSAL.build.module.Map m = (VASSAL.build.module.Map) it.ref;
        final int mode = Math.floorMod(k.local, 3);
        ok = mode == 0 ? VassalApi.zoom(m, ticks) : mode == 1 ? VassalApi.scroll(m, ticks, 0) : VassalApi.scroll(m, 0, ticks);
        break;
      }
      case "game":
        ok = game(k, ticks < 0 ? "undo" : "step", Math.min(10, Math.abs(ticks)));
        break;
      case "log":
        k.local = Math.max(0, k.local - ticks);
        break;
      default:
        ok = false;
    }
    feedback(k, ok);
  }

  private void dialPress(Key k) {
    if (k == null) return;
    final Map<String, Object> s = k.settings;
    boolean ok;
    switch (k.action) {
      case "button": {
        final List<VassalApi.Btn> list = api.slotButtons();
        ok = !list.isEmpty() && VassalApi.click(list.get(Math.floorMod(k.local, list.size())).button);
        break;
      }
      case "dice": {
        final List<VassalApi.Item> list = api.dice();
        ok = !list.isEmpty() && VassalApi.click(api.launchOf(list.get(Math.floorMod(k.local, list.size())).ref));
        k.cleared = false;
        break;
      }
      case "turn": {
        final VassalApi.Item it = api.find(api.turns(), Json.str(s, "turnId", ""));
        ok = it != null && VassalApi.click(VassalApi.turnLaunch((TurnTracker) it.ref));
        break;
      }
      case "map":
        k.local = Math.floorMod(k.local + 1, 3);
        ok = true;
        break;
      case "game":
        ok = VassalApi.save();
        break;
      case "log":
        k.local = 0;
        ok = true;
        break;
      default:
        ok = press(k, false);
    }
    feedback(k, ok);
  }

  /* ------------------------------------------------------------------ */
  /*  Boutons automatiques                                               */
  /* ------------------------------------------------------------------ */
  private List<Key> autoKeys(String device) {
    final List<Key> out = new ArrayList<>();
    for (final Key k : keys.values()) {
      if (!"button".equals(k.action) || !"Keypad".equals(k.controller) || k.inMulti) continue;
      if (!"auto".equals(Json.str(k.settings, "mode", "auto"))) continue;
      if (device != null && !device.equals(k.device)) continue;
      out.add(k);
    }
    out.sort(Comparator.<Key>comparingInt(k -> k.row).thenComparingInt(k -> k.col));
    return out;
  }

  private VassalApi.Btn buttonFor(Key k) {
    final String mode = Json.str(k.settings, "mode", "auto");
    if ("pick".equals(mode)) return api.button(Json.str(k.settings, "buttonId", ""));
    if ("Encoder".equals(k.controller)) {
      final List<VassalApi.Btn> list = api.slotButtons();
      return list.isEmpty() ? null : list.get(Math.floorMod(k.local, list.size()));
    }
    final int index = autoKeys(k.device).indexOf(k) + slotOffset;
    final List<VassalApi.Btn> list = api.slotButtons();
    return index >= 0 && index < list.size() ? list.get(index) : null;
  }

  /* ------------------------------------------------------------------ */
  /*  Affichage                                                          */
  /* ------------------------------------------------------------------ */
  private void tick() {
    if (bridge.status() != Bridge.Status.READY) return;
    try {
      api.buttons(); // détecte les boutons ajoutés ou retirés
      for (final Key k : new ArrayList<>(keys.values())) render(k, false);
    }
    catch (Throwable t) {
      // une touche en erreur ne doit pas arrêter les autres
    }
  }

  private void renderAll() {
    for (final Key k : keys.values()) {
      k.sig = null;
      render(k, true);
    }
  }

  /** Recalcule la touche ; n'envoie une image que si ce qu'elle montre a changé */
  private void render(Key k, boolean force) {
    if (k.inMulti) return;
    final Object[] view;
    try {
      view = view(k);
    }
    catch (Throwable t) {
      return;
    }
    final String sig = (String) view[0];
    if (!force && sig.equals(k.sig)) return;
    k.sig = sig;
    final Face f = (Face) view[1];
    f.bg(Json.str(k.settings, "bgColor", null));
    final String label = Json.str(k.settings, "label", null);
    if (label != null && !"log".equals(k.action)) {
      if (f.main != null && f.icon == null && f.glyph == null && f.bottom == null) f.top = label;
      else f.bottom = label;
    }
    if ("Encoder".equals(k.controller)) {
      final Map<String, Object> fb = new LinkedHashMap<>();
      fb.put("title", f.top != null ? f.top : f.bottom != null ? f.bottom : "Vassal");
      String value = f.main != null ? f.main : f.small != null ? lastLine(f.small) : f.bottom != null && f.top != null ? f.bottom : "";
      fb.put("value", value.replace('|', ' ').replace('\n', ' '));
      if (f.icon != null || f.glyph != null) {
        final Face ic = new Face();
        ic.icon = f.icon;
        ic.glyph = f.glyph;
        ic.dim = f.dim;
        fb.put("icon", Face.toDataUrl(ic.render(72)));
      }
      bridge.send(Json.obj("type", "dialFeedback", "items", List.of(Json.obj("context", k.context, "feedback", fb))));
    }
    else {
      bridge.send(Json.obj("type", "render", "context", k.context, "image", f.dataUrl(), "title", ""));
    }
  }

  private static String lastLine(String s) {
    final String[] l = s.split("\n");
    return l[l.length - 1];
  }

  /** @return { signature, face } */
  private Object[] view(Key k) {
    final Map<String, Object> s = k.settings;
    final Face f = new Face();
    final StringBuilder sig = new StringBuilder(k.action).append('|').append(s.hashCode()).append('|');
    final boolean started = VassalApi.gameStarted();
    switch (k.action) {
      case "button": {
        final VassalApi.Btn b = buttonFor(k);
        if (b == null) {
          final boolean auto = "auto".equals(Json.str(s, "mode", "auto"));
          f.main = auto ? "" : "?";
          f.bottom = auto ? null : T.t("introuvable");
          f.bg = Face.BG.darker();
          sig.append("none");
          break;
        }
        final AbstractButton btn = b.button;
        sig.append(b.id).append(btn.isEnabled()).append(b.name).append(System.identityHashCode(btn.getIcon()));
        f.icon = Face.fromIcon(btn.getIcon(), btn);
        if (f.icon == null) f.main = b.name;
        else if (!Json.bool(s, "hideName", false)) f.bottom = b.name;
        f.big = false;
        f.dim = !btn.isEnabled();
        if ("Encoder".equals(k.controller)) {
          final List<VassalApi.Btn> all = api.slotButtons();
          f.top = "Vassal " + (all.indexOf(b) + 1) + "/" + all.size();
          f.main = b.name;
          f.bottom = null;
        }
        break;
      }
      case "turn": {
        final VassalApi.Item it = api.find(api.turns(), Json.str(s, "turnId", ""));
        f.top = T.t("TOUR");
        if (it == null) {
          f.main = "?";
          f.bottom = T.t("introuvable");
        }
        else if (!started) {
          f.main = T.t("Pas de partie");
          f.big = false;
          f.dim = true;
        }
        else {
          f.main = VassalApi.turnString((TurnTracker) it.ref);
          f.big = false;
        }
        if ("Encoder".equals(k.controller)) f.glyph = "turn";
        sig.append(started).append(f.main);
        break;
      }
      case "property": {
        final String id = Json.str(s, "propId", "");
        final String free = Json.str(s, "propName", "");
        final VassalApi.Item it = id.isEmpty() ? null : api.find(api.props(), id);
        final String value = api.propValue(id, free);
        f.top = it != null ? it.name : free;
        f.main = value == null ? "?" : value.isEmpty() ? "–" : value;
        if (it != null) {
          final GlobalProperty gp = (GlobalProperty) it.ref;
          f.big = value == null || value.length() <= 4;
          if (gp.isNumeric() && gp.getMaxValue() > gp.getMinValue() && Json.bool(s, "gauge", false)) {
            sig.append("g");
          }
        }
        if ("Encoder".equals(k.controller)) f.glyph = "property";
        sig.append(f.top).append('=').append(f.main);
        break;
      }
      case "dice": {
        final List<VassalApi.Item> list = api.dice();
        VassalApi.Item it = "Encoder".equals(k.controller) && !list.isEmpty()
          ? list.get(Math.floorMod(k.local, list.size()))
          : api.find(list, Json.str(s, "diceId", ""));
        if (it == null) {
          f.main = "?";
          f.bottom = T.t("introuvable");
          f.glyph = "dice";
          sig.append("none");
          break;
        }
        final String[] r = VassalApi.diceResult(it.ref);
        final String result = r[0] == null ? "" : r[0];
        final String total = r[1];
        f.top = it.name;
        f.glyph = "dice";
        final AbstractButton lb = api.launchOf(it.ref);
        final Image ic = lb == null ? null : Face.fromIcon(lb.getIcon(), lb);
        if (ic != null) {
          f.icon = ic;
          f.glyph = null;
        }
        final String show = Json.str(s, "display", "auto");
        String main;
        if (k.cleared || result.isEmpty()) main = null;
        else if ("result".equals(show) || total == null || total.isEmpty()) main = result;
        else if ("total".equals(show)) main = total;
        else main = result.contains(",") || result.contains(" ") ? total : result;
        if (main != null) {
          f.main = main;
          if (!main.equals(result)) f.bottom = result;
          f.big = main.length() <= 4;
          // nouveau jet : cadre doré pendant 2 s
          if (!result.equals(k.lastDice) && k.lastDice != null) {
            f.accent = Face.GOLD;
            final Timer t = new Timer(2000, e -> k.sig = null);
            t.setRepeats(false);
            t.start();
          }
        }
        k.lastDice = result;
        f.dim = lb != null && !lb.isEnabled();
        sig.append(it.id).append(k.cleared).append(result).append(total).append(f.dim);
        break;
      }
      case "command": {
        f.glyph = "command";
        f.main = null;
        final String named = Json.str(s, "named", "");
        f.bottom = Json.str(s, "label", named.isEmpty() ? Json.str(s, "keystroke", T.t("Commande")) : named);
        f.dim = !started;
        sig.append(started);
        break;
      }
      case "map": {
        final VassalApi.Item it = api.find(api.maps(), Json.str(s, "mapId", ""));
        final String op = Json.str(s, "op", "zoomIn");
        if ("Encoder".equals(k.controller)) {
          final int mode = Math.floorMod(k.local, 3);
          f.top = it == null ? T.t("Carte") : it.name;
          f.main = mode == 0 ? (it == null ? "?" : VassalApi.zoomText((VASSAL.build.module.Map) it.ref))
            : mode == 1 ? "↔ " + T.t("Horizontal") : "↕ " + T.t("Vertical");
          f.glyph = mode == 0 ? "zoomIn" : "map";
        }
        else {
          f.glyph = op;
          f.bottom = it == null ? T.t("introuvable") : it.name;
          if (it != null && op.startsWith("zoom")) f.top = VassalApi.zoomText((VASSAL.build.module.Map) it.ref);
        }
        f.dim = it == null;
        sig.append(it == null ? "" : it.id).append(f.top).append(f.main);
        break;
      }
      case "game": {
        final String op = Json.str(s, "op", "undo");
        f.glyph = op;
        switch (op) {
          case "undo": {
            final Action a = VassalApi.loggerAction(true);
            f.bottom = T.t("Annuler");
            f.dim = a == null || !a.isEnabled();
            break;
          }
          case "step": {
            final Action a = VassalApi.loggerAction(false);
            f.bottom = T.t("Avancer");
            f.dim = a == null || !a.isEnabled();
            break;
          }
          case "save":
            f.bottom = T.t("Enregistrer");
            f.dim = !started;
            break;
          case "pageNext":
          case "pagePrev": {
            final int size = autoKeys(k.device).size();
            final int total = api.slotButtons().size();
            final int pages = size == 0 ? 1 : Math.max(1, (total + size - 1) / size);
            f.top = T.t("Page");
            f.main = (size == 0 ? 1 : slotOffset / size + 1) + "/" + pages;
            f.big = true;
            f.bottom = "pageNext".equals(op) ? "▶" : "◀";
            f.glyph = null;
            f.dim = pages <= 1;
            break;
          }
          case "note":
            f.bottom = Json.str(s, "text", T.t("Note"));
            break;
          default:
            break;
        }
        if ("Encoder".equals(k.controller)) {
          f.top = T.t("Annuler") + " / " + T.t("Avancer");
          f.main = "";
        }
        sig.append(f.dim).append(f.main).append(f.bottom);
        break;
      }
      case "log": {
        final List<String> lines = filtered(api.chat(), s);
        final int n = Math.max(0, lines.size() - k.local);
        k.local = Math.min(k.local, Math.max(0, lines.size() - 1));
        final int from = Math.max(0, n - 5);
        final List<String> shown = lines.subList(from, n);
        f.top = k.local > 0 ? T.t("Journal") + " −" + k.local : T.t("Journal");
        final List<String> clean = new ArrayList<>();
        for (final String l : shown) clean.add(l.replaceAll("^[*\\s-]+", "").replaceAll("[\\s*]+$", ""));
        f.small = clean.isEmpty() ? T.t("Aucun message") : String.join("\n", clean);
        sig.append(k.local).append(f.small.hashCode());
        break;
      }
      default:
        f.main = "?";
        sig.append("unknown");
    }
    return new Object[] { sig.toString(), f };
  }

  private static List<String> filtered(List<String> all, Map<String, Object> s) {
    final String filter = Json.str(s, "filter", "all");
    if ("all".equals(filter)) return all;
    final List<String> out = new ArrayList<>();
    final String text = Json.str(s, "contains", "").toLowerCase();
    for (final String l : all) {
      if ("reports".equals(filter) && !l.startsWith("*")) continue;
      if ("contains".equals(filter) && !text.isEmpty() && !l.toLowerCase().contains(text)) continue;
      out.add(l);
    }
    return out;
  }
}
