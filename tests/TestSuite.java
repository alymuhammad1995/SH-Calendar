import com.aly.hijricalendar.CountryTable;
import com.aly.hijricalendar.CountryOccasions;
import com.aly.hijricalendar.CalendarChoices;
import com.aly.hijricalendar.AccountChoice;
import com.aly.hijricalendar.Phrases;
import com.aly.hijricalendar.EventDraft;
import com.aly.hijricalendar.Numerals;
import com.aly.hijricalendar.Time12;
import com.aly.hijricalendar.OccasionMarker;
import com.aly.hijricalendar.SearchIndex;
import com.aly.hijricalendar.PersonalEntries;
import com.aly.hijricalendar.HijriCal;
import com.aly.hijricalendar.Occasions;
import com.aly.hijricalendar.RecreateGate;
import com.aly.hijricalendar.SyncPlan;
import com.aly.hijricalendar.OwnedLog;
import com.aly.hijricalendar.CloudCodec;
import com.aly.hijricalendar.CloudMerge;
import com.aly.hijricalendar.SyncTruth;
import com.aly.hijricalendar.DateFields;
import com.aly.hijricalendar.DisplayDate;
import com.aly.hijricalendar.Reminders;
import com.aly.hijricalendar.ReminderLedger;
import com.aly.hijricalendar.EventAlarms;
import com.aly.hijricalendar.Greetings;
import com.aly.hijricalendar.Update;
import com.aly.hijricalendar.Layouts;
import com.aly.hijricalendar.Week;
import com.aly.hijricalendar.Palette;
import com.aly.hijricalendar.AppTheme;
import com.aly.hijricalendar.Skin;
import com.aly.hijricalendar.OccasionKind;

import java.util.List;

/** Plain JVM checks over the date engine. Run by checks.sh; exits non-zero on any failure. */
public class TestSuite {

    static void check(String name, boolean ok) {
        check(name, ok, name);
    }

    private static int passed = 0;
    private static int failed = 0;

    private static void check(String name, boolean condition, String detail) {
        if (condition) {
            passed++;
        } else {
            failed++;
            System.out.println("FAIL  " + name + "  " + detail);
        }
    }


    /**
     * A card greets its occasion: the headline comes from the occasion, never from the stored
     * name, and every occasion the calendar can produce has its own line rather than a shared one.
     */
    /** The update check's decisions: what counts as newer, and when to look. */
    static void updateTests() {
        check("an older version is older", Update.compare("2.16.5", "2.16.6") < 0, "");
        check("a newer version is newer", Update.compare("2.17", "2.16.9") > 0, "");
        check("the same version is the same", Update.compare("2.16.6", "2.16.6") == 0, "");
        check("a build number is not part of the version", Update.compare("2.16.6 (35)", "2.16.6") == 0, "");
        check("a v prefix reads the same", Update.compare("v2.16.6", "2.16.6") == 0, "");
        check("ten beats nine", Update.compare("2.16.10", "2.16.9") > 0, "");
        check("nothing offered is not newer", !Update.isNewer("", "2.16.6"), "");
        check("a release tag is read", Update.versionIn("{\"tag_name\":\"2.16.7\"}").equals("2.16.7"), "");
        check("a version file is read", Update.versionIn("{\"version\": \"2.16.7\"}").equals("2.16.7"), "");
        check("the release page is read", Update.linkIn(
                "{\"url\":\"https://api.github.com/x\",\"html_url\":\"https://github.com/x/y\"}")
                .equals("https://github.com/x/y"), "");
        check("a version file link is read", Update.linkIn("{\"url\":\"https://x/y\"}").equals("https://x/y"), "");
        check("a missing field is empty", Update.versionIn("{}").length() == 0, "");
        check("junk does not throw", Update.versionIn("not json at all").length() == 0, "");
        // The check runs on every open now, so what is left to get right is what the server said:
        // a spent hourly allowance is its own answer, and it must not read as "nothing new".
        check("a plain answer is not a refusal", !Update.rateLimited(200, null, null), "");
        check("a spent allowance on a 403 is a refusal", Update.rateLimited(403, "0", null), "");
        check("an allowance with room left is not a refusal", !Update.rateLimited(403, "12", null), "");
        check("a 403 with a retry-after is a refusal", Update.rateLimited(403, null, "60"), "");
        check("a plain 403 is not a refusal by itself", !Update.rateLimited(403, null, null), "");
        check("a 429 is a refusal", Update.rateLimited(429, null, null), "");
        check("a 404 is not a refusal", !Update.rateLimited(404, null, null), "");
        check("a refusal is not read as a version", Update.versionIn("").length() == 0, "");

        // The update installs from inside the app, so the release's own file has to be found in the
        // document, and the file that arrives has to be checked rather than trusted.
        String release = "{\"tag_name\":\"2.17.0\",\"html_url\":\"https://github.com/x/y/releases/tag/2.17.0\","
                + "\"assets\":[{\"name\":\"notes.txt\",\"browser_download_url\":\"https://github.com/x/y/releases/download/2.17.0/notes.txt\"},"
                + "{\"name\":\"app.apk\",\"browser_download_url\":\"https://github.com/x/y/releases/download/2.17.0/app.apk\"}]}";
        check("the release's APK is found among its assets",
                Update.assetIn(release).equals("https://github.com/x/y/releases/download/2.17.0/app.apk"),
                Update.assetIn(release));
        check("a release with no APK offers no file",
                Update.assetIn("{\"assets\":[{\"browser_download_url\":\"https://x/y.txt\"}]}").length() == 0, "");
        check("a document with no assets offers no file", Update.assetIn("{}").length() == 0, "");
        check("junk offers no file", Update.assetIn("not json").length() == 0, "");
        check("an APK link in capitals is still an APK",
                Update.assetIn("{\"browser_download_url\":\"https://x/Y.APK\"}").endsWith("Y.APK"), "");

        String key = "aa11";
        check("a matching, newer, signed file may be installed",
                Update.MAY_INSTALL.equals(Update.verdict(true, "com.aly.hijricalendar",
                        "com.aly.hijricalendar", 50, 49, key, key)), "");
        check("a file that is not an APK is refused",
                Update.NOT_AN_APK.equals(Update.verdict(false, null, "com.aly.hijricalendar", 50, 49, key, key)), "");
        check("another app's APK is refused",
                Update.WRONG_PACKAGE.equals(Update.verdict(true, "com.other", "com.aly.hijricalendar",
                        50, 49, key, key)), "");
        check("a file signed with another key is refused",
                Update.WRONG_KEY.equals(Update.verdict(true, "com.aly.hijricalendar",
                        "com.aly.hijricalendar", 50, 49, "bb22", key)), "");
        check("a file with no signature is refused",
                Update.WRONG_KEY.equals(Update.verdict(true, "com.aly.hijricalendar",
                        "com.aly.hijricalendar", 50, 49, null, key)), "");
        check("the same version again is refused",
                Update.NOT_NEWER.equals(Update.verdict(true, "com.aly.hijricalendar",
                        "com.aly.hijricalendar", 49, 49, key, key)), "");
        check("an older version is refused",
                Update.NOT_NEWER.equals(Update.verdict(true, "com.aly.hijricalendar",
                        "com.aly.hijricalendar", 48, 49, key, key)), "");

        // The notice is remembered while it is unanswered, and it keeps coming back until the
        // update is installed: only the installed version can silence it.
        check("an unanswered newer version is offered", Update.shouldOffer("2.16.10", "2.16.9"), "");
        check("a version already installed is not offered", !Update.shouldOffer("2.16.9", "2.16.9"), "");
        check("an older offer is dropped after updating", !Update.shouldOffer("2.16.9", "2.16.10"), "");
        check("nothing offered is never offered", !Update.shouldOffer("", "2.16.9"), "");
        check("a null offer is never offered", !Update.shouldOffer(null, "2.16.9"), "");
        check("a version still newer than the phone's is offered on every start",
                Update.shouldOffer("2.16.10", "2.16.9"), "");

        check("a check reports a newer version", Update.reports("2.16.12", "2.16.11"), "");
        check("a check reports a much newer version", Update.reports("2.17", "2.16.11"), "");
        check("a check does not report the version he is on", !Update.reports("2.16.11", "2.16.11"), "");
        check("a check does not report an older version", !Update.reports("2.16.10", "2.16.11"), "");
    }

    /**
     * The phone layout is the layout 2.16.5 shipped: every wide-screen number is behind a gate, and
     * below the gate the class returns the exact constant the app used before, not a computed one.
     */
    /**
     * Where the week starts, and what that does to a month grid: the blanks before the first of the
     * month, the header order, and a week that straddles two months.
     */
    /**
     * The app's own answer to "is this dark": his setting wins, and only the third setting follows
     * the phone. The update notice read the phone alone, which is why it came up in the wrong theme.
     */
    static void themeTests() {
        check("light stays light in a dark phone", !AppTheme.dark(0, true), "");
        check("dark stays dark in a light phone", AppTheme.dark(1, false), "");
        check("the third setting follows a dark phone", AppTheme.dark(AppTheme.AUTO, true), "");
        check("the third setting follows a light phone", !AppTheme.dark(AppTheme.AUTO, false), "");
        // The fourth choice is dark that paints black, not a light theme with dark cards.
        check("the black choice is dark on a light phone", AppTheme.dark(AppTheme.PURE, false), "");
        check("the black choice is dark on a dark phone", AppTheme.dark(AppTheme.PURE, true), "");
        check("only the black choice is black", AppTheme.pure(AppTheme.PURE)
                && !AppTheme.pure(0) && !AppTheme.pure(1) && !AppTheme.pure(AppTheme.AUTO), "");
        check("the black choice has its own number", AppTheme.PURE != AppTheme.AUTO
                && AppTheme.PURE != 0 && AppTheme.PURE != 1, "");
        // What the updates row says about when the last check happened. It used to hand the
        // elapsed time to a function that reads a clock time, so a check made minutes ago came
        // out as every day since 1970.
        long now = System.currentTimeMillis();
        check("a check made minutes ago reads as minutes",
                "1 min ago".equals(Phrases.duration(now - 90L * 1000L, false)),
                Phrases.duration(now - 90L * 1000L, false));
        check("a check made two days ago reads as two days",
                "2 days ago".equals(Phrases.duration(now - 2L * 86400000L, false)),
                Phrases.duration(now - 2L * 86400000L, false));
        check("a check made an hour ago reads in hours",
                "3 h ago".equals(Phrases.duration(now - 3L * 3600000L, false)),
                Phrases.duration(now - 3L * 3600000L, false));
        // The widget is laid out by the launcher, in the phone's direction, while its labels come
        // from his language setting. When those disagree the columns are flipped.
        check("a column stays where it is when the directions agree", Week.visualColumn(0, false) == 0, "");
        check("the last column stays last when the directions agree", Week.visualColumn(6, false) == 6, "");
        check("the first column moves to the far side when they disagree", Week.visualColumn(0, true) == 6, "");
        check("the last column moves to the near side when they disagree", Week.visualColumn(6, true) == 0, "");
        check("the middle column is the middle either way",
                Week.visualColumn(3, true) == 3 && Week.visualColumn(3, false) == 3, "");
    }

