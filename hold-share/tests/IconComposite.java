import java.awt.*;
import java.awt.geom.Ellipse2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/** The launcher icon exactly as the two glyph layers make it: on its tile, and under a round mask. */
public final class IconComposite {
    public static void main(String[] args) throws Exception {
        BufferedImage word = ImageIO.read(new File("res/drawable-xxxhdpi/ic_word_mon.png"));
        BufferedImage num = ImageIO.read(new File("res/drawable-xxxhdpi/ic_num_14.png"));
        int size = 288;

        // the tile, as Android before 8 draws it
        BufferedImage tile = new BufferedImage(576, 576, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = tile.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(new Color(0xFFE5E5EA));
        g.fillRect(0, 0, 576, 576);
        g.setColor(Color.WHITE);
        g.fill(new RoundRectangle2D.Float(48, 48, 480, 480, 108, 108));
        g.drawImage(word, 96, 96, 384, 384, null);
        g.drawImage(num, 96, 96, 384, 384, null);
        g.dispose();
        ImageIO.write(tile, "png", new File("/downloads/icon-shipped-tile-21614.png"));

        // the same thing under the round mask a launcher applies on Android 8 and later
        BufferedImage masked = new BufferedImage(576, 576, BufferedImage.TYPE_INT_RGB);
        Graphics2D m = masked.createGraphics();
        m.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        m.setColor(new Color(0xFFE5E5EA));
        m.fillRect(0, 0, 576, 576);
        BufferedImage adaptive = new BufferedImage(576, 576, BufferedImage.TYPE_INT_RGB);
        Graphics2D a = adaptive.createGraphics();
        a.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        a.setColor(Color.WHITE);
        a.fillRect(0, 0, 576, 576);
        // the glyphs live in the 108dp viewport: 72dp of content centred in it
        a.drawImage(word, 96, 96, 384, 384, null);
        a.drawImage(num, 96, 96, 384, 384, null);
        a.dispose();
        m.setClip(new Ellipse2D.Float(48, 48, 480, 480));
        m.drawImage(adaptive, 48, 48, 480, 480, null);
        m.dispose();
        ImageIO.write(masked, "png", new File("/downloads/icon-shipped-masked-21614.png"));

        // and at the size a launcher actually draws, to judge legibility
        BufferedImage small = new BufferedImage(288, 288, BufferedImage.TYPE_INT_RGB);
        Graphics2D s = small.createGraphics();
        s.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        s.drawImage(masked, 0, 0, 288, 288, null);
        s.dispose();
        ImageIO.write(small, "png", new File("/downloads/icon-shipped-small-21614.png"));
        System.out.println("done");
    }
}
