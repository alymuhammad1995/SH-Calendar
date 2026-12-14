import pathlib, re, sys

root = pathlib.Path('/downloads/android-app')
fails = []

families = {
    'widget_square': ['w_root', 'w_week', 'w_day', 'w_month'],
    'widget_occasion': ['w_root', 'w_week', 'w_date', 'w_occasion'],
    'widget_strip': ['w_root', 'w_line'],
    'widget_month': ['w_root', 'w_title'] + ['wd%d' % i for i in range(7)] + ['row%d' % i for i in range(6)] + ['c%d' % i for i in range(42)],
}

for family, ids in families.items():
    for style in range(3):
        path = root / ('res/layout/%s_s%d.xml' % (family, style))
        if not path.exists():
            fails.append('missing layout %s' % path.name)
            continue
        xml = path.read_text(encoding='utf-8')
        present = set(re.findall(r'android:id="@\+id/(\w+)"', xml))
        for need in ids:
            if need not in present:
                fails.append('%s lacks id %s' % (path.name, need))
        if 'fontFamily' not in xml:
            fails.append('%s has no font family' % path.name)

support = (root / 'src/com/aly/hijricalendar/WidgetSupport.java').read_text(encoding='utf-8')
for name in set(re.findall(r'R\.layout\.(\w+)', support)):
    if not (root / ('res/layout/%s.xml' % name)).exists():
        fails.append('WidgetSupport references missing layout %s' % name)

all_ids = set()
for xml_path in (root / 'res/layout').glob('*.xml'):
    all_ids |= set(re.findall(r'android:id="@\+id/(\w+)"', xml_path.read_text(encoding='utf-8')))
for name in set(re.findall(r'R\.id\.(\w+)', support)):
    if name not in all_ids:
        fails.append('WidgetSupport references missing id %s' % name)

for info in (root / 'res/xml').glob('*.xml'):
    for ref in re.findall(r'@layout/(\w+)', info.read_text(encoding='utf-8')):
        if not (root / ('res/layout/%s.xml' % ref)).exists():
            fails.append('%s points at missing layout %s' % (info.name, ref))

manifest = (root / 'AndroidManifest.xml').read_text(encoding='utf-8')
aliases = re.findall(r'android:name="\.Day(\d+)".*?android:enabled="(\w+)"', manifest, flags=re.S)
if len(aliases) != 30:
    fails.append('expected 30 day aliases, found %d' % len(aliases))
enabled = [n for n, state in aliases if state == 'true']
if enabled != ['01']:
    fails.append('expected only Day01 enabled by default, got %s' % enabled)

print('layout and manifest checks: %d problem(s)' % len(fails))
for f in fails:
    print('  - ' + f)
sys.exit(1 if fails else 0)
