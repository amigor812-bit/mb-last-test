package dev.drift.launcher;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;

/**
 * Bottom sheet of the voice assistant: an animated orb (tap to talk), what was heard, the answer,
 * suggestions to tap, a text field (so the assistant also works on phones without a speech
 * service) and the last few exchanges. Colours come from the current theme palette.
 * No animation runs while the sheet is hidden or the assistant is idle.
 */
final class AssistantSheet extends FrameLayout {
    static final int IDLE = 0;
    static final int LISTENING = 1;
    static final int THINKING = 2;
    static final int SPEAKING = 3;

    interface Actions {
        /** The orb was tapped: start or stop listening. */
        void onOrbTap();

        /** A suggestion or a typed command. */
        void onText(String text);

        /** The sheet was closed by the user (button, scrim or Back). */
        void onSheetClosed();
    }

    private static final int[] SUGGESTIONS = {
        R.string.sug_theme, R.string.sug_recents, R.string.sug_flashlight, R.string.sug_notifications,
        R.string.sug_screenshot, R.string.sug_time, R.string.sug_themes, R.string.sug_wifi,
    };
    private static final int MAX_HISTORY = 3;

    private final float d;
    private final View scrim;
    private final LinearLayout card;
    private final Orb orb;
    private final TextView title;
    private final TextView close;
    private final TextView status;
    private final TextView heard;
    private final TextView reply;
    private final TextView tryLabel;
    private final LinearLayout chips;
    private final EditText input;
    private final TextView send;
    private final TextView histLabel;
    private final LinearLayout history;
    private final ArrayList<String[]> exchanges = new ArrayList<>();

    private Actions actions;
    private Appearance.Palette pal = Appearance.Palette.of(Appearance.DEFAULT_UI);
    private boolean showing;
    private int state = IDLE;
    private int insetL;
    private int insetT;
    private int insetR;
    private int insetB;

