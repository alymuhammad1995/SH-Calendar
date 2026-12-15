package com.aly.hijricalendar;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.List;

/**
 * The settings screen: one section per subject, an icon on every row, and every choice
 * applied the moment it is tapped. Nothing here needs a Save button.
 */
public class SettingsActivity extends Activity {

    private static final int REQ_OCCASIONS = 2001;
    private static final int REQ_CALENDAR_WRITE = 2004;
    private static final int REQ_NOTIFICATIONS = 2004;
    private static final int REQ_LOCATION = 2002;
    private static final int REQ_BACKUP_FOLDER = 2006;

    private int BG, CARD, INK, INK2, INK3, HAIR, TEAL, TEAL_WASH, FIELD;
    private boolean ar;
    private boolean dark;
    private AlertDialog countryDialog;
    private AlertDialog accountDialog;
    /** The battery state this screen was built from, so a return from the system can refresh it. */
    private boolean batteryExemptAtBuild;
    private boolean batteryBuilt;
    private boolean rebuiltForData;
    private ScrollView pageScroll;
    /**
     * Where the list was, carried across a rebuild.
     *
     * It has to be static or on the intent: recreate() makes a new instance, so an instance
     * field would be a fresh zero exactly when it is needed.
     */
    private static int pendingY = -1;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        Numerals.setArabicIndic(Settings.arabicIndic(this));
        try {
            build();
        } catch (Throwable error) {
            TextView message = new TextView(this);
            message.setText("حصلت مشكلة في فتح الإعدادات. جرّب تفتحها تاني.");
            message.setPadding(dp(24), dp(40), dp(24), dp(24));
            setContentView(message);
        }
    }

    private void palette() {
        dark = WidgetTheme.isDark(this);
        if (WidgetTheme.isPure(this)) {
            BG = Skin.BG; CARD = Skin.CARD; INK = Skin.INK; INK2 = Skin.INK2; INK3 = Skin.INK3;
            HAIR = Skin.HAIR; TEAL = Skin.TEAL; TEAL_WASH = Skin.TEAL_WASH; FIELD = Skin.FIELD;
        } else if (dark) {
            BG = 0xFF14100F; CARD = 0xFF1E1918; INK = 0xFFFCFAF9; INK2 = 0xFFCFC7C3; INK3 = 0xFFB0A7A3;
            HAIR = 0xFF2E2826; TEAL = 0xFF7FC0AE; TEAL_WASH = 0xFF22302C; FIELD = 0xFF261F1D;
        } else {
            BG = 0xFFF7F4F2; CARD = 0xFFFFFFFF; INK = 0xFF17120F; INK2 = 0xFF4A4441; INK3 = 0xFF635C59;
            HAIR = 0xFFE7E3E1; TEAL = 0xFF2F7D6C; TEAL_WASH = 0xFFEAF2EF; FIELD = 0xFFF3F0EE;
        }
    }

    /** The screen's width in dp, which is the only thing that decides the wide layout. */
    private int widthDp;

    private void build() {
        palette();
        ar = Settings.isArabic(this);

        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setBackgroundColor(BG);
        page.setLayoutDirection(ar ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);
        widthDp = getResources().getConfiguration().screenWidthDp;
        page.setPadding(dp(Layouts.settingsGutterDp(widthDp)), dp(20),
                dp(Layouts.settingsGutterDp(widthDp)), dp(28));

        page.addView(header());
        java.util.List<View> cards = new java.util.ArrayList<View>();
        cards.add(appearanceSection());
        if (ar) cards.add(numbersSection());
        cards.add(languageSection());
        cards.add(sightingSection());
        cards.add(calendarSection());
        cards.add(remindersSection());
        cards.add(locationSection());
        cards.add(cloudSection());
        cards.add(backupSection());
        cards.add(dataSection());
        cards.add(updatesSection());
        cards.add(aboutSection());

        // A phone gets the one column it has always had. A wide screen gets two, in the same order,
        // so the list does not become a single line of cards a metre long.
        if (Layouts.columns(widthDp) == 2) {
            LinearLayout pair = new LinearLayout(this);
            pair.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout left = new LinearLayout(this);
            left.setOrientation(LinearLayout.VERTICAL);
            LinearLayout right = new LinearLayout(this);
            right.setOrientation(LinearLayout.VERTICAL);
            for (int i = 0; i < cards.size(); i++) {
                (i % 2 == 0 ? left : right).addView(cards.get(i));
            }
            pair.addView(left, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            pair.addView(new View(this), new LinearLayout.LayoutParams(dp(12), 1));
            pair.addView(right, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            page.addView(pair);
        } else {
            for (View card : cards) page.addView(card);
        }

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(BG);
        scroll.addView(page, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        scroll.setId(R.id.settings_scroll);
        setContentView(scroll);
        pageScroll = scroll;
        if (pendingY > 0) {
            final int wanted = pendingY;
            pendingY = -1;
            scroll.post(new Runnable() {
                public void run() {
                    try {
                        pageScroll.scrollTo(0, wanted);
                    } catch (Throwable ignored) {
                        // a list that cannot be restored opens at the top
                    }
                }
            });
        } else {
            pendingY = -1;
        }

        // The account and calendar facts are read off the UI thread, and this screen rebuilds
        // once when they land, the same way the main screen does.
        rebuiltForData = false;
        final int versionAtBuild = SyncStatus.version() + CalendarCache.version();
        Runnable arrived = new Runnable() {
            public void run() {
                if (rebuiltForData) return;
                if (SyncStatus.version() + CalendarCache.version() == versionAtBuild) return;
                rebuiltForData = true;
                rebuild();
            }
        };
        if (Settings.calendarWrite(this)) SyncStatus.ensure(this, arrived);
        int today = Settings.todayReal();
        CalendarCache.ensure(this, today - 10, today + 40, arrived);
    }

    /**
     * Rebuilds the screen and puts the list back where it was.
     *
     * Every setting here applies itself on tap, and applying one rebuilds the screen so the row
     * it changed shows its new state. A rebuild is a new activity, so the ScrollView starts at
     * zero again, and that is the jump he sees: not the list scrolling on purpose, but the whole
     * screen being replaced under a fresh scroll position. The position is kept across the
     * rebuild and restored once the new layout has been measured.
     */
    private void rebuild() {
        if (isFinishing() || isDestroyed()) return;
        try {
            if (pageScroll != null) pendingY = pageScroll.getScrollY();
        } catch (Throwable ignored) {
            // an unreadable position restores as the top
        }
        refreshAll();
        recreate();
    }

    /**
     * Rebuilds the screen without destroying the activity.
     *
     * recreate() replaces the instance, which is the wrong tool for a language change: the task
     * and the back stack are rebuilt around it and the screen he was on is gone. This keeps the
     * instance, re-reads every setting at the top of build(), and puts the list back where it was.
     */
    private void rebuildInPlace() {
        if (isFinishing() || isDestroyed()) return;
        try {
            if (pageScroll != null) pendingY = pageScroll.getScrollY();
        } catch (Throwable ignored) {
            // an unreadable position restores as the top
        }
        build();
    }

    /** What to do after a calendar action finishes: refresh the widgets and rebuild this screen. */
    private Runnable afterSync() {
        return new Runnable() {
            public void run() {
                rebuild();
            }
        };
    }

    private View header() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, 0, 0, dp(16));

        ImageView icon = new ImageView(this);
        icon.setImageResource(R.drawable.ic_set_gear);
        icon.setColorFilter(TEAL);
        row.addView(icon, new LinearLayout.LayoutParams(dp(26), dp(26)));

        TextView title = text(t("الإعدادات", "Settings"), 22, INK, true);
        title.setPadding(dp(10), 0, 0, 0);
        row.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView back = text(t("تم", "Done"), 13, TEAL, true);
        back.setPadding(dp(12), dp(8), dp(12), dp(8));
        back.setBackground(round(TEAL_WASH, 10, 0, 0));
        back.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { finish(); }
        });
        row.addView(back);
        return row;
    }

    // ---------- sections

    private View appearanceSection() {
        LinearLayout box = section(t("المظهر", "Appearance"));

        // Four choices now, so they get a line of their own: the label and four chips do not fit
        // side by side on a phone, and a clipped chip is how a setting looks broken.
        String[] themes = {t("فاتح", "Light"), t("داكن", "Dark"),
                t("أسود تمامًا", "Pure black"), t("تلقائي", "Auto")};
        // the setting's own numbering, kept as it was for the three that already existed
        final int[] themeValues = {0, 1, AppTheme.PURE, AppTheme.AUTO};
        int currentTheme = Settings.theme(this);
        int selectedTheme = themeValues.length - 1;
        for (int i = 0; i < themeValues.length; i++) {
            if (themeValues[i] == currentTheme) selectedTheme = i;
        }
        box.addView(rowStacked(R.drawable.ic_set_theme, t("مظهر التطبيق", "App theme"),
                chips(themes, selectedTheme, new OnPick() {
                    public void pick(int index) {
                        Settings.setTheme(SettingsActivity.this, themeValues[index]);
                        refreshAll();
                        rebuild();
                    }
                })));

        // The whole app's typeface. Each option is drawn in its own two faces, so the list shows
        // what he is choosing before he chooses it.
        TextView current = faceChip(fontPairName(Settings.fontPair(this)),
                Fonts.latin(this, Settings.fontPair(this), true), false);
        current.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { showFontPicker(); }
        });
        box.addView(row(R.drawable.ic_set_font, t("الخط", "Font"), current));

        String[] fonts = {t("واضح", "Clear"), t("رفيع", "Light"), t("نسخ", "Naskh")};
        box.addView(row(R.drawable.ic_set_font, t("شكل الخط", "Font shape"),
                chips(fonts, Settings.style(this), new OnPick() {
                    public void pick(int index) {
                        Settings.setStyle(SettingsActivity.this, index);
                        refreshAll();
                        rebuild();
                    }
                })));

        String[] weights = {t("عادي", "Normal"), t("متوسط", "Medium"), t("عريض", "Bold")};
        box.addView(row(R.drawable.ic_set_weight, t("سمك الخط", "Font weight"),
                chips(weights, Settings.weight(this), new OnPick() {
                    public void pick(int index) {
                        Settings.setWeight(SettingsActivity.this, index);
                        refreshAll();
                        rebuild();
                    }
                })));

        // Which day the week starts on. It changes the month grid's first column and the weekday
        // header everywhere the week is drawn, and it is remembered across restarts.
        TextView firstDay = chip(HijriCal.weekdayLabel(Settings.firstDay(this), ar), false);
        firstDay.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { showFirstDayPicker(); }
        });
        box.addView(row(R.drawable.ic_set_calendar, t("أول يوم في الأسبوع", "First day of the week"), firstDay));
        return box;
    }

    /** The Latin name of a pairing: the part that tells the four of them apart. */
    private static String fontPairName(int pair) {
        switch (Fonts.clampPair(pair)) {
            case Fonts.PAIR_PLEX: return "Inter + Plex";
            case Fonts.PAIR_ALMARAI: return "Inter + Almarai";
            case Fonts.PAIR_PUBLIC: return "Public Sans + Almarai";
            default: return "Inter + Noto";
        }
    }

    /** The four pairings, each drawn in its own two faces, so the choice is visible before picking. */
    private void showFontPicker() {
        final int current = Settings.fontPair(this);
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(dp(4), dp(4), dp(4), dp(4));
        list.setBackgroundColor(CARD);
        final AlertDialog[] holder = new AlertDialog[1];
        for (int i = 0; i < Fonts.PAIRS; i++) {
            final int pair = i;
            list.addView(fontOptionRow(pair, pair == current, new View.OnClickListener() {
                public void onClick(View v) {
                    Settings.setFontPair(SettingsActivity.this, pair);
                    if (holder[0] != null) holder[0].dismiss();
                    refreshAll();
                    rebuild();
                }
            }));
            if (i < Fonts.PAIRS - 1) list.addView(hairline());
        }

        int theme = dark ? android.R.style.Theme_DeviceDefault_Dialog_Alert
                : android.R.style.Theme_DeviceDefault_Light_Dialog_Alert;
        holder[0] = new AlertDialog.Builder(this, theme)
                .setTitle(t("الخط", "Font"))
                .setView(list)
                .setNegativeButton(t("إلغاء", "Cancel"), null)
                .create();
        holder[0].show();
    }

    /**
     * One pairing: its Latin name in that pairing's Latin face, and an Arabic line in that
     * pairing's Arabic face, so both halves of the choice are on show.
     */
    private View fontOptionRow(int pair, boolean selected, View.OnClickListener click) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(12), dp(10), dp(12), dp(10));

        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);

        TextView name = new TextView(this);
        name.setText(fontPairName(pair));
        name.setTextSize(TypedValue.COMPLEX_UNIT_SP, Layouts.scaled(15, widthDp));
        name.setTextColor(selected ? TEAL : INK);
        name.setTypeface(Fonts.latin(this, pair, selected));
        column.addView(name);

        TextView sample = new TextView(this);
        sample.setText("ديسمبر " + Numerals.apply("2026"));
        sample.setTextSize(TypedValue.COMPLEX_UNIT_SP, Layouts.scaled(13, widthDp));
        sample.setTextColor(selected ? TEAL : INK3);
        sample.setTypeface(Fonts.arabic(this, pair, false));
        sample.setPadding(0, dp(2), 0, 0);
        column.addView(sample);

        row.addView(column, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        if (selected) row.addView(glyph(R.drawable.ic_check, 16, TEAL));
        row.setOnClickListener(click);
        return row;
    }

    /** A chip drawn in a face of our choosing, for a list that shows faces other than the chosen one. */
    private TextView faceChip(String label, Typeface face, boolean selected) {
        TextView chip = new TextView(this);
        chip.setText(label);
        chip.setTextSize(TypedValue.COMPLEX_UNIT_SP, Layouts.scaled(12, widthDp));
        chip.setTextColor(selected ? (dark ? 0xFF0E1A16 : Color.WHITE) : INK2);
        chip.setTypeface(face);
        chip.setGravity(Gravity.CENTER);
        chip.setBackground(round(selected ? TEAL : FIELD, 9, 0, 0));
        chip.setPadding(dp(10), dp(6), dp(10), dp(6));
        return chip;
    }

    /** Every day of the week, Saturday first because that is the default, with his choice marked. */    private void showFirstDayPicker() {
        final int current = Settings.firstDay(this);
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(dp(4), dp(4), dp(4), dp(4));
        list.setBackgroundColor(CARD);
        final AlertDialog[] holder = new AlertDialog[1];
        for (int i = 0; i < 7; i++) {
            final int day = Week.weekdayAt(Week.DEFAULT_FIRST, i);
            list.addView(pickerRow(HijriCal.weekdayLabel(day, ar), day == current,
                    new View.OnClickListener() {
                        public void onClick(View v) {
                            Settings.setFirstDay(SettingsActivity.this, day);
                            if (holder[0] != null) holder[0].dismiss();
                            refreshAll();
                            rebuild();
                        }
                    }));
        }
        ScrollView scroll = new ScrollView(this);
        scroll.addView(list);
        int theme = dark ? android.R.style.Theme_DeviceDefault_Dialog_Alert
                : android.R.style.Theme_DeviceDefault_Light_Dialog_Alert;
        AlertDialog dialog = new AlertDialog.Builder(this, theme)
                .setTitle(t("أول يوم في الأسبوع", "First day of the week"))
                .setView(scroll)
                .setNegativeButton(t("إلغاء", "Cancel"), null)
                .create();
        holder[0] = dialog;
        dialog.show();
    }

    /** Only shown while the app is in Arabic: in English the digits are always Western. */
    private View numbersSection() {
        LinearLayout box = section(t("الأرقام", "Numbers"));
        String[] styles = {t("عربي", "Arabic"), t("أجنبي", "Latin")};
        box.addView(row(R.drawable.ic_set_numbers, t("شكل الأرقام", "Numeral style"),
                chips(styles, Settings.numeralStyle(this), new OnPick() {
                    public void pick(int index) {
                        Settings.setNumeralStyle(SettingsActivity.this, index);
                        refreshAll();
                        rebuild();
                    }
                })));
        box.addView(note(t("عربي يعني ١٢٣، وأجنبي يعني 123. الخانات اللي بتكتب فيها بتتبع نفس الاختيار.",
                "Arabic means ١٢٣, Latin means 123. Fields you type into follow the same choice.")));
        return box;
    }

    private View languageSection() {
        LinearLayout box = section(t("اللغة", "Language"));
        String[] langs = {"العربية", "English"};
        box.addView(row(R.drawable.ic_set_language, t("لغة التطبيق", "App language"),
                chips(langs, ar ? 0 : 1, new OnPick() {
                    public void pick(int index) {
                        Settings.setArabic(SettingsActivity.this, index == 0);
                        Numerals.setArabicIndic(Settings.arabicIndic(SettingsActivity.this));
                        refreshAll();
                        // rebuilt in place: the language is read at the top of build(), so the
                        // same screen comes back in the new language without destroying the
                        // activity and taking the app's task down with it
                        rebuildInPlace();
                    }
                })));
        return box;
    }

    private View sightingSection() {
        LinearLayout box = section(t("الرؤية", "Moon sighting"));
        final int adjust = Settings.adjust(this);
        String[] steps = {Numerals.apply("-1"), Numerals.apply("0"), Numerals.apply("+1")};
        box.addView(row(R.drawable.ic_set_crescent, t("فرق الرؤية", "Sighting offset"),
                chips(steps, adjust + 1, new OnPick() {
                    public void pick(int index) {
                        Settings.setAdjust(SettingsActivity.this, index - 1);
                        refreshAll();
                        rebuild();
                    }
                })));
        box.addView(note(t(Numerals.apply("صفر يعني تقويم أم القرى. +1 يقدّم التاريخ يوم، و-1 يأخّره يوم، على التطبيق والودجت كلهم."),
                "Zero follows Umm al-Qura. +1 moves the date a day forward, -1 a day back, across the app and every widget.")));
        return box;
    }

    /**
     * The calendar section. Nothing here claims a Google sync: the account row only decides which
     * account the Hijri dates write would use, the line under the switch says what the last
     * attempt actually did, and the removal action is always reachable.
     */
    private View calendarSection() {
        LinearLayout box = section(t("التقويم", "Calendar"));

        // One switch decides whether the app may write into a calendar at all. It is off unless
        // he turns it on, and while it is off nothing here writes, reads back, asks for a
        // permission, or reports a failure.
        box.addView(row(R.drawable.ic_set_calendar,
                t("اكتب في تقويم التليفون", "Write to the phone's calendar"),
                toggle(Settings.calendarWrite(this), new View.OnClickListener() {
                    public void onClick(View v) {
                        if (Settings.calendarWrite(SettingsActivity.this)) {
                            Settings.setCalendarWrite(SettingsActivity.this, false);
                            // the Hijri dates ride on the same switch; turning it off stops them
                            // without deleting anything, so nothing is written on the way out
                            Settings.setSyncCalendar(SettingsActivity.this, false);
                            refreshAll();
                            rebuild();
                            return;
                        }
                        if (!HijriCalendarSync.hasWrite(SettingsActivity.this)) {
                            requestPermissions(new String[]{android.Manifest.permission.WRITE_CALENDAR},
                                    REQ_CALENDAR_WRITE);
                            return;
                        }
                        Settings.setCalendarWrite(SettingsActivity.this, true);
                        syncOccasionsNow();
                        refreshAll();
                        rebuild();
                    }
                })));

        if (!Settings.calendarWrite(this)) {
            // this section's fact is the calendar; where the copies are is reported by the two
            // sections below, each from its own state, so nothing is claimed twice or unverified
            box.addView(note(t("مفيش أي حاجة بتتكتب في تقويم التليفون. مكان نسخك في القسمين اللي تحت.",
                    "Nothing is written to the phone's calendar. Where your copies live is in the two sections below.")));
            addCalendarRemoval(box);
            return box;
        }

        SyncStatus.Snapshot status = SyncStatus.get();

        String accountLabel;
        if (status == null) {
            accountLabel = "…";
        } else if (status.needsChoice()) {
            accountLabel = t("اختار", "Choose");
        } else if (status.local()) {
            accountLabel = t("محلي", "Local");
        } else {
            accountLabel = shortAccount(status.account);
        }
        TextView accountChip = chip(accountLabel, false);
        accountChip.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { showAccountPicker(); }
        });
        box.addView(row(R.drawable.ic_set_calendar, t("حساب جوجل", "Google account"), accountChip));
        if (status != null && status.needsChoice()) {
            box.addView(note(AccountChoice.STATE_GONE.equals(status.state)
                    ? t("الحساب اللي اخترته مش موجود على التليفون. اختار حساب تاني.",
                        "The account you chose is not on this phone. Choose another one.")
                    : t("فيه أكتر من حساب جوجل على التليفون. اختار الحساب اللي تتزامن معاه.",
                        "There is more than one Google account on this phone. Choose which one to use.")));
        }

        box.addView(row(R.drawable.ic_set_calendar, t("التواريخ الهجرية في تقويم جوجل", "Hijri dates in Google Calendar"),
                toggle(Settings.syncCalendar(this), new View.OnClickListener() {
                    public void onClick(View v) {
                        if (Settings.syncCalendar(SettingsActivity.this)) {
                            SyncFlow.turnOff(SettingsActivity.this, afterSync());
                            return;
                        }
                        if (!HijriCalendarSync.hasWrite(SettingsActivity.this)) {
                            requestPermissions(new String[]{android.Manifest.permission.WRITE_CALENDAR}, REQ_OCCASIONS);
                            return;
                        }
                        SyncFlow.turnOn(SettingsActivity.this, afterSync());
                    }
                })));

        if (status != null) {
            if (SyncTruth.failed(status.truth)) {
                // a sentence that promises a reason and then shows nothing reads as broken, so
                // when the phone gave no reason the sentence does not ask for one
                String why = status.reason == null ? "" : status.reason.trim();
                box.addView(note(why.length() > 0
                        ? t("آخر محاولة فشلت. اللي اتسجل: " + why,
                                "The last attempt failed. What was recorded: " + why)
                        : t("آخر محاولة فشلت، والمحاولة دي ما سابتش تفاصيل. اقفل المفتاح وافتحه تاني، والمرة الجاية التفاصيل هتتسجل.",
                                "The last attempt failed and that attempt kept no detail. Turn the switch off and on once; the next attempt will keep it.")));
            } else if (SyncTruth.claimsGoogle(status.truth)) {
                box.addView(note(t("التقويم اتقرأ تاني من التليفون، وهو على حساب جوجل ومتزامن.",
                        "The calendar was read back from the phone, and it is on your Google account and syncing.")));
            } else if (status.truth == SyncTruth.ON_PHONE) {
                box.addView(note(t("التقويم على التليفون مش على حساب جوجل. جوجل مش بيسمح لتطبيق عادي يعمل تقويم على حسابك، فممكن ميرفعوش لحسابك.",
                        "The calendar is on the phone, not on your Google account. Google does not let an ordinary app create a calendar there, so it may never reach your account.")));
            }
        }

        box.addView(row(R.drawable.ic_set_calendar, t("مواعيدي جوه التطبيق", "My events in the app"),
                toggle(Settings.showEvents(this), new View.OnClickListener() {
                    public void onClick(View v) {
                        if (!Settings.showEvents(SettingsActivity.this)) {
                            requestPermissions(new String[]{android.Manifest.permission.READ_CALENDAR}, 2003);
                        } else {
                            Settings.setShowEvents(SettingsActivity.this, false);
                            refreshAll();
                            rebuild();
                        }
                    }
                })));

        List<CalendarChoices.Calendar> all = CalendarCache.calendars();
        List<Long> hidden = Settings.hiddenCalendars(this);
        // one row per calendar: the phone holds several copies of the app's own, and forty
        // identical rows is what the list looked like
        java.util.Set<Long> ours = new java.util.HashSet<Long>();
        for (CalendarChoices.Calendar calendar : all) {
            if (HijriCalendarSync.isAppCalendarName(calendar.name)) ours.add(Long.valueOf(calendar.id));
        }
        for (CalendarChoices.Calendar calendar : CalendarChoices.unique(all, ours)) {
            if (!CalendarChoices.canRead(calendar)) continue;
            final long id = calendar.id;
            boolean shown = !hidden.contains(Long.valueOf(id));
            box.addView(row(R.drawable.ic_set_calendar, CalendarChoices.describe(calendar),
                    toggle(shown, new View.OnClickListener() {
                        public void onClick(View v) {
                            Settings.toggleCalendar(SettingsActivity.this, id);
                            refreshAll();
                            rebuild();
                        }
                    })));
        }

        addCalendarRemoval(box);
        box.addView(note(t("التطبيق بيكتب في تقويماته لوحدها بس، ومش بيلمس أي تقويم أو موعد مش بتاعه.",
                "The app writes only into its own calendars, and never touches one it did not create.")));
        return box;
    }

    /** The removal action, offered whenever the app may have written something. */
    private void addCalendarRemoval(LinearLayout box) {
        if (!HijriCalendarSync.hasAnything(this) && Settings.syncState(this) == SyncTruth.NOT_TRIED) return;
        TextView remove = chip(t("امسح", "Remove"), false);
        remove.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                SyncFlow.removeAll(SettingsActivity.this, afterSync());
            }
        });
        box.addView(row(R.drawable.ic_set_warning,
                t("امسح كل اللي التطبيق كتبه في التقويم", "Remove everything the app wrote"), remove));
        box.addView(note(t("بيشيل التقويمات اللي التطبيق عملها وكل المواعيد اللي جواها، وبيشتغل بعد أي إعادة تشغيل أو تغيير حساب. أي تقويم فيه حاجة مش بتاعة التطبيق بيتساب زي ما هو.",
                "It removes the calendars the app created and every event inside them, and it works after a restart or an account change. A calendar holding anything the app did not write is left alone.")));
    }

    /** Writes his occasions into the calendar once, after he turns the switch on. */
    private void syncOccasionsNow() {
        Work.submit("occasions-sync", new Work.Job() {
            public void run() {
                OccasionSync.sync(SettingsActivity.this);
            }
        }, new Work.Job() {
            public void run() {
                refreshAll();
                rebuild();
            }
        });
    }

    /**
     * The copy that lives in the user's own Google account, in the app's hidden folder.
     *
     * Every line here is a fact: whether an account is connected, which one, when the last write
     * succeeded, or the reason the last one failed. There is no sentence on this section that the
     * app cannot back with a time or a provider message.
     */
    private View cloudSection() {
        LinearLayout box = section(t("النسخة على حساب جوجل", "Backup to your Google account"));

        if (!CloudConfig.configured()) {
            box.addView(note(t("النسخة على الحساب مش متظبطة في النسخة دي من التطبيق. النسخة المحلية شغالة زي ما هي.",
                    "The account backup is not set up in this build. The local copy works as before.")));
            return box;
        }

        if (!CloudAuth.signedIn(this)) {
            TextView connect = chip(t("اربط", "Connect"), false);
            connect.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    if (!CloudSync.signIn(SettingsActivity.this)) {
                        toast(t("مش قادر أفتح صفحة تسجيل الدخول", "Could not open the sign-in page"));
                    }
                }
            });
            box.addView(row(R.drawable.ic_set_data, t("حساب جوجل", "Google account"), connect));
            box.addView(note(t("بنسجل دخول بحسابك عشان التطبيق يحفظ مناسباتك وإعداداتك في فولدر خاص بيه جوه حسابك. مش بيشوف ولا بيلمس أي حاجة تانية في درايف.",
                    "Signing in lets the app keep your occasions and settings in its own hidden folder in your account. It cannot see or touch anything else in Drive.")));
            return box;
        }

        TextView accountChip = chip(shortAccount(CloudAuth.account(this)), false);
        box.addView(row(R.drawable.ic_set_data, t("الحساب", "Account"), accountChip));

        int state = CloudSync.state(this);
        if (state == CloudSync.NEEDS_SIGN_IN) {
            box.addView(note(t("النسخة على الحساب وقفت ومحتاجة تسجيل دخول تاني. جوجل بيوقف صلاحية الحساب بعد مدة، وده مش عطل في التطبيق.",
                    "The copy on your account stopped and needs signing in again. Google expires the sign-in after a while; it is not a fault in the app.")));
            TextView again = chip(t("وصّل تاني", "Connect again"), false);
            again.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    CloudSync.signIn(SettingsActivity.this);
                }
            });
            box.addView(row(R.drawable.ic_set_data, t("تسجيل الدخول تاني", "Sign in again"), again));
        } else if (state == CloudSync.FAILED) {
            String why = CloudSync.reason(this);
            box.addView(note(why != null && why.trim().length() > 0
                    ? t("آخر محاولة فشلت. اللي اتسجل: " + why, "The last attempt failed. What was recorded: " + why)
                    : t("آخر محاولة فشلت، والمحاولة دي ما سابتش تفاصيل. اضغط «وصّل» تاني والمرة الجاية التفاصيل هتتسجل.",
                            "The last attempt failed and that attempt kept no detail. Connect again and the next attempt will keep it.")));
        } else if (state == CloudSync.OK) {
            box.addView(note(t("آخر نسخة اتكتبت على حسابك " + Phrases.duration(CloudSync.lastAt(this), ar),
                    "The last copy in your account was written " + Phrases.duration(CloudSync.lastAt(this), ar))));
        } else {
            box.addView(note(t("لسه ما اتكتبتش نسخة على الحساب.", "No copy has been written to the account yet.")));
        }

        TextView now = chip(t("اكتب", "Write"), false);
        now.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                if (!CloudSync.hasContent(SettingsActivity.this)) {
                    toast(t("مفيش مناسبات على التليفون تتكتب، ومش هكتب نسخة فاضية على حسابك.",
                            "There are no occasions on the phone to write, and an empty copy is not written to your account."));
                    return;
                }
                final boolean[] ok = new boolean[1];
                Work.submit("cloud-write", new Work.Job() {
                    public void run() {
                        ok[0] = CloudSync.writeNow(SettingsActivity.this);
                    }
                }, new Work.Job() {
                    public void run() {
                        toast(ok[0] ? t("اتكتبت نسخة على حسابك", "A copy was written to your account")
                                : t("مش قادر أكتب على الحساب: " + CloudSync.reason(SettingsActivity.this),
                                        "Could not write to the account: " + CloudSync.reason(SettingsActivity.this)));
                        refreshAll();
                        rebuild();
                    }
                });
            }
        });
        box.addView(row(R.drawable.ic_set_data, t("اكتب نسخة الآن", "Write a copy now"), now));

        TextView restore = chip(t("استعيد", "Restore"), false);
        restore.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                new AlertDialog.Builder(SettingsActivity.this, dark
                        ? android.R.style.Theme_DeviceDefault_Dialog_Alert
                        : android.R.style.Theme_DeviceDefault_Light_Dialog_Alert)
                        .setTitle(t("استعادة من الحساب", "Restore from the account"))
                        .setMessage(t("هتقرا النسخة اللي على حسابك وتضيف منها اللي مش موجود على التليفون. اللي على التليفون مش هيتشال.",
                                "The copy on your account is read and whatever is missing on the phone is added. Nothing on the phone is removed."))
                        .setPositiveButton(t("استعيد", "Restore"), new android.content.DialogInterface.OnClickListener() {
                            public void onClick(android.content.DialogInterface d, int which) {
                                runRestore();
                            }
                        })
                        .setNegativeButton(t("إلغاء", "Cancel"), null)
                        .show();
            }
        });
        box.addView(row(R.drawable.ic_set_data, t("استعيد من الحساب", "Restore from the account"), restore));

        TextView out = chip(t("افصل", "Disconnect"), false);
        out.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                CloudAuth.signOut(SettingsActivity.this);
                Settings.setCloudState(SettingsActivity.this, CloudSync.SIGNED_OUT);
                rebuild();
            }
        });
        box.addView(row(R.drawable.ic_set_data, t("افصل الحساب", "Disconnect the account"), out));

        box.addView(note(t("النسخة بتتكتب لوحدها بعد أي تعديل ومرة كل يوم. لو اتعدلت نفس المناسبة في مكانين، الأحدث هو اللي بيفضل.",
                "The copy is written by itself after every change and once a day. If the same occasion was edited in two places, the newer one is kept.")));
        return box;
    }

    private void runRestore() {
        final CloudSync.Restored[] holder = new CloudSync.Restored[1];
        Work.submit("cloud-restore", new Work.Job() {
            public void run() {
                holder[0] = CloudSync.restore(SettingsActivity.this);
            }
        }, new Work.Job() {
            public void run() {
                CloudSync.Restored done = holder[0];
                if (done != null && done.empty) {
                    toast(t("النسخة اللي على حسابك فيها صفر مناسبات، فمفيش حاجة ترجع. مش هسألك تاني.",
                            "The copy on your account holds no occasions, so there was nothing to bring back. It will not ask again."));
                } else if (done == null || !done.ok) {
                    toast(done == null ? t("الاستعادة فشلت", "The restore failed")
                            : t("الاستعادة فشلت: " + done.failure, "The restore failed: " + done.failure));
                } else {
                    Settings.setRestoreDismissedAt(SettingsActivity.this, System.currentTimeMillis());
                    toast(t("اتضاف " + Numerals.apply(done.added) + "، واتحدّث "
                                    + Numerals.apply(done.updated) + "، واتشال " + Numerals.apply(done.removed),
                            "Added " + done.added + ", updated " + done.updated + ", removed " + done.removed));
                }
                rebuild();
            }
        });
    }

    /** The copy of the occasions that does not depend on Google. */
    private View backupSection() {
        LinearLayout box = section(t("نسخة المناسبات", "Occasions backup"));
        long at = Settings.backupAt(this);
        // the file's own clock, in the file's own words: this row is about the copy on the phone,
        // not about the account and not about the calendar
        TextView state = chip(Phrases.duration(at, ar), false);
        box.addView(row(R.drawable.ic_set_data, t("آخر نسخة", "Last copy"), state));

        TextView place = chip(Backup.folder(this).length() > 0 ? t("مجلد مختار", "Chosen folder") : t("مجلد التطبيق", "App folder"), false);
        place.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { pickBackupFolder(); }
        });
        box.addView(row(R.drawable.ic_set_pin, t("مكان النسخة", "Where it goes"), place));
        box.addView(note(Backup.describe(this, ar)));
        box.addView(note(t("النسخة بتتكتب لوحدها بعد أي تعديل ومرة كل يوم، واسم الملف " + Backup.FILE_NAME
                        + "، وهو نفس اللي زرار التصدير بيكتبه.",
                "The copy is written by itself after every change and once a day. The file is called " + Backup.FILE_NAME
                        + ", the same one the export button writes.")));
        return box;
    }

    private void pickBackupFolder() {
        try {
            Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                    | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
            startActivityForResult(intent, REQ_BACKUP_FOLDER);
        } catch (Throwable error) {
            toast(t("مش قادر أفتح اختيار المجلد", "Could not open the folder picker"));
        }
    }

    private View remindersSection() {
        LinearLayout box = section(t("التنبيهات", "Reminders"));

        box.addView(row(R.drawable.ic_set_bell, t("تنبيه قبل المناسبات ومواعيدي", "Remind me before occasions and my events"),
                toggle(Settings.remindersOn(this), new View.OnClickListener() {
                    public void onClick(View v) {
                        if (Settings.remindersOn(SettingsActivity.this)) {
                            Settings.setRemindersOn(SettingsActivity.this, false);
                            ReminderScheduler.reschedule(SettingsActivity.this);
                            refreshAll();
                            rebuild();
                        } else {
                            enableReminders();
                        }
                    }
                })));

        String[] labels = {t("نفس اليوم", "Same day"), t("يوم", "1 day"),
                t(Numerals.apply("3") + " أيام", "3 days"), t("أسبوع", "1 week")};
        box.addView(rowStacked(R.drawable.ic_set_bell, t("التنبيه قبل المناسبة بـ", "Remind me before the occasion"),
                chips(labels, leadIndex(Settings.reminderLead(this)), new OnPick() {
                    public void pick(int index) {
                        Settings.setReminderLead(SettingsActivity.this, Reminders.LEADS[index]);
                        ReminderScheduler.reschedule(SettingsActivity.this);
                        refreshAll();
                        rebuild();
                    }
                })));

        TextView time = chip(timeLabel(Settings.reminderHour(this), Settings.reminderMinute(this)), false);
        time.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { showReminderTime(); }
        });
        box.addView(row(R.drawable.ic_set_bell, t("وقت التنبيه", "Reminder time"), time));

        // A reminder here is a local alarm, so a phone that is allowed to close the app can lose
        // it silently. This row is the state, not a one-off prompt: it reads the real answer every
        // time the screen is built, and stops asking once the answer is yes.
        boolean exempt = Battery.exempt(this);
        TextView power = chip(exempt ? t("مسموح", "Allowed") : t("مقفول", "Blocked"), exempt);
        power.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { askBattery(); }
        });
        box.addView(row(R.drawable.ic_set_warning, t("من غير ما التليفون يقفل التطبيق", "Keep the phone from closing the app"), power));
        box.addView(note(t("على vivo كمان: فعّل «تشغيل تلقائي» وخلّي التطبيق «بدون قيود».",
                "On vivo as well: turn on Auto-start and set the app to No restrictions.")));
        batteryExemptAtBuild = exempt;
        batteryBuilt = true;

        if (!Settings.remindersOn(this)) {
            box.addView(note(t("التنبيهات متوقفة. لما تشغّلها هنطلب إذن الإشعارات مرة واحدة بس.",
                    "Reminders are off. Turning them on asks for the notification permission once.")));
        } else if (!Notifications.allowed(this)) {
            box.addView(note(t("الإشعارات مقفولة من إعدادات التليفون، فالتنبيهات مش هتظهر. افتحها من إعدادات التطبيق.",
                    "Notifications are blocked in the phone's settings, so reminders cannot appear. Turn them on in the app's settings.")));
        } else {
            box.addView(note(t("التنبيه بييجي على قناة اسمها «تنبيهات المناسبات» في إعدادات التليفون، فتقدر تسكتها أو تخفّضها من غير ما تفتح التطبيق.",
                    "Reminders arrive on a channel called Occasion reminders in the phone's settings, so you can silence or soften them without opening the app.")));
        }
        return box;
    }

    private int leadIndex(int lead) {
        for (int i = 0; i < Reminders.LEADS.length; i++) {
            if (Reminders.LEADS[i] == lead) return i;
        }
        return 1;
    }

    /** 9:00 as ٩:٠٠ ص in Arabic and 9:00 AM in English. */
    private String timeLabel(int hour, int minute) {
        return Phrases.clock(hour, minute, ar);
    }

    private void showReminderTime() {
        int theme = dark ? android.R.style.Theme_DeviceDefault_Dialog_Alert
                : android.R.style.Theme_DeviceDefault_Light_Dialog_Alert;
        android.app.TimePickerDialog picker = new android.app.TimePickerDialog(this, theme,
                new android.app.TimePickerDialog.OnTimeSetListener() {
                    public void onTimeSet(android.widget.TimePicker view, int hour, int minute) {
                        Settings.setReminderTime(SettingsActivity.this, hour, minute);
                        ReminderScheduler.reschedule(SettingsActivity.this);
                        refreshAll();
                        rebuild();
                    }
                }, Settings.reminderHour(this), Settings.reminderMinute(this),
                android.text.format.DateFormat.is24HourFormat(this));
        picker.show();
    }

    /** Turning reminders on asks for the notification permission first, and only here. */
    private void enableReminders() {
        if (android.os.Build.VERSION.SDK_INT >= 33
                && checkSelfPermission("android.permission.POST_NOTIFICATIONS")
                != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            Settings.setNotificationAsked(this, true);
            requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, REQ_NOTIFICATIONS);
            return;
        }
        Settings.setRemindersOn(this, true);
        ReminderScheduler.reschedule(this);
        rebuild();
        promptBattery();
    }

    /** Sends the user to the system's own ask, or says it is already done. */
    private void askBattery() {
        if (Battery.exempt(this)) {
            toast(t("التطبيق مستثنى خلاص من توفير الطاقة.", "The app is already exempt from battery optimisation."));
            return;
        }
        try {
            startActivity(Battery.request(this));
        } catch (Throwable noDirectAsk) {
            try {
                startActivity(Battery.list());
            } catch (Throwable nothingOpened) {
                toast(t("مش قادر أفتح إعدادات البطارية", "Could not open the battery settings"));
            }
        }
    }

    /**
     * The moment reminders are turned on is the moment the exemption matters, so it is asked for
     * here rather than left buried in a row further down the screen.
     */
    private void promptBattery() {
        if (Battery.exempt(this)) return;
        new AlertDialog.Builder(this, dark
                ? android.R.style.Theme_DeviceDefault_Dialog_Alert
                : android.R.style.Theme_DeviceDefault_Light_Dialog_Alert)
                .setTitle(t("التنبيهات محتاجة إذن البطارية", "Reminders need the battery exemption"))
                .setMessage(t("من غير الإذن ده التليفون ممكن يقفل التطبيق في الخلفية والتذكير يضيع. على vivo كمان فعّل «تشغيل تلقائي» وخلّي التطبيق «بدون قيود».",
                        "Without it the phone can close the app in the background and a reminder is lost. On vivo also turn on auto-start and set the app to no restrictions."))
                .setPositiveButton(t("افتح الإعدادات", "Open settings"), new android.content.DialogInterface.OnClickListener() {
                    public void onClick(android.content.DialogInterface d, int which) {
                        askBattery();
                    }
                })
                .setNegativeButton(t("بعدين", "Later"), null)
                .show();
    }

    private View locationSection() {
        LinearLayout box = section(t("الموقع", "Location"));
        String code = Settings.country(this);
        String label = code.length() == 0 ? t("اختيار البلد", "Choose country") : countryLabel(code);
        TextView pick = chip(label, false);
        pick.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { showCountryPicker(); }
        });
        box.addView(row(R.drawable.ic_set_pin, t("البلد", "Country"), pick));

        TextView use = chip(t("استخدم موقعي", "Use my location"), false);
        use.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                requestPermissions(new String[]{android.Manifest.permission.ACCESS_COARSE_LOCATION}, REQ_LOCATION);
            }
        });
        box.addView(row(R.drawable.ic_set_pin, t("تحديد البلد من الموقع", "Set country from location"), use));
        box.addView(note(t("مناسبات البلد اللي تختاره بتظهر مع المناسبات الدينية في \"المواسم الجاية\".",
                "Your country's occasions appear with the religious ones in Upcoming occasions.")));
        return box;
    }

    /** The country's name, preferring the Arab list so the picker and the row read the same. */
    private String countryLabel(String code) {
        String arab = CountryOccasions.arabName(code, ar);
        return arab.length() > 0 ? arab : LocationHelper.countryName(code, ar);
    }

    /** The picker: the 22 Arab countries, plus reading the country from the phone's location. */
    private void showCountryPicker() {
        final String current = Settings.country(this);
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(dp(4), dp(4), dp(4), dp(4));
        list.setBackgroundColor(CARD);

        list.addView(pickerRow(t("تحديد من الموقع", "Detect from location"), false, new View.OnClickListener() {
            public void onClick(View v) {
                if (countryDialog != null) countryDialog.dismiss();
                requestPermissions(new String[]{android.Manifest.permission.ACCESS_COARSE_LOCATION}, REQ_LOCATION);
            }
        }));
        list.addView(hairline());

        String[] codes = CountryOccasions.arabCodes();
        for (int i = 0; i < codes.length; i++) {
            final String chosen = codes[i];
            boolean on = chosen.equals(current);
            list.addView(pickerRow(CountryOccasions.arabName(chosen, ar), on,
                    new View.OnClickListener() {
                        public void onClick(View v) {
                            Settings.setCountry(SettingsActivity.this, chosen);
                            if (countryDialog != null) countryDialog.dismiss();
                            refreshAll();
                            rebuild();
                        }
                    }));
        }

        ScrollView scroll = new ScrollView(this);
        scroll.addView(list);

        int theme = dark ? android.R.style.Theme_DeviceDefault_Dialog_Alert
                : android.R.style.Theme_DeviceDefault_Light_Dialog_Alert;
        countryDialog = new AlertDialog.Builder(this, theme)
                .setTitle(t("البلد", "Country"))
                .setView(scroll)
                .setNegativeButton(t("إلغاء", "Cancel"), null)
                .create();
        countryDialog.show();
    }

    /** An email long enough to push the row apart is shortened, never wrapped. */
    private String shortAccount(String account) {
        if (account == null) return "";
        if (account.length() <= 24) return account;
        return account.substring(0, 21) + "\u2026";
    }

    /**
     * The account picker, the same one the main screen offers: the account owning the phone's
     * primary calendar first and marked as the suggestion, and nothing applied until a tap.
     */
    private void showAccountPicker() {
        SyncStatus.Snapshot snapshot = SyncStatus.get();
        final List<AccountChoice.Candidate> candidates = snapshot == null
                ? new java.util.ArrayList<AccountChoice.Candidate>() : snapshot.candidates;
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(dp(4), dp(4), dp(4), dp(4));
        list.setBackgroundColor(CARD);

        TextView intro = text(t("الحساب ده بيستخدمه التطبيق لو حاول يكتب التواريخ الهجرية في تقويم جوجل. مناسباتك نفسها متخزنة على التليفون وفي ملف نسخة احتياطية، مش على الحساب.",
                        "This account is what the app would use to write the Hijri dates into Google Calendar. Your occasions themselves live on the phone and in a backup file, not on the account."),
                11, INK3, false);
        intro.setPadding(dp(12), dp(8), dp(12), dp(10));
        list.addView(intro);
        list.addView(hairline());

        String current = Settings.account(this);
        int suggested = AccountChoice.preferredIndex(candidates);
        List<Integer> order = new java.util.ArrayList<Integer>();
        if (suggested >= 0) order.add(Integer.valueOf(suggested));
        for (int i = 0; i < candidates.size(); i++) {
            if (i != suggested) order.add(Integer.valueOf(i));
        }
        for (int k = 0; k < order.size(); k++) {
            final AccountChoice.Candidate candidate = candidates.get(order.get(k).intValue());
            boolean on = candidate.name.equalsIgnoreCase(current);
            boolean isSuggestion = order.get(k).intValue() == suggested;

            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.VERTICAL);
            row.setPadding(dp(12), dp(11), dp(12), dp(11));
            row.addView(text(candidate.name, 14, on ? TEAL : INK, on));
            if (isSuggestion) {
                row.addView(text(t("الحساب الأساسي على التليفون", "the phone's primary account"), 11, INK3, false));
            }
            row.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    Settings.setAccount(SettingsActivity.this, candidate.name);
                    Settings.setAccountAsked(SettingsActivity.this, true);
                    if (accountDialog != null) accountDialog.dismiss();
                    refreshAll();
                    rebuild();
                }
            });
            list.addView(row);
            if (k < order.size() - 1) list.addView(hairline());
        }

        ScrollView scroll = new ScrollView(this);
        scroll.addView(list);

        int theme = dark ? android.R.style.Theme_DeviceDefault_Dialog_Alert
                : android.R.style.Theme_DeviceDefault_Light_Dialog_Alert;
        accountDialog = new AlertDialog.Builder(this, theme)
                .setTitle(t("حساب جوجل", "Google account"))
                .setView(scroll)
                .setNegativeButton(t("إلغاء", "Cancel"), null)
                .create();
        accountDialog.show();
    }

    private View pickerRow(String label, boolean on, View.OnClickListener click) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(12), dp(11), dp(12), dp(11));
        row.addView(text(label, 14, on ? TEAL : INK, on),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        if (on) row.addView(glyph(R.drawable.ic_check, 16, TEAL));
        row.setOnClickListener(click);
        return row;
    }

    /** An icon from the app's own set, tinted and sized in dp. Same grid as MainActivity's. */
    private ImageView glyph(int res, int sizeDp, int tint) {
        ImageView view = new ImageView(this);
        view.setImageResource(res);
        view.setColorFilter(tint);
        view.setLayoutParams(new LinearLayout.LayoutParams(dp(sizeDp), dp(sizeDp)));
        return view;
    }

    private View hairline() {
        View line = new View(this);
        line.setBackgroundColor(HAIR);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, dp(1)));
        params.setMargins(dp(12), dp(2), dp(12), dp(2));
        line.setLayoutParams(params);
        return line;
    }

    private View dataSection() {
        LinearLayout box = section(t("بياناتي", "My data"));
        TextView export = chip(t("تصدير", "Export"), false);
        export.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { exportData(); }
        });
        box.addView(row(R.drawable.ic_set_data, t("تصدير المناسبات", "Export occasions"), export));
        TextView importButton = chip(t("استيراد", "Import"), false);
        importButton.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { importData(); }
        });
        box.addView(row(R.drawable.ic_set_data, t("استيراد المناسبات", "Import occasions"), importButton));
        box.addView(note(t("مناسباتك متخزنة على التليفون، وفي نسخة بتتكتب في ملف لوحدها. جوجل مش بيسمح لتطبيق عادي يعمل تقويم على حسابك، فالملف ده هو اللي بيفضل معاك لو التليفون ضاع.",
                "Your occasions are stored on the phone, and a copy is written to a file by itself. Google does not let an ordinary app create a calendar on your account, so that file is what stays with you if the phone is lost.")));
        box.addView(note(t("وإعداداتك كمان: أندرويد بياخد نسخة من إعداداتك ومناسباتك لحساب جوجل بتاعك، وهي مشفرة بالكود بتاعك (PIN) ومحدش يقدر يقراها. ملف التصدير تحت هو النسخة اللي في إيدك انت.",
                "Your settings too: Android copies your settings and occasions to your own Google account, end-to-end encrypted with your phone's PIN, and nobody can read it. The export file below is the copy you hold yourself.")));
        return box;
    }

    /**
     * The update section: what is installed, when it last looked, a switch, and a check on demand.
     * The switch is the whole of the user's control over the one request the app makes.
     */
    private View updatesSection() {
        LinearLayout box = section(t("التحديثات", "Updates"));
        String version = UpdateCheck.versionName(this);
        box.addView(note(t("الإصدار الحالي ", "Installed version ") + Numerals.apply(version)));

        long at = Settings.updateCheckedAt(this);
        // at is the moment of the check, not how long ago it was: duration() reads a clock time,
        // so handing it an elapsed time printed the whole era since 1970 as "20801 days ago".
        box.addView(note(at <= 0
                ? t("لسه ما اتعملهاش تحقق.", "Not checked yet.")
                : t("آخر تحقق ", "Last checked ") + Phrases.duration(at, ar)));

        TextView check = chip(t("تحقق الآن", "Check now"), false);
        check.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { checkUpdatesNow(); }
        });
        box.addView(row(R.drawable.ic_set_info, t("تحقق من وجود تحديث", "Look for an update"), check));

        box.addView(row(R.drawable.ic_set_info, t("إشعار عند وجود تحديث", "Tell me about updates"),
                toggle(Settings.updateCheck(this), new View.OnClickListener() {
                    public void onClick(View v) {
                        Settings.setUpdateCheck(SettingsActivity.this, !Settings.updateCheck(SettingsActivity.this));
                        rebuild();
                    }
                })));
        box.addView(note(t("بيتحقق كل مرة تفتح التطبيق. التنزيل والتثبيت بيحصلوا جوه التطبيق: بتدوس «حدّث الآن»، بتشوف التنزيل بيمشي، وبعدين بتدوس «تثبيت».",
                "Checks every time the app opens. The download and the install happen inside the app: tap Update now, watch the download, then tap Install.")));
        // A switch that is off is the reason no notice ever appears by itself, so the screen says
        // so instead of leaving him to wonder why the app never mentions a new version.
        if (!Settings.updateCheck(this)) {
            box.addView(note(t("التحقق التلقائي مقفول، فالتطبيق مش هيسأل لوحده. «تحقق الآن» بيشتغل عادي في أي وقت.",
                    "The automatic check is off, so the app will not ask by itself. \"Check now\" still works any time.")));
        }
        return box;
    }

    /** Checks on demand and says what it found, without leaving the screen. */
    private void checkUpdatesNow() {
        UpdateCheck.checkNow(this, new UpdateCheck.Listener() {
            public void onResult(String version, String link, int status) {
                if (isFinishing() || isDestroyed()) return;
                if (status == UpdateCheck.RATE_LIMITED) {
                    // Refused, not empty: GitHub stops answering after sixty requests an hour from
                    // one address. Saying so is the only honest answer, and nothing retries.
                    android.widget.Toast.makeText(SettingsActivity.this,
                            t("جيت هوب رافض طلبات التحديث دلوقتي (حد أقصى للطلبات في الساعة). جرّب تاني بعد شوية.",
                                    "GitHub is refusing update checks right now (hourly request limit). Try again in a while."),
                            android.widget.Toast.LENGTH_LONG).show();
                    return;
                }
                if (status == UpdateCheck.UNREACHABLE) {
                    // Nothing was asked and nothing answered, so there is nothing to say about
                    // versions: claiming "you are on the latest" here was a claim the app had not
                    // earned, and it is what hid a published update from him.
                    android.widget.Toast.makeText(SettingsActivity.this,
                            t("مش قادر أوصل للسيرفر. جرّب تاني بعد شوية.",
                                    "Could not reach the server. Try again in a moment."),
                            android.widget.Toast.LENGTH_SHORT).show();
                    return;
                }
                if (version.length() == 0) {
                    android.widget.Toast.makeText(SettingsActivity.this,
                            t("إنت على آخر إصدار", "You are on the latest version"),
                            android.widget.Toast.LENGTH_SHORT).show();
                    rebuild();
                } else {
                    // The screen is rebuilt only once the notice has been answered. Rebuilding
                    // beside it replaced this activity and took the dialog with it, which is why
                    // the notice flashed and vanished before he could tap either answer.
                    AlertDialog notice = UpdateCheck.prompt(SettingsActivity.this, version, link);
                    if (notice != null) {
                        notice.setOnDismissListener(new android.content.DialogInterface.OnDismissListener() {
                            public void onDismiss(android.content.DialogInterface dialog) {
                                // A download that started from this notice owns the screen now:
                                // rebuilding here would replace the activity under the download's
                                // own window and take it away with it.
                                if (UpdateInstall.running()) return;
                                rebuild();
                            }
                        });
                    }
                }
            }
        });
    }

    private View aboutSection() {
        LinearLayout box = section(t("عن التطبيق", "About"));
        TextView open = chip(t("افتح", "Open"), false);
        open.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                startActivity(new Intent(SettingsActivity.this, AboutActivity.class));
            }
        });
        box.addView(row(R.drawable.ic_set_info, t("عن التطبيق", "About"), open));
        box.addView(note(t("الإصدار والمطور ومعلومات عن التقويم.", "Version, developer and how the calendar works.")));
        return box;
    }

    // ---------- pieces

    private interface OnPick { void pick(int index); }

    private LinearLayout section(String title) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(round(CARD, 18, 0, 0));
        box.setPadding(dp(14), dp(12), dp(14), dp(12));

        TextView heading = text(title, 13, TEAL, true);
        heading.setPadding(dp(2), 0, 0, dp(6));
        box.addView(heading);

        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.setMargins(0, 0, 0, dp(12));
        box.setLayoutParams(params);
        return box;
    }

    /** Label on its own line with the control underneath, for controls too wide to sit beside it. */
    private View rowStacked(int iconRes, String label, View control) {
        LinearLayout block = new LinearLayout(this);
        block.setOrientation(LinearLayout.VERTICAL);
        block.setPadding(0, dp(7), 0, dp(7));

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        ImageView icon = new ImageView(this);
        icon.setImageResource(iconRes);
        icon.setColorFilter(TEAL);   // the file's own colour is the light one; the theme decides
        LinearLayout.LayoutParams iconParams = new LinearLayout.LayoutParams(dp(20), dp(20));
        iconParams.setMargins(0, 0, dp(10), 0);
        top.addView(icon, iconParams);
        top.addView(text(label, 14, INK, false),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        block.addView(top);

        LinearLayout holder = new LinearLayout(this);
        holder.setOrientation(LinearLayout.HORIZONTAL);
        holder.setPadding(dp(30), dp(6), 0, 0);
        holder.addView(control);
        block.addView(holder);
        return block;
    }

    private View row(int iconRes, String label, View control) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(7), 0, dp(7));

        ImageView icon = new ImageView(this);
        icon.setImageResource(iconRes);
        icon.setColorFilter(TEAL);   // the file's own colour is the light one; the theme decides
        LinearLayout.LayoutParams iconParams = new LinearLayout.LayoutParams(dp(20), dp(20));
        iconParams.setMargins(0, 0, dp(10), 0);
        row.addView(icon, iconParams);

        TextView name = text(label, 14, INK, false);
        row.addView(name, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        if (control != null) row.addView(control);
        return row;
    }

    private LinearLayout chips(String[] labels, int selected, final OnPick onPick) {
        LinearLayout group = new LinearLayout(this);
        group.setOrientation(LinearLayout.HORIZONTAL);
        for (int i = 0; i < labels.length; i++) {
            final int index = i;
            TextView chip = chip(labels[i], i == selected);
            chip.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) { onPick.pick(index); }
            });
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            params.setMargins(dp(4), 0, 0, 0);
            group.addView(chip, params);
        }
        return group;
    }

    private TextView chip(String label, boolean selected) {
        TextView chip = text(label, 12, selected ? (dark ? 0xFF0E1A16 : Color.WHITE) : INK2, selected);
        chip.setGravity(Gravity.CENTER);
        chip.setBackground(round(selected ? TEAL : FIELD, 9, 0, 0));
        chip.setPadding(dp(10), dp(6), dp(10), dp(6));
        return chip;
    }

    private TextView toggle(boolean on, View.OnClickListener click) {
        TextView button = chip(on ? t("مفعّل", "On") : t("متوقف", "Off"), on);
        button.setOnClickListener(click);
        return button;
    }

    private TextView note(String text) {
        TextView view = text(text, 11, INK3, false);
        view.setPadding(dp(2), dp(4), dp(2), 0);
        return view;
    }

    private TextView text(String value, int sizeSp, int color, boolean bold) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, Layouts.scaled(sizeSp, widthDp));
        view.setTextColor(color);
        int weight = Settings.weight(this);
        int style = Settings.style(this);
        view.setTypeface(Fonts.ofText(this, value, bold, weight, style));
        return view;
    }

    private GradientDrawable round(int color, int radiusDp, int strokeColor, int strokeDp) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setShape(GradientDrawable.RECTANGLE);
        drawable.setColor(color);
        drawable.setCornerRadius(dp(radiusDp));
        if (strokeDp > 0) drawable.setStroke(dp(strokeDp), strokeColor);
        return drawable;
    }

    private int dp(int value) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value,
                getResources().getDisplayMetrics()));
    }

    private String t(String arabic, String english) {
        return Settings.isArabic(this) ? arabic : english;
    }

    /** Pushes a change to the widgets, the launcher icon and the main screen. */
    private void refreshAll() {
        try {
            WidgetSupport.refresh(this);
        } catch (Throwable ignored) {
            // the widgets catch up on their next update
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        if (requestCode == REQ_NOTIFICATIONS) {
            boolean granted = grantResults.length > 0
                    && grantResults[0] == android.content.pm.PackageManager.PERMISSION_GRANTED;
            Settings.setRemindersOn(this, granted);
            ReminderScheduler.reschedule(this);
            if (granted) {
                // the first time reminders are switched on goes through the permission, so the
                // battery question has to be asked here too, not only on the toggle's own path
                promptBattery();
            }
            if (!granted) {
                Toast.makeText(this, t("من غير إذن الإشعارات مفيش تنبيهات. تقدر تفتحه من إعدادات التليفون في أي وقت.",
                        "Without the notification permission there are no reminders. You can turn it on in the phone's settings any time."),
                        Toast.LENGTH_LONG).show();
            }
            rebuild();
            return;
        }
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        boolean granted = grantResults.length > 0
                && grantResults[0] == android.content.pm.PackageManager.PERMISSION_GRANTED;
        if (requestCode == REQ_CALENDAR_WRITE) {
            if (granted) {
                Settings.setCalendarWrite(this, true);
                syncOccasionsNow();
            } else {
                toast(t("تمام، التطبيق شغال عادي من غير ما يكتب في تقويم التليفون.",
                        "Fine, the app works normally without writing to the phone's calendar."));
            }
            rebuild();
            return;
        }
        if (requestCode == REQ_OCCASIONS) {
            if (granted) {
                SyncFlow.turnOn(this, afterSync());
            } else {
                toast(t("تمام، التطبيق شغال عادي من غير تقويم جوجل.",
                        "Fine, the app works normally without Google Calendar."));
            }
        } else if (requestCode == 2003) {
            if (granted) {
                Settings.setShowEvents(this, true);
            } else {
                toast(t("تمام، التطبيق شغال عادي من غير ما يعرض مواعيدك.",
                        "Fine, the app works normally without showing your events."));
            }
        } else if (requestCode == REQ_LOCATION) {
            if (granted) {
                toast(t("تم. هنجيب البلد من موقعك.", "Got it. Reading your country from location."));
            } else {
                toast(t("تمام، هنشتغل على تقويم أم القرى، وتقدر تعدّل الفرق بنفسك.",
                        "Fine, the app follows Umm al-Qura, and you can adjust the offset yourself."));
            }
        }
        rebuild();
    }

    private void exportData() {
        try {
            Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.setType("text/plain");
            intent.putExtra(Intent.EXTRA_TITLE, "hijri-occasions.txt");
            startActivityForResult(intent, 2004);
        } catch (Throwable error) {
            toast(t("مش قادر أفتح مكان الحفظ", "Could not open a save location"));
        }
    }

    private void importData() {
        try {
            Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.setType("*/*");
            startActivityForResult(intent, 2005);
        } catch (Throwable error) {
            toast(t("مش قادر أفتح الملفات", "Could not open files"));
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode != RESULT_OK || data == null) return;
        Uri uri = data.getData();
        if (uri == null) return;
        try {
            if (requestCode == REQ_BACKUP_FOLDER) {
                getContentResolver().takePersistableUriPermission(uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
                Backup.setFolder(this, uri.toString());
                final boolean[] written = new boolean[1];
                Work.submit("backup-now", new Work.Job() {
                    public void run() {
                        written[0] = Backup.writeNow(SettingsActivity.this);
                    }
                }, new Work.Job() {
                    public void run() {
                        toast(written[0]
                                ? t("تم. النسخة اتكتبت في المجلد ده", "Done. The copy was written into that folder")
                                : t("اخترت المجلد، بس مفيش مناسبات تتكتب", "Folder chosen, but there are no occasions to write"));
                        refreshAll();
                        rebuild();
                    }
                });
                return;
            }
            if (requestCode == 2004) {
                String raw = PersonalStore.raw(this);
                if (raw.trim().length() == 0) {
                    toast(t("مفيش مناسبات تتصدّر", "Nothing to export"));
                    return;
                }
                java.io.OutputStream out = getContentResolver().openOutputStream(uri);
                if (out == null) return;
                out.write(("# Hijri Calendar occasions\n" + raw).getBytes("UTF-8"));
                out.close();
                toast(t("تم التصدير", "Exported"));
            } else if (requestCode == 2005) {
                java.io.InputStream in = getContentResolver().openInputStream(uri);
                if (in == null) return;
                java.io.ByteArrayOutputStream buffer = new java.io.ByteArrayOutputStream();
                byte[] chunk = new byte[4096];
                int read;
                while ((read = in.read(chunk)) > 0) buffer.write(chunk, 0, read);
                in.close();
                int added = PersonalStore.merge(this,
                        PersonalEntries.parse(new String(buffer.toByteArray(), "UTF-8")));
                toast(added == 0 ? t("مفيش حاجة جديدة في الملف", "Nothing new in that file")
                        : t("تم استيراد " + Numerals.apply(added), "Imported " + added));
            }
        } catch (Throwable error) {
            toast(t("حصلت مشكلة في الملف", "Something went wrong with that file"));
        }
    }

    private void toast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
    }

    @Override
    protected void onResume() {
        super.onResume();
        // The same window the main screen shows: a download started from here gets its window back
        // when this screen is rebuilt under it, and one waiting for the install permission starts.
        UpdateInstall.attach(this);
        // coming back from the system's battery screen: show the new answer, do not keep asking
        if (batteryBuilt && batteryExemptAtBuild != Battery.exempt(this)) rebuild();
    }

    @Override
    protected void onStart() {
        super.onStart();
        IconSwitcher.screenStarted();
    }

    @Override
    protected void onStop() {
        super.onStop();
        IconSwitcher.screenStopped(this);
    }
}
