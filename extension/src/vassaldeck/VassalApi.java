package vassaldeck;

import java.awt.Component;
import java.awt.Container;
import java.awt.event.ActionEvent;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;

import javax.swing.AbstractButton;
import javax.swing.Action;
import javax.swing.KeyStroke;
import javax.swing.text.Document;

import VASSAL.build.AbstractToolbarItem;
import VASSAL.build.Configurable;
import VASSAL.build.GameModule;
import VASSAL.build.module.BasicLogger;
import VASSAL.build.module.Chatter;
import VASSAL.build.module.DiceButton;
import VASSAL.build.module.Map;
import VASSAL.build.module.SpecialDiceButton;
import VASSAL.build.module.ToolbarMenu;
import VASSAL.build.module.map.Zoomer;
import VASSAL.build.module.properties.GlobalProperty;
import VASSAL.build.module.turn.TurnTracker;
import VASSAL.command.Command;
import VASSAL.tools.LaunchButton;
import VASSAL.tools.NamedKeyStroke;

/**
 * Tout l'accès à Vassal, à appeler sur le fil Swing.
 * Vassal n'a pas d'API externe : on lit l'arbre des composants du module et ses barres d'outils.
 * Quelques méthodes protégées (tour suivant, texte du tour, annuler) passent par la réflexion,
 * avec repli silencieux si une future version de Vassal les renomme.
 */
final class VassalApi {

  /** Un bouton de barre d'outils, tel qu'il apparaît dans Vassal */
  static final class Btn {
    String id;
    String name;
    String group;
    String kind;
    AbstractButton button;
    Object owner;
  }

  /** Un élément nommé (compteur de tour, propriété, dés, carte) */
  static final class Item {
    String id;
    String name;
    String group;
    Object ref;
  }

  private final java.util.Map<Class<?>, List<Field>> buttonFields = new HashMap<>();
  private final IdentityHashMap<AbstractButton, Object> owners = new IdentityHashMap<>();
  private final List<Item> turns = new ArrayList<>();
  private final List<Item> props = new ArrayList<>();
  private final List<Item> dice = new ArrayList<>();
  private final List<Item> maps = new ArrayList<>();
  private List<Btn> buttons = new ArrayList<>();
  private int toolbarSignature = Integer.MIN_VALUE;
  private boolean scanned;

  /* ------------------------------------------------------------------ */
  /*  Inventaire                                                          */
  /* ------------------------------------------------------------------ */
  static GameModule module() {
    return GameModule.getGameModule();
  }

  /** Relit l'arbre des composants (au démarrage et à chaque nouvelle partie) */
  void rescan() {
    owners.clear();
    turns.clear();
    props.clear();
    dice.clear();
    maps.clear();
    final GameModule g = module();
    if (g == null) return;
    walk(g, new ArrayList<>(), 0);
    dedupe(turns);
    dedupe(props);
    dedupe(dice);
    dedupe(maps);
    scanned = true;
    toolbarSignature = Integer.MIN_VALUE;
  }

  private void walk(Configurable c, List<String> path, int depth) {
    if (c == null || depth > 40) return;
    Configurable[] kids;
    try {
      kids = c.getConfigureComponents();
    }
    catch (Throwable t) {
      return;
    }
    if (kids == null) return;
    for (final Configurable k : kids) {
      if (k == null) continue;
      register(k, path);
      final String name = safeName(k);
      path.add(name);
      walk(k, path, depth + 1);
      path.remove(path.size() - 1);
    }
  }

  private void register(Configurable k, List<String> path) {
    for (final AbstractButton b : buttonsOf(k)) owners.putIfAbsent(b, k);
    final List<String> named = new ArrayList<>();
    for (final String n : path) if (!n.isEmpty()) named.add(n);
    final String scope = named.isEmpty() ? T.t("Module") : String.join(" › ", named);
    final String name = safeName(k);
    if (k instanceof TurnTracker) turns.add(item("turn:" + name, name.isEmpty() ? T.t("TOUR") : name, null, k));
    else if (k instanceof GlobalProperty) {
      final String scopeId = named.isEmpty() ? "module" : String.join("/", named);
      props.add(item("prop:" + scopeId + "/" + name, name, scope, k));
    }
    else if (k instanceof DiceButton || k instanceof SpecialDiceButton) dice.add(item("dice:" + name, name, null, k));
    else if (k instanceof Map) maps.add(item("map:" + ((Map) k).getMapName(), ((Map) k).getMapName(), null, k));
  }

