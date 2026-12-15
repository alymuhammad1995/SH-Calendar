import pathlib, re, sys

root = pathlib.Path('/downloads/android-app')
fails = []

families = {
    'widget_square': ['w_root', 'w_week', 'w_day', 'w_month'],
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
# One alias per pair of day name and day of the month: the launcher icon shows today's date, and
# an icon cannot be redrawn at runtime, so every pair it might need exists ahead of time.
aliases = re.findall(r'android:name="\.Ic(\d)_(\d\d)".*?android:enabled="(\w+)"', manifest, flags=re.S)
if len(aliases) != 217:
    fails.append('expected 217 icon aliases (7 day names x 31 days), found %d' % len(aliases))
names = set('%s_%s' % (dow, day) for dow, day, _ in aliases)
missing = [('%d_%02d' % (dow, day)) for dow in range(7) for day in range(1, 32)
           if ('%d_%02d' % (dow, day)) not in names]
if missing:
    fails.append('missing icon aliases: %s' % ', '.join(missing[:8]))
enabled = ['%s_%s' % (dow, day) for dow, day, state in aliases if state == 'true']
if enabled != ['6_01']:
    fails.append('expected only Ic6_01 enabled by default (Saturday the 1st), got %s' % enabled)
# Every alias points at an icon that exists. The icon is one layer-list drawable, drawn from the
# white card and the two glyphs, and it is deliberately not an adaptive icon: since 2.16.38 the app
# hands the phone a finished picture and lets no mask, background layer or theme colour compose it.
for dow, day, _ in aliases:
    icon = root / ('res/drawable/ic_cal_%s_%s.xml' % (dow, day))
    adaptive = root / ('res/drawable-anydpi-v26/ic_cal_%s_%s.xml' % (dow, day))
    if not icon.exists():
        fails.append('alias Ic%s_%s has no icon of its own' % (dow, day))
    if adaptive.exists():
        fails.append('alias Ic%s_%s still has an adaptive icon for the phone to compose' % (dow, day))
        break

# The adaptive icon's foreground is a vector, so no launcher density has to scale a raster up:
# the glyphs live in res/drawable as 108dp vector drawables, and every face layer-list uses them.
for word in ('mon', 'tue', 'wed', 'thu', 'fri', 'sat', 'sun'):
    if not (root / ('res/drawable/ic_vword_%s.xml' % word)).exists():
        fails.append('missing vector day name ic_vword_%s' % word)
for day in range(1, 32):
    if not (root / ('res/drawable/ic_vnum_%02d.xml' % day)).exists():
        fails.append('missing vector numeral ic_vnum_%02d' % day)
for face in (root / 'res/drawable').glob('ic_face_*.xml'):
    text = face.read_text(encoding='utf-8')
    if '@drawable/ic_vword_' not in text or '@drawable/ic_vnum_' not in text:
        fails.append('%s is not built from the vector glyphs' % face.name)
        break

# The app carries its own typefaces: four pairings he can pick between in settings, every family
# under the SIL Open Font License, bundled rather than downloaded.
for needed in ('inter_regular', 'inter_medium', 'inter_bold', 'inter_light',
               'plex_ar_regular', 'plex_ar_medium', 'plex_ar_bold',
               'noto_ar_regular', 'noto_ar_bold', 'almarai_regular', 'almarai_bold',
               'publicsans_regular', 'publicsans_bold',
               'inter', 'plex_ar', 'noto_ar', 'almarai', 'publicsans'):
    if not (root / ('res/font/%s.ttf' % needed)).exists() and not (root / ('res/font/%s.xml' % needed)).exists():
        fails.append('missing bundled font %s' % needed)
# the licence texts travel inside the app, as the SIL Open Font License requires
for licence in ('font_licence_inter.txt', 'font_licence_ibm_plex.txt', 'font_licence_noto.txt',
                'font_licence_almarai.txt', 'font_licence_publicsans.txt'):
    if not (root / ('res/raw/%s' % licence)).exists():
        fails.append('missing font licence %s' % licence)
# every widget layout must name one of the bundled Arabic families, so no widget can fall back to
# the phone's own face; the naskh variants ask for the phone's serif on purpose.
bundled = ('@font/plex_ar', '@font/noto_ar', '@font/almarai')
for layout in (root / 'res/layout').glob('widget_*.xml'):
    text = layout.read_text(encoding='utf-8')
    if not any(f in text for f in bundled) and 'fontFamily="serif"' not in text:
        fails.append('%s does not use the bundled font' % layout.name)
# every sans widget layout needs a variant per Arabic face, or a pairing would draw the widget in
# the wrong family
for base in ('widget_month_s0', 'widget_month_s1', 'widget_strip_s0', 'widget_strip_s1',
             'widget_square_s0', 'widget_square_s1'):
    for suffix in ('', '_n', '_a'):
        if not (root / ('res/layout/%s%s.xml' % (base, suffix))).exists():
            fails.append('missing widget layout %s%s.xml' % (base, suffix))

print('layout and manifest checks: %d problem(s)' % len(fails))
for f in fails:
    print('  - ' + f)
sys.exit(1 if fails else 0)
