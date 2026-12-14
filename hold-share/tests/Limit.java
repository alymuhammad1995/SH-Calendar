import com.aly.hijricalendar.ShareCard;

/** The proposal: 40 typed characters, and what the two shapes do with them. */
public final class Limit {

    static final int LIMIT = 40;

    static String cut(String s, int limit) {
        if (s.length() <= limit) return s;
        String head = s.substring(0, limit);
        int space = head.lastIndexOf(' ');
        return (space > 10 ? head.substring(0, space) : head).trim();
    }

    public static void main(String[] args) throws Exception {
        String[] arCand = {
            "كل عام وأنت بخير وسعادة يا أغلى الناس في الدنيا",
            "ألف مبروك التخرج وعقبال الدكتوراه يا رب",
            "عيد ميلاد سعيد يا أحلى أخ في الدنيا كلها",
            "كل سنة وإنت طيب وعقبال مية سنة يا رب",
        };
        String[] enCand = {
            "Happy birthday! Wishing you a year of health and joy",
            "Congratulations on your graduation, and the best of luck",
            "Happy anniversary, with love, for every year we share",
            "Ramadan Kareem, and may the month bring you peace",
        };
        ShareCardRender.useFonts(true);
        ShareCardRender.Java2DPainter par = new ShareCardRender.Java2DPainter(null);
        ShareCardRender.useFonts(false);
        ShareCardRender.Java2DPainter pen = new ShareCardRender.Java2DPainter(null);
        System.out.println("ARABIC at the limit (chars | square | wide)");
        for (String c : arCand) {
            String s = cut(c, LIMIT);
            System.out.println(String.format("%2d | sq %s | wide %s | %s", s.length(),
                    f(Measure.settle(par, s, Measure.SQUARE_LADDER, 880, 3)),
                    f(Measure.settle(par, s, Measure.WIDE_LADDER, 882, 2)), s));
        }
        System.out.println("ENGLISH at the limit (chars | square | wide)");
        for (String c : enCand) {
            String s = cut(c, LIMIT);
            System.out.println(String.format("%2d | sq %s | wide %s | %s", s.length(),
                    f(Measure.settle(pen, s, Measure.SQUARE_LADDER, 880, 3)),
                    f(Measure.settle(pen, s, Measure.WIDE_LADDER, 882, 2)), s));
        }
        System.out.println("ONE UNBROKEN WORD of the full limit");
        StringBuilder a = new StringBuilder();
        for (int i = 0; i < LIMIT; i++) a.append("م");
        StringBuilder e = new StringBuilder();
        for (int i = 0; i < LIMIT; i++) e.append("W");
        System.out.println("arabic sq " + f(Measure.settle(par, a.toString(), Measure.SQUARE_LADDER, 880, 3))
                + " wide " + f(Measure.settle(par, a.toString(), Measure.WIDE_LADDER, 882, 2)));
        System.out.println("latin  sq " + f(Measure.settle(pen, e.toString(), Measure.SQUARE_LADDER, 880, 3))
                + " wide " + f(Measure.settle(pen, e.toString(), Measure.WIDE_LADDER, 882, 2)));
    }

    static String f(float size) {
        return size < 0 ? "OVER" : ((int) size) + "px";
    }
}
