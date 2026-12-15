package com.aly.hijricalendar;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;

/**
 * The update, from inside the app: fetch the release's own APK, check what arrived, then hand it to
 * the system installer. No browser and no GitHub page in the way.
 *
 * What this cannot remove, and does not pretend to: Android always shows its own confirmation
 * before anything is installed, and the first time it will ask him to allow installs from this app.
 * Everything up to those two screens happens here.
 */
public final class UpdateInstall {

    /** Set while a download runs, so a second tap cannot start a second one. */
    private static volatile boolean running;
    private static volatile boolean cancelled;
    /** How far the download has got, kept here so a window rebuilt after a screen rebuild is honest. */
    private static volatile int percent;
    private static volatile String runningVersion = "";
    /** The window that is up, and the views inside it that the download writes into. */
    private static volatile AlertDialog window;
    private static volatile Activity host;
    private static volatile ProgressBar bar;
    private static volatile TextView line;
    /**
     * The download he asked for before the phone's install permission was on.
     *
     * Tapping "Update now" without that permission used to open a settings screen and forget the
     * request, so he had to find the notice again and tap it a second time. The request is kept
     * here and started the moment the screen comes back with the permission on.
     */
    private static volatile String waitingVersion = "";
    private static volatile String waitingAsset = "";
    private static volatile String waitingPage = "";
    private static volatile boolean waiting;

    private UpdateInstall() {}

    /** Whether a download is running, so the screen knows to leave the window alone. */
    public static boolean running() {
        return running;
    }

    /**
     * Starts the whole thing: permission, download, checks, install screen.
     *
     * version is what the notice offered, asset is the file the release named, and page is the
     * release page, kept for the cases where downloading is not the answer.
     */
    public static void start(final Activity activity, final String version, final String asset,
                             final String page) {
        if (activity == null || activity.isFinishing()) return;
        final boolean ar = Settings.isArabic(activity);
        if (asset == null || asset.length() == 0) {
            offerPage(activity, page, ar ? "مفيش ملف تحديث في الإصدار ده. تقدر تنزّله من صفحة الإصدار."
                    : "This release carries no update file. You can download it from the release page.");
            return;
        }
        if (running) {
            // one download at a time: a second tap puts the window back instead of starting another
            showProgress(activity);
            return;
        }
        // Android 8 and later: installing an APK from an app needs his permission for this app.
        if (Build.VERSION.SDK_INT >= 26 && !activity.getPackageManager().canRequestPackageInstalls()) {
            waiting = true;
            waitingVersion = version;
            waitingAsset = asset;
            waitingPage = page;
            allowInstalls(activity, ar);
            return;
        }
        waiting = false;
        running = true;
        cancelled = false;
        percent = 0;
        runningVersion = version == null ? "" : version;
        showProgress(activity);

        final Activity owner = activity;
        final Handler main = new Handler(Looper.getMainLooper());
        final File target = new File(UpdateFiles.folder(activity), "SH-Calendar-" + safe(version) + ".apk");
        new Thread(new Runnable() {
            public void run() {
                // the folder holds this download and nothing else: an older attempt is not a
                // file anyone can install, and leaving it there only takes space
                File[] old = UpdateFiles.folder(owner).listFiles();
                if (old != null) {
                    for (File file : old) {
                        if (!file.equals(target)) file.delete();
                    }
                }
                final String failure = download(asset, target, new Progress() {
                    public void onProgress(final int value) {
                        percent = value;
                        main.post(new Runnable() {
                            public void run() {
                                paint(value);
                            }
                        });
                    }
                });
                if (cancelled) {
                    target.delete();
                    // a cancelled download must not leave the app thinking one is still running
                    running = false;
                    main.post(new Runnable() {
                        public void run() {
                            closeWindow();
                        }
                    });
                    return;
                }
                final String verdict = failure != null ? failure : check(owner, target);
                main.post(new Runnable() {
                    public void run() {
                        running = false;
                        closeWindow();
                        if (cancelled) return;
                        if (verdict != null) {
                            target.delete();
                            failed(owner, version, asset, page, why(verdict, ar), ar);
                            return;
                        }
                        ready(owner, target, ar);
                    }
                });
            }
        }, "update-download").start();
    }

