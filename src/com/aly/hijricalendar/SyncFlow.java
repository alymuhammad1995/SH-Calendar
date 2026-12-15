package com.aly.hijricalendar;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.res.Configuration;
import android.widget.Toast;

/**
 * The three calendar actions the user can take, and the order they happen in.
 *
 * Turning the Hijri dates write on never writes a row straight away: the plan is worked out in
 * the background, the exact number of events is put in front of the user, and only a tap on that
 * number writes anything. The same tap can only count once, because the job that follows is keyed
 * and a keyed job refuses to start while it is already running.
 *
 * Turning it off takes back what it wrote, and the removal action does the same for everything,
 * so neither depends on the user remembering where the calendar came from.
 */
public final class SyncFlow {

    private static final String KEY_PREPARE = "sync-prepare";
    private static final String KEY_APPLY = "sync-apply";
    private static final String KEY_OFF = "sync-off";
    private static final String KEY_REMOVE = "sync-remove";

    private SyncFlow() {}

    private static String t(Context context, String arabic, String english) {
        return Settings.isArabic(context) ? arabic : english;
    }

    private static AlertDialog.Builder dialog(Activity activity) {
        int mode = activity.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
        int theme = mode == Configuration.UI_MODE_NIGHT_YES
                ? android.R.style.Theme_DeviceDefault_Dialog_Alert
                : android.R.style.Theme_DeviceDefault_Light_Dialog_Alert;
        return new AlertDialog.Builder(activity, theme);
    }

    private static void finish(Runnable after) {
        if (after == null) return;
        try {
            after.run();
        } catch (Throwable ignored) {
            // a screen that has gone away cannot be rebuilt
        }
    }

    private static void say(Activity activity, String text) {
        try {
            Toast.makeText(activity, text, Toast.LENGTH_LONG).show();
        } catch (Throwable ignored) {
            // a toast that cannot be shown is not worth failing over
        }
    }

    /** Works out the write and puts the exact number in front of the user. */
    public static boolean turnOn(final Activity activity, final Runnable after) {
        if (!Settings.calendarWrite(activity)) return false;
        if (Work.busy(KEY_PREPARE) || Work.busy(KEY_APPLY)) return false;
        final HijriCalendarSync.Prepare[] holder = new HijriCalendarSync.Prepare[1];
        return Work.submit(KEY_PREPARE, new Work.Job() {
            public void run() {
                holder[0] = HijriCalendarSync.prepare(activity);
            }
        }, new Work.Job() {
            public void run() {
                ask(activity, holder[0], after);
            }
        });
    }

