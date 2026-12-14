import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/**
 * The same four lines in each pairing, at the sizes the app uses, on the light card. One file per
 * pairing so they can be looked at side by side or one after another.
 */
public final class FontCompare {
    static final int SCALE = 4;
    static final int W = 1180, H = 760;
    static final int CARD = 0xFFFFFFFF, PAGE = 0xFFF7F4F2, INK = 0xFF17120F, INK3 = 0xFF635C59;

    static final String AR_HEADING = "ديسمبر ٢٠٢٦";
    static final String AR_BODY = "الإثنين ٥ رجب ١٤٤٨ هـ";
    static final String EN_HEADING = "SH-Calendar";
    static final String EN_BODY = "14 December 2026, 5 Rajab 1448";

    public static void main(String[] args) throws Exception {
        pair("a", "Inter + IBM Plex Sans Arabic  (what ships now)",
                "res/font/inter_bold.ttf", "res/font/inter_regular.ttf",
                "res/font/plex_ar_bold.ttf", "res/font/plex_ar_regular.ttf", "/downloads/font-a-inter-plex.png");
        pair("b", "Inter + Noto Sans Arabic",
                "res/font/inter_bold.ttf", "res/font/inter_regular.ttf",
                "/usr/share/fonts/truetype/noto/NotoSansArabicUI-Bold.ttf",
                "/usr/share/fonts/truetype/noto/NotoSansArabicUI-Regular.ttf", "/downloads/font-b-inter-noto.png");
        pair("c", "Inter + Almarai",
                "res/font/inter_bold.ttf", "res/font/inter_regular.ttf",
                "/tmp/almarai/Almarai-Bold.ttf", "/tmp/almarai/Almarai-Regular.ttf", "/downloads/font-c-inter-almarai.png");
        pair("d", "Public Sans + Almarai",
                "/tmp/fonts/PublicSans-700.ttf", "/tmp/fonts/PublicSans-400.ttf",
                "/tmp/almarai/Almarai-Bold.ttf", "/tmp/almarai/Almarai-Regular.ttf", "/downloads/font-d-publicsans-almarai.png");
    }

    static void pair(String key, String caption, String latinBoldPath, String latinRegularPath,
                     String arabicBoldPath, String arabicRegularPath, String out) throws Exception {
        Font latinBold = Font.createFont(Font.TRUETYPE_FONT, new File(latinBoldPath));
        Font latinRegular = Font.createFont(Font.TRUETYPE_FONT, new File(latinRegularPath));
        Font arabicBold = Font.createFont(Font.TRUETYPE_FONT, new File(arabicBoldPath));
        Font arabicRegular = Font.createFont(Font.TRUETYPE_FONT, new File(arabicRegularPath));
        Font label = Font.createFont(Font.TRUETYPE_FONT, new File("res/font/inter_regular.ttf"));

        BufferedImage img = new BufferedImage(W, H, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setColor(new Color(PAGE));
        g.fillRect(0, 0, W, H);
        g.setColor(new Color(CARD));
        g.fillRoundRect(30, 30, W - 60, H - 60, 40, 40);

        g.setFont(label.deriveFont(26f));
        g.setColor(new Color(INK3));
        g.drawString(caption, 60, 84);

        // 1. the month card's heading, 22sp bold
        g.setFont(arabicBold.deriveFont(22f * SCALE));
        g.setColor(new Color(INK));
        drawRight(g, AR_HEADING, W - 60, 180);
        // 2. a body line, 15sp regular
        g.setFont(arabicRegular.deriveFont(15f * SCALE));
        drawRight(g, AR_BODY, W - 60, 320);
        // 3. the home title, 26sp bold
        g.setFont(latinBold.deriveFont(26f * SCALE));
        g.drawString(EN_HEADING, 60, 520);
        // 4. a body line with numerals, 13sp regular
        g.setFont(latinRegular.deriveFont(13f * SCALE));
        g.drawString(EN_BODY, 60, 650);
        g.dispose();
        ImageIO.write(img, "png", new File(out));
        System.out.println("wrote " + out);
    }

    static void drawRight(Graphics2D g, String text, int right, int baseline) {
        FontMetrics fm = g.getFontMetrics();
        g.drawString(text, right - fm.stringWidth(text), baseline);
    }
}
