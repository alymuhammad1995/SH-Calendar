import com.aly.hijricalendar.Greetings;
import com.aly.hijricalendar.HijriCal;
import com.aly.hijricalendar.Numerals;
import com.aly.hijricalendar.OccasionKind;
import com.aly.hijricalendar.Occasions;
import com.aly.hijricalendar.PersonalEntries;
import com.aly.hijricalendar.ShareCard;

import java.io.File;
import java.util.List;

/** One card for each category, so the greeting set can be judged before anything is built. */
public final class GreetingSamples {

    public static void main(String[] args) throws Exception {
        String out = args.length > 0 ? args[0] : "/downloads/greetings";
        new File(out).mkdirs();
        Numerals.setArabicIndic(false);
        ShareCardRender.useFonts(true);

        int today = HijriCal.gregToDayNumber(2026, 12, 14);
        String country = "مصر";

        PersonalEntries.Entry birthday = new PersonalEntries.Entry("s1", "Reham Birthday",
                OccasionKind.BIRTHDAY, false, 2027, 1, 6, true, 0L);
        PersonalEntries.Entry anniversary = new PersonalEntries.Entry("s2", "ذكرى جوازنا",
                OccasionKind.ANNIVERSARY, true, 1448, 7, 28, true, 0L);
        PersonalEntries.Entry graduation = new PersonalEntries.Entry("s3", "تخرج حمادة",
                OccasionKind.GRADUATION, false, 2027, 6, 20, true, 0L);

        ShareCardRender.render(ShareCard.content(birthday, today, 0, true, false, ShareCard.BOTH),
                ShareCard.SQUARE, ShareCard.TEAL, true, out + "/own-birthday.png");
        ShareCardRender.render(ShareCard.content(anniversary, today, 0, true, true, ShareCard.BOTH),
                ShareCard.SQUARE, ShareCard.TEAL, true, out + "/own-anniversary.png");
        ShareCardRender.render(ShareCard.content(graduation, today, 0, true, false, ShareCard.BOTH),
                ShareCard.SQUARE, ShareCard.TEAL, true, out + "/own-graduation.png");

        List<Occasions.Event> events = Occasions.upcoming(today, 0, "EG", 40);
        Occasions.Event eid = null, newYear = null, national = null;
        for (Occasions.Event e : events) {
            if (eid == null && e.kind == Occasions.EID_FITR) eid = e;
            if (newYear == null && e.kind == Occasions.NEW_YEAR) newYear = e;
            if (national == null && e.kind == Occasions.COUNTRY) national = e;
        }
        if (eid != null) {
            System.out.println("eid: " + eid.name(true) + " -> " + Greetings.builtIn(eid, country, true));
            ShareCardRender.render(ShareCard.content(eid, country, eid.dayNumber, 0, true, true, ShareCard.BOTH),
                    ShareCard.SQUARE, ShareCard.TEAL, true, out + "/religious-eid.png");
        }
        if (newYear != null) {
            System.out.println("new year: " + newYear.name(true) + " -> " + Greetings.builtIn(newYear, country, true));
            ShareCardRender.render(ShareCard.content(newYear, country, newYear.dayNumber, 0, true, true, ShareCard.BOTH),
                    ShareCard.SQUARE, ShareCard.TEAL, true, out + "/religious-new-year.png");
        }
        if (national != null) {
            System.out.println("national: " + national.name(true) + " -> " + Greetings.builtIn(national, country, true));
            ShareCardRender.render(ShareCard.content(national, country, national.dayNumber, 0, true, false, ShareCard.BOTH),
                    ShareCard.SQUARE, ShareCard.TEAL, true, out + "/national.png");
        }

        ShareCardRender.useFonts(false);
        PersonalEntries.Entry english = new PersonalEntries.Entry("s4", "Hamada Birthday",
                OccasionKind.BIRTHDAY, false, 2027, 1, 16, true, 0L);
        ShareCardRender.render(ShareCard.content(english, today, 0, false, false, ShareCard.BOTH),
                ShareCard.SQUARE, ShareCard.TEAL, false, out + "/own-birthday-en.png");
    }
}
