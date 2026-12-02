package vassaldeck;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

import VASSAL.i18n.Resources;

/** Textes de l'extension : français si Vassal est en français, anglais sinon. */
final class T {
  private T() {
  }

  private static final Map<String, String> EN = new HashMap<>();

  static {
    EN.put("Vassal Deck", "Vassal Deck");
    EN.put("Code d'appairage", "Pairing code");
    EN.put("Port", "Port");
    EN.put("Connecté au Stream Deck", "Connected to the Stream Deck");
    EN.put("Connexion au Stream Deck…", "Connecting to the Stream Deck…");
    EN.put("Plugin Stream Deck introuvable (port %s). L'application Stream Deck est-elle ouverte avec le plugin Vassal Deck ?",
      "Stream Deck plugin not found (port %s). Is the Stream Deck app running with the Vassal Deck plugin?");
    EN.put("Saisissez le code d'appairage affiché dans les réglages d'une touche Vassal Deck.",
      "Enter the pairing code shown in the settings of any Vassal Deck key.");
    EN.put("Code d'appairage refusé par le plugin : vérifiez-le.", "Pairing code refused by the plugin: check it.");
    EN.put("Le plugin n'a pas prouvé qu'il connaît le code : connexion refusée.",
      "The plugin did not prove it knows the code: connection refused.");
    EN.put("Une autre fenêtre Vassal pilote le Stream Deck. Cliquez pour reprendre la main.",
      "Another Vassal window is driving the Stream Deck. Click to take over.");
    EN.put("Réglages Vassal Deck", "Vassal Deck settings");
    EN.put("Appliquer", "Apply");
    EN.put("Fermer", "Close");
    EN.put("Reconnecter", "Reconnect");
    EN.put("État", "Status");
    EN.put("Le code se trouve dans l'application Stream Deck : réglages d'une touche Vassal Deck → Connexion Vassal.",
      "Find the code in the Stream Deck app: settings of any Vassal Deck key → Vassal connection.");
    EN.put("Vassal Deck : connecté au Stream Deck.", "Vassal Deck: connected to the Stream Deck.");
    EN.put("Vassal Deck : code d'appairage requis (bouton Vassal Deck de la barre d'outils).",
      "Vassal Deck: pairing code required (Vassal Deck toolbar button).");
    EN.put("TOUR", "TURN");
    EN.put("Pas de partie", "No game");
    EN.put("introuvable", "not found");
    EN.put("Annuler", "Undo");
    EN.put("Avancer", "Step");
    EN.put("Enregistrer", "Save");
    EN.put("Page", "Page");
    EN.put("Note", "Note");
    EN.put("Zoom +", "Zoom +");
    EN.put("Zoom −", "Zoom −");
    EN.put("Journal", "Log");
    EN.put("Dés", "Dice");
    EN.put("Commande", "Command");
    EN.put("Carte", "Map");
    EN.put("Aucun message", "No message");
    EN.put("Barre d'outils", "Toolbar");
    EN.put("Menu", "Menu");
    EN.put("Défiler", "Pan");
    EN.put("Horizontal", "Horizontal");
    EN.put("Vertical", "Vertical");
    EN.put("Module", "Module");
    EN.put("Partie enregistrée", "Game saved");
    EN.put("Tour", "Turn");
    EN.put("Zoom", "Zoom");
    EN.put("Tableaux", "Charts");
    EN.put("Inventaire", "Inventory");
    EN.put("Notes", "Notes");
    EN.put("Pions", "Pieces");
    EN.put("Camps", "Sides");
    EN.put("Propriété", "Property");
  }

  /** Langue imposée par l'application Stream Deck (transmise par le plugin), sinon celle de Vassal */
  static volatile String forced;

  static boolean fr() {
    if (forced != null) return forced.startsWith("fr");
    // avant l'appairage : Vassal en français, ou système en français
    if ("fr".equals(Locale.getDefault().getLanguage())) return true;
    try {
      final Locale l = Resources.getLocale();
      return l != null && "fr".equals(l.getLanguage());
    }
    catch (Throwable t) {
      return false;
    }
  }

  static String t(String fr) {
    if (fr()) return fr;
    final String en = EN.get(fr);
    return en == null ? fr : en;
  }

  static String t(String fr, Object... args) {
    return String.format(t(fr), args);
  }
}
