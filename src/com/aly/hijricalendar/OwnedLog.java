package com.aly.hijricalendar;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * The record of everything the app has ever created in a calendar provider: the calendars it
 * made and the events it wrote into them, keyed by id.
 *
 * Ids and not names, because a calendar the user renamed is still the app's calendar, and a
 * calendar that happens to share our name is not. This is the list the removal action works
 * from, so it has to survive a restart, an account switch and a rename.
 *
 * Pure text in and out, no Android dependency, so the whole format is tested on a plain JVM.
 */
public final class OwnedLog {

    /** One thing the app created: a calendar, or an event inside one of its calendars. */
    public static final class Record {
        public final char kind;
        public final String account;
        public final long calendarId;
        public final String name;
        public final long eventId;

        public Record(char kind, String account, long calendarId, String name, long eventId) {
            this.kind = kind;
            this.account = account == null ? "" : account;
            this.calendarId = calendarId;
            this.name = name == null ? "" : name;
            this.eventId = eventId;
        }

        public boolean isCalendar() {
            return kind == 'C';
        }

        /** Two records are the same thing when they name the same row in the same calendar. */
        boolean sameAs(Record other) {
            return other != null && kind == other.kind && calendarId == other.calendarId
                    && eventId == other.eventId;
        }
    }

    private OwnedLog() {}

    public static Record calendar(String account, long calendarId, String name) {
        return new Record('C', account, calendarId, name, -1);
    }

    public static Record event(String account, long calendarId, long eventId) {
        return new Record('E', account, calendarId, "", eventId);
    }

    private static String escape(String value) {
        if (value == null) return "";
        return value.replace("\\", "\\\\").replace("|", "\\p").replace("\n", " ").replace("\r", " ");
    }

    private static String unescape(String value) {
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (c == '\\' && i + 1 < value.length()) {
                char next = value.charAt(++i);
                if (next == 'p') out.append('|');
                else if (next == '\\') out.append('\\');
                else out.append(next);
            } else {
                out.append(c);
            }
        }
        return out.toString();
    }

    public static List<Record> parse(String log) {
        List<Record> out = new ArrayList<Record>();
        if (log == null || log.length() == 0) return out;
        for (String line : log.split("\n")) {
            String text = line.trim();
            if (text.length() < 3) continue;
            char kind = text.charAt(0);
            if (kind != 'C' && kind != 'E') continue;
            String[] parts = split(text.substring(2));
            if (parts.length != 3) continue;
            try {
                long calendarId = Long.parseLong(parts[1].trim());
                if (kind == 'C') {
                    out.add(new Record('C', unescape(parts[0]), calendarId, unescape(parts[2]), -1));
                } else {
                    out.add(new Record('E', unescape(parts[0]), calendarId, "", Long.parseLong(parts[2].trim())));
                }
            } catch (Throwable ignored) {
                // a damaged line is skipped, never fatal
            }
        }
        return out;
    }

    private static String[] split(String body) {
        List<String> parts = new ArrayList<String>();
        StringBuilder current = new StringBuilder();
        boolean escaped = false;
        for (int i = 0; i < body.length(); i++) {
            char c = body.charAt(i);
            if (escaped) {
                current.append('\\').append(c);
                escaped = false;
            } else if (c == '\\') {
                escaped = true;
            } else if (c == '|') {
                parts.add(current.toString());
                current.setLength(0);
            } else {
                current.append(c);
            }
        }
        parts.add(current.toString());
        return parts.toArray(new String[0]);
    }

    private static String line(Record record) {
        StringBuilder out = new StringBuilder();
        out.append(record.kind).append('|').append(escape(record.account)).append('|').append(record.calendarId).append('|');
        if (record.isCalendar()) out.append(escape(record.name));
        else out.append(record.eventId);
        return out.toString();
    }

    public static String add(String log, Record record) {
        if (record == null || record.calendarId < 0) return log == null ? "" : log;
        List<Record> existing = parse(log);
        for (int i = 0; i < existing.size(); i++) {
            Record known = existing.get(i);
            if (!known.sameAs(record)) continue;
            // the id is what matters; refresh the stored name and account in place
            if (!known.name.equals(record.name) || !known.account.equals(record.account)) {
                existing.set(i, record);
                return write(existing);
            }
            return log == null ? "" : log;
        }
        existing.add(record);
        return write(existing);
    }

    public static String remove(String log, char kind, long calendarId, long eventId) {
        List<Record> kept = new ArrayList<Record>();
        for (Record record : parse(log)) {
            boolean match = record.kind == kind && record.calendarId == calendarId
                    && (kind == 'C' || record.eventId == eventId);
            if (!match) kept.add(record);
        }
        return write(kept);
    }

    public static String removeCalendar(String log, long calendarId) {
        List<Record> kept = new ArrayList<Record>();
        for (Record record : parse(log)) {
            if (record.calendarId != calendarId) kept.add(record);
        }
        return write(kept);
    }

    public static String write(List<Record> records) {
        StringBuilder out = new StringBuilder();
        for (Record record : records) {
            if (record == null) continue;
            if (out.length() > 0) out.append('\n');
            out.append(line(record));
        }
        return out.toString();
    }

    public static List<Record> of(String log, char kind) {
        List<Record> out = new ArrayList<Record>();
        for (Record record : parse(log)) {
            if (record.kind == kind) out.add(record);
        }
        return out;
    }

    /** Every account the app has written under, so a removal does not stop at the current one. */
    public static List<String> accounts(String log) {
        Set<String> found = new LinkedHashSet<String>();
        for (Record record : parse(log)) found.add(record.account);
        return new ArrayList<String>(found);
    }

    public static int count(String log, char kind) {
        return of(log, kind).size();
    }
}
