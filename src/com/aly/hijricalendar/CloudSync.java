package com.aly.hijricalendar;

import android.app.Activity;
import android.content.Context;

import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * The user's occasions and settings, kept in one file in his own Google account's hidden app
 * folder, and brought back on demand.
 *
 * The rule the whole class follows: the phone is the working copy, the file is the copy that
 * survives the phone. So a write never waits for the account, a failed write never loses data,
 * and the only thing a failure costs is a status line that says so.
 *
 * Which settings travel is a deliberate list, not "everything": the ones that are his choices go,
 * and the ones that describe this particular phone stay behind, because restoring a hidden-calendar
 * id or a folder URI on a new phone would hide random calendars and point at nothing.
 */
public final class CloudSync {

    /** Nothing has been attempted yet. */
    public static final int NOT_TRIED = 0;
    /** The last attempt succeeded, and Settings.cloudAt says when. */
    public static final int OK = 1;
    /** The last attempt failed, and Settings.cloudReason says why. */
    public static final int FAILED = 2;
    /** No account is connected. */
    public static final int SIGNED_OUT = 3;
    /** The app has no client id yet, so the feature cannot run at all. */
    public static final int NOT_SET_UP = 4;
    /** The account has to be connected again: the refresh token expired or was revoked. */
    public static final int NEEDS_SIGN_IN = 5;

    private static final AtomicBoolean DIRTY = new AtomicBoolean(false);

    private CloudSync() {}

    public static int state(Context context) {
        if (!CloudConfig.configured()) return NOT_SET_UP;
        if (CloudAuth.signedIn(context) && CloudAuth.needsSignIn(context)) return NEEDS_SIGN_IN;
        return Settings.cloudState(context);
    }

    public static String reason(Context context) {
        return Settings.cloudReason(context);
    }

    public static long lastAt(Context context) {
        return Settings.cloudAt(context);
    }

    public static boolean ready(Context context) {
        return CloudConfig.configured() && CloudAuth.signedIn(context);
    }

    /** Whether the app has nothing worth keeping yet, which is when a restore is offered. */
    public static boolean storeIsEmpty(Context context) {
        return PersonalStore.all(context).isEmpty();
    }

    /**
     * Whether there is anything at all to send to the account: an occasion to keep, or a
     * deletion the account has not been told about yet.
     *
     * An empty phone with nothing deleted has no state worth writing, and writing it anyway is
     * how an empty file ended up on the account in the first place.
     */
    public static boolean hasContent(Context context) {
        return !PersonalStore.all(context).isEmpty()
                || !PersonalStore.pendingDeleteTimes(context).isEmpty();
    }

    // ---------- the file itself

    /** The whole of the user's data as one payload. */
    public static CloudCodec.Payload payload(Context context) {
        CloudCodec.Payload payload = new CloudCodec.Payload();
        payload.writtenAt = System.currentTimeMillis();
        List<PersonalEntries.Entry> entries = PersonalStore.all(context);
        for (PersonalEntries.Entry entry : entries) payload.occasions.add(entry);
        for (Map.Entry<String, Long> stone : PersonalStore.pendingDeleteTimes(context).entrySet()) {
            payload.deleted.add(new CloudCodec.Tombstone(stone.getKey(), stone.getValue().longValue()));
        }
        Map<String, String> settings = payload.settings;
        settings.put("lang", Settings.isArabic(context) ? "ar" : "en");
        settings.put("adjust", String.valueOf(Settings.adjust(context)));
        settings.put("style", String.valueOf(Settings.style(context)));
        settings.put("weight", String.valueOf(Settings.weight(context)));
        settings.put("country", Settings.country(context));
        settings.put("numerals", String.valueOf(Settings.numeralStyle(context)));
        settings.put("theme", String.valueOf(Settings.theme(context)));
        settings.put("reminders", Settings.remindersOn(context) ? "1" : "0");
        settings.put("lead", String.valueOf(Settings.reminderLead(context)));
        settings.put("hour", String.valueOf(Settings.reminderHour(context)));
        settings.put("minute", String.valueOf(Settings.reminderMinute(context)));
        settings.put("leads", Settings.occasionLeadsRaw(context));
        settings.put("events", Settings.showEvents(context) ? "1" : "0");
        settings.put("askedCountry", Settings.countryAsked(context) ? "1" : "0");
        settings.put("askedAccount", Settings.accountAsked(context) ? "1" : "0");
        settings.put("writeConfirmed", Settings.writeConfirmed(context) ? "1" : "0");
        return payload;
    }

