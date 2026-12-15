#!/bin/bash
set -e
export JAVA_HOME=/downloads/android-build/tools/jdk-17.0.21.1+2
export PATH="$JAVA_HOME/bin:$PATH"
cd /downloads/android-app
rm -rf /tmp/tests-out && mkdir -p /tmp/tests-out
echo "== date engine tests =="
javac -encoding UTF-8 -d /tmp/tests-out src/com/aly/hijricalendar/HijriCal.java src/com/aly/hijricalendar/Occasions.java src/com/aly/hijricalendar/CountryTable.java src/com/aly/hijricalendar/CountryOccasions.java src/com/aly/hijricalendar/SyncPlan.java src/com/aly/hijricalendar/PersonalEntries.java src/com/aly/hijricalendar/OccasionKind.java src/com/aly/hijricalendar/OccasionMarker.java src/com/aly/hijricalendar/Numerals.java src/com/aly/hijricalendar/RecreateGate.java src/com/aly/hijricalendar/CalendarChoices.java src/com/aly/hijricalendar/AccountChoice.java src/com/aly/hijricalendar/Phrases.java src/com/aly/hijricalendar/OwnedLog.java src/com/aly/hijricalendar/SyncTruth.java src/com/aly/hijricalendar/CloudCodec.java src/com/aly/hijricalendar/CloudMerge.java src/com/aly/hijricalendar/EventDraft.java src/com/aly/hijricalendar/SearchIndex.java src/com/aly/hijricalendar/Reminders.java src/com/aly/hijricalendar/ReminderLedger.java src/com/aly/hijricalendar/EventAlarms.java src/com/aly/hijricalendar/DateFields.java src/com/aly/hijricalendar/DisplayDate.java src/com/aly/hijricalendar/Greetings.java src/com/aly/hijricalendar/Update.java src/com/aly/hijricalendar/Layouts.java src/com/aly/hijricalendar/Week.java src/com/aly/hijricalendar/Palette.java src/com/aly/hijricalendar/AppTheme.java src/com/aly/hijricalendar/Skin.java src/com/aly/hijricalendar/Time12.java tests/TestSuite.java
java -cp /tmp/tests-out TestSuite
echo "== layout and manifest checks =="
python3 tests/layout_check.py
echo "== component check =="
python3 tests/component_check.py
echo "== form checks =="
python3 tests/form_check.py
echo "== refresh checks =="
python3 tests/refresh_check.py
echo "== apk checks =="
APK=${1:-/downloads/HijriCalendar-1.4.apk}
BT=/downloads/android-build/sdk/build-tools/34.0.0
$BT/apksigner verify "$APK" && echo "signature ok"
COUNT=$($BT/aapt2 dump xmltree --file AndroidManifest.xml "$APK" 2>/dev/null | grep -c "E: activity-alias")
echo "aliases in apk: $COUNT"
test "$COUNT" -eq 217 || { echo "alias count wrong: expected 217 (7 day names x 31 days)"; exit 1; }
# The four receivers carry work no screen does: the reminder alarm, the re-arm after a reboot,
# the daily backup and the redraw after an update. 2.16.14 dropped them from the manifest and
# nothing noticed for ten releases, so the built artifact is read back here, not the source.
for NAME in ReminderReceiver ReminderBootReceiver BackupReceiver UpdateReceiver; do
  $BT/aapt2 dump xmltree --file AndroidManifest.xml "$APK" 2>/dev/null | grep -q "\"\.$NAME\"" \
    || { echo "the apk does not declare .$NAME, so its work never runs"; exit 1; }
done
# The row shows one icon, on the left. A large icon is the second one, on the right, so the built
# dex is read back here rather than the source: no call to setLargeIcon and no picture style may
# survive in the artifact.
if unzip -p "$APK" classes.dex | grep -aq "setLargeIcon"; then
  echo "the apk still calls setLargeIcon, so a second icon is drawn on the right"; exit 1
fi
if unzip -p "$APK" classes.dex | grep -aq "BigPictureStyle"; then
  echo "the apk still uses a picture style"; exit 1
fi
echo "one icon in the row: no setLargeIcon and no picture style in the apk"
# The reminder row is drawn by the app, so its left mark cannot be an icon the phone kept from an
# older build. Both halves are read back from the artifact: the layout and the call that uses it.
unzip -l "$APK" | grep -q "res/layout/notif_row.xml" \
  || { echo "the apk has no notif_row layout, so the row is back to the system's icon slot"; exit 1; }
unzip -p "$APK" classes.dex | grep -aq "setCustomContentView" \
  || { echo "the apk never sets a custom content view, so the row is not ours"; exit 1; }
echo "the reminder row is drawn by the app: notif_row layout present and used"
echo "reminder, backup and update receivers are in the apk"
echo "all checks passed"
