package com.aly.hijricalendar;

/**
 * The marker written into the description of an occasion event in the "مناسباتي" calendar.
 * Only rows carrying it are ever read, updated or deleted by the app.
 *
 *   hijri-occ:v1:<id>|<h|g>|<year>|<month>|<day>|<0|1 repeat>|<updatedAt>
 *
 * The last field was added later; a marker written before it reads with 0, which is older than
 * anything edited since.
 */
public final class OccasionMarker {

    public static final String PREFIX = "hijri-occ:v1:";

    private OccasionMarker() {}

    public static String description(PersonalEntries.Entry entry) {
        return PREFIX + entry.id + "|" + (entry.hijri ? "h" : "g") + "|" + entry.year + "|"
                + entry.month + "|" + entry.day + "|" + (entry.repeat ? "1" : "0") + "|" + entry.updatedAt;
    }

    /** The entry this description describes, or null when it is not ours. */
    public static PersonalEntries.Entry parse(String description) {
        if (description == null) return null;
        String text = description.trim();
        if (!text.startsWith(PREFIX)) return null;
        String body = text.substring(PREFIX.length());
        String[] parts = body.split("\\|");
        if (parts.length != 6 && parts.length != 7) return null;
        String id = parts[0].trim();
        if (id.length() == 0 || id.length() > 64) return null;
        String kind = parts[1].trim();
        if (!"h".equals(kind) && !"g".equals(kind)) return null;
        try {
            int year = Integer.parseInt(parts[2].trim());
            int month = Integer.parseInt(parts[3].trim());
            int day = Integer.parseInt(parts[4].trim());
            String repeatText = parts[5].trim();
            if (!"0".equals(repeatText) && !"1".equals(repeatText)) return null;
            if (month < 1 || month > 12 || day < 1 || day > 31 || year < 1300 || year > 2300) return null;
            long updatedAt = 0L;
            if (parts.length >= 7) {
                try {
                    updatedAt = Long.parseLong(parts[6].trim());
                } catch (Throwable ignored) {
                    updatedAt = 0L;
                }
            }
            return new PersonalEntries.Entry(id, "", "h".equals(kind), year, month, day, "1".equals(repeatText), updatedAt);
        } catch (Throwable error) {
            return null;
        }
    }
}
