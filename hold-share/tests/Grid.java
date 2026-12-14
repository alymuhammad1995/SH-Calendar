import com.aly.hijricalendar.HijriCal;
import com.aly.hijricalendar.Numerals;
import com.aly.hijricalendar.Week;

/** The month grid's own arithmetic, printed as text, for different week starts. */
public final class Grid {
    static void show(int year, int month, int first) {
        Numerals.setArabicIndic(false);
        int startReal = HijriCal.toDayNumber(year, month, 1);
        int length = HijriCal.monthLength(year, month);
        int offset = Week.offset(HijriCal.weekday(startReal), first);
        int rows = Week.rows(offset, length);
        System.out.println("month " + year + "-" + month + " starts on weekday " + HijriCal.weekday(startReal)
                + ", week starts on weekday " + first + " -> offset " + offset + ", rows " + rows);
        StringBuilder head = new StringBuilder("   ");
        for (int c = 0; c < 7; c++) head.append(String.format("%4d", Week.weekdayAt(first, c)));
        System.out.println(head + "   (columns, 0=Sun)");
        int index = 0;
        for (int r = 0; r < rows; r++) {
            StringBuilder line = new StringBuilder("   ");
            for (int c = 0; c < 7; c++) {
                int i = index - offset;
                boolean inMonth = i >= 0 && i < length;
                line.append(String.format("%4s", inMonth ? String.valueOf(i + 1) : "."));
                index++;
            }
            System.out.println(line);
        }
        System.out.println();
    }

    public static void main(String[] args) {
        show(1448, 7, Week.DEFAULT_FIRST);
        show(1448, 7, 1);
        show(1448, 9, 0);
    }
}