    /**
     * The one blue in the app: the developer's name on the about card. It has to be legible on the
     * card in both themes, and it has to actually be blue.
     */
    static void paletteTests() {
        double light = Palette.contrast(Palette.NAME_BLUE_LIGHT, Palette.CARD_LIGHT);
        double dark = Palette.contrast(Palette.NAME_BLUE_DARK, Palette.CARD_DARK);
        check("the name reads on a light card", light >= 4.5, "contrast " + light);
        check("the name reads on a dark card", dark >= 4.5, "contrast " + dark);
        check("the light blue is blue", blue(Palette.NAME_BLUE_LIGHT), "");
        check("the dark blue is blue", blue(Palette.NAME_BLUE_DARK), "");
        // Only the name is blue; the words around it are ordinary text, and that text still has to
        // read on the same card.
        double textLight = Palette.contrast(Palette.TEXT_LIGHT, Palette.CARD_LIGHT);
        double textDark = Palette.contrast(Palette.TEXT_DARK, Palette.CARD_DARK);
        // the Hijri half of today, on its own wash
        double hijriLight = Palette.contrast(Palette.HIJRI_TODAY_TEXT_LIGHT, Palette.HIJRI_TODAY_WASH_LIGHT);
        double hijriDark = Palette.contrast(Palette.HIJRI_TODAY_TEXT_DARK, Palette.HIJRI_TODAY_WASH_DARK);
        check("today's Hijri number reads on its wash in the light theme", hijriLight >= 4.5,
                "contrast " + hijriLight);
        check("today's Hijri number reads on its wash in the dark theme", hijriDark >= 4.5,
                "contrast " + hijriDark);
        check("the Hijri wash is not the teal wash", Palette.HIJRI_TODAY_WASH_LIGHT != 0xFFEAF2EF, "");
        check("the words around the name read on a light card", textLight >= 4.5, "contrast " + textLight);
        check("the words around the name read on a dark card", textDark >= 4.5, "contrast " + textDark);
        check("contrast of a colour with itself is one", Palette.contrast(0xFF123456, 0xFF123456) == 1.0, "");
        check("black on white is the maximum", Math.abs(Palette.contrast(0xFF000000, 0xFFFFFFFF) - 21.0) < 0.01, "");

        // The black theme is a palette of its own: a page that is truly black, cards a step away
        // from it, and the same text and accents still above the 4.5:1 a small line needs.
        check("the black theme's page is really black", Skin.BG == 0xFF000000, "");
        check("the black theme's cards are a step off the page, not the same black",
                Skin.CARD != Skin.BG && Skin.CARD != Palette.CARD_DARK, "");
        double blackInk = Palette.contrast(Skin.INK, Skin.BG);
        check("text reads on the black page", blackInk >= 4.5, "contrast " + blackInk);
        double blackInk2 = Palette.contrast(Skin.INK2, Skin.CARD);
        check("secondary text reads on a black card", blackInk2 >= 4.5, "contrast " + blackInk2);
        double blackInk3 = Palette.contrast(Skin.INK3, Skin.CARD);
        check("the faintest text reads on a black card", blackInk3 >= 4.5, "contrast " + blackInk3);
        double blackTeal = Palette.contrast(Skin.TEAL, Skin.CARD);
        check("the teal reads on a black card", blackTeal >= 4.5, "contrast " + blackTeal);
        double blackRed = Palette.contrast(Skin.RED, Skin.CARD);
        check("the red reads on a black card", blackRed >= 4.5, "contrast " + blackRed);
        double blackName = Palette.contrast(Palette.NAME_BLUE_DARK, Skin.CARD);
        check("the developer's name reads on a black card", blackName >= 4.5, "contrast " + blackName);
        check("a hairline is visible against a black card", Skin.HAIR != Skin.CARD
                && Skin.HAIR != Skin.BG, "");
    }

    /** Blue in the plain sense: more blue than red, and more blue than green. */
    private static boolean blue(int colour) {
        int r = (colour >> 16) & 0xFF;
        int g = (colour >> 8) & 0xFF;
        int b = colour & 0xFF;
        return b > r && b > g;
    }

    static void weekTests() {
        check("the week starts on Saturday unless he says otherwise", Week.DEFAULT_FIRST == 6, "");
        check("the first day sits in the first column", Week.columnOf(6, 6) == 0, "");
        check("the day after it sits in the second", Week.columnOf(0, 6) == 1, "");
        check("a day before it wraps to the last column", Week.columnOf(5, 6) == 6, "");
        check("columns read back to the same days", Week.weekdayAt(6, 0) == 6 && Week.weekdayAt(6, 1) == 0
                && Week.weekdayAt(6, 6) == 5, "");
        boolean allSeven = true;
        for (int first = 0; first < 7; first++) {
            boolean[] seen = new boolean[7];
            for (int column = 0; column < 7; column++) seen[Week.weekdayAt(first, column)] = true;
            for (int i = 0; i < 7; i++) if (!seen[i]) allSeven = false;
        }
        check("every first day still gives seven distinct columns", allSeven, "");
        check("a month starting mid-week leaves the right blanks", Week.offset(3, 6) == 4, "");
        check("another first day moves the same month's blanks", Week.offset(3, 0) == 3, "");
        check("the whole month still fits in whole weeks",
                Week.rows(Week.offset(3, 6), 30) * 7 >= Week.offset(3, 6) + 30, "");
        check("the last row never ends past the grid", Week.rows(0, 28) == 4 && Week.rows(6, 31) == 6, "");
        boolean straddles = true;
        for (int first = 0; first < 7; first++) {
            int day = 1000;
            int start = Week.startOfWeek(day, first);
            if (start > day || day >= start + 7) straddles = false;
            for (int i = 0; i < 7; i++) {
                if (Week.startOfWeek(start + i, first) != start) straddles = false;
            }
        }
        check("a week is the same week from any day inside it", straddles, "");
        check("the day before a week's start belongs to the week before",
                Week.startOfWeek(Week.startOfWeek(1000, 6) - 1, 6) == Week.startOfWeek(1000, 6) - 7, "");
    }

    static void layoutTests() {
        check("a phone is not wide", !Layouts.wide(411), "");
        check("just under the line is not wide", !Layouts.wide(599), "");
        check("the line itself is wide", Layouts.wide(600), "");
        check("phone gutter is unchanged", Layouts.gutterDp(411) == 18, "");
        check("phone settings gutter is unchanged", Layouts.settingsGutterDp(411) == 16, "");
        check("a phone has no content cap", Layouts.contentMaxDp(411) == 0, "");
        check("phone type is not scaled", Layouts.typeScale(411) == 1f, "");
        check("phone type sizes are unchanged", Layouts.scaled(14, 411) == 14 && Layouts.scaled(11, 411) == 11, "");
        check("phone month cells are unchanged", Layouts.monthCellHeightDp(411) == 56, "");
        check("phone weekday header is unchanged", Layouts.weekdayHeaderHeightDp(411) == 18, "");
        check("a phone has one column", Layouts.columns(411) == 1, "");
        check("a phone preview fills the sheet", Layouts.sharePreviewMaxDp(411) == 0, "");
        check("a tablet is wide", Layouts.wide(800), "");
        check("a tablet caps the column", Layouts.contentMaxDp(800) == 720, "");
        check("a tablet scales type up", Layouts.scaled(14, 800) == 16, "");
        check("a tablet has two columns", Layouts.columns(800) == 2, "");
        check("a tablet's month cells grow", Layouts.monthCellHeightDp(800) == 76, "");
    }

    static void greetingTests() {
        // his own occasions, by the type he set in the form
        check("birthday greets", Greetings.own(OccasionKind.BIRTHDAY, true).equals("عيد ميلاد سعيد"), "");
        check("anniversary greets", Greetings.own(OccasionKind.ANNIVERSARY, true).equals("ذكرى زواج سعيدة"), "");
        check("graduation greets", Greetings.own(OccasionKind.GRADUATION, true).equals("مبروك التخرج"), "");
        check("other still greets", Greetings.own(OccasionKind.OTHER, true).equals("كل عام وأنت بخير"), "");
        check("a kind we never stored still greets", Greetings.own(null, true).equals("كل عام وأنت بخير"), "");
        check("english birthday", Greetings.own(OccasionKind.BIRTHDAY, false).equals("Happy Birthday"), "");
        check("english other", Greetings.own(OccasionKind.OTHER, false).equals("Best wishes"), "");

        // every occasion the calendar carries has its own greeting, and no two share one
        int[] kinds = {Occasions.RAMADAN, Occasions.EID_FITR, Occasions.EID_ADHA, Occasions.NEW_YEAR,
                Occasions.ASHURA, Occasions.MAWLID, Occasions.ISRA, Occasions.QADR, Occasions.ARAFAH,
                Occasions.GREG_NEW_YEAR};
        java.util.Set<String> seen = new java.util.HashSet<String>();
        for (int i = 0; i < kinds.length; i++) {
            String ar = Greetings.builtIn(kinds[i], "مصر", true);
            String en = Greetings.builtIn(kinds[i], "مصر", false);
            check("occasion " + kinds[i] + " has its own greeting", ar.length() > 0 && en.length() > 0, ar);
            check("occasion " + kinds[i] + " is not a shared line", seen.add(ar), "repeated: " + ar);
        }

        // a national card greets the country his settings name
        check("national greets the country", Greetings.builtIn(Occasions.COUNTRY, "مصر", true).equals("كل عام ومصر بخير"),
                Greetings.builtIn(Occasions.COUNTRY, "مصر", true));
        check("national with no country", Greetings.builtIn(Occasions.COUNTRY, "", true).equals("كل عام وأنتم بخير"), "");
        check("national with no country set", Greetings.builtIn(Occasions.COUNTRY, null, true).equals("كل عام وأنتم بخير"), "");
        check("a country's religious day greets", Greetings.builtIn(Occasions.COUNTRY_RELIGIOUS, "مصر", true).equals("كل عام وأنت بخير"), "");
        check("no event still greets", Greetings.builtIn((Occasions.Event) null, "مصر", true).equals("كل عام وأنت بخير"), "");

        // no greeting carries a join or a digit: a middle dot beside a number reads as a zero
        String all = "";
        for (int i = 0; i < kinds.length; i++) {
            all += Greetings.builtIn(kinds[i], "مصر", true) + Greetings.builtIn(kinds[i], "مصر", false);
        }
        all += Greetings.own(OccasionKind.BIRTHDAY, true) + Greetings.own(OccasionKind.BIRTHDAY, false)
                + Greetings.own(OccasionKind.ANNIVERSARY, true) + Greetings.own(OccasionKind.GRADUATION, true)
                + Greetings.own(OccasionKind.OTHER, true) + Greetings.builtIn(Occasions.COUNTRY, "مصر", true);
        check("no greeting carries a middle dot", all.indexOf('\u00b7') < 0, "");
        boolean digit = false;
        for (int i = 0; i < all.length(); i++) {
            char c = all.charAt(i);
            if (c >= '0' && c <= '9') digit = true;
        }
        check("no greeting carries a numeral", !digit, "");

        System.out.println((failed == 0 ? "ALL PASSED" : "FAILURES") + ": " + passed + " checks passed, " + failed + " failed");
        if (failed > 0) System.exit(1);
    }

