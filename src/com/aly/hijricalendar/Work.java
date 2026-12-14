package com.aly.hijricalendar;

import android.os.Handler;
import android.os.Looper;

import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Runs every calendar-provider read and write off the UI thread, one job at a time, and refuses
 * to start a job whose key is already running. The last part is what stops a confirm dialog from
 * being tapped twice and writing the same thing twice.
 *
 * Jobs run in the order they were submitted, so a write submitted after a read cannot overtake it.
 */
public final class Work {

    /** A unit of work. An interface of its own only so the call sites read as jobs, not threads. */
    public interface Job extends Runnable {
    }

    private static final ExecutorService POOL = Executors.newSingleThreadExecutor();
    private static final Handler UI = new Handler(Looper.getMainLooper());
    private static final Set<String> RUNNING = new HashSet<String>();

    private Work() {}

    /**
     * Runs {@code body} in the background and then {@code done} on the UI thread. Returns false,
     * and runs nothing, when {@code key} is already running.
     */
    public static boolean submit(final String key, final Runnable body, final Runnable done) {
        synchronized (RUNNING) {
            if (!RUNNING.add(key)) return false;
        }
        POOL.execute(new Runnable() {
            public void run() {
                try {
                    if (body != null) body.run();
                } catch (Throwable ignored) {
                    // each job records its own failures in diagnostics
                } finally {
                    synchronized (RUNNING) {
                        RUNNING.remove(key);
                    }
                    post(done);
                }
            }
        });
        return true;
    }

    /** Runs {@code body} on the UI thread, now or as soon as it is free. Never throws. */
    public static void post(final Runnable body) {
        if (body == null) return;
        UI.post(new Runnable() {
            public void run() {
                try {
                    body.run();
                } catch (Throwable ignored) {
                    // a callback that throws must not take the screen down with it
                }
            }
        });
    }

    /** Runs {@code body} on the UI thread after a delay, for a retry that must not spin. */
    public static void delay(long millis, final Runnable body) {
        if (body == null) return;
        UI.postDelayed(new Runnable() {
            public void run() {
                try {
                    body.run();
                } catch (Throwable ignored) {
                    // same rule as post
                }
            }
        }, Math.max(0L, millis));
    }

    public static boolean busy(String key) {
        synchronized (RUNNING) {
            return RUNNING.contains(key);
        }
    }
}
