import java.awt.*;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/**
 * The About card's icon, drawn by the same steps the app now uses: composite the adaptive icon on
 * its own 108dp canvas in pixels, crop the central 72dp, clip a rounded square. Rendered at the
 * card size, at 48dp and at 96dp, on transparency so the content can be measured, and on the black
 * card so it can be looked at.
 */
public final class AboutIconPreview {
    static final int SCALE = 4;          // pixels per dp in the renders
    static final float CORNER = 0.225f;  // the rounded square, as a share of the width

    public static void main(String[] args) throws Exception {
        int[] dp = {72, 48, 96};
        String[] names = {"72", "48", "96"};
        BufferedImage sheet = null;
        for (int i = 0; i < dp.length; i++) {
            BufferedImage tile = render(dp[i]);
            ImageIO.write(tile, "png", new File("/downloads/about-icon-" + names[i] + ".png"));
            if (sheet == null) {
                sheet = new BufferedImage(4 * (96 * SCALE + 32), 96 * SCALE + 32, BufferedImage.TYPE_INT_RGB);
                Graphics2D sg = sheet.createGraphics();
                sg.setColor(new Color(0x0E0E10));
                sg.fillRect(0, 0, sheet.getWidth(), sheet.getHeight());
                sg.dispose();
            }
            Graphics2D g = sheet.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.drawImage(tile, i * (96 * SCALE + 32) + 16, 16, null);
            g.dispose();
            System.out.println("wrote /downloads/about-icon-" + names[i] + ".png (" + tile.getWidth() + "px)");
        }
        ImageIO.write(sheet, "png", new File("/downloads/about-icon-sizes.png"));
        System.out.println("wrote /downloads/about-icon-sizes.png");
    }

    /** One tile: the app's own steps, on a transparent background. */
    static BufferedImage render(int sizeDp) throws Exception {
        int tile = sizeDp * SCALE;
        int canvasPx = Math.round(tile * 108f / 72f);
        int offset = Math.round((canvasPx - tile) / 2f);
        BufferedImage image = new BufferedImage(tile, tile, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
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
