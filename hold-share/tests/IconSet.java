import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/**
 * The launcher icon's two moving parts, drawn once each: seven short day names and thirty-one day
 * numerals, transparent, positioned exactly where they sit on the tile. An alias per (day name,
 * numeral) pair combines them, which is how a static icon set can still show today's date.
 *
 * The geometry keeps everything inside the circle Android's launcher mask guarantees, so the day
 * name and the numeral are never clipped by a round or squircle mask.
 */
public final class IconSet {
    static final int SIZE = 288;              // 72dp at 4x, the size the launcher asks for
    static final int RED = 0xFFFF3B30, BLACK = 0xFF000000, GREY = 0xFF6E6E73;
    static final String[] WORDS = {"MON", "TUE", "WED", "THU", "FRI", "SAT", "SUN"};

    public static void main(String[] args) throws Exception {
        String out = args.length > 0 ? args[0] : "res/drawable-xxxhdpi";
        new File(out).mkdirs();
        // the same face the app ships: Inter, bundled under the SIL Open Font License
        Font bold = Font.createFont(Font.TRUETYPE_FONT, new File("res/font/inter_bold.ttf"));
        // Monday first, the order of Calendar.MONDAY..SUNDAY used by the alias names
        for (int i = 0; i < WORDS.length; i++) {
            BufferedImage img = blank();
            Graphics2D g = img.createGraphics();
            antialias(g);
            g.setFont(bold.deriveFont(28f));
            FontMetrics fm = g.getFontMetrics();
            g.setColor(new Color(RED));
            g.drawString(WORDS[i], (SIZE - fm.stringWidth(WORDS[i])) / 2, 108);
            g.dispose();
            ImageIO.write(img, "png", new File(out + "/ic_word_" + WORDS[i].toLowerCase() + ".png"));
        }
        for (int day = 1; day <= 31; day++) {
            BufferedImage img = blank();
            Graphics2D g = img.createGraphics();
            antialias(g);
            g.setFont(bold.deriveFont(96f));
            FontMetrics fm = g.getFontMetrics();
            String text = String.valueOf(day);
            g.setColor(new Color(BLACK));
            g.drawString(text, (SIZE - fm.stringWidth(text)) / 2, 200);
            g.dispose();
            ImageIO.write(img, "png", new File(out + String.format("/ic_num_%02d.png", day)));
        }
        System.out.println("wrote 7 day names and 31 numerals into " + out);
    }

    private static BufferedImage blank() {
        return new BufferedImage(SIZE, SIZE, BufferedImage.TYPE_INT_ARGB);
    }

    private static void antialias(Graphics2D g) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
    }
}
