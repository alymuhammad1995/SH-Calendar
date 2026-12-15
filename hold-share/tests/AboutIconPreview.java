import java.awt.*;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/**
 * The application's own adaptive icon as the About card now draws it: the white date tile with the
 * weekday word and the day number, from res/mipmap-anydpi-v26/ic_launcher.xml, clipped to the same
 * rounded corner the card uses, on the black theme's card.
 */
public final class AboutIconPreview {
    public static void main(String[] args) throws Exception {
        int px = 216;                  // 72dp at 3x
        int pad = 36;
        BufferedImage out = new BufferedImage(px + pad * 2, px + pad * 2, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = out.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(new Color(0x0E0E10));            // the black theme's card
        g.fillRect(0, 0, out.getWidth(), out.getHeight());

        // the adaptive icon: background layer fills the 108dp canvas, foreground draws over it
        Shape clip = new RoundRectangle2D.Double(pad, pad, px, px, px * 22.0 / 48.0, px * 22.0 / 48.0);
        Shape old = g.getClip();
        g.setClip(clip);
        g.setColor(Color.WHITE);                    // @drawable/ic_cal_bg
        g.fillRect(pad, pad, px, px);
        VectorRender.draw(g, "res/drawable/ic_vword_sat.xml", pad + px / 2.0, pad + px / 2.0, px);
        VectorRender.draw(g, "res/drawable/ic_vnum_01.xml", pad + px / 2.0, pad + px / 2.0, px);
        g.setClip(old);
        g.dispose();
        ImageIO.write(out, "png", new File("/downloads/about-icon-21618.png"));
        System.out.println("wrote /downloads/about-icon-21618.png " + out.getWidth() + "x" + out.getHeight());
    }
}