  private static Item item(String id, String name, String group, Object ref) {
    final Item it = new Item();
    it.id = id;
    it.name = name;
    it.group = group;
    it.ref = ref;
    return it;
  }

  /** Deux éléments de même nom : « #2 », « #3 »… dans l'ordre du module (stable d'une séance à l'autre) */
  private static void dedupe(List<Item> list) {
    final java.util.Map<String, Integer> seen = new HashMap<>();
    for (final Item it : list) {
      final int n = seen.merge(it.id, 1, Integer::sum);
      if (n > 1) {
        it.id = it.id + "#" + n;
        it.name = it.name + " (" + n + ")";
      }
    }
  }

  static String safeName(Configurable c) {
    try {
      String n = c.getConfigureName();
      if (n == null || n.isEmpty()) {
        if (c instanceof Map) n = ((Map) c).getMapName();
      }
      return n == null ? "" : n;
    }
    catch (Throwable t) {
      return "";
    }
  }

  /** Boutons tenus par un composant (champ de type bouton, quelle que soit sa visibilité Java) */
  private List<AbstractButton> buttonsOf(Object o) {
    final List<AbstractButton> out = new ArrayList<>();
    if (o instanceof AbstractToolbarItem) {
      try {
        final LaunchButton lb = ((AbstractToolbarItem) o).getLaunchButton();
        if (lb != null) out.add(lb);
      }
      catch (Throwable t) {
        // ignore
      }
    }
    for (final Field f : fieldsOf(o.getClass())) {
      try {
        final Object v = f.get(o);
        if (v instanceof AbstractButton) out.add((AbstractButton) v);
      }
      catch (Throwable t) {
        // ignore
      }
    }
    return out;
  }

  private List<Field> fieldsOf(Class<?> cl) {
    return buttonFields.computeIfAbsent(cl, k -> {
      final List<Field> list = new ArrayList<>();
      for (Class<?> c = k; c != null && c != Object.class && !c.getName().startsWith("javax.swing") && !c.getName().startsWith("java."); c = c.getSuperclass()) {
        for (final Field f : c.getDeclaredFields()) {
          if (Modifier.isStatic(f.getModifiers())) continue;
          if (!AbstractButton.class.isAssignableFrom(f.getType())) continue;
          try {
            f.setAccessible(true);
            list.add(f);
          }
          catch (Throwable t) {
            // module Java fermé : tant pis pour ce champ
          }
        }
      }
      return list;
    });
  }

