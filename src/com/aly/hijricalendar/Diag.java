package com.aly.hijricalendar;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.List;

/**
 * The last few failures, kept on the phone so a broken screen can be described instead of
 * guessed at.
 *
 * It is deliberately its own preference file, so it is never part of the backup, and it holds
 * class names, messages and stack frames only. The user's occasion names are scrubbed out before
 * anything is stored, the message is capped, and nothing here is sent anywhere: the screen shows
 * it, and it leaves the phone only if the user taps copy.
 */
public final class Diag {

    private static final String PREFS = "hijri_diag";
    private static final String KEY = "errors";
    private static final String SEPARATOR = "\n#entry#\n";
    private static final int MAX_ENTRIES = 3;
    private static final int MAX_CHARS = 8000;
    private static final int MAX_MESSAGE = 300;
    private static final int MAX_FRAMES = 12;

    public static final class Entry {
        public final long at;
        public final String doing;
        public final String text;

        Entry(long at, String doing, String text) {
            this.at = at;
            this.doing = doing;
            this.text = text;
        }
    }

    private Diag() {}

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    /** Records a failure. Never throws: a diagnostics path that can fail is worse than none. */
    public static void record(Context context, String doing, Throwable error) {
        try {
            if (error == null) return;
            StringBuilder out = new StringBuilder();
            out.append(error.getClass().getName());
            String message = error.getMessage();
            if (message != null && message.trim().length() > 0) {
                String clean = message.trim();
                if (clean.length() > MAX_MESSAGE) clean = clean.substring(0, MAX_MESSAGE) + "…";
                out.append(": ").append(clean);
            }
            StackTraceElement[] frames = error.getStackTrace();
            int shown = 0;
            for (int i = 0; i < frames.length && shown < MAX_FRAMES; i++) {
                StackTraceElement frame = frames[i];
                if (frame == null) continue;
                out.append("\n  at ").append(frame.toString());
                shown++;
            }
            store(context, doing, out.toString());
        } catch (Throwable ignored) {
            // nothing sensible to do here
        }
    }

    /**
     * Records a failure the app detected without an exception, such as the calendar provider
     * refusing a row or a write that came back empty. Without this the most likely failures in
     * this app, the ones that never throw, would leave the screen empty.
     */
    public static void note(Context context, String doing, String detail) {
        try {
            if (detail == null || detail.trim().length() == 0) return;
            store(context, doing, detail.trim());
        } catch (Throwable ignored) {
            // nothing sensible to do here
        }
    }

    private static void store(Context context, String doing, String raw) {
        String text = scrub(context, raw);
        if (text.length() > MAX_CHARS) text = text.substring(0, MAX_CHARS) + "\n…";
        String line = System.currentTimeMillis() + "\u0001" + (doing == null ? "" : scrub(context, doing))
                + "\u0001" + text;
        String existing = prefs(context).getString(KEY, "");
        List<String> parts = new ArrayList<String>();
        parts.add(line);
        if (existing != null && existing.length() > 0) {
            for (String part : existing.split(java.util.regex.Pattern.quote(SEPARATOR))) {
                if (part.trim().length() > 0) parts.add(part);
                if (parts.size() >= MAX_ENTRIES) break;
            }
        }
        StringBuilder joined = new StringBuilder();
        for (String part : parts) {
            if (joined.length() > 0) joined.append(SEPARATOR);
            joined.append(part);
        }
        prefs(context).edit().putString(KEY, joined.toString()).apply();
    }

    /** The stored failures, newest first. */
    public static List<Entry> all(Context context) {
        List<Entry> out = new ArrayList<Entry>();
        try {
            String raw = prefs(context).getString(KEY, "");
            if (raw == null || raw.trim().length() == 0) return out;
            for (String part : raw.split(java.util.regex.Pattern.quote(SEPARATOR))) {
                String[] fields = part.split("\u0001", 3);
                if (fields.length != 3) continue;
                long at = 0;
                try {
                    at = Long.parseLong(fields[0].trim());
                } catch (Throwable ignored) {
                    // keep the entry, lose the time
                }
                out.add(new Entry(at, fields[1], fields[2]));
            }
        } catch (Throwable ignored) {
            // an unreadable store reads as no errors
        }
        return out;
    }

    public static void clear(Context context) {
        try {
            prefs(context).edit().remove(KEY).apply();
        } catch (Throwable ignored) {
            // nothing to do
        }
    }

    /** Everything stored, as one block of text for the copy button. */
    public static String report(Context context, boolean arabic) {
        StringBuilder out = new StringBuilder();
        for (Entry entry : all(context)) {
            if (out.length() > 0) out.append("\n\n");
            out.append(java.text.DateFormat.getDateTimeInstance().format(new java.util.Date(entry.at)))
                    .append("  ").append(entry.doing).append('\n').append(entry.text);
        }
        if (out.length() == 0) {
            return arabic ? "مفيش أخطاء محفوظة." : "No errors stored.";
        }
        return out.toString();
    }

    /** Takes the user's own occasion names out of anything that is about to be stored. */
    private static String scrub(Context context, String text) {
        if (text == null || text.length() == 0) return "";
        String out = text;
        try {
            for (PersonalEntries.Entry entry : PersonalStore.all(context)) {
                String name = entry.name == null ? "" : entry.name.trim();
                if (name.length() < 3) continue;
                if (out.contains(name)) out = out.replace(name, "[…]");
            }
        } catch (Throwable ignored) {
            // if the store cannot be read there is nothing to scrub against
        }
        return out;
    }
}
