package testharness;

import java.awt.Component;
import java.awt.Container;
import java.awt.Point;
import java.awt.Robot;
import java.awt.Window;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import javax.swing.AbstractButton;
import javax.swing.JDialog;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import VASSAL.build.GameModule;
import VASSAL.build.module.Plugin;

/** Reproduit le cas de Paul : une fenêtre modale de VASSAL est ouverte quand la fenêtre Vassal Deck apparaît.
 *  Le robot clique dans le champ du code et tape « AB » : on lit ensuite ce que contient le champ. */
public class ModalTest extends Plugin {
  @Override
  public void init() {
    final Timer clicker = new Timer(700, e -> {
      for (Window w : Window.getWindows()) {
        if (w instanceof JDialog && w.isShowing()) {
          final String title = ((JDialog) w).getTitle();
          if (title != null && (title.startsWith("Réglages Vassal") || title.contains("Blocker"))) continue;
          if (!click(w, "Finish") && !click(w, "Terminer") && !click(w, "OK")) click(w, "No");
        }
      }
    });
    clicker.start();
    later(2500, () -> {
      final GameModule g = GameModule.getGameModule();
      g.getPlayerWindow().setVisible(true);
      g.getPrefs().setValue("RealName", "Paul");
      g.getPrefs().setValue("SecretName", "test");
      if (!g.getGameState().isGameStarted()) g.getGameState().setup(true);
    });
    if (!Boolean.getBoolean("harness.noBlocker")) later(6000, () -> {
      final JDialog b = new JDialog(GameModule.getGameModule().getPlayerWindow(), "Blocker", true);
      b.setSize(300, 120);
      b.setLocation(20, 20);
      SwingUtilities.invokeLater(() -> b.setVisible(true));
      System.err.println("TESTHARNESS: modal blocker shown");
    });
    if (Boolean.getBoolean("harness.plain")) later(7000, () -> {
      final JDialog d = new JDialog(GameModule.getGameModule().getPlayerWindow(), "Plain Vassal Deck", false);
      d.getContentPane().add(new JTextField(14));
      d.pack();
      d.setLocation(600, 300);
      d.setVisible(true);
      for (Window w : Window.getWindows()) if (w.isShowing() && title(w).equals("Réglages Vassal Deck")) w.setVisible(false);
    });
    later(8000, () -> {
      boolean open = false;
      for (Window w : Window.getWindows()) if (w.isShowing() && title(w).startsWith("Réglages Vassal")) open = true;
      if (!open) for (Window w : Window.getWindows()) if (w.isShowing()) clickNamed(w, "vassalDeckStatus");
      System.err.println("TESTHARNESS: dialog already open=" + open);
    });
    later(10000, () -> new Thread(() -> {
      try {
        final JTextField[] f = new JTextField[1];
        SwingUtilities.invokeAndWait(() -> {
          final String target = System.getProperty("harness.target", "Réglages Vassal");
          for (Window w : Window.getWindows()) if (w.isShowing() && title(w).startsWith(target)) f[0] = find(w);
        });
        if (f[0] == null) { System.err.println("TESTHARNESS: RESULT no field"); System.exit(3); }
        SwingUtilities.invokeAndWait(() -> {
          for (Window w : Window.getWindows()) if (w.isShowing() && w instanceof java.awt.Dialog)
            System.err.println("TESTHARNESS: MODALINFO " + title(w) + " modality=" + ((java.awt.Dialog) w).getModalityType() + " excl=" + w.getModalExclusionType() + " owner=" + (w.getOwner() == null ? null : w.getOwner().getClass().getSimpleName()));
          System.err.println("TESTHARNESS: TOOLKIT supports app-excl=" + java.awt.Toolkit.getDefaultToolkit().isModalExclusionTypeSupported(java.awt.Dialog.ModalExclusionType.APPLICATION_EXCLUDE) + " toolkit-excl=" + java.awt.Toolkit.getDefaultToolkit().isModalExclusionTypeSupported(java.awt.Dialog.ModalExclusionType.TOOLKIT_EXCLUDE));
        });
        SwingUtilities.invokeAndWait(() -> {
          final Window win = SwingUtilities.getWindowAncestor(f[0]);
          try {
            final java.lang.reflect.Method m = Window.class.getDeclaredMethod("isModalBlocked");
            m.setAccessible(true);
            System.err.println("TESTHARNESS: BLOCKED=" + m.invoke(win));
          }
          catch (Exception ex) {
            System.err.println("TESTHARNESS: BLOCKED=? " + ex);
          }
          win.toFront();
          f[0].requestFocusInWindow();
        });
        final Point p = f[0].getLocationOnScreen();
        System.err.println("TESTHARNESS: field at " + p + " size " + f[0].getSize() + " win " + SwingUtilities.getWindowAncestor(f[0]).getBounds());
        final Robot r = new Robot();
        r.delay(800);
        for (int k : new int[] {KeyEvent.VK_A, KeyEvent.VK_B}) {
          r.keyPress(KeyEvent.VK_SHIFT); r.keyPress(k); r.keyRelease(k); r.keyRelease(KeyEvent.VK_SHIFT);
          r.delay(150);
        }
        r.delay(800);
        final String[] out = new String[2];
        SwingUtilities.invokeAndWait(() -> { out[0] = f[0].getText(); out[1] = String.valueOf(f[0].isFocusOwner());
          final java.awt.KeyboardFocusManager k = java.awt.KeyboardFocusManager.getCurrentKeyboardFocusManager();
          System.err.println("TESTHARNESS: focusOwner=" + (k.getFocusOwner() == null ? null : k.getFocusOwner().getClass().getSimpleName()) + " active=" + (k.getActiveWindow() == null ? null : title(k.getActiveWindow())) + " ptr=" + java.awt.MouseInfo.getPointerInfo().getLocation() + " showing=" + f[0].isShowing() + " enabled=" + f[0].isEnabled() + " editable=" + f[0].isEditable());
        });
        System.err.println("TESTHARNESS: RESULT field=[" + out[0] + "] focus=" + out[1]);
      }
      catch (Exception ex) {
        ex.printStackTrace();
      }
      System.exit(0);
    }).start());
  }

  private static void later(int ms, Runnable run) {
    final Timer t = new Timer(ms, e -> run.run());
    t.setRepeats(false);
    t.start();
  }

  private static String title(Window w) {
    final String t = w instanceof JDialog ? ((JDialog) w).getTitle() : w instanceof java.awt.Frame ? ((java.awt.Frame) w).getTitle() : null;
    return t == null ? "" : t;
  }

  private static JTextField find(Container c) {
    for (Component comp : c.getComponents()) {
      if (comp instanceof JTextField && !(comp instanceof javax.swing.JFormattedTextField)) return (JTextField) comp;
      if (comp instanceof Container) {
        final JTextField f = find((Container) comp);
        if (f != null) return f;
      }
    }
    return null;
  }

  private static boolean clickNamed(Container c, String name) {
    for (Component comp : c.getComponents()) {
      if (comp instanceof AbstractButton && name.equals(comp.getName())) { ((AbstractButton) comp).doClick(); return true; }
      if (comp instanceof Container && clickNamed((Container) comp, name)) return true;
    }
    return false;
  }

  private static boolean click(Container c, String text) {
    for (Component comp : c.getComponents()) {
      if (comp instanceof AbstractButton && text.equals(((AbstractButton) comp).getText()) && comp.isEnabled()) { ((AbstractButton) comp).doClick(); return true; }
      if (comp instanceof Container && click((Container) comp, text)) return true;
    }
    return false;
  }
}
