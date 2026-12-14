package com.aly.hijricalendar;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The whole of the user's data, as one text, and back again.
 *
 * One file holds the occasions, the deletions that have to survive a restore, and the settings
 * that are his choices rather than this phone's state. It is written by hand and it is pure: no
 * org.json, which is in android.jar but not in the JDK, so a codec written against it could not
 * be covered by the plain-JVM suite that everything else here is tested by.
 *
 * The shape is fixed and small on purpose. Reading is tolerant in one direction only: an unknown
 * key is ignored, a damaged occasion is skipped, but a file without the format number is refused
 * outright rather than half-read.
 *
 *   {"format":1,"writtenAt":123,
 *    "occasions":[{"id":"e1","name":"...","hijri":true,"year":1448,"month":7,"day":4,"repeat":true,"updatedAt":123}],
 *    "deleted":[{"id":"e2","at":123}],
 *    "settings":{"lang":"ar","adjust":0,...}}
 */
public final class CloudCodec {

    /**
     * Whether this payload carries nothing worth sending: no occasion and no deletion to report.
     *
     * A payload like that must never be written to the account. The copy there is the only thing
     * that can bring his occasions back, and an empty file would replace it with nothing.
     */
    public static boolean isEmptyPayload(Payload payload) {
        return payload == null
                || (payload.occasions.isEmpty() && payload.deleted.isEmpty());
    }

    public static final int FORMAT = 1;

    /** One deletion, with when it happened, so a restore cannot resurrect it. */
    public static final class Tombstone {
        public final String id;
        public final long at;

        public Tombstone(String id, long at) {
            this.id = id == null ? "" : id;
            this.at = at;
        }
    }

    /** Everything that travels. */
    public static final class Payload {
        public long writtenAt;
        public final List<PersonalEntries.Entry> occasions = new ArrayList<PersonalEntries.Entry>();
        public final List<Tombstone> deleted = new ArrayList<Tombstone>();
        public final Map<String, String> settings = new LinkedHashMap<String, String>();

        public String setting(String key, String fallback) {
            String value = settings.get(key);
            return value == null ? fallback : value;
        }

        public int setting(String key, int fallback) {
            try {
                String value = settings.get(key);
                return value == null ? fallback : Integer.parseInt(value.trim());
            } catch (Throwable ignored) {
                return fallback;
            }
        }

        public boolean setting(String key, boolean fallback) {
            String value = settings.get(key);
            if (value == null) return fallback;
            return "1".equals(value.trim()) || "true".equalsIgnoreCase(value.trim());
        }
    }

    private CloudCodec() {}

    // ---------- writing

    public static String encode(Payload payload) {
        if (payload == null) payload = new Payload();
        StringBuilder out = new StringBuilder();
        out.append("{\"format\":").append(FORMAT);
        out.append(",\"writtenAt\":").append(payload.writtenAt);
        out.append(",\"occasions\":[");
        boolean first = true;
        for (PersonalEntries.Entry entry : payload.occasions) {
            if (entry == null) continue;
            if (!first) out.append(',');
            first = false;
            out.append("{\"id\":").append(quote(entry.id));
            out.append(",\"name\":").append(quote(entry.name));
            out.append(",\"hijri\":").append(entry.hijri);
            out.append(",\"year\":").append(entry.year);
            out.append(",\"month\":").append(entry.month);
            out.append(",\"day\":").append(entry.day);
            out.append(",\"repeat\":").append(entry.repeat);
            out.append(",\"updatedAt\":").append(entry.updatedAt).append('}');
        }
        out.append("],\"deleted\":[");
        first = true;
        for (Tombstone stone : payload.deleted) {
            if (stone == null || stone.id.length() == 0) continue;
            if (!first) out.append(',');
            first = false;
            out.append("{\"id\":").append(quote(stone.id)).append(",\"at\":").append(stone.at).append('}');
        }
        out.append("],\"settings\":{");
        first = true;
        for (Map.Entry<String, String> setting : payload.settings.entrySet()) {
            if (setting.getKey() == null) continue;
            if (!first) out.append(',');
            first = false;
            out.append(quote(setting.getKey())).append(':').append(quote(setting.getValue()));
        }
        out.append("}}\n");
        return out.toString();
    }

    static String quote(String value) {
        StringBuilder out = new StringBuilder("\"");
        if (value != null) {
            for (int i = 0; i < value.length(); i++) {
                char c = value.charAt(i);
                switch (c) {
                    case '"': out.append("\\\""); break;
                    case '\\': out.append("\\\\"); break;
                    case '\n': out.append("\\n"); break;
                    case '\r': out.append("\\r"); break;
                    case '\t': out.append("\\t"); break;
                    default:
                        if (c < 0x20) out.append(String.format("\\u%04x", Integer.valueOf(c)));
                        else out.append(c);
                }
            }
        }
        return out.append('"').toString();
    }

    // ---------- reading

