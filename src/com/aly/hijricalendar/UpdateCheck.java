package com.aly.hijricalendar;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/**
 * Asks where the newest version is published: one request each time the app is opened, on a thread
 * of its own, and the answer goes in front of him whenever there is something to say.
 *
 * One request per app open, never a loop and never from the background: a calendar app has no
 * reason to spend his battery, or the server's allowance, on a check he did not open. GitHub
 * answers sixty of these an hour for one address and then refuses, and a refusal is reported as
 * itself rather than hidden, so "I could not look" is never read as "there is nothing new".
 */
public final class UpdateCheck {

    /**
     * Where the newest version is published. Either shape works: the repository's newest release,
     * which answers with a tag_name, or a small public version file, which answers with a version.
     * Only one of them can be used at a time, because a private repository refuses an anonymous
     * request and the app carries no credential.
     */
    /** Where a person goes to see every version, used when the answer carried no link of its own. */
    public static final String RELEASES_PAGE =
            "https://github.com/alymuhammad1995/SH-Calendar/releases";

    public static final String ENDPOINT =
            "https://api.github.com/repos/alymuhammad1995/SH-Calendar/releases/latest";

    /** The server answered. */
    public static final int REACHED = 0;

    /** No answer at all: no network, or the request never completed. */
    public static final int UNREACHABLE = 1;

    /** The server refused this request for now: too many requests from this address. */
    public static final int RATE_LIMITED = 2;

    /**
     * What the caller hears back. Version and link are empty when there is nothing to show.
     *
     * status says what the server did, because the three answers are three different facts: a
     * check that never got through, or one the server refused, must not be reported as "you are on
     * the latest version", which is a claim the app has not earned.
     */
    public interface Listener {
        void onResult(String version, String link, int status);
    }

    /**
     * When the last request went out. A screen that rebuilds itself, or a resume a second after the
     * last one, must not ask twice; anything longer than this is a fresh open of the app, and a
     * fresh open always asks.
     */
    private static long lastAskedAt;
    private static final long ASK_AGAIN_MS = 30000L;

    private UpdateCheck() {}

    /**
     * The check an ordinary app start makes, with no schedule behind it.
     *
     * Every time the app comes to the front it asks, and every time it finds a newer version it
     * says so. Nothing is throttled to a day: what is not repeated is a second request within half
     * a minute, which is one open rebuilding its own screen rather than two opens.
     */
    public static void maybeCheck(Context context, Listener listener) {
        if (!Settings.updateCheck(context)) {
            if (listener != null) listener.onResult("", "", REACHED);
            return;
        }
        long now = System.currentTimeMillis();
        if (now - lastAskedAt < ASK_AGAIN_MS) {
            if (listener != null) listener.onResult("", "", REACHED);
            return;
        }
        lastAskedAt = now;
        check(context, listener, false);
    }

    /** Checks now, whatever this launch has already asked, for the button in settings. */
    public static void checkNow(Context context, Listener listener) {
        check(context, listener, true);
    }

    /**
     * The one request. manual is the difference between the two callers: a check he asked for
     * reports any newer version and shows it, while the quiet one only speaks when it may prompt,
     * which is where "later" is respected.
     */
    private static void check(final Context context, final Listener listener, final boolean manual) {
        final Context app = context.getApplicationContext();
        final String current = versionName(app);
        final Handler main = new Handler(Looper.getMainLooper());
        new Thread(new Runnable() {
            public void run() {
                final Answer answer = fetchOnce();
                main.post(new Runnable() {
                    public void run() {
                        String version = Update.versionIn(answer.document);
                        String link = Update.linkIn(answer.document);
                        // the time is recorded for the row that says when the app last looked; a
                        // check the server refused is not one the app can claim it made
                        if (answer.status == REACHED) {
                            Settings.setUpdateCheckedAt(app, System.currentTimeMillis());
                            Settings.setUpdateCheckedVersion(app, current);
                        }
                        boolean report = answer.status == REACHED && Update.reports(version, current);
                        // the finding is kept, not just shown: a dialog can not outlive the screen
                        // it was shown on, and every screen here rebuilds itself at some point
                        if (report) {
                            Settings.setUpdateOffered(app, version, link, Update.assetIn(answer.document));
                        }
                        // the quiet check also leaves a notification; the one he asked for is
                        // answered on the screen he asked it from
                        if (report && !manual) Notifications.showUpdate(app, version, link);
                        if (listener != null) {
                            listener.onResult(report ? version : "", report ? link : "", answer.status);
                        }
                    }
                });
            }
        }, "update-check").start();
    }

    /** What came back: the document, and which of the three answers it was. */
    static final class Answer {
        final String document;
        final int status;

        Answer(String document, int status) {
            this.document = document;
            this.status = status;
        }
    }

