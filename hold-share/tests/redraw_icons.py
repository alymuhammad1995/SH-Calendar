"""Draws every icon in the app as one system, straight into res/drawable.

The icons had drifted: some were bitmaps traced from 96px art, some were filled Material paths,
some were text glyphs (a typed × for close, ↗ for share, ✓ for selected), and the gear read as a
ring with spokes rather than a cog. This file is now the single source for them.

One system, decided once and applied to every icon:

* a 24x24 grid, content kept inside 2.5..21.5, so optical sizes match across the set;
* one colour (the app's teal), one cap and one join (round), so terminals agree;
* two stroke weights, both optical: 1.6 for the icons drawn at 20-26dp, 2.0 for the small marks
  drawn at 16dp, so each icon carries the same weight on screen rather than the same number;
* real curves, not sampled points: arcs and corners are emitted as cubic Beziers, so the shape is
  smooth at any size and there is nothing to facet when the phone scales it up.

Run from the project root:  python3 hold-share/tests/redraw_icons.py
"""
import math

from fontTools.ttLib import TTFont
from fontTools.pens.svgPathPen import SVGPathPen
from fontTools.pens.transformPen import TransformPen
from fontTools.misc.transform import Transform

COLOUR = '#FF2F7D6C'   # the app's teal, the same accent the section headings use
OUT = 'res/drawable/'
STROKE = 1.6           # icons drawn at 20-26dp
SMALL = 2.0            # marks drawn at 16dp

font = TTFont('res/font/inter_bold.ttf')
UPEM = font['head'].unitsPerEm
CMAP = font.getBestCmap()
GLYPHS = font.getGlyphSet()
HMTX = font['hmtx']


# ---------- geometry, all of it returning path data with real curves

def f(v):
    """A number short enough to read in the XML and exact to a hundredth of a unit."""
    return ('%.2f' % v).rstrip('0').rstrip('.')


def move(x, y):
    return 'M%s %s' % (f(x), f(y))


def arc(cx, cy, rx, ry, a0, a1):
    """Cubic Beziers along an elliptical arc, angles in degrees, at most 90 degrees a segment."""
    segments = max(1, int(math.ceil(abs(a1 - a0) / 90.0)))
    step = (a1 - a0) / segments
    out = []
    t0 = math.radians(a0)
    for _ in range(segments):
        t1 = t0 + math.radians(step)
        k = 4.0 / 3.0 * math.tan((t1 - t0) / 4.0)
        x0, y0 = cx + rx * math.cos(t0), cy - ry * math.sin(t0)
        x1, y1 = cx + rx * math.cos(t1), cy - ry * math.sin(t1)
        dx0, dy0 = -rx * math.sin(t0), -ry * math.cos(t0)
        dx1, dy1 = -rx * math.sin(t1), -ry * math.cos(t1)
        out.append('C%s %s %s %s %s %s' % (
            f(x0 + k * dx0), f(y0 + k * dy0), f(x1 - k * dx1), f(y1 - k * dy1), f(x1), f(y1)))
        t0 = t1
    return ' '.join(out)


def arc_path(cx, cy, rx, ry, a0, a1):
    x0, y0 = cx + rx * math.cos(math.radians(a0)), cy - ry * math.sin(math.radians(a0))
    return move(x0, y0) + ' ' + arc(cx, cy, rx, ry, a0, a1)


def circle(cx, cy, r):
    return move(cx + r, cy) + ' ' + arc(cx, cy, r, r, 0, 360) + ' Z'


def lines(points, close=True):
    body = move(*points[0]) + ' ' + ' '.join('L%s %s' % (f(x), f(y)) for x, y in points[1:])
    return body + (' Z' if close else '')


def rounded_poly(points, r):
    """A polygon with its corners filleted by quarter-ish curves of radius r."""
    out = []
    n = len(points)
    for i in range(n):
        prev, here, nxt = points[i - 1], points[i], points[(i + 1) % n]
        ax, ay = prev[0] - here[0], prev[1] - here[1]
        bx, by = nxt[0] - here[0], nxt[1] - here[1]
        la, lb = math.hypot(ax, ay), math.hypot(bx, by)
        ax, ay = ax / la, ay / la
        bx, by = bx / lb, by / lb
        start = (here[0] + ax * r, here[1] + ay * r)
        end = (here[0] + bx * r, here[1] + by * r)
        out.append((start, here, end))
    data = move(*out[0][0])
    for start, corner, end in out:
        # a quadratic through the corner: smooth, and it keeps the point's own angle
        data += ' Q%s %s %s %s' % (f(corner[0]), f(corner[1]), f(end[0]), f(end[1]))
    return data + ' Z'