  /* ------------------------------------------------------------------ */
  /*  Boutons des barres d'outils                                        */
  /* ------------------------------------------------------------------ */
  /** Boutons du module dans l'ordre d'affichage (barre principale puis barres des cartes) */
  List<Btn> buttons() {
    final GameModule g = module();
    if (g == null) return buttons;
    if (!scanned) rescan();
    final List<Object[]> found = new ArrayList<>();
    // les barres des cartes « ancrées » dans la fenêtre principale sont rangées dans sa barre : on les lit à part,
    // pour que l'identifiant d'un bouton ne dépende pas de l'ancrage
    final java.util.Set<Component> mapBars = java.util.Collections.newSetFromMap(new IdentityHashMap<>());
    for (final Item m : maps) {
      try {
        mapBars.add(((Map) m.ref).getToolBar());
      }
      catch (Throwable t) {
        // carte sans barre d'outils
      }
    }
    collect(g.getToolBar(), T.t("Barre d'outils"), found, true, mapBars);
    for (final Item m : maps) {
      try {
        collect(((Map) m.ref).getToolBar(), m.name, found, false, java.util.Collections.emptySet());
      }
      catch (Throwable t) {
        // carte sans barre d'outils
      }
    }
    int sig = found.size();
    for (final Object[] f : found) sig = sig * 31 + System.identityHashCode(f[0]);
    if (sig == toolbarSignature) return buttons;
    toolbarSignature = sig;
    // un bouton inconnu (ajouté après l'inventaire) : on relit l'arbre une fois
    boolean unknown = false;
    for (final Object[] f : found) if (!owners.containsKey(f[0])) unknown = true;
    if (unknown) {
      final IdentityHashMap<AbstractButton, Object> before = new IdentityHashMap<>(owners);
      rescan();
      owners.putAll(before);
      toolbarSignature = sig;
    }
    final List<Btn> out = new ArrayList<>();
    final java.util.Map<String, Integer> seen = new HashMap<>();
    for (final Object[] f : found) {
      final AbstractButton b = (AbstractButton) f[0];
      final Object owner = owners.get(b);
      if (owner instanceof ToolbarMenu) continue; // un menu ouvre une liste à l'écran : on montre plutôt ses boutons
      // bouton caché : seulement s'il appartient à un composant du module (rangé dans un menu de barre d'outils) ;
      // les boutons cachés de Vassal lui-même (débogage, propriétés de scénario non configurées…) sont ignorés
      if (!b.isVisible() && (owner == null || owner instanceof GameModule)) continue;
      final Btn x = new Btn();
      x.button = b;
      x.owner = owner;
      x.group = (String) f[1];
      x.kind = kindOf(owner);
      x.name = labelOf(b, owner);
      final String where = Boolean.TRUE.equals(f[2]) ? "" : x.group + "/";
      String id = owner instanceof Configurable && !(owner instanceof GameModule)
        ? where + owner.getClass().getSimpleName() + ":" + safeName((Configurable) owner)
        : "tb:" + where + x.name;
      final int n = seen.merge(id, 1, Integer::sum);
      if (n > 1) id = id + "#" + n;
      x.id = id;
      out.add(x);
    }
    // les boutons du module d'abord, ceux de Vassal lui-même (annuler, serveur…) à la fin
    final List<Btn> sorted = new ArrayList<>();
    for (final Btn b : out) if (b.owner != null) sorted.add(b);
    for (final Btn b : out) if (b.owner == null) sorted.add(b);
    buttons = sorted;
    return sorted;
  }

  private void collect(Container c, String group, List<Object[]> out, boolean main, java.util.Set<Component> skip) {
    if (c == null) return;
    for (final Component comp : c.getComponents()) {
      if (skip.contains(comp)) continue;
      if (comp instanceof AbstractButton) {
        final AbstractButton b = (AbstractButton) comp;
        if ("vassalDeckStatus".equals(b.getName())) continue; // notre propre pastille
        final boolean nonBlank = b instanceof LaunchButton ? ((LaunchButton) b).isNonBlank()
          : (b.getIcon() != null || (b.getText() != null && !b.getText().isEmpty()));
        // un bouton invisible mais non vide est en général rangé dans un menu de barre d'outils : on le garde
        if (nonBlank) out.add(new Object[] { b, group, main });
      }
      else if (comp instanceof Container) {
        collect((Container) comp, group, out, main, skip);
      }
    }
  }

  static String labelOf(AbstractButton b, Object owner) {
    String s = stripHtml(b.getText());
    if (s.isEmpty()) s = stripHtml(b.getToolTipText());
    if (s.isEmpty() && owner instanceof Configurable) s = safeName((Configurable) owner);
    if (s.isEmpty() && b.getAction() != null) {
      final Object n = b.getAction().getValue(Action.SHORT_DESCRIPTION);
      if (n != null) s = stripHtml(String.valueOf(n));
    }
    return s.isEmpty() ? "?" : s;
  }

  static String stripHtml(String s) {
    if (s == null) return "";
    return s.replaceAll("<[^>]*>", " ").replace("&nbsp;", " ").replace("&amp;", "&").replace("&lt;", "<")
      .replace("&gt;", ">").replaceAll("\\s+", " ").trim();
  }

  private static String kindOf(Object owner) {
    if (owner == null) return "";
    if (owner instanceof DiceButton || owner instanceof SpecialDiceButton) return T.t("Dés");
    if (owner instanceof TurnTracker) return T.t("Tour");
    if (owner instanceof Map) return T.t("Carte");
    switch (owner.getClass().getSimpleName()) {
      case "Zoomer": return T.t("Zoom");
      case "GlobalKeyCommand":
      case "MassKeyCommand":
      case "DoActionButton":
      case "MultiActionButton": return T.t("Commande");
      case "ChartWindow": return T.t("Tableaux");
      case "Inventory": return T.t("Inventaire");
      case "NotesWindow": return T.t("Notes");
      case "PieceWindow": return T.t("Pions");
      case "PlayerRoster": return T.t("Camps");
      case "ChangePropertyButton": return T.t("Propriété");
      case "PrivateMap":
      case "PlayerHand": return T.t("Carte");
      default: return "";
    }
  }