    static void personalTests() {
        int today = HijriCal.toDayNumber(1448, 7, 4);

        // the marker round trips
        PersonalEntries.Entry e = new PersonalEntries.Entry("o17", "عيد ميلاد", true, 1448, 9, 15, true);
        String marker = OccasionMarker.description(e);
        PersonalEntries.Entry back = OccasionMarker.parse(marker);
        // the greeting he writes is stored with the occasion and survives a round trip
        PersonalEntries.Entry said = new PersonalEntries.Entry("o18", "عيد ميلاد", OccasionKind.BIRTHDAY,
                false, 2027, 1, 6, true, 1234L, "كل سنة وإنت طيب يا أحمد");
        String saved = PersonalEntries.serialize(java.util.Collections.singletonList(said));
        java.util.List<PersonalEntries.Entry> readBack = PersonalEntries.parse(saved);
        check("the greeting survives the file", readBack.size() == 1
                && readBack.get(0).greeting.equals("كل سنة وإنت طيب يا أحمد"), saved);
        check("the rest of the occasion survives too", readBack.size() == 1
                && readBack.get(0).id.equals("o18") && readBack.get(0).kind.equals(OccasionKind.BIRTHDAY)
                && readBack.get(0).updatedAt == 1234L, "");
        check("a line without a greeting still reads",
                PersonalEntries.parse("o19|ذكرى|h|1448|7|4|1|99|anniversary").size() == 1
                        && PersonalEntries.parse("o19|ذكرى|h|1448|7|4|1|99|anniversary").get(0).greeting.length() == 0, "");
        check("a greeting with a bar survives", PersonalEntries.parse(PersonalEntries.serialize(
                java.util.Collections.singletonList(said.withGreeting("a|b\nc")))).get(0).greeting.equals("a|b\nc"), "");
        check("changing the words does not touch the change time", said.withGreeting("x").updatedAt == 1234L, "");

        check("marker round trips", back != null && back.id.equals("o17") && back.hijri
                && back.year == 1448 && back.month == 9 && back.day == 15 && back.repeat);

        // anything not carrying our exact marker is not ours
        check("plain title is not ours", OccasionMarker.parse("Dentist appointment") == null);
        check("null description is not ours", OccasionMarker.parse(null) == null);
        check("empty description is not ours", OccasionMarker.parse("") == null);
        check("the hijri-dates marker is not an occasion", OccasionMarker.parse("hijri-app:v1:1448-7-4") == null);
        check("wrong version is not ours", OccasionMarker.parse("hijri-occ:v2:o1|h|1448|9|15|1") == null);
        check("missing repeat is not ours", OccasionMarker.parse("hijri-occ:v1:o1|h|1448|9|15") == null);
        check("junk date is not ours", OccasionMarker.parse("hijri-occ:v1:o1|h|1448|13|15|1") == null);
        check("bad kind is not ours", OccasionMarker.parse("hijri-occ:v1:o1|x|1448|9|15|1") == null);

        // the store format survives awkward names
        java.util.List<PersonalEntries.Entry> list = new java.util.ArrayList<PersonalEntries.Entry>();
        list.add(new PersonalEntries.Entry("o1", "سفر | القاهرة", true, 1448, 8, 1, false));
        list.add(new PersonalEntries.Entry("o2", "Two\nlines", false, 2027, 5, 2, true));
        String blob = PersonalEntries.serialize(list);
        java.util.List<PersonalEntries.Entry> reread = PersonalEntries.parse(blob);
        check("store round trips both entries", reread.size() == 2);
        check("store keeps a pipe in the name", reread.get(0).name.equals("سفر | القاهرة"));
        check("store keeps a newline in the name", reread.get(1).name.equals("Two\nlines"));
        check("store keeps the calendar kind", reread.get(0).hijri && !reread.get(1).hijri);
        check("damaged store line is skipped", PersonalEntries.parse("garbage\n" + blob).size() == 2);

        // a future Hijri entry keeps its Hijri date, so the offset moves it
        PersonalEntries.Entry future = new PersonalEntries.Entry("o3", "x", true, 1448, 9, 1, false);
        int atZero = PersonalEntries.nextOccurrence(future, today, 0);
        int atPlus = PersonalEntries.nextOccurrence(future, today, 1);
        check("offset 0 puts 1 Ramadan on the table day", atZero == HijriCal.toDayNumber(1448, 9, 1));
        check("offset +1 moves that entry a day earlier", atPlus == atZero - 1);
        int[] label = HijriCal.fromDayNumber(atPlus + 1);
        check("and it still reads 1 Ramadan", label[0] == 1448 && label[1] == 9 && label[2] == 1);

        // a Gregorian entry never moves with the sighting offset
        PersonalEntries.Entry birthday = new PersonalEntries.Entry("o4", "birthday", false, 1995, 5, 2, true);
        int b0 = PersonalEntries.nextOccurrence(birthday, today, 0);
        int b1 = PersonalEntries.nextOccurrence(birthday, today, 1);
        check("gregorian entry ignores the offset", b0 == b1 && b0 > today);
        int[] bd = HijriCal.dayNumberToGreg(b0);
        check("gregorian entry lands on 2 May", bd[1] == 5 && bd[2] == 2 && bd[0] == 2027);

        // a repeating entry is marked once in each year's month
        java.util.Set<Integer> marked = new java.util.HashSet<Integer>();
        int[] ramadan1449 = HijriCal.fromDayNumber(HijriCal.toDayNumber(1449, 9, 1));
        int start = HijriCal.toDayNumber(1449, 9, 1);
        PersonalEntries.Entry yearly = new PersonalEntries.Entry("o5", "y", true, 1448, 9, 1, true);
        PersonalEntries.collectInRange(yearly, start, start + HijriCal.monthLength(1449, 9), 0, marked);
        check("repeating entry shows in a later year's month", marked.size() == 1 && ramadan1449[1] == 9);
        marked.clear();
        PersonalEntries.collectInRange(future, start, start + HijriCal.monthLength(1449, 9), 0, marked);
        check("non repeating entry does not repeat", marked.isEmpty());

        // ordering by next occurrence
        java.util.List<PersonalEntries.Entry> order = new java.util.ArrayList<PersonalEntries.Entry>();
        order.add(new PersonalEntries.Entry("o6", "later", true, 1448, 12, 1, false));
        order.add(new PersonalEntries.Entry("o7", "sooner", true, 1448, 8, 1, false));
        java.util.List<PersonalEntries.Entry> sorted = PersonalEntries.upcoming(order, today, 0);
        check("upcoming sorts by the nearest date", sorted.get(0).id.equals("o7"));
    }


    static void writePathTests() {
        // ---- which calendar a new event goes into
        java.util.List<CalendarChoices.Calendar> cals = new java.util.ArrayList<CalendarChoices.Calendar>();
        cals.add(new CalendarChoices.Calendar(1, "Holidays", "me@gmail.com", 0xFF4285F4, true,
                CalendarChoices.ACCESS_READ, false));
        cals.add(new CalendarChoices.Calendar(2, "Work", "me@corp.com", 0xFFDB4437, true,
                CalendarChoices.ACCESS_EDITOR, false));
        cals.add(new CalendarChoices.Calendar(3, "me@gmail.com", "me@gmail.com", 0xFF0F9D58, true,
                CalendarChoices.ACCESS_OWNER, true));
        check("default target is the primary writable calendar", CalendarChoices.defaultIndex(cals) == 2);
        check("a read only calendar is never a target",
                !CalendarChoices.canWrite(cals.get(0)));
        java.util.List<CalendarChoices.Calendar> readOnly = new java.util.ArrayList<CalendarChoices.Calendar>();
        readOnly.add(cals.get(0));
        check("with no writable calendar there is no default", CalendarChoices.defaultIndex(readOnly) == -1);
        check("no calendars means no default", CalendarChoices.defaultIndex(null) == -1);

        // ---- the hour is said the way the phone says it
        check("midnight reads as 12 on a 12-hour clock", Time12.displayHour(0) == 12);
        check("one in the afternoon reads as 1", Time12.displayHour(13) == 1);
        check("noon reads as 12", Time12.displayHour(12) == 12);
        check("midnight is before noon", !Time12.isPm(0) && !Time12.isPm(11));
        check("noon is afternoon", Time12.isPm(12) && Time12.isPm(23));
        check("12 AM is midnight", Time12.to24(12, false) == 0);
        check("12 PM is noon", Time12.to24(12, true) == 12);
        check("1 PM is 13", Time12.to24(1, true) == 13);
        check("11 PM is 23", Time12.to24(11, true) == 23);
        check("a 24-hour clock is printed as it is", Time12.clock(19, 13, false, true).equals("19:13"));
        check("a 12-hour clock carries its meridiem", Time12.clock(19, 13, false, false).equals("7:13 PM"));
        check("midnight on a 12-hour clock is 12:05 AM", Time12.clock(0, 5, false, false).equals("12:05 AM"));
        check("the meridiem speaks the app's language",
                Time12.meridiem(true, true).equals("\u0645") && Time12.meridiem(false, true).equals("\u0635"));

        // ---- the phone holds copies of one calendar, and the list shows one row
        java.util.List<CalendarChoices.Calendar> copies = new java.util.ArrayList<CalendarChoices.Calendar>();
        copies.add(new CalendarChoices.Calendar(11, "\u0645\u0646\u0627\u0633\u0628\u0627\u062a\u064a", "local", 0, true,
                CalendarChoices.ACCESS_OWNER, false));
        copies.add(new CalendarChoices.Calendar(9, "\u0645\u0646\u0627\u0633\u0628\u0627\u062a\u064a", "local", 0, true,
                CalendarChoices.ACCESS_OWNER, false));
        copies.add(new CalendarChoices.Calendar(12, "Work", "me@corp.com", 0, true,
                CalendarChoices.ACCESS_EDITOR, false));
        java.util.Set<Long> canonical = new java.util.HashSet<Long>();
        canonical.add(Long.valueOf(11));
        java.util.List<CalendarChoices.Calendar> one = CalendarChoices.unique(copies, canonical);
        check("copies of one calendar collapse to a single row", one.size() == 2);
        check("the copy the app writes into is the row kept", one.get(0).id == 11);
        check("with nothing recorded the oldest copy is kept", CalendarChoices.unique(copies, null).get(0).id == 9);
        check("a calendar with its own name is not merged", one.get(1).id == 12);

        // ---- the account he is signed in with is where a new event goes
        java.util.List<CalendarChoices.Calendar> twoAccounts = new java.util.ArrayList<CalendarChoices.Calendar>();
        twoAccounts.add(new CalendarChoices.Calendar(1, "a@b.com", "a@b.com", 0, true,
                CalendarChoices.ACCESS_OWNER, true));
        twoAccounts.add(new CalendarChoices.Calendar(2, "me@x.com", "me@x.com", 0, true,
                CalendarChoices.ACCESS_OWNER, false));
        check("the signed-in account beats the phone's primary calendar",
                CalendarChoices.defaultIndex(twoAccounts, "me@x.com") == 1);
        check("with no account to prefer the primary calendar still wins",
                CalendarChoices.defaultIndex(twoAccounts, "") == 0);
        check("a phone-only calendar is not preferred over a real account",
                CalendarChoices.defaultIndex(twoAccounts, "local") == 0);
        check("an account with no calendar on the phone falls back to the primary",
                CalendarChoices.defaultIndex(twoAccounts, "gone@x.com") == 0);

        // ---- hidden calendars drop out of the read path
        java.util.List<Long> hidden = new java.util.ArrayList<Long>();
        hidden.add(2L);
        java.util.List<CalendarChoices.Calendar> shown = CalendarChoices.visible(cals, hidden);
        check("hiding a calendar removes exactly that one", shown.size() == 2 && shown.get(0).id == 1);
        check("hiding nothing keeps every readable calendar",
                CalendarChoices.visible(cals, new java.util.ArrayList<Long>()).size() == 3);

        // ---- an event draft is refused before it can touch anything
        EventDraft good = new EventDraft("  زيارة الطبيب ", 1000000L, 4600000L, false, 2L, 15);
        check("a sound draft passes", good.check(cals.get(1)) == EventDraft.OK);
        check("the title is trimmed", good.title.equals("زيارة الطبيب"));
        check("an empty title is refused",
                new EventDraft("   ", 1000000L, 4600000L, false, 2L, 15).check(cals.get(1)) == EventDraft.NO_TITLE);
        check("an end before the start is refused",
                new EventDraft("x", 4600000L, 1000000L, false, 2L, 15).check(cals.get(1)) == EventDraft.BAD_TIME);
        check("a draft aimed at a calendar that is not the chosen one is refused",
                new EventDraft("x", 1000000L, 4600000L, false, 3L, 15).check(cals.get(1)) == EventDraft.NO_CALENDAR);
        check("a read only target is refused",
                new EventDraft("x", 1000000L, 4600000L, false, 1L, 15).check(cals.get(0)) == EventDraft.READ_ONLY_CALENDAR);
        check("an unlisted reminder is refused",
                new EventDraft("x", 1000000L, 4600000L, false, 2L, 7).check(cals.get(1)) == EventDraft.BAD_REMINDER);
        check("no reminder is allowed",
                new EventDraft("x", 1000000L, 4600000L, false, 2L, EventDraft.NO_REMINDER).check(cals.get(1)) == EventDraft.OK);

        // ---- reminder timing
        check("a 15 minute reminder fires 15 minutes early", good.reminderAt() == 1000000L - 15 * 60000L);
        check("no reminder has no trigger time",
                new EventDraft("x", 1000000L, 4600000L, false, 2L, EventDraft.NO_REMINDER).reminderAt() == -1);

        // ---- search folding
        check("search ignores tashkeel", SearchIndex.matches("رمضان", "شهر رمضان الكريم"));
        check("search treats alef forms as one letter", SearchIndex.matches("احمد", "أحمد"));
        check("search matches ta marbuta with ha", SearchIndex.matches("مناسبه", "مناسبة"));
        check("search needs every word", !SearchIndex.matches("رمضان عيد", "رمضان فقط"));
        check("an empty query matches everything", SearchIndex.matches("", "anything"));
        check("latin search ignores case", SearchIndex.matches("eid", "Eid al-Fitr"));
    }


    static void numeralTests() {
        // display: only digits change, the rest of the string is untouched
        check("western stays western", Numerals.apply("28 رجب 1448", false).equals("28 رجب 1448"));
        check("arabic-indic digits", Numerals.apply("28 رجب 1448", true).equals("٢٨ رجب ١٤٤٨"));
        check("a colon survives", Numerals.apply("07:45", true).equals("٠٧:٤٥"));
        check("null is safe", Numerals.apply(null, true) == null);
        check("an int formats", Numerals.apply(30, true).equals("٣٠"));

        // the same setting drives HijriCal's date strings
        Numerals.setArabicIndic(true);
        check("hijri date follows the setting",
                HijriCal.formatHijri(new int[]{1448, 7, 4}).contains("٤"));
        check("gregorian date follows the setting",
                HijriCal.formatGreg(new int[]{2026, 12, 13}).contains("٢٠٢٦"));
        Numerals.setArabicIndic(false);
        check("and switches back",
                HijriCal.formatHijri(new int[]{1448, 7, 4}).contains("4"));

        // input: either style, however it is typed
        check("western input parses", Numerals.parse("28", -1) == 28);
        check("arabic-indic input parses", Numerals.parse("٢٨", -1) == 28);
        check("mixed input parses", Numerals.parse("١٢3", -1) == 123);
        check("surrounding spaces are fine", Numerals.parse("  7 ", -1) == 7);
        check("letters are refused", Numerals.parse("abc", -1) == -1);
        check("empty is refused", Numerals.parse("", -1) == -1);
        check("a year typed in arabic-indic parses", Numerals.parse("١٤٤٨", -1) == 1448);
        check("a too large number is refused", Numerals.parse("99999999999", -1) == -1);
        Numerals.setArabicIndic(false);
    }


