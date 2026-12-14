package com.aly.hijricalendar;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Decides what the calendar sync should insert, update and delete. Pure Java with no
 * Android dependency, so the "never touch anything that is not ours" rule can be tested
 * on a plain JVM.
 *
 * The rule: an event is only ever considered ours if its description carries our marker
 * and parses into a Hijri key. Everything else is invisible to this class, and the
 * caller only ever passes rows that already passed {@link #parseKey(String)}.
 */
public final class SyncPlan {

    public static final String MARKER = "hijri-app:v1:";

    public static final class Item {
        public final String key;
        public final String title;
        public final long startUtcMillis;
        public Item(String key, String title, long startUtcMillis) {
            this.key = key;
            this.title = title;
            this.startUtcMillis = startUtcMillis;
        }
    }

    public static final class Existing {
        public final long eventId;
        public final String key;
        public final String title;
        public final long startUtcMillis;
        public Existing(long eventId, String key, String title, long startUtcMillis) {
            this.eventId = eventId;
            this.key = key;
            this.title = title;
            this.startUtcMillis = startUtcMillis;
        }
    }

    public static final class Plan {
        public final List<Item> insert = new ArrayList<Item>();
        public final List<Existing> update = new ArrayList<Existing>();
        public final List<Existing> delete = new ArrayList<Existing>();
        public boolean isEmpty() {
            return insert.isEmpty() && update.isEmpty() && delete.isEmpty();
        }
    }

    private SyncPlan() {}

    /** The Hijri key of an event description we wrote, or null when the event is not ours. */
    public static String parseKey(String description) {
        if (description == null) return null;
        String text = description.trim();
        if (!text.startsWith(MARKER)) return null;
        String key = text.substring(MARKER.length()).trim();
        if (key.length() == 0) return null;
        // only accept the exact shape we write: year-month-day in digits
        String[] parts = key.split("-");
        if (parts.length != 3) return null;
        for (String part : parts) {
            if (part.length() == 0 || part.length() > 4) return null;
            for (int i = 0; i < part.length(); i++) {
                if (!Character.isDigit(part.charAt(i))) return null;
            }
        }
        return key;
    }

    public static String description(String key) {
        return MARKER + key;
    }

    public static Plan plan(List<Item> desired, List<Existing> ours) {
        Plan plan = new Plan();
        Map<String, Existing> byKey = new LinkedHashMap<String, Existing>();
        for (Existing existing : ours) {
            if (existing == null || existing.key == null) continue;
            byKey.put(existing.key, existing);
        }
        for (Item item : desired) {
            Existing existing = byKey.remove(item.key);
            if (existing == null) {
                plan.insert.add(item);
            } else if (!item.title.equals(existing.title) || item.startUtcMillis != existing.startUtcMillis) {
                plan.update.add(existing);
            }
        }
        // whatever is left is ours but no longer wanted
        plan.delete.addAll(byKey.values());
        return plan;
    }
}
