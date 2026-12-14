"""Traces the app's small single-colour raster icons into vector drawables.

The settings row icons and the share card's crescent were 96px and 384px bitmaps; drawn at 20dp,
26dp and up to 0.44 of a share card's width they were being scaled by the screen's density. This
takes each one's alpha channel, finds the 0.5 iso-contour with marching squares, simplifies it, and
writes the same shape as a vector drawable, so the artwork is unchanged and no longer has a size.

Run from the project root:  python3 hold-share/tests/trace_icons.py
"""
import math
import os

import numpy as np
from PIL import Image, ImageFilter

SRC = 'res/drawable-nodpi'
OUT = 'res/drawable'
ICONS = ['ic_set_calendar', 'ic_set_crescent', 'ic_set_data', 'ic_set_font', 'ic_set_gear',
         'ic_set_info', 'ic_set_language', 'ic_set_numbers', 'ic_set_pin', 'ic_set_theme',
         'ic_set_weight']
DP = {'card_crescent': (192, 208)}   # its own aspect ratio, in dp


def contours(alpha):
    """Every closed iso-contour of the alpha field at 0.5, as lists of (x, y)."""
    h, w = alpha.shape
    segs = {}
    def add(p, q):
        segs.setdefault(p, []).append(q)

    def on_edge(x0, y0, a, x1, y1, b):
        t = 0.5 if b == a else (0.5 - a) / (b - a)
        return (round(x0 + (x1 - x0) * t, 4), round(y0 + (y1 - y0) * t, 4))

    for y in range(h - 1):
        for x in range(w - 1):
            a = alpha[y, x]
            b = alpha[y, x + 1]
            c = alpha[y + 1, x + 1]
            d = alpha[y + 1, x]
            case = (a > 0.5) * 1 + (b > 0.5) * 2 + (c > 0.5) * 4 + (d > 0.5) * 8
            if case in (0, 15):
                continue
            top = on_edge(x, y, a, x + 1, y, b)
            right = on_edge(x + 1, y, b, x + 1, y + 1, c)
            bottom = on_edge(x, y + 1, d, x + 1, y + 1, c)
            left = on_edge(x, y, a, x, y + 1, d)
            table = {
                1: [(left, top)], 2: [(top, right)], 3: [(left, right)],
                4: [(right, bottom)], 5: [(left, bottom), (top, right)],
                6: [(top, bottom)], 7: [(left, bottom)], 8: [(bottom, left)],
                9: [(bottom, top)], 10: [(top, left), (bottom, right)],
                11: [(bottom, right)], 12: [(right, left)], 13: [(right, top)],
                14: [(top, left)],
            }
            for p, q in table[case]:
                add(p, q)

    loops = []
    while segs:
        start = next(iter(segs))
        loop = [start]
        cur = start
        while True:
            nxt = segs.get(cur)
            if not nxt:
                break
            q = nxt.pop()
            if not nxt:
                del segs[cur]
            loop.append(q)
            cur = q
            if cur == start:
                break
        if len(loop) > 3:
            loops.append(loop)
    return loops


def simplify(points, eps):
    if len(points) < 4:
        return points
    def dp(pts):
        if len(pts) < 3:
            return pts
        x0, y0 = pts[0]
        x1, y1 = pts[-1]
        dx, dy = x1 - x0, y1 - y0
        norm = math.hypot(dx, dy) or 1e-9
        best, index = -1.0, 0
        for i in range(1, len(pts) - 1):
            px, py = pts[i]
            dist = abs(dy * (px - x0) - dx * (py - y0)) / norm
            if dist > best:
                best, index = dist, i
        if best > eps:
            left = dp(pts[:index + 1])
            right = dp(pts[index:])
            return left[:-1] + right
        return [pts[0], pts[-1]]
    closed = points[:-1] if points[0] == points[-1] else points
    half = len(closed) // 2
    out = dp(closed[:half + 1])[:-1] + dp(closed[half:] + [closed[0]])
    return out


def inside(poly, pt):
    x, y = pt
    hit = False
    j = len(poly) - 1
    for i in range(len(poly)):
        xi, yi = poly[i]
        xj, yj = poly[j]
        if (yi > y) != (yj > y):
            xc = (xj - xi) * (y - yi) / (yj - yi) + xi
            if x < xc:
                hit = not hit
        j = i
    return hit


def signed_area(poly):
    a = 0.0
    j = len(poly) - 1
    for i in range(len(poly)):
        a += (poly[j][0] * poly[i][1] - poly[i][0] * poly[j][1])
        j = i
    return a / 2.0


def path_data(loops):
    out = []
    for i, loop in enumerate(loops):
        depth = sum(1 for j, other in enumerate(loops) if j != i and inside(other, loop[0]))
        pts = list(loop)
        if depth % 2 == 1:
            pts = pts[::-1]          # holes wind the other way, so non-zero fill is correct
        if signed_area(pts) < 0 and depth % 2 == 0:
            pts = pts[::-1]
        if signed_area(pts) > 0 and depth % 2 == 1:
            pts = pts[::-1]
        out.append('M' + ' L'.join('%.2f %.2f' % (x, y) for x, y in pts) + ' Z')
    return ' '.join(out)


def colour_of(img):
    px = img.convert('RGBA')
    arr = np.array(px)
    solid = arr[arr[:, :, 3] > 250]
    r, g, b = np.median(solid[:, :3], axis=0).astype(int)
    return '#FF%02X%02X%02X' % (r, g, b)


def write(name, path, color, width_dp, height_dp, vw, vh):
    xml = ('<?xml version="1.0" encoding="utf-8"?>\n'
           '<!-- Traced from the original artwork by hold-share/tests/trace_icons.py; a vector, so\n'
           '     it is the same shape at any density. -->\n'
           '<vector xmlns:android="http://schemas.android.com/apk/res/android"\n'
           '    android:width="%sdp" android:height="%sdp"\n'
           '    android:viewportWidth="%s" android:viewportHeight="%s">\n'
           '    <path android:fillColor="%s" android:pathData="%s" />\n'
           '</vector>\n' % (width_dp, height_dp, vw, vh, color, path))
    open(os.path.join(OUT, name + '.xml'), 'w', encoding='utf-8').write(xml)


for icon in ICONS:
    img = Image.open(os.path.join(SRC, icon + '.png')).convert('RGBA')
    # the source art is small; a light blur before tracing takes the pixel staircase out of the
    # outline, so the vector is a curve rather than a staircase scaled up
    smooth = img.getchannel('A').filter(ImageFilter.GaussianBlur(1.0))
    alpha = np.array(smooth).astype(float) / 255.0
    loops = [simplify(l, 0.30) for l in contours(alpha)]
    loops = [l for l in loops if len(l) > 3 and abs(signed_area(l)) > 0.6]
    write(icon, path_data(loops), colour_of(img), 24, 24, img.width, img.height)
    print('%-20s %d contours, %d points' % (icon, len(loops), sum(len(l) for l in loops)))

img = Image.open(os.path.join(SRC, 'card_crescent.png')).convert('RGBA')
alpha = np.array(img.getchannel('A').filter(ImageFilter.GaussianBlur(1.2))).astype(float) / 255.0
loops = [simplify(l, 0.30) for l in contours(alpha)]
loops = [l for l in loops if len(l) > 3 and abs(signed_area(l)) > 0.6]
w_dp, h_dp = DP['card_crescent']
write('card_crescent', path_data(loops), colour_of(img), w_dp, h_dp, img.width, img.height)
print('card_crescent %d contours' % len(loops))
