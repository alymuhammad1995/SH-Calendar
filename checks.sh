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
echo "== update window checks =="
python3 tests/update_window_check.py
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
# One strip per notification: no custom content view anywhere, so the system draws its own row.
if unzip -p "$APK" classes.dex | grep -aq "setCustomContentView"; then
  echo "the apk sets a custom content view, which draws a second strip under the system's header"; exit 1
fi
# The app icon is a plain bitmap at five densities and nothing else: no adaptive icon for a phone to
# compose with a mask, a background layer or a theme colour of its own.
if unzip -l "$APK" | grep -q "mipmap-anydpi-v26/"; then
  echo "an adaptive icon is still in the apk, so a phone composes the icon itself"; exit 1
fi
if unzip -l "$APK" | grep -q "drawable-anydpi-v26/"; then
  echo "an adaptive alias icon is still in the apk, so a phone composes a date icon itself"; exit 1
fi
for D in mdpi hdpi xhdpi xxhdpi xxxhdpi; do
  unzip -l "$APK" | grep -q "res/mipmap-$D-v4/ic_app_icon.png" \
    || { echo "the apk has no $D app icon png"; exit 1; }
done
echo "one strip, and a plain bitmap app icon at five densities"
echo "reminder, backup and update receivers are in the apk"
echo "all checks passed"
