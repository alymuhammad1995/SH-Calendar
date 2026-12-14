"""Turns the launcher icon's two moving parts into vector drawables.

The adaptive icon's foreground used to be a 288px raster (72dp at 4x) drawn into a 108dp layer,
so every launcher scaled it up by 1.5 and the day name went soft. A vector has no density and no
scaling: the outlines below come straight from the bundled Inter Bold, laid out on the 108dp
foreground with the 72dp design centred inside it.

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


def vector(path, color):
    return ('<?xml version="1.0" encoding="utf-8"?>\n'
            '<!-- Generated from Inter Bold by hold-share/tests/icons_vector.py; a vector, so no\n'
            '     launcher density has to scale it. -->\n'
            '<vector xmlns:android="http://schemas.android.com/apk/res/android"\n'
            '    android:width="108dp" android:height="108dp"\n'
            '    android:viewportWidth="108" android:viewportHeight="108">\n'
            '    <path android:fillColor="%s" android:pathData="%s" />\n'
            '</vector>\n' % (color, path))


for word in WORDS:
    open('res/drawable/ic_vword_%s.xml' % word.lower(), 'w', encoding='utf-8').write(
        vector(path_for(word, 7.0, 27.0 + SAFE), '#FFFF3B30'))
for day in range(1, 32):
    open('res/drawable/ic_vnum_%02d.xml' % day, 'w', encoding='utf-8').write(
        vector(path_for(str(day), 24.0, 50.0 + SAFE), '#FF000000'))
print('wrote 7 day names and 31 numerals as vectors')