    /**
     * Puts a payload back into the phone. The occasions are merged, not replaced, and the settings
     * are applied only when the file actually carries them, so a file written by an older build
     * cannot silently reset something it never knew about.
     */
    public static CloudMerge.Result apply(Context context, CloudCodec.Payload payload) {
        CloudMerge.Result result = null;
        // Read, merge, save, and check that nothing wrote in between. If something did, the
        // snapshot this merge was built from is stale and the merge is redone against what is
        // actually stored, up to three times, rather than saved over a newer copy.
        for (int attempt = 0; attempt < 3; attempt++) {
            int before = PersonalStore.version(context);
            result = CloudMerge.merge(PersonalStore.all(context), payload.occasions, payload.deleted);
            if (PersonalStore.version(context) != before) continue;
            PersonalStore.save(context, result.entries);
            break;
        }
        if (result == null) {
            result = CloudMerge.merge(PersonalStore.all(context), payload.occasions, payload.deleted);
        }
        for (CloudCodec.Tombstone stone : payload.deleted) {
            PersonalStore.addPendingDelete(context, stone.id, stone.at);
        }
        // Settings travel back only when the file is newer than his last change on this phone.
        // Otherwise a restore would quietly roll his language, theme, offset and reminder time
        // back to whatever the file happened to hold.
        Map<String, String> s = payload.settings;
        boolean settingsAreNewer = payload.writtenAt > Settings.changedAt(context);
        if (!settingsAreNewer) s = new java.util.LinkedHashMap<String, String>();
        if (s.containsKey("lang")) Settings.setArabic(context, "ar".equals(s.get("lang")));
        if (s.containsKey("adjust")) Settings.setAdjust(context, payload.setting("adjust", 0));
        if (s.containsKey("style")) Settings.setStyle(context, payload.setting("style", 0));
        if (s.containsKey("weight")) Settings.setWeight(context, payload.setting("weight", 1));
        if (s.containsKey("country")) Settings.setCountry(context, payload.setting("country", ""));
        if (s.containsKey("numerals")) Settings.setNumeralStyle(context, payload.setting("numerals", 0));
        if (s.containsKey("theme")) Settings.setTheme(context, payload.setting("theme", 2));
        if (s.containsKey("reminders")) Settings.setRemindersOn(context, payload.setting("reminders", false));
        if (s.containsKey("lead")) Settings.setReminderLead(context, payload.setting("lead", 1));
        if (s.containsKey("hour") || s.containsKey("minute")) {
            Settings.setReminderTime(context, payload.setting("hour", 9), payload.setting("minute", 0));
        }
        if (s.containsKey("leads")) Settings.setOccasionLeadsRaw(context, payload.setting("leads", ""));
        if (s.containsKey("events")) Settings.setShowEvents(context, payload.setting("events", false));
        if (s.containsKey("askedCountry")) Settings.setCountryAsked(context, payload.setting("askedCountry", false));
        if (s.containsKey("askedAccount")) Settings.setAccountAsked(context, payload.setting("askedAccount", false));
        if (s.containsKey("writeConfirmed")) Settings.setWriteConfirmed(context, payload.setting("writeConfirmed", false));
        if (settingsAreNewer) {
            Settings.setChangedAt(context, Math.max(Settings.changedAt(context), payload.writtenAt));
        }
        // reminders come back from the file switched on, so they have to be armed again here:
        // a restore that leaves them on and nothing scheduled is worse than not restoring them
        ReminderScheduler.reschedule(context);
        return result;
    }

