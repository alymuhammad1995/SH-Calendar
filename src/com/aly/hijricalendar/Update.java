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
     * Whether a version that was already found should still be put in front of him: it has to be
     * newer than what is installed. Nothing else silences it - the notice is meant to appear on
     * every app start until the update is actually installed, so "later" only closes it for that
     * screen. This is also what lets the notice be remembered instead of lost when the screen it
     * was on is rebuilt underneath it.
     */
    public static boolean shouldOffer(String offered, String current) {
        if (offered == null || offered.length() == 0) return false;
        return isNewer(offered, current);
    }

    /** What a check reports back: any version newer than the one installed. */
    public static boolean reports(String version, String current) {
        return isNewer(version, current);
    }

    /**
     * The APK a release offers: the first asset link in the document that ends in .apk.
     *
     * A release carries the file itself next to the page a person reads, and the file is the only
     * link that can be downloaded and installed. Nothing is built from a pattern: if the document
     * names no asset, this is empty and the notice falls back to the page.
     */
    public static String assetIn(String document) {
        if (document == null) return "";
        String key = "\"browser_download_url\"";
        int at = 0;
        while (at < document.length()) {
            int found = document.indexOf(key, at);
            if (found < 0) break;
            int colon = document.indexOf(':', found + key.length());
            if (colon < 0) break;
            int start = document.indexOf('"', colon);
            int end = start < 0 ? -1 : document.indexOf('"', start + 1);
            if (start < 0 || end < 0) break;
            String value = document.substring(start + 1, end);
            if (value.toLowerCase(java.util.Locale.US).endsWith(".apk")) return value;
            at = end;
        }
        return "";
    }

    /** The reasons a downloaded file must not be installed, or "" when it may be. */
    public static final String MAY_INSTALL = "";
    public static final String NOT_AN_APK = "apk";
    public static final String WRONG_PACKAGE = "package";
    public static final String WRONG_KEY = "signature";
    public static final String NOT_NEWER = "version";

    /**
     * Whether an arrived file is the update it claims to be.
     *
     * Four questions, all of them answered from the file itself rather than from what the download
     * said: is it an APK at all, is it this app, is it newer than what is installed, and is it
     * signed by the same key. The last one is the one that matters: a file signed by anyone else
     * cannot be installed over his app, and offering it would only teach him to trust a refusal.
     */
    public static String verdict(boolean isApk, String packageName, String expectedPackage,
                                 long code, long installedCode, String signer, String installedSigner) {
        if (!isApk) return NOT_AN_APK;
        if (packageName == null || !packageName.equals(expectedPackage)) return WRONG_PACKAGE;
        if (signer == null || installedSigner == null || !signer.equals(installedSigner)) return WRONG_KEY;
        if (code <= installedCode) return NOT_NEWER;
        return MAY_INSTALL;
    }

    /**
     * Whether the server refused the request because too many were made from this address.
     *
     * GitHub answers sixty of these an hour for one address, and then says no: 429 outright, or a
     * 403 that carries either a spent budget in X-RateLimit-Remaining or a Retry-After. That is not
     * the same fact as "you are on the latest version" and not the same fact as "no network", so
     * the app tells him which one it is instead of going quiet or trying again in a loop.
     */
    public static boolean rateLimited(int code, String remaining, String retryAfter) {
        if (code == 429) return true;
        if (code != 403) return false;
        if (remaining != null && "0".equals(remaining.trim())) return true;
        return retryAfter != null && retryAfter.trim().length() > 0;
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
