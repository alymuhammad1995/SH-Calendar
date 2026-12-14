import java.awt.*;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/**
 * The chosen icon at the two sizes he will see it: 512 as a study, 192 as the launcher draws it.
 * Composed from the shipped glyph files themselves, so what is here is what the app installs.
 */
public final class IconFinal {
    public static void main(String[] args) throws Exception {
        BufferedImage word = ImageIO.read(new File("res/drawable-xxxhdpi/ic_word_mon.png"));
        BufferedImage num = ImageIO.read(new File("res/drawable-xxxhdpi/ic_num_14.png"));
        for (int size : new int[]{512, 192}) {
            BufferedImage out = new BufferedImage(size, size, BufferedImage.TYPE_INT_RGB);
            Graphics2D g = out.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                    RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            g.setColor(new Color(0xFFE5E5EA));
            g.fillRect(0, 0, size, size);
            g.setColor(Color.WHITE);
            g.fill(new RoundRectangle2D.Float(0, 0, size, size, size * 0.224f, size * 0.224f));
            g.drawImage(word, 0, 0, size, size, null);
            g.drawImage(num, 0, 0, size, size, null);
            g.dispose();
            ImageIO.write(out, "png", new File("/downloads/icon-A-" + size + ".png"));
            System.out.println("wrote /downloads/icon-A-" + size + ".png");
        }
    }
}