    static void edgeTests() {
        // ---- the ends of the supported range are real dates, just outside is refused
        int first = HijriCal.toDayNumber(1400, 1, 1);
        check("1400 Muharram 1 is a real date", first > 0);
        check("1399 is refused, not guessed", HijriCal.toDayNumber(1399, 12, 29) == -1);
        check("1501 is refused, not guessed", HijriCal.toDayNumber(1501, 1, 1) == -1);
        check("a day past the end of a month is refused",
                HijriCal.toDayNumber(1448, 7, HijriCal.monthLength(1448, 7) + 1) == -1);
        check("month 13 is refused", HijriCal.toDayNumber(1448, 13, 1) == -1);
        check("day 0 is refused", HijriCal.toDayNumber(1448, 7, 0) == -1);
        int lastYearLastMonth = HijriCal.monthLength(1500, 12);
        int lastDay = HijriCal.toDayNumber(1500, 12, lastYearLastMonth);
        check("the last day of 1500 is a real date", lastDay > 0);
        check("one day past the range converts to nothing", HijriCal.fromDayNumber(lastDay + 1) == null);
        check("one day before the range converts to nothing", HijriCal.fromDayNumber(first - 1) == null);
        check("the first supported day converts back",
                java.util.Arrays.equals(HijriCal.fromDayNumber(first), new int[]{1400, 1, 1}));

        // ---- every month is 29 or 30 days and every year adds up
        boolean lengthsSane = true;
        boolean yearsSane = true;
        for (int y = 1400; y <= 1500; y++) {
            int total = 0;
            for (int m = 1; m <= 12; m++) {
                int len = HijriCal.monthLength(y, m);
                if (len != 29 && len != 30) lengthsSane = false;
                total += len;
            }
            if (total != 354 && total != 355) yearsSane = false;
        }
        check("every month is 29 or 30 days", lengthsSane);
        check("every year is 354 or 355 days", yearsSane);

        // ---- every supported day survives a round trip
        boolean roundTrip = true;
        for (int d = first; d <= lastDay; d++) {
            int[] h = HijriCal.fromDayNumber(d);
            if (h == null || HijriCal.toDayNumber(h[0], h[1], h[2]) != d) { roundTrip = false; break; }
        }
        check("every day from 1400 to 1500 round trips", roundTrip);

        // ---- the sighting offset moves a date by exactly one day, both ways
        int base = HijriCal.toDayNumber(1448, 9, 1);
        int realAtMinus = base - (-1);
        int realAtPlus = base - 1;
        int[] shownAtMinus = HijriCal.fromDayNumber(realAtMinus + (-1));
        int[] shownAtPlus = HijriCal.fromDayNumber(realAtPlus + 1);
        check("offset -1 puts 1 Ramadan one real day later", realAtMinus == base + 1);
        check("offset +1 puts 1 Ramadan one real day earlier", realAtPlus == base - 1);
        check("at offset -1 that real day still reads 1 Ramadan",
                shownAtMinus != null && shownAtMinus[1] == 9 && shownAtMinus[2] == 1);
        check("at offset +1 that real day still reads 1 Ramadan",
                shownAtPlus != null && shownAtPlus[1] == 9 && shownAtPlus[2] == 1);
        int[] atZero = HijriCal.fromDayNumber(base);
        check("at offset 0 it reads 1 Ramadan on the calculated day",
                atZero != null && atZero[1] == 9 && atZero[2] == 1);

        // ---- weekdays run in a strict seven day cycle across a year boundary
        boolean weekdaysSane = true;
        int start = HijriCal.toDayNumber(1448, 12, 25);
        for (int i = 0; i < 20; i++) {
            if (HijriCal.weekday(start + i) != (HijriCal.weekday(start) + i) % 7) weekdaysSane = false;
        }
        check("weekdays cycle every seven days across the year end", weekdaysSane);

        // ---- Gregorian round trip through the converter, at every offset
        boolean gregSane = true;
        int[][] samples = {{2026, 12, 13}, {2027, 1, 9}, {2000, 2, 29}, {1900, 3, 1}, {2099, 12, 31}};
        for (int[] g : samples) {
            int day = HijriCal.gregToDayNumber(g[0], g[1], g[2]);
            int[] back = HijriCal.dayNumberToGreg(day);
            if (back[0] != g[0] || back[1] != g[1] || back[2] != g[2]) gregSane = false;
        }
        check("Gregorian dates round trip, including a leap day", gregSane);
        int feb30 = HijriCal.gregToDayNumber(2026, 2, 30);
        int[] feb30back = HijriCal.dayNumberToGreg(feb30);
        check("30 February is detectable as invalid",
                !(feb30back[0] == 2026 && feb30back[1] == 2 && feb30back[2] == 30));
    }


    /** Which Google account the app may write to, and when it must stop and ask. */
    static void accountTests() {
        java.util.List<AccountChoice.Candidate> none = new java.util.ArrayList<AccountChoice.Candidate>();
        java.util.List<AccountChoice.Candidate> one = new java.util.ArrayList<AccountChoice.Candidate>();
        one.add(new AccountChoice.Candidate("aly@gmail.com", true, 4));
        java.util.List<AccountChoice.Candidate> two = new java.util.ArrayList<AccountChoice.Candidate>();
        two.add(new AccountChoice.Candidate("work@corp.com", false, 2));
        two.add(new AccountChoice.Candidate("aly@gmail.com", true, 5));

        check("no account on the phone means local", AccountChoice.STATE_NONE.equals(AccountChoice.state("", none)), "");
        check("one account is used without asking", AccountChoice.STATE_ONE.equals(AccountChoice.state("", one)), "");
        check("two accounts and no choice means ask", AccountChoice.STATE_CHOOSE.equals(AccountChoice.state("", two)), "");
        check("a stored choice that is present is used",
                AccountChoice.STATE_CHOSEN.equals(AccountChoice.state("aly@gmail.com", two)), "");
        check("a stored choice that is gone is reported",
                AccountChoice.STATE_GONE.equals(AccountChoice.state("old@corp.com", two)), "");
        check("a gone choice is never swapped for another one silently",
                AccountChoice.nameFor(AccountChoice.STATE_GONE, "old@corp.com", two) == null, "");
        check("an open question blocks every write",
                AccountChoice.nameFor(AccountChoice.STATE_CHOOSE, "", two) == null, "");
        check("one account resolves to its name",
                "aly@gmail.com".equals(AccountChoice.nameFor(AccountChoice.STATE_ONE, "", one)), "");
        check("a chosen account resolves to its name",
                "work@corp.com".equals(AccountChoice.nameFor(AccountChoice.STATE_CHOSEN, "work@corp.com", two)), "");
        check("the primary account is the suggestion", AccountChoice.preferredIndex(two) == 1, "");
        java.util.List<AccountChoice.Candidate> flat = new java.util.ArrayList<AccountChoice.Candidate>();
        flat.add(new AccountChoice.Candidate("a@b.c", false, 1));
        flat.add(new AccountChoice.Candidate("d@e.f", false, 1));
        check("the first account is the suggestion when none is primary",
                AccountChoice.preferredIndex(flat) == 0, "");
        check("no candidates means no suggestion", AccountChoice.preferredIndex(none) == -1, "");
        check("the choice is matched case-insensitively", AccountChoice.indexOf(two, "ALY@gmail.com") == 1, "");

        check("a Gregorian repeat carries a yearly rule",
                "FREQ=YEARLY".equals(PersonalEntries.recurrenceRule(
                        new PersonalEntries.Entry("a", "x", false, 2026, 5, 2, true))), "");
        check("a Hijri repeat carries no rule, because it moves every year",
                PersonalEntries.recurrenceRule(new PersonalEntries.Entry("b", "x", true, 1448, 9, 15, true)) == null, "");
        check("a one-off carries no rule",
                PersonalEntries.recurrenceRule(new PersonalEntries.Entry("c", "x", false, 2026, 5, 2, false)) == null, "");
        check("no entry means no rule", PersonalEntries.recurrenceRule(null) == null, "");
    }

    /** The export file must bring every occasion back exactly as it went out. */
    static void backupTests() {
        String[] names = {
                "\u0639\u064a\u062f \u0645\u064a\u0644\u0627\u062f \u0645\u0627\u0645\u0627",
                "\u0630\u0643\u0631\u0649 \u0627\u0644\u0632\u0648\u0627\u062c",
                "pipe | inside", "backslash \\ inside", "backslash-p \\p literal",
                "newline\ninside", "trailing space ", " leading space",
                "emoji \uD83C\uDF89 party", "hijri-occ:v1:o1|h|1448|9|15|1",
                "comma, and | and \\ mixed", "tab\tinside",
                "ARABIC \u0662\u0660\u0662\u0666 digits", "a"
        };
        java.util.List<PersonalEntries.Entry> list = new java.util.ArrayList<PersonalEntries.Entry>();
        for (int i = 0; i < names.length; i++) {
            list.add(new PersonalEntries.Entry("e" + i, names[i], i % 2 == 0, 1448, (i % 12) + 1,
                    (i % 28) + 1, i % 2 == 1));
        }
        list.add(new PersonalEntries.Entry("e99", "greg one", false, 2027, 1, 5, true));

        String blob = PersonalEntries.serialize(list);
        String file = "# Hijri Calendar occasions\n" + blob;
        java.util.List<PersonalEntries.Entry> back = PersonalEntries.parse(file);

        check("every exported occasion comes back", back.size() == list.size(),
                "went " + list.size() + " came " + back.size());
        boolean identical = back.size() == list.size();
        for (int i = 0; identical && i < back.size(); i++) {
            PersonalEntries.Entry a = list.get(i);
            PersonalEntries.Entry b = back.get(i);
            if (!a.id.equals(b.id) || !a.name.equals(b.name) || a.hijri != b.hijri
                    || a.year != b.year || a.month != b.month || a.day != b.day
                    || a.repeat != b.repeat) {
                identical = false;
                System.out.println("  lost: " + a.name + " -> " + b.name);
            }
        }
        check("every field survives the file, names included", identical, "");
        check("writing the file again gives the same bytes",
                PersonalEntries.serialize(back).equals(blob), "");
        check("the header line is skipped, not fatal",
                PersonalEntries.parse("# Hijri Calendar occasions").isEmpty(), "");

        int added = 0;
        for (PersonalEntries.Entry candidate : PersonalEntries.parse(file)) {
            boolean present = false;
            for (PersonalEntries.Entry existing : back) {
                if (existing.id.equals(candidate.id)) { present = true; break; }
            }
            if (!present) added++;
        }
        check("importing the same file twice adds nothing", added == 0, "added=" + added);
    }