    AssistantSheet(Context c) {
        super(c);
        d = c.getResources().getDisplayMetrics().density;
        setVisibility(GONE);
        setClickable(true);

        scrim = new View(c);
        scrim.setOnClickListener(v -> dismiss());
        addView(scrim, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        card = new LinearLayout(c);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setClickable(true);
        card.setPadding(dp(20), dp(14), dp(20), dp(14));
        LayoutParams cp = new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cp.gravity = Gravity.BOTTOM;
        addView(card, cp);

        LinearLayout head = new LinearLayout(c);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        title = label(R.string.va_title, 16, true);
        head.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        close = new TextView(c);
        close.setText(R.string.va_close);
        close.setTextSize(14);
        close.setPadding(dp(12), dp(6), dp(12), dp(6));
        close.setOnClickListener(v -> dismiss());
        head.addView(close);
        card.addView(head);

        orb = new Orb(c);
        orb.setOnClickListener(v -> {
            if (actions != null) actions.onOrbTap();
        });
        LinearLayout.LayoutParams op = new LinearLayout.LayoutParams(dp(104), dp(104));
        op.gravity = Gravity.CENTER_HORIZONTAL;
        op.topMargin = dp(4);
        card.addView(orb, op);

        status = label(R.string.va_state_idle, 13, false);
        status.setGravity(Gravity.CENTER);
        card.addView(status, matchWrap(2, 6));

        heard = label(0, 16, true);
        heard.setGravity(Gravity.CENTER);
        heard.setVisibility(GONE);
        card.addView(heard, matchWrap(0, 4));

        reply = label(0, 15, false);
        reply.setGravity(Gravity.CENTER);
        reply.setVisibility(GONE);
        card.addView(reply, matchWrap(0, 8));

        tryLabel = label(R.string.va_try, 12, true);
        card.addView(tryLabel, matchWrap(6, 4));
        HorizontalScrollView hs = new HorizontalScrollView(c);
        hs.setHorizontalScrollBarEnabled(false);
        chips = new LinearLayout(c);
        chips.setOrientation(LinearLayout.HORIZONTAL);
        hs.addView(chips);
        card.addView(hs, matchWrap(0, 8));
        for (int res : SUGGESTIONS) {
            final String phrase = c.getString(res);
            TextView chip = new TextView(c);
            chip.setText(phrase);
            chip.setTextSize(14);
            chip.setSingleLine(true);
            chip.setPadding(dp(14), dp(8), dp(14), dp(8));
            chip.setOnClickListener(v -> {
                if (actions != null) actions.onText(phrase);
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.rightMargin = dp(8);
            chips.addView(chip, lp);
        }

        LinearLayout typed = new LinearLayout(c);
        typed.setOrientation(LinearLayout.HORIZONTAL);
        typed.setGravity(Gravity.CENTER_VERTICAL);
        input = new EditText(c);
        input.setHint(R.string.va_hint_input);
        input.setSingleLine(true);
        input.setInputType(InputType.TYPE_CLASS_TEXT);
        input.setImeOptions(EditorInfo.IME_ACTION_SEND);
        input.setTextSize(15);
        input.setPadding(dp(14), dp(10), dp(14), dp(10));
        input.setOnEditorActionListener((v, actionId, e) -> {
            if (actionId == EditorInfo.IME_ACTION_SEND) {
                submit();
                return true;
            }
            return false;
        });
        typed.addView(input, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        send = new TextView(c);
        send.setText(R.string.va_send);
        send.setTextSize(14);
        send.setTypeface(Typeface.DEFAULT_BOLD);
        send.setGravity(Gravity.CENTER);
        send.setPadding(dp(14), dp(10), dp(14), dp(10));
        send.setOnClickListener(v -> submit());
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sp.leftMargin = dp(8);
        typed.addView(send, sp);
        card.addView(typed, matchWrap(0, 4));

        histLabel = label(R.string.va_history, 12, true);
        histLabel.setVisibility(GONE);
        card.addView(histLabel, matchWrap(8, 2));
        history = new LinearLayout(c);
        history.setOrientation(LinearLayout.VERTICAL);
        card.addView(history, matchWrap(0, 0));

        applyColors();
    }

    // ---- API -------------------------------------------------------------------

    void setActions(Actions a) {
        actions = a;
    }

    void setPalette(Appearance.Palette p) {
        pal = p;
        applyColors();
        renderHistory();
    }

    void setInsets(int l, int t, int r, int b) {
        insetL = l;
        insetT = t;
        insetR = r;
        insetB = b;
        card.setPadding(dp(20) + l, dp(14), dp(20) + r, dp(14) + b);
        requestLayout();
    }

    boolean isShowing() {
        return showing;
    }

    void show() {
        if (showing) return;
        showing = true;
        setVisibility(VISIBLE);
        scrim.setAlpha(0f);
        scrim.animate().alpha(1f).setDuration(160).start();
        card.setTranslationY(dp(420));
        card.animate().translationY(0f).setDuration(220).start();
        orb.setState(state);
    }

    /** Hides the sheet; also stops listening through {@link Actions#onSheetClosed}. */
    void dismiss() {
        if (!showing) return;
        hideKeyboard();
        hideNow();
        if (actions != null) actions.onSheetClosed();
    }

    /** Hides without notifying (the caller already knows). */
    void hideNow() {
        if (!showing) return;
        showing = false;
        scrim.animate().cancel();
        card.animate().cancel();
        orb.stop();
        setVisibility(GONE);
    }

    void setState(int s) {
        state = s;
        int res;
        switch (s) {
            case LISTENING:
                res = R.string.va_state_listening;
                break;
            case THINKING:
                res = R.string.va_state_thinking;
                break;
            case SPEAKING:
                res = R.string.va_state_speaking;
                break;
            default:
                res = R.string.va_state_idle;
                break;
        }
        status.setText(res);
        if (showing) orb.setState(s);
    }

    void setHeard(String text) {
        if (text == null || text.isEmpty()) {
            heard.setVisibility(GONE);
        } else {
            heard.setText(text);
            heard.setVisibility(VISIBLE);
        }
    }

    void setReply(String text) {
        if (text == null || text.isEmpty()) {
            reply.setVisibility(GONE);
        } else {
            reply.setText(text);
            reply.setVisibility(VISIBLE);
        }
    }

    /** Remembers one finished exchange for the short history list. */
    void addExchange(String said, String answer) {
        if (said == null || said.isEmpty()) return;
        exchanges.add(0, new String[] {said, answer == null ? "" : answer});
        while (exchanges.size() > MAX_HISTORY) exchanges.remove(exchanges.size() - 1);
        renderHistory();
    }

    // ---- internals -------------------------------------------------------------

    private void submit() {
        String t = input.getText().toString().trim();
        if (t.isEmpty()) return;
        input.setText("");
        hideKeyboard();
        if (actions != null) actions.onText(t);
    }

    private void hideKeyboard() {
        try {
            InputMethodManager imm = (InputMethodManager) getContext().getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null) imm.hideSoftInputFromWindow(input.getWindowToken(), 0);
        } catch (RuntimeException ignored) {
            // cosmetic
        }
        input.clearFocus();
    }

    private void renderHistory() {
        history.removeAllViews();
        histLabel.setVisibility(exchanges.isEmpty() ? GONE : VISIBLE);
        for (String[] e : exchanges) {
            TextView said = new TextView(getContext());
            said.setText(e[0]);
            said.setTextSize(13);
            said.setTypeface(Typeface.DEFAULT_BOLD);
            said.setTextColor(pal.text);
            said.setSingleLine(true);
            said.setEllipsize(android.text.TextUtils.TruncateAt.END);
            history.addView(said);
            TextView ans = new TextView(getContext());
            ans.setText(e[1]);
            ans.setTextSize(12);
            ans.setTextColor(pal.textDim);
            ans.setSingleLine(true);
            ans.setEllipsize(android.text.TextUtils.TruncateAt.END);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = dp(4);
            history.addView(ans, lp);
        }
    }

    private void applyColors() {
        scrim.setBackgroundColor(pal.scrim);
        GradientDrawable cardBg = new GradientDrawable();
        cardBg.setColor(0xFF000000 | pal.base);
        cardBg.setStroke(dp(1), pal.stroke);
        float r = dp(26);
        cardBg.setCornerRadii(new float[] {r, r, r, r, 0, 0, 0, 0});
        card.setBackground(cardBg);
        title.setTextColor(pal.text);
        close.setTextColor(pal.textDim);
        status.setTextColor(pal.textDim);
        heard.setTextColor(pal.text);
        reply.setTextColor(pal.accent);
        tryLabel.setTextColor(pal.textDim);
        histLabel.setTextColor(pal.textDim);
        for (int i = 0; i < chips.getChildCount(); i++) {
            TextView ch = (TextView) chips.getChildAt(i);
            ch.setTextColor(pal.text);
            GradientDrawable g = new GradientDrawable();
            g.setColor(pal.card);
            g.setStroke(dp(1), pal.stroke);
            g.setCornerRadius(dp(18));
            ch.setBackground(g);
        }
        input.setTextColor(pal.text);
        input.setHintTextColor(pal.hint);
        GradientDrawable ib = new GradientDrawable();
        ib.setColor(pal.searchBg);
        ib.setStroke(dp(1), pal.stroke);
        ib.setCornerRadius(dp(18));
        input.setBackground(ib);
        send.setTextColor(pal.ink);
        GradientDrawable sb = new GradientDrawable();
        sb.setColor(pal.accent);
        sb.setCornerRadius(dp(18));
        send.setBackground(sb);
        orb.setColors(pal.accent, pal.ink);
    }

    private TextView label(int res, float sp, boolean bold) {
        TextView t = new TextView(getContext());
        if (res != 0) t.setText(res);
        t.setTextSize(sp);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    private LinearLayout.LayoutParams matchWrap(int topDp, int bottomDp) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p.topMargin = dp(topDp);
        p.bottomMargin = dp(bottomDp);
        return p;
    }

    private int dp(float v) {
        return Math.round(v * d);
    }

    // ---- the orb ---------------------------------------------------------------

    /** Pulsing circle with a microphone. The animator only runs while visible and not idle. */
    private static final class Orb extends View {
        private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint glyph = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF box = new RectF();
        private final RectF arc = new RectF();
        private final Path stem = new Path();
        private ValueAnimator anim;
        private float phase;
        private int mode = IDLE;
        private int accent = 0xFF7AA2FF;

        Orb(Context c) {
            super(c);
            ring.setStyle(Paint.Style.STROKE);
            glyph.setStyle(Paint.Style.STROKE);
            glyph.setStrokeCap(Paint.Cap.ROUND);
        }

        void setColors(int accentColor, int ink) {
            accent = accentColor;
            fill.setColor(accentColor);
            ring.setColor(accentColor);
            glyph.setColor(ink);
            invalidate();
        }

        void setState(int m) {
            mode = m;
            if (m == IDLE) {
                stop();
                phase = 0f;
                invalidate();
                return;
            }
            if (anim == null) {
                anim = ValueAnimator.ofFloat(0f, 1f);
                anim.setRepeatCount(ValueAnimator.INFINITE);
                anim.setInterpolator(new android.view.animation.LinearInterpolator());
                anim.addUpdateListener(a -> {
                    phase = (Float) a.getAnimatedValue();
                    invalidate();
                });
            }
            anim.setDuration(m == LISTENING ? 1500 : m == THINKING ? 1100 : 700);
            if (!anim.isRunning()) anim.start();
        }

        void stop() {
            if (anim != null) anim.cancel();
        }

        @Override protected void onDetachedFromWindow() {
            stop();
            super.onDetachedFromWindow();
        }

        @Override protected void onDraw(Canvas c) {
            float cx = getWidth() / 2f;
            float cy = getHeight() / 2f;
            float base = Math.min(cx, cy) * 0.55f;
            float wide = Math.min(cx, cy);
            ring.setStrokeWidth(wide * 0.04f);
            if (mode == LISTENING || mode == SPEAKING) {
                for (int i = 0; i < 2; i++) {
                    float t = (phase + i * 0.5f) % 1f;
                    ring.setAlpha(Math.round(150 * (1f - t)));
                    c.drawCircle(cx, cy, base + (wide - base) * t, ring);
                }
            } else if (mode == THINKING) {
                ring.setAlpha(200);
                arc.set(cx - base * 1.35f, cy - base * 1.35f, cx + base * 1.35f, cy + base * 1.35f);
                c.drawArc(arc, phase * 360f, 110f, false, ring);
                c.drawArc(arc, phase * 360f + 180f, 110f, false, ring);
            }
            float pulse = mode == SPEAKING ? 1f + 0.06f * (float) Math.sin(phase * 2 * Math.PI * 2) : 1f;
            fill.setAlpha(255);
            c.drawCircle(cx, cy, base * pulse, fill);
            drawMic(c, cx, cy, base * pulse);
        }

        private void drawMic(Canvas c, float cx, float cy, float r) {
            glyph.setStrokeWidth(r * 0.12f);
            float w = r * 0.34f;
            float top = cy - r * 0.50f;
            float bottom = cy + r * 0.08f;
            glyph.setStyle(Paint.Style.FILL);
            box.set(cx - w / 2f, top, cx + w / 2f, bottom);
            c.drawRoundRect(box, w / 2f, w / 2f, glyph);
            glyph.setStyle(Paint.Style.STROKE);
            arc.set(cx - r * 0.34f, cy - r * 0.30f, cx + r * 0.34f, cy + r * 0.30f);
            c.drawArc(arc, 20f, 140f, false, glyph);
            stem.reset();
            stem.moveTo(cx, cy + r * 0.30f);
            stem.lineTo(cx, cy + r * 0.52f);
            stem.moveTo(cx - r * 0.18f, cy + r * 0.52f);
            stem.lineTo(cx + r * 0.18f, cy + r * 0.52f);
            c.drawPath(stem, glyph);
        }
    }
}
