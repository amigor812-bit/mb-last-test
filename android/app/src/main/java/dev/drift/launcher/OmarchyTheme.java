package dev.drift.launcher;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.Locale;

/**
 * Complete looks in the spirit of Omarchy's theme switcher: one choice recolours the canvas, dots,
 * cards, dock, app list and the assistant together. The palettes follow the well-known colour
 * schemes these themes are built on (they are not copies of Omarchy's own theme files).
 *
 * A theme is stored as plain {@link Appearance} values (background, dots, accent) plus its id, so
 * every existing screen keeps working unchanged. Editing any of those three colours by hand
 * afterwards simply stops the theme from being "current" (see {@link Appearance#read}).
 */
final class OmarchyTheme {
    final String id;
    final String name;
    final boolean light;
    final int bg;
    final int card;
    final int stroke;
    final int text;
    final int dim;
    final int accent;

    private OmarchyTheme(String id, String name, boolean light, int bg, int card, int stroke, int text, int dim, int accent) {
        this.id = id;
        this.name = name;
        this.light = light;
        this.bg = 0xFF000000 | bg;
        this.card = 0xFF000000 | card;
        this.stroke = 0xFF000000 | stroke;
        this.text = 0xFF000000 | text;
        this.dim = 0xFF000000 | dim;
        this.accent = 0xFF000000 | accent;
    }

    /** Colour of the dots on the canvas grid. */
    int dot() {
        return stroke;
    }

    static final OmarchyTheme[] ALL = {
        new OmarchyTheme("tokyo-night", "Tokyo Night", false, 0x1A1B26, 0x24283B, 0x3B4261, 0xC0CAF5, 0x565F89, 0x7AA2F7),
        new OmarchyTheme("catppuccin", "Catppuccin", false, 0x1E1E2E, 0x313244, 0x45475A, 0xCDD6F4, 0x6C7086, 0xCBA6F7),
        new OmarchyTheme("catppuccin-latte", "Catppuccin Latte", true, 0xEFF1F5, 0xCCD0DA, 0xBCC0CC, 0x4C4F69, 0x6C6F85, 0x1E66F5),
        new OmarchyTheme("gruvbox", "Gruvbox", false, 0x282828, 0x3C3836, 0x504945, 0xEBDBB2, 0x928374, 0xD8A657),
        new OmarchyTheme("nord", "Nord", false, 0x2E3440, 0x3B4252, 0x4C566A, 0xECEFF4, 0x7B88A1, 0x88C0D0),
        new OmarchyTheme("rose-pine", "Rose Pine", false, 0x191724, 0x26233A, 0x403D52, 0xE0DEF4, 0x6E6A86, 0xEBBCBA),
        new OmarchyTheme("kanagawa", "Kanagawa", false, 0x1F1F28, 0x2A2A37, 0x363646, 0xDCD7BA, 0x727169, 0x7E9CD8),
        new OmarchyTheme("everforest", "Everforest", false, 0x2D353B, 0x343F44, 0x475258, 0xD3C6AA, 0x859289, 0xA7C080),
        new OmarchyTheme("osaka-jade", "Osaka Jade", false, 0x111C18, 0x1A2A24, 0x2B4036, 0xC1C497, 0x53685B, 0x71CEC2),
        new OmarchyTheme("matte-black", "Matte Black", false, 0x121212, 0x1E1E1E, 0x333333, 0xBEBEBE, 0x8A8A8D, 0xE68E0D),
        new OmarchyTheme("ristretto", "Ristretto", false, 0x2C2525, 0x3A3232, 0x5B5050, 0xE6D9DB, 0x948A8B, 0xFD6883),
        new OmarchyTheme("ethereal", "Ethereal", false, 0x060B1E, 0x0F1633, 0x1F2A55, 0xFFCEAD, 0x6D7DB6, 0x7D82D9),
        new OmarchyTheme("hackerman", "Hackerman", false, 0x000000, 0x0B120B, 0x1C2E1C, 0xDDF7FF, 0x6A8A6A, 0x82FB9C),
        new OmarchyTheme("flexoki-light", "Flexoki Light", true, 0xFFFCF0, 0xF2F0E5, 0xDAD8CE, 0x100F0F, 0x6F6E69, 0x205EA6),
        new OmarchyTheme("dracula", "Dracula", false, 0x282A36, 0x343746, 0x44475A, 0xF8F8F2, 0x6272A4, 0xBD93F9),
        new OmarchyTheme("one-dark", "One Dark", false, 0x282C34, 0x2C313A, 0x3E4451, 0xABB2BF, 0x5C6370, 0x61AFEF),
        new OmarchyTheme("monokai", "Monokai", false, 0x272822, 0x3E3D32, 0x49483E, 0xF8F8F2, 0x75715E, 0xA6E22E),
        new OmarchyTheme("ayu-mirage", "Ayu Mirage", false, 0x1F2430, 0x272D38, 0x34455A, 0xCCCAC2, 0x707A8C, 0xFFCC66),
        new OmarchyTheme("github-dark", "GitHub Dark", false, 0x0D1117, 0x161B22, 0x30363D, 0xC9D1D9, 0x8B949E, 0x58A6FF),
        new OmarchyTheme("nightfox", "Nightfox", false, 0x192330, 0x212E3F, 0x2B3B51, 0xCDCECF, 0x738091, 0x719CD6),
        new OmarchyTheme("synthwave", "Synthwave 84", false, 0x262335, 0x34294F, 0x495495, 0xEEE8FF, 0x848BBD, 0xFF7EDB),
        new OmarchyTheme("solarized-dark", "Solarized Dark", false, 0x002B36, 0x073642, 0x586E75, 0x93A1A1, 0x657B83, 0x268BD2),
        new OmarchyTheme("solarized-light", "Solarized Light", true, 0xFDF6E3, 0xEEE8D5, 0xD3CBB7, 0x586E75, 0x839496, 0x268BD2),
        new OmarchyTheme("gruvbox-light", "Gruvbox Light", true, 0xFBF1C7, 0xEBDBB2, 0xD5C4A1, 0x3C3836, 0x7C6F64, 0xD65D0E),
        new OmarchyTheme("miasma", "Miasma", false, 0x222222, 0x2B2B2B, 0x3A3A3A, 0xC2C2B0, 0x8A8A7A, 0xD7C483),
        new OmarchyTheme("vantablack", "Vantablack", false, 0x000000, 0x0D0D0D, 0x222222, 0xE0E0E0, 0x7A7A7A, 0xFFFFFF),
        new OmarchyTheme("white", "White", true, 0xFFFFFF, 0xF2F2F2, 0xDDDDDD, 0x111111, 0x6B6B6B, 0x1A1A1A),
        new OmarchyTheme("lumon", "Lumon", false, 0x0C1D21, 0x14292E, 0x24464D, 0xD2EBE6, 0x5F8A8A, 0x5FD6C4),
        new OmarchyTheme("retro-82", "Retro 82", false, 0x05182E, 0x0B2747, 0x1B3F6B, 0xFFE8B0, 0x5A7FA8, 0xFF9F43),
    };

