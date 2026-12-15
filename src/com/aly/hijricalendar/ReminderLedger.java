package com.aly.hijricalendar;

/**
 * Which reminders have already been delivered, as one string in the preferences.
 *
 * Without this, catching up on a missed reminder would either replay everything on every open or
 * never fire at all. The token is the reminder's key and its reminder day, the same pair that
 * decides its notification id, so a reminder is either delivered once or not at all.
 *
 * Pure string in, string out: the rule can be tested on a plain JVM, and the storage stays a
 * single preference rather than a table.
 */
public final class ReminderLedger {

    /** How long a delivered reminder is remembered, in days. Beyond this it cannot matter. */
    public static final int KEEP_DAYS = 7;
    /** A cap, so a runaway list can never grow without bound. */
    public static final int MAX_ENTRIES = 200;

    private ReminderLedger() {}

    /** The stable name of one delivered reminder. */
    public static String token(Reminders.Item item) {
        return item.key + "@" + item.remindDay;
    }

    /** True when this reminder was already delivered. */
    public static boolean has(String ledger, String token) {
        if (ledger == null || ledger.length() == 0 || token == null || token.length() == 0) return false;
        for (String line : ledger.split("\n")) {
            if (line.equals(token)) return true;
        }
        return false;
    }

    /**
     * The ledger with {@code token} added, minus anything older than {@link #KEEP_DAYS} before
     * {@code todayDay} and minus the oldest entries past {@link #MAX_ENTRIES}.
     */
    public static String mark(String ledger, String token, int todayDay) {
        if (token == null || token.length() == 0) return ledger == null ? "" : ledger;
        StringBuilder out = new StringBuilder();
        int kept = 0;
        if (ledger != null && ledger.length() > 0) {
            for (String line : ledger.split("\n")) {
                if (line.length() == 0 || line.equals(token)) continue;
                int day = dayOf(line);
                if (day >= 0 && day < todayDay - KEEP_DAYS) continue;
                if (kept >= MAX_ENTRIES) break;
                if (out.length() > 0) out.append('\n');
                out.append(line);
                kept++;
            }
        }
        if (out.length() > 0) out.append('\n');
        out.append(token);
        return out.toString();
    }

    /** The reminder day inside a token, or -1 when it does not carry one. */
    static int dayOf(String token) {
        if (token == null) return -1;
        int at = token.lastIndexOf('@');
        if (at < 0 || at + 1 >= token.length()) return -1;
        try {
            return Integer.parseInt(token.substring(at + 1));
        } catch (NumberFormatException notADay) {
            return -1;
        }
    }
}
