import com.davidredz.dotos.*;
import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.*;
import javax.imageio.ImageIO;

/** Dibuja la misma Ui en el PC, con datos de ejemplo e iniciales en lugar de los iconos reales. */
public class Preview implements G {
    final Graphics2D g;
    boolean light;
    final Font[] fonts = new Font[3];
    final Map<String, String> initials = new HashMap<String, String>();

    Preview(Graphics2D g) throws Exception {
        this.g = g;
        fonts[0] = new Font("SansSerif", Font.PLAIN, 12);
        fonts[1] = Font.createFont(Font.TRUETYPE_FONT, new File("assets/doto900.ttf"));
        fonts[2] = Font.createFont(Font.TRUETYPE_FONT, new File("assets/doto700.ttf"));
    }
    void c(int argb) { g.setColor(new Color(argb, true)); }
    Shape box(float x, float y, float w, float h, float r) { return new RoundRectangle2D.Float(x, y, w, h, 2 * r, 2 * r); }
    public void rect(float x, float y, float w, float h, float r, int color) { c(color); g.fill(box(x, y, w, h, r)); }
    public void stroke(float x, float y, float w, float h, float r, int color, float width, boolean dashed) {
        c(color);
        g.setStroke(dashed ? new BasicStroke(width, 0, 0, 10, new float[] {5, 4}, 0) : new BasicStroke(width));
        g.draw(box(x, y, w, h, r));
    }
    public void circle(float cx, float cy, float r, int color) { c(color); g.fill(new Ellipse2D.Float(cx - r, cy - r, 2 * r, 2 * r)); }
    public void line(float a, float b, float d, float e, int color, float width) {
        c(color); g.setStroke(new BasicStroke(width)); g.draw(new Line2D.Float(a, b, d, e));
    }
    public void text(String s, float x, float y, float size, int font, int color) {
        c(color); g.setFont(fonts[font].deriveFont(size)); g.drawString(s, x, y);
    }
    public float measure(String s, float size, int font) {
        return (float) fonts[font].deriveFont(size).getStringBounds(s, g.getFontRenderContext()).getWidth();
    }
    public void icon(String pkg, float x, float y, float size) {
        String s = initials.get(pkg);
        text(s, x + size / 2 - measure(s, 30, DOT) / 2, y + size / 2 + 11, 30, DOT, light ? 0xFF141416 : 0xFFF4F4F4);
    }

    public static void main(String[] args) throws Exception {
        BufferedImage img = new BufferedImage(1920, 1080, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
        g.scale(1920.0 / Ui.WIDTH, 1080.0 / Ui.HEIGHT);
        Preview p = new Preview(g);
        Ui.State s = new Ui.State();
        s.name = "David";
        s.weather = "19°C"; s.network = "Wi-Fi"; s.wifiBars = 3; s.ping = "Ping 12 ms"; s.ram = "0.8 GB";
        s.screenTime = "3h 45m"; s.screenNote = "Límite 4h"; s.screenRatio = 0.94f;
        s.storage = "3.2 GB"; s.storageNote = "de 8 GB en total"; s.storageRatio = 0.6f;
        String[][] apps = {{"YT", "YouTube"}, {"NF", "Netflix"}, {"PV", "Prime Video"}, {"SP", "Spotify"},
                {"D+", "Disney+"}, {"MX", "Max"}, {"TW", "Twitch"}};
        for (String[] a : apps) { p.initials.put(a[0], a[0]); s.apps.add(a[0]); s.labels.add(a[1]); }
        s.inputs.add("HDMI 1"); s.inputs.add("HDMI 2"); s.inputs.add("HDMI 3");
        s.timer = "Apagar";
        Ui.draw(p, s);
        ImageIO.write(img, "png", new File("preview/vista-previa.png"));
        s.light = p.light = true;
        s.themeMode = "Claro";
        Ui.draw(p, s);
        ImageIO.write(img, "png", new File("preview/vista-previa-claro.png"));
    }
}
