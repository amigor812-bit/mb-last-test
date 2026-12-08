package dev.drift.launcher;

import android.content.SharedPreferences;

/**
 * Fine-tuning of how the workspace is drawn: card shape and transparency, borders, shadow, icon
 * size, labels, the dot grid, picture dimming and the dock. Pure presentation: the layout and
 * gestures live in the Rust core and are not touched. The defaults reproduce the original look
 * exactly, so an untouched install looks the same as before.
 *
 * Values are stored as plain ints in the "drift_appearance" preferences (same file as the colours),
 * so {@link Appearance#reset} also resets them and every change bumps the same revision counter.
 */
final class Tuning {
    static final String K_RADIUS = "t_radius";
    static final String K_CARD_ALPHA = "t_card_alpha";
    static final String K_BORDER = "t_border";
    static final String K_SHADOW = "t_shadow";
    static final String K_ICON = "t_icon";
    static final String K_LABELS = "t_labels";
    static final String K_DOTS = "t_dots";
    static final String K_DOT_SIZE = "t_dot_size";
    static final String K_DOT_ALPHA = "t_dot_alpha";
    static final String K_DOT_SPACE = "t_dot_space";
    static final String K_DIM = "t_dim";
    static final String K_DOCK_ALPHA = "t_dock_alpha";

    /** One adjustable value: key, title, range, default, and how to show it (tenths: value / 10). */
    static final class Knob {
        final String key;
        final int title;
        final int min;
        final int max;
        final int def;
        final boolean tenths;

        Knob(String key, int title, int min, int max, int def, boolean tenths) {
            this.key = key;
            this.title = title;
            this.min = min;
            this.max = max;
            this.def = def;
            this.tenths = tenths;
        }
    }

    // Cards
    static final Knob RADIUS = new Knob(K_RADIUS, R.string.tune_radius, 0, 50, 16, false);
    static final Knob CARD_ALPHA = new Knob(K_CARD_ALPHA, R.string.tune_opacity, 20, 100, 100, false);
    static final Knob BORDER = new Knob(K_BORDER, R.string.tune_border, 0, 40, 10, true);
    static final Knob SHADOW = new Knob(K_SHADOW, R.string.tune_shadow, 0, 100, 100, false);
    static final Knob ICON = new Knob(K_ICON, R.string.tune_icon, 36, 80, 56, false);
    // Dot grid
    static final Knob DOT_SIZE = new Knob(K_DOT_SIZE, R.string.tune_dot_size, 40, 300, 100, false);
    static final Knob DOT_ALPHA = new Knob(K_DOT_ALPHA, R.string.tune_dot_opacity, 0, 100, 100, false);
    static final Knob DOT_SPACE = new Knob(K_DOT_SPACE, R.string.tune_dot_spacing, 60, 250, 100, false);
    // Picture and dock
    static final Knob DIM = new Knob(K_DIM, R.string.tune_dim, 0, 80, 0, false);
    static final Knob DOCK_ALPHA = new Knob(K_DOCK_ALPHA, R.string.tune_dock_opacity, 30, 100, 100, false);

    /** Every key above, for "reset tuning" (colours, themes and pictures are not touched). */
    static final String[] ALL_KEYS = {
        K_RADIUS, K_CARD_ALPHA, K_BORDER, K_SHADOW, K_ICON, K_LABELS, K_DOTS, K_DOT_SIZE, K_DOT_ALPHA,
        K_DOT_SPACE, K_DIM, K_DOCK_ALPHA,
    };

    /** Corner radius as a fraction of the card's short side (the original is 0.16). */
    final float radius;
    /** Card fill opacity, 0..255. */
    final int cardAlpha;
    /** Border width in px at density-independent scale (the original is 1). */
    final float border;
    /** Shadow strength 0..1 (the original is 1). */
    final float shadow;
    /** Icon size as a fraction of the card's short side (the original is 0.56). */
    final float icon;
    final boolean labels;
    final boolean dots;
    final float dotSize;
    /** Dot opacity, 0..255. */
    final int dotAlpha;
    final float dotSpace;
    /** Darkness laid over a background picture, 0..0.8. */
    final float dim;
    /** Dock opacity, 0..255. */
    final int dockAlpha;

    static final Tuning DEFAULT = new Tuning(16, 100, 10, 100, 56, true, true, 100, 100, 100, 0, 100);

    private Tuning(int radius, int cardAlpha, int border, int shadow, int icon, boolean labels, boolean dots,
                   int dotSize, int dotAlpha, int dotSpace, int dim, int dockAlpha) {
        this.radius = clamp(radius, 0, 50) / 100f;
        this.cardAlpha = Math.round(255 * clamp(cardAlpha, 20, 100) / 100f);
        this.border = clamp(border, 0, 40) / 10f;
        this.shadow = clamp(shadow, 0, 100) / 100f;
        this.icon = clamp(icon, 36, 80) / 100f;
        this.labels = labels;
        this.dots = dots;
        this.dotSize = clamp(dotSize, 40, 300) / 100f;
        this.dotAlpha = Math.round(255 * clamp(dotAlpha, 0, 100) / 100f);
        this.dotSpace = clamp(dotSpace, 60, 250) / 100f;
        this.dim = clamp(dim, 0, 80) / 100f;
        this.dockAlpha = Math.round(255 * clamp(dockAlpha, 30, 100) / 100f);
    }

    static Tuning read(SharedPreferences p) {
        return new Tuning(
            p.getInt(K_RADIUS, RADIUS.def), p.getInt(K_CARD_ALPHA, CARD_ALPHA.def), p.getInt(K_BORDER, BORDER.def),
            p.getInt(K_SHADOW, SHADOW.def), p.getInt(K_ICON, ICON.def), p.getInt(K_LABELS, 1) != 0,
            p.getInt(K_DOTS, 1) != 0, p.getInt(K_DOT_SIZE, DOT_SIZE.def), p.getInt(K_DOT_ALPHA, DOT_ALPHA.def),
            p.getInt(K_DOT_SPACE, DOT_SPACE.def), p.getInt(K_DIM, DIM.def), p.getInt(K_DOCK_ALPHA, DOCK_ALPHA.def));
    }

    private static int clamp(int v, int lo, int hi) {
        return Math.max(lo, Math.min(hi, v));
    }
}
