package com.aly.hijricalendar;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.provider.DocumentsContract;

import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

/**
 * The copy of the user's occasions that does not depend on Google.
 *
 * It writes the same text the manual export writes, into a folder the user picked once, and
 * rewrites it after every change and once a day. Picking a folder once is what makes it silent
 * afterwards: the permission is persisted, so no prompt and no storage permission is ever needed
 * again, and the file lands somewhere the user chose rather than somewhere the app invented.
 *
 * Until a folder is picked it writes into the app's own folder on the phone, which needs no
 * permission at all. That copy is readable from a computer over USB, and the screen says so
 * plainly instead of implying it is somewhere better.
 *
 * An empty occasion list is never written over a good file: a backup that erases itself the
 * first time the store fails to read would be worse than none.
 */
public final class Backup {

    public static final String FILE_NAME = "hijri-occasions.txt";
    private static final long DAY_MS = 86400000L;
    private static final int REQUEST = 7300;
    private static final java.util.concurrent.atomic.AtomicBoolean DIRTY =
            new java.util.concurrent.atomic.AtomicBoolean(false);

    private Backup() {}

    /** Writes the current occasions now. Safe to call from any thread. */
    public static boolean writeNow(Context context) {
        try {
            String raw = PersonalStore.raw(context);
            if (raw == null || raw.trim().length() == 0) return false;
            String text = "# Hijri Calendar occasions\n# written "
                    + new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(new Date()) + "\n" + raw;
            byte[] bytes = text.getBytes("UTF-8");
            boolean written = writeToFolder(context, bytes);
            if (!written) written = writeToAppFolder(context, bytes);
            if (written) Settings.setBackupAt(context, System.currentTimeMillis());
            return written;
        } catch (Throwable error) {
            Diag.record(context, "writing the backup file", error);
            return false;
        }
    }

    /**
     * Writes after a change, once the typing has stopped for a moment.
     *
     * A change that arrives while a write is already running marks the store dirty again instead
     * of being dropped, and the running write goes round once more. That is the difference
     * between a backup that keeps up with an editing session and one that misses the last edit.
     */
    public static void afterChange(final Context context) {
        DIRTY.set(true);
        boolean started = Work.submit("backup", new Work.Job() {
            public void run() {
                while (DIRTY.getAndSet(false)) {
                    try {
                        Thread.sleep(1200);
                    } catch (InterruptedException ignored) {
                        // carry on and write
                    }
                    writeNow(context);
                }
            }
        }, null);
        if (!started) {
            Work.delay(2500L, new Runnable() {
                public void run() {
                    afterChange(context);
                }
            });
        }
    }

    /** Writes on open when the last copy is older than a day. */
    public static void ensureFresh(final Context context) {
        if (System.currentTimeMillis() - Settings.backupAt(context) < 20 * 3600000L) return;
        Work.submit("backup", new Work.Job() {
            public void run() {
                writeNow(context);
            }
        }, null);
    }

