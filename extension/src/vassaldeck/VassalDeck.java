package vassaldeck;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.FlowLayout;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;

import javax.swing.BorderFactory;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSpinner;
import javax.swing.JTextField;
import javax.swing.SpinnerNumberModel;
import javax.swing.SwingUtilities;

import VASSAL.build.Buildable;
import VASSAL.build.GameModule;
import VASSAL.build.module.GameComponent;
import VASSAL.build.module.Plugin;
import VASSAL.command.Command;
import VASSAL.configure.IntConfigurer;
import VASSAL.configure.StringConfigurer;
import VASSAL.preferences.Prefs;
import VASSAL.tools.ArchiveWriter;

/**
 * Vassal Deck — extension « plugin » de Vassal 3.7+ qui relie n'importe quel module au plugin Stream Deck « Vassal Deck ».
 *
 * Installation : déposer VassalDeck.vmdx dans le dossier « plugins » de la configuration de Vassal
 *   macOS : ~/Library/Application Support/VASSAL/plugins/
 *   Windows : %APPDATA%\VASSAL\plugins\
 *   Linux : ~/.VASSAL/plugins/
 * Vassal le charge alors avec chaque module, avant même la construction du module ; init() est appelé à la fin.
 * Rien n'est écrit dans les modules (PluginElement) et rien n'est envoyé à l'adversaire en dehors des commandes
 * normales de Vassal (jets de dés, tour suivant, propriétés…), qui passent par le journal comme un clic.
 */
public class VassalDeck extends Plugin implements GameComponent {
  public static final String VERSION = "1.0.1";
  static final String PREF_CODE = "vassalDeckPairCode";
  static final String PREF_PORT = "vassalDeckPort";

  private Deck deck;
  private JButton statusButton;
  private StringConfigurer codePref;
  private IntConfigurer portPref;
  private boolean askedForCode;
  private JDialog dialog;
  private JTextField codeField;
  private JLabel dialogStatus;

  @Override
  public void addTo(Buildable parent) {
    // rien ici : le module n'est pas encore construit (voir init)
  }

  /** Appelé par Vassal quand le module et toutes ses extensions sont construits */
  @Override
  public void init() {
    final GameModule g = GameModule.getGameModule();
    if (g == null || deck != null) return;
    // dans l'éditeur de module, pas de Stream Deck
    if (g.getDataArchive() instanceof ArchiveWriter) return;
    try {
      g.getGameState().addGameComponent(this);
      initPrefs();
      deck = new Deck(this::showStatus);
      deck.bridge.configure(codePref.getValueString(), portValue());
      initToolbar(g);
      deck.start();
    }
    catch (Throwable t) {
      g.warn("Vassal Deck : " + t);
    }
  }

  private void initPrefs() {
    final Prefs prefs = Prefs.getGlobalPrefs();
    codePref = new StringConfigurer(PREF_CODE, T.t("Code d'appairage"), "");
    portPref = new IntConfigurer(PREF_PORT, T.t("Port"), 3016);
    prefs.addOption(T.t("Vassal Deck"), codePref);
    prefs.addOption(T.t("Vassal Deck"), portPref);
    codePref.addPropertyChangeListener(e -> reconfigure());
    portPref.addPropertyChangeListener(e -> reconfigure());
  }

  private int portValue() {
    final Object v = portPref.getValue();
    return v instanceof Integer ? (Integer) v : 3016;
  }

  private void reconfigure() {
    if (deck == null) return;
    deck.bridge.configure(codePref.getValueString(), portValue());
    deck.bridge.start();
  }

  private void initToolbar(GameModule g) {
    statusButton = new JButton(new Dot(Color.GRAY));
    statusButton.setFocusable(false);
    statusButton.setToolTipText(T.t("Vassal Deck"));
    statusButton.addActionListener(e -> openDialog());
    statusButton.setName("vassalDeckStatus");
    g.getToolBar().add(statusButton);
  }

  @Override
  public void setup(boolean gameStarting) {
    if (deck != null) deck.gameSetup();
  }

  @Override
  public Command getRestoreCommand() {
    return null;
  }