    /**
     * Called from the screen's onResume.
     *
     * It does two jobs. A download that is still running gets its window back when the screen
     * under it was rebuilt, because a dialog belongs to the screen that showed it and a rebuilt
     * screen takes it away. And a download that was waiting for the install permission starts the
     * moment he comes back with that permission on.
     */
    public static void attach(final Activity activity) {
        if (activity == null || activity.isFinishing()) return;
        if (running) {
            if (window == null || !window.isShowing() || host != activity) showProgress(activity);
            return;
        }
        if (waiting) {
            boolean allowed = Build.VERSION.SDK_INT < 26
                    || activity.getPackageManager().canRequestPackageInstalls();
            if (allowed) {
                String version = waitingVersion;
                String asset = waitingAsset;
                String page = waitingPage;
                waiting = false;
                start(activity, version, asset, page);
            }
        }
    }

    /**
     * The download's own window: a title, a line that counts, and a bar that fills.
     *
     * It cannot be dismissed by a touch outside it or by the back gesture. The only thing that ends
     * it early is the Cancel button, and that button stops the download rather than hiding it.
     */
    private static void showProgress(final Activity activity) {
        final boolean ar = Settings.isArabic(activity);
        LinearLayout body = new LinearLayout(activity);
        body.setOrientation(LinearLayout.VERTICAL);
        int pad = Math.round(20 * activity.getResources().getDisplayMetrics().density);
        body.setPadding(pad, pad / 2, pad, 0);
        TextView text = new TextView(activity);
        text.setText(progressLine(ar, percent));
        body.addView(text);
        ProgressBar progress = new ProgressBar(activity, null, android.R.attr.progressBarStyleHorizontal);
        progress.setMax(100);
        progress.setProgress(percent);
        progress.setIndeterminate(percent <= 0);
        body.addView(progress, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        AlertDialog dialog = new AlertDialog.Builder(activity, dialogTheme(activity, ar))
                .setTitle(ar ? "تحديث " + Numerals.apply(runningVersion) : "Updating to " + runningVersion)
                .setView(body)
                .setNegativeButton(ar ? "إلغاء" : "Cancel",
                        new android.content.DialogInterface.OnClickListener() {
                            public void onClick(android.content.DialogInterface d, int which) {
                                // the worker stops on its next read and clears the flags itself, so
                                // a second tap cannot start a download beside one still writing
                                cancelled = true;
                            }
                        })
                .create();
        dialog.setCancelable(false);
        dialog.setCanceledOnTouchOutside(false);
        try {
            dialog.show();
        } catch (Throwable error) {
            return;
        }
        window = dialog;
        host = activity;
        bar = progress;
        line = text;
    }

    /** Writes the download's progress into the window that is up, whichever screen owns it. */
    private static void paint(int value) {
        ProgressBar progress = bar;
        TextView text = line;
        if (progress != null) {
            progress.setIndeterminate(value <= 0);
            progress.setProgress(value);
        }
        if (text != null) text.setText(progressLine(Settings.isArabic(text.getContext()), value));
    }

    private static String progressLine(boolean ar, int value) {
        String counted = Numerals.apply(String.valueOf(Math.max(0, Math.min(100, value))));
        return ar ? "بنزّل التحديث… " + counted + "%" : "Downloading the update… " + counted + "%";
    }

    /** Takes the download's window away and forgets the views inside it. */
    private static void closeWindow() {
        AlertDialog dialog = window;
        window = null;
        bar = null;
        line = null;
        host = null;
        dismiss(dialog);
    }

    /** The file arrived and checked out: the window says so and the install starts from it. */
    private static void ready(final Activity activity, final File file, final boolean ar) {
        try {
            AlertDialog dialog = new AlertDialog.Builder(activity, dialogTheme(activity, ar))
                    .setTitle(ar ? "التحديث نزل" : "The update is downloaded")
                    .setMessage(ar
                            ? "اضغط «تثبيت» وكمّل من شاشة التثبيت بتاعة التليفون."
                            : "Tap Install and finish on the phone's own install screen.")
                    .setPositiveButton(ar ? "تثبيت" : "Install",
                            new android.content.DialogInterface.OnClickListener() {
                                public void onClick(android.content.DialogInterface d, int which) {
                                    install(activity, file);
                                }
                            })
                    .setNegativeButton(ar ? "لاحقاً" : "Later", null)
                    .create();
            dialog.setCancelable(false);
            dialog.setCanceledOnTouchOutside(false);
            dialog.show();
        } catch (Throwable error) {
            // no screen left to show it on: the file is there, and the notice offers it again
            install(activity, file);
        }
    }

    /** The download did not go through: the window says why, and offers another go. */
    private static void failed(final Activity activity, final String version, final String asset,
                               final String page, String reason, final boolean ar) {
        final String target = page != null && page.length() > 0 ? page : UpdateCheck.RELEASES_PAGE;
        try {
            AlertDialog dialog = new AlertDialog.Builder(activity, dialogTheme(activity, ar))
                    .setTitle(ar ? "التحديث ما تمّش" : "The update did not go through")
                    .setMessage(reason + "\n\n" + (ar ? "تقدر تجرّب تاني دلوقتي، أو تنزّله بنفسك من صفحة الإصدار."
                            : "You can try again now, or download it yourself from the release page."))
                    .setPositiveButton(ar ? "جرّب تاني" : "Try again",
                            new android.content.DialogInterface.OnClickListener() {
                                public void onClick(android.content.DialogInterface d, int which) {
                                    start(activity, version, asset, page);
                                }
                            })
                    .setNeutralButton(ar ? "صفحة الإصدار" : "Release page",
                            new android.content.DialogInterface.OnClickListener() {
                                public void onClick(android.content.DialogInterface d, int which) {
                                    try {
                                        activity.startActivity(new Intent(Intent.ACTION_VIEW,
                                                Uri.parse(target)));
                                    } catch (Throwable ignored) {
                                        // nothing left to offer
                                    }
                                }
                            })
                    .setNegativeButton(ar ? "إغلاق" : "Close", null)
                    .create();
            dialog.setCancelable(false);
            dialog.setCanceledOnTouchOutside(false);
            dialog.show();
        } catch (Throwable error) {
            Diag.record(activity, "saying the update did not go through", error);
        }
    }

    /**
     * Asks him to allow this app to install packages, and says where that switch lives.
     *
     * The window cannot be waved away, because waving it away is what left him with no download
     * and nothing on screen to say why: the request is kept and starts as soon as the permission
     * is on and this screen comes back.
     */
    private static void allowInstalls(final Activity activity, boolean ar) {
        try {
            AlertDialog dialog = new AlertDialog.Builder(activity, dialogTheme(activity, ar))
                    .setTitle(ar ? "محتاج إذن التثبيت" : "Permission needed")
                    .setMessage(ar
                            ? "عشان التطبيق يثبّت التحديث بنفسه، لازم تسمح له بالتثبيت من داخل التطبيق. هفتحلك الإعدادات، دوّر على «تثبيت تطبيقات غير معروفة» وفعّلها للتطبيق ده، وبعدين ارجع للتطبيق وهيكمّل التنزيل لوحده."
                            : "To install the update itself, the app needs your permission to install apps. I will open the settings; turn on \"Install unknown apps\" for this app, then come back and the download continues on its own.")
                    .setPositiveButton(ar ? "افتح الإعدادات" : "Open settings",
                            new android.content.DialogInterface.OnClickListener() {
                                public void onClick(android.content.DialogInterface d, int which) {
                                    try {
                                        Intent intent = new Intent(
                                                android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                                                Uri.parse("package:" + activity.getPackageName()));
                                        activity.startActivity(intent);
                                    } catch (Throwable ignored) {
                                        // no such screen on this phone: the release page still works
                                    }
                                }
                            })
                    .setNegativeButton(ar ? "لاحقاً" : "Later",
                            new android.content.DialogInterface.OnClickListener() {
                                public void onClick(android.content.DialogInterface d, int which) {
                                    waiting = false;
                                }
                            })
                    .create();
            dialog.setCancelable(false);
            dialog.setCanceledOnTouchOutside(false);
            dialog.show();
        } catch (Throwable error) {
            Diag.record(activity, "asking for the install permission", error);
        }
    }

    /** Nothing can be downloaded here: the release page is the manual route, and it stays up. */
    private static void offerPage(final Activity activity, final String page, String why) {
        boolean ar = Settings.isArabic(activity);
        final String target = page != null && page.length() > 0 ? page : UpdateCheck.RELEASES_PAGE;
        try {
            AlertDialog dialog = new AlertDialog.Builder(activity, dialogTheme(activity, ar))
                    .setTitle(ar ? "التحديث ما تمّش" : "The update did not go through")
                    .setMessage(why + "\n\n" + (ar ? "تقدر تنزّله بنفسك من صفحة الإصدار."
                            : "You can download it yourself from the release page."))
                    .setPositiveButton(ar ? "افتح صفحة الإصدار" : "Open the release page",
                            new android.content.DialogInterface.OnClickListener() {
                                public void onClick(android.content.DialogInterface d, int which) {
                                    try {
                                        activity.startActivity(new Intent(Intent.ACTION_VIEW,
                                                Uri.parse(target)));
                                    } catch (Throwable ignored) {
                                        // nothing left to offer
                                    }
                                }
                            })
                    .setNegativeButton(ar ? "إغلاق" : "Close", null)
                    .create();
            dialog.setCancelable(false);
            dialog.setCanceledOnTouchOutside(false);
            dialog.show();
        } catch (Throwable error) {
            Diag.record(activity, "saying the update did not go through", error);
        }
    }

    /** Opens the system installer on the downloaded file, over this app. */
    private static void install(final Activity activity, File file) {
        try {
            Intent intent = new Intent(Intent.ACTION_VIEW);
            intent.setDataAndType(UpdateFiles.uriFor(file.getName()),
                    "application/vnd.android.package-archive");
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
            activity.startActivity(intent);
        } catch (Throwable error) {
            offerPage(activity, Settings.updateOfferedLink(activity),
                    Settings.isArabic(activity) ? "مش قادر أفتح شاشة التثبيت على التليفون ده."
                            : "Could not open the install screen on this phone.");
        }
    }

    /** What the download reported: null when it finished, or the reason it did not. */
    private interface Progress {
        void onProgress(int percent);
    }

    /**
     * The download itself. Returns null when the whole file arrived, or a short reason when it did
     * not: a connection that never opened, a refusal, or a file shorter than its own length.
     */
    private static String download(String asset, File target, Progress progress) {
        HttpURLConnection connection = null;
        FileOutputStream out = null;
        try {
            connection = (HttpURLConnection) new URL(asset).openConnection();
            connection.setConnectTimeout(15000);
            connection.setReadTimeout(20000);
            connection.setInstanceFollowRedirects(true);
            connection.setRequestProperty("Accept", "application/octet-stream");
            connection.setRequestProperty("User-Agent", "HijriCalendar");
            int code = connection.getResponseCode();
            if (code < 200 || code >= 300) return "http";
            long total = connection.getContentLength();
            InputStream in = connection.getInputStream();
            out = new FileOutputStream(target);
            byte[] buffer = new byte[16384];
            long done = 0;
            int read;
            int lastPercent = -1;
            while ((read = in.read(buffer)) > 0) {
                if (cancelled) return "cancelled";
                out.write(buffer, 0, read);
                done += read;
                if (total > 0) {
                    int percent = (int) Math.min(100, done * 100 / total);
                    if (percent != lastPercent) {
                        lastPercent = percent;
                        progress.onProgress(percent);
                    }
                }
            }
            in.close();
            out.flush();
            out.close();
            out = null;
            if (total > 0 && done < total) return "short";
            return null;
        } catch (Throwable error) {
            return "network";
        } finally {
            try {
                if (out != null) out.close();
            } catch (Throwable ignored) {
                // nothing to do about a file that will be deleted
            }
            if (connection != null) connection.disconnect();
        }
    }

    /**
     * Whether the file that arrived is the update it claims to be: an APK, this app, newer than
     * what is installed, and signed by the same key. Returns null when it may be installed.
     */
    private static String check(Activity activity, File file) {
        try {
            PackageManager pm = activity.getPackageManager();
            int flags = Build.VERSION.SDK_INT >= 28
                    ? PackageManager.GET_SIGNING_CERTIFICATES : PackageManager.GET_SIGNATURES;
            PackageInfo archive = pm.getPackageArchiveInfo(file.getAbsolutePath(), flags);
            PackageInfo installed = pm.getPackageInfo(activity.getPackageName(), flags);
            String verdict = Update.verdict(archive != null,
                    archive == null ? null : archive.packageName,
                    activity.getPackageName(),
                    archive == null ? 0 : code(archive),
                    installed == null ? 0 : code(installed),
                    archive == null ? null : signer(archive),
                    installed == null ? null : signer(installed));
            return verdict.length() == 0 ? null : verdict;
        } catch (Throwable error) {
            return Update.NOT_AN_APK;
        }
    }

    /** The version code, which is a long on Android 9 and an int before it. */
    private static long code(PackageInfo info) {
        if (Build.VERSION.SDK_INT >= 28) return info.getLongVersionCode();
        return info.versionCode;
    }

    /** The SHA-256 of the certificate the APK is signed with, or null when it carries none. */
    private static String signer(PackageInfo info) {
        Signature[] signatures = null;
        if (Build.VERSION.SDK_INT >= 28) {
            if (info.signingInfo != null) {
                signatures = info.signingInfo.hasMultipleSigners()
                        ? info.signingInfo.getApkContentsSigners()
                        : info.signingInfo.getSigningCertificateHistory();
            }
        } else {
            signatures = info.signatures;
        }
        if (signatures == null || signatures.length == 0) return null;
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(signatures[0].toByteArray());
            StringBuilder text = new StringBuilder();
            for (byte b : hash) {
                String hex = Integer.toHexString(b & 0xFF);
                if (hex.length() == 1) text.append('0');
                text.append(hex);
            }
            return text.toString();
        } catch (Throwable error) {
            return null;
        }
    }