    /** The one request, and what the server said about it. */
    static Answer fetchOnce() {
        HttpURLConnection connection = null;
        try {
            connection = (HttpURLConnection) new URL(ENDPOINT).openConnection();
            connection.setConnectTimeout(8000);
            connection.setReadTimeout(8000);
            connection.setRequestProperty("Accept", "application/json");
            connection.setRequestProperty("User-Agent", "HijriCalendar");
            int code = connection.getResponseCode();
            // Read before the body: a refused request has no body worth reading, and the headers
            // are what tell a spent allowance apart from a plain refusal.
            if (Update.rateLimited(code, connection.getHeaderField("X-RateLimit-Remaining"),
                    connection.getHeaderField("Retry-After"))) {
                return new Answer("", RATE_LIMITED);
            }
            if (code < 200 || code >= 300) return new Answer("", UNREACHABLE);
            InputStream in = connection.getInputStream();
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[4096];
            int read;
            while ((read = in.read(buffer)) > 0) out.write(buffer, 0, read);
            in.close();
            return new Answer(out.toString("UTF-8"), REACHED);
        } catch (Throwable error) {
            return new Answer("", UNREACHABLE);
        } finally {
            if (connection != null) connection.disconnect();
        }
    }

    /**
     * The in-app notice, the same two answers wherever it is shown: "update now" downloads the new
     * APK and hands it to the system installer, and "later" closes it for now. Neither answer
     * forgets the finding, so the notice is up again the next time the app is opened, until the
     * update is installed.
     *
     * The release page is kept for the one case it is still the answer: no file to download, or a
     * download that could not be trusted. Then he is told why and offered the page rather than
     * being left with a button that does nothing.
     *
     * Returns the dialog, so the screen that showed it can wait for the answer before doing
     * anything that would replace it.
     */
    public static android.app.AlertDialog prompt(final android.app.Activity activity, final String version, final String link) {
        if (activity == null || activity.isFinishing()) return null;
        if (android.os.Build.VERSION.SDK_INT >= 17 && activity.isDestroyed()) return null;
        boolean dark = AppTheme.dark(Settings.theme(activity), systemIsDark(activity));
        int theme = dark ? android.R.style.Theme_DeviceDefault_Dialog_Alert
                : android.R.style.Theme_DeviceDefault_Light_Dialog_Alert;
        boolean ar = Settings.isArabic(activity);
        final String target = link != null && link.length() > 0 ? link : RELEASES_PAGE;
        String title = ar ? "إصدار جديد " + Numerals.apply(version) : "Version " + version + " is out";
        final String asset = Settings.updateOfferedAsset(activity);
        String message = asset.length() > 0
                ? (ar ? "فيه نسخة أحدث من التطبيق. هتنزّل جوه التطبيق وبعدين تفتح شاشة التثبيت."
                        : "A newer version of the app is available. It downloads inside the app, then the install screen opens.")
                : (ar ? "فيه نسخة أحدث من التطبيق. التنزيل بيحصل من صفحة الإصدار في المتصفح."
                        : "A newer version of the app is available. The download happens on the release page in your browser.");
        android.app.AlertDialog dialog = new android.app.AlertDialog.Builder(activity, theme)
                .setTitle(title)
                .setMessage(message)
                .setPositiveButton(ar ? "حدّث الآن" : "Update now",
                        new android.content.DialogInterface.OnClickListener() {
                            public void onClick(android.content.DialogInterface dialog, int which) {
                                if (asset.length() > 0) {
                                    // the download, the checks on what arrived and the install
                                    // screen all happen here; the page is only the fallback
                                    UpdateInstall.start(activity, version, asset, target);
                                    return;
                                }
                                try {
                                    activity.startActivity(new android.content.Intent(
                                            android.content.Intent.ACTION_VIEW,
                                            android.net.Uri.parse(target)));
                                } catch (Throwable ignored) {
                                    // no browser: the notification carries the same link
                                }
                            }
                        })
                .setNegativeButton(ar ? "لاحقاً" : "Later",
                        new android.content.DialogInterface.OnClickListener() {
                            public void onClick(android.content.DialogInterface dialog, int which) {
                                // only this screen goes quiet: the offer stands, so the next app
                                // start puts the notice up again until the update is installed
                            }
                        })
                .create();
        try {
            dialog.show();
        } catch (Throwable error) {
            // no window to attach to: the finding stays remembered, and the next screen offers it
            return null;
        }
        return dialog;
    }

    /** The phone's own light or dark mode, which is only what the app's third setting follows. */
    private static boolean systemIsDark(android.content.Context context) {
        try {
            return (context.getResources().getConfiguration().uiMode
                    & android.content.res.Configuration.UI_MODE_NIGHT_MASK)
                    == android.content.res.Configuration.UI_MODE_NIGHT_YES;
        } catch (Throwable error) {
            return false;
        }
    }

    /** The version the package reports, which is what the check compares against. */
    public static String versionName(Context context) {
        try {
            return context.getPackageManager().getPackageInfo(context.getPackageName(), 0).versionName;
        } catch (Throwable error) {
            return "";
        }
    }
}