    // ---------- writing

    /** Writes now. Runs on the background executor; safe to call from anywhere. */
    public static boolean writeNow(Context context) {
        if (!CloudConfig.configured()) {
            Settings.setCloudState(context, NOT_SET_UP);
            return false;
        }
        String token = CloudAuth.accessToken(context);
        if (token.length() == 0) {
            if (CloudAuth.needsSignIn(context)) return needsSignIn(context);
            Settings.setCloudState(context, SIGNED_OUT);
            return false;
        }
        try {
            CloudCodec.Payload payload = payload(context);
            // Nothing on the phone and nothing deleted: there is no state to send, and the copy
            // already on the account is the only thing that can bring his occasions back, so a
            // write of zero occasions would destroy it. Send nothing, touch nothing.
            if (CloudCodec.isEmptyPayload(payload)) {
                return nothingToWrite(context);
            }
            String text = CloudCodec.encode(payload);
            byte[] bytes = text.getBytes("UTF-8");
            String fileId = Settings.cloudFile(context);
            if (fileId.length() == 0) {
                DriveApi.Result found = DriveApi.find(context, token);
                if (!found.ok) return failed(context, found.error);
                fileId = DriveApi.fileId(found);
            }
            DriveApi.Result reply;
            if (fileId.length() == 0) {
                reply = DriveApi.create(context, token, bytes);
                if (reply.ok) {
                    String created = DriveApi.createdId(reply);
                    if (created.length() > 0) Settings.setCloudFile(context, created);
                }
            } else {
                reply = DriveApi.update(context, token, fileId, bytes);
                if (!reply.ok && reply.error.contains("404")) {
                    reply = DriveApi.create(context, token, bytes);
                    if (reply.ok) {
                        String created = DriveApi.createdId(reply);
                        if (created.length() > 0) Settings.setCloudFile(context, created);
                    }
                }
            }
            if (!reply.ok) return failed(context, reply.error);
            Settings.setCloudState(context, OK);
            Settings.setCloudReason(context, "");
            Settings.setCloudAt(context, System.currentTimeMillis());
            Settings.setCloudAccount(context, CloudAuth.account(context));
            return true;
        } catch (Throwable error) {
            return failed(context, HijriCalendarSync.describe(error));
        }
    }

    /** Names the state in words, records it, and puts one notification up so it is not missed. */
    private static boolean needsSignIn(Context context) {
        String text = "النسخة على حساب جوجل وقفت ومحتاجة تسجيل دخول تاني";
        Settings.setCloudState(context, NEEDS_SIGN_IN);
        Settings.setCloudReason(context, text);
        Diag.note(context, "the account backup stopped", text);
        try {
            Notifications.backupStopped(context, text);
        } catch (Throwable ignored) {
            // the line in the app still says it
        }
        return false;
    }

    private static boolean failed(Context context, String reason) {
        String text = reason == null || reason.trim().length() == 0 ? "فشلت المحاولة" : reason.trim();
        Settings.setCloudState(context, FAILED);
        Settings.setCloudReason(context, text);
        Diag.note(context, "writing the backup to the account", text);
        return false;
    }

    /**
     * The empty case, which is not a failure and not a write.
     *
     * A copy that is already on the account is left exactly as it is and still counts as the
     * copy he has; a phone with nothing on it and no copy anywhere stays at "nothing written
     * yet". Either way the next real change writes normally, creating the file if there is none
     * and replacing the existing one if there is.
     */
    private static boolean nothingToWrite(Context context) {
        // A copy that is already there still counts as the copy he has, so the screen keeps
        // saying when it was written. A failed attempt stays failed: skipping is not a repair.
        int state = Settings.cloudState(context);
        if (Settings.cloudFile(context).length() > 0 && state != FAILED && state != NEEDS_SIGN_IN) {
            Settings.setCloudState(context, OK);
            Settings.setCloudReason(context, "");
        }
        return true;
    }

