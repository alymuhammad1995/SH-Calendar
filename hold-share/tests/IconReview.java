import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/**
 * The review sheet: the app's icons drawn from their own vector files, at a large size so the
 * shape can be judged, and again at the sizes the app actually draws them, so the smallest real
 * size can be judged too. Rendered at three times the size and scaled down.
 *
 * Usage: IconReview <out.png> <background RRGGBB> <label ink RRGGBB> [ui|marks]
 */
public final class IconReview {

    static final String[][] UI = {
            {"ic_set_gear", "gear"},
            {"ic_set_theme", "theme"},
            {"ic_set_font", "font"},
            {"ic_set_numbers", "numbers"},
            {"ic_set_weight", "text size"},
            {"ic_set_calendar", "calendar"},
            {"ic_set_language", "language"},
            {"ic_set_crescent", "sighting"},
            {"ic_set_bell", "reminders"},
            {"ic_set_pin", "location"},
            {"ic_set_data", "data"},
            {"ic_set_info", "about"},
            {"ic_set_warning", "warning"},
            {"ic_search", "search"},
            {"ic_share", "share"},
            {"ic_x", "remove"},
            {"ic_check", "selected"},
    };

    // the app's own marks, each on the ground it is drawn on in the app
    static final String[][] MARKS = {
            {"ic_logo", "about mark", "FFFFFF"},
            {"card_crescent", "share card crescent", "16302B"},
            {"ic_stat_reminder", "notification", "16302B"},
    };

    public static void main(String[] args) throws Exception {
        String out = args[0];
        int bg = (int) Long.parseLong(args[1], 16);
        int ink = (int) Long.parseLong(args[2], 16);
        boolean marks = args.length > 3 && args[3].equals("marks");
        String[][] set = marks ? MARKS : UI;

        int size = marks ? 150 : 108, cell = 190, cols = marks ? 3 : 6, ss = 3;
        int cellH = marks ? 220 : 232;
        int rows = (set.length + cols - 1) / cols;
        int w = cell * cols, h = cellH * rows;

        BufferedImage big = new BufferedImage(w * ss, h * ss, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = big.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g.scale(ss, ss);
        g.setColor(new Color(bg, false));
        g.fillRect(0, 0, w, h);

        for (int i = 0; i < set.length; i++) {
            int col = i % cols, row = i / cols;
            int cx = col * cell + cell / 2;
            int top = row * cellH;
            if (marks) {
                g.setColor(new Color((int) Long.parseLong(set[i][2], 16), false));
                g.fillRect(col * cell + 12, top + 12, cell - 24, cell - 40);
            }
            VectorRender.draw(g, "res/drawable/" + set[i][0] + ".xml", cx, top + (marks ? 84 : 74), size);
            g.setColor(new Color(ink, false));
            g.setFont(new Font("DejaVu Sans", Font.PLAIN, 15));
            FontMetrics fm = g.getFontMetrics();
            String label = set[i][1];
            g.drawString(label, cx - fm.stringWidth(label) / 2, top + (marks ? 170 : 168));
            if (!marks) {
                // the sizes the app really draws: 20dp in a settings row, 16dp for the small marks
                VectorRender.draw(g, "res/drawable/" + set[i][0] + ".xml", cx - 18, top + 198, 20);
                VectorRender.draw(g, "res/drawable/" + set[i][0] + ".xml", cx + 16, top + 198, 16);
            }
        }
        g.dispose();

        BufferedImage small = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        Graphics2D d = small.createGraphics();
        d.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        d.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        d.drawImage(big, 0, 0, w, h, null);
        d.dispose();
        ImageIO.write(small, "png", new File(out));
        System.out.println("wrote " + out + " " + w + "x" + h);
    }
}
