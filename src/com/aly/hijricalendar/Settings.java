package com.aly.hijricalendar;

import android.content.Context;
import android.content.SharedPreferences;

/** Two global preferences: interface language and the moon-sighting adjustment in days. */
public final class Settings {

    private static final String FILE = "hijri_settings";
    private static final String KEY_LANG = "lang";
    private static final String KEY_ADJUST = "adjust";
    private static final String KEY_STYLE = "style";
    private static final String KEY_COUNTRY = "country";
    private static final String KEY_SYNC = "sync_calendar";
    private static final String KEY_EVENTS = "show_events";
    private static final String KEY_THEME = "theme";
    private static final String KEY_HIDDEN = "hidden_calendars";
    private static final String KEY_NUMERALS = "numerals";
    private static final String KEY_WEIGHT = "weight";
    private static final String KEY_FONT = "font_pair";
    private static final String KEY_GEN = "generation";
    private static final String KEY_CHANGED_AT = "changed_at";
    private static final String KEY_ACCOUNT = "account_name";
    private static final String KEY_ACCOUNT_ASKED = "account_asked";
    private static final String KEY_SYNC_AT = "last_sync_at";
    private static final String KEY_REMINDERS = "reminders_on";
    private static final String KEY_LEAD = "reminder_lead";
    private static final String KEY_HOUR = "reminder_hour";
    private static final String KEY_MINUTE = "reminder_minute";
    private static final String KEY_LEADS = "occasion_leads";
    private static final String KEY_REMINDERS_FIRED = "reminders_fired";
    private static final String KEY_REMINDERS_ON_AT = "reminders_on_at";
    private static final String KEY_NOTIF_ASKED = "notification_asked";
    private static final String KEY_SYNC_STATE = "sync_state";
    private static final String KEY_SYNC_REASON = "sync_reason";
    private static final String KEY_WRITE_CONFIRMED = "write_confirmed";
    private static final String KEY_BACKUP_AT = "backup_at";
    private static final String KEY_BACKUP_FOLDER = "backup_folder";
    private static final String KEY_COUNTRY_ASKED = "country_asked";
    private static final String KEY_CLOUD_STATE = "cloud_state";
    private static final String KEY_CLOUD_REASON = "cloud_reason";
    private static final String KEY_CLOUD_AT = "cloud_at";
    private static final String KEY_CLOUD_ACCOUNT = "cloud_account";
    private static final String KEY_CLOUD_FILE = "cloud_file";
    private static final String KEY_RESTORE_DISMISSED_AT = "restore_dismissed_at";
    private static final String KEY_CALENDAR_WRITE = "calendar_write";
    private static final String KEY_FIRST_DAY = "first_day";
    private static final String KEY_UPDATE_ON = "update_check";
    private static final String KEY_UPDATE_AT = "update_checked_at";
    private static final String KEY_UPDATE_CHECKED_VERSION = "update_checked_version";
    private static final String KEY_UPDATE_OFFERED = "update_offered";
    private static final String KEY_UPDATE_OFFERED_LINK = "update_offered_link";
    private static final String KEY_UPDATE_OFFERED_ASSET = "update_offered_asset";

