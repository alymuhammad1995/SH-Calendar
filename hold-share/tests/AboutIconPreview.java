import java.awt.*;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/**
 * What the About card's icon will be: the date card the launcher shows, drawn from the app's own
 * vector files at the size the card asks for, on the black theme's card.
 */
public final class AboutIconPreview {
    public static void main(String[] args) throws Exception {
        int px = 216;                 // 72dp at 3x
        int pad = 36;
        BufferedImage out = new BufferedImage(px + pad * 2, px + pad * 2, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = out.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(new Color(0x0E0E10));           // the black theme's card
        g.fillRect(0, 0, out.getWidth(), out.getHeight());

        // the tile: a white rounded square, 22dp of 48dp corner radius
        g.setColor(Color.WHITE);
        double r = px * 22.0 / 48.0;
        g.fill(new RoundRectangle2D.Double(pad, pad, px, px, r, r));

        VectorRender.draw(g, "res/drawable/ic_lword_sat.xml", pad + px / 2.0, pad + px / 2.0, px);
        VectorRender.draw(g, "res/drawable/ic_lnum_01.xml", pad + px / 2.0, pad + px / 2.0, px);
        g.dispose();
        ImageIO.write(out, "png", new File("/downloads/about-icon-preview.png"));
        System.out.println("wrote /downloads/about-icon-preview.png " + out.getWidth() + "x" + out.getHeight());
    }
}
