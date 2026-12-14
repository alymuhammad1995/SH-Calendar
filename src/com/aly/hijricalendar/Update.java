package com.aly.hijricalendar;

/**
 * The update check's decisions, without any Android in them.
 *
 * One document answers "is there a newer version", and it can come from either place: the GitHub
 * release of the repository, whose newest release carries a tag_name, or a small public version
 * file, which carries a version. Both are read the same way, so the app does not care which one it
 * was pointed at, and the answer only needs the version and a link.
 *
 * Pure logic, so it can be tested on a plain JVM.
 */
public final class Update {

    private Update() {}

    /** A day between checks, which is often enough for a calendar app and quiet the rest of the time. */
    public static final long INTERVAL_MS = 24L * 60L * 60L * 1000L;

    /**
     * The version numbers of a version string, in order: "v2.16.6 (34)" reads as 2, 16, 6.
     * Anything that is not a digit starts a new number only after a separator, so a build number in
     * brackets cannot be mistaken for a fourth part of the version.
     */
    public static int[] parts(String version) {
        if (version == null) return new int[0];
        java.util.List<Integer> found = new java.util.ArrayList<Integer>();
        StringBuilder number = new StringBuilder();
        for (int i = 0; i < version.length(); i++) {
            char c = version.charAt(i);
            if (c >= '0' && c <= '9') {
                number.append(c);
            } else if (number.length() > 0) {
                found.add(Integer.valueOf(number.toString()));
                number.setLength(0);
                // a space or a bracket ends the version proper: a build number is not a part of it
                if (c == ' ' || c == '(') break;
            }
        }
        if (number.length() > 0) found.add(Integer.valueOf(number.toString()));
        int[] out = new int[found.size()];
        for (int i = 0; i < out.length; i++) out[i] = found.get(i);
        return out;
    }

    /** Negative when a is older than b, positive when newer, zero when the same. */
    public static int compare(String a, String b) {
        int[] left = parts(a);
        int[] right = parts(b);
        int count = Math.max(left.length, right.length);
        for (int i = 0; i < count; i++) {
            int l = i < left.length ? left[i] : 0;
            int r = i < right.length ? right[i] : 0;
            if (l != r) return l < r ? -1 : 1;
        }
        return 0;
    }

    /** Whether the document offers something newer than what is installed. */
    public static boolean isNewer(String version, String current) {
        if (version == null || version.length() == 0) return false;
        return compare(version, current) > 0;
    }

    /**
     * Whether a version that was already found should still be put in front of him. It has to be
     * newer than what is installed, and it must not be one he already answered "later" to; a
     * version newer than that one is offered again. This is what lets the notice be remembered
     * instead of lost when the screen it was on is rebuilt underneath it.
     */
    public static boolean shouldOffer(String offered, String current, String snoozed) {
        if (offered == null || offered.length() == 0) return false;
        if (!isNewer(offered, current)) return false;
        if (snoozed == null || snoozed.length() == 0) return true;
        return compare(offered, snoozed) > 0;
    }

    /**
     * What a check reports back, as opposed to what it may put in front of him by itself.
     *
     * The two questions are not the same, and folding them into one is what made a manual check
     * tell him he was on the latest version while a newer one was published: "later" silences the
     * quiet prompt, it does not make the update stop existing. A check he asked for reports any
     * newer version, snoozed or not.
     */
    public static boolean reports(String version, String current, String snoozed, boolean manual) {
        if (!isNewer(version, current)) return false;
        return manual || shouldOffer(version, current, snoozed);
    }

    /** Whether enough time has passed since the last check. */
    public static boolean due(long lastCheckAt, long now) {
        if (lastCheckAt <= 0) return true;
        if (now < lastCheckAt) return true;
        return now - lastCheckAt >= INTERVAL_MS;
    }

    /**
     * Whether a check is due, given also which version spent the day that was last recorded.
     *
     * A new build checks on its first open: the day the version before it already used is not his
     * day. Without this, installing right after an update left the app silent until tomorrow, and a
     * fresh install could not show a notice until the day was out.
     */
    public static boolean dueFor(long lastCheckAt, String stampedVersion, String current, long now) {
        String stamped = stampedVersion == null ? "" : stampedVersion;
        String installed = current == null ? "" : current;
        if (!stamped.equals(installed)) return true;
        return due(lastCheckAt, now);
    }

    /**
     * The first of these keys whose value is a string in the document, or "" when none is there.
     * Enough of a JSON reader for one small object: a full parser would be a library the app does
     * not carry, for a document the app itself writes.
     */
    public static String field(String document, String... keys) {
        if (document == null) return "";
        for (String key : keys) {
            String quoted = "\"" + key + "\"";
            int at = document.indexOf(quoted);
            while (at >= 0) {
                int colon = document.indexOf(':', at + quoted.length());
                if (colon < 0) break;
                int i = colon + 1;
                while (i < document.length() && Character.isWhitespace(document.charAt(i))) i++;
                if (i < document.length() && document.charAt(i) == '"') {
                    StringBuilder value = new StringBuilder();
                    for (int j = i + 1; j < document.length(); j++) {
                        char c = document.charAt(j);
                        if (c == '\\' && j + 1 < document.length()) {
                            char next = document.charAt(j + 1);
                            value.append(next == 'n' ? '\n' : next);
                            j++;
                        } else if (c == '"') {
                            return value.toString();
                        } else {
                            value.append(c);
                        }
                    }
                    return value.toString();
                }
                at = document.indexOf(quoted, at + quoted.length());
            }
        }
        return "";
    }

    /** The version the document offers, from whichever shape it arrived in. */
    public static String versionIn(String document) {
        return field(document, "version", "tag_name");
    }

    /**
     * The page a person should be sent to, from whichever shape it arrived in. The release
     * document carries both an api url and the page a person reads, and the api one is of no use to
     * him, so the page wins when both are there.
     */
    public static String linkIn(String document) {
        return field(document, "html_url", "url");
    }
}
