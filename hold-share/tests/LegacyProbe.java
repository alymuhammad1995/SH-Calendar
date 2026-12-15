import java.awt.*;
import java.awt.geom.Ellipse2D;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/** The legacy icon as an older launcher or a file manager draws it: the 48dp PNG, and the same
 *  thing inside the circle Android 8+ wraps a legacy icon in. */
public final class LegacyProbe {
    public static void main(String[] args) throws Exception {
        BufferedImage src = ImageIO.read(new File("res/mipmap-xxxhdpi/ic_launcher.png"));
        int big = 384;
        BufferedImage plain = new BufferedImage(big * 2 + 24, big, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = plain.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.setColor(new Color(0x30, 0x30, 0x34));
        g.fillRect(0, 0, plain.getWidth(), plain.getHeight());
        g.drawImage(src, 0, 0, big, big, null);

        // inside the circle a modern launcher puts behind a legacy icon
        BufferedImage circle = new BufferedImage(big, big, BufferedImage.TYPE_INT_RGB);
        Graphics2D cg = circle.createGraphics();
        cg.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        cg.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        cg.setColor(new Color(0x30, 0x30, 0x34));
        cg.fillRect(0, 0, big, big);
        cg.setClip(new Ellipse2D.Double(0, 0, big, big));
        cg.setColor(Color.WHITE);
        cg.fillRect(0, 0, big, big);
        int inset = big / 8;                     // the art sits inside the wrapper, as launchers do
        cg.drawImage(src, inset, inset, big - 2 * inset, big - 2 * inset, null);
        cg.dispose();
        g.drawImage(circle, big + 24, 0, null);
        g.dispose();
        ImageIO.write(plain, "png", new File("/downloads/legacy-icon-check.png"));
        System.out.println("wrote /downloads/legacy-icon-check.png");
    }
}