  /* ------------------------------------------------------------------ */
  /*  État de la liaison                                                 */
  /* ------------------------------------------------------------------ */
  static String statusText(Bridge.Status s, int port) {
    switch (s) {
      case READY: return T.t("Connecté au Stream Deck");
      case NO_PLUGIN: return T.t("Plugin Stream Deck introuvable (port %s). L'application Stream Deck est-elle ouverte avec le plugin Vassal Deck ?", port);
      case NO_CODE: return T.t("Saisissez le code d'appairage affiché dans les réglages d'une touche Vassal Deck.");
      case BAD_CODE: return T.t("Code d'appairage refusé par le plugin : vérifiez-le.");
      case BAD_PROOF: return T.t("Le plugin n'a pas prouvé qu'il connaît le code : connexion refusée.");
      case REPLACED: return T.t("Une autre fenêtre Vassal pilote le Stream Deck. Cliquez pour reprendre la main.");
      default: return T.t("Connexion au Stream Deck…");
    }
  }

  private void showStatus(Bridge.Status s) {
    final Color c;
    switch (s) {
      case READY: c = new Color(0x49, 0xc2, 0x6b); break;
      case NO_CODE:
      case BAD_CODE:
      case BAD_PROOF:
      case REPLACED: c = new Color(0xe0, 0xb4, 0x4c); break;
      case NO_PLUGIN: c = new Color(0xd9, 0x4f, 0x4f); break;
      default: c = Color.GRAY;
    }
    final String text = statusText(s, deck.bridge.port());
    if (statusButton != null) {
      statusButton.setIcon(new Dot(c));
      statusButton.setToolTipText("Vassal Deck — " + text);
    }
    if (dialogStatus != null) dialogStatus.setText("<html><body style='width:320px'>" + text + "</body></html>");
    // Le plugin Stream Deck répond mais le code manque : on le demande une fois par séance
    if ((s == Bridge.Status.NO_CODE || s == Bridge.Status.BAD_CODE) && !askedForCode) {
      askedForCode = true;
      GameModule.getGameModule().warn(T.t("Vassal Deck : code d'appairage requis (bouton Vassal Deck de la barre d'outils)."));
      openDialogWhenShown(0);
    }
  }

  /* ------------------------------------------------------------------ */
  /*  Fenêtre de réglage                                                 */
  /* ------------------------------------------------------------------ */
  /** La fenêtre de Vassal s'affiche après le chargement du module : on attend qu'elle soit visible (30 s au plus),
   *  puis que les fenêtres modales de Vassal (assistant de démarrage, nom et mot de passe…) soient fermées (10 min au plus).
   *  Ouverte par-dessus une fenêtre modale, la fenêtre Vassal Deck ne recevait ni clic ni frappe (bogue de la 1.0.0). */
  private void openDialogWhenShown(int tries) {
    final java.awt.Window w = GameModule.getGameModule().getPlayerWindow();
    if (((w == null || !w.isShowing()) && tries < 30) || (modalShowing() && tries < 600)) {
      final javax.swing.Timer t = new javax.swing.Timer(1000, e -> openDialogWhenShown(tries + 1));
      t.setRepeats(false);
      t.start();
      return;
    }
    SwingUtilities.invokeLater(() -> {
      openDialog();
      if (dialog != null) dialog.toFront();
    });
  }

  /** Une fenêtre modale (autre que la nôtre) est-elle ouverte dans Vassal ? */
  private boolean modalShowing() {
    for (java.awt.Window w : java.awt.Window.getWindows()) {
      if (w != dialog && w instanceof java.awt.Dialog && w.isShowing() && ((java.awt.Dialog) w).isModal()) return true;
    }
    return false;
  }

  private void focusCode() {
    SwingUtilities.invokeLater(() -> {
      if (codeField != null && codeField.getText().trim().isEmpty()) codeField.requestFocusInWindow();
    });
  }

