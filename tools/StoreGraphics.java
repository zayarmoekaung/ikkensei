// Draws the Google Play icon (512×512) and feature graphic (1024×500) from the same
// keycap as app/src/main/res/drawable/ic_launcher_foreground.xml.
// Run: java tools/StoreGraphics.java docs/store   (needs the Myanmar Text font, which Windows has)
import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

public class StoreGraphics {
    static final Color BRAND = new Color(0x5B6EE1), DARK = new Color(0x3B4BB8);

    public static void main(String[] args) throws Exception {
        File out = new File(args.length > 0 ? args[0] : ".");
        out.mkdirs();

        // Icon: the 72-unit visible part of the 108-unit adaptive icon fills the square.
        BufferedImage icon = image(512, 512);
        Graphics2D g = pen(icon);
        g.setColor(BRAND);
        g.fillRect(0, 0, 512, 512);
        keycap(g, 256, 256, 512 / 72.0);
        ImageIO.write(icon, "png", new File(out, "icon-512.png"));

        // Feature graphic: keycap on the left, name and promise on the right.
        BufferedImage feature = image(1024, 500);
        g = pen(feature);
        g.setPaint(new GradientPaint(0, 0, BRAND, 1024, 500, DARK.brighter()));
        g.fillRect(0, 0, 1024, 500);
        keycap(g, 215, 250, 5.4);
        g.setColor(Color.WHITE);
        g.setFont(new Font("Segoe UI Semibold", Font.PLAIN, 92));
        g.drawString("Ikkensei", 430, 205);
        g.setFont(new Font("Myanmar Text", Font.PLAIN, 40));
        g.drawString("မြန်မာ ကီးဘုတ်", 434, 280);
        g.setFont(new Font("Segoe UI", Font.PLAIN, 34));
        g.setColor(new Color(255, 255, 255, 225));
        g.drawString("No internet permission. Ever.", 434, 350);
        g.setFont(new Font("Segoe UI", Font.PLAIN, 28));
        g.setFont(new Font("Dialog", Font.PLAIN, 28)); // Dialog falls back to fonts with 日本語 and 中文
        g.drawString("Burmese · 日本語 · 中文 · English", 434, 405);
        ImageIO.write(feature, "png", new File(out, "feature-graphic.png"));
        System.out.println("Wrote " + new File(out, "icon-512.png") + " and feature-graphic.png");
    }

    static BufferedImage image(int w, int h) { return new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB); }

    static Graphics2D pen(BufferedImage img) {
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        return g;
    }

    /** The launcher icon's keycap (108-unit space, centre 54,54) centred on (cx, cy). */
    static void keycap(Graphics2D g0, double cx, double cy, double scale) {
        Graphics2D g = (Graphics2D) g0.create();
        g.translate(cx, cy);
        g.scale(scale, scale);
        g.translate(-54, -54);
        g.setColor(DARK);
        g.fill(new RoundRectangle2D.Double(32, 35, 44, 44, 20, 20));
        g.setColor(Color.WHITE);
        g.fill(new RoundRectangle2D.Double(32, 30, 44, 42, 20, 20));
        g.setColor(DARK);
        g.setStroke(new BasicStroke(4, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        // က: two clockwise loops of radius 8, as in the icon's path.
        g.draw(arc(46.3, 50.98, 41.4, 57.3, 51.2, 57.3));
        g.draw(arc(61.62, 51.06, 54.4, 47.6, 58, 58.2));
        g.dispose();
    }

    /** Clockwise (on screen) arc around (cx, cy) from one point to another. */
    static Path2D arc(double cx, double cy, double x0, double y0, double x1, double y1) {
        double a0 = Math.atan2(y0 - cy, x0 - cx), a1 = Math.atan2(y1 - cy, x1 - cx);
        while (a1 <= a0) a1 += 2 * Math.PI;
        double r = Math.hypot(x0 - cx, y0 - cy);
        Path2D p = new Path2D.Double();
        int n = 96;
        for (int i = 0; i <= n; i++) {
            double a = a0 + (a1 - a0) * i / n;
            if (i == 0) p.moveTo(cx + r * Math.cos(a), cy + r * Math.sin(a));
            else p.lineTo(cx + r * Math.cos(a), cy + r * Math.sin(a));
        }
        return p;
    }
}
