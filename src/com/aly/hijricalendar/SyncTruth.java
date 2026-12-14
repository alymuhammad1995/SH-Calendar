package com.aly.hijricalendar;

/**
 * What the app is allowed to say about the calendar it writes. Three outcomes, and the words
 * have to match the outcome: never tried, tried and failed, tried and proved.
 *
 * "Proved" means the calendar was read back and the provider itself says it sits on the account
 * the user chose, is switched to sync, and the account's calendar sync is on. Anything less is
 * reported as a calendar on the phone, because that is all the app can actually see. A local
 * calendar under a Google account is exactly the failure this guards against: the row exists,
 * the app cannot tell whether Google will ever upload it, and saying "on your Google account"
 * would be a claim the app cannot back.
 *
 * Pure logic, tested on a plain JVM.
 */
public final class SyncTruth {

    /** Nothing has been attempted, so there is nothing to report. */
    public static final int NOT_TRIED = 0;
    /** An attempt ran and the provider refused it. The reason is stored beside this state. */
    public static final int FAILED = 1;
    /** Written, but the app cannot prove it reached the account: it is a calendar on the phone. */
    public static final int ON_PHONE = 2;
    /** Written and read back: it is the account's calendar, syncing. */
    public static final int CONFIRMED = 3;

    private SyncTruth() {}

    /**
     * The state after a write attempt, from what the read-back actually returned.
     *
     * @param exists          the calendar row was read back by id
     * @param sameAccount     its account name equals the account the user chose
     * @param googleType      its account type is a Google account
     * @param syncEvents      its sync-events flag is on
     * @param accountSyncable the account's calendar authority is syncable
     * @param syncOn          automatic sync for that authority is on
     */
    public static int afterWrite(boolean exists, boolean sameAccount, boolean googleType,
                                 boolean syncEvents, boolean accountSyncable, boolean syncOn) {
        if (!exists) return FAILED;
        if (sameAccount && googleType && syncEvents && accountSyncable && syncOn) return CONFIRMED;
        return ON_PHONE;
    }

    /** Only this state may be described as being on the user's Google account. */
    public static boolean claimsGoogle(int state) {
        return state == CONFIRMED;
    }

    public static boolean failed(int state) {
        return state == FAILED;
    }

    /** Whether the app wrote anything that a removal action would find. */
    public static boolean wrote(int state) {
        return state == CONFIRMED || state == ON_PHONE;
    }
}
