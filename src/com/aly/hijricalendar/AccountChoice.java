package com.aly.hijricalendar;

import java.util.List;

/**
 * Which Google account the app's calendars belong to.
 *
 * The candidates themselves are read from the calendar provider by AccountReader, from the
 * calendars already on the phone, which needs READ_CALENDAR and deliberately not
 * GET_ACCOUNTS. Everything in this class is pure logic, so it is tested on a plain JVM.
 *
 * The rule the app follows: one Google account is used without asking; more than one is
 * never guessed, the user picks; and a chosen account that later disappears from the phone
 * is reported, not silently replaced by another one.
 */
public final class AccountChoice {

    /** No Google account on the phone: the app keeps its calendars local. */
    public static final String STATE_NONE = "none";
    /** Exactly one Google account: use it, do not ask. */
    public static final String STATE_ONE = "one";
    /** The user picked one and it is still on the phone. */
    public static final String STATE_CHOSEN = "chosen";
    /** More than one account and nothing picked yet. */
    public static final String STATE_CHOOSE = "choose";
    /** The user picked one and it is gone from the phone. */
    public static final String STATE_GONE = "gone";

    public static final class Candidate {
        public final String name;
        public final boolean primary;
        public final int calendars;

        public Candidate(String name, boolean primary, int calendars) {
            this.name = name == null ? "" : name;
            this.primary = primary;
            this.calendars = calendars;
        }
    }

    private AccountChoice() {}

    /** What the app should do about the account, from what is stored and what is on the phone. */
    public static String state(String chosen, List<Candidate> list) {
        if (list == null || list.isEmpty()) return STATE_NONE;
        String wanted = chosen == null ? "" : chosen.trim();
        if (wanted.length() > 0) {
            return indexOf(list, wanted) >= 0 ? STATE_CHOSEN : STATE_GONE;
        }
        return list.size() == 1 ? STATE_ONE : STATE_CHOOSE;
    }

    public static int indexOf(List<Candidate> list, String name) {
        if (list == null || name == null) return -1;
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i).name.equalsIgnoreCase(name.trim())) return i;
        }
        return -1;
    }

    /** The account to show first in the picker: the one owning a primary calendar, else the first. */
    public static int preferredIndex(List<Candidate> list) {
        if (list == null || list.isEmpty()) return -1;
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i).primary) return i;
        }
        return 0;
    }

    /** The account the app may use right now, or null when it must not create a calendar yet. */
    public static String nameFor(String state, String chosen, List<Candidate> list) {
        if (STATE_CHOSEN.equals(state)) return chosen == null ? null : chosen.trim();
        if (STATE_ONE.equals(state) && list != null && list.size() == 1) return list.get(0).name;
        return null;
    }
}