    /** Writes after a change, once the editing has stopped for a moment. */
    public static void writeSoon(final Context context) {
        if (!CloudConfig.configured()) return;
        DIRTY.set(true);
        boolean started = Work.submit("cloud", new Work.Job() {
            public void run() {
                while (DIRTY.getAndSet(false)) {
                    try {
                        Thread.sleep(2500);
                    } catch (InterruptedException ignored) {
                        // carry on and write
                    }
                    writeNow(context);
                }
            }
        }, null);
        if (!started) {
            Work.delay(4000L, new Runnable() {
                public void run() {
                    writeSoon(context);
                }
            });
        }
    }

    // ---------- restoring

    /** What a restore did, so the screen can say something true about it. */
    public static final class Restored {
        public boolean ok;
        public int added;
        public int updated;
        public int removed;
        public long writtenAt;
        public String failure;
        /** The copy on the account held no occasions at all, so there was nothing to bring back. */
        public boolean empty;
    }

    /** Reads the file back and merges it into the phone. Runs on the background executor. */
    public static Restored restore(Context context) {
        Restored result = new Restored();
        if (!CloudConfig.configured()) {
            result.failure = "النسخة على الحساب لسه ما اتظبطتش";
            return result;
        }
        String token = CloudAuth.accessToken(context);
        if (token.length() == 0) {
            Settings.setCloudState(context, SIGNED_OUT);
            result.failure = "مفيش حساب متوصل";
            return result;
        }
        try {
            String fileId = Settings.cloudFile(context);
            if (fileId.length() == 0) {
                DriveApi.Result found = DriveApi.find(context, token);
                if (!found.ok) {
                    result.failure = found.error;
                    failed(context, found.error);
                    return result;
                }
                fileId = DriveApi.fileId(found);
            }
            if (fileId.length() == 0) {
                result.failure = "مفيش نسخة على الحساب";
                return result;
            }
            DriveApi.Result download = DriveApi.download(context, token, fileId);
            if (!download.ok) {
                result.failure = download.error;
                failed(context, download.error);
                return result;
            }
            CloudCodec.Payload payload = CloudCodec.decode(download.text);
            if (payload == null) {
                result.failure = "الملف اللي على الحساب مش مقروء";
                failed(context, result.failure);
                return result;
            }
            Settings.setCloudFile(context, fileId);
            if (payload.occasions.isEmpty()) {
                // The copy holds no occasions. Reporting "restored 0" would call that a success
                // and leave him with nothing, so say what the file is, answer the offer once and
                // for all, and do not write the emptiness back over anything.
                result.empty = true;
                result.failure = "النسخة اللي على حسابك فيها صفر مناسبات";
                // A phone that does have occasions is the better copy now, so let it heal the
                // account instead of leaving an empty file there until the next edit.
                if (!storeIsEmpty(context)) writeNow(context);
                Settings.setRestoreDismissedAt(context, System.currentTimeMillis());
                return result;
            }
            CloudMerge.Result merged = apply(context, payload);
            result.added = merged.added;
            result.updated = merged.updated;
            result.removed = merged.removed;
            result.writtenAt = payload.writtenAt;
            result.ok = true;
            // put the merged result straight back, so the account holds what the phone now holds
            writeNow(context);
            CalendarCache.invalidate();
            SyncStatus.invalidate();
            return result;
        } catch (Throwable error) {
            result.failure = HijriCalendarSync.describe(error);
            failed(context, result.failure);
            return result;
        }
    }

    /** Opens the Google consent screen. */
    public static boolean signIn(Activity activity) {
        return CloudAuth.start(activity, Settings.cloudAccount(activity));
    }
}