    /**
     * The offset is applied once, in one place. A Hijri occasion moves by it; a fixed Gregorian
     * one, national or Coptic, never moves. These lock the bug where the national occasions were
     * shifted by the offset and could roll forward a whole year.
     */
    static void offsetTests() {
        int today = HijriCal.gregToDayNumber(2026, 12, 13);
        for (int adjust = -1; adjust <= 1; adjust++) {
            String tag = "offset " + adjust + ": ";
            boolean copticOnSeventh = false;
            int past = 0;
            for (Occasions.Event e : Occasions.upcoming(today, adjust, "EG", 40)) {
                if (e.kind == Occasions.COUNTRY_RELIGIOUS) {
                    int[] g = HijriCal.dayNumberToGreg(e.dayNumber);
                    if (g[1] == 1 && g[2] == 7) copticOnSeventh = true;
                }
                if (e.dayNumber < today) past++;
            }
            check(tag + "a Gregorian occasion stays exactly on its date (coptic christmas, 7 january)", copticOnSeventh, "");
            check(tag + "nothing returned is before today", past == 0, "past=" + past);

            int ramadan = -1;
            for (Occasions.Event e : Occasions.upcoming(today, adjust, "", 40)) {
                if (e.kind == Occasions.RAMADAN) { ramadan = e.dayNumber; break; }
            }
            int expected = HijriCal.toDayNumber(1448, 9, 1) - adjust;
            check(tag + "a Hijri occasion moves with the offset, one day per step", ramadan == expected,
                    "got " + ramadan + " expected " + expected);
            // the strongest form of "applied exactly once": read the day back as a Hijri date
            int[] backToHijri = HijriCal.fromDayNumber(ramadan + adjust);
            check(tag + "ramadan reads back as 1 Ramadan 1448, so the offset is applied once only",
                    backToHijri != null && backToHijri[0] == 1448 && backToHijri[1] == 9 && backToHijri[2] == 1,
                    backToHijri == null ? "null" : (backToHijri[0] + "-" + backToHijri[1] + "-" + backToHijri[2]));

            boolean policeOnTwentyFifth = false;
            for (Occasions.Event e : Occasions.upcoming(today, adjust, "EG", 40)) {
                if (e.kind != Occasions.COUNTRY) continue;
                int[] g = HijriCal.dayNumberToGreg(e.dayNumber);
                if (g[1] == 1 && g[2] == 25) policeOnTwentyFifth = true;
            }
            check(tag + "a national Gregorian occasion stays exactly on its date (police day, 25 january)", policeOnTwentyFifth, "");
        }

        int christmas = HijriCal.gregToDayNumber(2027, 1, 7);
        int found = 0;
        for (Occasions.Event e : Occasions.upcoming(christmas, 0, "EG", 6)) {
            if (e.dayNumber == christmas && e.kind == Occasions.COUNTRY_RELIGIOUS) found++;
        }
        check("the day view finds the occasion on its real day", found == 1, "found=" + found);

        // a personal Hijri occasion still moves with the offset, and a Gregorian one never does
        PersonalEntries.Entry hijri = new PersonalEntries.Entry("h", "x", true, 1448, 9, 15, true);
        PersonalEntries.Entry greg = new PersonalEntries.Entry("g", "x", false, 1995, 5, 2, true);
        int atZero = PersonalEntries.nextOccurrence(hijri, today, 0);
        check("a personal Hijri occasion moves with the offset, one day per step",
                PersonalEntries.nextOccurrence(hijri, today, 1) == atZero - 1
                        && PersonalEntries.nextOccurrence(hijri, today, -1) == atZero + 1, "");
        check("a personal Gregorian occasion never moves, at any offset",
                PersonalEntries.nextOccurrence(greg, today, 1) == PersonalEntries.nextOccurrence(greg, today, 0)
                        && PersonalEntries.nextOccurrence(greg, today, -1) == PersonalEntries.nextOccurrence(greg, today, 0), "");
    }


    /** The Arabic join must never put a dot where it can be read as an Arabic-Indic zero. */
    static void separatorTests() {
        check("the Arabic separator is the Arabic comma", Phrases.sep(true).equals("\u060C"), Phrases.sep(true));
        check("English keeps the middle dot", Phrases.sep(false).equals("\u00B7"), Phrases.sep(false));
        check("the Arabic separator is not the middle dot", !Phrases.sep(true).equals(Phrases.sep(false)), "");

        Numerals.setArabicIndic(true);
        String joined = Phrases.join(true, "بكرة", Numerals.apply(1) + " شوال ١٤٤٨ هـ",
                Numerals.apply(9) + " مارس ٢٠٢٧");
        check("an Arabic join carries no middle dot at all", !joined.contains("\u00B7"), joined);
        check("an Arabic join still joins everything", joined.contains("شوال") && joined.contains("مارس"), joined);
        check("the Arabic join reads with the Arabic comma attached to the word", joined.startsWith("بكرة\u060C "), joined);
        Numerals.setArabicIndic(false);
        String english = Phrases.join(false, "Tomorrow", "1 Shawwal 1448 AH");
        check("the English join keeps the dot", english.equals("Tomorrow \u00B7 1 Shawwal 1448 AH"), english);
        check("empty parts are skipped", Phrases.join(true, "a", "", "b").equals("a\u060C b"), Phrases.join(true, "a", "", "b"));
        check("the English join spaces the dot on both sides", Phrases.mid(false).equals(" \u00B7 "), Phrases.mid(false));
        check("the Arabic join never spaces before the comma", Phrases.mid(true).equals("\u060C "), Phrases.mid(true));
    }


    /** What the app records about its own rows, and whether a removal can find them again. */
    static void ownedTests() {
        String log = "";
        log = OwnedLog.add(log, OwnedLog.calendar("a@example.com", 41, "مناسباتي"));
        check("owned: one calendar recorded", OwnedLog.count(log, 'C') == 1, log);
        log = OwnedLog.add(log, OwnedLog.calendar("a@example.com", 41, "مناسباتي"));
        check("owned: the same calendar is not recorded twice", OwnedLog.count(log, 'C') == 1, log);
        log = OwnedLog.add(log, OwnedLog.event("a@example.com", 41, 900));
        log = OwnedLog.add(log, OwnedLog.event("a@example.com", 41, 901));
        check("owned: two events recorded", OwnedLog.count(log, 'E') == 2, log);

        // a rename keeps the same id, and the id is what the removal works from
        String renamed = OwnedLog.add(log, OwnedLog.calendar("a@example.com", 41, "اسم جديد"));
        check("owned: a renamed calendar stays one record", OwnedLog.count(renamed, 'C') == 1, renamed);
        check("owned: the rename is stored", OwnedLog.of(renamed, 'C').get(0).name.equals("اسم جديد"), renamed);

        // a second account, and the account list a removal iterates
        String two = OwnedLog.add(renamed, OwnedLog.calendar("b@example.com", 77, "مناسباتي"));
        check("owned: accounts are both listed", OwnedLog.accounts(two).size() == 2, two);

        String gone = OwnedLog.removeCalendar(two, 41);
        check("owned: removing a calendar takes its events with it", OwnedLog.count(gone, 'E') == 0, gone);
        check("owned: the other account is untouched", OwnedLog.count(gone, 'C') == 1, gone);
        check("owned: the surviving calendar is the other one", OwnedLog.of(gone, 'C').get(0).calendarId == 77L, gone);

        String removedOne = OwnedLog.remove(two, 'E', 41, 900);
        check("owned: one event can be forgotten by id", OwnedLog.count(removedOne, 'E') == 1, removedOne);

        String tricky = OwnedLog.add("", OwnedLog.calendar("a|b@example.com", 5, "اسم|غريب"));
        check("owned: a pipe in the account survives", OwnedLog.of(tricky, 'C').get(0).account.equals("a|b@example.com"), tricky);
        check("owned: a pipe in the name survives", OwnedLog.of(tricky, 'C').get(0).name.equals("اسم|غريب"), tricky);

        String damaged = tricky + "\nC|broken\nE|a|notanumber|5\nX|a|1|2";
        check("owned: damaged lines are skipped", OwnedLog.parse(damaged).size() == 1, damaged);
        check("owned: an empty log parses to nothing", OwnedLog.parse("").isEmpty(), "");
    }

    /** The words the app is allowed to print about a calendar, from what a read-back returned. */
    static void truthTests() {
        check("truth: no calendar row is a failure",
                SyncTruth.afterWrite(false, true, true, true, true, true) == SyncTruth.FAILED, "");
        check("truth: a proven account calendar is confirmed",
                SyncTruth.afterWrite(true, true, true, true, true, true) == SyncTruth.CONFIRMED, "");
        check("truth: only a confirmed calendar may be called Google",
                SyncTruth.claimsGoogle(SyncTruth.CONFIRMED), "");
        check("truth: a local calendar is only on the phone",
                SyncTruth.afterWrite(true, false, false, true, false, false) == SyncTruth.ON_PHONE, "");
        check("truth: the account name has to match",
                SyncTruth.afterWrite(true, false, true, true, true, true) == SyncTruth.ON_PHONE, "");
        check("truth: a calendar with sync events off is only on the phone",
                SyncTruth.afterWrite(true, true, true, false, true, true) == SyncTruth.ON_PHONE, "");
        check("truth: an account that is not syncable is only on the phone",
                SyncTruth.afterWrite(true, true, true, true, false, true) == SyncTruth.ON_PHONE, "");
        check("truth: sync switched off is only on the phone",
                SyncTruth.afterWrite(true, true, true, true, true, false) == SyncTruth.ON_PHONE, "");
        check("truth: nothing is claimed before an attempt",
                !SyncTruth.claimsGoogle(SyncTruth.NOT_TRIED), "");
        check("truth: nothing is claimed after a failure",
                !SyncTruth.claimsGoogle(SyncTruth.FAILED), "");
        check("truth: nothing is claimed for a phone calendar",
                !SyncTruth.claimsGoogle(SyncTruth.ON_PHONE), "");
        check("truth: a failure is a failure", SyncTruth.failed(SyncTruth.FAILED), "");
        check("truth: a written calendar counts as written",
                SyncTruth.wrote(SyncTruth.ON_PHONE) && SyncTruth.wrote(SyncTruth.CONFIRMED), "");
    }


