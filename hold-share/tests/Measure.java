import com.aly.hijricalendar.ShareCard;
import java.util.ArrayList;
import java.util.List;

/** How much typed greeting fits on a card, measured with the card's own type metrics. */
public final class Measure {

    static float[] SQUARE_LADDER = {116, 106, 96, 86, 76, 66};
    static float[] WIDE_LADDER = {84, 76, 68, 60, 52};

    /** Greedy wrap the way a card reads: break at spaces, never split a word. */
    static List<String> wrap(ShareCard.Painter p, String text, float size, float maxWidth) {
        List<String> lines = new ArrayList<String>();
        String[] words = text.trim().split("\\s+");
        String line = "";
        for (String w : words) {
            String next = line.length() == 0 ? w : line + " " + w;
            if (p.measure(next, size, true) <= maxWidth || line.length() == 0) {
                line = next;
            } else {
                lines.add(line);
                line = w;
            }
        }
        if (line.length() > 0) lines.add(line);
        return lines;
    }

    /** The size the card would settle on, or -1 when even the smallest overflows. */
    static float settle(ShareCard.Painter p, String text, float[] ladder, float maxWidth, int maxLines) {
        for (float size : ladder) {
            List<String> lines = wrap(p, text, size, maxWidth);
            float widest = 0;
            for (String l : lines) widest = Math.max(widest, p.measure(l, size, true));
            if (lines.size() <= maxLines && widest <= maxWidth) return size;
        }
        return -1;
    }

    public static void main(String[] args) throws Exception {
        String[] ar = {
            "عيد ميلاد سعيد",
            "كل سنة وأنت طيب وعقبال مية سنة",
            "كل عام وأنت بخير يا رب تكون سنة سعيدة عليك وعلى كل اللي بتحبهم",
            "ألف مبروك التخرج يا دكتور ربنا يوفقك في حياتك الجديدة ويسعدك دايما",
            "بمناسبة ذكرى زواجنا السعيدة كل عام وإحنا مع بعض وعقبال العمر كله يا حبيبي",
            "رمضان كريم وكل عام وأنتم بخير أعاده الله عليكم بالخير واليمن والبركات",
        };
        String[] en = {
            "Happy Birthday",
            "Happy birthday, and many happy returns",
            "Happy birthday! Wishing you a year full of good health, joy and every success",
            "Congratulations on your graduation! Wishing you the very best in everything ahead",
            "Happy anniversary to us, with love and thanks for every year we have shared together",
            "Ramadan Kareem, and may the month bring peace and blessings to you and your family",
        };
        ShareCardRender.useFonts(true);
        ShareCardRender.Java2DPainter par = new ShareCardRender.Java2DPainter(null);
        System.out.println("ARABIC  (chars | square 3 lines @872 | wide 2 lines @688)");
        for (String s : ar) {
            float sq = settle(par, s, SQUARE_LADDER, 1080 - 200, 3);
            float wd = settle(par, s, WIDE_LADDER, 1200 - 84 * 2 - 150, 2);
            System.out.println(String.format("%3d | %6s | %6s | %s", s.length(),
                    sq < 0 ? "OVER" : (int) sq + "", wd < 0 ? "OVER" : (int) wd + "", s));
        }
        ShareCardRender.useFonts(false);
        ShareCardRender.Java2DPainter pen = new ShareCardRender.Java2DPainter(null);
        System.out.println("ENGLISH (chars | square 3 lines @872 | wide 2 lines @688)");
        for (String s : en) {
            float sq = settle(pen, s, SQUARE_LADDER, 1072 - 200, 3);
            float wd = settle(pen, s, WIDE_LADDER, 1072 - 84 * 2 - 150, 2);
            System.out.println(String.format("%3d | %6s | %6s | %s", s.length(),
                    sq < 0 ? "OVER" : (int) sq + "", wd < 0 ? "OVER" : (int) wd + "", s));
        }
        // the hard case: no spaces at all, which cannot be wrapped
        System.out.println("NO-SPACE WORST CASE at the smallest size");
        for (int n = 8; n <= 40; n += 4) {
            StringBuilder a = new StringBuilder();
            for (int i = 0; i < n; i++) a.append("م");
            StringBuilder e = new StringBuilder();
            for (int i = 0; i < n; i++) e.append("W");
            System.out.println(String.format("%2d chars | arabic square %6.0f wide %6.0f | latin square %6.0f wide %6.0f",
                    n, par.measure(a.toString(), 66, true), par.measure(a.toString(), 52, true),
                    pen.measure(e.toString(), 66, true), pen.measure(e.toString(), 52, true)));
        }
    }
}
