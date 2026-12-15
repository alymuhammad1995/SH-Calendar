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
    /**
     * The ids every notification is posted under, moved up in 2.16.33.
     *
     * A notification keeps the artwork it was posted with, and a shade may keep more than that for
     * an id it has seen before. New ids mean the first reminder posted after this version is drawn
     * from nothing but this build.
     */
    private static final int ID_BASE = 7400;
    private static final int MISSED_ID = 7402;
    private static final int EVENT_ID_BASE = 7500;
    private static final int PROBLEM_ID = 7403;

    /**
     * The mark on every notification, on every channel: the app's own icon, not a bell. A small
     * icon is drawn as a silhouette, so it is the launcher's shape in one colour.
     *
     * <p>It is the only icon in the row. Since 2.16.35 the builders set no large icon and no
     * picture style, so nothing is drawn on the right of a notification: the row is the app's
     * mark on the left and the text beside it.
     */
    private static final int SMALL_ICON = R.drawable.ic_stat_sh;

    /** The card drawn once and reused: every reminder row carries the same image. */
    private static volatile android.graphics.Bitmap markBitmap;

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

    /**
     * The app's own launcher icon, as a picture.
     *
     * A shade draws the small icon as a silhouette, and some of them draw a picture beside it
     * instead. Handing them the card itself means both ways end up showing the mark the home
     * screen shows, and neither way can reach a launcher icon the phone cached years ago.
     */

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
            String title = item.title.length() == 0 ? (ar ? "موعد" : "Event") : item.title;
            String line = Phrases.join(ar, when, date);
            android.widget.RemoteViews row = row(context, title, line, tap);
            if (row == null) builder.setStyle(new Notification.BigTextStyle().bigText(line));
            builder.setSmallIcon(SMALL_ICON)
                    .setContentTitle(title)
                    .setContentText(line)
                    .setAutoCancel(true)
                    .setContentIntent(tap);
            if (row != null) {
                builder.setCustomContentView(row);
                builder.setCustomBigContentView(row);
            }
            // two answers, and neither of them changes the calendar on one tap
            builder.addAction(ReminderReceiver.deleteAsk(context, item.eventId, id,
                    ar ? "احذف" : "Delete"));
            builder.addAction(ReminderReceiver.leave(context, id, ar ? "سيبها" : "Leave it"));
            NotificationManager manager = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
            if (manager == null) return false;
            manager.notify(id, builder.build());
            return true;
        } catch (Throwable error) {
            Diag.record(context, "posting an event reminder", error);
            return false;
        }
    }

    /**
     * The white date card, drawn here from the same two glyphs the launcher icon is built from.
     *
     * The row's left mark is our own image of the card, not the system's icon slot and not anything
     * a launcher or a shade may have kept from an older build.
     */
    static android.graphics.Bitmap mark(Context context) {
        android.graphics.Bitmap cached = markBitmap;
        if (cached != null) return cached;
        try {
            int size = Math.max(84, Math.round(42 * context.getResources().getDisplayMetrics().density));
            android.graphics.Bitmap bitmap = android.graphics.Bitmap.createBitmap(size, size,
                    android.graphics.Bitmap.Config.ARGB_8888);
            android.graphics.Canvas canvas = new android.graphics.Canvas(bitmap);
            android.graphics.Paint card = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
            card.setColor(0xFFFFFFFF);
            float radius = size * 0.205f;
            canvas.drawRoundRect(new android.graphics.RectF(0, 0, size, size), radius, radius, card);
            glyph(canvas, context, R.drawable.ic_vword_sat, size);
            glyph(canvas, context, R.drawable.ic_vnum_01, size);
            markBitmap = bitmap;
            return bitmap;
        } catch (Throwable error) {
            Diag.record(context, "drawing the reminder's mark", error);
            return null;
        }
    }

    private static void glyph(android.graphics.Canvas canvas, Context context, int id, int size) {
        android.graphics.drawable.Drawable shape = context.getResources().getDrawable(id);
        shape.setBounds(0, 0, size, size);
        shape.draw(canvas);
    }

    /**
     * The row itself: the card on the left, two lines of text beside it.
     *
     * Null when the layout cannot be built, so every caller can fall back to the system's own row
     * rather than losing the notification.
     */
    static android.widget.RemoteViews row(Context context, String title, String text, PendingIntent tap) {
        try {
            android.widget.RemoteViews view =
                    new android.widget.RemoteViews(context.getPackageName(), R.layout.notif_row);
            view.setTextViewText(R.id.notif_row_title, title == null ? "" : title);
            view.setTextViewText(R.id.notif_row_text, text == null ? "" : text);
            android.graphics.Bitmap bitmap = mark(context);
            if (bitmap != null) view.setImageViewBitmap(R.id.notif_row_icon, bitmap);
            if (tap != null) view.setOnClickPendingIntent(R.id.notif_row, tap);
            return view;
        } catch (Throwable error) {
            Diag.record(context, "building the reminder's row", error);
            return null;
        }
    }

    static final int PROBLEM_UNREADABLE = 1;
    static final int PROBLEM_READ_ONLY = 2;
    static final int PROBLEM_REFUSED = 3;

    /**
     * The reminder becomes its own question: delete this event, or leave it.
     *
     * It replaces the reminder in the same slot rather than stacking beside it, so answering it
     * answers the thing that rang, and nothing is deleted until the yes is pressed.
     */
    public static boolean showEventConfirm(Context context, EventEdit.Record record, int notificationId) {
        try {
            ensureChannel(context);
            if (!allowed(context)) return false;
            boolean ar = Settings.isArabic(context);
            String name = record.title == null || record.title.length() == 0
                    ? (ar ? "الموعد ده" : "this event") : record.title;
            Notification.Builder builder = Build.VERSION.SDK_INT >= 26
                    ? new Notification.Builder(context, CHANNEL)
                    : new Notification.Builder(context);
            String question = ar ? "تحذف «" + name + "»؟" : "Delete \"" + name + "\"?";
            String answer = ar ? "هيتشال من التقويم اللي هو فيه، ومعاه تنبيهه. مفيش حاجة تانية هتتغير."
                    : "It is removed from the calendar it is in, and so is its reminder. Nothing else changes.";
            android.widget.RemoteViews row = row(context, question, answer, null);
            if (row == null) builder.setStyle(new Notification.BigTextStyle().bigText(answer));
            builder.setSmallIcon(SMALL_ICON)
                    .setContentTitle(question)
                    .setContentText(answer)
                    .setAutoCancel(true);
            if (row != null) {
                builder.setCustomContentView(row);
                builder.setCustomBigContentView(row);
            }
            builder.addAction(ReminderReceiver.deleteYes(context, record.eventId, notificationId,
                    ar ? "أيوة، احذف" : "Yes, delete"));
            builder.addAction(ReminderReceiver.leave(context, notificationId, ar ? "لا" : "No"));
            NotificationManager manager = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
            if (manager == null) return false;
            manager.notify(notificationId, builder.build());
            return true;
        } catch (Throwable error) {
            Diag.record(context, "asking whether to delete an event", error);
            return false;
        }
    }

    /** What the app says when the delete cannot happen, or the calendar refused it. */
    public static boolean showEventProblem(Context context, String title, int problem, String reason) {
        return problemNotification(context, PROBLEM_ID, title, problem, reason);
    }

    /**
     * The same answer, in the slot the question was asked in.
     *
     * A refused delete used to leave the question sitting there and put the reason in a second
     * notification somewhere else, so a tap that the calendar refused looked exactly like a tap
     * that did nothing. Answering in the same slot means the question always turns into its answer.
     */
    public static boolean showEventProblem(Context context, int notificationId, String title,
                                           int problem, String reason) {
        return problemNotification(context, notificationId > 0 ? notificationId : PROBLEM_ID,
                title, problem, reason);
    }

    private static boolean problemNotification(Context context, int id, String title, int problem,
                                               String reason) {
        try {
            ensureChannel(context);
            if (!allowed(context)) return false;
            boolean ar = Settings.isArabic(context);
            String name = title == null || title.length() == 0 ? "" : title;
            String message;
            if (problem == PROBLEM_READ_ONLY) {
                message = ar
                        ? "الموعد في تقويم التطبيق مش مسموح له يكتب فيه، فمش هينفع يتحذف من هنا."
                        : "The event is in a calendar this app is not allowed to write to, so it cannot be deleted here.";
            } else if (problem == PROBLEM_REFUSED) {
                message = ar ? "التقويم مارضيش يحذف. اللي رجع منه: " + reason
                        : "The calendar refused the delete. What it returned: " + reason;
            } else {
                message = ar ? "الموعد مش موجود في التقويم دلوقتي."
                        : "The event is not in the calendar any more.";
            }
            Notification.Builder builder = Build.VERSION.SDK_INT >= 26
                    ? new Notification.Builder(context, CHANNEL)
                    : new Notification.Builder(context);
            String heading = name.length() == 0 ? (ar ? "مفيش حذف" : "Nothing was deleted")
                    : name + " — " + (ar ? "مفيش حذف" : "nothing was deleted");
            android.widget.RemoteViews row = row(context, heading, message, null);
            if (row == null) builder.setStyle(new Notification.BigTextStyle().bigText(message));
            builder.setSmallIcon(SMALL_ICON)
                    .setContentTitle(heading)
                    .setContentText(message)
                    .setOnlyAlertOnce(true)
                    .setAutoCancel(true);
            if (row != null) {
                builder.setCustomContentView(row);
                builder.setCustomBigContentView(row);
            }
            NotificationManager manager = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
            if (manager == null) return false;
            manager.notify(id, builder.build());
            return true;
        } catch (Throwable error) {
            Diag.record(context, "saying why an event was not deleted", error);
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