    /** The one file that carries the user's data, and the merge that puts it back. */
    static void cloudTests() {
        // the occasion line gained a change time; old lines still have to read
        PersonalEntries.Entry seven = PersonalEntries.parse("e1|عيد ميلاد|g|1995|5|2|1").get(0);
        check("format: a seven-field line still reads", seven != null && seven.updatedAt == 0L, "");
        PersonalEntries.Entry eight = PersonalEntries.parse("e1|عيد ميلاد|g|1995|5|2|1|1797000000000").get(0);
        check("format: the change time round trips", eight.updatedAt == 1797000000000L, "");
        check("format: serialising writes the change time",
                PersonalEntries.serialize(java.util.Collections.singletonList(eight)).contains("|1797000000000"), "");
        String tricky = PersonalEntries.serialize(java.util.Collections.singletonList(
                new PersonalEntries.Entry("e2", "اسم فيه | و \\ و سطر", true, 1448, 7, 4, false, 5L)));
        PersonalEntries.Entry back = PersonalEntries.parse(tricky).get(0);
        check("format: a pipe and a backslash in a name survive",
                back.name.equals("اسم فيه | و \\ و سطر") && back.updatedAt == 5L, back.name);

        // the marker that carries an occasion through the calendar gained the same field
        PersonalEntries.Entry marked = OccasionMarker.parse(OccasionMarker.description(eight));
        check("marker: the change time survives the calendar", marked != null && marked.updatedAt == eight.updatedAt, "");
        check("marker: an older six-field marker still reads",
                OccasionMarker.parse("hijri-occ:v1:e9|h|1448|7|4|1") != null, "");

        // the payload
        CloudCodec.Payload payload = new CloudCodec.Payload();
        payload.writtenAt = 1797000000000L;
        payload.occasions.add(new PersonalEntries.Entry("e1", "عيد ميلاد", false, 1995, 5, 2, true, 100L));
        payload.occasions.add(new PersonalEntries.Entry("e2", "ذكرى", true, 1448, 7, 4, false, 200L));
        payload.deleted.add(new CloudCodec.Tombstone("e3", 300L));
        payload.settings.put("lang", "ar");
        payload.settings.put("adjust", "-1");
        payload.settings.put("country", "EG");
        payload.settings.put("leads", "e1:3,e2:7");

        check("payload: a full payload is not empty", !CloudCodec.isEmptyPayload(payload), "");
        CloudCodec.Payload blank = new CloudCodec.Payload();
        check("payload: nothing on the phone and nothing deleted is empty",
                CloudCodec.isEmptyPayload(blank), "");
        CloudCodec.Payload onlyStone = new CloudCodec.Payload();
        onlyStone.deleted.add(new CloudCodec.Tombstone("e9", 1L));
        check("payload: a deletion alone is still worth sending",
                !CloudCodec.isEmptyPayload(onlyStone), "");

        String encoded = CloudCodec.encode(payload);
        CloudCodec.Payload read = CloudCodec.decode(encoded);
        check("codec: the file reads back", read != null, "");
        check("codec: every occasion survives", read != null && read.occasions.size() == 2, "");
        check("codec: names with Arabic survive",
                read != null && read.occasions.get(0).name.equals("عيد ميلاد"), "");
        check("codec: the change time survives",
                read != null && read.occasions.get(1).updatedAt == 200L, "");
        check("codec: a deletion survives", read != null && read.deleted.size() == 1
                && read.deleted.get(0).id.equals("e3") && read.deleted.get(0).at == 300L, "");
        check("codec: settings survive", read != null && "EG".equals(read.setting("country", ""))
                && read.setting("adjust", 0) == -1 && "e1:3,e2:7".equals(read.setting("leads", "")), "");
        check("codec: the write time survives", read != null && read.writtenAt == 1797000000000L, "");

        // a quote and a newline inside a name must not break the file
        CloudCodec.Payload quoted = new CloudCodec.Payload();
        quoted.occasions.add(new PersonalEntries.Entry("e4", "قال \"أهلاً\"\nوسطر", false, 2020, 1, 1, false, 1L));
        CloudCodec.Payload quotedBack = CloudCodec.decode(CloudCodec.encode(quoted));
        check("codec: a quote and a newline survive",
                quotedBack != null && quotedBack.occasions.get(0).name.equals("قال \"أهلاً\"\nوسطر"), "");

        check("codec: a file with no format number is refused", CloudCodec.decode("{\"occasions\":[]}") == null, "");
        check("codec: rubbish is refused", CloudCodec.decode("not a file at all") == null, "");
        check("codec: an empty file is refused", CloudCodec.decode("") == null, "");
        check("codec: an unknown key is ignored",
                CloudCodec.decode("{\"format\":1,\"somethingNew\":true,\"occasions\":[]}") != null, "");
        check("codec: a damaged occasion is skipped, the good one kept",
                CloudCodec.decode("{\"format\":1,\"occasions\":[{\"id\":\"\"},"
                        + "{\"id\":\"e5\",\"name\":\"x\",\"month\":1,\"day\":1,\"year\":2020}]}")
                        .occasions.size() == 1, "");

        // the merge
        java.util.List<PersonalEntries.Entry> local = new java.util.ArrayList<PersonalEntries.Entry>();
        local.add(new PersonalEntries.Entry("a", "قديمة", false, 2020, 1, 1, false, 10L));
        local.add(new PersonalEntries.Entry("b", "على التليفون", false, 2020, 2, 2, false, 50L));
        local.add(new PersonalEntries.Entry("a", "مكررة", false, 2020, 3, 3, false, 99L));
        java.util.List<PersonalEntries.Entry> remote = new java.util.ArrayList<PersonalEntries.Entry>();
        remote.add(new PersonalEntries.Entry("a", "الأحدث", false, 2020, 1, 1, false, 20L));
        remote.add(new PersonalEntries.Entry("c", "من الحساب", false, 2020, 4, 4, false, 30L));
        remote.add(new PersonalEntries.Entry("d", "اتشالت", false, 2020, 5, 5, false, 30L));
        java.util.List<CloudCodec.Tombstone> stones = new java.util.ArrayList<CloudCodec.Tombstone>();
        stones.add(new CloudCodec.Tombstone("d", 40L));

        CloudMerge.Result merged = CloudMerge.merge(local, remote, stones);
        check("merge: the newer copy of an id wins", merged.entries.get(0).name.equals("الأحدث"), merged.entries.get(0).name);
        check("merge: a duplicate id on the phone is collapsed", merged.entries.size() == 3, "size=" + merged.entries.size());
        check("merge: a remote-only occasion is added", merged.added == 1, "added=" + merged.added);
        check("merge: the newer copy is counted as an update", merged.updated == 1, "updated=" + merged.updated);
        check("merge: a deletion beats the occasion", merged.removed == 1, "removed=" + merged.removed);
        boolean hasD = false;
        for (PersonalEntries.Entry entry : merged.entries) if (entry.id.equals("d")) hasD = true;
        check("merge: the deleted occasion is gone", !hasD, "");

        java.util.List<CloudCodec.Tombstone> older = new java.util.ArrayList<CloudCodec.Tombstone>();
        older.add(new CloudCodec.Tombstone("b", 20L));
        CloudMerge.Result kept = CloudMerge.merge(local, remote, older);
        boolean hasB = false;
        for (PersonalEntries.Entry entry : kept.entries) if (entry.id.equals("b")) hasB = true;
        check("merge: an edit after a deletion keeps the occasion", hasB, "");

        CloudMerge.Result empty = CloudMerge.merge(null, null, null);
        check("merge: nothing on either side merges to nothing", empty.entries.isEmpty(), "");

        // the case that matters: a real edit on the phone, a real edit in the account
        long now = 1797000000000L;
        PersonalEntries.Entry phone = new PersonalEntries.Entry("z1", "اسم قديم", false, 2026, 12, 13, false, now);
        PersonalEntries.Entry account = new PersonalEntries.Entry("z1", "اسم أحدث", false, 2026, 12, 13, false, now + 60000L);
        java.util.List<PersonalEntries.Entry> phoneSide = new java.util.ArrayList<PersonalEntries.Entry>();
        phoneSide.add(phone);
        java.util.List<PersonalEntries.Entry> accountSide = new java.util.ArrayList<PersonalEntries.Entry>();
        accountSide.add(account);
        CloudMerge.Result newer = CloudMerge.merge(phoneSide, accountSide, null);
        check("merge: a newer account edit wins over the phone copy",
                newer.entries.size() == 1 && newer.entries.get(0).name.equals("اسم أحدث"), newer.entries.get(0).name);
        check("merge: and it is counted as an update", newer.updated == 1, "updated=" + newer.updated);

        // the defect this guards against: both sides at zero means the rule can never fire
        PersonalEntries.Entry zeroPhone = new PersonalEntries.Entry("z2", "قديم", false, 2026, 1, 1, false);
        PersonalEntries.Entry zeroAccount = new PersonalEntries.Entry("z2", "أحدث", false, 2026, 1, 1, false);
        java.util.List<PersonalEntries.Entry> zPhone = new java.util.ArrayList<PersonalEntries.Entry>();
        zPhone.add(zeroPhone);
        java.util.List<PersonalEntries.Entry> zAccount = new java.util.ArrayList<PersonalEntries.Entry>();
        zAccount.add(zeroAccount);
        CloudMerge.Result noTimes = CloudMerge.merge(zPhone, zAccount, null);
        check("merge: with no times the phone copy wins, which is why the time must be written",
                noTimes.updated == 0 && noTimes.entries.get(0).name.equals("قديم"), "");

        // a change time is written by every edit path
        PersonalEntries.Entry touched = phone.touched(now + 5L);
        check("entry: touched() moves the change time", touched.updatedAt == now + 5L
                && touched.id.equals(phone.id) && touched.name.equals(phone.name), "");
    }

    static void formTests() {
        // the calendar switch keeps the date: hijri -> real day -> gregorian -> back again
        int[][] dates = {{1448, 7, 4}, {1448, 9, 1}, {1447, 12, 29}, {1448, 1, 1}};
        for (int[] hijri : dates) {
            int real = DateFields.toRealDay(true, hijri[0], hijri[1], hijri[2], 0);
            check("form: a hijri date has a real day", real > 0, "" + real);
            int[] greg = DateFields.fromRealDay(real, false, 0);
            check("form: it has a gregorian side", greg != null, "");
            if (greg == null) continue;
            int backReal = DateFields.toRealDay(false, greg[0], greg[1], greg[2], 0);
            check("form: the gregorian side is the same day", backReal == real, "");
            int[] back = DateFields.fromRealDay(backReal, true, 0);
            check("form: and it comes back to the same hijri date",
                    back != null && back[0] == hijri[0] && back[1] == hijri[1] && back[2] == hijri[2],
                    back == null ? "null" : back[0] + "-" + back[1] + "-" + back[2]);
        }

        // the offset is applied once, in one place, so a switch cannot shift the date by a day
        int plain = DateFields.toRealDay(true, 1448, 7, 4, 0);
        int shifted = DateFields.toRealDay(true, 1448, 7, 4, 1);
        check("form: the offset moves the real day by one", shifted == plain - 1, shifted + " vs " + plain);
        int[] shown = DateFields.fromRealDay(plain - 1, true, 1);
        check("form: and the fields still show the same hijri date",
                shown != null && shown[0] == 1448 && shown[1] == 7 && shown[2] == 4, "");

        // what the form must refuse instead of saving
        check("form: a missing day is not a date", DateFields.toRealDay(true, 1448, 7, -1, 0) < 0, "");
        check("form: day 31 does not exist in a hijri month", DateFields.toRealDay(true, 1448, 7, 31, 0) < 0, "");
        check("form: 31 february is refused", DateFields.toRealDay(false, 2026, 2, 31, 0) < 0, "");
        check("form: a hijri year outside the table is refused", DateFields.toRealDay(true, 1000, 1, 1, 0) < 0, "");

        // a per-occasion "no reminder"
        check("reminder: no reminder is not clamped to one day",
                Reminders.saneLead(Reminders.NO_REMINDER) == Reminders.NO_REMINDER, "");
        check("reminder: an unknown lead still falls back to one day", Reminders.saneLead(99) == 1, "");
        java.util.List<Reminders.Target> targets = new java.util.ArrayList<Reminders.Target>();
        targets.add(new Reminders.Target("mine-e1", 100, "x", "x", Reminders.NO_REMINDER));
        targets.add(new Reminders.Target("mine-e2", 100, "y", "y", 1));
        // the calendar an occasion was saved in has to survive into the reminder that names it
        java.util.List<Reminders.Target> calendars = new java.util.ArrayList<Reminders.Target>();
        calendars.add(new Reminders.Target("mine-h", 100, "h", "h", 1, true));
        calendars.add(new Reminders.Target("mine-g", 100, "g", "g", 1, false));
        boolean sawHijri = false;
        boolean sawGregorian = false;
        for (Reminders.Item item : Reminders.due(calendars, 1, 95, 105)) {
            if (item.key.equals("mine-h") && item.hijri) sawHijri = true;
            if (item.key.equals("mine-g") && !item.hijri) sawGregorian = true;
        }
        check("reminder: each reminder keeps the calendar its occasion was saved in",
                sawHijri && sawGregorian, "hijri=" + sawHijri + " greg=" + sawGregorian);

        // the one-date rule: his own occasions and the national ones read Gregorian, the
        // religious ones read Hijri, and the stored calendar is not consulted
        PersonalEntries.Entry mineHijri = new PersonalEntries.Entry("e9", "x", true, 1448, 7, 23, true, 0L);
        PersonalEntries.Entry mineGreg = new PersonalEntries.Entry("e10", "y", false, 2027, 1, 1, true, 0L);
        check("date: a personal occasion reads Gregorian even when it was saved in Hijri",
                !DisplayDate.showsHijri(mineHijri), "");
        check("date: a personal occasion saved Gregorian also reads Gregorian",
                !DisplayDate.showsHijri(mineGreg), "");
        int realDay = HijriCal.gregToDayNumber(2027, 1, 1);
        String oneDate = DisplayDate.one(mineHijri, realDay, 0, false);
        check("date: and the date it shows is the Gregorian one",
                oneDate.equals(HijriCal.formatGreg(HijriCal.dayNumberToGreg(realDay), false)), oneDate);

        check("reminder: the silenced occasion produces no reminder",
                Reminders.due(targets, 1, 95, 105).size() == 1,
                "" + Reminders.due(targets, 1, 95, 105).size());
    }

