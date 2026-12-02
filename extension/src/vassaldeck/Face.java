package vassaldeck;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.RenderingHints;
import java.awt.geom.Arc2D;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;

import javax.imageio.ImageIO;
import javax.swing.Icon;

/**
 * Face d'une touche Stream Deck (144 × 144 px, Java2D) rendue en PNG « data: » pour le plugin.
 * Le texte est dessiné dans l'image (le titre Stream Deck reste vide) pour pouvoir l'ajuster à la touche.
 */
final class Face {
  static final int S = 144;
  static final Color BG = new Color(0x1c, 0x21, 0x27);
  static final Color GOLD = new Color(0xe0, 0xb4, 0x4c);
  static final Color DIM_TEXT = new Color(0xb8, 0xc0, 0xc8);

  Color bg = BG;
  Color accent;
  String top;
  String main;
  String bottom;
  String small; // texte en petits caractères sur plusieurs lignes (journal)
  Image icon;
  String glyph;
  boolean dim;
  boolean big = true;

  Face bg(String hex) {
    final Color c = parseColor(hex);
    if (c != null) bg = c;
    return this;
  }

  static Color parseColor(String hex) {
    if (hex == null || !hex.matches("#[0-9a-fA-F]{6}")) return null;
    return new Color(Integer.parseInt(hex.substring(1), 16));
  }

  /* ------------------------------------------------------------------ */
  String dataUrl() {
    return toDataUrl(render(S));
  }

  static String toDataUrl(BufferedImage img) {
    try {
      final ByteArrayOutputStream out = new ByteArrayOutputStream();
      ImageIO.write(img, "png", out);
      return "data:image/png;base64," + Base64.getEncoder().encodeToString(out.toByteArray());
    }
    catch (Exception e) {
      return "";
    }
  }

