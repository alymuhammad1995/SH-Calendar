#!/usr/bin/env python3
"""Checks that a write or someone else's change reaches the screen without a restart.

The app drew the calendar from a snapshot in memory and only rebuilt the screen from scratch, so an
edit showed its new values only after the app was closed and opened again, and a change made in
another calendar app never arrived at all. These checks hold the fix in place:

  * the screen watches the calendar provider while it is in front
  * the events card is drawn again when a read lands, not only when the screen is built
  * the write paths redraw in place instead of rebuilding the screen from the old snapshot
  * a read asked for while another is running is queued, not dropped
  * the notification's delete answers in the slot it asked in, and checks that the row is gone
"""
import os
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SRC = os.path.join(ROOT, 'src', 'com', 'aly', 'hijricalendar')

problems = []


def read(name):
    path = os.path.join(SRC, name)
    try:
        with open(path, encoding='utf-8') as handle:
            return handle.read()
    except IOError:
        problems.append('%s is missing' % name)
        return ''


def need(name, text, needle, why):
    if needle not in text:
        problems.append('%s: %s (%s)' % (name, why, needle))


main = read('MainActivity.java')
cache = read('CalendarCache.java')
receiver = read('ReminderReceiver.java')
edit = read('EventEdit.java')

# 1. The screen watches the calendar while it is in front.
need('MainActivity.java', main, 'registerContentObserver(CalendarContract.Events.CONTENT_URI, true,',
     'the calendar is not watched while the screen is open')
need('MainActivity.java', main, 'unregisterContentObserver(calendarWatcher)',
     'the watcher is never removed')
need('MainActivity.java', main, 'watchCalendar();', 'the watcher is never started')
need('MainActivity.java', main, 'unwatchCalendar();', 'the watcher is never stopped')
need('MainActivity.java', main, 'if (startedOnce) refreshFromProvider();',
     'coming back to the screen does not read the calendar again')

# 2. The events card is drawn again when a read lands.
need('MainActivity.java', main, 'private void renderEventsCard()', 'the events card cannot be redrawn')
need('MainActivity.java', main, 'eventsSlot.addView(eventsCard());',
     'the events card is not drawn into its slot')
if 'private void renderData() {\n        loadEvents();\n        renderEventsCard();\n        renderMonth();' not in main:
    problems.append('MainActivity.java: renderData does not redraw the card and the month together')
need('MainActivity.java', main, 'CalendarCache.ensure(this, from, to, new Runnable() {\n            public void run() {\n                renderData();',
     'a read that lands does not redraw the card')

# 3. A write redraws in place instead of rebuilding the screen from the old snapshot.
for path in ('afterEventWrite', 'writeEvent'):
    start = main.find('private void %s(' % path)
    if start < 0:
        problems.append('MainActivity.java: %s is gone' % path)
        continue
    end = main.find('\n    private ', start + 10)
    body = main[start:end if end > 0 else len(main)]
    if 'recreate();' in body:
        problems.append('MainActivity.java: %s still rebuilds the screen from the cache' % path)
    if 'refreshFromProvider();' not in body:
        problems.append('MainActivity.java: %s does not read the calendar again' % path)

# 4. A caller that asks while a read is running is queued, not dropped.
need('CalendarCache.java', cache, 'waiting.add(ready)', 'callers waiting for a read are dropped')
need('CalendarCache.java', cache, 'if (loading) return;',
     'a second caller while a read is running is not queued')
need('CalendarCache.java', cache, 'stale = mine != generation',
     'a read that overlapped a write can be stored as fresh')

# 5. The notification's delete answers in its own slot and proves the row is gone.
need('ReminderReceiver.java', receiver, 'EventEdit.exists(app, eventId)',
     'the delete is not checked against the calendar')
need('ReminderReceiver.java', receiver, 'Notifications.showEventProblem(app, notificationId,',
     'a refused delete does not answer in the slot the question was asked in')
need('EventEdit.java', edit, 'CalendarContract.Events._ID + "=?", new String[]{String.valueOf(record.eventId)}',
     'the delete has only one way of asking the provider')
need('EventEdit.java', edit, 'public static boolean exists(Context context, long eventId)',
     'there is no way to check that a row is gone')

if problems:
    for one in problems:
        print('refresh check: ' + one)
    print('refresh check: %d problem(s)' % len(problems))
    sys.exit(1)
print('refresh check: 0 problem(s)')