  Btn button(String id) {
    if (id == null) return null;
    for (final Btn b : buttons()) if (id.equals(b.id)) return b;
    return null;
  }

  /** Boutons qui remplissent les touches « Automatique » */
  List<Btn> slotButtons() {
    return buttons();
  }

  static boolean click(AbstractButton b) {
    if (b == null || !b.isEnabled()) return false;
    // doClick() déclenche les écouteurs même quand le bouton est rangé dans un menu (donc invisible)
    for (final java.awt.event.ActionListener l : b.getActionListeners()) {
      l.actionPerformed(new ActionEvent(b, ActionEvent.ACTION_PERFORMED, b.getActionCommand()));
    }
    return true;
  }

  /* ------------------------------------------------------------------ */
  /*  Compteurs de tour                                                  */
  /* ------------------------------------------------------------------ */
  List<Item> turns() {
    if (!scanned) rescan();
    return turns;
  }

  Item find(List<Item> list, String id) {
    if (list.isEmpty()) return null;
    if (id == null || id.isEmpty()) return list.get(0);
    for (final Item it : list) if (id.equals(it.id)) return it;
    return null;
  }

  static String turnString(TurnTracker t) {
    try {
      final Method m = TurnTracker.class.getDeclaredMethod("getTurnString");
      m.setAccessible(true);
      return VassalApi.stripHtml(String.valueOf(m.invoke(t)));
    }
    catch (Throwable e) {
      return "?";
    }
  }

  static boolean turnStep(TurnTracker t, boolean next) {
    if (!gameStarted()) return false;
    try {
      final Field f = TurnTracker.class.getDeclaredField("turnWidget");
      f.setAccessible(true);
      final Object w = f.get(t);
      final Method m = findMethod(w.getClass(), next ? "doNext" : "doPrev");
      if (m == null) return false;
      m.invoke(w);
      return true;
    }
    catch (Throwable e) {
      return false;
    }
  }

  static AbstractButton turnLaunch(TurnTracker t) {
    try {
      final Field f = TurnTracker.class.getDeclaredField("launch");
      f.setAccessible(true);
      return (AbstractButton) f.get(t);
    }
    catch (Throwable e) {
      return null;
    }
  }

  private static Method findMethod(Class<?> cl, String name) {
    for (Class<?> c = cl; c != null; c = c.getSuperclass()) {
      try {
        final Method m = c.getDeclaredMethod(name);
        m.setAccessible(true);
        return m;
      }
      catch (NoSuchMethodException e) {
        // classe parente
      }
    }
    return null;
  }

  /* ------------------------------------------------------------------ */
  /*  Propriétés globales                                                */
  /* ------------------------------------------------------------------ */
  List<Item> props() {
    if (!scanned) rescan();
    return props;
  }

  /** Valeur d'une propriété choisie dans la liste, ou de n'importe quelle propriété du module par son nom */
  String propValue(String id, String freeName) {
    final Item it = id == null || id.isEmpty() ? null : find(props, id);
    if (it != null) return ((GlobalProperty) it.ref).getPropertyValue();
    if (freeName != null && !freeName.isEmpty()) {
      final Object v = module().getProperty(freeName);
      return v == null ? null : String.valueOf(v);
    }
    return null;
  }

