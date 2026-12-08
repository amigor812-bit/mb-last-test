package dev.drift.launcher;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.View;

/** Small round microphone button that opens the assistant. Drawn, not an image: it follows the theme. */
final class MicButton extends View {
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint glyph = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF box = new RectF();
    private final RectF arc = new RectF();
    private final Path stem = new Path();

    MicButton(Context c) {
        super(c);
        float d = c.getResources().getDisplayMetrics().density;
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeWidth(d);
        glyph.setStrokeCap(Paint.Cap.ROUND);
        setContentDescription(c.getString(R.string.mic_desc));
        setPalette(Appearance.Palette.of(Appearance.DEFAULT_UI));
    }

    void setPalette(Appearance.Palette p) {
        fill.setColor(p.pill);
        line.setColor(p.stroke);
        glyph.setColor(p.accent);
        invalidate();
    }

    @Override protected void onDraw(Canvas c) {
        float cx = getWidth() / 2f;
        float cy = getHeight() / 2f;
        float r = Math.min(cx, cy);
        c.drawCircle(cx, cy, r - line.getStrokeWidth(), fill);
        c.drawCircle(cx, cy, r - line.getStrokeWidth(), line);
        float k = r * 0.5f;
        glyph.setStyle(Paint.Style.FILL);
        float w = k * 0.62f;
        box.set(cx - w / 2f, cy - k * 0.85f, cx + w / 2f, cy + k * 0.10f);
        c.drawRoundRect(box, w / 2f, w / 2f, glyph);
        glyph.setStyle(Paint.Style.STROKE);
        glyph.setStrokeWidth(k * 0.14f);
        arc.set(cx - k * 0.62f, cy - k * 0.50f, cx + k * 0.62f, cy + k * 0.45f);
        c.drawArc(arc, 20f, 140f, false, glyph);
        stem.reset();
        stem.moveTo(cx, cy + k * 0.45f);
        stem.lineTo(cx, cy + k * 0.85f);
        stem.moveTo(cx - k * 0.32f, cy + k * 0.85f);
        stem.lineTo(cx + k * 0.32f, cy + k * 0.85f);
        c.drawPath(stem, glyph);
    }
}
