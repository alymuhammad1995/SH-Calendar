import java.awt.*;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/**
 * The About card's icon as 2.16.21 draws it: the adaptive icon's central 72dp, which is the crop a
 * launcher shows, inside a rounded square of 22.5% of the width, on the black theme's card.
 */
public final class AboutIconPreview {
    public static void main(String[] args) throws Exception {
        int size = 216;                       // 72dp at 3x
        int pad = 36;
        float corner = 0.225f;
        BufferedImage out = new BufferedImage(size + pad * 2, size + pad * 2, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = out.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(new Color(0x0E0E10));      // the black theme's card
        g.fillRect(0, 0, out.getWidth(), out.getHeight());

        Shape clip = new RoundRectangle2D.Double(pad, pad, size, size, size * corner, size * corner);
        Shape old = g.getClip();
        g.setClip(clip);
        g.setColor(Color.WHITE);              // @drawable/ic_cal_bg
        g.fillRect(pad, pad, size, size);
        // the canvas is 108dp; the visible 72dp fills the icon, so the canvas is drawn 1.5x larger
        // and shifted by 18dp, exactly as the app's bitmap does
        double canvas = size * 108.0 / 72.0;
        double offset = pad - 18.0 * size / 72.0;
        VectorRender.draw(g, "res/drawable/ic_vword_sat.xml",
                offset + canvas / 2.0, offset + canvas / 2.0, canvas);
        VectorRender.draw(g, "res/drawable/ic_vnum_01.xml",
                offset + canvas / 2.0, offset + canvas / 2.0, canvas);
        g.setClip(old);
        g.dispose();
        ImageIO.write(out, "png", new File("/downloads/about-icon-21621.png"));
        System.out.println("wrote /downloads/about-icon-21621.png");
    }
}
