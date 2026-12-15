package com.aly.hijricalendar;

import android.app.Activity;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * The about screen: the app's name, its version as the package reports it, and who made it.
 * Same palette and the same section shape as the settings screen it is opened from.
 */
public class AboutActivity extends Activity {

    private int BG, CARD, INK, INK2, INK3, TEAL, TEAL_WASH, BLUE;
    private boolean ar;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        Numerals.setArabicIndic(Settings.arabicIndic(this));
        try {
            build();
        } catch (Throwable error) {
            TextView message = new TextView(this);
            message.setText("حصلت مشكلة في فتح الشاشة. جرّب تفتحها تاني.");
            message.setPadding(dp(24), dp(40), dp(24), dp(24));
            setContentView(message);
        }
    }

    private void palette() {
        if (WidgetTheme.isPure(this)) {
            BG = Skin.BG; CARD = Skin.CARD; INK = Skin.INK; INK2 = Skin.INK2; INK3 = Skin.INK3;
            TEAL = Skin.TEAL; TEAL_WASH = Skin.TEAL_WASH;
            BLUE = Palette.NAME_BLUE_DARK;
        } else if (WidgetTheme.isDark(this)) {
            BG = 0xFF14100F; CARD = 0xFF1E1918; INK = 0xFFFCFAF9; INK2 = Palette.TEXT_DARK; INK3 = 0xFFB0A7A3;
            TEAL = 0xFF7FC0AE; TEAL_WASH = 0xFF22302C;
            BLUE = Palette.NAME_BLUE_DARK;
        } else {
            BG = 0xFFF7F4F2; CARD = 0xFFFFFFFF; INK = 0xFF17120F; INK2 = Palette.TEXT_LIGHT; INK3 = 0xFF635C59;
            TEAL = 0xFF2F7D6C; TEAL_WASH = 0xFFEAF2EF;
            BLUE = Palette.NAME_BLUE_LIGHT;
        }
    }

    private void build() {
        palette();
        ar = Settings.isArabic(this);

        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setBackgroundColor(BG);
        page.setLayoutDirection(ar ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);
        page.setPadding(dp(16), dp(20), dp(16), dp(28));

        page.addView(header());
        page.addView(appCard());
        page.addView(factsCard());
        page.addView(diagnosticsCard());

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(BG);
        scroll.addView(page, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        setContentView(scroll);
    }

    private View header() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, 0, 0, dp(16));

        ImageView icon = new ImageView(this);
        icon.setImageResource(R.drawable.ic_set_info);
        icon.setColorFilter(TEAL);
        row.addView(icon, new LinearLayout.LayoutParams(dp(26), dp(26)));

        TextView title = text(t("عن التطبيق", "About"), 22, INK, true);
        title.setPadding(dp(10), 0, 0, 0);
        row.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView back = text(t("تم", "Done"), 13, TEAL, true);
        back.setPadding(dp(12), dp(8), dp(12), dp(8));
        back.setBackground(round(TEAL_WASH, 10, 0, 0));
        back.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { finish(); }
        });
        row.addView(back);
        return row;
    }

    /**
     * The app's fixed icon, drawn here rather than asked for: the white date tile with the weekday
     * word and the day number, the same picture in every version.
     *
     * Not getApplicationIcon(): that hands back the adaptive icon already masked with the phone's
     * own default shape, which on his phone is a circle, while his launcher draws the same icon as
     * a rounded square. The two layers are drawn into a bitmap here instead, cropped the way a
     * launcher crops them - the central 72dp of the 108dp canvas - and the card puts its own frame
     * round them, so the two places agree.
     */
    private android.graphics.drawable.Drawable launcherIcon() {
        try {
            // Everything here is in pixels, and Drawable.setBounds takes pixels too. Scaling the
            // canvas and then handing the layers 108 as if it were a pixel size is what drew the
            // artwork at its own 108dp size inside a 72dp tile: 1.5x too large, with the top of
            // the word outside the tile. Composite at the canvas's real pixel size, then crop.
            int tile = Math.round(dp(72) * 2);          // the tile, twice the card's size
            int canvasPx = Math.round(tile * 108f / 72f);   // the adaptive icon's own canvas
            int offset = Math.round((canvasPx - tile) / 2f); // the 18dp a launcher crops away
            android.graphics.Bitmap bitmap = android.graphics.Bitmap.createBitmap(
                    tile, tile, android.graphics.Bitmap.Config.ARGB_8888);
            android.graphics.Canvas canvas = new android.graphics.Canvas(bitmap);
            canvas.drawColor(0xFFFFFFFF);              // @drawable/ic_cal_bg, the white tile
            canvas.translate(-offset, -offset);
            // The two glyph layers drawn one by one rather than through the layer-list: a vector
            // scales to the bounds it is given, with no gravity and no intrinsic size in the way,
            // so the size on the canvas is exactly the size asked for.
            android.graphics.drawable.Drawable word = getResources().getDrawable(R.drawable.ic_vword_sat);
            android.graphics.drawable.Drawable number = getResources().getDrawable(R.drawable.ic_vnum_01);
            word.setBounds(0, 0, canvasPx, canvasPx);
            number.setBounds(0, 0, canvasPx, canvasPx);
            word.draw(canvas);
            number.draw(canvas);
            return new android.graphics.drawable.BitmapDrawable(getResources(), bitmap);
        } catch (Throwable ignored) {
            // fall through to the package's own icon, and then to the mark in our resources
        }
        try {
            android.graphics.drawable.Drawable icon =
                    getPackageManager().getApplicationIcon(getPackageName());
            if (icon != null) return icon;
        } catch (Throwable ignored) {
            // fall through
        }
        return getResources().getDrawable(R.drawable.ic_logo);
    }

    /**
     * The corner of the card's icon, as a share of its width: the rounded square a launcher draws
     * an adaptive icon in, 16.2 of 72. The date cards' own 22 of 48 is far rounder than this -
     * almost a circle - which is the shape he asked to be rid of.
     */
    private static final float ICON_CORNER = 22.5f / 100f;

    /** The name, the version and the developer, centred under the launcher icon. */
    private View appCard() {
        LinearLayout card = card();
        card.setGravity(Gravity.CENTER_HORIZONTAL);

        ImageView mark = new ImageView(this);
        // The icon on his home screen, not a copy of it: the app's real launcher icon is drawn
        // from the package, which on this app is one of the 217 date cards, with every layer the
        // adaptive icon carries. A mark of our own is what made this card show a picture that was
        // not the app's icon at all.
        mark.setImageDrawable(launcherIcon());
        // The launcher's frame, drawn here: a rounded square. Clipping the bitmap keeps the shape
        // the same on every phone, whatever shape that phone masks its own icons with.
        mark.setClipToOutline(true);
        mark.setOutlineProvider(new android.view.ViewOutlineProvider() {
            public void getOutline(android.view.View view, android.graphics.Outline outline) {
                float r = view.getWidth() * ICON_CORNER;
                outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), r);
            }
        });
        LinearLayout.LayoutParams markParams = new LinearLayout.LayoutParams(dp(72), dp(72));
        markParams.setMargins(0, dp(4), 0, dp(10));
        card.addView(mark, markParams);

        TextView name = text("SH-Calendar", 20, INK, true);
        name.setGravity(Gravity.CENTER);
        card.addView(name);

        TextView sub = text(t("تقويم أم القرى", "Umm al-Qura calendar"), 12, INK2, false);
        sub.setGravity(Gravity.CENTER);
        sub.setPadding(0, dp(2), 0, dp(12));
        card.addView(sub);

        // Both numbers come from the package, never from a typed string: the name is what he
        // reads and the code is what actually tells two builds apart on the phone.
        String code = Numerals.apply(versionCode());
        String shown = Numerals.apply(versionName());
        TextView version = text(t("الإصدار ", "Version ") + shown
                + (code.length() > 0 ? " (" + code + ")" : ""), 13, INK, false);
        version.setGravity(Gravity.CENTER);
        version.setPadding(dp(12), dp(6), dp(12), dp(6));
        version.setBackground(round(TEAL_WASH, 10, 0, 0));
        card.addView(version);

        // Only the name carries the app's own blue: the words around it are ordinary text, and the
        // blue was chosen against both cards rather than picked by eye. One line, one view, two
        // colours, so the line still centres and wraps as a single sentence in either language.
        String prefix = t("مطور بواسطة ", "Developed by ");
        String who = "Aly Shoughi";
        android.text.SpannableString byLine = new android.text.SpannableString(prefix + who);
        byLine.setSpan(new android.text.style.ForegroundColorSpan(INK2), 0, prefix.length(),
                android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        byLine.setSpan(new android.text.style.ForegroundColorSpan(BLUE), prefix.length(), byLine.length(),
                android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        TextView by = text(byLine, 14, INK2, false);
        by.setGravity(Gravity.CENTER);
        by.setPadding(0, dp(14), 0, dp(2));
        card.addView(by);
        return card;
    }

    private View factsCard() {
        LinearLayout card = card();
        card.addView(line(t("التقويم", "Calendar"), t("أم القرى، من " + Numerals.apply("1400") + " إلى " + Numerals.apply("1500") + " هـ",
                "Umm al-Qura, 1400 to 1500 AH")));
        card.addView(line(t("البيانات", "Data"), t("كل الحساب على التليفون، من غير إنترنت",
                "Everything is calculated on the phone, no internet")));
        card.addView(line(t("مناسباتك", "Your occasions"), t("محفوظة في تقويم مناسباتي في حسابك",
                "Kept in the My occasions calendar in your account")));
        return card;
    }

    /** The way into the last errors, so a broken screen can be described instead of guessed at. */
    private View diagnosticsCard() {
        LinearLayout card = card();
        int count = Diag.all(this).size();
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(2), 0, dp(2));

        ImageView icon = new ImageView(this);
        icon.setImageResource(R.drawable.ic_set_warning);
        icon.setColorFilter(TEAL);
        row.addView(icon, new LinearLayout.LayoutParams(dp(20), dp(20)));

        LinearLayout names = new LinearLayout(this);
        names.setOrientation(LinearLayout.VERTICAL);
        names.setPadding(dp(10), 0, dp(10), 0);
        names.addView(text(t("آخر الأخطاء", "Recent errors"), 14, INK, false));
        names.addView(text(count == 0
                        ? t("مفيش أخطاء محفوظة", "No errors stored")
                        : t("محفوظ " + Numerals.apply(count) + " خطأ", count + " stored"),
                11, INK3, false));
        row.addView(names, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView open = text(t("اعرض", "Open"), 12, TEAL, true);
        open.setPadding(dp(10), dp(6), dp(10), dp(6));
        open.setBackground(round(TEAL_WASH, 9, 0, 0));
        row.addView(open);
        row.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                startActivity(new android.content.Intent(AboutActivity.this, DiagnosticsActivity.class));
            }
        });
        card.addView(row);
        return card;
    }

    private View line(String label, String value) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(6), 0, dp(6));
        row.addView(text(label, 12, INK3, false),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(text(value, 12, INK2, false));
        return row;
    }

    /** The version the package reports, so it can never drift from the build. */
    private String versionName() {
        try {
            return getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (Throwable error) {
            return "";
        }
    }

    /** The version code the package reports, which is what tells two installs apart. */
    private String versionCode() {
        try {
            return String.valueOf(getPackageManager().getPackageInfo(getPackageName(), 0).versionCode);
        } catch (Throwable error) {
            return "";
        }
    }

    private LinearLayout card() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(round(CARD, 18, 0, 0));
        box.setPadding(dp(16), dp(14), dp(16), dp(14));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.setMargins(0, 0, 0, dp(12));
        box.setLayoutParams(params);
        return box;
    }

    private TextView text(String value, int sizeSp, int color, boolean bold) {
        return text((CharSequence) value, sizeSp, color, bold);
    }

    private TextView text(CharSequence value, int sizeSp, int color, boolean bold) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp);
        view.setTextColor(color);
        int weight = Settings.weight(this);
        int style = Settings.style(this);
        view.setTypeface(Fonts.ofText(this, value == null ? null : value.toString(), bold, weight, style));
        return view;
    }

    private GradientDrawable round(int color, int radiusDp, int strokeColor, int strokeDp) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setShape(GradientDrawable.RECTANGLE);
        drawable.setColor(color);
        drawable.setCornerRadius(dp(radiusDp));
        if (strokeDp > 0) drawable.setStroke(dp(strokeDp), strokeColor);
        return drawable;
    }

    private int dp(int value) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value,
                getResources().getDisplayMetrics()));
    }

    private String t(String arabic, String english) {
        return Settings.isArabic(this) ? arabic : english;
    }

    @Override
    protected void onStart() {
        super.onStart();
        IconSwitcher.screenStarted();
    }

    @Override
    protected void onStop() {
        super.onStop();
        IconSwitcher.screenStopped(this);
    }
}
