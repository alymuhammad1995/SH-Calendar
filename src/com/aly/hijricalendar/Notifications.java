package com.aly.hijricalendar;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

import java.util.List;

/**
 * The reminder notification and the channel it lives in. The channel is the user's switch:
 * silencing or lowering it in Android settings silences the app, without touching the app.
 */
public final class Notifications {

    public static final String CHANNEL = "reminders";
    public static final String BACKUP_CHANNEL = "backup";
    public static final String UPDATE_CHANNEL = "updates";
    private static final int UPDATE_ID = 4601;
    private static final int BACKUP_ID = 4501;
    private static final int ID_BASE = 4000;
    private static final int MISSED_ID = 4002;
    private static final int EVENT_ID_BASE = 5000;

    /**
     * The mark on every notification, on every channel: the app's own icon, not a bell. A small
     * icon is drawn as a silhouette, so it is the launcher's shape in one colour.
     */
    private static final int SMALL_ICON = R.drawable.ic_stat_mark;

    private Notifications() {}

    public static void ensureChannel(Context context) {
        if (Build.VERSION.SDK_INT < 26) return;
        NotificationManager manager = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (manager == null) return;
        if (manager.getNotificationChannel(CHANNEL) != null) return;
        boolean ar = Settings.isArabic(context);
        NotificationChannel channel = new NotificationChannel(CHANNEL,
                ar ? "تنبيهات المناسبات" : "Occasion reminders", NotificationManager.IMPORTANCE_DEFAULT);
        channel.setDescription(ar ? "تنبيه قبل المناسبة وقبل مواعيدك"
                : "A reminder before an occasion and before your own events");
        channel.enableVibration(true);
        manager.createNotificationChannel(channel);
    }

    public static void ensureBackupChannel(Context context) {
        if (Build.VERSION.SDK_INT < 26) return;
        NotificationManager manager = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (manager == null) return;
        if (manager.getNotificationChannel(BACKUP_CHANNEL) != null) return;
        boolean ar = Settings.isArabic(context);
        NotificationChannel channel = new NotificationChannel(BACKUP_CHANNEL,
                ar ? "النسخة الاحتياطية" : "Backup", NotificationManager.IMPORTANCE_DEFAULT);
        channel.setDescription(ar ? "لما النسخة على الحساب تقف ومحتاجة تسجيل دخول تاني"
                : "When the copy on the account stops and needs signing in again");
        manager.createNotificationChannel(channel);
    }