  private void openDialog() {
    if (deck == null) return;
    if (deck.bridge.status() == Bridge.Status.REPLACED) {
      deck.bridge.start();
    }
    if (dialog != null) {
      dialog.setVisible(true);
      dialog.toFront();
      focusCode();
      return;
    }
    final GameModule g = GameModule.getGameModule();
    dialog = new JDialog(g.getPlayerWindow(), T.t("Réglages Vassal Deck"), false);
    // jamais bloquée par une fenêtre modale de Vassal : on doit pouvoir saisir le code même si l'une d'elles est ouverte
    dialog.setModalExclusionType(java.awt.Dialog.ModalExclusionType.APPLICATION_EXCLUDE);
    final JPanel form = new JPanel(new GridBagLayout());
    form.setBorder(BorderFactory.createEmptyBorder(12, 12, 6, 12));
    final GridBagConstraints c = new GridBagConstraints();
    c.insets = new Insets(4, 4, 4, 4);
    c.anchor = GridBagConstraints.WEST;

    final JTextField code = new JTextField(codePref.getValueString(), 14);
    codeField = code;
    final JSpinner port = new JSpinner(new SpinnerNumberModel(portValue(), 1024, 65535, 1));
    port.setEditor(new JSpinner.NumberEditor(port, "#"));
    dialogStatus = new JLabel();

    c.gridx = 0;
    c.gridy = 0;
    form.add(new JLabel(T.t("Code d'appairage")), c);
    c.gridx = 1;
    form.add(code, c);
    c.gridx = 0;
    c.gridy = 1;
    form.add(new JLabel(T.t("Port")), c);
    c.gridx = 1;
    form.add(port, c);
    c.gridx = 0;
    c.gridy = 2;
    c.gridwidth = 2;
    final JLabel help = new JLabel("<html><body style='width:320px;color:#777'>"
      + T.t("Le code se trouve dans l'application Stream Deck : réglages d'une touche Vassal Deck → Connexion Vassal.")
      + "</body></html>");
    form.add(help, c);
    c.gridy = 3;
    dialogStatus.setBorder(BorderFactory.createEmptyBorder(6, 0, 0, 0));
    form.add(dialogStatus, c);

    final JButton apply = new JButton(T.t("Appliquer"));
    apply.addActionListener(e -> {
      codePref.setValue(code.getText().trim());
      portPref.setValue(((Number) port.getValue()).intValue());
      try {
        Prefs.getGlobalPrefs().save();
      }
      catch (Exception ex) {
        // les préférences seront écrites à la fermeture de Vassal
      }
      reconfigure();
    });
    final JButton retry = new JButton(T.t("Reconnecter"));
    retry.addActionListener(e -> deck.bridge.start());
    final JButton close = new JButton(T.t("Fermer"));
    close.addActionListener(e -> dialog.setVisible(false));
    final JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT));
    buttons.add(retry);
    buttons.add(apply);
    buttons.add(close);

    dialog.getContentPane().setLayout(new BorderLayout());
    dialog.getContentPane().add(form, BorderLayout.CENTER);
    dialog.getContentPane().add(buttons, BorderLayout.SOUTH);
    dialog.getRootPane().setDefaultButton(apply);
    showStatus(deck.bridge.status());
    dialog.pack();
    dialog.setLocationRelativeTo(g.getPlayerWindow());
    dialog.setVisible(true);
    focusCode();
  }

  /** Pastille de couleur pour le bouton d'état */
  private static final class Dot implements Icon {
    private final Color color;

    Dot(Color color) {
      this.color = color;
    }

    @Override
    public void paintIcon(Component c, Graphics g0, int x, int y) {
      final Graphics2D g = (Graphics2D) g0.create();
      Face.hints(g);
      g.setColor(new Color(0x2a, 0x2f, 0x36));
      g.fillRoundRect(x, y, 22, 22, 6, 6);
      g.setColor(Color.WHITE);
      for (int r = 0; r < 2; r++) for (int col = 0; col < 3; col++) g.fillRoundRect(x + 3 + col * 6, y + 4 + r * 6, 4, 4, 1, 1);
      g.setColor(color);
      g.fillOval(x + 13, y + 13, 8, 8);
      g.dispose();
    }

    @Override
    public int getIconWidth() {
      return 22;
    }

    @Override
    public int getIconHeight() {
      return 22;
    }
  }
}
