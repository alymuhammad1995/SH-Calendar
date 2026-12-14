import com.aly.hijricalendar.Palette;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/**
 * The developer line of the about card, drawn as the app draws it: one line, two colours, the name
 * in the app's blue and the words around it in the ordinary text colour. This is a colour study on
 * the card's own backgrounds, not a screenshot of the app.
 */
public final class AboutLine {
    public static void main(String[] args) throws Exception {
        String out = args.length > 0 ? args[0] : "/downloads/name-line-21612.png";
        Font arabic = Font.createFont(Font.TRUETYPE_FONT,
                new File("/usr/share/fonts/truetype/noto/NotoSansArabicUI-Regular.ttf"));
        Font latin = Font.createFont(Font.TRUETYPE_FONT,
                new File("/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf"));
        int scale = 3;                       // 3x density, so 14sp is 42px
        float size = 14f * scale;
        int cardW = 360 * scale, cardH = 74 * scale;
        BufferedImage img = new BufferedImage(cardW * 2 + 30 * scale, cardH + 20 * scale,
                BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,
                RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setColor(new Color(0xFFF7F4F2));
        g.fillRect(0, 0, img.getWidth(), img.getHeight());

        String prefix = "مطور بواسطة ";
        String who = "Aly Shoughi";

        draw(g, arabic.deriveFont(size), latin.deriveFont(size), 0, cardW, cardH, 0xFFFFFFFF,
                Palette.TEXT_LIGHT, Palette.NAME_BLUE_LIGHT, prefix, who);
        draw(g, arabic.deriveFont(size), latin.deriveFont(size), cardW + 30 * scale, cardW, cardH,
                0xFF1E1918, Palette.TEXT_DARK, Palette.NAME_BLUE_DARK, prefix, who);
        g.dispose();
        ImageIO.write(img, "png", new File(out));
        System.out.println("wrote " + out);
        System.out.println(String.format("light: words %.2f:1, name %.2f:1",
                Palette.contrast(Palette.TEXT_LIGHT, Palette.CARD_LIGHT),
                Palette.contrast(Palette.NAME_BLUE_LIGHT, Palette.CARD_LIGHT)));
        System.out.println(String.format("dark:  words %.2f:1, name %.2f:1",
                Palette.contrast(Palette.TEXT_DARK, Palette.CARD_DARK),
                Palette.contrast(Palette.NAME_BLUE_DARK, Palette.CARD_DARK)));
    }

    /** Arabic reads right to left, so the words come first on the right and the name follows. */
    private static void draw(Graphics2D g, Font arabic, Font latin, int x, int w, int h, int card,
                             int words, int name, String prefix, String who) {
        g.setColor(new Color(card));
        g.fillRoundRect(x, 10, w, h, 18 * 3, 18 * 3);
        g.setFont(arabic);
        FontMetrics fm = g.getFontMetrics();
        int prefixWidth = fm.stringWidth(prefix);
        g.setFont(latin);
        int whoWidth = g.getFontMetrics().stringWidth(who);
        int total = prefixWidth + whoWidth;
        int startX = x + (w - total) / 2;
        int baseY = 10 + h / 2 + fm.getAscent() / 2 - fm.getDescent() / 2;
        g.setFont(arabic);
        g.setColor(new Color(words));
        g.drawString(prefix, startX + whoWidth, baseY);
        g.setFont(latin);
        g.setColor(new Color(name));
        g.drawString(who, startX, baseY);
    }
}