def rounded_rect(x0, y0, x1, y1, r):
    data = move(x0 + r, y0)
    data += ' L%s %s' % (f(x1 - r), f(y0))
    data += ' ' + arc(x1 - r, y0 + r, r, r, 90, 0)
    data += ' L%s %s' % (f(x1), f(y1 - r))
    data += ' ' + arc(x1 - r, y1 - r, r, r, 0, -90)
    data += ' L%s %s' % (f(x0 + r), f(y1))
    data += ' ' + arc(x0 + r, y1 - r, r, r, 270, 180)
    data += ' L%s %s' % (f(x0), f(y0 + r))
    data += ' ' + arc(x0 + r, y0 + r, r, r, 180, 90)
    return data + ' Z'


def glyph_run(text, size, baseline):
    """A filled run of Inter Bold, centred on x=12: the letter A and the digits 123."""
    scale = size / UPEM
    advances = [HMTX[CMAP[ord(c)]][0] for c in text]
    x = 12.0 - sum(advances) * scale / 2.0
    pen = SVGPathPen(GLYPHS, ntos=f)
    for ch, adv in zip(text, advances):
        t = Transform().translate(x, baseline).scale(scale, -scale)
        GLYPHS[CMAP[ord(ch)]].draw(TransformPen(pen, t))
        x += adv * scale
    return pen.getCommands()


def arc_through(cx, cy, r, start, end, through):
    """The arc from `start` to `end` that passes through `through`, in degrees."""
    sweep = (end - start) % 360
    if ((through - start) % 360) <= sweep:
        return arc_path(cx, cy, r, r, start, start + sweep)
    back = (start - end) % 360
    return arc_path(cx, cy, r, r, start, start - back)


# ---------- the icons

def gear():
    """A cog: eight teeth on a stroked body, so the hole reads as a hole."""
    teeth, outer, root = 8, 10.2, 8.0
    step = 360.0 / teeth
    data = ''
    first = True
    for i in range(teeth):
        centre = 90 + i * step
        root_start = (12 + root * math.cos(math.radians(centre - 24)),
                      12 - root * math.sin(math.radians(centre - 24)))
        if first:
            data = move(*root_start)
            first = False
        else:
            data += ' L%s %s' % (f(root_start[0]), f(root_start[1]))
        data += ' ' + arc(12, 12, root, root, centre - 24, centre - 12)
        tip_start = (12 + outer * math.cos(math.radians(centre - 11)),
                     12 - outer * math.sin(math.radians(centre - 11)))
        data += ' L%s %s' % (f(tip_start[0]), f(tip_start[1]))
        data += ' ' + arc(12, 12, outer, outer, centre - 11, centre + 11)
        tip_end = (12 + root * math.cos(math.radians(centre + 11)),
                   12 - root * math.sin(math.radians(centre + 11)))
        data += ' L%s %s' % (f(tip_end[0]), f(tip_end[1]))
        data += ' ' + arc(12, 12, root, root, centre + 12, centre + 24)
    return data + ' Z'


def crescent():
    """The moon: the outer disc minus the inner one, built from the circles' crossing points."""
    r_out, r_in = 8.8, 6.6
    cx_out, cy_out, cx_in, cy_in = 12.0, 12.0, 14.5, 10.9
    dx, dy = cx_in - cx_out, cy_in - cy_out
    d = math.hypot(dx, dy)
    a = (r_out ** 2 - r_in ** 2 + d ** 2) / (2 * d)
    h = math.sqrt(max(r_out ** 2 - a ** 2, 0.0))
    mx, my = cx_out + a * dx / d, cy_out + a * dy / d
    p1 = (mx + h * dy / d, my - h * dx / d)
    p2 = (mx - h * dy / d, my + h * dx / d)
    t1 = math.degrees(math.atan2(-(p1[1] - cy_out), p1[0] - cx_out))
    t2 = math.degrees(math.atan2(-(p2[1] - cy_out), p2[0] - cx_out))
    u1 = math.degrees(math.atan2(-(p1[1] - cy_in), p1[0] - cx_in))
    u2 = math.degrees(math.atan2(-(p2[1] - cy_in), p2[0] - cx_in))
    t_away = math.degrees(math.atan2(dy, dx)) + 180
    u_away = math.degrees(math.atan2(cy_out - cy_in, cx_out - cx_in))
    outer = arc_through(cx_out, cy_out, r_out, t1, t2, t_away)
    inner = arc_through(cx_in, cy_in, r_in, u2, u1, u_away)
    # the inner arc continues from the outer one's end point, so drop its own move
    return outer + ' ' + inner[inner.index('C'):] + ' Z'


def pin():
    """A map pin: a round head drawn as a semicircle over two curves that meet at the point."""
    return ('M12 21.3 C14.6 18.4 19.3 14.3 19.3 10.2 '
            + arc(12, 10.2, 7.3, 7.3, 0, 180)
            + ' C4.7 14.3 9.4 18.4 12 21.3 Z')


def bell():
    """A bell: a dome that flares into a bar, and a clapper hanging under it."""
    return ('M6.6 17.0 H17.4 '
            'C16.1 16.2 16.5 14.8 16.5 13.0 '
            'C16.5 10.2 14.5 7.6 12 7.6 '
            'C9.5 7.6 7.5 10.2 7.5 13.0 '
            'C7.5 14.8 7.9 16.2 6.3 17.0 Z')