    /** The file, or null when it is not a file this app wrote. */
    public static Payload decode(String text) {
        if (text == null) return null;
        Object parsed;
        try {
            parsed = new Reader(text).value();
        } catch (Throwable error) {
            return null;
        }
        if (!(parsed instanceof Map)) return null;
        Map<?, ?> root = (Map<?, ?>) parsed;
        Object format = root.get("format");
        if (!(format instanceof Double) || ((Double) format).intValue() != FORMAT) return null;

        Payload payload = new Payload();
        Object written = root.get("writtenAt");
        payload.writtenAt = written instanceof Double ? ((Double) written).longValue() : 0L;

        Object occasions = root.get("occasions");
        if (occasions instanceof List) {
            for (Object item : (List<?>) occasions) {
                if (!(item instanceof Map)) continue;
                Map<?, ?> map = (Map<?, ?>) item;
                String id = string(map.get("id"));
                String name = string(map.get("name"));
                if (id.length() == 0 || name.length() == 0) continue;
                boolean hijri = truth(map.get("hijri"));
                int year = number(map.get("year"));
                int month = number(map.get("month"));
                int day = number(map.get("day"));
                if (month < 1 || month > 12 || day < 1 || day > 31) continue;
                boolean repeat = truth(map.get("repeat"));
                long updatedAt = map.get("updatedAt") instanceof Double
                        ? ((Double) map.get("updatedAt")).longValue() : 0L;
                payload.occasions.add(new PersonalEntries.Entry(id, name, hijri, year, month, day, repeat, updatedAt));
            }
        }

        Object deleted = root.get("deleted");
        if (deleted instanceof List) {
            for (Object item : (List<?>) deleted) {
                if (!(item instanceof Map)) continue;
                Map<?, ?> map = (Map<?, ?>) item;
                String id = string(map.get("id"));
                if (id.length() == 0) continue;
                long at = map.get("at") instanceof Double ? ((Double) map.get("at")).longValue() : 0L;
                payload.deleted.add(new Tombstone(id, at));
            }
        }

        Object settings = root.get("settings");
        if (settings instanceof Map) {
            for (Map.Entry<?, ?> entry : ((Map<?, ?>) settings).entrySet()) {
                String key = string(entry.getKey());
                if (key.length() == 0) continue;
                Object value = entry.getValue();
                if (value instanceof String) payload.settings.put(key, (String) value);
                else if (value instanceof Double) payload.settings.put(key, String.valueOf(((Double) value).longValue()));
                else if (value instanceof Boolean) payload.settings.put(key, ((Boolean) value).booleanValue() ? "1" : "0");
            }
        }
        return payload;
    }

    private static String string(Object value) {
        return value instanceof String ? (String) value : "";
    }

    private static int number(Object value) {
        return value instanceof Double ? ((Double) value).intValue() : 0;
    }

    private static boolean truth(Object value) {
        if (value instanceof Boolean) return ((Boolean) value).booleanValue();
        if (value instanceof Double) return ((Double) value).intValue() != 0;
        return false;
    }

    /**
     * A small reader for exactly the JSON this class writes: objects, arrays, strings, numbers,
     * true, false and null. Anything else is a damaged file and is refused.
     */
    private static final class Reader {
        private final String text;
        private int at;

        Reader(String text) {
            this.text = text;
        }

        Object value() {
            skip();
            if (at >= text.length()) throw new IllegalStateException("end of file");
            char c = text.charAt(at);
            if (c == '{') return object();
            if (c == '[') return array();
            if (c == '"') return string();
            if (text.startsWith("true", at)) { at += 4; return Boolean.TRUE; }
            if (text.startsWith("false", at)) { at += 5; return Boolean.FALSE; }
            if (text.startsWith("null", at)) { at += 4; return null; }
            return number();
        }

        private Map<String, Object> object() {
            Map<String, Object> out = new LinkedHashMap<String, Object>();
            expect('{');
            skip();
            if (peek() == '}') { at++; return out; }
            while (true) {
                skip();
                String key = string();
                skip();
                expect(':');
                out.put(key, value());
                skip();
                char c = next();
                if (c == ',') continue;
                if (c == '}') return out;
                throw new IllegalStateException("object");
            }
        }

        private List<Object> array() {
            List<Object> out = new ArrayList<Object>();
            expect('[');
            skip();
            if (peek() == ']') { at++; return out; }
            while (true) {
                out.add(value());
                skip();
                char c = next();
                if (c == ',') continue;
                if (c == ']') return out;
                throw new IllegalStateException("array");
            }
        }

        private String string() {
            expect('"');
            StringBuilder out = new StringBuilder();
            while (true) {
                if (at >= text.length()) throw new IllegalStateException("string");
                char c = text.charAt(at++);
                if (c == '"') return out.toString();
                if (c != '\\') { out.append(c); continue; }
                char escaped = text.charAt(at++);
                switch (escaped) {
                    case '"': out.append('"'); break;
                    case '\\': out.append('\\'); break;
                    case '/': out.append('/'); break;
                    case 'b': out.append('\b'); break;
                    case 'f': out.append('\f'); break;
                    case 'n': out.append('\n'); break;
                    case 'r': out.append('\r'); break;
                    case 't': out.append('\t'); break;
                    case 'u':
                        out.append((char) Integer.parseInt(text.substring(at, at + 4), 16));
                        at += 4;
                        break;
                    default: throw new IllegalStateException("escape");
                }
            }
        }

        private Double number() {
            int start = at;
            while (at < text.length()) {
                char c = text.charAt(at);
                if (c == '-' || c == '+' || c == '.' || (c >= '0' && c <= '9') || c == 'e' || c == 'E') at++;
                else break;
            }
            if (start == at) throw new IllegalStateException("number");
            return Double.valueOf(Double.parseDouble(text.substring(start, at)));
        }

        private void skip() {
            while (at < text.length()) {
                char c = text.charAt(at);
                if (c == ' ' || c == '\n' || c == '\r' || c == '\t') at++;
                else return;
            }
        }

        private char peek() {
            return at < text.length() ? text.charAt(at) : '\0';
        }

        private char next() {
            return text.charAt(at++);
        }

        private void expect(char wanted) {
            skip();
            if (at >= text.length() || text.charAt(at) != wanted) throw new IllegalStateException("expected " + wanted);
            at++;
        }
    }
}
