import com.aly.hijricalendar.HijriCal;
import com.aly.hijricalendar.Numerals;
import com.aly.hijricalendar.ShareCard;

import java.io.File;

/** The typed greeting at the full character limit, in both languages and both shapes. */
public final class LimitSamples {

    static final String AR = "عيد ميلاد سعيد يا أحلى أخ في الدنيا كلها";
    static final String EN = "Congratulations on your graduation, and";
    static final String AR_TOKEN = repeat("\u0645", 40);
    static final String EN_TOKEN = repeat("W", 40);

    static String repeat(String s, int n) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < n; i++) b.append(s);
        return b.toString();
    }

    public static void main(String[] args) throws Exception {
        String out = args.length > 0 ? args[0] : "/downloads/greetings-2166";
        new File(out).mkdirs();
        Numerals.setArabicIndic(false);
        int today = HijriCal.gregToDayNumber(2026, 12, 14);
        System.out.println("AR length " + AR.length() + ", EN length " + EN.length());

        ShareCardRender.useFonts(true);
        ShareCardRender.render(ShareCard.content(AR, today, 0, true, false, ShareCard.BOTH),
                ShareCard.SQUARE, ShareCard.TEAL, true, out + "/square-ar-max.png");
        ShareCardRender.render(ShareCard.content(AR, today, 0, true, false, ShareCard.BOTH),
                ShareCard.WIDE, ShareCard.TEAL, true, out + "/wide-ar-max.png");
        ShareCardRender.render(ShareCard.content(AR_TOKEN, today, 0, true, false, ShareCard.BOTH),
                ShareCard.SQUARE, ShareCard.TEAL, true, out + "/square-ar-token.png");
        ShareCardRender.render(ShareCard.content(AR_TOKEN, today, 0, true, false, ShareCard.BOTH),
                ShareCard.WIDE, ShareCard.TEAL, true, out + "/wide-ar-token.png");

        ShareCardRender.useFonts(false);
        ShareCardRender.render(ShareCard.content(EN, today, 0, false, false, ShareCard.BOTH),
                ShareCard.SQUARE, ShareCard.TEAL, false, out + "/square-en-max.png");
        ShareCardRender.render(ShareCard.content(EN, today, 0, false, false, ShareCard.BOTH),
                ShareCard.WIDE, ShareCard.TEAL, false, out + "/wide-en-max.png");
        ShareCardRender.render(ShareCard.content(EN_TOKEN, today, 0, false, false, ShareCard.BOTH),
                ShareCard.SQUARE, ShareCard.TEAL, false, out + "/square-en-token.png");
        System.out.println("rendered to " + out);
    }
}