def magnifier():
    return circle(10.4, 10.4, 6.4) + ' ' + move(15.1, 15.1) + ' L20.4 20.4'


ICONS = {
    # ---- settings rows, drawn at 20dp
    'ic_set_gear': [('stroke', STROKE, gear()), ('stroke', STROKE, circle(12, 12, 3.5))],

    'ic_set_theme': [
        ('fill', 0, move(12, 3.6) + ' ' + arc(12, 12, 8.4, 8.4, 90, -90) + ' Z'),
        ('stroke', STROKE, circle(12, 12, 8.4)),
    ],

    'ic_set_font': [('fill', 0, glyph_run('A', 13.4, 17.4))],
    'ic_set_numbers': [('fill', 0, glyph_run('123', 10.2, 15.8))],

    'ic_set_weight': [
        ('stroke', 1.2, 'M5.9 7.4 H18.1'),
        ('stroke', 2.0, 'M5.9 12 H18.1'),
        ('stroke', 2.8, 'M5.9 16.6 H18.1'),
    ],

    'ic_set_calendar': [
        ('stroke', STROKE, rounded_rect(3.9, 6.3, 20.1, 20.3, 2.4)),
        ('stroke', STROKE, 'M8.3 3.3 V7.5'),
        ('stroke', STROKE, 'M15.7 3.3 V7.5'),
        ('stroke', STROKE, 'M4.4 11.5 H19.6'),
    ],

    'ic_set_language': [
        ('stroke', STROKE, circle(12, 12, 8.4)),
        ('stroke', STROKE, arc_path(12, 12, 4.2, 8.4, 90, -270)),
        ('stroke', STROKE, 'M3.7 12 H20.3'),
    ],

    'ic_set_pin': [
        ('stroke', STROKE, pin()),
        ('stroke', STROKE, circle(12, 10.1, 2.5)),
    ],

    'ic_set_data': [
        ('stroke', STROKE, 'M6.7 4.5 V15.3 H18'),
        ('stroke', STROKE, 'M14.3 11.7 L18.2 15.3 L14.3 18.9'),
    ],

    'ic_set_info': [
        ('stroke', STROKE, circle(12, 12, 8.4)),
        ('stroke', 1.8, 'M12 11.3 V16.5'),
        ('fill', 0, circle(12, 8, 1.1)),
    ],

    'ic_set_crescent': [('fill', 0, crescent())],

    'ic_set_warning': [
        ('stroke', STROKE, rounded_poly([(12, 3.6), (21.2, 20.0), (2.8, 20.0)], 1.6)),
        ('stroke', 1.8, 'M12 9.6 V14.3'),
        ('fill', 0, circle(12, 17.3, 1.0)),
    ],

    'ic_set_bell': [
        ('stroke', STROKE, bell()),
        ('stroke', STROKE, arc_path(12, 17.6, 1.7, 1.7, 180, 360)),
    ],

    # ---- the rest of the app, on the same grid with the same treatment
    'ic_check': [('stroke', SMALL, 'M6.3 12.6 L10.1 16.4 L17.7 8.3')],
    'ic_x': [('stroke', SMALL, 'M7.3 7.3 L16.7 16.7 M16.7 7.3 L7.3 16.7')],
    'ic_share': [('stroke', SMALL, 'M8.7 10.3 H6.3 V19.7 H17.7 V10.3 H15.3 '
                                  'M12 15.4 V4.4 M8.7 7.8 L12 4.4 L15.3 7.8')],
    'ic_search': [('stroke', 2.0, magnifier())],
}

HEAD = ('<?xml version="1.0" encoding="utf-8"?>\n'
        '<!-- Drawn by hold-share/tests/redraw_icons.py: one 24dp grid, one colour, round caps and\n'
        '     joins, curves as Beziers rather than traced pixels or sampled points. -->\n'
        '<vector xmlns:android="http://schemas.android.com/apk/res/android"\n'
        '    android:width="24dp" android:height="24dp"\n'
        '    android:viewportWidth="24" android:viewportHeight="24">\n')

for name, parts in ICONS.items():
    body = ''
    for kind, width, data in parts:
        if kind == 'fill':
            body += ('    <path android:fillColor="%s" android:pathData="%s" />\n' % (COLOUR, data))
        else:
            body += ('    <path android:strokeColor="%s" android:strokeWidth="%s"\n'
                     '        android:strokeLineCap="round" android:strokeLineJoin="round"\n'
                     '        android:fillColor="@android:color/transparent"\n'
                     '        android:pathData="%s" />\n' % (COLOUR, width, data))
    open(OUT + name + '.xml', 'w', encoding='utf-8').write(HEAD + body + '</vector>\n')

print('drew %d icons on one grid' % len(ICONS))