    /** Arms the daily write. Safe to call on every open: the same alarm is replaced, not added. */
    public static void schedule(Context context) {
        try {
            AlarmManager alarms = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
            if (alarms == null) return;
            Intent intent = new Intent(context, BackupReceiver.class);
            intent.setAction(BackupReceiver.ACTION);
            PendingIntent fire = PendingIntent.getBroadcast(context, REQUEST, intent,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            Calendar when = Calendar.getInstance();
            when.set(Calendar.HOUR_OF_DAY, 3);
            when.set(Calendar.MINUTE, 10);
            when.set(Calendar.SECOND, 0);
            when.set(Calendar.MILLISECOND, 0);
            if (when.getTimeInMillis() <= System.currentTimeMillis()) when.add(Calendar.DAY_OF_MONTH, 1);
            alarms.setInexactRepeating(AlarmManager.RTC, when.getTimeInMillis(), DAY_MS, fire);
        } catch (Throwable error) {
            Diag.record(context, "arming the daily backup", error);
        }
    }

    /** The folder the user picked, or "" when they never did. */
    public static String folder(Context context) {
        return Settings.backupFolder(context);
    }

    public static void setFolder(Context context, String uri) {
        Settings.setBackupFolder(context, uri == null ? "" : uri);
    }

    /** Where the copy goes, in words the user can act on. */
    public static String describe(Context context, boolean arabic) {
        String uri = folder(context);
        if (uri.length() == 0) {
            return arabic
                    ? "مجلد التطبيق نفسه على التليفون. تقدر توصله من الكمبيوتر بالكابل، أو تختار مجلد تاني."
                    : "The app's own folder on the phone. You can reach it from a computer over USB, or pick another folder.";
        }
        return arabic
                ? "المجلد اللي اخترته، والملف اسمه " + FILE_NAME
                : "The folder you picked, with the file named " + FILE_NAME;
    }

    /**
     * Writes into the folder the user picked.
     *
     * The system's document provider has no rename, so the swap is done in two steps: the new
     * copy is written to a sibling document and its size is read back to prove it landed, and
     * only then is the real file written. A process killed in the middle leaves a stale .new
     * beside a complete backup, never a truncated one.
     */
    private static boolean writeToFolder(Context context, byte[] bytes) {
        String uri = folder(context);
        if (uri.length() == 0) return false;
        Uri staged = null;
        try {
            Uri tree = Uri.parse(uri);
            ContentResolver resolver = context.getContentResolver();
            String treeId = DocumentsContract.getTreeDocumentId(tree);
            Uri children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, treeId);
            String existing = null;
            String stale = null;
            Cursor cursor = null;
            try {
                cursor = resolver.query(children,
                        new String[]{DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                                DocumentsContract.Document.COLUMN_DISPLAY_NAME},
                        null, null, null);
                while (cursor != null && cursor.moveToNext()) {
                    String name = cursor.getString(1);
                    if (FILE_NAME.equals(name)) existing = cursor.getString(0);
                    if ((FILE_NAME + ".new").equals(name)) stale = cursor.getString(0);
                }
            } finally {
                if (cursor != null) cursor.close();
            }
            if (stale != null) {
                try {
                    DocumentsContract.deleteDocument(resolver,
                            DocumentsContract.buildDocumentUriUsingTree(tree, stale));
                } catch (Throwable ignored) {
                    // a stale staged file is harmless
                }
            }
            Uri parent = DocumentsContract.buildDocumentUriUsingTree(tree, treeId);
            staged = DocumentsContract.createDocument(resolver, parent, "text/plain", FILE_NAME + ".new");
            if (staged == null) return false;
            if (!writeBytes(resolver, staged, "w", bytes)) return false;
            if (sizeOf(resolver, staged) != bytes.length) {
                Diag.note(context, "writing the backup into the chosen folder",
                        "الملف المؤقت اتكتب بحجم مختلف عن المطلوب");
                return false;
            }
            Uri target;
            String mode;
            if (existing != null) {
                target = DocumentsContract.buildDocumentUriUsingTree(tree, existing);
                mode = "wt";
            } else {
                target = DocumentsContract.createDocument(resolver, parent, "text/plain", FILE_NAME);
                mode = "w";
            }
            if (target == null) return false;
            return writeBytes(resolver, target, mode, bytes);
        } catch (Throwable error) {
            Diag.record(context, "writing the backup into the chosen folder", error);
            return false;
        } finally {
            if (staged != null) {
                try {
                    DocumentsContract.deleteDocument(context.getContentResolver(), staged);
                } catch (Throwable ignored) {
                    // nothing to clean up
                }
            }
        }
    }

    private static boolean writeBytes(ContentResolver resolver, Uri target, String mode, byte[] bytes) {
        OutputStream out = null;
        try {
            out = resolver.openOutputStream(target, mode);
            if (out == null) return false;
            out.write(bytes);
            out.flush();
            return true;
        } catch (Throwable error) {
            return false;
        } finally {
            if (out != null) {
                try {
                    out.close();
                } catch (Throwable ignored) {
                    // already failing or already closed
                }
            }
        }
    }

    private static long sizeOf(ContentResolver resolver, Uri document) {
        Cursor cursor = null;
        try {
            cursor = resolver.query(document,
                    new String[]{DocumentsContract.Document.COLUMN_SIZE}, null, null, null);
            if (cursor != null && cursor.moveToFirst() && !cursor.isNull(0)) return cursor.getLong(0);
        } catch (Throwable ignored) {
            // an unreadable size is checked as a mismatch
        } finally {
            if (cursor != null) cursor.close();
        }
        return -1L;
    }

    /**
     * Writes into the app's own folder. Here a real atomic swap is available, so it is used:
     * the new bytes go to a temp file, are flushed to the disk, and are renamed over the old
     * file in one step.
     */
    private static boolean writeToAppFolder(Context context, byte[] bytes) {
        FileOutputStream out = null;
        File temp = null;
        try {
            File dir = context.getExternalFilesDir("backup");
            if (dir == null) dir = new File(context.getFilesDir(), "backup");
            if (!dir.exists() && !dir.mkdirs()) return false;
            File file = new File(dir, FILE_NAME);
            temp = new File(dir, FILE_NAME + ".new");
            out = new FileOutputStream(temp);
            out.write(bytes);
            out.flush();
            out.getFD().sync();
            out.close();
            out = null;
            if (!temp.renameTo(file)) return false;
            temp = null;
            return true;
        } catch (Throwable error) {
            Diag.record(context, "writing the backup into the app folder", error);
            return false;
        } finally {
            if (out != null) {
                try {
                    out.close();
                } catch (Throwable ignored) {
                    // nothing left to do
                }
            }
            if (temp != null) {
                try {
                    temp.delete();
                } catch (Throwable ignored) {
                    // a leftover temp file is harmless
                }
            }
        }
    }

    /** The path of the app's own copy, for the screen that tells the user where it is. */
    public static String appFolderPath(Context context) {
        try {
            File dir = context.getExternalFilesDir("backup");
            if (dir == null) dir = new File(context.getFilesDir(), "backup");
            return new File(dir, FILE_NAME).getAbsolutePath();
        } catch (Throwable error) {
            return FILE_NAME;
        }
    }
}