  /** Ajoute delta (propriété numérique, bornée ou cyclique selon ses réglages) ou fixe une valeur */
  boolean propChange(String id, Double delta, String setTo) {
    final Item it = find(props, id);
    if (it == null || !gameStarted()) return false;
    final GlobalProperty gp = (GlobalProperty) it.ref;
    String newValue;
    if (setTo != null) newValue = setTo;
    else {
      double cur;
      try {
        cur = Double.parseDouble(gp.getPropertyValue().trim());
      }
      catch (NumberFormatException e) {
        cur = 0;
      }
      double v = cur + delta;
      if (gp.isNumeric()) {
        final int min = gp.getMinValue();
        final int max = gp.getMaxValue();
        if (min < max) {
          if (gp.isWrap()) {
            if (v > max) v = min;
            else if (v < min) v = max;
          }
          else v = Math.max(min, Math.min(max, v));
        }
      }
      newValue = v == Math.rint(v) ? String.valueOf((long) v) : String.valueOf(v);
    }
    if (newValue.equals(gp.getPropertyValue())) return true;
    final Command c = gp.setPropertyValue(newValue);
    if (c != null) module().sendAndLog(c);
    return true;
  }

  /* ------------------------------------------------------------------ */
  /*  Dés                                                                */
  /* ------------------------------------------------------------------ */
  List<Item> dice() {
    if (!scanned) rescan();
    return dice;
  }

  AbstractButton launchOf(Object component) {
    for (final java.util.Map.Entry<AbstractButton, Object> e : owners.entrySet()) {
      if (e.getValue() == component) return e.getKey();
    }
    return null;
  }

  /** Dernier résultat d'un bouton de dés (propriété « nom_result », « nom_total » pour les dés numériques) */
  static String[] diceResult(Object diceButton) {
    final String result = mutableValue(diceButton, "property");
    final String total = diceButton instanceof DiceButton ? mutableValue(diceButton, "totalProp") : null;
    return new String[] { result, total };
  }

  private static String mutableValue(Object o, String field) {
    for (Class<?> c = o.getClass(); c != null; c = c.getSuperclass()) {
      try {
        final Field f = c.getDeclaredField(field);
        f.setAccessible(true);
        final Object p = f.get(o);
        if (p == null) return null;
        final Method m = p.getClass().getMethod("getPropertyValue");
        final Object v = m.invoke(p);
        return v == null ? null : String.valueOf(v);
      }
      catch (NoSuchFieldException e) {
        // classe parente
      }
      catch (Throwable t) {
        return null;
      }
    }
    return null;
  }

  /* ------------------------------------------------------------------ */
  /*  Cartes                                                             */
  /* ------------------------------------------------------------------ */
  List<Item> maps() {
    if (!scanned) rescan();
    return maps;
  }

  static boolean zoom(Map m, int ticks) {
    final Zoomer z = m.getZoomer();
    if (z == null || ticks == 0) return false;
    for (int k = 0; k < Math.abs(ticks); k++) {
      if (ticks > 0) z.zoomIn();
      else z.zoomOut();
    }
    return true;
  }

  static String zoomText(Map m) {
    final Zoomer z = m.getZoomer();
    if (z == null) return "100 %";
    return Math.round(z.getZoomFactor() * 100) + " %";
  }

  static boolean scroll(Map m, int dx, int dy) {
    try {
      final java.awt.Rectangle r = m.getView().getVisibleRect();
      m.scroll(dx * Math.max(40, r.width / 5), dy * Math.max(40, r.height / 5));
      return true;
    }
    catch (Throwable t) {
      return false;
    }
  }

  /* ------------------------------------------------------------------ */
  /*  Partie                                                             */
  /* ------------------------------------------------------------------ */
  static boolean gameStarted() {
    try {
      return module().getGameState().isGameStarted();
    }
    catch (Throwable t) {
      return false;
    }
  }

  /** Action « Annuler » (undo) ou « Avancer » (lecture d'un journal) de Vassal */
  static Action loggerAction(boolean undo) {
    try {
      final BasicLogger log = module().getBasicLogger();
      if (log == null) return null;
      final Field f = BasicLogger.class.getDeclaredField(undo ? "undoAction" : "stepAction");
      f.setAccessible(true);
      return (Action) f.get(log);
    }
    catch (Throwable t) {
      return null;
    }
  }

  static boolean runAction(Action a) {
    if (a == null || !a.isEnabled()) return false;
    a.actionPerformed(new ActionEvent(module(), ActionEvent.ACTION_PERFORMED, "vassal-deck"));
    return true;
  }

  static boolean save() {
    if (!gameStarted()) return false;
    module().getGameState().saveGame();
    return true;
  }

