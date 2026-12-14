"""Turns the launcher icon's two moving parts into vector drawables.

The icon used to be built from rasters: a 288px sheet of glyphs drawn into a 108dp adaptive
foreground (so every launcher scaled it up 1.5x) and the same sheet inside a 48dp legacy icon
(where the art overflowed). A vector has no density and no scaling: the outlines below come
straight from the bundled Inter Bold, laid out twice - once on the 108dp foreground with the 72dp
design centred inside it, and once on a 48dp tile for the pre-Android-8 icon.

Run from the project root:  python3 hold-share/tests/icons_vector.py
"""
from fontTools.ttLib import TTFont
from fontTools.pens.svgPathPen import SVGPathPen
from fontTools.pens.transformPen import TransformPen
from fontTools.misc.transform import Transform

font = TTFont('res/font/inter_bold.ttf')
upem = font['head'].unitsPerEm
cmap = font.getBestCmap()
glyphs = font.getGlyphSet()
hmtx = font['hmtx']
VIEW = 108.0   # the adaptive foreground's own size, dp
SAFE = 18.0    # the inset that centres the 72dp design inside the 108dp layer
WORDS = ["MON", "TUE", "WED", "THU", "FRI", "SAT", "SUN"]


def path_for(text, size_dp, baseline_dp):
    scale = size_dp / upem
    advances = [hmtx[cmap[ord(c)]][0] for c in text]
    x = (VIEW - sum(advances) * scale) / 2.0
    pen = SVGPathPen(glyphs, ntos=lambda v: ('%.2f' % v).rstrip('0').rstrip('.'))
    for ch, adv in zip(text, advances):
        t = Transform().translate(x, baseline_dp).scale(scale, -scale)
        glyphs[cmap[ord(ch)]].draw(TransformPen(pen, t))
        x += adv * scale
    return pen.getCommands()


def path_in(view, text, size_dp, baseline_dp):
    global VIEW
    keep = VIEW
    VIEW = float(view)
    try:
        return path_for(text, size_dp, baseline_dp)
    finally:
        VIEW = keep


def vector(path, color, view, width_dp, height_dp):
    return ('<?xml version="1.0" encoding="utf-8"?>\n'
            '<!-- Generated from Inter Bold by hold-share/tests/icons_vector.py; a vector, so no\n'
            '     launcher density has to scale it. -->\n'
            '<vector xmlns:android="http://schemas.android.com/apk/res/android"\n'
            '    android:width="%sdp" android:height="%sdp"\n'
            '    android:viewportWidth="%s" android:viewportHeight="%s">\n'
            '    <path android:fillColor="%s" android:pathData="%s" />\n'
            '</vector>\n' % (width_dp, height_dp, view, view, color, path))


# The adaptive foreground: 108dp, the 72dp design centred inside it.
for word in WORDS:
    open('res/drawable/ic_vword_%s.xml' % word.lower(), 'w', encoding='utf-8').write(
        vector(path_in(108, word, 7.0, 27.0 + SAFE), '#FFFF3B30', 108, 108, 108))
for day in range(1, 32):
    open('res/drawable/ic_vnum_%02d.xml' % day, 'w', encoding='utf-8').write(
        vector(path_in(108, str(day), 24.0, 50.0 + SAFE), '#FF000000', 108, 108, 108))

# The pre-Android-8 icon: the same design on a 48dp tile, one to one with the legacy icon size,
# so nothing is scaled there either.
LEGACY = 48.0 / 72.0
for word in WORDS:
    open('res/drawable/ic_lword_%s.xml' % word.lower(), 'w', encoding='utf-8').write(
        vector(path_in(48, word, 7.0 * LEGACY, 27.0 * LEGACY), '#FFFF3B30', 48, 48, 48))
for day in range(1, 32):
    open('res/drawable/ic_lnum_%02d.xml' % day, 'w', encoding='utf-8').write(
        vector(path_in(48, str(day), 24.0 * LEGACY, 50.0 * LEGACY), '#FF000000', 48, 48, 48))

print('wrote 7 day names and 31 numerals, twice: 108dp adaptive and 48dp legacy')