    private Settings() {}

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }

    /** true = Arabic (the default), false = English. */
    public static boolean isArabic(Context context) {
        return !"en".equals(prefs(context).getString(KEY_LANG, "ar"));
    }

    public static void setArabic(Context context, boolean arabic) {
        prefs(context).edit().putString(KEY_LANG, arabic ? "ar" : "en").apply();
        bump(context);
    }

    /** Days to shift the calculated Umm al-Qura date: -1, 0 or +1. */
    public static int adjust(Context context) {
        int value = prefs(context).getInt(KEY_ADJUST, 0);
        return Math.max(-1, Math.min(1, value));
    }

    public static void setAdjust(Context context, int days) {
        prefs(context).edit().putInt(KEY_ADJUST, Math.max(-1, Math.min(1, days))).apply();
        bump(context);
    }

    /** Font style: 0 clear, 1 light, 2 naskh. */
    public static int style(Context context) {
        int value = prefs(context).getInt(KEY_STYLE, 0);
        return Math.max(0, Math.min(2, value));
    }

    public static void setStyle(Context context, int style) {
        prefs(context).edit().putInt(KEY_STYLE, Math.max(0, Math.min(2, style))).apply();
        bump(context);
    }

    /** Two-letter country code detected from location, or "" when we do not know it. */
    public static String country(Context context) {
        return prefs(context).getString(KEY_COUNTRY, "");
    }

    public static void setCountry(Context context, String code) {
        prefs(context).edit().putString(KEY_COUNTRY, code == null ? "" : code).apply();
        bump(context);
    }

    public static boolean syncCalendar(Context context) {
        return prefs(context).getBoolean(KEY_SYNC, false);
    }

    public static void setSyncCalendar(Context context, boolean on) {
        prefs(context).edit().putBoolean(KEY_SYNC, on).apply();
        bump(context);
    }

    /**
     * Whether the app may write anything into the phone's calendar at all.
     *
     * Off by default, and it is the master switch: while it is off nothing is written, nothing is
     * read back to check a write, no permission is asked for, and no failure is reported. The
     * occasion calendar and the Hijri dates both live behind it, because writing to a calendar is
     * a thing the user asks for, not a thing the app does on its own.
     */
    public static boolean calendarWrite(Context context) {
        return prefs(context).getBoolean(KEY_CALENDAR_WRITE, false);
    }

    public static void setCalendarWrite(Context context, boolean on) {
        prefs(context).edit().putBoolean(KEY_CALENDAR_WRITE, on).apply();
        bump(context);
    }

    public static boolean showEvents(Context context) {
        return prefs(context).getBoolean(KEY_EVENTS, false);
    }

    public static void setShowEvents(Context context, boolean on) {
        prefs(context).edit().putBoolean(KEY_EVENTS, on).apply();
        bump(context);
    }

    /** Theme: 0 light, 1 dark, 2 follow the phone, 3 pure black. */
    public static int theme(Context context) {
        int value = prefs(context).getInt(KEY_THEME, 2);
        return Math.max(0, Math.min(3, value));
    }

    public static void setTheme(Context context, int theme) {
        prefs(context).edit().putInt(KEY_THEME, Math.max(0, Math.min(3, theme))).apply();
        bump(context);
    }

    /** Calendar ids the user has hidden from the app. Empty means show everything. */
    public static java.util.List<Long> hiddenCalendars(Context context) {
        java.util.List<Long> ids = new java.util.ArrayList<Long>();
        String raw = prefs(context).getString(KEY_HIDDEN, "");
        if (raw == null) return ids;
        for (String part : raw.split(",")) {
            try {
                if (part.trim().length() > 0) ids.add(Long.parseLong(part.trim()));
            } catch (Throwable ignored) {
                // ignore a damaged entry
            }
        }
        return ids;
    }

    public static void toggleCalendar(Context context, long id) {
        java.util.List<Long> ids = hiddenCalendars(context);
        if (ids.contains(Long.valueOf(id))) ids.remove(Long.valueOf(id));
        else ids.add(Long.valueOf(id));
        StringBuilder out = new StringBuilder();
        for (Long value : ids) {
            if (out.length() > 0) out.append(',');
            out.append(value);
        }
        prefs(context).edit().putString(KEY_HIDDEN, out.toString()).apply();
    }

    /**
     * Numeral choice in Arabic: 0 Arabic-Indic (the default), 1 Western. English is always Western,
     * so this only decides anything while the app language is Arabic. An older stored "auto" reads
     * as Arabic-Indic, which is what auto did in an Arabic app anyway.
     */
    public static int numeralStyle(Context context) {
        String value = prefs(context).getString(KEY_NUMERALS, "indic");
        return "western".equals(value) ? 1 : 0;
    }

    public static void setNumeralStyle(Context context, int style) {
        prefs(context).edit().putString(KEY_NUMERALS, style == 1 ? "western" : "indic").apply();
        Numerals.setArabicIndic(arabicIndic(context));
        bump(context);
    }

    /** Whether the app checks for a newer version. On by default: it is one request a day. */
    public static boolean updateCheck(Context context) {
        return prefs(context).getBoolean(KEY_UPDATE_ON, true);
    }

    public static void setUpdateCheck(Context context, boolean on) {
        prefs(context).edit().putBoolean(KEY_UPDATE_ON, on).apply();
    }

    /** When the last check finished, in wall-clock milliseconds, or 0 for never. */
    public static long updateCheckedAt(Context context) {
        return prefs(context).getLong(KEY_UPDATE_AT, 0L);
    }

    public static void setUpdateCheckedAt(Context context, long at) {
        prefs(context).edit().putLong(KEY_UPDATE_AT, at).apply();
    }

    /**
     * The version that was installed when the last check finished. A different version means a new
     * build, and a new build looks for an update on its first open rather than waiting out the day
     * the version before it had already spent: otherwise an install right after an update stays
     * silent until tomorrow.
     */
    public static String updateCheckedVersion(Context context) {
        String version = prefs(context).getString(KEY_UPDATE_CHECKED_VERSION, "");
        return version == null ? "" : version;
    }

    public static void setUpdateCheckedVersion(Context context, String version) {
        prefs(context).edit().putString(KEY_UPDATE_CHECKED_VERSION,
                version == null ? "" : version).apply();
    }

    /**
     * The version the last check found and nobody has answered yet, or "" when there is none.
     *
     * A notice on screen is a dialog, and a dialog dies with the activity that showed it. Every
     * screen here rebuilds itself for its own reasons, so the finding is kept here until one of
     * the two answers clears it: that way a rebuild cannot swallow the notice and leave him with
     * an update he never hears about.
     */
    public static String updateOffered(Context context) {
        String version = prefs(context).getString(KEY_UPDATE_OFFERED, "");
        return version == null ? "" : version;
    }

    /** The page that version was offered with, or "" when the answer carried no link of its own. */
    public static String updateOfferedLink(Context context) {
        String link = prefs(context).getString(KEY_UPDATE_OFFERED_LINK, "");
        return link == null ? "" : link;
    }

    /**
     * The APK the offer came with, so "update now" can fetch it instead of sending him to a page.
     * Empty when the answer carried no asset, and the notice then falls back to the release page.
     */
    public static String updateOfferedAsset(Context context) {
        String asset = prefs(context).getString(KEY_UPDATE_OFFERED_ASSET, "");
        return asset == null ? "" : asset;
    }

    public static void setUpdateOffered(Context context, String version, String link, String asset) {
        prefs(context).edit()
                .putString(KEY_UPDATE_OFFERED, version == null ? "" : version)
                .putString(KEY_UPDATE_OFFERED_LINK, link == null ? "" : link)
                .putString(KEY_UPDATE_OFFERED_ASSET, asset == null ? "" : asset)
                .apply();
    }

    /** Called once he has answered the notice either way, so it is not shown again. */
    public static void clearUpdateOffered(Context context) {
        prefs(context).edit().remove(KEY_UPDATE_OFFERED).remove(KEY_UPDATE_OFFERED_LINK)
                .remove(KEY_UPDATE_OFFERED_ASSET).apply();
    }

    /**
     * The words he wrote on a built-in occasion's card, or "" when he never changed them. Keyed by
     * the occasion and, for a country's occasion, the country, so Egypt's national greeting is not
     * used for another country's.
     */
    public static String builtInGreeting(Context context, String key) {
        String value = prefs(context).getString("greeting_" + key, "");
        return value == null ? "" : value;
    }

    public static void setBuiltInGreeting(Context context, String key, String greeting) {
        prefs(context).edit().putString("greeting_" + key, greeting == null ? "" : greeting).apply();
    }

    /** Which weekday the week starts on, Sunday being 0. Saturday unless he says otherwise. */
    public static int firstDay(Context context) {
        int day = prefs(context).getInt(KEY_FIRST_DAY, Week.DEFAULT_FIRST);
        return day < 0 || day > 6 ? Week.DEFAULT_FIRST : day;
    }

    public static void setFirstDay(Context context, int day) {
        prefs(context).edit().putInt(KEY_FIRST_DAY, Week.normalise(day)).apply();
    }

    /** Whether digits are drawn Arabic-Indic right now: Arabic language with the Arabic choice. */
    public static boolean arabicIndic(Context context) {
        return isArabic(context) && numeralStyle(context) == 0;
    }

    /** Font weight: 0 normal, 1 medium (the default), 2 bold. */
    public static int weight(Context context) {
        int value = prefs(context).getInt(KEY_WEIGHT, 1);
        return Math.max(0, Math.min(2, value));
    }

    /**
     * Which bundled font pairing the whole app is drawn in: 0 Plex, 1 Noto (the default),
     * 2 Almarai, 3 Public Sans + Almarai. See Fonts for what each one is.
     */
    public static int fontPair(Context context) {
        return Fonts.clampPair(prefs(context).getInt(KEY_FONT, Fonts.PAIR_NOTO));
    }

    public static void setFontPair(Context context, int pair) {
        prefs(context).edit().putInt(KEY_FONT, Fonts.clampPair(pair)).apply();
        bump(context);
    }

    public static void setWeight(Context context, int weight) {
        prefs(context).edit().putInt(KEY_WEIGHT, Math.max(0, Math.min(2, weight))).apply();
        bump(context);
    }

    /**
     * The Google account the user picked for the app's calendars, or "" when they never
     * picked one. An empty value with two accounts on the phone means the app must ask.
     */
    public static String account(Context context) {
        String value = prefs(context).getString(KEY_ACCOUNT, "");
        return value == null ? "" : value.trim();
    }

    /** Stores the account and rebuilds the screens, because the status line names it. */
    public static void setAccount(Context context, String account) {
        prefs(context).edit().putString(KEY_ACCOUNT, account == null ? "" : account.trim()).apply();
        bump(context);
    }

    /**
     * Stores the only account on the phone without rebuilding anything: nothing the user sees
     * changes, because with one account there was never a question to answer.
     */
    public static void setAccountQuiet(Context context, String account) {
        prefs(context).edit().putString(KEY_ACCOUNT, account == null ? "" : account.trim()).apply();
    }

    /** Whether the account picker has already been put in front of the user once. */
    public static boolean accountAsked(Context context) {
        return prefs(context).getBoolean(KEY_ACCOUNT_ASKED, false);
    }

    public static void setAccountAsked(Context context, boolean asked) {
        prefs(context).edit().putBoolean(KEY_ACCOUNT_ASKED, asked).apply();
    }

    /** When a sync last finished successfully, or 0 when it never has. Not a setting: no bump. */
    public static long lastSyncAt(Context context) {
        return prefs(context).getLong(KEY_SYNC_AT, 0L);
    }

    public static void setLastSyncAt(Context context, long millis) {
        prefs(context).edit().putLong(KEY_SYNC_AT, millis).apply();
    }

    /** Whether reminders are switched on at all. */
    public static boolean remindersOn(Context context) {
        return prefs(context).getBoolean(KEY_REMINDERS, false);
    }

    /** The reminders already delivered, as tokens from {@link ReminderLedger}. */
    public static String remindersFired(Context context) {
        return prefs(context).getString(KEY_REMINDERS_FIRED, "");
    }

    public static void setRemindersFired(Context context, String ledger) {
        prefs(context).edit().putString(KEY_REMINDERS_FIRED, ledger == null ? "" : ledger).apply();
    }

    public static void setRemindersOn(Context context, boolean on) {
        SharedPreferences.Editor edit = prefs(context).edit().putBoolean(KEY_REMINDERS, on);
        if (on) edit.putLong(KEY_REMINDERS_ON_AT, System.currentTimeMillis());
        edit.apply();
        bump(context);
    }

    /**
     * When reminders were last switched on. The catch-up never reaches back past this, so turning
     * reminders on does not report days that were never armed in the first place.
     */
    public static long remindersOnAt(Context context) {
        return prefs(context).getLong(KEY_REMINDERS_ON_AT, 0L);
    }

    /** How many days before an occasion the reminder comes, unless that occasion says otherwise. */
    public static int reminderLead(Context context) {
        return Reminders.saneLead(prefs(context).getInt(KEY_LEAD, 1));
    }

    public static void setReminderLead(Context context, int days) {
        prefs(context).edit().putInt(KEY_LEAD, Reminders.saneLead(days)).apply();
        bump(context);
    }

    /** The hour and minute reminders arrive, in the phone's own time. Default 09:00. */
    public static int reminderHour(Context context) {
        return Math.max(0, Math.min(23, prefs(context).getInt(KEY_HOUR, 9)));
    }

    public static int reminderMinute(Context context) {
        return Math.max(0, Math.min(59, prefs(context).getInt(KEY_MINUTE, 0)));
    }

    public static void setReminderTime(Context context, int hour, int minute) {
        prefs(context).edit().putInt(KEY_HOUR, Math.max(0, Math.min(23, hour)))
                .putInt(KEY_MINUTE, Math.max(0, Math.min(59, minute))).apply();
        bump(context);
    }

    /** The per-occasion lead list exactly as stored, so a backup can carry it and put it back. */
    public static String occasionLeadsRaw(Context context) {
        String value = prefs(context).getString(KEY_LEADS, "");
        return value == null ? "" : value;
    }

    public static void setOccasionLeadsRaw(Context context, String raw) {
        prefs(context).edit().putString(KEY_LEADS, raw == null ? "" : raw).apply();
        bump(context);
    }

    /** One occasion's own lead time, or -1 to follow the global setting. */
    public static int occasionLead(Context context, String id) {
        String raw = prefs(context).getString(KEY_LEADS, "");
        if (raw == null || raw.length() == 0 || id == null) return -1;
        for (String part : raw.split(",")) {
            int colon = part.indexOf(':');
            if (colon <= 0) continue;
            if (!id.equals(part.substring(0, colon))) continue;
            try {
                return Reminders.saneLead(Integer.parseInt(part.substring(colon + 1).trim()));
            } catch (Throwable ignored) {
                return -1;
            }
        }
        return -1;
    }

    /** Stores one occasion's lead, or removes it when days is negative. */
    public static void setOccasionLead(Context context, String id, int days) {
        if (id == null || id.length() == 0) return;
        StringBuilder out = new StringBuilder();
        String raw = prefs(context).getString(KEY_LEADS, "");
        if (raw != null) {
            for (String part : raw.split(",")) {
                int colon = part.indexOf(':');
                if (colon <= 0) continue;
                if (id.equals(part.substring(0, colon))) continue;
                if (out.length() > 0) out.append(',');
                out.append(part.trim());
            }
        }
        if (days >= 0) {
            if (out.length() > 0) out.append(',');
            out.append(id).append(':').append(Reminders.saneLead(days));
        }
        prefs(context).edit().putString(KEY_LEADS, out.toString()).apply();
        bump(context);
    }

    /** Whether the notification permission has already been asked for once. */
    public static boolean notificationAsked(Context context) {
        return prefs(context).getBoolean(KEY_NOTIF_ASKED, false);
    }

    public static void setNotificationAsked(Context context, boolean asked) {
        prefs(context).edit().putBoolean(KEY_NOTIF_ASKED, asked).apply();
    }

    /**
     * What the app last observed about the calendar it writes: one of the SyncTruth states, and
     * the provider's own words when the attempt failed. Not a setting, so no bump.
     */
    public static int syncState(Context context) {
        return prefs(context).getInt(KEY_SYNC_STATE, SyncTruth.NOT_TRIED);
    }

    public static void setSyncState(Context context, int state) {
        prefs(context).edit().putInt(KEY_SYNC_STATE, state).apply();
    }

    /** The provider's reason for the last failed attempt, or "" when there is none. */
    public static String syncReason(Context context) {
        String value = prefs(context).getString(KEY_SYNC_REASON, "");
        return value == null ? "" : value;
    }

    public static void setSyncReason(Context context, String reason) {
        prefs(context).edit().putString(KEY_SYNC_REASON, reason == null ? "" : reason).apply();
    }

    /** Whether the user has seen and accepted the exact number of events a sync would create. */
    public static boolean writeConfirmed(Context context) {
        return prefs(context).getBoolean(KEY_WRITE_CONFIRMED, false);
    }

    public static void setWriteConfirmed(Context context, boolean confirmed) {
        prefs(context).edit().putBoolean(KEY_WRITE_CONFIRMED, confirmed).apply();
    }

    /** When the occasions file was last written, or 0 when it never has been. */
    public static long backupAt(Context context) {
        return prefs(context).getLong(KEY_BACKUP_AT, 0L);
    }

    public static void setBackupAt(Context context, long millis) {
        prefs(context).edit().putLong(KEY_BACKUP_AT, millis).apply();
    }

    /** The folder the user picked for the backup file, as a persisted tree uri, or "". */
    public static String backupFolder(Context context) {
        String value = prefs(context).getString(KEY_BACKUP_FOLDER, "");
        return value == null ? "" : value;
    }

    public static void setBackupFolder(Context context, String uri) {
        prefs(context).edit().putString(KEY_BACKUP_FOLDER, uri == null ? "" : uri).apply();
    }

    /** Whether the country question has been put to the user once already. */
    public static boolean countryAsked(Context context) {
        return prefs(context).getBoolean(KEY_COUNTRY_ASKED, false);
    }

    public static void setCountryAsked(Context context, boolean asked) {
        prefs(context).edit().putBoolean(KEY_COUNTRY_ASKED, asked).apply();
    }

    /**
     * How the account backup is doing: one of the CloudSync states, the provider's or Google's
     * own words when the last attempt failed, and when it last succeeded. Not settings: no bump.
     */
    public static int cloudState(Context context) {
        return prefs(context).getInt(KEY_CLOUD_STATE, 0);
    }

    public static void setCloudState(Context context, int state) {
        prefs(context).edit().putInt(KEY_CLOUD_STATE, state).apply();
    }

    public static String cloudReason(Context context) {
        String value = prefs(context).getString(KEY_CLOUD_REASON, "");
        return value == null ? "" : value;
    }

    public static void setCloudReason(Context context, String reason) {
        prefs(context).edit().putString(KEY_CLOUD_REASON, reason == null ? "" : reason).apply();
    }

    public static long cloudAt(Context context) {
        return prefs(context).getLong(KEY_CLOUD_AT, 0L);
    }

    public static void setCloudAt(Context context, long millis) {
        prefs(context).edit().putLong(KEY_CLOUD_AT, millis).apply();
    }

    /** The account the user chose to keep the backup on, or "" when they never chose one. */
    public static String cloudAccount(Context context) {
        String value = prefs(context).getString(KEY_CLOUD_ACCOUNT, "");
        return value == null ? "" : value;
    }

    public static void setCloudAccount(Context context, String account) {
        prefs(context).edit().putString(KEY_CLOUD_ACCOUNT, account == null ? "" : account).apply();
    }

    /** The Drive file id of the backup, once it exists. */
    public static String cloudFile(Context context) {
        String value = prefs(context).getString(KEY_CLOUD_FILE, "");
        return value == null ? "" : value;
    }

    public static void setCloudFile(Context context, String fileId) {
        prefs(context).edit().putString(KEY_CLOUD_FILE, fileId == null ? "" : fileId).apply();
    }

    /**
     * When the restore offer was last dismissed, or 0 when it never was.
     *
     * The offer used to come back on every launch, because the only thing that suppressed it was
     * a field in the activity. This is what makes "Later" mean later.
     */
    public static long restoreDismissedAt(Context context) {
        return prefs(context).getLong(KEY_RESTORE_DISMISSED_AT, 0L);
    }

    public static void setRestoreDismissedAt(Context context, long millis) {
        prefs(context).edit().putLong(KEY_RESTORE_DISMISSED_AT, millis).apply();
    }

    /** Counts how many times a setting changed, so a screen can tell it is stale. */
    public static int generation(Context context) {
        return prefs(context).getInt(KEY_GEN, 0);
    }

    private static void bump(Context context) {
        prefs(context).edit()
                .putInt(KEY_GEN, generation(context) + 1)
                .putLong(KEY_CHANGED_AT, System.currentTimeMillis())
                .apply();
    }

    /**
     * When a setting was last changed on this phone. A restore compares the file's write time
     * against this, so an older file cannot roll his theme, language or reminder time back.
     */
    public static long changedAt(Context context) {
        return prefs(context).getLong(KEY_CHANGED_AT, 0L);
    }

    public static void setChangedAt(Context context, long millis) {
        prefs(context).edit().putLong(KEY_CHANGED_AT, millis).apply();
    }

    /** Today as an epoch day number in the phone's own timezone. */
    public static int todayReal() {
        java.util.Calendar now = java.util.Calendar.getInstance();
        return HijriCal.gregToDayNumber(now.get(java.util.Calendar.YEAR),
                now.get(java.util.Calendar.MONTH) + 1, now.get(java.util.Calendar.DAY_OF_MONTH));
    }

    /** The Hijri date the app should show for a real day, after the adjustment. */
    public static int[] hijriOn(int realDay, int adjust) {
        return HijriCal.fromDayNumber(realDay + adjust);
    }
}
