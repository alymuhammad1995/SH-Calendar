import com.aly.hijricalendar.CountryOccasions;
import com.aly.hijricalendar.DisplayDate;
import com.aly.hijricalendar.HijriCal;
import com.aly.hijricalendar.Numerals;
import com.aly.hijricalendar.Occasions;
import com.aly.hijricalendar.Palette;
import com.aly.hijricalendar.PersonalEntries;
import com.aly.hijricalendar.Phrases;
import com.aly.hijricalendar.Week;
import java.awt.*;
import java.awt.geom.Ellipse2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.List;
import javax.imageio.ImageIO;

/**
 * The whole home page as 2.16.14 draws it, rendered tall and then cut into the screens a phone
 * actually shows. A study from the app's own engine, strings, colours and bundled fonts, at 2x.
 */
public final class HomePage {
    static final int SCALE = 2;
    static final int WIDTH_DP = 412, HEIGHT_DP = 892, GUTTER_DP = 18, PAGE_TOP_DP = 26;
    static final int PAD_DP = 16, CARD_GAP_DP = 12;

    static Font plex, plexBold;
    static int BG, CARD, INK, INK2, INK3, TEAL, TEAL_WASH, TEAL_TEXT, FIELD, HAIR;
    static boolean dark;
    static int today, adjust = 0;

    public static void main(String[] args) throws Exception {
        Numerals.setArabicIndic(true);
        plex = Font.createFont(Font.TRUETYPE_FONT, new File("res/font/plex_ar_regular.ttf"));
        plexBold = Font.createFont(Font.TRUETYPE_FONT, new File("res/font/plex_ar_bold.ttf"));
        today = HijriCal.gregToDayNumber(2026, 12, 14);
        page(false, "/downloads/home-page-light", "home-lower");
        page(true, "/downloads/home-page-dark", "home-lower-dark");
    }

    static int px(int dp) { return dp * SCALE; }
    static int px(float dp) { return Math.round(dp * SCALE); }

    static void palette(boolean d) {
        dark = d;
        BG = d ? 0xFF14100F : 0xFFF7F4F2;
        CARD = d ? 0xFF1E1918 : 0xFFFFFFFF;
        INK = d ? 0xFFFCFAF9 : 0xFF17120F;
        INK2 = d ? 0xFFCFC7C3 : 0xFF4A4441;
        INK3 = d ? 0xFFB0A7A3 : 0xFF635C59;
        TEAL = d ? 0xFF7FC0AE : 0xFF2F7D6C;
        TEAL_WASH = d ? 0xFF22302C : 0xFFEAF2EF;
        TEAL_TEXT = d ? 0xFF7FC0AE : 0xFF2A6F60;
        FIELD = d ? 0xFF261F1D : 0xFFF3F0EE;
        HAIR = d ? 0xFF2E2826 : 0xFFE7E3E1;
    }

