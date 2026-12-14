package com.aly.hijricalendar;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.view.View;

/**
 * The share card on screen and in the bitmap that leaves the phone.
 *
 * The layout comes from {@link ShareCard}, the same code the preview on a plain JVM runs, and this
 * class only turns it into pixels: text, rectangles and the app's own crescent mask. Nothing here
 * decides where anything goes, so what he sees in the sheet is what the file contains.
 */
public class ShareCardView extends View implements ShareCard.Painter {

    private ShareCard.Layout layout;
    private final Drawable mask;
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint.FontMetrics metrics = new Paint.FontMetrics();

    public ShareCardView(Context context) {
        super(context);
        // a vector, not a bitmap: the crescent is drawn up to nearly half the card's width, which on
        // a high-density screen is far larger than any raster that would be worth carrying
        mask = context.getDrawable(R.drawable.card_crescent);
        fillPaint.setStyle(Paint.Style.FILL);
    }

    public void setLayout(ShareCard.Layout value) {
        layout = value;
        requestLayout();
        invalidate();
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        int width = MeasureSpec.getSize(widthSpec);
        int height = MeasureSpec.getSize(heightSpec);
        if (layout != null && width > 0) {
            height = Math.round(width * (layout.height / (float) layout.width));
        }
        setMeasuredDimension(width, height);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (layout == null || layout.width <= 0) return;
        float scale = getWidth() / (float) layout.width;
        this.canvas = canvas;
        canvas.save();
        canvas.scale(scale, scale);
        ShareCard.draw(this, layout);
        canvas.restore();
    }

    /** Draws the card into a bitmap of its own size, ready to be written out as a PNG. */
    public Bitmap toBitmap() {
        if (layout == null) return null;
        Bitmap bitmap = Bitmap.createBitmap(layout.width, layout.height, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        this.canvas = canvas;
        canvas.drawColor(layout.background);
        ShareCard.draw(this, layout);
        return bitmap;
    }

    // ---------- the painter

    private Paint font(float sizePx, boolean bold) {
        return font(sizePx, bold, null);
    }

    /** The paint for one line: the face is picked from the text, so a Latin line keeps Latin. */
    private Paint font(float sizePx, boolean bold, String text) {
        textPaint.setTypeface(Fonts.ofText(getContext(), text, bold, Settings.weight(getContext()),
                Settings.style(getContext())));
        textPaint.setTextSize(sizePx);
        textPaint.setAntiAlias(true);
        return textPaint;
    }

    public float measure(String text, float sizePx, boolean bold) {
        if (text == null || text.length() == 0) return 0f;
        return font(sizePx, bold, text).measureText(text);
    }

    public float capHeight(float sizePx, boolean bold) {
        font(sizePx, bold).getFontMetrics(metrics);
        return -metrics.ascent * 0.72f;
    }

    public void text(String value, float x, float baseline, float sizePx, boolean bold, int colour, int align) {
        if (value == null || value.length() == 0) return;
        Paint paint = font(sizePx, bold, value);
        paint.setColor(colour);
        paint.setTextAlign(align == ShareCard.CENTER ? Paint.Align.CENTER
                : (align == ShareCard.RIGHT ? Paint.Align.RIGHT : Paint.Align.LEFT));
        canvas.drawText(value, x, baseline, paint);
    }

    public void rect(float left, float top, float right, float bottom, int colour) {
        fillPaint.setColor(colour);
        canvas.drawRect(left, top, right, bottom, fillPaint);
    }

    public void crescent(float centreX, float centreY, float width, int colour) {
        if (width <= 0 || canvas == null) return;
        if (mask != null) {
            float height = width * (mask.getIntrinsicHeight() / (float) mask.getIntrinsicWidth());
            mask.setBounds(Math.round(centreX - width / 2f), Math.round(centreY - height / 2f),
                    Math.round(centreX + width / 2f), Math.round(centreY + height / 2f));
            mask.setTint(colour);
            mask.draw(canvas);
            return;
        }
        // The shape is drawn as geometry when the mask cannot be decoded, so a missing asset can
        // never leave the card without the crescent he asked for.
        Path outer = new Path();
        outer.addCircle(centreX, centreY, width / 2f, Path.Direction.CW);
        Path inner = new Path();
        inner.addCircle(centreX + width * 0.24f, centreY - width * 0.10f, width / 2f * 0.86f, Path.Direction.CW);
        outer.op(inner, Path.Op.DIFFERENCE);
        fillPaint.setColor(colour);
        canvas.drawPath(outer, fillPaint);
    }

    /** The canvas the painter is drawing on: set for the screen and for the exported bitmap. */
    private Canvas canvas;
}