    /** Spoken or typed names that differ from the theme's own name (lower case, letters and digits only). */
    private static final String[][] ALIASES = {
        {"токио", "tokyo-night"}, {"токио найт", "tokyo-night"}, {"каппучино", "catppuccin"},
        {"каппуччино", "catppuccin"}, {"латте", "catppuccin-latte"}, {"грувбокс", "gruvbox"},
        {"гравбокс", "gruvbox"}, {"норд", "nord"}, {"роуз пайн", "rose-pine"}, {"розовая сосна", "rose-pine"},
        {"канагава", "kanagawa"}, {"эверфорест", "everforest"}, {"осака", "osaka-jade"},
        {"осака джейд", "osaka-jade"}, {"матовый черный", "matte-black"}, {"ристретто", "ristretto"},
        {"этереал", "ethereal"}, {"хакерман", "hackerman"}, {"хакер", "hackerman"}, {"флексоки", "flexoki-light"},
        {"дракула", "dracula"}, {"моноками", "monokai"}, {"синтвейв", "synthwave"}, {"гитхаб", "github-dark"},
        {"соляризед", "solarized-dark"}, {"вантаблэк", "vantablack"}, {"вантаблек", "vantablack"},
        {"белая", "white"}, {"миазма", "miasma"}, {"люмон", "lumon"}, {"ретро", "retro-82"},
    };

    static OmarchyTheme byId(String id) {
        if (id == null) return null;
        for (OmarchyTheme t : ALL) {
            if (t.id.equals(id)) return t;
        }
        return null;
    }

    /** The theme after (dir = 1) or before (dir = -1) the given one; the first when none is current. */
    static OmarchyTheme step(OmarchyTheme current, int dir) {
        int i = -1;
        for (int k = 0; k < ALL.length; k++) {
            if (ALL[k] == current) i = k;
        }
        if (i < 0) return ALL[dir >= 0 ? 0 : ALL.length - 1];
        return ALL[(i + dir + ALL.length) % ALL.length];
    }

    /** Finds a theme from free text: exact name first, then a name that contains the words, then an alias. */
    static OmarchyTheme find(String query) {
        String q = norm(query);
        if (q.isEmpty()) return null;
        for (OmarchyTheme t : ALL) {
            if (norm(t.name).equals(q) || norm(t.id).equals(q)) return t;
        }
        for (String[] a : ALIASES) {
            if (norm(a[0]).equals(q)) return byId(a[1]);
        }
        for (OmarchyTheme t : ALL) {
            String n = norm(t.name);
            if (n.startsWith(q) || n.contains(q)) return t;
        }
        for (String[] a : ALIASES) {
            if (q.contains(norm(a[0]))) return byId(a[1]);
        }
        return null;
    }

    private static String norm(String s) {
        if (s == null) return "";
        StringBuilder sb = new StringBuilder();
        for (char c : s.toLowerCase(Locale.ROOT).toCharArray()) {
            if (c == '\u0451') c = '\u0435';
            sb.append(Character.isLetterOrDigit(c) ? c : ' ');
        }
        return sb.toString().trim().replaceAll("\\s+", " ");
    }

    /** Applies the whole theme in one write (one revision bump, so the home screen reloads once). */
    void apply(Context c) {
        Appearance.applyTheme(c, this);
    }

    /** Remembers nothing itself; here only so callers can show which theme is active. */
    static OmarchyTheme current(Context c) {
        SharedPreferences p = c.getApplicationContext().getSharedPreferences("drift_appearance", Context.MODE_PRIVATE);
        OmarchyTheme t = byId(p.getString(Appearance.K_THEME, null));
        if (t == null) return null;
        boolean same = Appearance.opaque(p.getInt(Appearance.K_BG, 0)) == t.bg
            && Appearance.opaque(p.getInt(Appearance.K_DOT, 0)) == t.dot()
            && Appearance.opaque(p.getInt(Appearance.K_UI, 0)) == t.accent;
        return same ? t : null;
    }
}
