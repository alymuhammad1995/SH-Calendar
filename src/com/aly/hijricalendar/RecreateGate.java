package com.aly.hijricalendar;

/**
 * Decides when a screen has to be rebuilt after a setting changes.
 *
 * The screen records the settings generation it was built from. A rebuild happens when the
 * generation has moved on since then, or when the phone's light/dark mode changed under an
 * automatic theme. Each distinct change rebuilds at most once, and the generation the screen
 * was built from never rebuilds it, so a screen can not get stuck rebuilding itself.
 *
 * No Android dependency, so it can be tested on a plain JVM.
 */
public final class RecreateGate {

    private int seen;
    private boolean themeRebuilt;

    public RecreateGate(int builtWith) {
        this.seen = builtWith;
    }

    /** The generation this screen last accounted for. */
    public int seen() {
        return seen;
    }

    /**
     * True when the screen should be rebuilt now. Calling it again for the same generation
     * returns false, so a rebuild loop is impossible even if the cause never goes away.
     */
    public boolean shouldRecreate(int generation, boolean autoTheme, boolean darkNow, boolean systemDark) {
        if (generation != seen) {
            seen = generation;
            return true;
        }
        boolean themeChanged = autoTheme && darkNow != systemDark;
        if (themeChanged && !themeRebuilt) {
            themeRebuilt = true;
            return true;
        }
        return false;
    }
}
