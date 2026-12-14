"""Traces the app's own logo mark into a vector drawable.

The About screen drew it from a 192px bitmap at 64dp, which is 256px on a 4x phone, so the mark
was being stretched. This takes the same artwork apart into its two flat colours - the deep green
tile and the white mark - and writes it as a vector, so it is the same shape at any size.

Run from the project root:  python3 hold-share/tests/trace_logo.py
"""
import math

import numpy as np
from PIL import Image, ImageFilter

SRC = 'res/mipmap-xxxhdpi/ic_launcher.png'
OUT = 'res/drawable/ic_logo.xml'
DP = 48   # the tile's own size in dp, one to one with the 192px artwork at 4x


def contours(alpha):
    h, w = alpha.shape
    segs = {}

    def add(p, q):
        segs.setdefault(p, []).append(q)

    def on_edge(x0, y0, a, x1, y1, b):
        t = 0.5 if b == a else (0.5 - a) / (b - a)
        return (round(x0 + (x1 - x0) * t, 4), round(y0 + (y1 - y0) * t, 4))

    table = {
        1: [(3, 0)], 2: [(0, 1)], 3: [(3, 1)], 4: [(1, 2)], 5: [(3, 2), (0, 1)],
        6: [(0, 2)], 7: [(3, 2)], 8: [(2, 3)], 9: [(2, 0)], 10: [(0, 3), (2, 1)],
        11: [(2, 1)], 12: [(1, 3)], 13: [(1, 0)], 14: [(0, 3)],
    }
    for y in range(h - 1):
        for x in range(w - 1):
            a = alpha[y, x]
            b = alpha[y, x + 1]
            c = alpha[y + 1, x + 1]
            d = alpha[y + 1, x]
            case = (a > 0.5) * 1 + (b > 0.5) * 2 + (c > 0.5) * 4 + (d > 0.5) * 8
            if case in (0, 15):
                continue
            pts = [on_edge(x, y, a, x + 1, y, b),      # 0 top
                   on_edge(x + 1, y, b, x + 1, y + 1, c),  # 1 right
                   on_edge(x, y + 1, d, x + 1, y + 1, c),  # 2 bottom
                   on_edge(x, y, a, x, y + 1, d)]          # 3 left
            for p, q in table[case]:
                add(pts[p], pts[q])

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
            return dp(pts[:index + 1])[:-1] + dp(pts[index:])
        return [pts[0], pts[-1]]

    closed = points[:-1] if points[0] == points[-1] else points
    half = len(closed) // 2
    return dp(closed[:half + 1])[:-1] + dp(closed[half:] + [closed[0]])


def inside(poly, pt):
    x, y = pt
    hit = False
    j = len(poly) - 1
    for i in range(len(poly)):
        xi, yi = poly[i]
        xj, yj = poly[j]
        if (yi > y) != (yj > y):
            if x < (xj - xi) * (y - yi) / (yj - yi) + xi:
                hit = not hit
        j = i
    return hit


def signed_area(poly):
    a = 0.0
    j = len(poly) - 1
    for i in range(len(poly)):
        a += poly[j][0] * poly[i][1] - poly[i][0] * poly[j][1]
        j = i
    return a / 2.0


def path_data(loops):
    out = []
    for i, loop in enumerate(loops):
        depth = sum(1 for j, other in enumerate(loops) if j != i and inside(other, loop[0]))
        pts = list(loop)
        want_negative = depth % 2 == 0
        if (signed_area(pts) < 0) != want_negative:
            pts = pts[::-1]
        out.append('M' + ' L'.join('%.2f %.2f' % (x, y) for x, y in pts) + ' Z')
    return ' '.join(out)


img = Image.open(SRC).convert('RGB')
arr = np.array(img).astype(float)
lum = arr.mean(axis=2) / 255.0
white = np.where(lum > 0.6, 1.0, 0.0)
smooth = np.array(Image.fromarray((white * 255).astype('uint8'))
                  .filter(ImageFilter.GaussianBlur(1.0))).astype(float) / 255.0
loops = [simplify(l, 0.4) for l in contours(smooth)]
loops = [l for l in loops if len(l) > 3 and abs(signed_area(l)) > 1.0]

dark = arr[lum <= 0.6].reshape(-1, 3)
tile = np.median(dark, axis=0).astype(int)
tile_colour = '#FF%02X%02X%02X' % tuple(tile)

xml = ('<?xml version="1.0" encoding="utf-8"?>\n'
       '<!-- Traced from the original artwork by hold-share/tests/trace_logo.py; a vector, so the\n'
       '     mark is the same shape at any size. -->\n'
       '<vector xmlns:android="http://schemas.android.com/apk/res/android"\n'
       '    android:width="%ddp" android:height="%ddp"\n'
       '    android:viewportWidth="%d" android:viewportHeight="%d">\n'
       '    <path android:fillColor="%s" android:pathData="M0 0 H%d V%d H0 Z" />\n'
       '    <path android:fillColor="#FFFFFFFF" android:pathData="%s" />\n'
       '</vector>\n') % (DP, DP, img.width, img.height, tile_colour,
                        img.width, img.height, path_data(loops))
open(OUT, 'w', encoding='utf-8').write(xml)
print('wrote %s: tile %s, %d mark contours' % (OUT, tile_colour, len(loops)))
