import com.aly.hijricalendar.HijriCal;
import com.aly.hijricalendar.Numerals;

/** Prints the month widget's own words, so a render never has to type them by hand. */
public final class WidgetDump {
    public static void main(String[] args) {
        Numerals.setArabicIndic(false);
        int today = HijriCal.gregToDayNumber(2026, 12, 14);
        int[] h = HijriCal.fromDayNumber(today);
        int monthStartReal = HijriCal.toDayNumber(h[0], h[1], 1);
        int length = HijriCal.monthLength(h[0], h[1]);
        int offset = HijriCal.weekday(monthStartReal);
        System.out.println("title\t" + HijriCal.hijriMonthName(h[1], true, true) + " " + h[0] + " هـ");
        StringBuilder heads = new StringBuilder("heads\t");
        for (int i = 0; i < 7; i++) heads.append(HijriCal.weekdayNarrow(i, true)).append(i < 6 ? "\t" : "");
        System.out.println(heads);
        StringBuilder cells = new StringBuilder("cells\t");
        for (int i = 0; i < 42; i++) {
            int index = i - offset;
            String text = (index < 0 || index >= length) ? "" : String.valueOf(index + 1);
            boolean isToday = index >= 0 && index < length && (monthStartReal + index) == today;
            cells.append(text).append(isToday ? "*" : "").append(i < 41 ? "\t" : "");
        }
        System.out.println(cells);
        System.out.println("rows\t" + ((offset + length + 6) / 7));
    }
}