    private static void ask(final Activity activity, final HijriCalendarSync.Prepare prepare, final Runnable after) {
        if (prepare == null || !prepare.usable()) {
            Settings.setSyncCalendar(activity, false);
            report(activity, prepare == null
                    ? t(activity, "مش قادر أجهّز الكتابة", "Could not prepare the write")
                    : prepare.failure);
            finish(after);
            return;
        }
        int create = prepare.wouldInsert();
        if (create == 0 || Settings.writeConfirmed(activity)) {
            write(activity, prepare, after);
            return;
        }

        StringBuilder message = new StringBuilder();
        message.append(t(activity,
                "التطبيق هيكتب " + Numerals.apply(create) + " موعد في تقويم اسمه «" + HijriCalendarSync.CALENDAR_NAME
                        + "»، واحد لكل يوم هجري في السنة.",
                "The app will write " + create + " events into a calendar called " + HijriCalendarSync.CALENDAR_NAME
                        + ", one for every Hijri day of the year."));
        message.append("\n\n");
        if (SyncTruth.claimsGoogle(prepare.truth)) {
            message.append(t(activity,
                    "التقويم ده على حساب جوجل، وقريته تاني من التليفون واتأكدت إنه متزامن.",
                    "That calendar is on your Google account, and it was read back as syncing."));
        } else {
            message.append(t(activity,
                    "التقويم ده على التليفون. جوجل مش بيسمح لتطبيق عادي يعمل تقويم على حسابك، فممكن ميرفعوش لحسابك.",
                    "That calendar is on the phone. Google does not let an ordinary app create a calendar on your account, so it may never reach it."));
        }
        message.append("\n\n");
        message.append(t(activity,
                "وفي الإعدادات ← التقويم فيه زرار «امسح كل اللي التطبيق كتبه» بيرجّع كل ده لو غيرت رأيك.",
                "In Settings, Calendar, there is a button that removes everything the app wrote, if you change your mind."));

        dialog(activity)
                .setTitle(t(activity, "قبل ما أكتب", "Before writing"))
                .setMessage(message.toString())
                .setPositiveButton(t(activity, "اكتب", "Write"), new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int which) {
                        Settings.setWriteConfirmed(activity, true);
                        write(activity, prepare, after);
                    }
                })
                .setNegativeButton(t(activity, "إلغاء", "Cancel"), new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int which) {
                        Settings.setSyncCalendar(activity, false);
                        finish(after);
                    }
                })
                .show();
    }

    private static void write(final Activity activity, final HijriCalendarSync.Prepare prepare, final Runnable after) {
        Settings.setSyncCalendar(activity, true);
        final HijriCalendarSync.Applied[] holder = new HijriCalendarSync.Applied[1];
        boolean started = Work.submit(KEY_APPLY, new Work.Job() {
            public void run() {
                holder[0] = HijriCalendarSync.apply(activity, prepare);
            }
        }, new Work.Job() {
            public void run() {
                HijriCalendarSync.Applied applied = holder[0];
                if (applied != null && applied.ok()) {
                    say(activity, t(activity,
                            "تمت الكتابة: " + Numerals.apply(applied.inserted) + " يوم",
                            "Written: " + applied.inserted + " days"));
                } else {
                    Settings.setSyncCalendar(activity, false);
                    report(activity, applied == null || applied.failure == null
                            ? t(activity, "مش قادر أكتب في التقويم", "Could not write to the calendar")
                            : applied.failure);
                }
                finish(after);
            }
        });
        if (!started) return;
    }

    /** Turns the write off and takes back what it wrote. */
    public static boolean turnOff(final Activity activity, final Runnable after) {
        if (Work.busy(KEY_OFF)) return false;
        Settings.setSyncCalendar(activity, false);
        final HijriCalendarSync.Cleanup[] holder = new HijriCalendarSync.Cleanup[1];
        return Work.submit(KEY_OFF, new Work.Job() {
            public void run() {
                holder[0] = HijriCalendarSync.removeEverything(activity, false);
            }
        }, new Work.Job() {
            public void run() {
                HijriCalendarSync.Cleanup done = holder[0];
                if (done == null) {
                    finish(after);
                    return;
                }
                if (done.failure != null) {
                    report(activity, done.failure);
                } else if (done.total() > 0) {
                    say(activity, t(activity,
                            "اتشال " + Numerals.apply(done.total()) + " حاجة التطبيق كان كتبها",
                            "Removed " + done.total() + " things the app had written"));
                }
                finish(after);
            }
        });
    }

    /**
     * Removes everything the app ever wrote, and asks first.
     *
     * The question is deliberately small and says the one thing that matters in one line: what
     * goes. Nothing is deleted until he answers yes, and the two answers read as answers - a yes
     * that names the act, and a no - rather than two buttons that both look like the switch he
     * just pressed.
     */
    public static boolean removeAll(final Activity activity, final Runnable after) {
        if (Work.busy(KEY_REMOVE)) return false;
        final int calendars = Owned.calendarCount(activity);
        final int events = Owned.eventCount(activity);
        String line = calendars > 0 || events > 0
                ? t(activity,
                        "هيتشال " + Numerals.apply(calendars) + " تقويم و" + Numerals.apply(events)
                                + " موعد كتبهم التطبيق. أي حاجة تانية بتتساب زي ما هي.",
                        "This removes the " + calendars + " calendar" + (calendars == 1 ? "" : "s") + " and "
                                + events + " event" + (events == 1 ? "" : "s") + " the app wrote. Nothing else is touched.")
                : t(activity,
                        "هيتشال اللي التطبيق كتبه في تقويم التليفون. أي حاجة تانية بتتساب زي ما هي.",
                        "This removes what the app wrote to the phone's calendars. Nothing else is touched.");

        dialog(activity)
                .setTitle(t(activity, "متأكد؟", "Are you sure?"))
                .setMessage(line)
                .setPositiveButton(t(activity, "أيوة، امسح", "Yes, remove"),
                        new DialogInterface.OnClickListener() {
                            public void onClick(DialogInterface d, int which) {
                                run(activity, after);
                            }
                        })
                .setNegativeButton(t(activity, "لا", "No"), null)
                .show();
        return true;
    }

    private static void run(final Activity activity, final Runnable after) {
        Settings.setSyncCalendar(activity, false);
        final HijriCalendarSync.Cleanup[] holder = new HijriCalendarSync.Cleanup[1];
        Work.submit(KEY_REMOVE, new Work.Job() {
            public void run() {
                holder[0] = HijriCalendarSync.removeEverything(activity, true);
            }
        }, new Work.Job() {
            public void run() {
                HijriCalendarSync.Cleanup done = holder[0];
                if (done == null) {
                    finish(after);
                    return;
                }
                if (done.failure != null) {
                    report(activity, done.failure);
                } else {
                    say(activity, done.total() == 0
                            ? t(activity, "مفيش حاجة التطبيق كتبها", "The app has written nothing")
                            : t(activity, "اتشال " + Numerals.apply(done.total()) + " حاجة",
                                    "Removed " + done.total() + " things"));
                }
                finish(after);
            }
        });
    }

    /** Shows a failure with the provider's own words, and says where the details went. */
    private static void report(Activity activity, String reason) {
        String body = reason == null || reason.trim().length() == 0
                ? t(activity, "حصل خطأ مش معروف", "Something went wrong")
                : reason.trim();
        try {
            dialog(activity)
                    .setTitle(t(activity, "مش قادر أكمل", "Could not finish"))
                    .setMessage(body + "\n\n" + t(activity,
                            "التفاصيل محفوظة في شاشة السجل في «عن التطبيق».",
                            "The details are kept on the log screen in About."))
                    .setPositiveButton(t(activity, "تمام", "OK"), null)
                    .show();
        } catch (Throwable ignored) {
            say(activity, body);
        }
    }
}
