package com.aly.hijricalendar;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.text.DateFormat;
import java.util.Date;
import java.util.List;

/**
 * The last failures, on the phone, for the user to read or copy to whoever is fixing the app.
 * Nothing leaves the phone unless the copy button is tapped.
 */
public class DiagnosticsActivity extends Activity {

    private int BG, CARD, INK, INK2, INK3, TEAL, TEAL_WASH, FIELD, HAIR;
    private boolean ar;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        Numerals.setArabicIndic(Settings.arabicIndic(this));
        try {
            build();
        } catch (Throwable error) {
            Diag.record(this, "opening the diagnostics screen", error);
            TextView message = new TextView(this);
            message.setText("حصلت مشكلة في فتح الشاشة. جرّب تفتحها تاني.");
            message.setPadding(dp(24), dp(40), dp(24), dp(24));
            setContentView(message);
        }
    }

    private void palette() {
        if (WidgetTheme.isPure(this)) {
            BG = Skin.BG; CARD = Skin.CARD; INK = Skin.INK; INK2 = Skin.INK2; INK3 = Skin.INK3;
            TEAL = Skin.TEAL; TEAL_WASH = Skin.TEAL_WASH; FIELD = Skin.FIELD; HAIR = Skin.HAIR;
        } else if (WidgetTheme.isDark(this)) {
            BG = 0xFF14100F; CARD = 0xFF1E1918; INK = 0xFFFCFAF9; INK2 = 0xFFCFC7C3; INK3 = 0xFFB0A7A3;
            TEAL = 0xFF7FC0AE; TEAL_WASH = 0xFF22302C; FIELD = 0xFF261F1D; HAIR = 0xFF2E2826;
        } else {
            BG = 0xFFF7F4F2; CARD = 0xFFFFFFFF; INK = 0xFF17120F; INK2 = 0xFF4A4441; INK3 = 0xFF635C59;
            TEAL = 0xFF2F6F60; TEAL_WASH = 0xFFEAF2EF; FIELD = 0xFFF3F0EE; HAIR = 0xFFE7E3E1;
        }
    }

    private void build() {
        palette();
        ar = Settings.isArabic(this);
        List<Diag.Entry> entries = Diag.all(this);

        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setBackgroundColor(BG);
        page.setLayoutDirection(ar ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);
        page.setPadding(dp(16), dp(20), dp(16), dp(28));

        page.addView(header());
        page.addView(intro());

        if (entries.isEmpty()) {
            LinearLayout card = card();
            card.addView(text(t("مفيش أخطاء محفوظة.", "No errors stored."), 14, INK, false));
            card.addView(note(t("لو حصلت مشكلة هتظهر هنا بآخر تلات أخطاء.",
                    "If something goes wrong, the last three errors appear here.")));
            page.addView(card);
        } else {
            for (Diag.Entry entry : entries) page.addView(entryCard(entry));
        }
        page.addView(actions());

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
        row.setPadding(0, 0, 0, dp(14));

        TextView title = text(t("آخر الأخطاء", "Recent errors"), 22, INK, true);
        row.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView back = text(t("تم", "Done"), 13, TEAL, true);
        back.setPadding(dp(12), dp(8), dp(12), dp(8));
        back.setBackground(round(TEAL_WASH, 10));
        back.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { finish(); }
        });
        row.addView(back);
        return row;
    }

    private View intro() {
        LinearLayout card = card();
        card.addView(text(t("دي آخر الأخطاء اللي حصلت على تليفونك. الكلام ده مش بيتبعت لحد، وهو على تليفونك بس. لو عايز تبعته، اضغط نسخ وابعته.",
                        "These are the last errors from your phone. Nothing here is sent anywhere, it stays on the phone. To send it, tap Copy."),
                13, INK2, false));
        return card;
    }

    private View entryCard(Diag.Entry entry) {
        LinearLayout card = card();
        String when = entry.at > 0 ? DateFormat.getDateTimeInstance().format(new Date(entry.at)) : "";
        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.addView(text(when, 12, INK3, false),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        card.addView(top);
        if (entry.doing != null && entry.doing.trim().length() > 0) {
            card.addView(text(t("وقت ما كان بيعمل: ", "while doing: ") + entry.doing, 12, TEAL, true));
        }
        TextView trace = text(entry.text, 11, INK2, false);
        trace.setTypeface(Typeface.MONOSPACE);
        trace.setTextDirection(View.TEXT_DIRECTION_LTR);
        trace.setPadding(dp(10), dp(8), dp(10), dp(8));
        trace.setBackground(round(FIELD, 10));
        LinearLayout.LayoutParams traceParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        traceParams.topMargin = dp(8);
        card.addView(trace, traceParams);
        return card;
    }

    private View actions() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(0, dp(4), 0, 0);

        TextView copy = text(t("نسخ", "Copy"), 13, TEAL, true);
        copy.setGravity(Gravity.CENTER);
        copy.setPadding(dp(4), dp(11), dp(4), dp(11));
        copy.setBackground(round(TEAL_WASH, 10));
        copy.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                try {
                    ClipboardManager clipboard = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                    if (clipboard != null) {
                        clipboard.setPrimaryClip(ClipData.newPlainText("hijri-errors", Diag.report(DiagnosticsActivity.this, ar)));
                        toast(t("اتنسخ. ابعته لأي حد تثق فيه.", "Copied. Send it to whoever you trust."));
                    }
                } catch (Throwable error) {
                    toast(t("مش قادر أنسخ.", "Could not copy."));
                }
            }
        });
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        params.setMargins(0, 0, dp(6), 0);
        row.addView(copy, params);

        TextView clear = text(t("مسح", "Clear"), 13, INK2, true);
        clear.setGravity(Gravity.CENTER);
        clear.setPadding(dp(4), dp(11), dp(4), dp(11));
        clear.setBackground(round(FIELD, 10));
        clear.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                Diag.clear(DiagnosticsActivity.this);
                recreate();
            }
        });
        row.addView(clear, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        return row;
    }

    private void toast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
    }

    private LinearLayout card() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(round(CARD, 18));
        card.setPadding(dp(16), dp(14), dp(16), dp(14));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.bottomMargin = dp(12);
        card.setLayoutParams(params);
        return card;
    }

    private TextView note(String value) {
        TextView view = text(value, 11, INK3, false);
        view.setPadding(0, dp(6), 0, 0);
        return view;
    }

    private TextView text(String value, int sizeSp, int color, boolean bold) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp);
        view.setTextColor(color);
        if (bold) view.setTypeface(Typeface.DEFAULT_BOLD);
        view.setTextDirection(ar ? View.TEXT_DIRECTION_RTL : View.TEXT_DIRECTION_LTR);
        return view;
    }

    private String t(String arabic, String english) {
        return ar ? arabic : english;
    }

    private GradientDrawable round(int color, int radiusDp) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(dp(radiusDp));
        return drawable;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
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
