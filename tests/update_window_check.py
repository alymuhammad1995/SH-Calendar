#!/usr/bin/env python3
"""Checks that the update window stays put while it downloads.

He taps Update now and the window has to stay until the download finishes, then say to install, and
a failure has to say why and offer another go. Every one of these is a way that window used to go
away or never appear, held in place here:

  * the download window cannot be dismissed by a touch outside it or by the back gesture
  * the screen brings the window back when it rebuilds under it
  * a cancelled download clears the running flag, so the next tap starts a real download
  * a download waiting for the install permission starts when the screen comes back
  * a failure says why and offers "try again"
"""
import os
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SRC = os.path.join(ROOT, 'src', 'com', 'aly', 'hijricalendar')

problems = []


def read(name):
    try:
        with open(os.path.join(SRC, name), encoding='utf-8') as handle:
            return handle.read()
    except IOError:
        problems.append('%s is missing' % name)
        return ''


install = read('UpdateInstall.java')
settings = read('SettingsActivity.java')
main = read('MainActivity.java')


def need(text, needle, why, count=1):
    if text.count(needle) < count:
        problems.append(why + ' (' + needle.strip() + ')')


# 1. The window cannot be dismissed by a stray touch or the back gesture.
need(install, 'dialog.setCancelable(false);', 'a window in the update flow can still be cancelled',
     count=4)
need(install, 'dialog.setCanceledOnTouchOutside(false);',
     'a window in the update flow still closes on a touch outside it', count=4)

# 2. A rebuilt screen puts the download window back.
need(install, 'public static void attach(final Activity activity)', 'nothing re-attaches the window')
need(main, 'UpdateInstall.attach(this);', 'the screen never calls attach, so a rebuild loses the window')

# 3. A cancelled download clears the running flag instead of blocking every later tap.
if 'running = false;' not in install.split('if (cancelled) {', 1)[-1].split('return;', 1)[0]:
    problems.append('a cancelled download leaves running true, so the next tap starts nothing')

# 4. A download waiting for the install permission is kept and started on the way back.
need(install, 'waiting = true;', 'the request is not kept when the install permission is missing')
need(install, 'waiting = false;\n                start(activity, version, asset, page);',
     'coming back with the permission on does not start the download')

# 5. A failure says why, offers another go, and cannot be waved away.
need(install, 'جرّب تاني', 'the failure window offers no retry')
need(install, 'setPositiveButton(ar ? "جرّب تاني"', 'the retry is not the positive button')

# 6. Both entry points use the same path, and neither rebuilds the screen out from under it.
need(settings, 'UpdateInstall.attach(this);', 'the settings screen never re-attaches the window')
need(settings, 'UpdateCheck.prompt(SettingsActivity.this, version, link);',
     'the settings screen does not open the same update notice')
need(settings, 'if (UpdateInstall.running()) return;',
     'the settings screen rebuilds itself while a download runs')

# 7. There is one update notice in the app, and both screens open it. A second implementation is
# how the two entry points drift apart, so the check counts the definitions.
notice_defs = install.count('public static android.app.AlertDialog prompt(') \
    + main.count('public static android.app.AlertDialog prompt(') \
    + settings.count('public static android.app.AlertDialog prompt(')
prompt_in_check = read('UpdateCheck.java')
if prompt_in_check.count('public static android.app.AlertDialog prompt(') != 1:
    problems.append('the update notice is not defined exactly once')
if 'UpdateCheck.prompt(SettingsActivity.this' not in settings:
    problems.append('the settings screen builds its own notice instead of opening the shared one')
if 'UpdateCheck.prompt(this, version, link)' not in main:
    problems.append('the main screen builds its own notice instead of opening the shared one')
if 'UpdateCheck.prompt(' not in settings or 'UpdateCheck.prompt(' not in main:
    problems.append('one of the two entry points does not go through UpdateCheck.prompt')

# 8. The download ends by telling him to install, and the install starts from that window.
need(install, 'setPositiveButton(ar ? "تثبيت"', 'the download does not end on an install button')
need(install, 'install(activity, file);', 'the install button does not open the system installer')

# 9. The download reports a percentage, not a spinner forever.
need(install, 'progressLine(ar, percent)', 'the download window shows no counted progress')
need(install, 'progress.setIndeterminate(percent <= 0)', 'the bar is not driven by the download')

if problems:
    for one in problems:
        print('update window check: ' + one)
    print('update window check: %d problem(s)' % len(problems))
    sys.exit(1)
print('update window check: 0 problem(s)')