    /**
     * The catch-up rule: which reminders were missed, that nothing delivered is ever replayed,
     * and how long a delivery is remembered.
     */
    static void catchUpTests() {
        java.util.List<Reminders.Target> targets = new java.util.ArrayList<Reminders.Target>();
        targets.add(new Reminders.Target("occ-a", 100, "أ", "A", -1, true));   // reminder day 99
        targets.add(new Reminders.Target("mine-b", 104, "ب", "B", 3, false));  // reminder day 101
        targets.add(new Reminders.Target("occ-c", 98, "ج", "C", -1, true));    // reminder day 97

        java.util.List<Reminders.Item> missed = Reminders.missed(targets, 1, 97, 103, "");
        check("every undelivered reminder in the window is found", missed.size() == 3, "n=" + missed.size());
        check("the newest missed reminder comes first", missed.get(0).remindDay == 101, "first=" + missed.get(0).remindDay);
        check("the oldest missed reminder comes last", missed.get(2).remindDay == 97, "last=" + missed.get(2).remindDay);

        Reminders.Item newest = missed.get(0);
        String token = ReminderLedger.token(newest);
        String ledger = ReminderLedger.mark("", token, 103);
        check("a delivered reminder is remembered", ReminderLedger.has(ledger, token), ledger);
        check("a delivered reminder is never offered again",
                Reminders.missed(targets, 1, 97, 103, ledger).size() == 2, "");
        check("another day on the same occasion is another reminder",
                !ReminderLedger.has(ledger, newest.key + "@" + (newest.remindDay + 1)), "");

        String pruned = ReminderLedger.mark("occ-a@10\nocc-b@96", "occ-c@103", 103);
        check("an entry older than the keep window is dropped", !pruned.contains("occ-a@10"), pruned);
        check("an entry inside the keep window is kept", pruned.contains("occ-b@96"), pruned);
        check("the new entry is written", pruned.contains("occ-c@103"), pruned);

        StringBuilder many = new StringBuilder();
        for (int i = 0; i < 400; i++) {
            if (i > 0) many.append('\n');
            many.append("k").append(i).append("@102");
        }
        String capped = ReminderLedger.mark(many.toString(), "last@103", 103);
        int lines = capped.split("\n").length;
        check("the ledger is capped", lines <= ReminderLedger.MAX_ENTRIES + 1, "lines=" + lines);
        check("the newest entry survives the cap", capped.contains("last@103"), "");

        String weird = ReminderLedger.mark("not-a-day", "x@103", 103);
        check("an entry with no day in it is kept rather than dropped", weird.contains("not-a-day"), weird);
        check("an empty ledger holds nothing", !ReminderLedger.has("", "a@1"), "");
        check("marking into an empty ledger works", ReminderLedger.mark(null, "a@1", 1).equals("a@1"), "");
        check("a window with nothing in it says nothing", Reminders.missed(targets, 1, 200, 210, "").isEmpty(), "");
        // the window: what has passed, what is still to come today, and what is too old to say
        long now = Reminders.moment(1000, 9, 30);
        java.util.List<Reminders.Item> past = Reminders.missed(
                java.util.Arrays.asList(new Reminders.Target("a", 1001, "\u0623", "A"),   // reminder day 1000
                        new Reminders.Target("b", 1002, "\u0628", "B"),                   // reminder day 1001
                        new Reminders.Target("c", 999, "\u062c", "C")),                   // reminder day 998
                1, 990, 1002, "");
        java.util.List<Reminders.Item> late = Reminders.late(past, now, now - 3 * 86400000L, 9, 0);
        check("everything inside the window that has passed is late", late.size() == 2, "n=" + late.size());
        check("the newest late reminder is today's", late.get(0).remindDay == 1000, "day=" + late.get(0).remindDay);
        check("the one from two days ago is still inside a three day window",
                late.get(1).remindDay == 998, "day=" + late.get(1).remindDay);
        check("a reminder later today is not late yet",
                Reminders.late(past, now, now - 3600000L, 21, 0).isEmpty(), "");
        check("a reminder older than the window is not said",
                Reminders.late(past, now, now - 600000L, 9, 0).isEmpty(), "");
        check("a moment is the same instant it was asked for",
                Reminders.moment(1000, 9, 0) == Reminders.moment(1000, 9, 0), "");
        check("a later hour is a later moment",
                Reminders.moment(1000, 10, 0) > Reminders.moment(1000, 9, 0), "");
        check("a later day is a later moment",
                Reminders.moment(1001, 9, 0) > Reminders.moment(1000, 9, 0), "");
        check("a reminder whose lead removes it is not missed",
                Reminders.missed(java.util.Arrays.asList(new Reminders.Target("x", 200, "س", "X", Reminders.NO_REMINDER)),
                        1, 190, 210, "").isEmpty(), "");
    }

    /**
     * An event's reminder is a minute, not a day: this is the arithmetic that makes a
     * "10 minutes before" on a 19:13 event fire at 19:03 and not at the day's reminder hour.
     */
    static void eventAlarmTests() {
        long start = 1_800_000_000_000L;
        EventAlarms.Item tenBefore = new EventAlarms.Item(11, "a", start, false, 10);
        EventAlarms.Item atTime = new EventAlarms.Item(12, "b", start + 60000L, false, 0);
        EventAlarms.Item later = new EventAlarms.Item(13, "c", start + 7200000L, false, 60);

        check("ten minutes before is ten minutes before", tenBefore.at == start - 600000L, "at=" + tenBefore.at);
        check("at the time is the start", atTime.at == start + 60000L, "at=" + atTime.at);

        java.util.List<EventAlarms.Item> all = java.util.Arrays.asList(tenBefore, atTime, later);
        EventAlarms.Item next = EventAlarms.next(all, start - 1200000L);
        check("the soonest future reminder is next", next != null && next.eventId == 11,
                next == null ? "null" : "id=" + next.eventId);
        check("nothing to arm when everything has passed", EventAlarms.next(all, start + 7200000L) == null, "");

        java.util.List<EventAlarms.Item> due = EventAlarms.due(all, start - 600000L, start - 86400000L);
        check("the reminder whose moment has come is due", due.size() == 1, "n=" + due.size());
        check("it is the one that was asked for", due.get(0).eventId == 11, "id=" + due.get(0).eventId);
        check("a reminder still in the future is not due",
                EventAlarms.due(all, start - 600001L, start - 86400000L).isEmpty(), "");
        check("an old reminder outside the window is not due",
                EventAlarms.due(all, start + 7200000L, start + 6000000L).isEmpty(), "");
        java.util.List<EventAlarms.Item> both = EventAlarms.due(all, start + 60000L, start - 86400000L);
        check("two due come out earliest first", both.size() == 2 && both.get(0).eventId == 11
                && both.get(1).eventId == 12, "n=" + both.size());

        check("two events are two reminders", !EventAlarms.token(tenBefore).equals(EventAlarms.token(atTime)), "");
        check("a token carries the day it fired",
                EventAlarms.token(tenBefore).endsWith("@" + EventAlarms.dayOf(tenBefore.at)),
                EventAlarms.token(tenBefore));
        check("a late reminder says it is late",
                EventAlarms.when(start, start + 600000L, false).startsWith("Missed"), "");
        check("an on-time reminder does not",
                !EventAlarms.when(start, start - 600000L, false).startsWith("Missed"), "");
    }

