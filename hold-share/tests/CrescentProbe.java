import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/** Where does the harness actually put the crescent's ink? */
public final class CrescentProbe {
    public static void main(String[] args) throws Exception {
        BufferedImage img = new BufferedImage(400, 200, BufferedImage.TYPE_INT_ARGB);
        java.awt.Graphics2D g = img.createGraphics();
        ShareCardRender.Java2DPainter p = new ShareCardRender.Java2DPainter(g);
        p.crescent(200f, 100f, 30f, 0xFFFFFFFF);
        g.dispose();
        int first = -1, last = -1, top = -1, bottom = -1;
        for (int x = 0; x < 400; x++) {
            for (int y = 0; y < 200; y++) {
                if ((img.getRGB(x, y) >>> 24) != 0) {
                    if (first < 0) first = x;
                    last = x;
                    if (top < 0 || y < top) top = y;
                    if (y > bottom) bottom = y;
                }
            }
        }
        System.out.println("asked for centre 200 width 30 -> box 185..215");
        System.out.println("actual ink x " + first + ".." + last + "  y " + top + ".." + bottom);
        ImageIO.write(img, "png", new File("/downloads/greetings-2166/probe-crescent.png"));
    }
}
