package com.aly.hijricalendar;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;

/**
 * The downward mark that says "this opens a list", drawn in the app's own ink.
 *
 * The spinner a form gets from the platform carries the theme's arrow, which is a grey that
 * belongs to no part of this app. Drawing it here means every list in the app points the same
 * way and in the same colour, whatever the theme is.
 */
final class Chevron extends Drawable {

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final float stroke;

    Chevron(int color, float strokePx) {
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeJoin(Paint.Join.ROUND);
        paint.setColor(color);
        paint.setStrokeWidth(strokePx);
        stroke = strokePx;
    }

    @Override
    public void draw(Canvas canvas) {
        Rect bounds = getBounds();
        if (bounds.width() <= 0 || bounds.height() <= 0) return;
        float inset = Math.max(stroke, bounds.width() * 0.22f);
        float left = bounds.left + inset;
        float right = bounds.right - inset;
        float top = bounds.top + bounds.height() * 0.34f;
        float bottom = bounds.top + bounds.height() * 0.68f;
        path.reset();
        path.moveTo(left, top);
        path.lineTo((left + right) / 2f, bottom);
        path.lineTo(right, top);
        canvas.drawPath(path, paint);
    }

    @Override
    public void setAlpha(int alpha) {
        paint.setAlpha(alpha);
    }

    @Override
    public void setColorFilter(ColorFilter filter) {
        paint.setColorFilter(filter);
    }

    @Override
    public int getOpacity() {
        return PixelFormat.TRANSLUCENT;
    }
}
