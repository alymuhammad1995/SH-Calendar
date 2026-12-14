import com.aly.hijricalendar.HijriCal;
import com.aly.hijricalendar.Numerals;
import com.aly.hijricalendar.Phrases;

import java.io.PrintStream;
import java.io.FileOutputStream;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;

/** The words the Gregorian widgets put on screen, printed by the app's own engine, as UTF-8. */
public final class GregStrings {
    public static void main(String[] args) throws Exception {
        Numerals.setArabicIndic(false);
        int today = HijriCal.gregToDayNumber(2026, 12, 14);
        int[] g = HijriCal.dayNumberToGreg(today);
        boolean ar = true;
        PrintStream out = new PrintStream(new FileOutputStream("/tmp/greg.txt"), true, "UTF-8");
        out.println("weekday\t" + HijriCal.weekdayName(today, ar));
        out.println("day\t" + Numerals.apply(String.valueOf(g[2])));
        out.println("month\t" + Numerals.apply(HijriCal.gregMonthName(g[1], ar) + " " + g[0]));
        out.println("strip\t" + HijriCal.weekdayName(today, ar) + Phrases.mid(ar) + HijriCal.formatGreg(g, ar));
        out.close();
        System.out.println("written, " + new String(java.nio.file.Files.readAllBytes(
                java.nio.file.Paths.get("/tmp/greg.txt")), StandardCharsets.UTF_8).length() + " bytes");
    }
}