    static void page(boolean d, String outPrefix, String namePrefix) throws Exception {
        palette(d);
        int w = px(WIDTH_DP), tall = px(HEIGHT_DP) * 4;
        BufferedImage img = new BufferedImage(w, tall, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setColor(new Color(BG));
        g.fillRect(0, 0, w, tall);

        int left = px(GUTTER_DP), right = w - px(GUTTER_DP), inner = right - left;
        int y = px(PAGE_TOP_DP);
        y = titleBlock(g, left, right, inner, y);
        y = todayCard(g, left, right, inner, y);
        y = monthCard(g, left, right, inner, y);
        int lowerTop = y;
        y = converterCard(g, left, right, inner, y);
        y = searchCard(g, left, right, inner, y);
        y = personalCard(g, left, right, inner, y);
        int occasionsTop = y;
        y = occasionsCard(g, left, right, inner, y);
        y = footer(g, left, right, inner, y);

        int viewport = px(HEIGHT_DP);
        // The screens below the fold, cut at a card edge so neither one starts mid-card:
        // the converter, the search and his own occasions on the first, the built-in occasions
        // and the footer on the second.
        int[][] windows = {{lowerTop, occasionsTop - lowerTop}, {occasionsTop, viewport}};
        for (int i = 0; i < windows.length; i++) {
            int from = windows[i][0];
            int to = Math.min(from + windows[i][1], tall);
            BufferedImage slice = img.getSubimage(0, from, w, to - from);
            ImageIO.write(slice, "png", new File("/downloads/" + namePrefix + "-" + (i + 1) + ".png"));
            System.out.println("wrote /downloads/" + namePrefix + "-" + (i + 1) + ".png  (from "
                    + (from / SCALE) + "dp, " + ((to - from) / SCALE) + "dp)");
        }
        g.dispose();
    }

    static void cardBg(Graphics2D g, int left, int inner, int y, int height) {
        g.setColor(new Color(CARD));
        g.fill(new RoundRectangle2D.Float(left, y, inner, height, px(20), px(20)));
    }

    static int titleBlock(Graphics2D g, int left, int right, int inner, int y) {
        g.setFont(plexBold.deriveFont(26f * SCALE));
        FontMetrics fm = g.getFontMetrics();
        g.setColor(new Color(INK));
        g.drawString("SH-Calendar", right - fm.stringWidth("SH-Calendar"), y + fm.getAscent());
        g.setFont(plex.deriveFont(12f * SCALE));
        fm = g.getFontMetrics();
        g.setColor(new Color(INK2));
        String sub = "تقويم أم القرى";
        g.drawString(sub, right - fm.stringWidth(sub), y + px(26) + px(2) + fm.getAscent());

        g.setFont(plexBold.deriveFont(12f * SCALE));
        FontMetrics chip = g.getFontMetrics();
        String chipText = "الإعدادات";
        int chipH = px(7) * 2 + chip.getAscent() + chip.getDescent();
        int chipW = px(10) * 2 + px(16) + px(6) + chip.stringWidth(chipText);
        int chipTop = y + px(8);
        g.setColor(new Color(TEAL_WASH));
        g.fill(new RoundRectangle2D.Float(left, chipTop, chipW, chipH, px(10), px(10)));
        int gx = left + px(10) + px(8), gy = chipTop + chipH / 2;
        g.setColor(new Color(TEAL));
        g.setStroke(new BasicStroke(1.6f * SCALE));
        g.draw(new Ellipse2D.Float(gx - px(7), gy - px(7), px(14), px(14)));
        g.fill(new Ellipse2D.Float(gx - px(2), gy - px(2), px(4), px(4)));
        g.drawString(chipText, left + px(10) + px(16) + px(6), chipTop + chipH / 2 + chip.getAscent() / 2 - px(2));
        return y + px(14 + 26 + 20);
    }

    static int todayCard(Graphics2D g, int left, int right, int inner, int y) {
        int[] hh = HijriCal.fromDayNumber(today);
        int[] gg = HijriCal.dayNumberToGreg(today);
        int height = px(16) * 2 + px(16) + px(30) + px(20);
        cardBg(g, left, inner, y, height);
        int ty = y + px(16);
        g.setFont(plex.deriveFont(12f * SCALE));
        FontMetrics fm = g.getFontMetrics();
        g.setColor(new Color(INK3));
        g.drawString("النهارده", right - px(16) - fm.stringWidth("النهارده"), ty + fm.getAscent());
        ty += px(22);
        g.setFont(plexBold.deriveFont(21f * SCALE));
        fm = g.getFontMetrics();
        g.setColor(new Color(INK));
        String big = HijriCal.weekdayName(today, true) + " " + HijriCal.formatHijri(hh, true);
        g.drawString(big, right - px(16) - fm.stringWidth(big), ty + fm.getAscent());
        ty += px(32);
        g.setFont(plex.deriveFont(13f * SCALE));
        fm = g.getFontMetrics();
        g.setColor(new Color(INK2));
        String greg = HijriCal.formatGreg(gg, true);
        g.drawString(greg, right - px(16) - fm.stringWidth(greg), ty + fm.getAscent());
        return y + height + px(CARD_GAP_DP);
    }

    static int monthCard(Graphics2D g, int left, int right, int inner, int y) {
        int[] gg = HijriCal.dayNumberToGreg(today);
        int monthStart = HijriCal.gregToDayNumber(gg[0], gg[1], 1);
        int length = HijriCal.gregMonthLength(gg[0], gg[1]);
        int first = 6;
        int offset = Week.offset(HijriCal.weekday(monthStart), first);
        int rows = (offset + length + 6) / 7;
        int cellH = px(46);
        int height = px(16) * 2 + px(34) + px(24) + px(46) + px(34) + rows * cellH + px(6);
        cardBg(g, left, inner, y, height);

        int cx = right - px(16), top = y + px(16);
        g.setFont(plexBold.deriveFont(22f * SCALE));
        FontMetrics fm = g.getFontMetrics();
        g.setColor(new Color(INK));
        String title = Numerals.apply(HijriCal.gregMonthName(gg[1], true) + " " + gg[0]);
        g.drawString(title, cx - (inner - px(32) - fm.stringWidth(title)) / 2, top + fm.getAscent());
        top += px(34);

        int[] firstH = HijriCal.fromDayNumber(monthStart);
        int[] lastH = HijriCal.fromDayNumber(monthStart + length - 1);
        String hijri = firstH[1] == lastH[1]
                ? HijriCal.hijriMonthName(firstH[1], true) + " " + firstH[0] + " هـ"
                : HijriCal.hijriMonthName(firstH[1], true) + " و" + HijriCal.hijriMonthName(lastH[1], true)
                        + " " + firstH[0] + " هـ";
        g.setFont(plex.deriveFont(12f * SCALE));
        fm = g.getFontMetrics();
        g.setColor(new Color(INK2));
        String hs = Numerals.apply(hijri);
        g.drawString(hs, cx - (inner - px(32) - fm.stringWidth(hs)) / 2, top + fm.getAscent());
        top += px(24);

        g.setFont(plexBold.deriveFont(13f * SCALE));
        fm = g.getFontMetrics();
        String[] chips = {"السابق", "النهارده", "التالي"};
        int chipW = px(84), gap = px(8);
        int startX = cx - px(16) - (3 * chipW + 2 * gap);
        for (int i = 0; i < 3; i++) {
            int x = startX + (2 - i) * (chipW + gap);
            g.setColor(new Color(TEAL_WASH));
            g.fill(new RoundRectangle2D.Float(x, top, chipW, px(30), px(10), px(10)));
            g.setColor(new Color(TEAL));
            g.drawString(chips[i], x + (chipW - fm.stringWidth(chips[i])) / 2,
                    top + px(15) + fm.getAscent() / 2 - px(3));
        }
        top += px(46);

        g.setFont(plex.deriveFont(11f * SCALE));
        fm = g.getFontMetrics();
        g.setColor(new Color(INK3));
        float cw = (inner - px(32)) / 7f;
        for (int i = 0; i < 7; i++) {
            String label = HijriCal.weekdayShort(Week.weekdayAt(first, i), true);
            g.drawString(label, cx - cw * (i + 0.5f) - fm.stringWidth(label) / 2f, top + fm.getAscent());
        }
        top += px(34);

        for (int i = 0; i < length; i++) {
            int cell = i + offset;
            int row = cell / 7, col = cell % 7;
            int dayNumber = monthStart + i;
            int colX = Math.round(cx - cw * (col + 0.5f));
            int cy = top + row * cellH + cellH / 2;
            int[] dh = HijriCal.dayNumberToGreg(dayNumber);
            int[] dhh = HijriCal.fromDayNumber(dayNumber);
            boolean isToday = dayNumber == today;
            g.setFont(plexBold.deriveFont((isToday ? 16f : 15f) * SCALE));
            FontMetrics b = g.getFontMetrics();
            String big = Numerals.apply(String.valueOf(dh[2]));
            if (isToday) {
                int dd = px(36);
                g.setColor(new Color(TEAL));
                g.fill(new Ellipse2D.Float(colX - dd / 2f, cy - dd / 2f - px(6), dd, dd));
                g.setColor(new Color(dark ? 0xFF0E1A16 : 0xFFFFFFFF));
            } else {
                g.setColor(new Color(INK));
            }
            g.drawString(big, colX - b.stringWidth(big) / 2, cy - px(6) + b.getAscent() / 2 - px(2));
            g.setFont(plex.deriveFont(10f * SCALE));
            FontMetrics sm = g.getFontMetrics();
            String small = Numerals.apply(String.valueOf(dhh[2]));
            if (isToday) {
                int pw = sm.stringWidth(small) + px(8), ph = px(13);
                g.setColor(new Color(dark ? Palette.HIJRI_TODAY_WASH_DARK : Palette.HIJRI_TODAY_WASH_LIGHT));
                g.fill(new RoundRectangle2D.Float(colX - pw / 2f, cy + px(16) - ph / 2f, pw, ph, px(5), px(5)));
                g.setColor(new Color(dark ? Palette.HIJRI_TODAY_TEXT_DARK : Palette.HIJRI_TODAY_TEXT_LIGHT));
            } else {
                g.setColor(new Color(INK3));
            }
            g.drawString(small, colX - sm.stringWidth(small) / 2, cy + px(16) + sm.getAscent() / 2 - px(1));
        }
        return y + height + px(CARD_GAP_DP);
    }

    static int converterCard(Graphics2D g, int left, int right, int inner, int y) {
        int height = px(16) * 2 + px(26) + px(38) + px(14) + px(46) + px(28);
        cardBg(g, left, inner, y, height);
        int top = y + px(16);
        g.setFont(plexBold.deriveFont(18f * SCALE));
        FontMetrics fm = g.getFontMetrics();
        g.setColor(new Color(INK));
        String t = "تحويل التاريخ";
        g.drawString(t, right - px(16) - fm.stringWidth(t), top + fm.getAscent());
        top += px(30);

        int tabsW = inner - px(32);
        g.setColor(new Color(TEAL_WASH));
        g.fill(new RoundRectangle2D.Float(left + px(16), top, tabsW, px(38), px(12), px(12)));
        g.setFont(plexBold.deriveFont(12f * SCALE));
        fm = g.getFontMetrics();
        String a = "من هجري لميلادي", b = "من ميلادي لهجري";
        g.setColor(new Color(TEAL_TEXT));
        g.drawString(a, right - px(16) - tabsW / 4 - fm.stringWidth(a) / 2, top + px(19) + fm.getAscent() / 2 - px(2));
        g.setColor(new Color(INK2));
        g.drawString(b, right - px(16) - tabsW * 3 / 4 - fm.stringWidth(b) / 2, top + px(19) + fm.getAscent() / 2 - px(2));
        top += px(52);

        String[] labels = {"اليوم", "الشهر", "السنة"};
        String[] values = {Numerals.apply("5"), "رجب", Numerals.apply("1448")};
        int[] weights = {10, 18, 13};
        int x = right - px(16);
        int available = inner - px(32) - px(8) * 2;
        g.setFont(plex.deriveFont(10f * SCALE));
        FontMetrics lf = g.getFontMetrics();
        for (int i = 0; i < 3; i++) {
            int wgt = available * weights[i] / 41;
            g.setColor(new Color(INK3));
            g.drawString(labels[i], x - lf.stringWidth(labels[i]), top + lf.getAscent());
            g.setColor(new Color(FIELD));
            g.fill(new RoundRectangle2D.Float(x - wgt, top + px(16), wgt, px(30), px(10), px(10)));
            g.setFont(plex.deriveFont(14f * SCALE));
            FontMetrics vf = g.getFontMetrics();
            g.setColor(new Color(INK));
            g.drawString(values[i], x - wgt / 2 - vf.stringWidth(values[i]) / 2, top + px(16) + px(15) + vf.getAscent() / 2 - px(2));
            g.setFont(plex.deriveFont(10f * SCALE));
            lf = g.getFontMetrics();
            x -= wgt + px(8);
        }
        top += px(58);
        g.setFont(plexBold.deriveFont(14f * SCALE));
        fm = g.getFontMetrics();
        g.setColor(new Color(TEAL));
        String result = Numerals.apply("١٤ ديسمبر ٢٠٢٦");
        g.drawString(result, right - px(16) - (inner - px(32) - fm.stringWidth(result)) / 2, top + fm.getAscent());
        return y + height + px(CARD_GAP_DP);
    }

    static int searchCard(Graphics2D g, int left, int right, int inner, int y) {
        int height = px(16) * 2 + px(42);
        cardBg(g, left, inner, y, height);
        int top = y + px(16);
        int fieldH = px(42);
        g.setColor(new Color(FIELD));
        g.fill(new RoundRectangle2D.Float(left + px(16), top, inner - px(32), fieldH, px(14), px(14)));
        g.setColor(new Color(HAIR));
        g.setStroke(new BasicStroke(1f * SCALE));
        g.draw(new RoundRectangle2D.Float(left + px(16), top, inner - px(32), fieldH, px(14), px(14)));
        // the magnifier
        int mx = right - px(16) - px(12) - px(9), my = top + fieldH / 2;
        g.setColor(new Color(INK3));
        g.setStroke(new BasicStroke(1.8f * SCALE));
        g.draw(new Ellipse2D.Float(mx - px(7), my - px(7), px(12), px(12)));
        g.drawLine(mx + px(3), my + px(3), mx + px(8), my + px(8));
        g.setFont(plex.deriveFont(15f * SCALE));
        FontMetrics fm = g.getFontMetrics();
        g.setColor(new Color(INK3));
        String hint = "ابحث في المناسبات والمواعيد";
        g.drawString(hint, mx - px(14) - fm.stringWidth(hint), my + fm.getAscent() / 2 - px(2));
        return y + height + px(CARD_GAP_DP);
    }

    static int personalCard(Graphics2D g, int left, int right, int inner, int y) {
        List<PersonalEntries.Entry> mine = new java.util.ArrayList<PersonalEntries.Entry>();
        mine.add(new PersonalEntries.Entry("e1", "ذكرى جوازنا", true, 1448, 7, 23, true, 0L));
        mine.add(new PersonalEntries.Entry("e2", "Reham Birthday", false, 2027, 1, 6, true, 0L));
        mine.add(new PersonalEntries.Entry("e3", "امتحان العربي", false, 2027, 2, 3, true, 0L));

        int rowH = px(9) * 2 + px(14) + px(14) + px(14);
        int height = px(16) * 2 + px(24) + mine.size() * rowH;
        cardBg(g, left, inner, y, height);
        int top = y + px(16);
        g.setFont(plexBold.deriveFont(18f * SCALE));
        FontMetrics fm = g.getFontMetrics();
        g.setColor(new Color(INK));
        String title = "مناسباتي";
        g.drawString(title, right - px(16) - fm.stringWidth(title), top + fm.getAscent());
        top += px(28);

        for (PersonalEntries.Entry entry : mine) {
            int real = PersonalEntries.nextOccurrence(entry, today, adjust);
            int days = real - today;
            int rowTop = top + px(9);
            g.setFont(plex.deriveFont(14f * SCALE));
            fm = g.getFontMetrics();
            g.setColor(new Color(INK));
            g.drawString(entry.name, right - px(16) - fm.stringWidth(entry.name), rowTop + fm.getAscent());
            int line = rowTop + px(20);
            g.setFont(plex.deriveFont(11f * SCALE));
            fm = g.getFontMetrics();
            g.setColor(new Color(INK3));
            String when = HijriCal.weekdayName(real, true) + " " + DisplayDate.one(entry, real, adjust, true);
            g.drawString(when, right - px(16) - fm.stringWidth(when), line + fm.getAscent());
            line += px(16);
            g.setFont(plex.deriveFont(11f * SCALE));
            fm = g.getFontMetrics();
            g.setColor(new Color(TEAL_TEXT));
            String bell = "تنبيه: نفس اليوم";
            g.drawString(bell, right - px(16) - fm.stringWidth(bell), line + fm.getAscent());

            g.setFont(plexBold.deriveFont(12f * SCALE));
            fm = g.getFontMetrics();
            g.setColor(new Color(TEAL));
            String left0 = days == 0 ? "النهارده" : (days == 1 ? "باقي يوم" : "باقي " + Numerals.apply(days) + " يوم");
            int trailing = left + px(16);
            g.drawString(left0, trailing, rowTop + fm.getAscent());
            g.setFont(plexBold.deriveFont(16f * SCALE));
            fm = g.getFontMetrics();
            g.setColor(new Color(TEAL_TEXT));
            g.drawString("\u2197", trailing + fm.stringWidth(left0) + px(18), rowTop + fm.getAscent());
            g.setColor(new Color(INK3));
            g.setFont(plexBold.deriveFont(18f * SCALE));
            fm = g.getFontMetrics();
            g.drawString("×", trailing + fm.stringWidth(left0) + px(34), rowTop + fm.getAscent());
            top += rowH;
        }
        return y + height + px(CARD_GAP_DP);
    }

    static int occasionsCard(Graphics2D g, int left, int right, int inner, int y) {
        List<Occasions.Event> events = Occasions.upcoming(today, adjust, "EG", 6);
        int rowH = px(9) * 2 + px(14) + px(14) + px(16);
        int height = px(16) * 2 + px(24) + px(20) + events.size() * rowH;
        cardBg(g, left, inner, y, height);
        int top = y + px(16);
        g.setFont(plexBold.deriveFont(18f * SCALE));
        FontMetrics fm = g.getFontMetrics();
        g.setColor(new Color(INK));
        String title = "المواسم الجاية";
        g.drawString(title, right - px(16) - fm.stringWidth(title), top + fm.getAscent());
        top += px(26);
        g.setFont(plex.deriveFont(11f * SCALE));
        fm = g.getFontMetrics();
        g.setColor(new Color(INK3));
        String sub = CountryOccasions.arabName("EG", true) + Phrases.mid(true) + "ديني ووطني";
        g.drawString(sub, right - px(16) - fm.stringWidth(sub), top + fm.getAscent());
        top += px(22);

        for (Occasions.Event e : events) {
            int realDay = e.dayNumber;
            int days = realDay - today;
            int rowTop = top + px(9);
            g.setFont(plex.deriveFont(14f * SCALE));
            fm = g.getFontMetrics();
            g.setColor(new Color(INK));
            g.drawString(e.name(true), right - px(16) - fm.stringWidth(e.name(true)), rowTop + fm.getAscent());
            g.setFont(plex.deriveFont(11f * SCALE));
            fm = g.getFontMetrics();
            g.setColor(new Color(INK3));
            String tag = e.isCountry() ? (e.isCountryReligious() ? "ديني" : "وطني") : (e.isReligious() ? "ديني" : "ميلادي");
            String when = (DisplayDate.showsHijri(e)
                    ? HijriCal.formatHijri(HijriCal.fromDayNumber(realDay + adjust), true)
                            + Phrases.mid(true) + HijriCal.formatGreg(HijriCal.dayNumberToGreg(realDay), true)
                    : DisplayDate.one(e, realDay, adjust, true))
                    + Phrases.mid(true) + tag;
            String line = HijriCal.weekdayName(realDay, true) + " " + when;
            g.drawString(line, right - px(16) - fm.stringWidth(line), rowTop + px(20) + fm.getAscent());

            g.setFont(plexBold.deriveFont(12f * SCALE));
            fm = g.getFontMetrics();
            g.setColor(new Color(TEAL));
            String leftText = days == 0 ? "النهارده" : (days == 1 ? "باقي يوم" : "باقي " + Numerals.apply(days) + " يوم");
            int trailing = left + px(16);
            g.drawString(leftText, trailing, rowTop + fm.getAscent());
            g.setFont(plexBold.deriveFont(16f * SCALE));
            fm = g.getFontMetrics();
            g.setColor(new Color(TEAL_TEXT));
            g.drawString("\u2197", trailing + fm.stringWidth(leftText) + px(16), rowTop + fm.getAscent());
            top += rowH;
        }
        return y + height + px(CARD_GAP_DP);
    }

    static int footer(Graphics2D g, int left, int right, int inner, int y) {
        g.setFont(plex.deriveFont(11f * SCALE));
        FontMetrics fm = g.getFontMetrics();
        g.setColor(new Color(INK3));
        String[] lines = {"التواريخ محسوبة على تقويم أم القرى،", "وممكن تفرق يوم عن رؤية الهلال في بعض البلاد."};
        int ty = y + px(18);
        for (String line : lines) {
            g.drawString(line, left + (inner - fm.stringWidth(line)) / 2, ty + fm.getAscent());
            ty += fm.getHeight();
        }
        return ty + px(28);
    }
}