  BufferedImage render(int size) {
    final BufferedImage img = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
    final Graphics2D g = img.createGraphics();
    hints(g);
    final float k = size / (float) S;
    g.scale(k, k);
    // fond : léger dégradé vers le bas
    g.setPaint(new GradientPaint(0, 0, bg.brighter(), 0, S, bg));
    g.fillRect(0, 0, S, S);
    if (accent != null) {
      g.setColor(accent);
      g.setStroke(new BasicStroke(6f));
      g.drawRect(3, 3, S - 6, S - 6);
    }

    final boolean hasMain = main != null && !main.isEmpty();
    final boolean hasPicture = icon != null || glyph != null;
    int topH = 0;
    if (top != null && !top.isEmpty()) {
      g.setColor(GOLD);
      topH = drawFitted(g, top.toUpperCase(), 8, 6, S - 16, 26, 20, 11, 1, true);
    }
    int bottomH = 0;
    if (bottom != null && !bottom.isEmpty()) {
      bottomH = 40;
    }
    final int areaTop = 6 + topH + (topH > 0 ? 2 : 0);
    final int areaBottom = S - 6 - (bottomH > 0 ? bottomH : 0);

    if (small != null) {
      g.setColor(Color.WHITE);
      drawFitted(g, small, 7, areaTop, S - 14, areaBottom - areaTop, 17, 11, 7, false);
    }
    else if (hasPicture && !hasMain) {
      final int h = areaBottom - areaTop;
      final int box = Math.min(S - 28, h - 4);
      final int x = (S - box) / 2;
      final int y = areaTop + (h - box) / 2;
      if (icon != null) {
        // icône sombre (les loupes de Vassal sont noires) : plaque claire derrière, sinon invisible sur fond sombre
        if (isDark(icon)) {
          final int[] r = fitted(icon, x, y, box);
          g.setColor(new Color(0xd8, 0xdd, 0xe3));
          g.fillRoundRect(r[0] - 10, r[1] - 10, r[2] + 20, r[3] + 20, 22, 22);
        }
        drawImage(g, icon, x, y, box);
      }
      else drawGlyph(g, glyph, x, y, box);
    }
    else if (hasMain) {
      if (hasPicture) {
        // image en filigrane derrière la valeur
        final Graphics2D w = (Graphics2D) g.create();
        w.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.22f));
        final int box = S - 40;
        if (icon != null) drawImage(w, icon, 20, 20, box);
        else drawGlyph(w, glyph, 20, 20, box);
        w.dispose();
      }
      g.setColor(Color.WHITE);
      // marge latérale de 12 px (sur 144) : une valeur courte (« Rain ») ne touche pas les bords de la touche
      drawFitted(g, main, 12, areaTop, S - 24, areaBottom - areaTop, big ? 64 : 30, 12, 4, true);
    }

    if (bottomH > 0) {
      g.setColor(Color.WHITE);
      drawFitted(g, bottom, 5, S - 6 - bottomH, S - 10, bottomH, 21, 11, 2, true);
    }

    if (dim) {
      g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.6f));
      g.setColor(Color.BLACK);
      g.fillRect(0, 0, S, S);
    }
    g.dispose();
    return img;
  }

  static void hints(Graphics2D g) {
    g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
    g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
    g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
    g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
    g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
    g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
  }

  /** Luminance moyenne des pixels opaques &lt; 0,3 */
  static boolean isDark(Image img) {
    if (!(img instanceof BufferedImage)) return false;
    final BufferedImage b = (BufferedImage) img;
    double sum = 0;
    int n = 0;
    for (int yy = 0; yy < b.getHeight(); yy++) {
      for (int xx = 0; xx < b.getWidth(); xx++) {
        final int argb = b.getRGB(xx, yy);
        if ((argb >>> 24) < 128) continue;
        final int r = (argb >> 16) & 255;
        final int gg = (argb >> 8) & 255;
        final int bb = argb & 255;
        sum += (0.2126 * r + 0.7152 * gg + 0.0722 * bb) / 255.0;
        n++;
      }
    }
    return n > 0 && sum / n < 0.3;
  }

  /** Position et taille de l'image une fois ajustée dans le cadre : { x, y, largeur, hauteur } */
  private static int[] fitted(Image img, int x, int y, int box) {
    final int w = img.getWidth(null);
    final int h = img.getHeight(null);
    double s = Math.min(box / (double) w, box / (double) h);
    final int longest = Math.max(w, h);
    if (longest < 64) s = Math.min(s, 64.0 / longest);
    final int dw = (int) Math.round(w * s);
    final int dh = (int) Math.round(h * s);
    return new int[] { x + (box - dw) / 2, y + (box - dh) / 2, dw, dh };
  }

  private static void drawImage(Graphics2D g, Image img, int x, int y, int box) {
    final int w = img.getWidth(null);
    final int h = img.getHeight(null);
    if (w <= 0 || h <= 0) return;
    // les icônes de Vassal sont souvent minuscules (16–24 px) : on ne les agrandit pas au-delà de 64 px, sinon floues
    double s = Math.min(box / (double) w, box / (double) h);
    final int longest = Math.max(w, h);
    if (longest < 64) s = Math.min(s, 64.0 / longest);
    final int dw = (int) Math.round(w * s);
    final int dh = (int) Math.round(h * s);
    g.drawImage(img, x + (box - dw) / 2, y + (box - dh) / 2, dw, dh, null);
  }

  /** Icône Swing (bouton de barre d'outils) → image */
  static Image fromIcon(Icon icon, java.awt.Component c) {
    if (icon == null || icon.getIconWidth() <= 0 || icon.getIconHeight() <= 0) return null;
    try {
      final BufferedImage img = new BufferedImage(icon.getIconWidth(), icon.getIconHeight(), BufferedImage.TYPE_INT_ARGB);
      final Graphics2D g = img.createGraphics();
      hints(g);
      icon.paintIcon(c, g, 0, 0);
      g.dispose();
      return img;
    }
    catch (Throwable t) {
      return null;
    }
  }

  /* ------------------------------------------------------------------ */
  /*  Texte ajusté à un cadre                                            */
  /* ------------------------------------------------------------------ */
  /**
   * Écrit le texte centré dans le cadre, sur maxLines lignes au plus, à la plus grande taille possible.
   * « | » ou un saut de ligne forcent un retour à la ligne.
   * @return hauteur utilisée
   */
  static int drawFitted(Graphics2D g, String text, int x, int y, int w, int h, int maxSize, int minSize, int maxLines, boolean bold) {
    if (text == null || text.isEmpty()) return 0;
    final String t = text.replace('|', '\n');
    for (int size = maxSize; size >= minSize; size--) {
      final Font f = new Font(Font.SANS_SERIF, bold ? Font.BOLD : Font.PLAIN, size);
      final FontMetrics fm = g.getFontMetrics(f);
      final List<String> lines = wrap(t, fm, w);
      final int lh = fm.getAscent() + fm.getDescent() - (size > 30 ? size / 8 : 0);
      if (lines.size() <= maxLines && lines.size() * lh <= h && fits(lines, fm, w)) {
        g.setFont(f);
        int yy = y + (h - lines.size() * lh) / 2 + fm.getAscent() - (size > 30 ? size / 16 : 0);
        if (h > 60 && maxLines > 1 && lines.size() * lh < h) yy = y + (h - lines.size() * lh) / 2 + fm.getAscent();
        for (final String line : lines) {
          g.drawString(line, x + (w - fm.stringWidth(line)) / 2, yy);
          yy += lh;
        }
        return Math.min(h, lines.size() * lh);
      }
    }
    // trop long : plus petite taille, lignes tronquées
    final Font f = new Font(Font.SANS_SERIF, bold ? Font.BOLD : Font.PLAIN, minSize);
    final FontMetrics fm = g.getFontMetrics(f);
    g.setFont(f);
    List<String> lines = wrap(t, fm, w);
    final int lh = fm.getAscent() + fm.getDescent();
    final int max = Math.max(1, Math.min(maxLines, h / lh));
    final boolean keepEnd = maxLines > 4; // journal : on garde les dernières lignes
    if (lines.size() > max) lines = keepEnd ? lines.subList(lines.size() - max, lines.size()) : lines.subList(0, max);
    int yy = y + fm.getAscent() + Math.max(0, (h - lines.size() * lh) / 2);
    for (String line : lines) {
      while (fm.stringWidth(line) > w && line.length() > 1) line = line.substring(0, line.length() - 2) + "…";
      g.drawString(line, x + (w - fm.stringWidth(line)) / 2, yy);
      yy += lh;
    }
    return Math.min(h, lines.size() * lh);
  }

  private static boolean fits(List<String> lines, FontMetrics fm, int w) {
    for (final String l : lines) if (fm.stringWidth(l) > w) return false;
    return true;
  }

  private static List<String> wrap(String text, FontMetrics fm, int w) {
    final List<String> out = new ArrayList<>();
    for (final String para : text.split("\n")) {
      final String[] words = para.trim().split("\\s+");
      StringBuilder line = new StringBuilder();
      for (final String word : words) {
        if (word.isEmpty()) continue;
        final String tryLine = line.length() == 0 ? word : line + " " + word;
        if (fm.stringWidth(tryLine) <= w || line.length() == 0) {
          line = new StringBuilder(tryLine);
        }
        else {
          out.add(line.toString());
          line = new StringBuilder(word);
        }
      }
      if (line.length() > 0) out.add(line.toString());
    }
    return out;
  }

  /* ------------------------------------------------------------------ */
  /*  Pictogrammes vectoriels (actions sans icône Vassal)                 */
  /* ------------------------------------------------------------------ */
  static void drawGlyph(Graphics2D g0, String name, int x, int y, int box) {
    final Graphics2D g = (Graphics2D) g0.create();
    g.translate(x, y);
    g.scale(box / 100.0, box / 100.0);
    g.setColor(Color.WHITE);
    g.setStroke(new BasicStroke(9f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
    switch (name == null ? "" : name) {
      case "undo": {
        g.draw(new Arc2D.Double(22, 26, 58, 52, 90, -250, Arc2D.OPEN));
        final Path2D p = new Path2D.Double();
        p.moveTo(30, 12);
        p.lineTo(50, 27);
        p.lineTo(30, 42);
        g.translate(-2, 0);
        g.fill(arrowHead(52, 27, 180));
        break;
      }
      case "step": {
        final Path2D p = new Path2D.Double();
        p.moveTo(20, 18);
        p.lineTo(64, 50);
        p.lineTo(20, 82);
        p.closePath();
        g.fill(p);
        g.fillRect(70, 18, 12, 64);
        break;
      }
      case "save": {
        g.draw(new RoundRectangle2D.Double(16, 16, 68, 68, 10, 10));
        g.fillRect(32, 16, 34, 22);
        g.fillRect(28, 56, 44, 28);
        break;
      }
      case "zoomIn":
      case "zoomOut": {
        g.drawOval(14, 14, 50, 50);
        g.drawLine(58, 58, 84, 84);
        g.drawLine(28, 39, 50, 39);
        if ("zoomIn".equals(name)) g.drawLine(39, 28, 39, 50);
        break;
      }
      case "up": g.fill(arrowHead(50, 26, 270)); g.drawLine(50, 34, 50, 80); break;
      case "down": g.fill(arrowHead(50, 74, 90)); g.drawLine(50, 20, 50, 66); break;
      case "left": g.fill(arrowHead(26, 50, 180)); g.drawLine(34, 50, 80, 50); break;
      case "right": g.fill(arrowHead(74, 50, 0)); g.drawLine(20, 50, 66, 50); break;
      case "dice": {
        g.draw(new RoundRectangle2D.Double(16, 16, 68, 68, 18, 18));
        for (final int[] p : new int[][] { { 34, 34 }, { 66, 34 }, { 50, 50 }, { 34, 66 }, { 66, 66 } }) g.fillOval(p[0] - 6, p[1] - 6, 12, 12);
        break;
      }
      case "turn": {
        final Path2D p = new Path2D.Double();
        p.moveTo(24, 14);
        p.lineTo(76, 14);
        p.lineTo(50, 50);
        p.closePath();
        p.moveTo(24, 86);
        p.lineTo(76, 86);
        p.lineTo(50, 50);
        p.closePath();
        g.draw(p);
        g.fillRect(36, 74, 28, 8);
        break;
      }
      case "command": {
        g.draw(new RoundRectangle2D.Double(10, 26, 80, 48, 14, 14));
        g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 26));
        final FontMetrics fm = g.getFontMetrics();
        g.drawString("⌘", 50 - fm.stringWidth("⌘") / 2, 60);
        break;
      }
      case "note": {
        final Path2D p = new Path2D.Double();
        p.moveTo(16, 20);
        p.lineTo(84, 20);
        p.lineTo(84, 66);
        p.lineTo(46, 66);
        p.lineTo(28, 84);
        p.lineTo(30, 66);
        p.lineTo(16, 66);
        p.closePath();
        g.draw(p);
        g.drawLine(30, 36, 70, 36);
        g.drawLine(30, 50, 60, 50);
        break;
      }
      case "pageNext":
      case "pagePrev": {
        g.draw(new RoundRectangle2D.Double(14, 24, 44, 52, 8, 8));
        g.draw(new RoundRectangle2D.Double(30, 16, 44, 52, 8, 8));
        g.fill(arrowHead("pageNext".equals(name) ? 86 : 14, 76, "pageNext".equals(name) ? 0 : 180));
        break;
      }
      case "log": {
        for (int k = 0; k < 4; k++) g.drawLine(18, 24 + k * 18, k == 3 ? 58 : 82, 24 + k * 18);
        break;
      }
      case "map": {
        final Path2D p = new Path2D.Double();
        p.moveTo(12, 24);
        p.lineTo(38, 14);
        p.lineTo(62, 24);
        p.lineTo(88, 14);
        p.lineTo(88, 76);
        p.lineTo(62, 86);
        p.lineTo(38, 76);
        p.lineTo(12, 86);
        p.closePath();
        g.draw(p);
        g.drawLine(38, 14, 38, 76);
        g.drawLine(62, 24, 62, 86);
        break;
      }
      case "property": {
        g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 46));
        final FontMetrics fm = g.getFontMetrics();
        g.drawString("±", 50 - fm.stringWidth("±") / 2, 66);
        break;
      }
      case "link": {
        g.draw(new RoundRectangle2D.Double(10, 36, 46, 28, 28, 28));
        g.draw(new RoundRectangle2D.Double(44, 36, 46, 28, 28, 28));
        break;
      }
      default: {
        g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 54));
        final FontMetrics fm = g.getFontMetrics();
        g.drawString("?", 50 - fm.stringWidth("?") / 2, 68);
      }
    }
    g.dispose();
  }

  private static Path2D arrowHead(double x, double y, double angleDeg) {
    final Path2D p = new Path2D.Double();
    p.moveTo(0, 0);
    p.lineTo(-22, -16);
    p.lineTo(-22, 16);
    p.closePath();
    final java.awt.geom.AffineTransform t = new java.awt.geom.AffineTransform();
    t.translate(x, y);
    t.rotate(Math.toRadians(angleDeg));
    p.transform(t);
    return p;
  }
}