  static boolean chatSend(String text) {
    final Chatter c = module().getChatter();
    if (c == null || text == null || text.isBlank()) return false;
    c.send(text.startsWith("*") ? text : "* " + text);
    return true;
  }

  /** Commande nommée (« Named Command ») et/ou raccourci clavier envoyé aux composants du module, comme une Global Hotkey */
  static boolean fire(String named, String keystroke) {
    KeyStroke ks = null;
    if (keystroke != null && !keystroke.isBlank()) {
      ks = KeyStroke.getKeyStroke(normalizeKeystroke(keystroke));
      if (ks == null) return false;
    }
    final String name = named == null || named.isBlank() ? null : named.trim();
    if (ks == null && name == null) return false;
    module().fireKeyStroke(new NamedKeyStroke(ks, name));
    return true;
  }

  /** « Ctrl+Shift+F » → « ctrl shift F » (format Swing) */
  static String normalizeKeystroke(String s) {
    final String[] parts = s.trim().split("[+\\s]+");
    final StringBuilder b = new StringBuilder();
    for (int k = 0; k < parts.length; k++) {
      String p = parts[k];
      if (p.isEmpty()) continue;
      final boolean last = k == parts.length - 1;
      if (!last) {
        p = p.toLowerCase()
          .replace("cmd", "meta").replace("command", "meta").replace("⌘", "meta")
          .replace("option", "alt").replace("opt", "alt").replace("⌥", "alt")
          .replace("control", "ctrl").replace("⌃", "ctrl").replace("maj", "shift").replace("⇧", "shift");
      }
      else p = p.length() == 1 ? p.toUpperCase() : p.toUpperCase().replace("ESC", "ESCAPE").replace("PGUP", "PAGE_UP").replace("PGDN", "PAGE_DOWN");
      if (b.length() > 0) b.append(' ');
      b.append(p);
    }
    return b.toString();
  }

  /* ------------------------------------------------------------------ */
  /*  Journal (fenêtre de discussion)                                    */
  /* ------------------------------------------------------------------ */
  private Document chatDoc;
  private int chatLen = -1;
  private final List<String> chatLines = new ArrayList<>();

  /** Les derniers messages de la fenêtre de discussion (les plus récents à la fin) */
  List<String> chat() {
    try {
      if (chatDoc == null) {
        final Chatter c = module().getChatter();
        final Field f = Chatter.class.getDeclaredField("doc");
        f.setAccessible(true);
        chatDoc = (Document) f.get(c);
      }
      final int len = chatDoc.getLength();
      if (len == chatLen) return chatLines;
      chatLen = len;
      final int from = Math.max(0, len - 6000);
      final String text = chatDoc.getText(from, len - from);
      chatLines.clear();
      for (final String line : text.split("\n")) {
        final String l = line.replace(' ', ' ').trim();
        if (!l.isEmpty()) chatLines.add(l);
      }
      if (from > 0 && !chatLines.isEmpty()) chatLines.remove(0); // première ligne coupée
      while (chatLines.size() > 60) chatLines.remove(0);
    }
    catch (Throwable t) {
      // pas de fenêtre de discussion
    }
    return chatLines;
  }

  /* ------------------------------------------------------------------ */
  /*  Listes pour l'inspecteur de propriétés                             */
  /* ------------------------------------------------------------------ */
  List<java.util.Map<String, Object>> piList(String what) {
    final List<java.util.Map<String, Object>> out = new ArrayList<>();
    switch (what) {
      case "buttons":
        for (final Btn b : buttons()) out.add(Json.obj("id", b.id, "name", b.name + (b.kind.isEmpty() || b.kind.equals(b.name) ? "" : " · " + b.kind), "group", b.group));
        break;
      case "turns":
        for (final Item it : turns()) out.add(Json.obj("id", it.id, "name", it.name));
        break;
      case "props":
        for (final Item it : props()) out.add(Json.obj("id", it.id, "name", it.name + " = " + ((GlobalProperty) it.ref).getPropertyValue(), "group", it.group));
        break;
      case "dice":
        for (final Item it : dice()) out.add(Json.obj("id", it.id, "name", it.name));
        break;
      case "maps":
        for (final Item it : maps()) out.add(Json.obj("id", it.id, "name", it.name));
        break;
      default:
        break;
    }
    return out;
  }
}
