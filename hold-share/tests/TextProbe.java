import com.aly.hijricalendar.ShareCard;
import java.awt.image.BufferedImage;

/** Does the Arabic app name's ink stay inside the advance the card measures? */
public final class TextProbe {
    public static void main(String[] args) throws Exception {
        ShareCardRender.useFonts(true);
        BufferedImage img = new BufferedImage(1200, 200, BufferedImage.TYPE_INT_ARGB);
        java.awt.Graphics2D g = img.createGraphics();
        ShareCardRender.Java2DPainter p = new ShareCardRender.Java2DPainter(g);
        String s = "التقويم الهجري";
        for (float size : new float[]{26f, 30f}) {
            java.awt.Graphics2D gg = img.createGraphics();
            gg.setColor(new java.awt.Color(0, 0, 0, 0));
            gg.fillRect(0, 0, 1200, 200);
            ShareCardRender.Java2DPainter pp = new ShareCardRender.Java2DPainter(gg);
            pp.text(s, 1062f, 100f, size, false, 0xFFFFFFFF, ShareCard.RIGHT);
            gg.dispose();
            int first = -1, last = -1;
            for (int x = 0; x < 1200; x++)
                for (int y = 0; y < 200; y++)
                    if ((img.getRGB(x, y) >>> 24) != 0) { if (first < 0) first = x; last = x; }
            System.out.println(String.format("size %.0f: measured %.1f, asked right edge 1062, ink %d..%d (overhang %d)",
                    size, p.measure(s, size, false), first, last, last - 1062));
        }
    }
}
