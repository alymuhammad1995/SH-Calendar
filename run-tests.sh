#!/bin/bash
# Runs the plain-JVM suite from wherever this archive was unpacked.
# Only the Android-free classes are compiled: anything importing android.* needs the SDK.
set -e
cd "$(dirname "$0")"
# find a JDK: JAVA_HOME, then the one the app was built with, then whatever is on PATH
if [ -z "$JAVA_HOME" ] && [ -d /downloads/android-build/tools/jdk-17.0.21.1+2 ]; then
  JAVA_HOME=/downloads/android-build/tools/jdk-17.0.21.1+2
fi
if [ -n "$JAVA_HOME" ]; then PATH="$JAVA_HOME/bin:$PATH"; fi
OUT=$(mktemp -d)
PURE="AccountChoice CalendarChoices CloudCodec CloudConfig CloudMerge CountryOccasions CountryTable \
EventDraft HijriCal Numerals OccasionKind OccasionMarker Occasions OwnedLog PersonalEntries Phrases RecreateGate \
Reminders ReminderLedger EventAlarms SearchIndex SyncPlan SyncTruth Undo DateFields DisplayDate Greetings Update Layouts Week Palette Skin AppTheme Time12"
FILES=""
for c in $PURE; do FILES="$FILES src/com/aly/hijricalendar/$c.java"; done
javac -encoding UTF-8 -d "$OUT" $FILES tests/TestSuite.java
java -cp "$OUT" TestSuite
