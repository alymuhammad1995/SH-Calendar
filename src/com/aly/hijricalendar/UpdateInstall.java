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
    private static boolean running;
    private static volatile boolean cancelled;

    private UpdateInstall() {}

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
        // Android 8 and later: installing an APK from an app needs his permission for this app.
        if (Build.VERSION.SDK_INT >= 26 && !activity.getPackageManager().canRequestPackageInstalls()) {
            allowInstalls(activity, ar);
            return;
        }
        if (running) return;
        running = true;
        cancelled = false;

        final Handler main = new Handler(Looper.getMainLooper());
        final LinearLayout body = new LinearLayout(activity);
        body.setOrientation(LinearLayout.VERTICAL);
        int pad = Math.round(20 * activity.getResources().getDisplayMetrics().density);
        body.setPadding(pad, pad / 2, pad, 0);
        final TextView line = new TextView(activity);
        line.setText(ar ? "بنزّل التحديث…" : "Downloading the update…");
        body.addView(line);
        final ProgressBar bar = new ProgressBar(activity, null, android.R.attr.progressBarStyleHorizontal);
        bar.setMax(100);
        bar.setIndeterminate(true);
        body.addView(bar, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        final AlertDialog progress = new AlertDialog.Builder(activity, dialogTheme(activity, ar))
                .setTitle(ar ? "تحديث " + Numerals.apply(version) : "Updating to " + version)
                .setView(body)
                .setNegativeButton(ar ? "إلغاء" : "Cancel",
                        new android.content.DialogInterface.OnClickListener() {
                            public void onClick(android.content.DialogInterface dialog, int which) {
                                // the worker stops on its next read and clears the flag itself, so
                                // a second tap cannot start a download beside one still writing
                                cancelled = true;
                            }
                        })
                .create();
        // The window belongs to the download while the download runs: a stray touch on the page
        // behind it, or the back gesture, used to close it and leave the download going with
        // nothing on screen to say so. Only the Cancel button ends it, and that button stops the
        // download rather than hiding it.
        progress.setCancelable(false);
        progress.setCanceledOnTouchOutside(false);
        try {
            progress.show();
        } catch (Throwable ignored) {
            running = false;
            return;
        }

        final File target = new File(UpdateFiles.folder(activity), "SH-Calendar-" + safe(version) + ".apk");
        new Thread(new Runnable() {
            public void run() {
                // the folder holds this download and nothing else: an older attempt is not a
                // file anyone can install, and leaving it there only takes space
                File[] old = UpdateFiles.folder(activity).listFiles();
                if (old != null) {
                    for (File file : old) {
                        if (!file.equals(target)) file.delete();
                    }
                }
                final String failure = download(asset, target, new Progress() {
                    public void onProgress(final int percent) {
                        main.post(new Runnable() {
                            public void run() {
                                if (cancelled) return;
                                bar.setIndeterminate(false);
                                bar.setProgress(percent);
                                line.setText((ar ? "بنزّل التحديث… " : "Downloading the update… ")
                                        + Numerals.apply(String.valueOf(percent)) + "%");
                            }
                        });
                    }
                });
                if (cancelled) {
                    target.delete();
                    return;
                }
                final String verdict = failure != null ? failure : check(activity, target);
                main.post(new Runnable() {
                    public void run() {
                        running = false;
                        dismiss(progress);
                        if (cancelled) return;
                        if (verdict != null) {
                            target.delete();
                            offerPage(activity, page, why(verdict, ar));
                            return;
                        }
                        install(activity, target);
                    }
                });
            }
        }, "update-download").start();
    }

    /** Asks him to allow this app to install packages, and says where that switch lives. */
    private static void allowInstalls(final Activity activity, boolean ar) {
        new AlertDialog.Builder(activity, dialogTheme(activity, ar))
                .setTitle(ar ? "محتاج إذن التثبيت" : "Permission needed")
                .setMessage(ar
                        ? "عشان التطبيق يثبّت التحديث بنفسه، لازم تسمح له بالتثبيت من داخل التطبيق. هفتحلك الإعدادات، دوّر على «تثبيت تطبيقات غير معروفة» وفعّلها للتطبيق ده، وبعدين ارجع جرّب تاني."
                        : "To install the update itself, the app needs your permission to install apps. I will open the settings; turn on \"Install unknown apps\" for this app, then come back and try again.")
                .setPositiveButton(ar ? "افتح الإعدادات" : "Open settings",
                        new android.content.DialogInterface.OnClickListener() {
                            public void onClick(android.content.DialogInterface dialog, int which) {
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
                .setNegativeButton(ar ? "لاحقاً" : "Later", null)
                .show();
    }

    /** The file did not come, or did not come whole. The release page is the manual route. */
    private static void offerPage(final Activity activity, final String page, String why) {
        boolean ar = Settings.isArabic(activity);
        final String target = page != null && page.length() > 0 ? page : UpdateCheck.RELEASES_PAGE;
        new AlertDialog.Builder(activity, dialogTheme(activity, ar))
                .setTitle(ar ? "التحديث ما تمّش" : "The update did not go through")
                .setMessage(why + "\n\n" + (ar ? "تقدر تنزّله بنفسك من صفحة الإصدار."
                        : "You can download it yourself from the release page."))
                .setPositiveButton(ar ? "افتح صفحة الإصدار" : "Open the release page",
                        new android.content.DialogInterface.OnClickListener() {
                            public void onClick(android.content.DialogInterface dialog, int which) {
                                try {
                                    activity.startActivity(new Intent(Intent.ACTION_VIEW,
                                            Uri.parse(target)));
                                } catch (Throwable ignored) {
                                    // nothing left to offer
                                }
                            }
                        })
                .setNegativeButton(ar ? "إلغاء" : "Cancel", null)
                .show();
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
