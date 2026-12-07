package dev.kdrtracker;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Wspólna paleta i proste narzędzia rysowania (niebieskie "szkło"). Kolory w formacie ARGB. */
final class Ui {
    private Ui() {}

    // ---- tła ----
    static final int BG           = 0xB00A1B3A; // panel (półprzezroczysty granat)
    static final int HEAD_TOP     = 0xD02F7BE0; // góra nagłówka
    static final int HEAD_BOT     = 0x80123A6B; // dół nagłówka
    static final int INSET        = 0x70061226; // wgłębienie na treść
    static final int ROW_ALT      = 0x204FA8FF; // co drugi wiersz
    static final int ROW_HOVER    = 0x404FA8FF; // wiersz pod kursorem
    static final int CARD         = 0x60123A6B; // małe karty (Best KDR)

    // ---- obramowania i poświata ----
    static final int BORDER       = 0xFF4FB3FF;
    static final int BORDER_SOFT  = 0x604FB3FF;
    static final int GLOW         = 0x124FB3FF;

    // ---- tekst ----
    static final int TEXT         = 0xFFEAF4FF;
    static final int TEXT_DIM     = 0xFF8FB4DA;
    static final int TEXT_FAINT   = 0xFF5F82AA;
    static final int ACCENT       = 0xFF5CC8FF;
    static final int ACCENT_LIGHT = 0xFFBDE6FF;

    // ---- statusy ----
    static final int GREEN        = 0xFF5CFFA8;
    static final int RED          = 0xFFFF6B7A;
    static final int GOLD         = 0xFFFFD866;
    static final int SILVER       = 0xFFD0DCEB;
    static final int BRONZE       = 0xFFE59A62;
    static final int ORANGE       = 0xFFFFA24D;

    // ---- przyciski (base / hover / krawędź) ----
    static final int BTN_GREEN_BASE = 0x5030C98A, BTN_GREEN_HOVER = 0x9030C98A, BTN_GREEN_EDGE = 0xFF5CE0A8;
    static final int BTN_RED_BASE   = 0x50E0505F, BTN_RED_HOVER   = 0x90E0505F, BTN_RED_EDGE   = 0xFFFF7B88;
    static final int BTN_BLUE_BASE  = 0x502F7FD6, BTN_BLUE_HOVER  = 0x902F7FD6, BTN_BLUE_EDGE  = 0xFF5CB8FF;

    /** Szerokość / wysokość plakietki z miejscem w rankingu. */
    static final int BADGE_W = 13;
    static final int BADGE_H = 10;

    /** Prostokąt z "zaokrąglonymi" rogami (ścięte narożniki 1 px). */
    static void rrect(GuiGraphicsExtractor g, int x1, int y1, int x2, int y2, int c) {
        g.fill(x1 + 1, y1, x2 - 1, y2, c);
        g.fill(x1, y1 + 1, x1 + 1, y2 - 1, c);
        g.fill(x2 - 1, y1 + 1, x2, y2 - 1, c);
    }

    /** Cienka ramka pasująca do rrect. */
    static void outline(GuiGraphicsExtractor g, int x1, int y1, int x2, int y2, int c) {
        g.fill(x1 + 1, y1, x2 - 1, y1 + 1, c);
        g.fill(x1 + 1, y2 - 1, x2 - 1, y2, c);
        g.fill(x1, y1 + 1, x1 + 1, y2 - 1, c);
        g.fill(x2 - 1, y1 + 1, x2, y2 - 1, c);
    }

    /** Płynne przejście między dwoma kolorami ARGB. */
    static int lerp(int a, int b, float t) {
        int aa = a >>> 24, ar = (a >> 16) & 255, ag = (a >> 8) & 255, ab = a & 255;
        int ba = b >>> 24, br = (b >> 16) & 255, bg = (b >> 8) & 255, bb = b & 255;
        int ra = (int) (aa + (ba - aa) * t);
        int rr = (int) (ar + (br - ar) * t);
        int rg = (int) (ag + (bg - ag) * t);
        int rb = (int) (ab + (bb - ab) * t);
        return (ra << 24) | (rr << 16) | (rg << 8) | rb;
    }

    /** Kolor KDR: im wyższy, tym "cieplej". */
    static int kdrColor(double kdr) {
        if (kdr >= 2.0) return GREEN;
        if (kdr >= 1.0) return ACCENT;
        return RED;
    }

    /** Kolor serii zabójstw: im dłuższa, tym cieplejsza. */
    static int streakColor(int streak) {
        if (streak >= 10) return GOLD;
        if (streak >= 5) return ORANGE;
        if (streak >= 3) return GREEN;
        return TEXT_DIM;
    }

    static int rankColor(int index) {
        return switch (index) {
            case 0 -> GOLD;
            case 1 -> SILVER;
            case 2 -> BRONZE;
            default -> TEXT_DIM;
        };
    }

    static boolean inside(int mx, int my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    /**
     * Plakietka z miejscem w rankingu: złoto / srebro / brąz dla top 3, reszta w stonowanym kolorze.
     * Rysowana od (x, y), wymiary BADGE_W x BADGE_H.
     */
    static void rankBadge(GuiGraphicsExtractor g, Font f, int x, int y, int index) {
        String n = String.valueOf(index + 1);
        int tx = x + (BADGE_W - f.width(n)) / 2;
        if (index < 3) {
            rrect(g, x, y, x + BADGE_W, y + BADGE_H, rankColor(index));
            g.fill(x + 2, y + 1, x + BADGE_W - 2, y + 2, 0x55FFFFFF); // delikatny połysk
            g.text(f, n, tx, y + 1, 0xFF0A1B3A, false);
        } else {
            rrect(g, x, y, x + BADGE_W, y + BADGE_H, 0x403B6EA5);
            g.text(f, n, tx, y + 1, TEXT_DIM, false);
        }
    }

    /** Przycisk rysowany ręcznie (klikalność zapewniają niewidoczne Button-y w ekranie). */
    static void button(GuiGraphicsExtractor g, Font f, String label, int x, int y, int w, int h,
                       int base, int hover, int edge, int mx, int my) {
        boolean hov = inside(mx, my, x, y, w, h);
        rrect(g, x, y, x + w, y + h, hov ? hover : base);
        outline(g, x, y, x + w, y + h, hov ? edge : (edge & 0x00FFFFFF) | 0x90000000);
        g.text(f, label, x + (w - f.width(label)) / 2, y + (h - 8) / 2, hov ? 0xFFFFFFFF : TEXT, true);
    }

    /** Suwak poziomy: tor + wypełnienie + gałka. ratio 0..1. */
    static void slider(GuiGraphicsExtractor g, int x, int y, int w, float ratio, int color) {
        g.fill(x, y + 4, x + w, y + 6, 0x66000000);
        int fw = (int) (w * Math.max(0f, Math.min(1f, ratio)));
        if (fw > 0) g.fill(x, y + 4, x + fw, y + 6, color);
        int kx = Math.max(x, Math.min(x + w - 3, x + fw - 1));
        g.fill(kx, y + 1, kx + 3, y + 9, 0xFFEAF4FF);
    }

    /** Skraca tekst tak, by mieścił się w maxW pikselach (dodaje ".."). */
    static String clip(Font f, String s, int maxW) {
        if (f.width(s) <= maxW) return s;
        while (s.length() > 1 && f.width(s + "..") > maxW) s = s.substring(0, s.length() - 1);
        return s + "..";
    }
}
