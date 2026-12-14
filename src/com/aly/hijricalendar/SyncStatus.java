package com.aly.hijricalendar;

import android.content.Context;

import java.util.ArrayList;
import java.util.List;

/**
 * The account and sync facts the screens draw from, gathered off the UI thread once and then
 * read as plain fields.
 *
 * Every one of these answers comes from a calendar-provider query, which is why it cannot be
 * asked on the UI thread while the screen is being built. A screen that has no snapshot yet
 * draws the "checking" line and rebuilds once the snapshot lands.
 */
public final class SyncStatus {

    public static final class Snapshot {
        public final boolean hasRead;
        public final boolean hasWrite;
        public final List<AccountChoice.Candidate> candidates;
        public final String state;
        public final String account;
        public final boolean syncEnabled;
        public final int truth;
        public final String reason;
        public final long lastSyncAt;

        Snapshot(boolean hasRead, boolean hasWrite, List<AccountChoice.Candidate> candidates, String state,
                 String account, boolean syncEnabled, int truth, String reason, long lastSyncAt) {
            this.hasRead = hasRead;
            this.hasWrite = hasWrite;
            this.candidates = candidates == null ? new ArrayList<AccountChoice.Candidate>() : candidates;
            this.state = state;
            this.account = account;
            this.syncEnabled = syncEnabled;
            this.truth = truth;
            this.reason = reason;
            this.lastSyncAt = lastSyncAt;
        }

        public boolean needsChoice() {
            return AccountChoice.STATE_CHOOSE.equals(state) || AccountChoice.STATE_GONE.equals(state);
        }

        public boolean local() {
            return account == null || "local".equals(account);
        }
    }

    private static final long FRESH_MS = 30000L;

    private static volatile Snapshot current;
    private static volatile int version;
    private static volatile long at;

    private SyncStatus() {}

    /** The last snapshot, or null when this process has not read one yet. */
    public static Snapshot get() {
        return current;
    }

    public static int version() {
        return version;
    }

    public static void invalidate() {
        current = null;
        at = 0;
    }

    /**
     * Reads the account and sync state in the background, then runs ready on the UI thread.
     * A snapshot younger than half a minute is reused, so a screen that rebuilds after a load
     * does not start another load and rebuild for ever.
     */
    public static void ensure(final Context context, final Runnable ready) {
        if (current != null && System.currentTimeMillis() - at < FRESH_MS) {
            Work.post(new Work.Job() {
                public void run() {
                    if (ready != null) ready.run();
                }
            });
            return;
        }
        Work.submit("sync-status", new Work.Job() {
            public void run() {
                final Snapshot snapshot = load(context);
                Work.post(new Work.Job() {
                    public void run() {
                        current = snapshot;
                        at = System.currentTimeMillis();
                        version++;
                        if (ready != null) ready.run();
                    }
                });
            }
        }, null);
    }

    private static Snapshot load(Context context) {
        boolean hasRead = HijriCalendarSync.hasRead(context);
        boolean hasWrite = HijriCalendarSync.hasWrite(context);
        List<AccountChoice.Candidate> candidates = hasRead
                ? AccountReader.candidates(context) : new ArrayList<AccountChoice.Candidate>();
        String chosen = Settings.account(context);
        String state = AccountChoice.state(chosen, candidates);
        String account = AccountChoice.STATE_NONE.equals(state)
                ? "local" : AccountChoice.nameFor(state, chosen, candidates);
        boolean syncEnabled = account != null && !"local".equals(account)
                && HijriCalendarSync.syncEnabled(context, account);
        return new Snapshot(hasRead, hasWrite, candidates, state, account, syncEnabled,
                Settings.syncState(context), Settings.syncReason(context), Settings.lastSyncAt(context));
    }
}
