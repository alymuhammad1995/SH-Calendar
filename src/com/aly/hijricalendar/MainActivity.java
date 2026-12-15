package com.aly.hijricalendar;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.Color;
import android.graphics.Typeface;
import android.content.ContentUris;
import android.content.ContentValues;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.net.Uri;
import android.provider.CalendarContract;
import android.graphics.drawable.GradientDrawable;
import android.location.Location;
import android.os.Build;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ImageView;
import android.widget.ArrayAdapter;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class MainActivity extends Activity {

    /**
     * Where the page was, and which occasion was just saved, kept across the rebuild that follows
     * every edit. A rebuild is a new activity with a new scroll view, so without this the page
     * starts at the top and the thing he just saved can land off screen.
     */
    private static int pendingHomeY = -1;
    private static String pendingAnchorId;
    private ScrollView homeScroll;
    private View anchorRow;

    private int BG = 0xFFF7F4F2;
    private int CARD = 0xFFFFFFFF;
    private int INK = 0xFF17120F;
    private int INK2 = 0xFF4A4441;
    private int INK3 = 0xFF635C59;
    private int HAIR = 0xFFE7E3E1;
    private int TEAL = 0xFF4E8F80;
    private int TEAL_WASH = 0xFFEAF2EF;
    private int TEAL_TEXT = 0xFF2A6F60;
    private int RED = 0xFFB0332A;
    private int FIELD = 0xFFF3F0EE;
    private boolean darkNow;
    private static final int REQ_LOCATION = 1001;
    private static final int REQ_CAL_READ = 1003;
    private static final int REQ_EXPORT = 1004;
    private static final int REQ_IMPORT = 1005;
    private static final int REQ_OCCASIONS = 1006;
    private static final int REQ_NOTIFY = 1007;

    private boolean ar;
    private int style;
    private int adjust;
    private int todayReal;
    /** The Gregorian month on screen. Gregorian leads the month view; the Hijri month follows it. */
    private int viewYear;
    private int viewMonth;
    private int selectedReal;

    private TextView monthTitle;
    private TextView monthSub;
    private LinearLayout weekHeader;
    private LinearLayout gridBox;
    private TextView selectedInfo;

    private boolean hijriToGreg = true;
    private TextView tabHijri;
    private TextView tabGreg;
    private EditText dayInput;
    private EditText yearInput;
    private Spinner monthSpin;
    private TextView convResult;
    private boolean updatingInputs;
    private Set<Integer> daysWithEvents = new HashSet<Integer>();
    private Set<Integer> personalDays = new HashSet<Integer>();
    private boolean occasionSyncRan;
    private boolean updateChecked;
    /** The screen's width in dp, which is the only thing that decides the wide layout. */
    private int widthDp;
    /**
     * How many characters a typed greeting may carry. Forty is the largest round number that holds
     * both card shapes in both languages, measured on the card's own type: Arabic still sits at the
     * largest size on the square card, and English, the tighter of the two, has room to spare.
     */
    private static final int GREETING_LIMIT = 40;
    private LinearLayout searchResultsBox;
    private int viewMode;
    private RecreateGate gate;
    private boolean syncRecreated;
    private boolean accountAsked;
    private AlertDialog accountDialog;
    private int dataVersionAtBuild;
    private boolean rebuiltForData;
    /** Where the events card is drawn, so a reload can replace it without rebuilding the screen. */
    private LinearLayout eventsSlot;
    /** Watches the phone's calendar while this screen is in front, so another app's change lands. */
    private android.database.ContentObserver calendarWatcher;
    private boolean refreshQueued;
    private boolean startedOnce;
    private boolean countryPrompted;
    private boolean restoreOffered;
    private AlertDialog updateDialog;
    /** This screen has already put the update notice up: a fresh start asks again, a resume does not. */
    private boolean updateAnswered;
    /** Whether this screen is actually in front, so a dialog shown on it will be seen. */
    private boolean resumed;

    private String t(String arabic, String english) {
        return ar ? arabic : english;
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        try {
            buildUi();
        } catch (Throwable error) {
            showFallback(error);
        }
    }

    private AlertDialog.Builder dialogBuilder() {
        int theme = darkNow ? android.R.style.Theme_DeviceDefault_Dialog_Alert
                : android.R.style.Theme_DeviceDefault_Light_Dialog_Alert;
        return new AlertDialog.Builder(this, theme);
    }

    private boolean systemIsDark() {
        int mode = getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
        return mode == Configuration.UI_MODE_NIGHT_YES;
    }

    private boolean shouldBeDark() {
        return AppTheme.dark(Settings.theme(this), systemIsDark());
    }

    /** Text that sits on the solid teal: white on the dark teal, near-black on the light mint. */
    private int onTealText() {
        return darkNow ? 0xFF0E1A16 : Color.WHITE;
    }

    private void applyPalette() {
        darkNow = shouldBeDark();
        if (WidgetTheme.isPure(this)) {
            BG = Skin.BG;
            CARD = Skin.CARD;
            INK = Skin.INK;
            INK2 = Skin.INK2;
            INK3 = Skin.INK3;
            HAIR = Skin.HAIR;
            TEAL = Skin.TEAL;
            TEAL_WASH = Skin.TEAL_WASH;
            TEAL_TEXT = Skin.TEAL_TEXT;
            RED = Skin.RED;
            FIELD = Skin.FIELD;
        } else if (darkNow) {
            BG = 0xFF14100F;
            CARD = 0xFF1E1918;
            INK = 0xFFFCFAF9;
            INK2 = 0xFFCFC7C3;
            INK3 = 0xFFB0A7A3;
            HAIR = 0xFF2E2826;
            TEAL = 0xFF7FC0AE;
            TEAL_WASH = 0xFF22302C;
            TEAL_TEXT = 0xFF7FC0AE;
            RED = 0xFFE06A5E;
            FIELD = 0xFF261F1D;
        } else {
            BG = 0xFFF7F4F2;
            CARD = 0xFFFFFFFF;
            INK = 0xFF17120F;
            INK2 = 0xFF4A4441;
            INK3 = 0xFF635C59;
            HAIR = 0xFFE7E3E1;
            TEAL = 0xFF2F7D6C;
            TEAL_WASH = 0xFFEAF2EF;
            TEAL_TEXT = 0xFF2A6F60;
            RED = 0xFFB0332A;
            FIELD = 0xFFF3F0EE;
        }
    }

    private void buildUi() {
        Numerals.setArabicIndic(Settings.arabicIndic(this));
        applyPalette();
        ar = Settings.isArabic(this);
        style = Settings.style(this);
        adjust = Settings.adjust(this);
        todayReal = Settings.todayReal();
        int[] h = Settings.hijriOn(todayReal, adjust);
        if (h == null) {
            adjust = 0;
            h = Settings.hijriOn(todayReal, 0);
        }
        if (h == null) {
            todayReal = HijriCal.toDayNumber(1448, 7, 4);
            h = HijriCal.fromDayNumber(todayReal);
        }
        int[] g = HijriCal.dayNumberToGreg(todayReal);
        viewYear = g[0];
        viewMonth = g[1];
        selectedReal = todayReal;

        widthDp = getResources().getConfiguration().screenWidthDp;

        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setBackgroundColor(BG);
        page.setLayoutDirection(ar ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);
        page.setPadding(dp(Layouts.gutterDp(widthDp)), dp(26), dp(Layouts.gutterDp(widthDp)), dp(28));

        page.addView(titleBlock());
        page.addView(todayCard());
        page.addView(monthCard());
        eventsSlot = new LinearLayout(this);
        eventsSlot.setOrientation(LinearLayout.VERTICAL);
        page.addView(eventsSlot);
        page.addView(converterCard());
        page.addView(searchCard());
        page.addView(personalCard());
        page.addView(occasionsCard());
        page.addView(footer());

        ScrollView scroll = new ScrollView(this);
        // An id is what lets Android save a scroll position at all; the explicit restore below is
        // what makes it exact, because a restored offset can be clamped to zero before the page
        // has been measured.
        scroll.setId(R.id.home_scroll);
        homeScroll = scroll;
        scroll.setBackgroundColor(BG);
        scroll.setFillViewport(true);
        // On a phone the page is the scroll's only child, exactly as it has always been. On a wide
        // screen it is capped and centred, because a column of cards stretched across a tablet is
        // the thing that reads as a phone app blown up.
        int cap = Layouts.contentMaxDp(widthDp);
        if (cap > 0) {
            android.widget.FrameLayout holder = new android.widget.FrameLayout(this);
            holder.setBackgroundColor(BG);
            android.widget.FrameLayout.LayoutParams capped = new android.widget.FrameLayout.LayoutParams(
                    dp(cap), ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER_HORIZONTAL);
            holder.addView(page, capped);
            scroll.addView(holder, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT));
        } else {
            scroll.addView(page, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT));
        }
        setContentView(scroll);
        afterLayout(scroll, new Runnable() {
            public void run() {
                restoreHomeScroll(scroll);
                revealSavedOccasion(scroll);
            }
        });

        // recorded, not applied: the launcher alias must not change while a task is live
        IconSwitcher.request(this);
        if (LocationHelper.hasPermission(this) && Settings.country(this).length() == 0) {
            detectCountry(true);
        }
        loadEvents();
        renderEventsCard();
        renderMonth();
        initConverterValues();
        updateConverter();
        applyDayExtra();
        // Arm the rebuild gate with the settings this screen was actually built from.
        gate = new RecreateGate(Settings.generation(this));
        Notifications.ensureChannel(this);
        ReminderScheduler.catchUp(this);
        ReminderScheduler.reschedule(this);
        ReminderScheduler.scheduleEventRemindersAsync(this);
        Backup.schedule(this);
        Backup.ensureFresh(this);
        handleCloudRedirect();
        // Nothing on this screen asks the calendar provider any more: the account state and the
        // events are read in the background, and the screen rebuilds once when they land.
        dataVersionAtBuild = SyncStatus.version();
        rebuiltForData = false;
        ensureData();
    }

    /** Kicks off the background read of the account state. */
    private void ensureData() {
        if (!Settings.calendarWrite(this)) return;
        SyncStatus.ensure(this, new Runnable() {
            public void run() { onDataArrived(); }
        });
    }

    /** Rebuilds once when the account snapshot lands, so the status line shows what was read. */
    private void onDataArrived() {
        if (rebuiltForData) return;
        if (SyncStatus.version() == dataVersionAtBuild) return;
        rebuiltForData = true;
        recreate();
    }

    /**
     * Makes sure the events for the month on screen are loaded, and redraws when they land.
     * The window always includes today, so the today card keeps working while the user browses
     * other months.
     */
    private void ensureMonthWindow() {
        int monthStart = HijriCal.gregToDayNumber(viewYear, viewMonth, 1);
        int length = HijriCal.gregMonthLength(viewYear, viewMonth);
        int from = Math.min(monthStart, todayReal) - 45;
        int to = Math.max(monthStart + length, todayReal) + 45;
        if (CalendarCache.covers(monthStart, monthStart + length)) return;
        CalendarCache.ensure(this, from, to, new Runnable() {
            public void run() {
                renderData();
            }
        });
    }

    /**
     * Draws everything that comes from the calendar out of the snapshot in memory: the month grid,
     * the list, and the events card. One entry point, so a load that lands redraws all of it.
     */
    private void renderData() {
        loadEvents();
        renderEventsCard();
        renderMonth();
    }

    /**
     * Draws the events card again from the snapshot in memory.
     *
     * The card used to be built once, when the screen was built. A reload that landed afterwards
     * redrew the month and left the card holding the values it was born with, so an edited event
     * kept its old title and a deleted one stayed on the card until the whole screen was rebuilt.
     */
    private void renderEventsCard() {
        if (eventsSlot == null) return;
        try {
            eventsSlot.removeAllViews();
            if (!Settings.showEvents(this) || !HijriCalendarSync.hasRead(this)) return;
            eventsSlot.addView(eventsCard());
        } catch (Throwable error) {
            Diag.record(this, "drawing the events card", error);
        }
    }

    /**
     * Reads the calendar again and draws it in place, after a write or after someone else changed
     * the calendar.
     *
     * A write does not rebuild the screen any more. A rebuild draws from the cache that is in
     * memory at that moment, which is the cache from before the write, so the screen came back
     * showing the old values and only a fresh start showed the new ones.
     */
    private void refreshFromProvider() {
        CalendarCache.invalidate();
        CalendarReader.forgetAppCalendars();
        renderData();
    }

    /**
     * Watches the phone's calendar while this screen is in front.
     *
     * Nothing used to watch it, so a change made in another calendar app never reached this screen:
     * the snapshot in memory was still valid by its own clock and the screen had no reason to ask.
     */
    private void watchCalendar() {
        if (calendarWatcher != null) return;
        try {
            calendarWatcher = new android.database.ContentObserver(
                    new android.os.Handler(android.os.Looper.getMainLooper())) {
                @Override
                public void onChange(boolean selfChange) {
                    // his own write and another app's write both land here, and one redraw answers
                    // both: several rows changing at once is still one question for the provider
                    if (refreshQueued) return;
                    refreshQueued = true;
                    Work.delay(350L, new Runnable() {
                        public void run() {
                            refreshQueued = false;
                            refreshFromProvider();
                        }
                    });
                }
            };
            android.content.ContentResolver resolver = getContentResolver();
            resolver.registerContentObserver(CalendarContract.Events.CONTENT_URI, true, calendarWatcher);
            resolver.registerContentObserver(CalendarContract.Calendars.CONTENT_URI, true, calendarWatcher);
            resolver.registerContentObserver(CalendarContract.Reminders.CONTENT_URI, true, calendarWatcher);
        } catch (Throwable error) {
            Diag.record(this, "watching the calendar", error);
        }
    }

    private void unwatchCalendar() {
        if (calendarWatcher == null) return;
        try {
            getContentResolver().unregisterContentObserver(calendarWatcher);
        } catch (Throwable ignored) {
            // a watcher that cannot be removed goes with the screen
        }
        calendarWatcher = null;
    }

    /** Never leave a blank screen: any failure shows a readable message and a retry. */
    private void showFallback(Throwable error) {
        Diag.record(this, "opening the main screen", error);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        box.setBackgroundColor(BG);
        box.setPadding(dp(24), dp(44), dp(24), dp(24));
        box.addView(text("SH-Calendar", 22, INK, true));
        TextView info = text("حصلت مشكلة في عرض الشاشة. جرّب تفتحها تاني.", 14, INK2, false);
        info.setPadding(0, dp(10), 0, dp(6));
        box.addView(info);
        String message = error == null ? "" : String.valueOf(error.getMessage());
        if (message.length() > 0) {
            TextView detail = text(message, 11, INK3, false);
            detail.setPadding(0, 0, 0, dp(14));
            box.addView(detail);
        }
        TextView retry = text("إعادة المحاولة", 14, TEAL, true);
        retry.setPadding(dp(14), dp(12), dp(14), dp(12));
        retry.setBackground(round(TEAL_WASH, 10, 0, 0));
        retry.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { recreate(); }
        });
        box.addView(retry);
        setContentView(box);
    }

    private View titleBlock() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, 0, 0, dp(14));

        LinearLayout titles = new LinearLayout(this);
        titles.setOrientation(LinearLayout.VERTICAL);
        titles.addView(text("SH-Calendar", 26, INK, true));
        TextView sub = text(t("تقويم أم القرى", "Umm al-Qura calendar"), 12, INK2, false);
        sub.setPadding(0, dp(2), 0, 0);
        titles.addView(sub);

        LinearLayout settings = new LinearLayout(this);
        settings.setOrientation(LinearLayout.HORIZONTAL);
        settings.setGravity(Gravity.CENTER_VERTICAL);
        settings.setPadding(dp(10), dp(7), dp(10), dp(7));
        settings.setBackground(round(TEAL_WASH, 10, 0, 0));
        ImageView gear = new ImageView(this);
        gear.setImageResource(R.drawable.ic_set_gear);
        gear.setColorFilter(TEAL);
        LinearLayout.LayoutParams gearParams = new LinearLayout.LayoutParams(dp(16), dp(16));
        gearParams.setMargins(0, 0, dp(6), 0);
        settings.addView(gear, gearParams);
        settings.addView(text(t("الإعدادات", "Settings"), 12, TEAL, true));
        settings.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { showSettings(); }
        });

        row.addView(titles, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(settings);
        return row;
    }

    private View todayCard() {
        LinearLayout card = card();
        int[] h = HijriCal.fromDayNumber(todayReal + adjust);
        int[] g = HijriCal.dayNumberToGreg(todayReal);

        TextView label = text(t("النهارده", "Today"), 12, INK3, false);
        label.setPadding(0, 0, 0, dp(4));
        TextView big = text(HijriCal.weekdayName(todayReal, ar) + " " + HijriCal.formatHijri(h, ar),
                21, INK, true);
        big.setPadding(0, 0, 0, dp(4));

        card.addView(label);
        card.addView(big);
        card.addView(text(HijriCal.formatGreg(g, ar), 13, INK2, false));
        return card;
    }

    private View eventsCard() {
        LinearLayout card = card();
        LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cardParams.bottomMargin = dp(16);
        card.setLayoutParams(cardParams);

        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.setPadding(0, 0, 0, dp(6));
        head.addView(text(t("مواعيدي النهارده", "My events today"), 18, INK, true),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView add = choiceButton(t("أضف موعد", "Add event"), false, new View.OnClickListener() {
            public void onClick(View v) { showAddEvent(); }
        });
        // a pill sized to its own words: a stretched button read as a second heading
        add.setPadding(dp(14), dp(8), dp(14), dp(8));
        head.addView(add, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        card.addView(head);

        List<CalendarReader.Event> events = CalendarCache.onDay(todayReal);
        if (events.isEmpty()) {
            TextView none = text(t("مفيش مواعيد النهارده", "No events today"), 13, INK3, false);
            none.setPadding(0, dp(8), 0, dp(2));
            card.addView(none);
            return card;
        }
        int shown = 0;
        for (final CalendarReader.Event event : events) {
            // every event of the day: the card used to stop at five, and the sixth was the one
            // he had just made, so a real event read as a lost one
            if (shown > 0) card.addView(rule());   // a divider between rows, never after the last
            shown++;

            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            // one row height for every row, with a time or without, so the list reads as a list
            row.setMinimumHeight(dp(44));
            row.setPadding(0, dp(11), 0, dp(11));

            View bar = new View(this);
            bar.setBackground(round(event.color == 0 ? INK3 : event.color, 2, 0, 0));
            LinearLayout.LayoutParams barParams = new LinearLayout.LayoutParams(dp(3), dp(20));
            barParams.setMargins(0, 0, dp(10), 0);
            row.addView(bar, barParams);

            TextView name = text(event.title, 14, INK, false);
            name.setMaxLines(2);
            name.setEllipsize(android.text.TextUtils.TruncateAt.END);
            row.addView(name, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            if (!event.allDay) {
                java.util.Calendar clock = java.util.Calendar.getInstance();
                clock.setTimeInMillis(event.startMillis);
                // the clock the phone uses, so a row and the form that made it agree
                TextView when = text(Time12.clock(clock.get(java.util.Calendar.HOUR_OF_DAY),
                        clock.get(java.util.Calendar.MINUTE), ar, twentyFourHour()), 12, INK2, false);
                when.setPadding(dp(10), 0, 0, 0);
                row.addView(when);
            }
            // the row is the event: tapping it opens the record behind it
            row.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    openEvent(event);
                }
            });
            card.addView(row);
        }
        return card;
    }

    /** Reads this month's events once so the grid can mark the days that have any. */
    private void loadEvents() {
        daysWithEvents = new HashSet<Integer>();
        if (!Settings.showEvents(this) || !HijriCalendarSync.hasRead(this)) return;
        int monthStart = HijriCal.gregToDayNumber(viewYear, viewMonth, 1);
        int length = HijriCal.gregMonthLength(viewYear, viewMonth);
        daysWithEvents = CalendarCache.daysIn(monthStart, monthStart + length);
        ensureMonthWindow();
    }

    private View monthCard() {
        LinearLayout card = card();

        monthTitle = text("", 22, INK, true);
        monthTitle.setGravity(Gravity.CENTER);
        monthTitle.setPadding(0, 0, 0, dp(2));
        // the Hijri line under the Gregorian month, the second half of the swap
        monthSub = text("", 12, INK2, false);
        monthSub.setGravity(Gravity.CENTER);
        monthSub.setPadding(0, 0, 0, dp(10));

        LinearLayout nav = new LinearLayout(this);
        nav.setOrientation(LinearLayout.HORIZONTAL);
        nav.setGravity(Gravity.CENTER_VERTICAL);
        nav.addView(navButton(t("السابق", "Previous"), new View.OnClickListener() {
            public void onClick(View v) { navStep(-1); }
        }), navParams());
        nav.addView(navButton(t("النهارده", "Today"), new View.OnClickListener() {
            public void onClick(View v) { goToday(); }
        }), navParams());
        nav.addView(navButton(t("التالي", "Next"), new View.OnClickListener() {
            public void onClick(View v) { navStep(1); }
        }), navParams());

        weekHeader = new LinearLayout(this);
        LinearLayout weekRow = weekHeader;
        weekRow.setOrientation(LinearLayout.HORIZONTAL);
        weekRow.setPadding(0, dp(12), 0, dp(2));
        for (int i = 0; i < 7; i++) {
            // the header follows the week's own start, so the first column is the day he chose
            TextView d = text(HijriCal.weekdayShort(Week.weekdayAt(Settings.firstDay(this), i), ar), 11, INK3, false);
            d.setGravity(Gravity.CENTER);
            weekRow.addView(d, weightParams(1, dp(Layouts.weekdayHeaderHeightDp(widthDp))));
        }

        LinearLayout modeRow = new LinearLayout(this);
        modeRow.setOrientation(LinearLayout.HORIZONTAL);
        modeRow.setPadding(0, dp(8), 0, dp(2));
        String[] modeNames = {t("شهر", "Month"), t("أسبوع", "Week"), t("يوم", "Day")};
        for (int i = 0; i < 3; i++) {
            final int mode = i;
            modeRow.addView(choiceButton(modeNames[i], viewMode == i, new View.OnClickListener() {
                public void onClick(View v) {
                    viewMode = mode;
                    recreate();
                }
            }), navParams());
        }

        gridBox = new LinearLayout(this);
        gridBox.setOrientation(LinearLayout.VERTICAL);

        selectedInfo = text("", 12, INK2, false);
        selectedInfo.setGravity(Gravity.CENTER);
        selectedInfo.setPadding(0, dp(10), 0, 0);

        card.addView(monthTitle);
        card.addView(monthSub);
        card.addView(nav);
        card.addView(weekRow);
        card.addView(gridBox);
        card.addView(selectedInfo);
        return card;
    }

    private View converterCard() {
        LinearLayout card = card();

        TextView title = text(t("تحويل التاريخ", "Date converter"), 18, INK, true);
        title.setPadding(0, 0, 0, dp(10));

        LinearLayout tabs = new LinearLayout(this);
        tabs.setOrientation(LinearLayout.HORIZONTAL);
        tabs.setBackground(round(TEAL_WASH, 12, 0, 0));
        tabs.setPadding(dp(3), dp(3), dp(3), dp(3));

        tabHijri = text(t("من هجري لميلادي", "Hijri to Gregorian"), 12, TEAL_TEXT, true);
        tabHijri.setGravity(Gravity.CENTER);
        tabHijri.setPadding(0, dp(8), 0, dp(8));
        tabHijri.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { setDirection(true); }
        });
        tabGreg = text(t("من ميلادي لهجري", "Gregorian to Hijri"), 12, INK2, false);
        tabGreg.setGravity(Gravity.CENTER);
        tabGreg.setPadding(0, dp(8), 0, dp(8));
        tabGreg.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { setDirection(false); }
        });
        tabs.addView(tabHijri, weightParams(1, ViewGroup.LayoutParams.WRAP_CONTENT));
        tabs.addView(tabGreg, weightParams(1, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout fields = new LinearLayout(this);
        fields.setOrientation(LinearLayout.HORIZONTAL);
        fields.setPadding(0, dp(14), 0, 0);

        dayInput = numberField();
        yearInput = numberField();
        keepNumerals(dayInput);
        keepNumerals(yearInput);
        monthSpin = new Spinner(this, Spinner.MODE_DROPDOWN);
        monthSpin.setBackground(round(FIELD, 10, 0, 0));
        monthSpin.setPadding(dp(8), 0, dp(8), 0);

        fields.addView(labeled(t("اليوم", "Day"), dayInput), weightParams(10, ViewGroup.LayoutParams.WRAP_CONTENT));
        fields.addView(labeled(t("الشهر", "Month"), monthSpin), weightParams(18, ViewGroup.LayoutParams.WRAP_CONTENT));
        fields.addView(labeled(t("السنة", "Year"), yearInput), weightParams(13, ViewGroup.LayoutParams.WRAP_CONTENT));

        convResult = text("", 14, TEAL, true);
        convResult.setPadding(0, dp(14), 0, 0);
        convResult.setGravity(Gravity.CENTER);

        card.addView(title);
        card.addView(tabs);
        card.addView(fields);
        card.addView(convResult);
        return card;
    }

    private View occasionsCard() {
        LinearLayout card = card();
        TextView title = text(t("المواسم الجاية", "Upcoming occasions"), 18, INK, true);
        title.setPadding(0, 0, 0, dp(2));
        card.addView(title);

        String code = Settings.country(this);
        String country = CountryOccasions.arabName(code, ar);
        if (country.length() == 0) country = LocationHelper.countryName(code, ar);
        String subtitle = country.length() == 0
                ? t("ديني، اختار بلدك من الإعدادات عشان تشوف مناسباته",
                    "Religious " + Phrases.sep(false) + " pick your country in settings to see its occasions")
                : country + Phrases.mid(ar) + t("ديني ووطني", "religious and national");
        TextView sub = text(subtitle, 11, INK3, false);
        sub.setPadding(0, 0, 0, dp(8));
        card.addView(sub);

        List<Occasions.Event> events = Occasions.upcoming(todayReal, adjust, code, 6);
        for (int i = 0; i < events.size(); i++) {
            Occasions.Event e = events.get(i);
            int realDay = e.dayNumber;
            int[] g = HijriCal.dayNumberToGreg(realDay);
            int days = e.dayNumber - todayReal;

            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(0, dp(9), 0, dp(9));

            LinearLayout names = new LinearLayout(this);
            names.setOrientation(LinearLayout.VERTICAL);
            names.addView(text(e.name(ar), 14, INK, false));
            String tag = e.isCountry()
                    ? (e.isCountryReligious() ? t("ديني", "religious") : t("وطني", "national"))
                    : (e.isReligious() ? t("ديني", "religious") : t("ميلادي", "Gregorian"));
            // A religious occasion shows both dates on its row: the Hijri one it is anchored to,
            // then the Gregorian day it falls on. His own occasions stay Gregorian-only and the
            // national ones are Gregorian already.
            String when = DisplayDate.showsHijri(e)
                    ? HijriCal.formatHijri(HijriCal.fromDayNumber(realDay + adjust), ar)
                            + Phrases.mid(ar) + HijriCal.formatGreg(g, ar)
                    : DisplayDate.one(e, realDay, adjust, ar);
            TextView d = text(HijriCal.weekdayName(realDay, ar) + " " + when + Phrases.mid(ar) + tag,
                    11, INK3, false);
            d.setPadding(0, dp(2), 0, 0);
            names.addView(d);
            if (e.kind == Occasions.QADR) {
                TextView note = text(t("الليلة المرجّحة، مش تاريخ ثابت", "The commonly observed night, not a fixed date"), 10, INK3, false);
                note.setPadding(0, dp(2), 0, 0);
                names.addView(note);
            }

            String left = days == 0 ? t("النهارده", "Today")
                    : (days == 1 ? t("باقي يوم", "1 day away") : t("باقي " + Numerals.apply((int) days) + " يوم", days + " days away"));
            TextView count = text(left, 12, TEAL, true);
            count.setGravity(Gravity.END);

            // a built-in occasion shares the same card as his own: same layout, same sheet, and
            // the religious ones open on the Hijri date
            ImageView share = glyph(R.drawable.ic_share, 16, TEAL_TEXT);
            share.setPadding(dp(8), dp(2), dp(2), dp(2));
            share.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    showShareSheet(null, e, e.dayNumber, DisplayDate.showsHijri(e));
                }
            });

            row.addView(names, weightParams(1, ViewGroup.LayoutParams.WRAP_CONTENT));
            row.addView(count);
            row.addView(share);
            card.addView(row);
            if (i < events.size() - 1) card.addView(rule());
        }
        return card;
    }

    private View footer() {
        TextView t = text(t("التواريخ محسوبة على تقويم أم القرى، وممكن تفرق يوم عن رؤية الهلال في بعض البلاد.",
                        "Dates are calculated from the Umm al-Qura calendar. Moon sighting in some countries can differ by a day."),
                11, INK3, false);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(6), dp(18), dp(6), 0);
        return t;
    }

    private void showSettings() {
        try {
            startActivity(new Intent(this, SettingsActivity.class));
        } catch (Throwable error) {
            toast(t("مش قادر أفتح الإعدادات", "Could not open settings"));
        }
    }

    private void toggleEvents() {
        if (Settings.showEvents(this)) {
            Settings.setShowEvents(this, false);
            recreate();
            return;
        }
        if (HijriCalendarSync.hasRead(this)) {
            Settings.setShowEvents(this, true);
            recreate();
            return;
        }
        if (Build.VERSION.SDK_INT >= 23) {
            requestPermissions(new String[]{Manifest.permission.READ_CALENDAR}, REQ_CAL_READ);
        } else {
            Settings.setShowEvents(this, true);
            recreate();
        }
    }

    private void askLocation() {
        if (LocationHelper.hasPermission(this)) {
            detectCountry(false);
            return;
        }
        if (Build.VERSION.SDK_INT >= 23) {
            requestPermissions(new String[]{Manifest.permission.ACCESS_COARSE_LOCATION}, REQ_LOCATION);
        } else {
            detectCountry(false);
        }
    }

    private void detectCountry(boolean quiet) {
        try {
            Location location = LocationHelper.lastKnown(this);
            if (location == null) {
                if (!quiet) {
                    Toast.makeText(this, t("مش لاقي موقع محفوظ. افتح الخرائط مرة، وبعدين جرّب تاني.",
                            "No saved location yet. Open Maps once, then try again."), Toast.LENGTH_LONG).show();
                }
                return;
            }
            String code = LocationHelper.countryCode(location.getLatitude(), location.getLongitude());
            if (code.length() == 0) return;
            Settings.setCountry(this, code);
            if (!quiet) {
                Toast.makeText(this, t("بلدك: ", "Country: ") + LocationHelper.countryName(code, ar),
                        Toast.LENGTH_LONG).show();
                recreate();
            }
        } catch (Throwable error) {
            if (!quiet) {
                Toast.makeText(this, t("تعذر قراءة الموقع", "Could not read the location"),
                        Toast.LENGTH_LONG).show();
            }
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ_OCCASIONS) {
            boolean granted = grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED;
            if (granted) {
                if (Settings.calendarWrite(this)) syncOccasions(false);
            } else {
                Toast.makeText(this, t("تمام، مناسباتك محفوظة على التليفون وهتفضل موجودة، بس مش هتتزامن مع حساب جوجل.",
                        "Fine, your occasions stay saved on this phone, they just will not sync with your Google account."),
                        Toast.LENGTH_LONG).show();
            }
            recreate();
            return;
        }
        if (requestCode == REQ_CAL_READ) {
            boolean granted = grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED;
            Settings.setShowEvents(this, granted);
            if (!granted) {
                Toast.makeText(this, t("تمام، التطبيق شغال عادي من غير ما يعرض مواعيدك.",
                        "Fine, the app works normally without showing your events."), Toast.LENGTH_LONG).show();
            }
            recreate();
            return;
        }
        if (requestCode == REQ_NOTIFY) {
            boolean allowed = grantResults.length > 0
                    && grantResults[0] == PackageManager.PERMISSION_GRANTED;
            Toast.makeText(this, allowed
                            ? t("تمام، التنبيه هيوصلك في معاده.", "Done, the reminder will reach you on its day.")
                            : t("من غير إذن الإشعارات مفيش تنبيه. تقدر تفتحه من إعدادات التليفون في أي وقت.",
                                    "Without the notification permission there is no reminder. You can turn it on in the phone's settings any time."),
                    Toast.LENGTH_LONG).show();
            recreate();
            return;
        }
        if (requestCode != REQ_LOCATION) return;
        if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            detectCountry(false);
        } else {
            Toast.makeText(this, t("تمام، هنشتغل على تقويم أم القرى، وتقدر تعدّل الفرق من -1 لـ +1 بنفسك.",
                    "Fine, the app will follow the Umm al-Qura calendar. You can still adjust by -1 or +1 yourself."),
                    Toast.LENGTH_LONG).show();
        }
    }

    private void applySettings() {
        WidgetSupport.refresh(this);
        recreate();
    }

    private TextView choiceButton(String label, boolean selected, View.OnClickListener click) {
        TextView t = text(label, 13, selected ? onTealText() : INK, selected);
        t.setGravity(Gravity.CENTER);
        t.setBackground(round(selected ? TEAL : FIELD, 10, 0, 0));
        t.setPadding(dp(4), dp(10), dp(4), dp(10));
        t.setOnClickListener(click);
        return t;
    }

    /** Previous and next move one day in day view, one month everywhere else. */
    private void navStep(int delta) {
        if (viewMode != 2) {
            step(delta);
            return;
        }
        int target = selectedReal + delta;
        int[] g = HijriCal.dayNumberToGreg(target);
        if (g == null || HijriCal.fromDayNumber(target + adjust) == null) return;
        selectedReal = target;
        viewYear = g[0];
        viewMonth = g[1];
        renderMonth();
    }

    private void step(int delta) {
        int m = viewMonth + delta;
        int y = viewYear;
        if (m < 1) { m = 12; y--; }
        if (m > 12) { m = 1; y++; }
        // the table has a first and a last day, so a month outside it has nothing to show
        if (HijriCal.fromDayNumber(HijriCal.gregToDayNumber(y, m, 1)) == null) return;
        viewYear = y;
        viewMonth = m;
        renderMonth();
    }

    private void goToday() {
        int[] h = HijriCal.fromDayNumber(todayReal + adjust);
        if (h == null) return;
        int[] g = HijriCal.dayNumberToGreg(todayReal);
        viewYear = g[0];
        viewMonth = g[1];
        selectedReal = todayReal;
        renderMonth();
    }

    private void renderMonth() {
        try {
        loadEvents();
        int monthStartReal = HijriCal.gregToDayNumber(viewYear, viewMonth, 1);
        int length = HijriCal.gregMonthLength(viewYear, viewMonth);
        // the blank cells before the first of the month depend on where his week starts
        int offset = Week.offset(HijriCal.weekday(monthStartReal), Settings.firstDay(this));

        // Gregorian leads now: the month he is looking at is the Gregorian one, and the Hijri
        // months it runs through are the line under it, because a Gregorian month can straddle two.
        monthTitle.setText(Numerals.apply(HijriCal.gregMonthName(viewMonth, ar) + " " + viewYear));
        if (monthSub != null) monthSub.setText(hijriSpan(monthStartReal, length));

        if (weekHeader != null) {
            weekHeader.setVisibility(viewMode == 0 ? View.VISIBLE : View.GONE);
        }
        if (viewMode != 0) {
            renderList();
            return;
        }
        personalDays.clear();
        for (PersonalEntries.Entry mine : PersonalStore.all(this)) {
            PersonalEntries.collectInRange(mine, monthStartReal, monthStartReal + length, adjust, personalDays);
        }

        gridBox.removeAllViews();
        int index = 0;
        for (int row = 0; row < 6; row++) {
            LinearLayout line = new LinearLayout(this);
            line.setOrientation(LinearLayout.HORIZONTAL);
            for (int col = 0; col < 7; col++) {
                int realDay = monthStartReal + index - offset;
                if (index < offset || index - offset >= length) {
                    line.addView(new View(this), weightParams(1, dp(Layouts.monthCellHeightDp(widthDp))));
                } else {
                    line.addView(cell(realDay),
                            weightParams(1, dp(Layouts.monthCellHeightDp(widthDp))));
                }
                index++;
            }
            gridBox.addView(line);
            if (index - offset >= length) break;
        }

        int[] g = HijriCal.dayNumberToGreg(selectedReal);
        int[] sh = HijriCal.fromDayNumber(selectedReal + adjust);
        if (sh == null || g == null) {
            selectedInfo.setText("");
        } else {
            selectedInfo.setText(HijriCal.weekdayName(selectedReal, ar) + " "
                    + HijriCal.formatGreg(g, ar) + Phrases.mid(ar) + HijriCal.formatHijri(sh, ar));
        }
        } catch (Throwable error) {
            if (monthTitle != null) monthTitle.setText("تعذر عرض الشهر");
            if (selectedInfo != null) selectedInfo.setText(String.valueOf(error.getMessage()));
        }
    }

    /** The Hijri month, or the two it runs through when a Gregorian month straddles a new one. */
    private String hijriSpan(int monthStartReal, int length) {
        int[] first = HijriCal.fromDayNumber(monthStartReal + adjust);
        int[] last = HijriCal.fromDayNumber(monthStartReal + length - 1 + adjust);
        if (first == null) return "";
        String suffix = ar ? " هـ" : " AH";
        if (last == null || last[1] == first[1]) {
            return Numerals.apply(HijriCal.hijriMonthName(first[1], ar) + " " + first[0] + suffix);
        }
        // Arabic joins two month names with و on the word itself, English with a slash
        return Numerals.apply(HijriCal.hijriMonthName(first[1], ar) + (ar ? " و" : " / ")
                + HijriCal.hijriMonthName(last[1], ar) + " " + first[0] + suffix);
    }

    private View cell(final int realDay) {
        LinearLayout cell = new LinearLayout(this);
        cell.setOrientation(LinearLayout.VERTICAL);
        cell.setGravity(Gravity.CENTER);
        boolean isToday = realDay == todayReal;
        boolean isSelected = realDay == selectedReal;
        int[] g = HijriCal.dayNumberToGreg(realDay);
        int[] h = HijriCal.fromDayNumber(realDay + adjust);
        // Gregorian is the number in the cell now, and the Hijri day is the small line under it.
        // The numeral sits alone inside the circle; the small line lives outside the circle, so the
        // digit never runs into the circle's edge. Both stay centred on the same axis, so today,
        // the selected day and every other day line up with each other.
        // The numeral and the circle are one view. A TextView that draws its own oval centres
        // the digit itself, so there is no inner box that can sit left of centre. Every cell,
        // today or not, gets the same 36dp box, so today's circle never shifts its cell.
        TextView big = text(Numerals.apply(String.valueOf(g == null ? "" : g[2])), isToday ? 16 : 15,
                isToday ? (darkNow ? 0xFF0E1A16 : Color.WHITE) : INK, true);
        big.setGravity(Gravity.CENTER);
        big.setIncludeFontPadding(false);
        big.setSingleLine(true);
        big.setPadding(0, 0, 0, 0);
        if (isToday) {
            big.setBackground(oval(TEAL));
        } else if (isSelected) {
            big.setBackground(ovalLine(TEAL_WASH, TEAL, 1));
        }
        cell.addView(big, new LinearLayout.LayoutParams(dp(36), dp(36)));

        String hijriLabel = h == null ? "" : Numerals.apply(String.valueOf(h[2]));
        if (daysWithEvents.contains(realDay)) hijriLabel = hijriLabel + " " + Phrases.sep(ar);
        TextView small = text(hijriLabel, 10, INK3, false);
        small.setGravity(Gravity.CENTER);
        small.setIncludeFontPadding(false);
        if (isToday) {
            // Today reads in both calendars: the Gregorian number is in the teal circle, and the
            // Hijri number under it sits on a warm sand wash that belongs to the same palette
            // instead of competing with the teal. Both are measured against their own fill.
            small.setTextColor(darkNow ? Palette.HIJRI_TODAY_TEXT_DARK : Palette.HIJRI_TODAY_TEXT_LIGHT);
            small.setBackground(round(darkNow ? Palette.HIJRI_TODAY_WASH_DARK
                    : Palette.HIJRI_TODAY_WASH_LIGHT, 5, 0, 0));
            small.setPadding(dp(4), 0, dp(4), 0);
        }
        // His own occasion used to be a bullet appended to the number, and in Arabic that bullet
        // lands to the left of the digit, where it reads as an Arabic zero: «٠1». It is a drawn
        // dot in the app's own colour now, beside the number instead of inside it.
        LinearLayout smallRow = new LinearLayout(this);
        smallRow.setOrientation(LinearLayout.HORIZONTAL);
        smallRow.setGravity(Gravity.CENTER);
        smallRow.addView(small);
        if (personalDays.contains(realDay)) {
            View dot = new View(this);
            dot.setBackground(oval(TEAL));
            LinearLayout.LayoutParams dotParams = new LinearLayout.LayoutParams(dp(4), dp(4));
            dotParams.leftMargin = dp(4);
            smallRow.addView(dot, dotParams);
        }
        LinearLayout.LayoutParams smallParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(14));
        smallParams.topMargin = dp(2);
        cell.addView(smallRow, smallParams);
        cell.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                selectedReal = realDay;
                renderMonth();
            }
        });
        return cell;
    }


    private View personalCard() {
        LinearLayout card = card();
        TextView title = text(t("مناسباتي", "My occasions"), 18, INK, true);
        title.setPadding(0, 0, 0, dp(10));
        card.addView(title);

        final PersonalEntries.Entry undoable = Undo.peek();
        if (undoable != null) {
            LinearLayout undoRow = new LinearLayout(this);
            undoRow.setOrientation(LinearLayout.HORIZONTAL);
            undoRow.setGravity(Gravity.CENTER_VERTICAL);
            undoRow.setPadding(dp(10), dp(8), dp(10), dp(8));
            undoRow.setBackground(round(TEAL_WASH, 10, 0, 0));
            undoRow.addView(text(t("اتشالت «" + undoable.name + "»", "Deleted " + undoable.name), 12, INK, false),
                    weightParams(1, ViewGroup.LayoutParams.WRAP_CONTENT));
            TextView undo = text(t("تراجع", "Undo"), 13, TEAL, true);
            undo.setPadding(dp(10), dp(4), dp(10), dp(4));
            undo.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) { undoDelete(); }
            });
            undoRow.addView(undo);
            card.addView(undoRow);
            card.addView(rule());
        }

        List<PersonalEntries.Entry> mine = PersonalEntries.upcoming(PersonalStore.all(this), todayReal, adjust);
        if (mine.isEmpty()) {
            card.addView(text(t("لسه مفيش حاجة محفوظة. اضغط \"أضف مناسبة\" وابدأ.",
                            "Nothing saved yet. Tap Add and start."), 12, INK3, false));
        } else {
            int limit = Math.min(mine.size(), 8);
            // The occasion that was just saved has to be on the page even when it sorts past the
            // eight this card shows, or the rebuild would hide the very thing he saved.
            int anchorIndex = -1;
            if (pendingAnchorId != null) {
                for (int i = 0; i < mine.size(); i++) {
                    if (pendingAnchorId.equals(mine.get(i).id)) {
                        anchorIndex = i;
                        break;
                    }
                }
                if (anchorIndex >= limit) limit = anchorIndex + 1;
            }
            for (int i = 0; i < limit; i++) {
                final PersonalEntries.Entry entry = mine.get(i);
                int real = PersonalEntries.nextOccurrence(entry, todayReal, adjust);
                LinearLayout row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setPadding(0, dp(9), 0, dp(9));

                LinearLayout names = new LinearLayout(this);
                names.setOrientation(LinearLayout.VERTICAL);
                TextView nameView = text(entry.name, 14, INK, false);
                nameView.setOnClickListener(new View.OnClickListener() {
                    public void onClick(View v) { showOccasionForm(entry); }
                });
                names.addView(nameView);
                String when;
                String left;
                if (real < 0) {
                    when = t("التاريخ مش صحيح", "Date is not valid");
                    left = "";
                } else {
                    int[] h = HijriCal.fromDayNumber(real + adjust);
                    int[] g = HijriCal.dayNumberToGreg(real);
                    // one date on the row: his own occasions show Gregorian, the built-in
                    // religious ones show Hijri, and both dates live in the day view and the card
                    when = HijriCal.weekdayName(real, ar) + " "
                            + DisplayDate.one(entry, real, adjust, ar);
                    int days = real - todayReal;
                    left = days == 0 ? t("النهارده", "Today")
                            : (days == 1 ? t("باقي يوم", "1 day away")
                            : (days > 1 ? t("باقي " + Numerals.apply((int) days) + " يوم", days + " days away")
                            : t("فات", "passed")));
                }
                TextView d = text(when, 11, INK3, false);
                d.setPadding(0, dp(2), 0, 0);
                names.addView(d);
                int lead = Settings.occasionLead(this, entry.id);
                String bellText;
                int bellTone = TEAL_TEXT;
                if (lead == Reminders.NO_REMINDER) {
                    bellText = t("بدون تنبيه", "No reminder");
                    bellTone = INK3;
                } else if (!Settings.remindersOn(this)) {
                    bellText = t("بدون تنبيه، التنبيهات مقفولة من الإعدادات",
                            "No reminder, reminders are off in settings");
                    bellTone = INK3;
                } else if (!notificationsAllowed()) {
                    bellText = t("بدون تنبيه، الإشعارات مقفولة للتطبيق",
                            "No reminder, notifications are off for this app");
                    bellTone = INK3;
                } else {
                    bellText = t("تنبيه: ", "Reminder: ") + leadLabel(lead);
                }
                TextView bell = text(bellText, 11, bellTone, false);
                bell.setPadding(0, dp(2), 0, 0);
                bell.setOnClickListener(new View.OnClickListener() {
                    public void onClick(View v) { showLeadPicker(entry.id); }
                });
                names.addView(bell);

                TextView count = text(left, 12, TEAL, true);
                count.setGravity(Gravity.END);
                count.setPadding(0, 0, dp(10), 0);

                ImageView remove = glyph(R.drawable.ic_x, 16, INK3);
                remove.setPadding(dp(6), 0, dp(6), 0);
                remove.setOnClickListener(new View.OnClickListener() {
                    public void onClick(View v) {
                        confirmDeleteOccasion(entry);
                    }
                });

                ImageView share = glyph(R.drawable.ic_share, 16, TEAL_TEXT);
                share.setPadding(dp(8), dp(2), dp(2), dp(2));
                share.setOnClickListener(new View.OnClickListener() {
                    public void onClick(View v) {
                        showShareSheet(entry, null, PersonalEntries.nextOccurrence(entry, todayReal, adjust),
                                DisplayDate.showsHijri(entry));
                    }
                });

                row.addView(names, weightParams(1, ViewGroup.LayoutParams.WRAP_CONTENT));
                row.addView(count);
                row.addView(share);
                row.addView(remove);
                if (anchorIndex == i) anchorRow = row;
                card.addView(row);
                if (i < limit - 1) card.addView(rule());
            }
        }

        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        actions.setPadding(0, dp(12), 0, dp(4));
        actions.addView(choiceButton(t("أضف مناسبة", "Add"), true, new View.OnClickListener() {
            public void onClick(View v) { showOccasionForm(null); }
        }), navParams());
        actions.addView(choiceButton(t("تصدير", "Export"), false, new View.OnClickListener() {
            public void onClick(View v) { exportData(); }
        }), navParams());
        actions.addView(choiceButton(t("استيراد", "Import"), false, new View.OnClickListener() {
            public void onClick(View v) { importData(); }
        }), navParams());
        card.addView(actions);
        card.addView(syncStatusBox());
        return card;
    }

    /**
     * The truth about the calendar copy: which account it is on, whether Google's sync is
     * actually switched on for that account, and when it last worked. Nothing here claims a
     * sync the app cannot see.
     */
    /**
     * The account backup, in one line: when it last succeeded, or why the last attempt failed,
     * or that it is not set up at all. Never a sentence it cannot back with a time or a reason.
     */
    private View cloudLine() {
        String text;
        int tone = INK3;
        int state = CloudSync.state(this);
        if (state == CloudSync.NOT_SET_UP) {
            text = t("النسخة على حساب جوجل: مش متظبطة في النسخة دي.",
                    "Backup to your account: not set up in this build.");
        } else if (!CloudAuth.signedIn(this)) {
            text = t("النسخة على حساب جوجل: مفيش حساب متوصل. تقدر توصله من الإعدادات.",
                    "Backup to your account: no account connected. You can connect one in settings.");
        } else if (state == CloudSync.NEEDS_SIGN_IN) {
            text = t("النسخة على حساب جوجل وقفت: محتاجة تسجيل دخول تاني. اضغط هنا.",
                    "The backup to your account stopped: it needs signing in again. Tap here.");
            tone = RED;
        } else if (state == CloudSync.FAILED) {
            text = t("النسخة على الحساب فشلت: " + CloudSync.reason(this),
                    "Backup to the account failed: " + CloudSync.reason(this));
            tone = RED;
        } else if (state == CloudSync.OK) {
            text = t("النسخة على الحساب: " + since(CloudSync.lastAt(this))
                            + Phrases.mid(ar) + CloudAuth.account(this),
                    "Backup to the account: " + since(CloudSync.lastAt(this))
                            + Phrases.mid(ar) + CloudAuth.account(this));
        } else {
            text = t("النسخة على حساب جوجل: لسه ما اتكتبتش.",
                    "Backup to your account: not written yet.");
        }
        TextView line = text(text, 11, tone, false);
        line.setPadding(0, dp(2), 0, 0);
        if (state == CloudSync.NEEDS_SIGN_IN || (CloudConfig.configured() && !CloudAuth.signedIn(this))) {
            line.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    if (!CloudSync.signIn(MainActivity.this)) {
                        toast(t("مش قادر أفتح صفحة تسجيل الدخول", "Could not open the sign-in page"));
                    }
                }
            });
        }
        return line;
    }

    /** Takes the browser's answer to the sign-in, if that is what opened this screen. */
    private void handleCloudRedirect() {
        try {
            android.net.Uri data = getIntent() == null ? null : getIntent().getData();
            if (data == null || data.getScheme() == null) return;
            if (!CloudConfig.configured() || !data.getScheme().equalsIgnoreCase(CloudConfig.scheme())) return;
            getIntent().setData(null);
            final android.net.Uri answer = data;
            Work.submit("cloud-auth", new Work.Job() {
                public void run() {
                    CloudAuth.finish(MainActivity.this, answer);
                }
            }, new Work.Job() {
                public void run() {
                    CloudSync.writeSoon(MainActivity.this);
                    recreate();
                }
            });
        } catch (Throwable error) {
            Diag.record(this, "taking the sign-in answer", error);
        }
    }

    /**
     * After an install, with nothing on the phone and an account already connected, the copy on
     * the account is offered once. It is never applied on its own: a restore that happens by
     * itself is a restore the user cannot see coming.
     */
    private void maybeOfferRestore() {
        if (!CloudSync.ready(this) || !CloudSync.storeIsEmpty(this)) return;
        if (!Settings.countryAsked(this)) return;
        if (restoreOffered) return;
        // "Later" has to mean later. The offer stays quiet until something has actually changed
        // on the account since he dismissed it, or until a month has passed and the copy may have
        // changed without this phone knowing.
        long dismissed = Settings.restoreDismissedAt(this);
        if (dismissed > 0) {
            boolean newerCopy = CloudSync.lastAt(this) > dismissed;
            boolean monthPassed = System.currentTimeMillis() - dismissed > 30L * 24L * 3600000L;
            if (!newerCopy && !monthPassed) return;
        }
        restoreOffered = true;
        dialogBuilder()
                .setTitle(t("في نسخة على حسابك", "There is a copy on your account"))
                .setMessage(t("مفيش مناسبات على التليفون، وفيه نسخة محفوظة على حساب " + CloudAuth.account(this)
                                + ". تحب أرجّعها؟",
                        "There are no occasions on this phone, and there is a copy saved on "
                                + CloudAuth.account(this) + ". Restore it?"))
                .setPositiveButton(t("رجّعها", "Restore"), new android.content.DialogInterface.OnClickListener() {
                    public void onClick(android.content.DialogInterface d, int which) {
                        runRestore();
                    }
                })
                .setNegativeButton(t("بعدين", "Later"), new android.content.DialogInterface.OnClickListener() {
                    public void onClick(android.content.DialogInterface d, int which) {
                        Settings.setRestoreDismissedAt(MainActivity.this, System.currentTimeMillis());
                    }
                })
                .show();
    }

    /** Restores in the background and says what changed. */
    private void runRestore() {
        final CloudSync.Restored[] holder = new CloudSync.Restored[1];
        Work.submit("cloud-restore", new Work.Job() {
            public void run() {
                holder[0] = CloudSync.restore(MainActivity.this);
            }
        }, new Work.Job() {
            public void run() {
                CloudSync.Restored done = holder[0];
                if (done != null && done.empty) {
                    toast(t("النسخة اللي على حسابك فيها صفر مناسبات، فمفيش حاجة ترجع. مش هسألك تاني.",
                            "The copy on your account holds no occasions, so there was nothing to bring back. It will not ask again."));
                    recreate();
                    return;
                }
                if (done == null || !done.ok) {
                    toast(done == null ? t("الاستعادة فشلت", "The restore failed")
                            : t("الاستعادة فشلت: " + done.failure, "The restore failed: " + done.failure));
                    recreate();
                    return;
                }
                // A restore that brought nothing back still counts as answered: the store may be
                // empty because the account is empty, and asking again on the next launch would
                // be the same question with the same answer.
                Settings.setRestoreDismissedAt(MainActivity.this, System.currentTimeMillis());
                toast(t("اترجّعت " + Numerals.apply(done.added) + " مناسبة، واتحدّثت "
                                + Numerals.apply(done.updated),
                        "Restored " + done.added + " occasions, updated " + done.updated));
                recreate();
            }
        });
    }

    /**
     * What the app actually knows about the calendar its occasions live in, in words that match.
     *
     * The Google sentence is printed only when a read-back proved the calendar sits on the
     * account and is syncing. Anything less says the calendar is on the phone, because that is
     * the most the app can see, and the backup line says where the real copy is.
     */
    private View syncStatusBox() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(0, dp(4), 0, dp(2));

        if (!Settings.calendarWrite(this)) {
            // Writing to a calendar is off, so there is nothing to report about one. No red line,
            // no permission nag, no failure for something he never asked for: just where his
            // occasions actually are.
            // Say only where the copies actually are: a sentence that lists a copy which has
            // never been written is the same lie as a reminder that cannot fire.
            String kept = t("مناسباتك محفوظة في التطبيق", "Your occasions are kept in the app");
            if (Settings.backupAt(this) > 0) kept = kept + t("، وفي ملف نسخة", ", in the file copy");
            if (CloudSync.ready(this) && CloudSync.state(this) == CloudSync.OK) {
                kept = kept + t("، وعلى حسابك", ", and on your account");
            }
            kept = kept + t(". مفيش حاجة بتتكتب في تقويم التليفون.",
                    ". Nothing is written to your phone's calendar.");
            box.addView(text(kept, 11, INK3, false));
            long copyAt = Settings.backupAt(this);
            box.addView(text(t("نسخة الملف: " + (copyAt > 0 ? since(copyAt) : "لسه ما اتكتبتش"),
                            "File copy: " + (copyAt > 0 ? since(copyAt) : "not written yet")),
                    11, INK3, false));
            box.addView(cloudLine());
            return box;
        }

        SyncStatus.Snapshot status = SyncStatus.get();
        if (status == null) {
            box.addView(text(t("بتأكد من التقويم…", "Checking the calendar…"), 11, INK3, false));
            return box;
        }

        String head;
        String detail = "";
        String action = null;
        int tone = INK3;

        if (!status.hasWrite) {
            head = t("مناسباتك محفوظة على التليفون. محتاج إذن التقويم عشان تظهر في تقويم التليفون",
                    "Your occasions are saved on the phone. Calendar permission is needed to show them in the phone's calendar");
            action = t("إذن التقويم", "Allow calendar");
        } else if (SyncTruth.failed(status.truth)) {
            head = t("مش قادر أكتب في تقويم التليفون", "Could not write to the phone's calendar");
            detail = status.reason;
            action = t("جرّب تاني", "Try again");
            tone = RED;
        } else if (SyncTruth.claimsGoogle(status.truth)) {
            head = t("مناسباتي على حساب جوجل", "My occasions on your Google account");
            detail = (status.account == null ? "" : status.account) + "\n" + ago(status.lastSyncAt);
        } else if (status.truth == SyncTruth.ON_PHONE) {
            head = t("مناسباتي في تقويم على التليفون", "My occasions in a calendar on the phone");
            detail = t("التقويم ده مش على حساب جوجل، وجوجل مش بيسمح لتطبيق عادي يعمل تقويم على حسابك، فمش هيطلع لجوجل. النسخة الاحتياطية بتتكتب في ملف.",
                    "That calendar is not on your Google account, and Google does not let an ordinary app create one there, so it will not reach Google. Your backup is written to a file.");
            detail = detail + "\n" + ago(status.lastSyncAt);
            action = t("زامن", "Sync");
        } else {
            head = t("مناسباتي لسه ما اتزامنتش مع تقويم التليفون",
                    "My occasions have not been written to the phone's calendar yet");
            action = t("زامن", "Sync");
        }

        TextView main = text(head, 11, tone, false);
        box.addView(main);
        if (detail.length() > 0) {
            TextView sub = text(detail, 11, tone == RED ? RED : INK3, false);
            sub.setPadding(0, dp(2), 0, 0);
            box.addView(sub);
        }

        long backupAt = Settings.backupAt(this);
        box.addView(text(t("نسخة الملف: " + (backupAt > 0 ? since(backupAt) : "لسه ما اتكتبتش"),
                        "File copy: " + (backupAt > 0 ? since(backupAt) : "not written yet")),
                11, INK3, false));
        box.addView(cloudLine());

        final String label = action;
        if (label != null) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(0, dp(8), 0, dp(2));
            TextView button = choiceButton(label, false, new View.OnClickListener() {
                public void onClick(View v) {
                    if (!HijriCalendarSync.hasWrite(MainActivity.this)) {
                        requestPermissions(new String[]{Manifest.permission.WRITE_CALENDAR}, REQ_OCCASIONS);
                    } else {
                        syncOccasions(true);
                    }
                }
            });
            row.addView(button, navParams());
            box.addView(row);
        }
        return box;
    }

    /** How long ago the last successful sync was, in the user's own words. */
    private String ago(long millis) {
        return Phrases.ago(millis, ar);
    }

    /** How long ago, with no subject: the label on the line already says which copy it is. */
    private String since(long millis) {
        return Phrases.duration(millis, ar);
    }

    /**
     * The account picker. The account that owns the phone's primary calendar is offered first
     * and marked as the suggestion, but nothing is applied until the user taps one.
     */
    private void showAccountPicker() {
        SyncStatus.Snapshot snapshot = SyncStatus.get();
        final List<AccountChoice.Candidate> candidates = snapshot == null
                ? new ArrayList<AccountChoice.Candidate>() : snapshot.candidates;
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(dp(4), dp(4), dp(4), dp(4));
        list.setBackgroundColor(CARD);

        TextView intro = text(t("الحساب ده بيستخدمه التطبيق لو حاول يكتب التواريخ الهجرية في تقويم جوجل. مناسباتك نفسها متخزنة على التليفون وفي ملف نسخة احتياطية، مش على الحساب. مش بنسجل دخول ولا بناخد منك باسورد.",
                        "This account is what the app would use to write the Hijri dates into Google Calendar. Your occasions themselves live on the phone and in a backup file, not on the account. There is no sign-in and no password."),
                11, INK3, false);
        intro.setPadding(dp(12), dp(8), dp(12), dp(10));
        list.addView(intro);
        list.addView(rule());

        String current = Settings.account(this);
        int suggested = AccountChoice.preferredIndex(candidates);
        List<Integer> order = new ArrayList<Integer>();
        if (suggested >= 0) order.add(Integer.valueOf(suggested));
        for (int i = 0; i < candidates.size(); i++) {
            if (i != suggested) order.add(Integer.valueOf(i));
        }
        for (int k = 0; k < order.size(); k++) {
            final AccountChoice.Candidate candidate = candidates.get(order.get(k).intValue());
            boolean on = candidate.name.equalsIgnoreCase(current);
            boolean isSuggestion = order.get(k).intValue() == suggested;

            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(12), dp(11), dp(12), dp(11));

            LinearLayout names = new LinearLayout(this);
            names.setOrientation(LinearLayout.VERTICAL);
            names.addView(text(candidate.name, 14, on ? TEAL_TEXT : INK, on));
            if (isSuggestion) {
                names.addView(text(t("الحساب الأساسي على التليفون", "the phone's primary account"), 11, INK3, false));
            }
            row.addView(names, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            if (on) row.addView(glyph(R.drawable.ic_check, 16, TEAL_TEXT));
            row.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    Settings.setAccount(MainActivity.this, candidate.name);
                    Settings.setAccountAsked(MainActivity.this, true);
                    if (accountDialog != null) accountDialog.dismiss();
                    recreate();
                }
            });
            list.addView(row);
            if (k < order.size() - 1) list.addView(rule());
        }

        ScrollView scroll = new ScrollView(this);
        scroll.addView(list);

        accountDialog = dialogBuilder()
                .setTitle(t("حساب جوجل", "Google account"))
                .setView(scroll)
                .setNegativeButton(t("إلغاء", "Cancel"), null)
                .create();
        accountDialog.show();
    }

    /** A reminder notification opens the day it was about. A junk value is ignored. */
    private void applyDayExtra() {
        try {
            int day = getIntent() == null ? 0 : getIntent().getIntExtra("day", 0);
            if (day <= 0) return;
            int[] h = HijriCal.fromDayNumber(day + adjust);
            if (h == null) return;
            int[] g = HijriCal.dayNumberToGreg(day);
            if (g == null) return;
            selectedReal = day;
            viewYear = g[0];
            viewMonth = g[1];
        } catch (Throwable error) {
            Diag.record(this, "opening the day a reminder pointed at", error);
        }
    }

    /** "as set", "same day", "1 day", "3 days", "1 week". */
    private String leadLabel(int lead) {
        if (lead == Reminders.NO_REMINDER) return t("بدون تنبيه", "no reminder");
        if (lead < 0) return t("زي الإعدادات", "as set");
        if (lead == 0) return t("نفس اليوم", "same day");
        if (lead == 1) return t("يوم", "1 day");
        if (lead == 3) return t(Numerals.apply("3") + " أيام", "3 days");
        return t("أسبوع", "1 week");
    }

    /** One occasion's reminder lead, tappable in its row. */
    private void showLeadPicker(final String id) {
        final int current = Settings.occasionLead(this, id);
        final String[] labels = {t("بدون تنبيه", "No reminder"), t("زي الإعدادات", "As set in settings"),
                t("نفس اليوم", "Same day"), t("يوم", "1 day"), t(Numerals.apply("3") + " أيام", "3 days"), t("أسبوع", "1 week")};
        final int[] values = {Reminders.NO_REMINDER, -1, 0, 1, 3, 7};
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(dp(4), dp(4), dp(4), dp(4));
        list.setBackgroundColor(CARD);
        for (int i = 0; i < labels.length; i++) {
            final int value = values[i];
            boolean on = current == value;
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(14), dp(12), dp(14), dp(12));
            row.addView(text(labels[i], 14, on ? TEAL_TEXT : INK, on),
                    new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            if (on) row.addView(glyph(R.drawable.ic_check, 16, TEAL_TEXT));
            row.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    Settings.setOccasionLead(MainActivity.this, id, value);
                    ReminderScheduler.reschedule(MainActivity.this);
                    recreate();
                }
            });
            list.addView(row);
            if (i < labels.length - 1) list.addView(rule());
        }
        ScrollView scroll = new ScrollView(this);
        scroll.addView(list);
        dialogBuilder()
                .setTitle(t("التنبيه", "Reminder"))
                .setView(scroll)
                .setNegativeButton(t("إلغاء", "Cancel"), null)
                .create()
                .show();
    }

    /**
     * The form for one occasion.
     *
     * The calendar switch above the fields is the one thing that must never disagree with them,
     * so both are painted and filled by the same function: the filled pill, both label colours
     * from the app's own contrast helper, and the three fields together. Switching keeps the date
     * that is already typed by converting it through a real day number, and only falls back to
     * today when the fields do not spell a valid date.
     */
    /**
     * The share sheet: a preview of the card, and the three choices that change it.
     *
     * Shape, colour and which calendar leads. The calendar starts on the one the occasion implies
     * and he can flip it, so the same card serves a wedding anniversary and a religious feast. The
     * picture is drawn on the phone from what is already stored: no account, no calendar
     * permission, no network.
     */
    /**
     * The card's words. A card greets the occasion: the headline is the greeting its kind asks
     * for, and neither the stored name nor anything he typed himself is ever printed on it.
     */
    /**
     * The card as the sheet shows it: the words in the greeting field, and the date choices. An
     * empty field falls back to the occasion's own greeting, so a card is never shared blank.
     */
    private ShareCard.Content typedContent(String typed, String fallback, int cardDay,
                                           boolean hijriLeads, int mode) {
        String words = typed == null ? "" : typed.trim();
        if (words.length() == 0) words = fallback;
        return ShareCard.content(words, cardDay, adjust, ar, hijriLeads, mode);
    }

    /**
     * Remembers the words he shared, and forgets them when they are only the occasion's own
     * greeting again, so a change of language or of the greeting table reaches him next time.
     */
    private void saveGreeting(PersonalEntries.Entry entry, Occasions.Event event, String typed, String fallback) {
        String words = typed == null ? "" : typed.trim();
        boolean custom = words.length() > 0 && !words.equals(fallback);
        if (entry != null) {
            PersonalStore.setGreeting(this, entry.id, custom ? words : "");
        } else if (event != null) {
            Settings.setBuiltInGreeting(this, greetingKey(event), custom ? words : "");
        }
    }

    /** The key a built-in occasion's greeting is remembered under. */
    private String greetingKey(Occasions.Event event) {
        if (event == null) return "none";
        // a country's occasion is a different occasion in a different country
        return event.isCountry() ? event.kind + ":" + Settings.country(this) : String.valueOf(event.kind);
    }

    /** The greeting the field starts with, which is the one the occasion asks for. */
    private String startGreeting(PersonalEntries.Entry entry, Occasions.Event event) {
        if (entry != null) return Greetings.own(OccasionKind.resolve(entry.kind, entry.name), ar);
        return Greetings.builtIn(event, countryLabel(), ar);
    }

    /** The country's own name, which is what a national card greets. */
    private String countryLabel() {
        String code = Settings.country(this);
        String name = CountryOccasions.arabName(code, true);
        if (name.length() == 0) name = LocationHelper.countryName(code, true);
        return name;
    }

    private void showShareSheet(final PersonalEntries.Entry entry, final Occasions.Event event,
                                final int realDay, boolean hijriDefault) {
        if (event != null && realDay <= 0) {
            toast(t("التاريخ مش صحيح", "That date is not valid"));
            return;
        }
        final int[] leads = {hijriDefault ? 1 : 0};
        final int[] dates = {2};   // 0 = Gregorian only, 1 = Hijri only, 2 = both
        final int[] shape = {ShareCard.SQUARE};
        final int[] colour = {ShareCard.TEAL};

        final ShareCardView preview = new ShareCardView(this);

        // The day the card is about: his occasion's next occurrence, or the calendar's own day.
        int occurrence = entry != null ? PersonalEntries.nextOccurrence(entry, todayReal, adjust) : realDay;
        final int cardDay = occurrence > 0 ? occurrence : todayReal;
        final String defaultText = startGreeting(entry, event);
        // The words he wrote last time on this same occasion, or the occasion's own greeting when
        // he never changed them. The same occasion comes round again, so the card should too.
        String remembered = entry != null ? entry.greeting : Settings.builtInGreeting(this, greetingKey(event));
        final String startText = remembered.length() > 0 ? remembered : defaultText;

        // The greeting is his to write. It starts as the occasion's greeting, and the card carries
        // whatever he types, capped at forty characters so the headline always fits the card.
        final android.widget.EditText greeting = new android.widget.EditText(this);
        greeting.setSingleLine(true);
        greeting.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        greeting.setTextColor(INK);
        greeting.setBackground(round(FIELD, 10, 0, 0));
        greeting.setPadding(dp(12), dp(8), dp(12), dp(8));
        greeting.setFilters(new android.text.InputFilter[]{
                new android.text.InputFilter.LengthFilter(GREETING_LIMIT)});
        greeting.setText(startText);
        greeting.setSelection(greeting.getText().length());
        final TextView greetingCount = text("", 11, INK3, false);
        greetingCount.setPadding(dp(8), 0, 0, 0);

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(20), dp(14), dp(20), dp(6));
        int previewCap = Layouts.sharePreviewMaxDp(widthDp);
        LinearLayout.LayoutParams previewParams = new LinearLayout.LayoutParams(
                previewCap > 0 ? dp(previewCap) : ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        previewParams.gravity = Gravity.CENTER_HORIZONTAL;

        LinearLayout greetingRow = new LinearLayout(this);
        greetingRow.setOrientation(LinearLayout.HORIZONTAL);
        greetingRow.setGravity(Gravity.CENTER_VERTICAL);
        greetingRow.setPadding(0, 0, 0, dp(10));
        greetingRow.addView(greeting, weightParams(1, ViewGroup.LayoutParams.WRAP_CONTENT));
        greetingRow.addView(greetingCount);
        TextView greetingReset = text(t("استعادة", "Reset"), 11, TEAL_TEXT, true);
        greetingReset.setPadding(dp(10), 0, dp(2), 0);
        greetingReset.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                // back to the greeting the occasion asks for, and the remembered words are dropped
                greeting.setText(defaultText);
                greeting.setSelection(greeting.getText().length());
            }
        });
        greetingRow.addView(greetingReset);
        box.addView(greetingRow);
        box.addView(preview, previewParams);

        final java.util.List<TextView[]> chipRows = new java.util.ArrayList<TextView[]>();
        final View[] leadRow = new View[1];

        final Runnable refresh = new Runnable() {
            public void run() {
                int mode = dates[0] == 0 ? ShareCard.GREGORIAN_ONLY
                        : (dates[0] == 1 ? ShareCard.HIJRI_ONLY : ShareCard.BOTH);
                ShareCard.Content content = typedContent(greeting.getText().toString(), startText,
                        cardDay, leads[0] == 1, mode);
                preview.setLayout(ShareCard.layout(preview, shape[0], colour[0], content, ar));
                leadRow[0].setVisibility(dates[0] == 2 ? View.VISIBLE : View.GONE);
                for (int i = 0; i < chipRows.size(); i++) {
                    TextView[] pair = chipRows.get(i);
                    int chosen = i == 0 ? shape[0] : (i == 1 ? colour[0] : (i == 2 ? dates[0] : leads[0]));
                    for (int j = 0; j < pair.length; j++) {
                        boolean on = j == chosen;
                        android.graphics.drawable.GradientDrawable back =
                                new android.graphics.drawable.GradientDrawable();
                        back.setCornerRadius(dp(14));
                        back.setColor(on ? TEAL_WASH : 0x00000000);
                        if (on) back.setStroke(dp(1), TEAL);
                        pair[j].setBackground(back);
                        pair[j].setTextColor(on ? TEAL_TEXT : INK3);
                    }
                }
            }
        };

        greeting.addTextChangedListener(new android.text.TextWatcher() {
            public void beforeTextChanged(CharSequence text, int start, int count, int after) { }
            public void onTextChanged(CharSequence text, int start, int before, int count) { }
            public void afterTextChanged(android.text.Editable text) {
                greetingCount.setText(Numerals.apply(text.length() + " / " + GREETING_LIMIT));
                refresh.run();
            }
        });
        greetingCount.setText(Numerals.apply(greeting.getText().length() + " / " + GREETING_LIMIT));

        chipRows.add(chipRow(box, t("الشكل", "Shape"),
                new String[]{t("مربع", "Square"), t("عريض", "Wide")},
                new View.OnClickListener[]{click(new int[]{0}, shape, refresh), click(new int[]{1}, shape, refresh)}));
        chipRows.add(chipRow(box, t("اللون", "Colour"),
                new String[]{t("أخضر", "Teal"), t("أبيض", "White")},
                new View.OnClickListener[]{click(new int[]{0}, colour, refresh), click(new int[]{1}, colour, refresh)}));
        chipRows.add(chipRow(box, t("التاريخ", "Dates"),
                new String[]{t("ميلادي", "Gregorian"), t("هجري", "Hijri"), t("الاتنين", "Both")},
                new View.OnClickListener[]{click(new int[]{0}, dates, refresh), click(new int[]{1}, dates, refresh),
                        click(new int[]{2}, dates, refresh)}));
        chipRows.add(chipRow(box, t("الأول في الكارت", "First on the card"),
                new String[]{t("ميلادي", "Gregorian"), t("هجري", "Hijri")},
                new View.OnClickListener[]{click(new int[]{0}, leads, refresh), click(new int[]{1}, leads, refresh)}));
        // the lead choice only means something when both dates are on the card
        leadRow[0] = box.getChildAt(box.getChildCount() - 1);

        final AlertDialog[] holder = new AlertDialog[1];

        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        actions.setPadding(0, dp(12), 0, dp(2));
        actions.addView(choiceButton(t("مشاركة", "Share"), true, new View.OnClickListener() {
            public void onClick(View v) {
                int mode = dates[0] == 0 ? ShareCard.GREGORIAN_ONLY
                        : (dates[0] == 1 ? ShareCard.HIJRI_ONLY : ShareCard.BOTH);
                ShareCard.Content content = typedContent(greeting.getText().toString(), startText,
                        cardDay, leads[0] == 1, mode);
                preview.setLayout(ShareCard.layout(preview, shape[0], colour[0], content, ar));
                // sharing is the moment his words are worth remembering for next time
                saveGreeting(entry, event, greeting.getText().toString(), defaultText);
                android.graphics.Bitmap bitmap = preview.toBitmap();
                if (bitmap == null) {
                    toast(t("مش عارف أجهّز الصورة", "Could not prepare the picture"));
                    return;
                }
                try {
                    java.io.File file = new java.io.File(ShareFiles.folder(MainActivity.this),
                            "hijri-card-" + System.currentTimeMillis() + ".png");
                    java.io.FileOutputStream out = new java.io.FileOutputStream(file);
                    bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, out);
                    out.close();
                    bitmap.recycle();
                    android.net.Uri uri = ShareFiles.uriFor(file);
                    Intent send = new Intent(Intent.ACTION_SEND);
                    send.setType("image/png");
                    send.putExtra(Intent.EXTRA_STREAM, uri);
                    send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    if (holder[0] != null) holder[0].dismiss();
                    startActivity(Intent.createChooser(send, t("شارك المناسبة", "Share the occasion")));
                } catch (Throwable error) {
                    toast(t("مش عارف أجهّز الصورة", "Could not prepare the picture"));
                }
            }
        }), navParams());
        actions.addView(choiceButton(t("إلغاء", "Cancel"), false, new View.OnClickListener() {
            public void onClick(View v) {
                if (holder[0] != null) holder[0].dismiss();
            }
        }), navParams());
        box.addView(actions);

        // The sheet scrolls, because the greeting field brings up the keyboard: a dialog squeezed
        // by the keyboard would otherwise squash its own children instead of scrolling them.
        ScrollView sheet = new ScrollView(this);
        sheet.addView(box);

        AlertDialog dialog = dialogBuilder()
                .setTitle(t("شارك المناسبة", "Share the occasion"))
                .setView(sheet)
                .create();
        holder[0] = dialog;
        dialog.show();
        keepKeyboardDown(dialog, box);
        refresh.run();
    }

    /** One row of the sheet: a label and two choices, side by side. */
    private TextView[] chipRow(LinearLayout box, String label, String[] names, View.OnClickListener[] clicks) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(6), 0, dp(6));

        TextView title = text(label, 12, INK3, false);
        row.addView(title, weightParams(1, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView[] chips = new TextView[names.length];
        for (int i = 0; i < names.length; i++) {
            TextView chip = text(names[i], 13, INK3, false);
            chip.setGravity(Gravity.CENTER);
            chip.setPadding(dp(14), dp(7), dp(14), dp(7));
            chip.setOnClickListener(clicks[i]);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            params.leftMargin = dp(6);
            row.addView(chip, params);
            chips[i] = chip;
        }
        box.addView(row);
        return chips;
    }

    /** A choice that writes its index into one of the sheet's switches and repaints the card. */
    private View.OnClickListener click(final int[] value, final int[] target, final Runnable refresh) {
        return new View.OnClickListener() {
            public void onClick(View v) {
                target[0] = value[0];
                refresh.run();
            }
        };
    }

    private void showOccasionForm(final PersonalEntries.Entry existing) {
        try {
            LinearLayout box = new LinearLayout(this);
            box.setOrientation(LinearLayout.VERTICAL);
            box.setPadding(dp(20), dp(10), dp(20), dp(8));

            final EditText name = styledField(t("اسم المناسبة", "Occasion name"));
            if (existing != null) name.setText(existing.name);
            box.addView(name);

            final TextView nameError = text("", 11, RED, false);
            nameError.setVisibility(View.GONE);
            nameError.setPadding(dp(2), dp(3), 0, 0);
            box.addView(nameError);
            name.addTextChangedListener(new TextWatcher() {
                public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
                public void onTextChanged(CharSequence s, int a, int b, int c) { }
                public void afterTextChanged(Editable s) {
                    if (s.toString().trim().length() > 0) nameError.setVisibility(View.GONE);
                }
            });

            // What kind of occasion this is. It decides the card's headline: a birthday card
            // greets instead of printing "Reham Birthday". "Other" keeps the name as the headline.
            final String[] kind = {existing == null ? OccasionKind.OTHER
                    : OccasionKind.resolve(existing.kind, existing.name)};
            if (kind[0].length() == 0) kind[0] = OccasionKind.OTHER;
            final String[] kindValues = {OccasionKind.BIRTHDAY, OccasionKind.ANNIVERSARY,
                    OccasionKind.GRADUATION, OccasionKind.OTHER};
            final String[] kindNames = {t("عيد ميلاد", "Birthday"), t("ذكرى زواج", "Anniversary"),
                    t("تخرج", "Graduation"), t("أخرى", "Other")};
            final TextView[] kindButtons = new TextView[kindValues.length];
            final Runnable paintKinds = new Runnable() {
                public void run() {
                    for (int i = 0; i < kindButtons.length; i++) {
                        boolean on = kindValues[i].equals(kind[0]);
                        kindButtons[i].setTextColor(on ? onTealText() : INK);
                        kindButtons[i].setTypeface(Fonts.of(MainActivity.this, on,
                                Settings.weight(MainActivity.this), style));
                        kindButtons[i].setBackground(round(on ? TEAL : FIELD, 10, 0, 0));
                    }
                }
            };
            LinearLayout kindRow = new LinearLayout(this);
            kindRow.setOrientation(LinearLayout.HORIZONTAL);
            kindRow.setPadding(0, dp(2), 0, dp(4));
            for (int i = 0; i < kindValues.length; i++) {
                final int at = i;
                TextView chip = text(kindNames[i], 12, INK, false);
                chip.setGravity(Gravity.CENTER);
                chip.setSingleLine(true);
                chip.setEllipsize(android.text.TextUtils.TruncateAt.END);
                chip.setPadding(dp(2), dp(8), dp(2), dp(8));
                chip.setOnClickListener(new View.OnClickListener() {
                    public void onClick(View v) {
                        kind[0] = kindValues[at];
                        paintKinds.run();
                    }
                });
                LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                        0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                params.setMargins(dp(2), 0, dp(2), 0);
                kindRow.addView(chip, params);
                kindButtons[i] = chip;
            }
            box.addView(kindRow);
            paintKinds.run();

            final boolean startsHijri = existing == null || existing.hijri;
            final boolean[] hijriKind = {startsHijri};
            // The day the fields stand for. The switch converts this; it never drops it.
            int storedReal = existing == null ? todayReal
                    : DateFields.toRealDay(existing.hijri, existing.year, existing.month, existing.day, adjust);
            final int[] realDay = {storedReal > 0 ? storedReal : todayReal};

            final Spinner monthSpin = new Spinner(this);
            final EditText dayIn = numberField();
            final EditText yearIn = numberField();
            dayIn.setHint(t("اليوم", "Day"));
            yearIn.setHint(t("السنة", "Year"));
            dayIn.setHintTextColor(INK3);
            yearIn.setHintTextColor(INK3);

            final TextView hTab = choiceButton(t("هجري", "Hijri"), startsHijri, null);
            final TextView gTab = choiceButton(t("ميلادي", "Gregorian"), !startsHijri, null);

            // One function owns the pill and the fields together, so they cannot drift apart.
            final Runnable paint = new Runnable() {
                public void run() {
                    paintKind(hTab, gTab, hijriKind[0]);
                    writeFields(realDay[0], hijriKind[0], monthSpin, dayIn, yearIn);
                }
            };
            // Reads the date that is typed right now, so a switch converts it rather than losing it.
            final Runnable keepTyped = new Runnable() {
                public void run() {
                    int typed = readFields(hijriKind[0], monthSpin, dayIn, yearIn);
                    if (typed > 0) realDay[0] = typed;
                }
            };

            hTab.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    if (hijriKind[0]) return;
                    keepTyped.run();
                    hijriKind[0] = true;
                    paint.run();
                }
            });
            gTab.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    if (!hijriKind[0]) return;
                    keepTyped.run();
                    hijriKind[0] = false;
                    paint.run();
                }
            });

            LinearLayout kinds = new LinearLayout(this);
            kinds.setOrientation(LinearLayout.HORIZONTAL);
            kinds.addView(hTab, navParams());
            kinds.addView(gTab, navParams());
            box.addView(kinds);
            box.addView(spinnerWell(monthSpin));

            LinearLayout dateRow = new LinearLayout(this);
            dateRow.setOrientation(LinearLayout.HORIZONTAL);
            dateRow.setPadding(0, dp(4), 0, 0);
            dateRow.addView(dayIn, weightParams(1, ViewGroup.LayoutParams.WRAP_CONTENT));
            dateRow.addView(yearIn, weightParams(1, ViewGroup.LayoutParams.WRAP_CONTENT));
            box.addView(dateRow);

            final CheckBox repeat = new CheckBox(this);
            repeat.setText(t("تتكرر كل سنة", "Repeats every year"));
            repeat.setTextSize(14);
            repeat.setChecked(existing != null && existing.repeat);
            box.addView(repeat);

            box.addView(text(t("التنبيه قبلها", "Remind me"), 12, INK3, false));
            final Spinner leadSpin = new Spinner(this);
            final String[] leadNames = {t("بدون تنبيه", "No reminder"), t("زي الإعدادات", "As set in settings"),
                    t("نفس اليوم", "Same day"), t("يوم", "1 day"), t(Numerals.apply("3") + " أيام", "3 days"), t("أسبوع", "1 week")};
            final int[] leadValues = {Reminders.NO_REMINDER, -1, 0, 1, 3, 7};
            leadSpin.setAdapter(styledAdapter(leadNames));
            int storedLead = existing == null ? -1 : Settings.occasionLead(this, existing.id);
            int leadIndex = 1;
            for (int i = 0; i < leadValues.length; i++) {
                if (leadValues[i] == storedLead) leadIndex = i;
            }
            leadSpin.setSelection(leadIndex);
            box.addView(spinnerWell(leadSpin));

            // The form scrolls: a dialog that shrinks under the keyboard squeezes its children
            // until one draws over the next, which is what put the name's underline under the
            // calendar switch.
            ScrollView scroll = new ScrollView(this);
            scroll.addView(box);

            final AlertDialog dialog = dialogBuilder()
                    .setTitle(existing == null ? t("مناسبة جديدة", "New occasion") : t("تعديل المناسبة", "Edit occasion"))
                    .setView(scroll)
                    .setNegativeButton(t("إلغاء", "Cancel"), null)
                    .setPositiveButton(t("حفظ", "Save"), null)
                    .setNeutralButton(existing == null ? null : t("مشاركة", "Share"), null)
                    .create();
            dialog.show();
            keepKeyboardDown(dialog, box);
            if (existing == null) {
                // nothing is stored yet, so there is no card to draw
                dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setVisibility(View.GONE);
            } else {
                // the card is drawn from what is stored, so an unsaved edit is not what gets shared
                dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(new View.OnClickListener() {
                    public void onClick(View v) {
                        showShareSheet(existing, null, PersonalEntries.nextOccurrence(existing, todayReal, adjust),
                                DisplayDate.showsHijri(existing));
                    }
                });
            }

            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    String label = name.getText().toString().trim();
                    if (label.length() == 0) {
                        nameError.setText(t("اكتب اسم للمناسبة الأول", "Type a name for the occasion first"));
                        nameError.setVisibility(View.VISIBLE);
                        name.requestFocus();
                        return;
                    }
                    int day = Numerals.parse(dayIn.getText().toString(), -1);
                    int year = Numerals.parse(yearIn.getText().toString(), -1);
                    int month = monthSpin.getSelectedItemPosition() + 1;
                    int real = DateFields.toRealDay(hijriKind[0], year, month, day, adjust);
                    if (real <= 0) {
                        toast(t(hijriKind[0] ? "التاريخ الهجري مش صحيح" : "التاريخ الميلادي مش صحيح",
                                hijriKind[0] ? "That Hijri date is not valid" : "That Gregorian date is not valid"));
                        return;
                    }
                    String id = existing != null ? existing.id
                            : "e" + System.currentTimeMillis() + "-" + PersonalStore.all(MainActivity.this).size()
                                    + "-" + Integer.toHexString(new java.util.Random().nextInt(0xFFFF));
                    // a new or edited occasion carries the moment it changed, which is what the
                    // merge compares; without it every copy looks equally old
                    long changedAt = System.currentTimeMillis();
                    // the words on its card belong to the occasion and survive an edit of the
                    // occasion itself
                    String keptGreeting = existing != null ? existing.greeting : "";
                    PersonalEntries.Entry saved = new PersonalEntries.Entry(id, label, kind[0], hijriKind[0],
                            year, month, day, repeat.isChecked(), changedAt, keptGreeting);
                    if (existing != null) PersonalStore.replace(MainActivity.this, saved);
                    else PersonalStore.add(MainActivity.this, saved);
                    int picked = leadSpin.getSelectedItemPosition();
                    int lead = (picked >= 0 && picked < leadValues.length) ? leadValues[picked] : -1;
                    Settings.setOccasionLead(MainActivity.this, id, lead);
                    // the rebuild that follows must keep the page where it was, and must not hide
                    // the occasion that was just saved
                    pendingAnchorId = id;
                    dialog.dismiss();
                    pushOccasion(saved);
                    Backup.afterChange(MainActivity.this);
                    CloudSync.writeSoon(MainActivity.this);
                    ReminderScheduler.reschedule(MainActivity.this);
                    // A saved confirmation, because an occasion that lands on another month would
                    // otherwise close the dialog and show him nothing at all.
                    toast(t("اتحفظت «" + label + "»", "Saved " + label));
                    // A reminder that cannot be shown is not a reminder, so say so now.
                    if (Settings.remindersOn(MainActivity.this) && lead != Reminders.NO_REMINDER
                            && !notificationsAllowed()) {
                        askForNotifications();
                    } else {
                        recreate();
                    }
                }
            });
        } catch (Throwable error) {
            Diag.record(this, "opening the occasion form", error);
            toast(t("مش قادر أفتح الإضافة", "Could not open the form"));
        }
    }

    /** Runs once, after the page has been laid out, when offsets can be trusted. */
    private void afterLayout(final View view, final Runnable action) {
        view.getViewTreeObserver().addOnGlobalLayoutListener(
                new android.view.ViewTreeObserver.OnGlobalLayoutListener() {
                    public void onGlobalLayout() {
                        try {
                            view.getViewTreeObserver().removeOnGlobalLayoutListener(this);
                        } catch (Throwable ignored) {
                            // it fires once either way
                        }
                        try {
                            action.run();
                        } catch (Throwable error) {
                            Diag.record(MainActivity.this, "restoring the page position", error);
                        }
                    }
                });
    }

    /** Puts the page back where it was, clamped to what the new page actually has. */
    private void restoreHomeScroll(ScrollView scroll) {
        int y = pendingHomeY;
        pendingHomeY = -1;
        if (y <= 0) return;
        scroll.scrollTo(0, y);
    }

    /**
     * Brings the occasion that was just saved into view, but only when it is not already there.
     *
     * Staying where he was is the right default; hiding the thing he just saved is not. When the
     * occasion is on the page but off screen it is scrolled to. When it is not on the page at all
     * (a date further out than the list shows, or a month he is not looking at) the page stays put
     * and the saved confirmation is what tells him it landed.
     */
    private void revealSavedOccasion(ScrollView scroll) {
        String id = pendingAnchorId;
        pendingAnchorId = null;
        View row = anchorRow;
        anchorRow = null;
        if (id == null || row == null) return;
        View page = scroll.getChildAt(0);
        if (page == null) return;
        int top = offsetInPage(row, page);
        int bottom = top + row.getHeight();
        int shownTop = scroll.getScrollY();
        int shownBottom = shownTop + scroll.getHeight();
        if (top >= shownTop + dp(6) && bottom <= shownBottom - dp(6)) return;
        scroll.smoothScrollTo(0, Math.max(0, top - dp(14)));
    }

    /** How far down the page a view sits, measured from the top of the scrolling content. */
    private int offsetInPage(View view, View page) {
        int y = 0;
        View current = view;
        while (current != null && current != page) {
            y += current.getTop();
            android.view.ViewParent parent = current.getParent();
            current = parent instanceof View ? (View) parent : null;
        }
        return y;
    }

    /** The real day number the form's three fields spell, or -1 when they do not spell a date. */
    private int readFields(boolean hijri, Spinner monthSpin, EditText dayIn, EditText yearIn) {
        int day = Numerals.parse(dayIn.getText().toString(), -1);
        int year = Numerals.parse(yearIn.getText().toString(), -1);
        int month = monthSpin.getSelectedItemPosition() + 1;
        return DateFields.toRealDay(hijri, year, month, day, adjust);
    }

    /** Writes a real day number into the form's three fields, in the chosen calendar. */
    private void writeFields(int realDay, boolean hijri, Spinner monthSpin, EditText dayIn, EditText yearIn) {
        int[] ymd = DateFields.fromRealDay(realDay, hijri, adjust);
        if (ymd == null) return;
        String[] names = hijri ? (ar ? HijriCal.HIJRI_MONTHS : HijriCal.HIJRI_MONTHS_EN)
                : (ar ? HijriCal.GREG_MONTHS : HijriCal.GREG_MONTHS_EN);
        monthSpin.setAdapter(styledAdapter(names));
        monthSpin.setSelection(Math.max(0, Math.min(11, ymd[1] - 1)));
        dayIn.setText(Numerals.apply(String.valueOf(ymd[2])));
        yearIn.setText(Numerals.apply(String.valueOf(ymd[0])));
    }

    /**
     * Draws the two calendar pills: the fill and the label colour of each, in one place.
     *
     * The label colour comes from the app's own contrast helper, never from a hand-picked colour,
     * because a teal label on a teal fill is invisible and that is exactly how it looked.
     */
    private void paintKind(TextView hTab, TextView gTab, boolean hijri) {
        hTab.setTextColor(hijri ? onTealText() : INK);
        gTab.setTextColor(hijri ? INK : onTealText());
        hTab.setBackground(round(hijri ? TEAL : FIELD, 10, 0, 0));
        gTab.setBackground(round(hijri ? FIELD : TEAL, 10, 0, 0));
        hTab.setTypeface(Fonts.of(this, hijri, Settings.weight(this), style));
        gTab.setTypeface(Fonts.of(this, !hijri, Settings.weight(this), style));
    }

    /** A text field that matches the rest of the app instead of the platform's own box. */
    private EditText styledField(String hint) {
        EditText field = new EditText(this);
        field.setHint(hint);
        field.setHintTextColor(INK3);
        field.setTextColor(INK);
        field.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        field.setSingleLine(true);
        field.setBackground(round(FIELD, 10, 0, 0));
        field.setPadding(dp(12), dp(10), dp(12), dp(10));
        return field;
    }

    /** Opens a dialog without dragging the keyboard up over it. */
    private void keepKeyboardDown(AlertDialog dialog, View content) {
        try {
            if (dialog.getWindow() != null) {
                dialog.getWindow().setSoftInputMode(
                        android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_HIDDEN);
            }
            content.setFocusableInTouchMode(true);
            content.requestFocus();
        } catch (Throwable ignored) {
            // the keyboard opening over the form is a nuisance, not a failure
        }
    }

    /** Whether a reminder would actually reach him: the permission and the system switch. */
    private boolean notificationsAllowed() {
        try {
            if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED) {
                return false;
            }
            android.app.NotificationManager manager =
                    (android.app.NotificationManager) getSystemService(NOTIFICATION_SERVICE);
            return manager == null || manager.areNotificationsEnabled();
        } catch (Throwable error) {
            return true;
        }
    }

    /** Tells him a reminder cannot fire, and asks for the permission when it can still be asked. */
    private void askForNotifications() {
        final boolean canAsk = Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED;
        AlertDialog notice = dialogBuilder()
                .setTitle(t("المناسبة اتحفظت، بس التنبيه مش هيظهر", "The occasion is saved, but the reminder will not show"))
                .setMessage(canAsk
                        ? t("إذن الإشعارات مقفول، فالتنبيه مش هيوصلك. تحب تفتحه؟",
                                "Notifications are not allowed, so the reminder cannot reach you. Open them?")
                        : t("الإشعارات مقفولة من إعدادات التليفون، فالتنبيه مش هيوصلك. تقدر تفتحها من إعدادات التليفون.",
                                "Notifications are off in the phone's settings, so the reminder cannot reach you. You can turn them on there."))
                .setPositiveButton(canAsk ? t("اسمح", "Allow") : t("تمام", "OK"), new android.content.DialogInterface.OnClickListener() {
                    public void onClick(android.content.DialogInterface d, int which) {
                        if (canAsk) {
                            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, REQ_NOTIFY);
                        }
                    }
                })
                .setNegativeButton(canAsk ? t("بعدين", "Later") : null, null)
                .create();
        notice.setOnDismissListener(new android.content.DialogInterface.OnDismissListener() {
            public void onDismiss(android.content.DialogInterface d) {
                recreate();
            }
        });
        notice.show();
    }

    private void exportData() {
        try {
            Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.setType("text/plain");
            intent.putExtra(Intent.EXTRA_TITLE, "hijri-occasions.txt");
            startActivityForResult(intent, REQ_EXPORT);
        } catch (Throwable error) {
            toast(t("مش قادر أفتح مكان الحفظ", "Could not open a save location"));
        }
    }

    private void importData() {
        try {
            Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.setType("*/*");
            startActivityForResult(intent, REQ_IMPORT);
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
            if (requestCode == REQ_EXPORT) {
                String raw = PersonalStore.raw(this);
                if (raw.trim().length() == 0) {
                    toast(t("مفيش مناسبات تتصدّر", "Nothing to export"));
                    return;
                }
                OutputStream out = getContentResolver().openOutputStream(uri);
                if (out == null) {
                    toast(t("مش قادر أكتب الملف", "Could not write the file"));
                    return;
                }
                try {
                    out.write(("# Hijri Calendar occasions\n" + raw).getBytes("UTF-8"));
                    out.flush();
                } finally {
                    out.close();
                }
                toast(t("تم التصدير", "Exported"));
            } else if (requestCode == REQ_IMPORT) {
                InputStream in = getContentResolver().openInputStream(uri);
                if (in == null) {
                    toast(t("مش قادر أقرأ الملف", "Could not read the file"));
                    return;
                }
                java.io.ByteArrayOutputStream buffer = new java.io.ByteArrayOutputStream();
                byte[] chunk = new byte[4096];
                int read;
                while ((read = in.read(chunk)) > 0) buffer.write(chunk, 0, read);
                in.close();
                String text = new String(buffer.toByteArray(), "UTF-8");
                int added = PersonalStore.merge(this, PersonalEntries.parse(text));
                toast(added == 0 ? t("مفيش حاجة جديدة في الملف", "Nothing new in that file")
                        : t("تم استيراد " + Numerals.apply(added), "Imported " + added));
                recreate();
            }
        } catch (Throwable error) {
            toast(t("حصلت مشكلة في الملف", "Something went wrong with that file"));
        }
    }

    private void toast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
    }


    private void pushOccasion(final PersonalEntries.Entry entry) {
        if (!Settings.calendarWrite(this)) return;
        final int adjustNow = adjust;
        new Thread(new Runnable() {
            public void run() {
                try {
                    if (!HijriCalendarSync.hasWrite(MainActivity.this)) return;
                    OccasionSync.push(MainActivity.this, entry, adjustNow);
                } catch (Throwable ignored) {
                    // the local copy is already saved; the next sync retries
                }
            }
        }).start();
    }

    /** Asks first: a delete with no question and no undo is how a typo costs a memory. */
    private void confirmDeleteOccasion(final PersonalEntries.Entry entry) {
        dialogBuilder()
                .setTitle(t("تشيل «" + entry.name + "»؟", "Delete " + entry.name + "?"))
                .setMessage(t("هتتشال من التطبيق ومن تقويم التليفون. تقدر ترجّعها من زرار التراجع لمدة دقيقة.",
                        "It is removed from the app and from the phone's calendar. You can put it back with undo for a minute."))
                .setPositiveButton(t("امسح", "Delete"), new android.content.DialogInterface.OnClickListener() {
                    public void onClick(android.content.DialogInterface d, int which) {
                        deleteOccasion(entry);
                    }
                })
                .setNegativeButton(t("إلغاء", "Cancel"), null)
                .show();
    }

    private void deleteOccasion(final PersonalEntries.Entry entry) {
        Undo.set(entry);
        PersonalStore.addPendingDelete(this, entry.id);
        PersonalStore.remove(this, entry.id);
        Work.submit("occasion-delete", new Work.Job() {
            public void run() {
                try {
                    if (Settings.calendarWrite(MainActivity.this)
                            && HijriCalendarSync.hasWrite(MainActivity.this)) {
                        if (OccasionSync.removeRemote(MainActivity.this, entry.id)) {
                            PersonalStore.clearPendingDelete(MainActivity.this, entry.id);
                        }
                    }
                } catch (Throwable ignored) {
                    // stays pending and is retried on the next sync
                }
            }
        }, null);
        Backup.afterChange(this);
        CloudSync.writeSoon(this);
        recreate();
    }

    /** Puts the occasion deleted a moment ago back, with its id and its reminder. */
    private void undoDelete() {
        PersonalEntries.Entry entry = Undo.peek();
        if (entry == null) return;
        Undo.clear();
        PersonalStore.clearPendingDelete(this, entry.id);
        PersonalStore.add(this, entry);
        pendingAnchorId = entry.id;
        pushOccasion(entry);
        Backup.afterChange(this);
        CloudSync.writeSoon(this);
        ReminderScheduler.reschedule(this);
        recreate();
    }

    /**
     * The country decides which national occasions exist. Left empty they are simply missing and
     * nothing says so, so it is settled on the first run: from the phone's own locale when that
     * is an Arab country, and by asking once when it is not.
     */
    private void maybeAskCountry() {
        if (Settings.countryAsked(this)) return;
        Settings.setCountryAsked(this, true);
        if (Settings.country(this).length() > 0) return;
        String fromLocale = "";
        try {
            fromLocale = java.util.Locale.getDefault().getCountry();
        } catch (Throwable ignored) {
            // no locale is the same as no answer
        }
        if (CountryOccasions.isArab(fromLocale)) {
            Settings.setCountry(this, fromLocale);
            return;
        }
        showCountryFirstRun();
    }

    private void showCountryFirstRun() {
        final String[] codes = CountryOccasions.arabCodes();
        String[] labels = new String[codes.length];
        for (int i = 0; i < codes.length; i++) labels[i] = CountryOccasions.arabName(codes[i], ar);
        dialogBuilder()
                .setTitle(t("بلدك إيه؟", "Which country?"))
                .setMessage(t("مناسبات بلدك الوطنية بتظهر مع المناسبات الدينية. تقدر تغيّرها في أي وقت من الإعدادات.",
                        "Your country's national occasions appear with the religious ones. You can change it any time in settings."))
                .setItems(labels, new android.content.DialogInterface.OnClickListener() {
                    public void onClick(android.content.DialogInterface d, int which) {
                        Settings.setCountry(MainActivity.this, codes[which]);
                        recreate();
                    }
                })
                .setNegativeButton(t("بعدين", "Later"), null)
                .show();
    }

    /** With a single Google account there is nothing to ask, so remember it without a word. */
    private void adoptSingleAccount() {
        if (Settings.account(this).length() > 0) return;
        SyncStatus.Snapshot snapshot = SyncStatus.get();
        if (snapshot == null || snapshot.candidates.size() != 1) return;
        Settings.setAccountQuiet(this, snapshot.candidates.get(0).name);
    }

    /** Ask once, on the first run that finds more than one account, and never nag again. */
    private void maybeAskForAccount() {
        if (!Settings.calendarWrite(this)) return;
        if (!HijriCalendarSync.hasWrite(this)) return;
        if (Settings.accountAsked(this)) return;
        SyncStatus.Snapshot snapshot = SyncStatus.get();
        if (snapshot == null || !snapshot.needsChoice()) return;
        Settings.setAccountAsked(this, true);
        showAccountPicker();
    }

    private void syncOccasions(final boolean ask) {
        adoptSingleAccount();
        if (!HijriCalendarSync.hasWrite(this)) {
            if (ask) {
                requestPermissions(new String[]{Manifest.permission.WRITE_CALENDAR}, REQ_OCCASIONS);
            }
            return;
        }
        new Thread(new Runnable() {
            public void run() {
                final OccasionSync.Result result = OccasionSync.sync(MainActivity.this);
                if (result == null) return;
                runOnUiThread(new Runnable() {
                    public void run() {
                        // A failed sync must never rebuild the screen: it would fail again on the
                        // next screen and rebuild again, which reads as a flicker. Only a real
                        // change rebuilds, and only once per screen. A sync the user asked for
                        // also rebuilds once, so the status line can show the new time.
                        boolean changed = result.pulled > 0 || result.removed > 0;
                        if ((changed || (ask && result.ok)) && !syncRecreated) {
                            syncRecreated = true;
                            if (ask && result.ok) {
                                toast(result.pulled > 0
                                        ? t(Numerals.apply("اتزامنت " + result.pulled + " مناسبة"), "Synced " + result.pulled + " occasions")
                                        : t("مناسباتك محدّثة في تقويم التليفون", "Your occasions are up to date in the phone's calendar"));
                            }
                            recreate();
                            return;
                        }
                        if (ask && result.ok) {
                            toast(result.pulled > 0
                                    ? t(Numerals.apply("اتزامنت " + result.pulled + " مناسبة"), "Synced " + result.pulled + " occasions")
                                    : t("مناسباتك محدّثة في تقويم التليفون", "Your occasions are up to date in the phone's calendar"));
                        }
                    }
                });
            }
        }).start();
    }

    /**
     * Every rebuild of this screen goes through here, so the page position is taken at the one
     * point that cannot be missed: the moment the screen is replaced.
     */
    @Override
    public void recreate() {
        try {
            if (homeScroll != null) pendingHomeY = homeScroll.getScrollY();
        } catch (Throwable ignored) {
            // a position that cannot be read restores as the top, which is where it was going
        }
        super.recreate();
    }

    @Override
    protected void onStart() {
        super.onStart();
        IconSwitcher.screenStarted();
        watchCalendar();
        // Coming back to a screen that was in the background is the one moment it can be behind
        // without anything on it having changed: the calendar may have been edited elsewhere.
        if (startedOnce) refreshFromProvider();
        startedOnce = true;
    }

    @Override
    protected void onStop() {
        super.onStop();
        unwatchCalendar();
        IconSwitcher.screenStopped(this);
    }

    @Override
    protected void onResume() {
        super.onResume();
        resumed = true;
        // A download that is still running gets its window back if this screen was rebuilt under
        // it, and one that was waiting for the install permission starts now that it is on.
        UpdateInstall.attach(this);
        // The gate was armed at the end of buildUi with the generation this screen was built
        // from, so the first resume never rebuilds. Rebuilding on the first resume made the
        // screen rebuild itself forever, which is the flicker on open.
        if (gate != null && gate.shouldRecreate(Settings.generation(this), Settings.theme(this) == AppTheme.AUTO,
                darkNow, systemIsDark())) {
            recreate();
            return;
        }
        {
            updateChecked = true;
            // One request each time the app is opened, and a newer version is put in front of him
            // every time it is found: no day of silence between checks.
            UpdateCheck.maybeCheck(this, new UpdateCheck.Listener() {
                public void onResult(String version, String link, int status) {
                    if (version.length() > 0) {
                        // a fresh answer is a fresh question: the last "later" was for the screen
                        // before this one
                        updateAnswered = false;
                        showUpdateNotice(version, link);
                    }
                    // GitHub refuses after sixty requests an hour from one address. That is a fact
                    // about the check, not about his version, so he is told rather than left to
                    // think there is nothing new. Nothing retries: the next open asks again.
                    if (status == UpdateCheck.RATE_LIMITED) {
                        Toast.makeText(MainActivity.this,
                                t("جيت هوب رافض طلبات التحديث دلوقتي. جرّب تفتح التطبيق تاني بعد شوية.",
                                        "GitHub is refusing update checks right now. Open the app again in a while."),
                                Toast.LENGTH_LONG).show();
                    }
                }
            });
        }
        // A notice that was on screen when this screen was rebuilt is put back rather than lost.
        // The finding is remembered, so a rebuild, a rotation or a screen that replaces itself can
        // not swallow the one thing that tells him a newer version exists.
        String offered = Settings.updateOffered(this);
        if (offered.length() > 0) {
            if (Settings.updateCheck(this)
                    && Update.shouldOffer(offered, UpdateCheck.versionName(this))) {
                showUpdateNotice(offered, Settings.updateOfferedLink(this));
            } else {
                // he has updated, or said later to it: there is nothing left to offer
                Settings.clearUpdateOffered(this);
            }
        }
        if (!occasionSyncRan) {
            occasionSyncRan = true;
            // Nothing is written to a calendar, and nothing is read back, unless he turned that on.
            if (Settings.calendarWrite(this)) syncOccasions(false);
        }
        if (!countryPrompted) {
            countryPrompted = true;
            maybeAskCountry();
            maybeOfferRestore();
            if (CloudSync.ready(this)
                    && System.currentTimeMillis() - CloudSync.lastAt(this) > 20 * 3600000L) {
                CloudSync.writeSoon(this);
            }
        }
        if (!accountAsked) {
            accountAsked = true;
            maybeAskForAccount();
        }
    }

    @Override
    protected void onPause() {
        resumed = false;
        super.onPause();
    }

    /**
     * Puts the notice up, unless it is already up. Only one is ever on screen: the remembered offer
     * and the answer of a fresh check can both arrive in the same second. A check that answers
     * while he is elsewhere leaves the offer standing, and the next resume puts it up.
     */
    private void showUpdateNotice(String version, String link) {
        if (!resumed || isFinishing() || updateAnswered) return;
        // a download in progress owns the screen: the notice waits until it is done
        if (UpdateInstall.running()) return;
        if (updateDialog != null && updateDialog.isShowing()) return;
        updateDialog = UpdateCheck.prompt(this, version, link);
        if (updateDialog != null) {
            updateDialog.setOnDismissListener(new android.content.DialogInterface.OnDismissListener() {
                public void onDismiss(android.content.DialogInterface dialog) { updateAnswered = true; }
            });
        }
    }

    private View searchCard() {
        LinearLayout card = card();

        // A field, not a line: its own fill, a hairline border and a magnifier, so it reads as
        // something he can type into. The hint is INK3 on the field's own fill, which measures
        // 5.8:1 in the light theme and 6.9:1 in the dark one, both over the 4.5:1 bar.
        LinearLayout field = new LinearLayout(this);
        field.setOrientation(LinearLayout.HORIZONTAL);
        field.setGravity(Gravity.CENTER_VERTICAL);
        field.setBackground(round(FIELD, 14, 1, HAIR));
        field.setPadding(dp(12), dp(1), dp(8), dp(1));

        ImageView glass = new ImageView(this);
        glass.setImageResource(R.drawable.ic_search);
        glass.setColorFilter(INK3);
        field.addView(glass, new LinearLayout.LayoutParams(dp(18), dp(18)));

        final EditText input = new EditText(this);
        input.setHint(t("ابحث في المناسبات والمواعيد", "Search occasions and events"));
        input.setTextSize(15);
        input.setSingleLine(true);
        input.setBackground(null);
        input.setHintTextColor(INK3);
        input.setTextColor(INK);
        input.setPadding(dp(10), dp(11), dp(6), dp(11));
        field.addView(input, weightParams(1, ViewGroup.LayoutParams.WRAP_CONTENT));

        final ImageView clear = glyph(R.drawable.ic_x, 16, INK3);
        clear.setPadding(dp(10), dp(4), dp(6), dp(4));
        clear.setVisibility(View.GONE);
        clear.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                input.setText("");
                runSearch("");
            }
        });
        field.addView(clear);
        card.addView(field);

        searchResultsBox = new LinearLayout(this);
        searchResultsBox.setOrientation(LinearLayout.VERTICAL);
        input.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            public void onTextChanged(CharSequence s, int a, int b, int c) { }
            public void afterTextChanged(Editable s) {
                clear.setVisibility(s.length() == 0 ? View.GONE : View.VISIBLE);
                runSearch(s.toString());
            }
        });
        card.addView(searchResultsBox);
        return card;
    }

    private void runSearch(String query) {
        try {
            if (searchResultsBox == null) return;
            searchResultsBox.removeAllViews();
            if (query.trim().length() == 0) return;
            int found = 0;
            for (PersonalEntries.Entry entry : PersonalEntries.upcoming(PersonalStore.all(this), todayReal, adjust)) {
                if (!SearchIndex.matches(query, entry.name)) continue;
                searchResultsBox.addView(searchRow(entry.name,
                        t("مناسبة", "Occasion") + Phrases.mid(ar) + (entry.hijri ? t("هجري", "Hijri") : t("ميلادي", "Gregorian"))));
                found++;
            }
            if (HijriCalendarSync.hasRead(this)) {
                for (Integer dayBox : CalendarCache.days()) {
                    int day = dayBox.intValue();
                    int[] g = HijriCal.dayNumberToGreg(day);
                    if (g == null) continue;
                    for (CalendarReader.Event event : CalendarCache.onDay(day)) {
                        if (!SearchIndex.matches(query, event.title)) continue;
                        searchResultsBox.addView(searchRow(event.title,
                                t("موعد", "Event") + Phrases.mid(ar) + HijriCal.formatGreg(g, ar)));
                        found++;
                    }
                }
            }
            if (found == 0) {
                searchResultsBox.addView(text(t("مفيش نتائج", "No matches"), 12, INK3, false));
            }
        } catch (Throwable ignored) {
            // a broken search must not take the screen down
        }
    }

    private View searchRow(String title, String detail) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.VERTICAL);
        row.setPadding(0, dp(6), 0, dp(6));
        row.addView(text(title, 14, INK, false));
        TextView sub = text(detail, 11, INK3, false);
        sub.setPadding(0, dp(2), 0, 0);
        row.addView(sub);
        return row;
    }

    private void showAddEvent() {
        showEventForm(null);
    }

    /**
     * A row in the events card, tapped: read the record behind it, then the same form filled in.
     *
     * The read happens on the worker because it is a provider query, and it is addressed by the
     * event's id, so the row that opens is the row that was tapped.
     */
    private void openEvent(final CalendarReader.Event event) {
        if (event == null || event.eventId < 0) return;
        if (!HijriCalendarSync.hasWrite(this)) {
            toast(t("محتاج إذن التقويم عشان تعدّل موعد",
                    "The app needs calendar permission before it can change an event"));
            return;
        }
        final EventEdit.Record[] holder = new EventEdit.Record[1];
        Work.submit("event-read", new Work.Job() {
            public void run() {
                holder[0] = EventEdit.read(MainActivity.this, event.eventId);
            }
        }, new Work.Job() {
            public void run() {
                EventEdit.Record record = holder[0];
                if (record == null || record.failure != null) {
                    say(t("مش قادر أقرا الموعد ده", "That event could not be read"),
                            t("الموعد مش موجود في التقويم دلوقتي. جرّب تحدّث الشاشة.",
                                    "The event is not in the calendar right now. Open the screen again."));
                    return;
                }
                if (record.recurring) {
                    say(t("الموعد ده بيتكرر", "This event repeats"),
                            t("المواعيد اللي بتتكرر بتتعدل من تطبيق التقويم نفسه، عشان التعديل ميمسحش باقي التكرار.",
                                    "A repeating event has to be changed in your calendar app, so one change does not wipe the rest of the series."));
                    return;
                }
                if (!record.writable) {
                    say(t("التقويم ده مش بيتعدّل", "That calendar is read only"),
                            t("الموعد في تقويم التطبيق مش مسموح له يكتب فيه، فمش هينفع يتعدّل من هنا.",
                                    "The event is in a calendar this app is not allowed to write to, so it cannot be changed here."));
                    return;
                }
                showEventForm(record);
            }
        });
    }

    /** A plain answer in the app's own dialog, for the cases a form cannot serve. */
    private void say(String title, String message) {
        try {
            dialogBuilder().setTitle(title).setMessage(message)
                    .setPositiveButton(t("تمام", "OK"), null).show();
        } catch (Throwable error) {
            toast(message);
        }
    }

    /**
     * The event form, for a new event or for one that was tapped.
     *
     * Everything on it is something the app can write back: the name, the day, the hour and the
     * minute, whether it takes the whole day, the reminder, and the calendar it lives in. The hour
     * is said the way the phone says it - a 12-hour field with a meridiem when the phone is on a
     * 12-hour clock, a 24-hour field with the meridiem shown beside it when it is not - so a time
     * is never ambiguous.
     */
    private void showEventForm(final EventEdit.Record existing) {
        final boolean editing = existing != null;
        if (!HijriCalendarSync.hasRead(this) || !HijriCalendarSync.hasWrite(this)) {
            toast(t("محتاج إذن التقويم الأول عشان تضيف موعد",
                    "The app needs calendar permission before it can add an event"));
            requestPermissions(new String[]{Manifest.permission.READ_CALENDAR,
                    Manifest.permission.WRITE_CALENDAR}, REQ_OCCASIONS);
            return;
        }
        try {
            List<CalendarChoices.Calendar> all = CalendarCache.calendars();
            List<CalendarChoices.Calendar> canWrite = new ArrayList<CalendarChoices.Calendar>();
            for (CalendarChoices.Calendar calendar : all) {
                if (CalendarChoices.canWrite(calendar)) canWrite.add(calendar);
            }
            // one row per calendar: the phone holds several copies of the app's own, and listing
            // every copy would push his real calendars off the picker
            final List<CalendarChoices.Calendar> writable = CalendarChoices.unique(canWrite, appCalendarIds(all));
            int defaultIndex = CalendarChoices.defaultIndex(writable, Settings.account(this));
            if (editing) {
                for (int i = 0; i < writable.size(); i++) {
                    if (writable.get(i).id == existing.calendarId) defaultIndex = i;
                }
            }
            if (defaultIndex < 0) {
                toast(t("مفيش تقويم تقدر تضيف فيه مواعيد على التليفون",
                        "There is no calendar on this phone the app can add events to"));
                return;
            }

            final int formDay = editing ? EventEdit.dayOf(existing) : selectedReal;
            if (formDay <= 0) {
                toast(t("مش قادر أفتح الموعد ده", "That event could not be opened"));
                return;
            }

            // The form is built from the app's own parts rather than the system dialog's: the same
            // card radius, surface and accent as every other card, the app's own font on every line,
            // and it follows the theme, pure black included.
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setBackground(round(CARD, 20, 0, 0));
            card.setPadding(dp(20), dp(18), dp(20), dp(14));

            TextView heading = text(editing ? t("تعديل موعد", "Edit event") : t("موعد جديد", "New event"),
                    18, INK, true);
            heading.setPadding(0, 0, 0, dp(4));
            card.addView(heading);

            int[] h = HijriCal.fromDayNumber(formDay + adjust);
            int[] g = HijriCal.dayNumberToGreg(formDay);
            TextView dayLine = text(HijriCal.weekdayName(formDay, ar) + " " + HijriCal.formatHijri(h, ar)
                    + Phrases.mid(ar) + HijriCal.formatGreg(g, ar), 12, INK2, false);
            dayLine.setPadding(0, 0, 0, dp(14));
            card.addView(dayLine);

            final EditText titleIn = fieldInput(t("اسم الموعد", "Event name"), InputType.TYPE_CLASS_TEXT);
            if (editing) titleIn.setText(existing.title);
            card.addView(fieldBlock(t("اسم الموعد", "Event name"), titleIn));

            final CheckBox allDay = new CheckBox(this);
            allDay.setText(t("اليوم كله", "All day"));
            allDay.setTextColor(INK2);
            allDay.setTextSize(TypedValue.COMPLEX_UNIT_SP, Layouts.scaled(13, widthDp));
            allDay.setTypeface(Fonts.ofText(this, allDay.getText().toString(), false,
                    Settings.weight(this), style));
            allDay.setButtonTintList(android.content.res.ColorStateList.valueOf(TEAL));
            if (editing) allDay.setChecked(existing.allDay);

            // The hour is his to type. A new event starts with both fields empty, and the pills
            // below only say which half of the day it is in: they never move the number he typed.
            final EditText hourIn = fieldInput(t("الساعة", "Hour"), InputType.TYPE_CLASS_NUMBER);
            final EditText minuteIn = fieldInput(t("الدقيقة", "Minute"), InputType.TYPE_CLASS_NUMBER);
            int hour24 = editing ? hourOf(existing.startMillis)
                    : java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY);
            if (editing) {
                hourIn.setText(Numerals.apply(String.valueOf(Time12.displayHour(hour24))));
                int minute = minuteOf(existing.startMillis);
                minuteIn.setText(Numerals.apply(minute < 10 ? "0" + minute : String.valueOf(minute)));
            }
            keepNumerals(hourIn);
            keepNumerals(minuteIn);

            final boolean[] pm = {Time12.isPm(hour24)};
            // the meridiem is always something he can press, on a 12-hour phone and on a 24-hour
            // one alike: on a 24-hour phone pressing it moves the hour by twelve, so the field and
            // the answer can never disagree
            final TextView amPill = choiceButton(Time12.meridiem(false, ar), !pm[0], null);
            final TextView pmPill = choiceButton(Time12.meridiem(true, ar), pm[0], null);

            final LinearLayout timeRow = new LinearLayout(this);
            timeRow.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout.LayoutParams hourParams = new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            hourParams.setMargins(0, 0, dp(8), 0);
            timeRow.addView(fieldBlock(t("الساعة", "Hour"), hourIn), hourParams);
            LinearLayout.LayoutParams minuteParams = new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            minuteParams.setMargins(0, 0, dp(8), 0);
            timeRow.addView(fieldBlock(t("الدقيقة", "Minute"), minuteIn), minuteParams);

            LinearLayout pills = new LinearLayout(this);
            pills.setOrientation(LinearLayout.HORIZONTAL);
            amPill.setPadding(dp(10), dp(9), dp(10), dp(9));
            pmPill.setPadding(dp(10), dp(9), dp(10), dp(9));
            LinearLayout.LayoutParams amParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            amParams.setMargins(0, 0, dp(6), 0);
            pills.addView(amPill, amParams);
            pills.addView(pmPill, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT));
            timeRow.addView(fieldBlock(t("صباحاً/مساءً", "AM/PM"), pills));

            amPill.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    pm[0] = false;
                    paintKind(amPill, pmPill, true);
                }
            });
            pmPill.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    pm[0] = true;
                    paintKind(amPill, pmPill, false);
                }
            });
            paintKind(amPill, pmPill, !pm[0]);

            LinearLayout allDayRow = new LinearLayout(this);
            allDayRow.setOrientation(LinearLayout.HORIZONTAL);
            allDayRow.setGravity(Gravity.CENTER_VERTICAL);
            allDayRow.setPadding(0, dp(10), 0, 0);
            allDayRow.addView(allDay);
            card.addView(allDayRow);
            card.addView(timeRow);
            timeRow.setVisibility(allDay.isChecked() ? View.GONE : View.VISIBLE);

            allDay.setOnCheckedChangeListener(new android.widget.CompoundButton.OnCheckedChangeListener() {
                public void onCheckedChanged(android.widget.CompoundButton button, boolean checked) {
                    timeRow.setVisibility(checked ? View.GONE : View.VISIBLE);
                }
            });

            final int[] choices;
            if (editing && !EventDraft.isAllowedReminder(existing.reminderMinutes)) {
                // a reminder the app does not offer is kept rather than quietly changed
                choices = new int[EventDraft.REMINDER_CHOICES.length + 1];
                System.arraycopy(EventDraft.REMINDER_CHOICES, 0, choices, 0, EventDraft.REMINDER_CHOICES.length);
                choices[choices.length - 1] = existing.reminderMinutes;
            } else {
                choices = EventDraft.REMINDER_CHOICES;
            }
            final Spinner reminderSpin = new Spinner(this);
            String[] reminderLabels = new String[choices.length];
            for (int i = 0; i < reminderLabels.length; i++) {
                reminderLabels[i] = EventDraft.reminderLabel(choices[i], ar);
            }
            reminderSpin.setAdapter(styledAdapter(reminderLabels));
            int reminderAt = 3;
            if (editing) {
                for (int i = 0; i < choices.length; i++) {
                    if (choices[i] == existing.reminderMinutes) reminderAt = i;
                }
            }
            reminderSpin.setSelection(Math.max(0, Math.min(choices.length - 1, reminderAt)));
            card.addView(spinnerBlock(t("التنبيه", "Reminder"), reminderSpin));

            final Spinner calendarSpin = new Spinner(this);
            String[] calendarLabels = new String[writable.size()];
            for (int i = 0; i < writable.size(); i++) {
                calendarLabels[i] = CalendarChoices.describe(writable.get(i));
            }
            calendarSpin.setAdapter(styledAdapter(calendarLabels));
            calendarSpin.setSelection(defaultIndex);
            card.addView(spinnerBlock(t("التقويم اللي هيتكتب فيه", "Calendar it goes into"), calendarSpin));

            final android.app.Dialog[] holder = new android.app.Dialog[1];

            LinearLayout actions = new LinearLayout(this);
            actions.setOrientation(LinearLayout.HORIZONTAL);
            actions.setGravity(Gravity.CENTER_VERTICAL);
            actions.setPadding(0, dp(16), 0, 0);
            if (editing) {
                TextView delete = choiceButton(t("حذف", "Delete"), false, new View.OnClickListener() {
                    public void onClick(View v) {
                        confirmDelete(existing, holder[0]);
                    }
                });
                delete.setPadding(dp(14), dp(9), dp(14), dp(9));
                actions.addView(delete, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT));
            }
            View spacer = new View(this);
            actions.addView(spacer, new LinearLayout.LayoutParams(0, 1, 1f));

            TextView cancel = choiceButton(t("إلغاء", "Cancel"), false, new View.OnClickListener() {
                public void onClick(View v) {
                    if (holder[0] != null) holder[0].dismiss();
                }
            });
            cancel.setPadding(dp(16), dp(9), dp(16), dp(9));
            TextView save = choiceButton(t("حفظ", "Save"), true, new View.OnClickListener() {
                public void onClick(View v) {
                    CalendarChoices.Calendar target = writable.get(calendarSpin.getSelectedItemPosition());
                    boolean isAllDay = allDay.isChecked();
                    int reminderMinutes = choices[reminderSpin.getSelectedItemPosition()];
                    long startMillis;
                    long endMillis;
                    if (isAllDay) {
                        startMillis = formDay * 86400000L;
                        endMillis = startMillis + 86400000L;
                    } else {
                        // the hour is 1 to 12 as he typed it, and the pills decide the half of
                        // the day; the 24-hour value exists only from here on
                        String hourText = hourIn.getText().toString().trim();
                        if (hourText.length() == 0) {
                            toast(t("اكتب الساعة", "Type the hour"));
                            return;
                        }
                        int typedHour = Numerals.parse(hourText, -1);
                        if (typedHour < 1 || typedHour > 12) {
                            toast(t("الساعة من 1 لـ 12، وبعد الضهر اختار «م»",
                                    "The hour is 1 to 12; pick PM for the afternoon"));
                            return;
                        }
                        String minuteText = minuteIn.getText().toString().trim();
                        int typedMinute = minuteText.length() == 0 ? 0 : Numerals.parse(minuteText, -1);
                        if (typedMinute < 0 || typedMinute > 59) {
                            toast(t("الوقت مش صح", "That time is not valid"));
                            return;
                        }
                        int hour = Time12.to24(typedHour, pm[0]);
                        java.util.Calendar when = java.util.Calendar.getInstance();
                        when.setTimeInMillis(formDay * 86400000L + 12 * 3600000L);
                        when.set(java.util.Calendar.HOUR_OF_DAY, hour);
                        when.set(java.util.Calendar.MINUTE, typedMinute);
                        when.set(java.util.Calendar.SECOND, 0);
                        startMillis = when.getTimeInMillis();
                        endMillis = startMillis + 3600000L;
                    }
                    EventDraft draft = new EventDraft(titleIn.getText().toString(), startMillis, endMillis,
                            isAllDay, target.id, reminderMinutes);
                    int problem = draft.check(target);
                    if (problem == EventDraft.NO_TITLE) {
                        toast(t("اكتب اسم الموعد", "Type a name for the event"));
                        return;
                    }
                    if (problem == EventDraft.BAD_TIME) {
                        toast(t("الوقت مش صح", "That time is not valid"));
                        return;
                    }
                    if (problem != EventDraft.OK) {
                        toast(t(editing ? "مش قادر أحفظ التعديل في التقويم ده"
                                        : "مش قادر أضيف الموعد في التقويم ده",
                                editing ? "The app cannot save into that calendar"
                                        : "The app cannot add an event to that calendar"));
                        return;
                    }
                    if (holder[0] != null) holder[0].dismiss();
                    if (editing) {
                        saveEvent(existing, draft);
                    } else {
                        writeEvent(draft);
                    }
                }
            });
            save.setPadding(dp(20), dp(9), dp(20), dp(9));
            LinearLayout.LayoutParams cancelParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            cancelParams.setMargins(0, 0, dp(8), 0);
            actions.addView(cancel, cancelParams);
            actions.addView(save, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT));
            card.addView(actions);

            android.app.Dialog dialog = new android.app.Dialog(this);
            dialog.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);
            dialog.setContentView(card);
            final int dialogWidth = (int) (getResources().getDisplayMetrics().widthPixels * 0.92f);
            // the window's own surface is replaced by the card's rounded one, and the size is set
            // when the window exists rather than before it, or show() puts it back
            dialog.setOnShowListener(new android.content.DialogInterface.OnShowListener() {
                public void onShow(android.content.DialogInterface shown) {
                    android.view.Window window = ((android.app.Dialog) shown).getWindow();
                    if (window == null) return;
                    window.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
                    window.setLayout(dialogWidth, ViewGroup.LayoutParams.WRAP_CONTENT);
                }
            });
            holder[0] = dialog;
            dialog.show();
        } catch (Throwable error) {
            toast(t(editing ? "مش قادر أفتح الموعد" : "مش قادر أفتح الإضافة",
                    editing ? "Could not open that event" : "Could not open the form"));
        }
    }

    /** Whether the phone itself is set to a 24-hour clock. */
    private boolean twentyFourHour() {
        return android.text.format.DateFormat.is24HourFormat(this);
    }

    private int hourOf(long millis) {
        java.util.Calendar moment = java.util.Calendar.getInstance();
        moment.setTimeInMillis(millis);
        return moment.get(java.util.Calendar.HOUR_OF_DAY);
    }

    private int minuteOf(long millis) {
        java.util.Calendar moment = java.util.Calendar.getInstance();
        moment.setTimeInMillis(millis);
        return moment.get(java.util.Calendar.MINUTE);
    }

    /** Deleting is asked about once, by name, and only then done. */
    private void confirmDelete(final EventEdit.Record record, final android.app.Dialog form) {
        try {
            dialogBuilder()
                    .setTitle(t("تحذف الموعد ده؟", "Delete this event?"))
                    .setMessage(t("«" + record.title + "» هيتشال من التقويم اللي هو فيه.",
                            "\"" + record.title + "\" is removed from the calendar it is in."))
                    .setPositiveButton(t("أيوة، احذف", "Yes, delete"),
                            new android.content.DialogInterface.OnClickListener() {
                                public void onClick(android.content.DialogInterface d, int which) {
                                    if (form != null) form.dismiss();
                                    deleteEvent(record);
                                }
                            })
                    .setNegativeButton(t("لا", "No"), null)
                    .show();
        } catch (Throwable error) {
            toast(t("مش قادر أفتح السؤال", "Could not ask"));
        }
    }

    /** Writes an edited event back, in the background, then says what the calendar did. */
    private void saveEvent(final EventEdit.Record record, final EventDraft draft) {
        final String[] failure = new String[1];
        Work.submit("event-update", new Work.Job() {
            public void run() {
                failure[0] = EventEdit.update(MainActivity.this, record, draft);
            }
        }, new Work.Job() {
            public void run() {
                afterEventWrite(failure[0], t("اتحفظ التعديل", "The change is saved"));
            }
        });
    }

    /** Removes the event, in the background, then says what the calendar did. */
    private void deleteEvent(final EventEdit.Record record) {
        final String[] failure = new String[1];
        Work.submit("event-delete", new Work.Job() {
            public void run() {
                failure[0] = EventEdit.delete(MainActivity.this, record);
            }
        }, new Work.Job() {
            public void run() {
                afterEventWrite(failure[0], t("اتحذف الموعد", "The event is deleted"));
            }
        });
    }

    /** One place that decides what a write that came back wrong says, and what a good one does. */
    private void afterEventWrite(String failure, String done) {
        if (failure != null && failure.length() > 0) {
            say(t("التقويم مارضيش", "The calendar refused"),
                    t("اللي رجع من التقويم: " + failure,
                            "What the calendar returned: " + failure));
            return;
        }
        ReminderScheduler.scheduleEventRemindersAsync(this);
        toast(done);
        refreshFromProvider();
    }

    /** A labelled text field in the app's own surface, so a form reads as a form. */
    private EditText fieldInput(String hint, int inputType) {
        EditText in = new EditText(this);
        in.setHint(hint);
        in.setHintTextColor(INK3);
        in.setTextColor(INK);
        in.setInputType(inputType);
        in.setTextSize(TypedValue.COMPLEX_UNIT_SP, Layouts.scaled(15, widthDp));
        in.setTypeface(Fonts.ofText(this, hint, false, Settings.weight(this), style));
        in.setBackground(round(FIELD, 12, 0, 0));
        in.setPadding(dp(12), dp(11), dp(12), dp(11));
        return in;
    }

    /** A label over a field, spaced the same way everywhere in a form. */
    private View fieldBlock(String label, View field) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(0, dp(6), 0, 0);
        TextView name = text(label, 11, INK3, false);
        name.setPadding(dp(2), 0, dp(2), dp(5));
        box.addView(name);
        box.addView(field, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        return box;
    }

    /** The ids of the app's own calendars among rows already read, for the picker's one row each. */
    private java.util.Set<Long> appCalendarIds(List<CalendarChoices.Calendar> calendars) {
        java.util.Set<Long> ids = new java.util.HashSet<Long>();
        if (calendars == null) return ids;
        for (CalendarChoices.Calendar calendar : calendars) {
            if (HijriCalendarSync.isAppCalendarName(calendar.name)) ids.add(Long.valueOf(calendar.id));
        }
        return ids;
    }

    /**
     * A spinner sitting in the same rounded surface as a text field, with the app's own chevron
     * drawn beside it. The theme's own arrow is dropped: it comes in the theme's colour, which is
     * not one of the app's, and it was the only grey mark left in a form.
     */
    private View spinnerWell(Spinner spinner) {
        spinner.setBackground(null);
        spinner.setPadding(dp(6), 0, dp(6), 0);
        LinearLayout well = new LinearLayout(this);
        well.setOrientation(LinearLayout.HORIZONTAL);
        well.setGravity(Gravity.CENTER_VERTICAL);
        well.setBackground(round(FIELD, 12, 0, 0));
        well.setPadding(dp(4), dp(2), dp(10), dp(2));
        well.addView(spinner, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        ImageView arrow = new ImageView(this);
        arrow.setImageDrawable(new Chevron(INK3, dp(2)));
        arrow.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        well.addView(arrow, new LinearLayout.LayoutParams(dp(18), dp(18)));
        return well;
    }

    /** A label over a spinner sitting in the same rounded surface as a text field. */
    private View spinnerBlock(String label, Spinner spinner) {
        return fieldBlock(label, spinnerWell(spinner));
    }

    /** Writes the event in the background, then says where it went. */
    private void writeEvent(final EventDraft draft) {
        final String[] where = new String[1];
        Work.submit("event-insert", new Work.Job() {
            public void run() {
                where[0] = insertEvent(draft);
            }
        }, new Work.Job() {
            public void run() {
                if (where[0] == null) {
                    toast(t("حصلت مشكلة، الموعد ماتضافش", "Something went wrong, the event was not added"));
                    return;
                }
                // the event carries its own reminder now, so arm that alarm straight away
                ReminderScheduler.scheduleEventRemindersAsync(MainActivity.this);
                toast(t("اتضاف في " + where[0], "Added to " + where[0]));
                refreshFromProvider();
            }
        });
    }

    /** Writes one new event into the calendar the user picked. Returns its name, or null. */
    private String insertEvent(EventDraft draft) {
        try {
            ContentValues values = new ContentValues();
            values.put(CalendarContract.Events.CALENDAR_ID, draft.calendarId);
            values.put(CalendarContract.Events.TITLE, draft.title);
            values.put(CalendarContract.Events.DTSTART, draft.startMillis);
            values.put(CalendarContract.Events.DTEND, draft.endMillis);
            values.put(CalendarContract.Events.ALL_DAY, draft.allDay ? 1 : 0);
            values.put(CalendarContract.Events.EVENT_TIMEZONE, java.util.TimeZone.getDefault().getID());
            Uri created = getContentResolver().insert(CalendarContract.Events.CONTENT_URI, values);
            if (created == null) return null;
            if (draft.reminderMinutes != EventDraft.NO_REMINDER) {
                try {
                    ContentValues reminder = new ContentValues();
                    reminder.put(CalendarContract.Reminders.EVENT_ID, ContentUris.parseId(created));
                    reminder.put(CalendarContract.Reminders.MINUTES, draft.reminderMinutes);
                    reminder.put(CalendarContract.Reminders.METHOD, CalendarContract.Reminders.METHOD_ALERT);
                    getContentResolver().insert(CalendarContract.Reminders.CONTENT_URI, reminder);
                } catch (Throwable ignored) {
                    // the event is saved; only its reminder is missing
                }
            }
            for (CalendarChoices.Calendar calendar : CalendarReader.calendars(this)) {
                if (calendar.id == draft.calendarId) return CalendarChoices.describe(calendar);
            }
            return "";
        } catch (Throwable error) {
            return null;
        }
    }


    /** Day view only: the selected day spelled out, so the screen is not one bare row. */
    private View dayDetail(int day) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(6), dp(12), dp(6), 0);
        int[] h = HijriCal.fromDayNumber(day + adjust);
        int[] g = HijriCal.dayNumberToGreg(day);
        detailLine(box, t("التاريخ الهجري", "Hijri date"),
                h == null ? HijriCal.formatGreg(g, ar) : HijriCal.formatHijri(h, ar));
        detailLine(box, t("التاريخ الميلادي", "Gregorian date"), HijriCal.formatGreg(g, ar));
        detailLine(box, t("اليوم", "Weekday"), HijriCal.weekdayName(day, ar));
        String occasion = occasionOn(day);
        if (occasion.length() > 0) detailLine(box, t("المناسبة", "Occasion"), occasion);
        return box;
    }

    private void detailLine(LinearLayout box, String label, String value) {
        LinearLayout line = new LinearLayout(this);
        line.setOrientation(LinearLayout.HORIZONTAL);
        line.setGravity(Gravity.CENTER_VERTICAL);
        line.setPadding(0, dp(6), 0, 0);
        line.addView(text(label, 12, INK3, false),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        line.addView(text(value, 13, INK, false));
        box.addView(line);
    }

    /** The built-in occasion on that exact day, or one of their own saved occasions, or "". */
    private String occasionOn(int day) {
        List<Occasions.Event> upcoming = Occasions.upcoming(day, adjust, Settings.country(this), 6);
        for (int i = 0; i < upcoming.size(); i++) {
            if (upcoming.get(i).dayNumber == day) return upcoming.get(i).name(ar);
        }
        try {
            for (PersonalEntries.Entry entry : PersonalStore.all(this)) {
                Set<Integer> days = new HashSet<Integer>();
                PersonalEntries.collectInRange(entry, day, day + 1, adjust, days);
                if (days.contains(Integer.valueOf(day))) return entry.name;
            }
        } catch (Throwable ignored) {
            // a damaged entry must not break the day view
        }
        return "";
    }

    /** Week or day view: the same days, one row each, with that day's events. */
    private void renderList() {
        gridBox.removeAllViews();
        int from;
        int to;
        if (viewMode == 1) {
            from = Week.startOfWeek(selectedReal, Settings.firstDay(this));
            to = from + 7;
        } else {
            from = selectedReal;
            to = selectedReal + 1;
        }
        java.util.Map<Integer, List<String>> byDay = new java.util.HashMap<Integer, List<String>>();
        try {
            if (Settings.showEvents(this) && HijriCalendarSync.hasRead(this)) {
                for (int day = from; day < to; day++) {
                    for (CalendarReader.Event event : CalendarCache.onDay(day)) {
                        List<String> list = byDay.get(Integer.valueOf(day));
                        if (list == null) {
                            list = new ArrayList<String>();
                            byDay.put(Integer.valueOf(day), list);
                        }
                        String label = event.title;
                        if (!event.allDay) {
                            java.util.Calendar clock = java.util.Calendar.getInstance();
                            clock.setTimeInMillis(event.startMillis);
                            label = Numerals.apply(String.format("%02d:%02d", clock.get(java.util.Calendar.HOUR_OF_DAY),
                                    clock.get(java.util.Calendar.MINUTE))) + "  " + event.title;
                        }
                        list.add(label);
                    }
                }
            }
        } catch (Throwable ignored) {
            // no events to show
        }

        for (int day = from; day < to; day++) {
            final int realDay = day;
            int[] h = HijriCal.fromDayNumber(day + adjust);
            int[] g = HijriCal.dayNumberToGreg(day);
            boolean isToday = day == todayReal;

            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.VERTICAL);
            row.setPadding(dp(6), dp(9), dp(6), dp(9));
            if (isToday) row.setBackground(round(TEAL_WASH, 12, TEAL, 1));
            else if (day == selectedReal) row.setBackground(round(TEAL_WASH, 12, 0, 0));

            LinearLayout line = new LinearLayout(this);
            line.setOrientation(LinearLayout.HORIZONTAL);
            line.setGravity(Gravity.CENTER_VERTICAL);
            line.addView(text(HijriCal.weekdayName(day, ar), 13, isToday ? TEAL : INK, true),
                    new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            String right = h == null ? HijriCal.formatGreg(g, ar)
                    : HijriCal.formatHijri(h, ar) + Phrases.mid(ar) + HijriCal.formatGreg(g, ar);
            line.addView(text(right, 11, INK3, false));
            row.addView(line);

            List<String> events = byDay.get(day);
            if (events != null) {
                for (int i = 0; i < Math.min(events.size(), 3); i++) {
                    TextView item = text(events.get(i), 12, INK2, false);
                    item.setPadding(dp(2), dp(4), 0, 0);
                    row.addView(item);
                }
                if (events.size() > 3) {
                    row.addView(text(Numerals.apply(t("و" + (events.size() - 3) + " كمان", "+" + (events.size() - 3) + " more")),
                            11, INK3, false));
                }
            }
            row.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    selectedReal = realDay;
                    renderMonth();
                }
            });
            gridBox.addView(row);
        }
        if (viewMode == 2) gridBox.addView(dayDetail(from));
        int[] g = HijriCal.dayNumberToGreg(selectedReal);
        int[] sh = HijriCal.fromDayNumber(selectedReal + adjust);
        selectedInfo.setText(sh == null ? HijriCal.formatGreg(g, ar)
                : HijriCal.weekdayName(selectedReal, ar) + " " + HijriCal.formatHijri(sh, ar)
                + Phrases.mid(ar) + HijriCal.formatGreg(g, ar));
    }


    private void setDirection(boolean toGregorian) {
        hijriToGreg = toGregorian;
        tabHijri.setTextColor(toGregorian ? TEAL_TEXT : INK2);
        tabHijri.setTypeface(Fonts.of(this, toGregorian, Settings.weight(this), style));
        tabGreg.setTextColor(toGregorian ? INK2 : TEAL_TEXT);
        tabGreg.setTypeface(Fonts.of(this, !toGregorian, Settings.weight(this), style));
        fillInputsFromToday();
        updateConverter();
    }

    private void initConverterValues() {
        setMonths(HijriCal.HIJRI_MONTHS, HijriCal.HIJRI_MONTHS_EN);
        monthSpin.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                if (!updatingInputs) updateConverter();
            }
            public void onNothingSelected(AdapterView<?> parent) { }
        });
        TextWatcher watcher = new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            public void onTextChanged(CharSequence s, int a, int b, int c) { }
            public void afterTextChanged(Editable s) {
                if (!updatingInputs) updateConverter();
            }
        };
        dayInput.addTextChangedListener(watcher);
        yearInput.addTextChangedListener(watcher);
        fillInputsFromToday();
    }

    private void fillInputsFromToday() {
        updatingInputs = true;
        int[] h = HijriCal.fromDayNumber(todayReal + adjust);
        int[] g = HijriCal.dayNumberToGreg(todayReal);
        if (hijriToGreg) {
            setMonths(HijriCal.HIJRI_MONTHS, HijriCal.HIJRI_MONTHS_EN);
            dayInput.setText(Numerals.apply(String.valueOf(h[2])));
            yearInput.setText(Numerals.apply(String.valueOf(h[0])));
            monthSpin.setSelection(h[1] - 1);
        } else {
            setMonths(HijriCal.GREG_MONTHS, HijriCal.GREG_MONTHS_EN);
            dayInput.setText(Numerals.apply(String.valueOf(g[2])));
            yearInput.setText(Numerals.apply(String.valueOf(g[0])));
            monthSpin.setSelection(g[1] - 1);
        }
        updatingInputs = false;
    }

    private void setMonths(String[] arabic, String[] english) {
        monthSpin.setAdapter(styledAdapter(ar ? arabic : english));
    }

    /**
     * A spinner adapter that paints its text in the app's own colour, in the field and in the
     * popup. The platform's spinner item uses the theme's secondary text colour, which is why
     * the month used to read grey while the day and the year beside it read bright, and the
     * platform's popup background is light even in the dark theme.
     */
    private ArrayAdapter<String> styledAdapter(String[] labels) {
        ArrayAdapter<String> adapter = new ArrayAdapter<String>(this, R.layout.month_item, labels) {
            @Override
            public View getView(int position, View convertView, ViewGroup parent) {
                TextView view = (TextView) super.getView(position, convertView, parent);
                styleSpinnerText(view, false);
                return view;
            }
            @Override
            public View getDropDownView(int position, View convertView, ViewGroup parent) {
                TextView view = (TextView) super.getDropDownView(position, convertView, parent);
                styleSpinnerText(view, true);
                return view;
            }
        };
        adapter.setDropDownViewResource(R.layout.month_dropdown_item);
        return adapter;
    }

    private void styleSpinnerText(TextView view, boolean inPopup) {
        view.setTextColor(INK);
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        view.setGravity(Gravity.CENTER);
        view.setSingleLine(true);
        view.setEllipsize(android.text.TextUtils.TruncateAt.END);
        view.setBackgroundColor(inPopup ? CARD : Color.TRANSPARENT);
    }

    private void updateConverter() {
        try {
        int day = parseInt(dayInput.getText().toString());
        int year = parseInt(yearInput.getText().toString());
        int month = monthSpin.getSelectedItemPosition() + 1;
        // the text variant of the accent, not the fill colour: TEAL as small text on the light
        // theme lands at 4.3:1, and this is the same accent at 5.2:1
        convResult.setTextColor(TEAL_TEXT);

        if (day < 1 || year < 1 || month < 1) {
            convResult.setTextColor(INK3);
            convResult.setText(t("اكتب اليوم والسنة", "Enter a day and a year"));
            return;
        }

        if (hijriToGreg) {
            if (!HijriCal.inRange(year)) {
                convResult.setTextColor(RED);
                convResult.setText(t("السنة برا المدى (" + Numerals.apply("1400") + " إلى " + Numerals.apply("1500") + " هـ)",
                        "Year outside the range (1400 to 1500 AH)"));
                return;
            }
            int max = HijriCal.monthLength(year, month);
            if (day > max) {
                convResult.setTextColor(RED);
                convResult.setText(t(Numerals.apply("الشهر ده " + max + " يوم بس"), "That month has only " + max + " days"));
                return;
            }
            int realDay = HijriCal.toDayNumber(year, month, day) - adjust;
            int[] g = HijriCal.dayNumberToGreg(realDay);
            convResult.setText(HijriCal.weekdayName(realDay, ar) + " "
                    + HijriCal.formatGreg(g, ar) + t(" م", " CE"));
        } else {
            int[] back = HijriCal.dayNumberToGreg(HijriCal.gregToDayNumber(year, month, day));
            if (back[0] != year || back[1] != month || back[2] != day) {
                convResult.setTextColor(RED);
                convResult.setText(t("التاريخ الميلادي مش صحيح", "That Gregorian date does not exist"));
                return;
            }
            int realDay = HijriCal.gregToDayNumber(year, month, day);
            int[] h = HijriCal.fromDayNumber(realDay + adjust);
            if (h == null) {
                convResult.setTextColor(RED);
                convResult.setText(t("التاريخ برا المدى المدعوم (" + Numerals.apply("1979") + " إلى " + Numerals.apply("2077") + ")",
                        "Date outside the supported range (1979 to 2077)"));
                return;
            }
            convResult.setText(HijriCal.weekdayName(realDay, ar) + " " + HijriCal.formatHijri(h, ar));
        }
        } catch (Throwable error) {
            if (convResult != null) {
                convResult.setTextColor(RED);
                convResult.setText("تعذر تحويل التاريخ");
            }
        }
    }

    /**
     * An icon from the app's own set, tinted and sized in dp. Every icon in the app comes through
     * here or its twin in SettingsActivity, so they are all drawn on the same 24 grid at the same
     * optical weight - no text glyphs standing in for a mark.
     */
    private ImageView glyph(int res, int sizeDp, int tint) {
        ImageView view = new ImageView(this);
        view.setImageResource(res);
        view.setColorFilter(tint);
        view.setLayoutParams(new LinearLayout.LayoutParams(dp(sizeDp), dp(sizeDp)));
        return view;
    }

    private TextView navButton(String label, View.OnClickListener click) {
        TextView t = text(label, 12, INK, false);
        t.setGravity(Gravity.CENTER);
        t.setBackground(round(FIELD, 10, 0, 0));
        t.setPadding(dp(6), dp(9), dp(6), dp(9));
        t.setOnClickListener(click);
        return t;
    }

    private LinearLayout card() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(round(CARD, 20, 0, 0));
        card.setPadding(dp(16), dp(16), dp(16), dp(16));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(12);
        card.setLayoutParams(lp);
        return card;
    }

    private View labeled(String label, View field) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        TextView l = text(label, 10, INK3, false);
        l.setPadding(dp(2), 0, dp(2), dp(4));
        box.addView(l);
        box.addView(field, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(44)));
        return box;
    }

    /** Keeps a number field in the chosen numeral style, including digits typed on the keyboard. */
    private void keepNumerals(final EditText field) {
        field.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            public void onTextChanged(CharSequence s, int start, int before, int count) { }
            public void afterTextChanged(Editable s) {
                if (!Numerals.isArabicIndic()) return;
                String typed = s.toString();
                String shown = Numerals.apply(typed);
                if (shown.equals(typed)) return;
                field.setText(shown);
                field.setSelection(shown.length());
            }
        });
    }

    private EditText numberField() {
        EditText e = new EditText(this);
        e.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        e.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        e.setTextColor(INK);
        e.setGravity(Gravity.CENTER);
        e.setBackground(round(FIELD, 10, 0, 0));
        e.setSingleLine(true);
        e.setPadding(0, 0, 0, 0);
        return e;
    }

    private View rule() {
        View v = new View(this);
        v.setBackgroundColor(HAIR);
        v.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1)));
        return v;
    }

    private TextView text(String value, int sizeSp, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(value);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, Layouts.scaled(sizeSp, widthDp));
        t.setTextColor(color);
        int weight = Settings.weight(this);
        t.setTypeface(Fonts.ofText(this, value, bold, weight, style));
        t.setTextDirection(ar ? View.TEXT_DIRECTION_RTL : View.TEXT_DIRECTION_LTR);
        return t;
    }

    private LinearLayout.LayoutParams weightParams(int weight, int height) {
        return new LinearLayout.LayoutParams(0, height, weight);
    }

    private LinearLayout.LayoutParams navParams() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp.setMargins(dp(3), 0, dp(3), 0);
        return lp;
    }

    private GradientDrawable oval(int color) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setShape(GradientDrawable.OVAL);
        drawable.setColor(color);
        return drawable;
    }

    private GradientDrawable ovalLine(int fill, int strokeColor, int strokeDp) {
        GradientDrawable drawable = oval(fill);
        drawable.setStroke(dp(strokeDp), strokeColor);
        return drawable;
    }

    private GradientDrawable round(int color, int radiusDp, int strokeColor, int strokeDp) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(radiusDp));
        if (strokeDp > 0) d.setStroke(dp(strokeDp), strokeColor);
        return d;
    }

    private int dp(int value) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value,
                getResources().getDisplayMetrics());
    }

    private int parseInt(String s) {
        try {
            return Numerals.parse(s, -1);
        } catch (Exception e) {
            return -1;
        }
    }
}
