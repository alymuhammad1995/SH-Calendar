package com.aly.hijricalendar;

/**
 * What the account backup needs to exist before it can talk to Google.
 *
 * CLIENT_ID is the one value that comes from the Cloud console and cannot be invented here: an
 * Android OAuth client, registered against this package name and the SHA-1 of the keystore this
 * app is signed with. Until it is filled in, configured() is false, every screen says the backup
 * is not set up yet, and nothing touches the network.
 *
 * The redirect scheme is derived from the client id because Google requires exactly this shape
 * for a custom-scheme redirect: com.googleusercontent.apps.&lt;prefix&gt;:/oauth2redirect. The
 * same string has to appear in the manifest's redirect filter; the two are checked against each
 * other at runtime and a mismatch is reported instead of failing silently.
 */
public final class CloudConfig {

    /** Filled in from the Cloud console. Empty means not set up yet. */
    public static final String CLIENT_ID = "319529291876-d0srlqmqbdnig4nn04kvie13d3q4rmpb.apps.googleusercontent.com";

    /** The scope that reaches the app's own hidden folder and nothing else. */
    public static final String SCOPE_DRIVE = "https://www.googleapis.com/auth/drive.appdata";
    /** Enough to know which account signed in, so the status line can name it. */
    public static final String SCOPE_IDENTITY = "openid email";

    public static final String FILE_NAME = "hijri-backup.json";
    public static final String REDIRECT_PATH = "/oauth2redirect";

    private CloudConfig() {}

    public static boolean configured() {
        return CLIENT_ID != null && CLIENT_ID.trim().length() > 0
                && CLIENT_ID.indexOf(".apps.googleusercontent.com") > 0;
    }

    /** com.googleusercontent.apps.&lt;prefix&gt;, or "" when there is no client id yet. */
    public static String scheme() {
        if (!configured()) return "";
        int cut = CLIENT_ID.indexOf(".apps.googleusercontent.com");
        return "com.googleusercontent.apps." + CLIENT_ID.substring(0, cut);
    }

    /** The exact redirect_uri the console entry and the manifest filter must both allow. */
    public static String redirectUri() {
        String scheme = scheme();
        return scheme.length() == 0 ? "" : scheme + ":" + REDIRECT_PATH;
    }

    public static String scope() {
        return SCOPE_IDENTITY + " " + SCOPE_DRIVE;
    }
}
