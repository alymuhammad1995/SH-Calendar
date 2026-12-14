import com.aly.hijricalendar.HijriCal;
import com.aly.hijricalendar.Numerals;
import com.aly.hijricalendar.ShareCard;

/** Prints where the card puts every line, to check what the eye cannot measure. */
public final class DumpLayout {
    public static void main(String[] args) throws Exception {
        Numerals.setArabicIndic(false);
        int today = HijriCal.gregToDayNumber(2026, 12, 14);
        ShareCardRender.useFonts(true);
        ShareCardRender.Java2DPainter p = new ShareCardRender.Java2DPainter(null);
        for (int shape : new int[]{ShareCard.SQUARE, ShareCard.WIDE}) {
            ShareCard.Content c = ShareCard.content(LimitSamples.AR, today, 0, true, false, ShareCard.BOTH);
            ShareCard.Layout l = ShareCard.layout(p, shape, ShareCard.TEAL, c, true);
            System.out.println("== shape " + (shape == ShareCard.WIDE ? "WIDE " : "SQUARE")
                    + l.width + "x" + l.height + "  masthead crescent x=" + l.sigCrescentX
                    + " y=" + l.sigCrescentY + " w=" + l.sigCrescentWidth);
            for (ShareCard.Line line : l.lines) {
                float w = p.measure(line.text, line.size, line.bold);
                String span;
                if (line.align == ShareCard.CENTER) span = (line.x - w / 2) + ".." + (line.x + w / 2);
                else if (line.align == ShareCard.RIGHT) span = (line.x - w) + ".." + line.x;
                else span = line.x + ".." + (line.x + w);
                System.out.println(String.format("  %-28s size %5.0f  x %6.0f  span %s", line.text, line.size, line.x, span));
            }
        }
    }
}
