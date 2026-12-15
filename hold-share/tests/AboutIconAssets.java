import java.awt.*;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/**
 * Writes the About card's icon as five native-size PNGs, one per density, from the same pixel
 * arithmetic the card used: the adaptive icon's 108dp canvas, the central 72dp of it, clipped to
 * the rounded square a launcher draws.
 *
 * Nothing here is scaled after the fact: each file is drawn at the size that density needs, so the
 * card shows exactly these pixels. The launcher icon and the 217 day aliases are not touched.
 */
public final class AboutIconAssets {
    /** dp size of the card's icon, and the density buckets Android asks for. */
    static final int SIZE_DP = 72;
    static final String[] BUCKETS = {"mdpi", "hdpi", "xhdpi", "xxhdpi", "xxxhdpi"};
    static final float[] SCALES = {1f, 1.5f, 2f, 3f, 4f};
    static final float CORNER = 0.225f;

    public static void main(String[] args) throws Exception {
        for (int i = 0; i < BUCKETS.length; i++) {
            int px = Math.round(SIZE_DP * SCALES[i]);
            BufferedImage tile = render(px);
            File dir = new File("res/drawable-" + BUCKETS[i]);
            dir.mkdirs();
            File out = new File(dir, "ic_about_card.png");
            ImageIO.write(tile, "png", out);
            System.out.println("wrote " + out + " (" + px + "px)");
        }
    }

    static BufferedImage render(int tile) throws Exception {
        int canvasPx = Math.round(tile * 108f / 72f);
        int offset = Math.round((canvasPx - tile) / 2f);
        BufferedImage image = new BufferedImage(tile, tile, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g.setClip(new RoundRectangle2D.Double(0, 0, tile, tile, tile * CORNER, tile * CORNER));
        g.setColor(Color.WHITE);
        g.fillRect(0, 0, tile, tile);
        g.translate(-offset, -offset);
        VectorRender.draw(g, "res/drawable/ic_vword_sat.xml", canvasPx / 2.0, canvasPx / 2.0, canvasPx);
        VectorRender.draw(g, "res/drawable/ic_vnum_01.xml", canvasPx / 2.0, canvasPx / 2.0, canvasPx);
        g.dispose();
        return image;
    }
}