    /**
     * One notification, replaced rather than stacked, for a backup that stopped. A backup that
     * stops silently is the failure this whole path exists to prevent, so it says so where he
     * will see it even if he never opens the app.
     */
    public static void backupStopped(Context context, String title) {
        try {
            ensureBackupChannel(context);
            if (!allowed(context)) return;
            boolean ar = Settings.isArabic(context);
            Intent open = new Intent(context, MainActivity.class);
            open.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            PendingIntent tap = PendingIntent.getActivity(context, BACKUP_ID, open,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            Notification.Builder builder = Build.VERSION.SDK_INT >= 26
                    ? new Notification.Builder(context, BACKUP_CHANNEL)
                    : new Notification.Builder(context);
            builder.setSmallIcon(SMALL_ICON)
                    .setContentTitle(title == null || title.length() == 0
                            ? (ar ? "النسخة الاحتياطية وقفت" : "The backup stopped") : title)
                    .setContentText(ar ? "افتح الإعدادات ووصّل الحساب تاني عشان النسخة ترجع."
                            : "Open settings and connect the account again so the copy resumes.")
                    .setStyle(new Notification.BigTextStyle().bigText(ar
                            ? "افتح الإعدادات ووصّل الحساب تاني عشان النسخة ترجع."
                            : "Open settings and connect the account again so the copy resumes."))
                    .setOnlyAlertOnce(true)
                    .setAutoCancel(true)
                    .setContentIntent(tap);
            NotificationManager manager = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
            if (manager != null) manager.notify(BACKUP_ID, builder.build());
        } catch (Throwable error) {
            Diag.record(context, "saying the backup stopped", error);
        }
    }

    public static void ensureUpdateChannel(Context context) {
        if (Build.VERSION.SDK_INT < 26) return;
        NotificationManager manager = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (manager == null) return;
        if (manager.getNotificationChannel(UPDATE_CHANNEL) != null) return;
        boolean ar = Settings.isArabic(context);
        NotificationChannel channel = new NotificationChannel(UPDATE_CHANNEL,
                ar ? "تحديثات التطبيق" : "App updates", NotificationManager.IMPORTANCE_DEFAULT);
        channel.setDescription(ar ? "إشعار لما يبقى فيه إصدار جديد"
                : "A notice when a newer version is available");
        manager.createNotificationChannel(channel);
    }

    /**
     * One notification for a newer version, replaced rather than stacked, and tapping it opens the
     * release page in the browser. The app never downloads and installs anything by itself.
     */
    public static void showUpdate(Context context, String version, String link) {
        try {
            ensureUpdateChannel(context);
            if (!allowed(context)) return;
            boolean ar = Settings.isArabic(context);
            String title = ar ? "إصدار جديد " + Numerals.apply(version) : "Version " + version + " is out";
            String body = ar ? "اضغط عشان تفتح التطبيق وتحدّثه." : "Tap to open the app and update it.";
            // Tapping opens the app itself: the update notice there is the one that carries the
            // download and the install, and a notification that jumps to a browser would take him
            // out of the app he is about to update.
            Intent open = new Intent(context, MainActivity.class);
            open.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            PendingIntent tap = PendingIntent.getActivity(context, UPDATE_ID, open,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            Notification.Builder builder = Build.VERSION.SDK_INT >= 26
                    ? new Notification.Builder(context, UPDATE_CHANNEL)
                    : new Notification.Builder(context);
            builder.setSmallIcon(SMALL_ICON)
                    .setContentTitle(title)
                    .setContentText(body)
                    .setOnlyAlertOnce(true)
                    .setAutoCancel(true)
                    .setContentIntent(tap);
            NotificationManager manager = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
            if (manager != null) manager.notify(UPDATE_ID, builder.build());
        } catch (Throwable error) {
            Diag.record(context, "saying there is a new version", error);
        }
    }

    /** Whether the phone will actually show the app's notifications right now. */
    public static boolean allowed(Context context) {
        if (Build.VERSION.SDK_INT >= 33) {
            return context.checkSelfPermission("android.permission.POST_NOTIFICATIONS")
                    == android.content.pm.PackageManager.PERMISSION_GRANTED;
        }
        NotificationManager manager = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        return manager == null || manager.areNotificationsEnabled();
    }

    /**
     * One notification for reminders whose moment passed while the app was not running: newest
     * first, the count in the title, and every line marked late rather than dressed up as on time.
     * One, never a burst, because a phone that was off for a week must not rain notifications.
     */
    public static boolean showMissed(Context context, List<Reminders.Item> items) {
        try {
            ensureChannel(context);
            if (!allowed(context) || items == null || items.isEmpty()) return false;
            boolean ar = Settings.isArabic(context);
            int count = items.size();
            String title = count == 1
                    ? (ar ? "تذكير فاتك" : "You missed a reminder")
                    : (ar ? "فاتوك " + Numerals.apply(count) + " تذكيرات" : "You missed " + count + " reminders");
            StringBuilder lines = new StringBuilder();
            for (int i = 0; i < items.size() && i < 5; i++) {
                if (lines.length() > 0) lines.append('\n');
                lines.append("• ").append(ar ? items.get(i).nameAr : items.get(i).nameEn)
                        .append(" — ").append(dateOf(context, items.get(i), ar));
            }
            if (count > 5) {
                lines.append('\n').append(ar
                        ? "و" + Numerals.apply(count - 5) + " غيرهم" : "and " + (count - 5) + " more");
            }
            String late = ar ? "فات وقتهم والتطبيق كان مقفول." : "Their time passed while the app was closed.";

            Intent open = new Intent(context, MainActivity.class);
            open.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            open.putExtra("day", items.get(0).realDay);
            PendingIntent tap = PendingIntent.getActivity(context, MISSED_ID, open,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

            Notification.Builder builder = Build.VERSION.SDK_INT >= 26
                    ? new Notification.Builder(context, CHANNEL)
                    : new Notification.Builder(context);
            builder.setSmallIcon(SMALL_ICON)
                    .setContentTitle(title)
                    .setContentText(late)
                    .setStyle(new Notification.BigTextStyle().bigText(late + "\n" + lines))
                    .setOnlyAlertOnce(true)
                    .setAutoCancel(true)
                    .setContentIntent(tap);
            NotificationManager manager = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
            if (manager == null) return false;
            manager.notify(MISSED_ID, builder.build());
            return true;
        } catch (Throwable error) {
            Diag.record(context, "saying what was missed", error);
            return false;
        }
    }

    /**
     * One event's own reminder, at the minute the event asked for. Tapping opens the app on the
     * event's day. Late is said out loud rather than dressed up as on time.
     */
    public static boolean showEvent(Context context, EventAlarms.Item item, long nowMillis) {
        try {
            ensureChannel(context);
            if (!allowed(context)) return false;
            boolean ar = Settings.isArabic(context);
            String when = EventAlarms.when(item.startMillis, nowMillis, ar);
            int[] g = HijriCal.dayNumberToGreg(EventAlarms.dayOf(item.startMillis));
            String date = g == null ? "" : HijriCal.formatGreg(g, ar);
            Intent open = new Intent(context, MainActivity.class);
            open.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            open.putExtra("day", EventAlarms.dayOf(item.startMillis));
            int id = EVENT_ID_BASE + (int) (item.eventId & 0xFFFF);
            PendingIntent tap = PendingIntent.getActivity(context, id, open,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            Notification.Builder builder = Build.VERSION.SDK_INT >= 26
                    ? new Notification.Builder(context, CHANNEL)
                    : new Notification.Builder(context);
            builder.setSmallIcon(SMALL_ICON)
                    .setContentTitle(item.title.length() == 0 ? (ar ? "موعد" : "Event") : item.title)
                    .setContentText(Phrases.join(ar, when, date))
                    .setStyle(new Notification.BigTextStyle().bigText(Phrases.join(ar, when, date)))
                    .setAutoCancel(true)
                    .setContentIntent(tap);
            NotificationManager manager = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
            if (manager == null) return false;
            manager.notify(id, builder.build());
            return true;
        } catch (Throwable error) {
            Diag.record(context, "posting an event reminder", error);
            return false;
        }
    }

    /** One date, the same rule the row uses: religious occasions read Hijri, everything else Gregorian. */
    static String dateOf(Context context, Reminders.Item item, boolean arabic) {
        int[] h = HijriCal.fromDayNumber(item.realDay + Settings.adjust(context));
        int[] g = HijriCal.dayNumberToGreg(item.realDay);
        if (h == null || g == null) return "";
        return item.hijri ? HijriCal.formatHijri(h, arabic) : HijriCal.formatGreg(g, arabic);
    }

    /** Posts one reminder. Tapping it opens that day in the app. True when it actually posted. */
    public static boolean show(Context context, Reminders.Item item) {
        try {
            ensureChannel(context);
            if (!allowed(context)) return false;
            boolean ar = Settings.isArabic(context);
            String name = ar ? item.nameAr : item.nameEn;
            String when = Reminders.when(item.remindDay, item.realDay, ar);
            int[] h = HijriCal.fromDayNumber(item.realDay + Settings.adjust(context));
            int[] g = HijriCal.dayNumberToGreg(item.realDay);
            // one date, the same rule the row uses: religious occasions read Hijri, everything
            // else reads Gregorian
            String date = "";
            if (h != null && g != null) {
                date = item.hijri ? HijriCal.formatHijri(h, ar) : HijriCal.formatGreg(g, ar);
            }

            Intent open = new Intent(context, MainActivity.class);
            open.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            open.putExtra("day", item.realDay);
            PendingIntent tap = PendingIntent.getActivity(context, Reminders.notificationId(item), open,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

            Notification.Builder builder = Build.VERSION.SDK_INT >= 26
                    ? new Notification.Builder(context, CHANNEL)
                    : new Notification.Builder(context);
            builder.setSmallIcon(SMALL_ICON)
                    .setContentTitle(name)
                    .setContentText(Phrases.join(ar, when, date))
                    .setStyle(new Notification.BigTextStyle().bigText(Phrases.join(ar, when, date)))
                    .setAutoCancel(true)
                    .setContentIntent(tap);
            NotificationManager manager = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
            if (manager == null) return false;
            manager.notify(ID_BASE + (Reminders.notificationId(item) & 0xFFFF), builder.build());
            return true;
        } catch (Throwable error) {
            Diag.record(context, "posting a reminder", error);
            return false;
        }
    }
}