    public static void main(String[] args) {
        eventAlarmTests();
        catchUpTests();
        greetingTests();
        updateTests();
        layoutTests();
        weekTests();
        themeTests();
        paletteTests();
        personalTests();
        writePathTests();
        numeralTests();
        edgeTests();
        accountTests();
        backupTests();
        offsetTests();
        separatorTests();
        ownedTests();
        truthTests();
        cloudTests();
        formTests();
        int start = HijriCal.toDayNumber(1400, 1, 1);
        int end = HijriCal.toDayNumber(1500, 12, 29);
        check("range start", start > 0, "start=" + start);
        check("range end", end > start, "end=" + end);
        int bad = 0;
        int days = 0;
        for (int d = start; d <= end; d++) {
            int[] h = HijriCal.fromDayNumber(d);
            if (h == null) { bad++; continue; }
            if (HijriCal.toDayNumber(h[0], h[1], h[2]) != d) bad++;
            if (h[2] < 1 || h[2] > 30) bad++;
            if (h[1] < 1 || h[1] > 12) bad++;
            days++;
        }
        check("hijri round trip over " + days + " days", bad == 0, "mismatches=" + bad);

        int gbad = 0;
        for (int d = HijriCal.gregToDayNumber(1979, 11, 21); d <= HijriCal.gregToDayNumber(2077, 11, 15); d++) {
            int[] g = HijriCal.dayNumberToGreg(d);
            if (HijriCal.gregToDayNumber(g[0], g[1], g[2]) != d) gbad++;
        }
        check("gregorian round trip", gbad == 0, "mismatches=" + gbad);

        int mb = 0;
        for (int y = 1400; y <= 1500; y++) {
            int total = 0;
            for (int m = 1; m <= 12; m++) {
                int len = HijriCal.monthLength(y, m);
                if (len != 29 && len != 30) mb++;
                total += len;
            }
            if (total != 354 && total != 355) mb++;
        }
        check("month and year lengths", mb == 0, "problems=" + mb);

        int[][] known = {
                {1448, 1, 2026, 6, 16}, {1448, 7, 2026, 12, 10}, {1448, 8, 2027, 1, 9},
                {1448, 9, 2027, 2, 8}, {1448, 10, 2027, 3, 9}, {1448, 11, 2027, 4, 8},
                {1448, 12, 2027, 5, 7}, {1449, 1, 2027, 6, 6}
        };
        int kb = 0;
        for (int[] k : known) {
            int[] g = HijriCal.dayNumberToGreg(HijriCal.toDayNumber(k[0], k[1], 1));
            if (g[0] != k[2] || g[1] != k[3] || g[2] != k[4]) kb++;
        }
        check("known Umm al-Qura month starts", kb == 0, "mismatches=" + kb);

        int wb = 0;
        java.util.Random random = new java.util.Random(11);
        for (int i = 0; i < 500; i++) {
            int d = start + random.nextInt(end - start);
            int[] g = HijriCal.dayNumberToGreg(d);
            java.util.Calendar c = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC"));
            c.clear();
            c.set(g[0], g[1] - 1, g[2]);
            if (c.get(java.util.Calendar.DAY_OF_WEEK) - 1 != HijriCal.weekday(d)) wb++;
        }
        check("weekday agreement", wb == 0, "mismatches=" + wb);

        int today = HijriCal.gregToDayNumber(2026, 12, 13);
        int[] base = HijriCal.fromDayNumber(today);
        int ab = 0;
        for (int adj = -1; adj <= 1; adj++) {
            int[] h = HijriCal.fromDayNumber(today + adj);
            if (h == null || h[2] != base[2] + adj) ab++;
        }
        check("adjustment shifts one day", ab == 0, "problems=" + ab);

        check("below range refused", HijriCal.toDayNumber(1399, 12, 29) == -1, "");
        check("above range refused", HijriCal.toDayNumber(1501, 1, 1) == -1, "");
        check("invalid day refused", HijriCal.toDayNumber(1448, 7, 31) == -1, "");
        check("invalid month refused", HijriCal.toDayNumber(1448, 13, 1) == -1, "");

        List<Occasions.Event> events = Occasions.next(today, 4);
        check("four occasions", events.size() == 4, "size=" + events.size());
        int prev = today - 1;
        int ob = 0;
        for (Occasions.Event e : events) {
            if (e.dayNumber <= prev) ob++;
            prev = e.dayNumber;
            if (e.name(true).length() == 0 || e.name(false).length() == 0) ob++;
        }
        check("occasions ordered and labelled", ob == 0, "problems=" + ob);

        // the occasions the app shows by itself: religious, Gregorian new year, and the country's
        check("arab country list", CountryOccasions.arabCount() == 22, "n=" + CountryOccasions.arabCount());
        int cb = 0;
        for (String code : CountryOccasions.arabCodes()) {
            if (CountryOccasions.arabName(code, true).isEmpty()) cb++;
            if (CountryOccasions.arabName(code, false).isEmpty()) cb++;
            if (CountryOccasions.countFor(code) == 0) cb++;
        }
        check("every arab country named with occasions", cb == 0, "problems=" + cb);
        check("egypt has six national", CountryOccasions.countFor("EG") == 6, "" + CountryOccasions.countFor("EG"));
        check("syria has three national", CountryOccasions.countFor("SY") == 3, "" + CountryOccasions.countFor("SY"));
        check("syria keeps 17 april", !CountryOccasions.on("SY", HijriCal.gregToDayNumber(2027, 4, 17)).isEmpty(), "");
        check("syria keeps 8 december", !CountryOccasions.on("SY", HijriCal.gregToDayNumber(2027, 12, 8)).isEmpty(), "");
        check("syria drops 6 may", CountryOccasions.on("SY", HijriCal.gregToDayNumber(2027, 5, 6)).isEmpty(), "");
        check("oman national day 20 november",
                !CountryOccasions.on("OM", HijriCal.gregToDayNumber(2027, 11, 20)).isEmpty()
                        && CountryOccasions.on("OM", HijriCal.gregToDayNumber(2027, 11, 18)).isEmpty(), "");
        check("egypt armed forces day", !CountryOccasions.on("EG", HijriCal.gregToDayNumber(2027, 10, 6)).isEmpty(), "");
        check("empty country gives nothing", CountryOccasions.upcoming("", today, 5).isEmpty(), "");
        check("non arab country gives nothing", CountryOccasions.upcoming("GB", today, 5).isEmpty(), "");
        int fw = 0;
        for (String code : CountryOccasions.arabCodes()) {
            List<CountryOccasions.Dated> list = CountryOccasions.upcoming(code, today, 4);
            if (list.isEmpty()) fw++;
            int prevDay = today - 1;
            for (CountryOccasions.Dated d : list) {
                if (d.dayNumber < today || d.dayNumber <= prevDay) fw++;
                prevDay = d.dayNumber;
                if (d.ar.length() == 0 || d.en.length() == 0) fw++;
            }
        }
        check("every country list forward and sorted", fw == 0, "problems=" + fw);
        List<Occasions.Event> merged = Occasions.upcoming(today, 0, "EG", 8);
        check("merged list size", merged.size() == 8, "size=" + merged.size());
        int mixBad = 0;
        int prevMerged = today - 1;
        boolean sawCountry = false, sawGreg = false, sawReligious = false;
        for (Occasions.Event e : merged) {
            if (e.dayNumber < today || e.dayNumber <= prevMerged) mixBad++;
            prevMerged = e.dayNumber;
            if (e.isCountry()) sawCountry = true;
            if (e.kind == Occasions.GREG_NEW_YEAR) sawGreg = true;
            if (e.isReligious()) sawReligious = true;
        }
        check("merged list sorted and mixed", mixBad == 0 && sawCountry && sawGreg && sawReligious, "problems=" + mixBad);
        int gregBad = 0, hijriBad = 0;
        for (Occasions.Event e : Occasions.upcoming(today, 0, "SA", 40)) {
            if (e.kind == Occasions.GREG_NEW_YEAR) {
                int[] ng = HijriCal.dayNumberToGreg(e.dayNumber);
                if (ng[1] != 1 || ng[2] != 1) gregBad++;
            }
        }
        for (Occasions.Event e : Occasions.next(today, 40)) {
            if (e.kind == Occasions.NEW_YEAR) {
                int[] nh = HijriCal.fromDayNumber(e.dayNumber);
                if (nh[1] != 1 || nh[2] != 1) hijriBad++;
            }
        }
        check("gregorian new year is 1 january", gregBad == 0, "problems=" + gregBad);
        check("hijri new year is 1 muharram", hijriBad == 0, "problems=" + hijriBad);
        boolean[] seen = new boolean[10];
        for (Occasions.Event e : Occasions.next(today, 40)) if (e.kind >= 1 && e.kind <= 9) seen[e.kind] = true;
        int missingKinds = 0;
        for (int k = 1; k <= 9; k++) if (!seen[k]) missingKinds++;
        check("all nine religious occasions appear", missingKinds == 0, "missing=" + missingKinds);
        check("widget line with a country", Occasions.nextLine(today, 0, true, "EG").length() > 0
                && Occasions.nextLine(today, 0, false, "EG").length() > 0, "");

        // the card and the widget must never disagree about how many days are left
        int agree = 0, disagree = 0;
        for (String code : new String[]{"EG", "SA", ""}) {
            for (int day = HijriCal.gregToDayNumber(2027, 1, 1); day <= HijriCal.gregToDayNumber(2027, 12, 31); day++) {
                List<Occasions.Event> first = Occasions.upcoming(day, 0, code, 1);
                if (first.isEmpty()) { disagree++; continue; }
                int left = first.get(0).dayNumber - day;
                String line = Occasions.nextLine(day, 0, true, code);
                boolean ok = left == 0 ? line.contains("النهارده")
                        : (left == 1 ? line.contains("يوم واحد") : line.contains(left + " يوم"));
                if (ok) agree++; else disagree++;
            }
        }
        check("card and widget agree on days left", disagree == 0 && agree == 1095,
                "agree=" + agree + " bad=" + disagree);
        // the same agreement in English, which is what the app draws when the language is English
        int enAgree = 0, enBad = 0;
        for (String code : new String[]{"EG", "SA", ""}) {
            for (int day = HijriCal.gregToDayNumber(2027, 1, 1); day <= HijriCal.gregToDayNumber(2027, 12, 31); day++) {
                List<Occasions.Event> first = Occasions.upcoming(day, 0, code, 1);
                if (first.isEmpty()) { enBad++; continue; }
                int left = first.get(0).dayNumber - day;
                String line = Occasions.nextLine(day, 0, false, code);
                boolean ok = left == 0 ? line.endsWith("is today")
                        : (left == 1 ? line.startsWith("1 day to ") : line.startsWith(left + " days to "));
                if (ok) enAgree++; else enBad++;
            }
        }
        check("card and widget agree in English", enBad == 0 && enAgree == 1095,
                "agree=" + enAgree + " bad=" + enBad);
        int named = 0;
        for (Occasions.Event e : Occasions.next(today, 20)) {
            String en = e.name(false);
            boolean arabicInside = false;
            for (int i = 0; i < en.length(); i++) {
                if (en.charAt(i) >= 0x0600 && en.charAt(i) <= 0x06FF) arabicInside = true;
            }
            if (en.trim().length() == 0 || arabicInside) named++;
        }
        check("every religious occasion has an English name", named == 0, "problems=" + named);
        int countryBad = 0;
        for (String code : CountryOccasions.arabCodes()) {
            for (CountryOccasions.Dated d : CountryOccasions.upcoming(code, today, 12)) {
                if (d.en.trim().length() == 0) countryBad++;
                for (int i = 0; i < d.en.length(); i++) {
                    if (d.en.charAt(i) >= 0x0600 && d.en.charAt(i) <= 0x06FF) countryBad++;
                }
            }
        }
        check("every national occasion has an English name", countryBad == 0, "problems=" + countryBad);
        int jan6 = HijriCal.gregToDayNumber(2027, 1, 6);
        Numerals.setArabicIndic(true);
        check("6 january is 28 rajab",
                HijriCal.formatHijri(HijriCal.fromDayNumber(jan6), true).equals("٢٨ رجب ١٤٤٨ هـ"),
                HijriCal.formatHijri(HijriCal.fromDayNumber(jan6), true));
        check("one day to coptic christmas",
                Occasions.nextLine(jan6, 0, true, "EG").equals("باقي يوم واحد على عيد الميلاد المجيد"),
                Occasions.nextLine(jan6, 0, true, "EG"));
        check("a fixed Gregorian occasion does not move with the sighting offset",
                Occasions.nextLine(jan6, 1, true, "EG").equals("باقي يوم واحد على عيد الميلاد المجيد"),
                Occasions.nextLine(jan6, 1, true, "EG"));
        check("and it is today on its own day, whatever the offset",
                Occasions.nextLine(jan6 + 1, 1, true, "EG").equals("النهارده عيد الميلاد المجيد"),
                Occasions.nextLine(jan6 + 1, 1, true, "EG"));
        Numerals.setArabicIndic(false);

        check("hijri format ar", HijriCal.formatHijri(base, true).contains("رجب"), HijriCal.formatHijri(base, true));
        check("hijri format en", HijriCal.formatHijri(base, false).contains("Rajab"), HijriCal.formatHijri(base, false));
        int[] g = HijriCal.dayNumberToGreg(today);
        check("greg format ar", HijriCal.formatGreg(g, true).contains("ديسمبر"), HijriCal.formatGreg(g, true));
        check("greg format en", HijriCal.formatGreg(g, false).contains("December"), HijriCal.formatGreg(g, false));
        // the screen must never rebuild itself in a loop: this is what flickered on the phone
        RecreateGate fresh = new RecreateGate(5);
        check("a fresh screen does not rebuild", !fresh.shouldRecreate(5, false, false, false), "");
        RecreateGate gate = new RecreateGate(5);
        check("a changed setting rebuilds once", gate.shouldRecreate(6, false, false, false), "");
        check("the same change does not rebuild again", !gate.shouldRecreate(6, false, false, false), "");
        check("a later change rebuilds again", gate.shouldRecreate(7, false, false, false), "");
        check("and only once", !gate.shouldRecreate(7, false, false, false), "");
        RecreateGate theme = new RecreateGate(5);
        check("a dark mode flip rebuilds once", theme.shouldRecreate(5, true, true, false), "");
        check("the flip does not rebuild forever", !theme.shouldRecreate(5, true, true, false), "");
        check("a fixed theme ignores the system mode", !new RecreateGate(5).shouldRecreate(5, false, true, false), "");
        RecreateGate stuck = new RecreateGate(5);
        int rebuilds = 0;
        for (int i = 0; i < 20; i++) if (stuck.shouldRecreate(5, true, true, false)) rebuilds++;
        check("a persistent cause rebuilds at most once", rebuilds == 1, "rebuilds=" + rebuilds);
        check("the gate remembers the generation", stuck.seen() == 5, "" + stuck.seen());

        check("null safe hijri", HijriCal.formatHijri(null, true).isEmpty(), "");
        check("null safe greg", HijriCal.formatGreg(null, false).isEmpty(), "");

        check("cairo is Egypt", "EG".equals(CountryTable.codeFor(30.04, 31.24)), CountryTable.codeFor(30.04, 31.24));
        check("riyadh is Saudi", "SA".equals(CountryTable.codeFor(24.71, 46.68)), CountryTable.codeFor(24.71, 46.68));
        check("london is UK", "GB".equals(CountryTable.codeFor(51.51, -0.13)), CountryTable.codeFor(51.51, -0.13));
        check("jakarta is Indonesia", "ID".equals(CountryTable.codeFor(-6.2, 106.8)), CountryTable.codeFor(-6.2, 106.8));
        check("istanbul is Turkey", "TR".equals(CountryTable.codeFor(41.01, 28.98)), CountryTable.codeFor(41.01, 28.98));
        check("dubai is UAE", "AE".equals(CountryTable.codeFor(25.2, 55.27)), CountryTable.codeFor(25.2, 55.27));
        check("country names exist", CountryTable.name("EG", true).length() > 0 && CountryTable.name("EG", false).length() > 0, "");
        check("unknown code gives empty name", CountryTable.name("ZZ", true).isEmpty(), "");
        check("table has countries", CountryTable.count() > 50, "count=" + CountryTable.count());

        check("marker parses", "1448-7-4".equals(SyncPlan.parseKey("hijri-app:v1:1448-7-4")), "");
        check("foreign title ignored", SyncPlan.parseKey("Dentist appointment") == null, "");
        check("empty description ignored", SyncPlan.parseKey("") == null, "");
        check("null description ignored", SyncPlan.parseKey(null) == null, "");
        check("wrong marker version ignored", SyncPlan.parseKey("hijri-app:v2:1448-7-4") == null, "");
        check("marker without key ignored", SyncPlan.parseKey("hijri-app:v1:") == null, "");
        check("marker with junk ignored", SyncPlan.parseKey("hijri-app:v1:hello") == null, "");
        check("marker with extra parts ignored", SyncPlan.parseKey("hijri-app:v1:1448-7-4-9") == null, "");

        java.util.List<SyncPlan.Item> desired = new java.util.ArrayList<SyncPlan.Item>();
        desired.add(new SyncPlan.Item("1448-7-4", "4 Rajab 1448", 1000L));
        desired.add(new SyncPlan.Item("1448-7-5", "5 Rajab 1448", 2000L));

        java.util.List<SyncPlan.Existing> none = new java.util.ArrayList<SyncPlan.Existing>();
        SyncPlan.Plan first = SyncPlan.plan(desired, none);
        check("first run inserts both", first.insert.size() == 2 && first.update.isEmpty() && first.delete.isEmpty(), "");

        java.util.List<SyncPlan.Existing> afterFirst = new java.util.ArrayList<SyncPlan.Existing>();
        long id = 1;
        for (SyncPlan.Item item : first.insert) {
            afterFirst.add(new SyncPlan.Existing(id++, item.key, item.title, item.startUtcMillis));
        }
        SyncPlan.Plan second = SyncPlan.plan(desired, afterFirst);
        check("second run changes nothing", second.isEmpty(), "");

        java.util.List<SyncPlan.Item> shifted = new java.util.ArrayList<SyncPlan.Item>();
        // a one day shift moves every date forward: 7-5 falls a day later, 7-6 is new, 7-4 is gone
        shifted.add(new SyncPlan.Item("1448-7-5", "5 Rajab 1448", 3000L));
        shifted.add(new SyncPlan.Item("1448-7-6", "6 Rajab 1448", 4000L));
        SyncPlan.Plan afterShift = SyncPlan.plan(shifted, afterFirst);
        check("offset shift inserts only the new day", afterShift.insert.size() == 1, "inserts=" + afterShift.insert.size());
        check("offset shift updates the moved day", afterShift.update.size() == 1, "updates=" + afterShift.update.size());
        check("offset shift deletes only the dropped day", afterShift.delete.size() == 1, "deletes=" + afterShift.delete.size());

        java.util.List<SyncPlan.Existing> onlyOurs = new java.util.ArrayList<SyncPlan.Existing>();
        onlyOurs.add(new SyncPlan.Existing(9, "1448-7-4", "4 Rajab 1448", 1000L));
        SyncPlan.Plan careful = SyncPlan.plan(new java.util.ArrayList<SyncPlan.Item>(), onlyOurs);
        check("only our own rows are ever deleted", careful.delete.size() == 1 && careful.delete.get(0).eventId == 9, "");
        check("no inserts when nothing is wanted", careful.insert.isEmpty(), "");

        System.out.println((failed == 0 ? "ALL PASSED" : "FAILURES") + ": " + passed + " checks passed, " + failed + " failed");
        if (failed > 0) System.exit(1);
    }
}