    /** Why a file was refused, in his language, without pretending it was his fault. */
    private static String why(String verdict, boolean ar) {
        if (Update.NOT_AN_APK.equals(verdict)) {
            return ar ? "الملف اللي وصل مش ملف تثبيت صالح." : "What arrived is not a valid install file.";
        }
        if (Update.WRONG_PACKAGE.equals(verdict)) {
            return ar ? "الملف اللي وصل مش بتاع التطبيق ده." : "What arrived belongs to a different app.";
        }
        if (Update.WRONG_KEY.equals(verdict)) {
            return ar ? "الملف اللي وصل مش موقّع بنفس مفتاح التطبيق، فالتليفون مش هيقبله."
                    : "What arrived is not signed with this app's key, so the phone would refuse it.";
        }
        if (Update.NOT_NEWER.equals(verdict)) {
            return ar ? "الملف اللي وصل مش أحدث من النسخة اللي عندك." : "What arrived is not newer than the version you have.";
        }
        if ("http".equals(verdict)) {
            return ar ? "السيرفر رفض تنزيل الملف." : "The server refused the download.";
        }
        if ("short".equals(verdict)) {
            return ar ? "التنزيل وقف قبل الآخر، فالملف ناقص." : "The download stopped early, so the file is incomplete.";
        }
        return ar ? "مش قادر أنزّل التحديث. يمكن الشبكة قطعت." : "Could not download the update. The connection may have dropped.";
    }

    private static int dialogTheme(Activity activity, boolean ar) {
        boolean dark = AppTheme.dark(Settings.theme(activity), systemDark(activity));
        return dark ? android.R.style.Theme_DeviceDefault_Dialog_Alert
                : android.R.style.Theme_DeviceDefault_Light_Dialog_Alert;
    }

    private static boolean systemDark(Activity activity) {
        try {
            return (activity.getResources().getConfiguration().uiMode
                    & android.content.res.Configuration.UI_MODE_NIGHT_MASK)
                    == android.content.res.Configuration.UI_MODE_NIGHT_YES;
        } catch (Throwable error) {
            return false;
        }
    }

    /** A version string safe to use as a file name. */
    private static String safe(String version) {
        if (version == null) return "update";
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < version.length(); i++) {
            char c = version.charAt(i);
            out.append(Character.isLetterOrDigit(c) || c == '.' || c == '-' || c == '_' ? c : '_');
        }
        return out.length() == 0 ? "update" : out.toString();
    }

    private static void dismiss(AlertDialog dialog) {
        try {
            if (dialog != null && dialog.isShowing()) dialog.dismiss();
        } catch (Throwable ignored) {
            // the screen may already be gone
        }
    }
}
