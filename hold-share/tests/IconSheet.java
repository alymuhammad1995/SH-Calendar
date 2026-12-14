import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/** Renders the settings icon set from the shipped vector files, side by side on one sheet. */
public final class IconSheet {
    public static void main(String[] args) throws Exception {
        String[] names = {"gear", "theme", "font", "weight", "calendar", "numbers", "language",
                "pin", "data", "info", "crescent", "warning", "bell"};
        int cell = 150, cols = 5, rows = (names.length + cols - 1) / cols;
        BufferedImage img = new BufferedImage(cell * cols, cell * rows, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g.setColor(Color.WHITE);
        g.fillRect(0, 0, img.getWidth(), img.getHeight());
        g.setColor(new Color(0x22000000, true));
        for (int i = 0; i < names.length; i++) {
            int cx = (i % cols) * cell + cell / 2, cy = (i / cols) * cell + cell / 2;
            VectorRender.draw(g, "res/drawable/ic_set_" + names[i] + ".xml", cx, cy - 10, 96);
            g.setColor(new Color(0x66000000, true));
            g.setFont(new Font("DejaVu Sans", Font.PLAIN, 13));
            FontMetrics fm = g.getFontMetrics();
            g.drawString(names[i], cx - fm.stringWidth(names[i]) / 2, cy + 62);
            g.setColor(new Color(0x22000000, true));
        }
        g.dispose();
        ImageIO.write(img, "png", new File(args[0]));
        System.out.println("wrote " + args[0] + " " + img.getWidth() + "x" + img.getHeight());
    }
}
