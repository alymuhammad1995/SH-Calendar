package com.aly.hijricalendar;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/**
 * Asks where the newest version is published, and says something only when there is something to
 * say. One request a day at most, on a thread of its own, and a failure is silence rather than an
 * error in his face: an update check that cannot reach the network is not his problem.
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
            "https://github.com/alymuhammad1995/hijri-calendar-aly/releases";

    public static final String ENDPOINT =
            "https://api.github.com/repos/alymuhammad1995/hijri-calendar-aly/releases/latest";

    /** What the caller hears back. Version and link are empty when there is nothing to show. */
    public interface Listener {
        void onResult(String version, String link);
    }

    private UpdateCheck() {}

    /** Checks only when it is due, which is what every ordinary app start uses. */
    public static void maybeCheck(Context context, Listener listener) {
        if (!Settings.updateCheck(context)) {
            if (listener != null) listener.onResult("", "");
            return;
        }
        if (!Update.dueFor(Settings.updateCheckedAt(context), Settings.updateCheckedVersion(context),
                versionName(context), System.currentTimeMillis())) {
            if (listener != null) listener.onResult("", "");
            return;
        }
        check(context, listener);
    }

    /** Checks now, whatever the clock says, for the button in settings. */
    public static void checkNow(Context context, Listener listener) {
        check(context, listener);
    }

    private static void check(final Context context, final Listener listener) {
        final Context app = context.getApplicationContext();
        final String current = versionName(app);
        final Handler main = new Handler(Looper.getMainLooper());
        new Thread(new Runnable() {
            public void run() {
                final String document = fetch();
                main.post(new Runnable() {
                    public void run() {
                        String version = Update.versionIn(document);
                        String link = Update.linkIn(document);
                        // a check that never reached the server does not count as a check, so the
                        // next app start tries again instead of waiting a whole day
                        if (document.length() > 0) {
                            Settings.setUpdateCheckedAt(app, System.currentTimeMillis());
                            Settings.setUpdateCheckedVersion(app, current);
                        }
                        boolean newer = Update.shouldOffer(version, current, Settings.updateSnoozed(app));
                        // the finding is kept, not just shown: a dialog can not outlive the screen
                        // it was shown on, and every screen here rebuilds itself at some point
                        if (newer) Settings.setUpdateOffered(app, version, link);
                        if (newer) Notifications.showUpdate(app, version, link);
                        if (listener != null) {
                            if (newer) listener.onResult(version, link);
                            else listener.onResult("", "");
                        }
                    }
                });
            }
        }, "update-check").start();
    }

    /** The document, or "" when the request did not get an answer worth reading. */
    private static String fetch() {
        HttpURLConnection connection = null;
        try {
            connection = (HttpURLConnection) new URL(ENDPOINT).openConnection();
            connection.setConnectTimeout(8000);
            connection.setReadTimeout(8000);
            connection.setRequestProperty("Accept", "application/json");
            connection.setRequestProperty("User-Agent", "HijriCalendar");
            int code = connection.getResponseCode();
            if (code < 200 || code >= 300) return "";
            InputStream in = connection.getInputStream();
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[4096];
            int read;
            while ((read = in.read(buffer)) > 0) out.write(buffer, 0, read);
            in.close();
            return out.toString("UTF-8");
        } catch (Throwable error) {
            return "";
        } finally {
            if (connection != null) connection.disconnect();
        }
    }

    /**
     * The in-app notice, the same two answers wherever it is shown: "update now" opens the release
     * page in the browser, and "later" stops this version from asking again so a person who does
     * not want it now is not asked every day. The next version asks once more.
     *
     * Returns the dialog, so the screen that showed it can wait for the answer before doing
     * anything that would replace it. Either answer clears the remembered offer; a notice that is
     * taken away without an answer leaves the offer standing, and the screen puts it back.
     */
    public static android.app.AlertDialog prompt(final android.app.Activity activity, final String version, final String link) {
        if (activity == null || activity.isFinishing()) return null;
        if (android.os.Build.VERSION.SDK_INT >= 17 && activity.isDestroyed()) return null;
        boolean dark = (activity.getResources().getConfiguration().uiMode
                & android.content.res.Configuration.UI_MODE_NIGHT_MASK)
                == android.content.res.Configuration.UI_MODE_NIGHT_YES;
        int theme = dark ? android.R.style.Theme_DeviceDefault_Dialog_Alert
                : android.R.style.Theme_DeviceDefault_Light_Dialog_Alert;
        boolean ar = Settings.isArabic(activity);
        final String target = link != null && link.length() > 0 ? link : RELEASES_PAGE;
        String title = ar ? "إصدار جديد " + Numerals.apply(version) : "Version " + version + " is out";
        String message = ar
                ? "فيه نسخة أحدث من التطبيق. التنزيل بيحصل من صفحة الإصدار في المتصفح."
                : "A newer version of the app is available. The download happens on the release page in your browser.";
        android.app.AlertDialog dialog = new android.app.AlertDialog.Builder(activity, theme)
                .setTitle(title)
                .setMessage(message)
                .setPositiveButton(ar ? "حدّث الآن" : "Update now",
                        new android.content.DialogInterface.OnClickListener() {
                            public void onClick(android.content.DialogInterface dialog, int which) {
                                Settings.clearUpdateOffered(activity);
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
                                Settings.setUpdateSnoozed(activity, version);
                                Settings.clearUpdateOffered(activity);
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

    /** The version the package reports, which is what the check compares against. */
    public static String versionName(Context context) {
        try {
            return context.getPackageManager().getPackageInfo(context.getPackageName(), 0).versionName;
        } catch (Throwable error) {
            return "";
        }
    }
}
