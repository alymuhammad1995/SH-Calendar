"""Every component class in src must be declared in the manifest, and every declared one must exist.

2.16.14 rewrote AndroidManifest.xml for the icon aliases and dropped the four receivers that carry
the reminder alarm, the re-arm after a reboot, the daily backup and the redraw after an update.
Nothing noticed for ten releases: the alias count was checked, the components were not. A class
whose work is never delivered fails silently, which is the worst way for a reminder to fail.

So this check is the guard. It reads the classes in src, reads the manifest, and fails on any
mismatch in either direction. Run it from checks.sh and from build.sh, so a release cannot be built
without it.
"""

import pathlib
import re
import sys
import xml.etree.ElementTree as ET

ANDROID = '{http://schemas.android.com/apk/res/android}'
ROOT = pathlib.Path(__file__).resolve().parent.parent

# What a class extends, to which element it must be declared. Widget providers are receivers.
RECEIVER_BASES = ('BroadcastReceiver', 'AppWidgetProvider', 'WakefulBroadcastReceiver')
SERVICE_BASES = ('Service', 'IntentService', 'JobService', 'JobIntentService',
                 'AccessibilityService', 'InputMethodService', 'WallpaperService')
PROVIDER_BASES = ('ContentProvider',)
ACTIVITY_BASES = ('Activity', 'AppCompatActivity', 'ListActivity', 'FragmentActivity',
                  'PreferenceActivity', 'TabActivity', 'ExpandableListActivity')

ELEMENT_FOR_BASE = {}
for base in RECEIVER_BASES:
    ELEMENT_FOR_BASE[base] = 'receiver'
for base in SERVICE_BASES:
    ELEMENT_FOR_BASE[base] = 'service'
for base in PROVIDER_BASES:
    ELEMENT_FOR_BASE[base] = 'provider'
for base in ACTIVITY_BASES:
    ELEMENT_FOR_BASE[base] = 'activity'

COMPONENT_ELEMENTS = ('activity', 'receiver', 'service', 'provider')


def classes_in_source():
    """Every top-level class in src, with the simple name of the class it extends, or ''."""
    found = {}
    src = ROOT / 'src'
    if not src.is_dir():
        return found
    for path in sorted(src.rglob('*.java')):
        text = path.read_text(encoding='utf-8', errors='replace')
        # strip comments so a mention of a base class in a doc comment is not read as a declaration
        text = re.sub(r'/\*.*?\*/', '', text, flags=re.S)
        text = re.sub(r'//[^\n]*', '', text)
        name = path.stem
        match = re.search(r'\bclass\s+' + re.escape(name) + r'\b[^{]*?\bextends\s+([\w.]+)', text)
        base = ''
        if match:
            base = match.group(1).split('.')[-1]
        found[name] = base
    return found


def manifest_path():
    if len(sys.argv) > 1 and sys.argv[1].strip():
        return pathlib.Path(sys.argv[1])
    return ROOT / 'AndroidManifest.xml'


def short(name):
    """'.Foo' and 'com.aly.hijricalendar.Foo' are both 'Foo'."""
    if name is None:
        return ''
    return name.split('.')[-1]


def main():
    path = manifest_path()
    if not path.exists():
        print('component check: no manifest at %s' % path)
        return 1
    tree = ET.parse(path)
    root = tree.getroot()

    problems = []

    declared = {element: {} for element in COMPONENT_ELEMENTS}
    aliases = []
    for element in root.iter():
        tag = element.tag
        if tag == 'activity-alias':
            aliases.append(short(element.get(ANDROID + 'name')))
            continue
        if tag in COMPONENT_ELEMENTS:
            declared[tag][short(element.get(ANDROID + 'name'))] = element

    classes = classes_in_source()

    # 1. Every component class in src is declared, under the element its base class implies.
    for name, base in sorted(classes.items()):
        wanted = ELEMENT_FOR_BASE.get(base)
        if wanted is None:
            continue
        if name not in declared[wanted]:
            problems.append('%s extends %s but is not declared as <%s> in the manifest, so nothing '
                            'it does ever runs' % (name, base, wanted))

    # 2. Every declared component names a class that exists: a rename that leaves the manifest
    #    behind is the same silent failure from the other side.
    for element, entries in sorted(declared.items()):
        for name in sorted(entries):
            if name not in classes:
                problems.append('<%s android:name=".%s"> names no class in src' % (element, name))

    # 3. Every launcher alias points at a real activity.
    for name in aliases:
        if not name:
            continue
        for element in root.iter('activity-alias'):
            if short(element.get(ANDROID + 'name')) != name:
                continue
            target = short(element.get(ANDROID + 'targetActivity'))
            if target and target not in classes:
                problems.append('activity-alias %s points at %s, which is not a class in src'
                                % (name, target))
            break

    # 4. A receiver listening for a protected broadcast needs the permission that delivers it.
    permissions = set()
    for element in root.iter('uses-permission'):
        permissions.add(short(element.get(ANDROID + 'name')))
    for name, element in sorted(declared['receiver'].items()):
        actions = set()
        for child in element.iter('action'):
            actions.add(child.get(ANDROID + 'name') or '')
        if 'android.intent.action.BOOT_COMPLETED' in actions and 'RECEIVE_BOOT_COMPLETED' not in permissions:
            problems.append('%s listens for BOOT_COMPLETED but the manifest does not ask for '
                            'RECEIVE_BOOT_COMPLETED' % name)

    for problem in problems:
        print('  - ' + problem)
    print('component check: %d problem(s), %d class(es) read, %d declared component(s)'
          % (len(problems), len(classes), sum(len(v) for v in declared.values())))
    return 1 if problems else 0


if __name__ == '__main__':
    sys.exit(main())
