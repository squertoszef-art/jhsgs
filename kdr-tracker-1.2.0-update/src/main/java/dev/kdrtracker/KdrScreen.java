package dev.kdrtracker;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * Przezroczyste, niebieskie GUI trackera KDR.
 *
 * Prawdziwe przyciski Minecrafta są tu niewidoczne (alpha 0) i służą tylko do obsługi kliknięć,
 * a cały wygląd rysujemy sami w extractRenderState. Elementy "ciągłe" (suwaki, klik w wiersz wojny)
 * obsługujemy odczytem myszy z klasy Mouse.
 */
public class KdrScreen extends Screen {

    // ---- zakładki ----
    static final int TAB_RANK = 0, TAB_STREAK = 1, TAB_LOG = 2, TAB_BEST = 3, TAB_WARS = 4, TAB_HUD = 5;
    private static final String[] TAB_NAMES = {"Ranking", "Streaks", "Kill log", "Best KDR", "Wars", "HUD"};
    private static final int TAB_COUNT = 6;

    // ---- układ ----
    private static final int PANEL_W = 400;
    private static final int PANEL_H = 232;
    private static final int PAD = 12;
    private static final int HEADER_H = 36;

    private static final int TAB_Y = 42;
    private static final int TAB_H = 16;
    private static final int TAB_GAP = 4;
    private static final int TAB_W = (PANEL_W - 2 * PAD - (TAB_COUNT - 1) * TAB_GAP) / TAB_COUNT;

    private static final int BODY_Y = 64;
    private static final int BODY_H = 122;

    private static final int FOOT_H = 20;
    private static final int FOOT_GAP = 8;
    private static final int FOOT_W = (PANEL_W - 2 * PAD - 2 * FOOT_GAP) / 3;

    private static final int LB_ROWS = 7;
    private static final int LB_ROW_H = 14;
    private static final int HIST_ROWS = 8;
    private static final int HIST_ROW_H = 13;
    private static final int WAR_ROWS = 6;
    private static final int WAR_ROW_H = 14;

    // ---- zakładka HUD ----
    private static final int SW_W = 20, SW_H = 14, SW_GAP = 4;
    private static final int SLIDER_X = 50, SLIDER_W = 120;
    private static final int OPT_X = 240;

    private static final DateTimeFormatter DATE_SHORT = DateTimeFormatter.ofPattern("dd.MM HH:mm", Locale.ROOT);
    private static final DateTimeFormatter DATE_LONG = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm", Locale.ROOT);

    private static int lastTab = TAB_RANK; // okno pamięta ostatnio otwartą zakładkę

    private int tab;
    private int left;
    private int top;

    private boolean prevDown;
    private int dragSlider = -1;
    private int warPage = 0;
    private int warSel = -1;
    private boolean clearArmed;
    private long clearArmedAt;

    public KdrScreen() {
        this(lastTab);
    }

    public KdrScreen(int startTab) {
        super(Component.literal("Clan KDR Tracker"));
        this.tab = Math.max(0, Math.min(TAB_COUNT - 1, startTab));
        lastTab = this.tab;
    }

    // ------------------------------------------------------------------ współrzędne

    private int tabX(int i) { return left + PAD + i * (TAB_W + TAB_GAP); }
    private int footX(int i) { return left + PAD + i * (FOOT_W + FOOT_GAP); }
    private int footY() { return top + PANEL_H - 34; }
    private int bodyX() { return left + PAD; }
    private int bodyY() { return top + BODY_Y; }
    private int bodyW() { return PANEL_W - 2 * PAD; }

    // ------------------------------------------------------------------ init

    @Override
    protected void init() {
        left = (width - PANEL_W) / 2;
        top = (height - PANEL_H) / 2;
        prevDown = Mouse.leftDown(); // klik, który otworzył okno, nie może od razu kliknąć czegoś pod kursorem

        for (int i = 0; i < TAB_COUNT; i++) {
            final int idx = i;
            addHidden(TAB_NAMES[i], tabX(i), top + TAB_Y, TAB_W, TAB_H, () -> {
                tab = idx;
                lastTab = idx;
            });
        }
        addHidden("Start War", footX(0), footY(), FOOT_W, FOOT_H, () -> Tracker.start(minecraft));
        addHidden("End War", footX(1), footY(), FOOT_W, FOOT_H, () -> Tracker.stop());
        addHidden("Close", footX(2), footY(), FOOT_W, FOOT_H, () -> onClose());

        int bx = bodyX(), by = bodyY(), bw = bodyW();

        // ---- Wars: wróć / strony / wyczyść (aktywne tylko na zakładce Wars) ----
        addHidden("Back", bx + bw - 56, by + 4, 48, 12, () -> {
            if (tab == TAB_WARS) warSel = -1;
        });
        addHidden("Prev", bx + bw - 62, by + BODY_H - 16, 24, 12, () -> {
            if (tab == TAB_WARS && warSel < 0 && warPage > 0) warPage--;
        });
        addHidden("Next", bx + bw - 34, by + BODY_H - 16, 24, 12, () -> {
            if (tab == TAB_WARS && warSel < 0 && warPage < warPages() - 1) warPage++;
        });
        addHidden("Clear", bx + 8, by + BODY_H - 16, 70, 12, () -> {
            if (tab != TAB_WARS || warSel >= 0 || WarHistory.all().isEmpty()) return;
            long now = System.currentTimeMillis();
            if (clearArmed && now - clearArmedAt < 3000) {
                WarHistory.clear();
                clearArmed = false;
                warPage = 0;
            } else {
                clearArmed = true;
                clearArmedAt = now;
            }
        });

        // ---- HUD: presety kolorów, przełączniki, przyciski (aktywne tylko na zakładce HUD) ----
        for (int i = 0; i < HudConfig.PRESETS.length; i++) {
            final int rgb = HudConfig.PRESETS[i];
            addHidden("c" + i, bx + 10 + i * (SW_W + SW_GAP), by + 22, SW_W, SW_H, () -> {
                if (tab == TAB_HUD) HudConfig.setPreset(rgb);
            });
        }
        addHidden("Transparent", bx + OPT_X, by + 22, 126, 14, () -> {
            if (tab == TAB_HUD) HudConfig.toggleTransparent();
        });
        addHidden("Border", bx + OPT_X, by + 40, 126, 14, () -> {
            if (tab != TAB_HUD) return;
            HudConfig.border = !HudConfig.border;
            HudConfig.save();
        });
        addHidden("Streak line", bx + OPT_X, by + 58, 126, 14, () -> {
            if (tab != TAB_HUD) return;
            HudConfig.showStreak = !HudConfig.showStreak;
            HudConfig.save();
        });
        addHidden("Move HUD", bx + OPT_X, by + 80, 60, 16, () -> {
            if (tab == TAB_HUD) minecraft.setScreen(new HudEditScreen());
        });
        addHidden("Defaults", bx + OPT_X + 66, by + 80, 60, 16, () -> {
            if (tab == TAB_HUD) HudConfig.resetAll();
        });
    }

    /** Niewidoczny przycisk – tylko obsługa kliknięcia, wygląd rysujemy sami. */
    private void addHidden(String label, int x, int y, int w, int h, Runnable action) {
        Button b = Button.builder(Component.literal(label), btn -> action.run())
                .bounds(x, y, w, h)
                .build();
        b.setAlpha(0f);
        addRenderableWidget(b);
    }

    // ------------------------------------------------------------------ tło

    /**
     * Zamiast rozmycia + mocnego przyciemnienia dajemy tylko delikatny niebieski filtr,
     * dzięki czemu widać świat gry za panelem. (Bez @Override celowo – patrz notatki.)
     */
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        g.fill(0, 0, width, height, 0x38000814);
    }

    // ------------------------------------------------------------------ render

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(g, mouseX, mouseY, partialTick); // tło + (niewidoczne) przyciski

        boolean down = Mouse.leftDown();
        boolean pressed = down && !prevDown;
        prevDown = down;

        if (tab != TAB_HUD) dragSlider = -1;
        if (tab != TAB_WARS) clearArmed = false;

        drawPanel(g);
        drawHeader(g);
        drawTabs(g, mouseX, mouseY);

        int bx = bodyX();
        int by = bodyY();
        int bw = bodyW();
        Ui.rrect(g, bx, by, bx + bw, by + BODY_H, Ui.INSET);
        Ui.outline(g, bx, by, bx + bw, by + BODY_H, Ui.BORDER_SOFT);

        switch (tab) {
            case TAB_RANK -> drawLeaderboard(g, bx, by, bw, mouseX, mouseY);
            case TAB_STREAK -> drawStreaks(g, bx, by, bw, mouseX, mouseY);
            case TAB_LOG -> drawHistory(g, bx, by, bw, mouseX, mouseY);
            case TAB_BEST -> drawBest(g, bx, by, bw);
            case TAB_WARS -> drawWars(g, bx, by, bw, mouseX, mouseY, pressed);
            default -> drawHudTab(g, bx, by, bw, mouseX, mouseY, pressed, down);
        }

        drawFooter(g, mouseX, mouseY);
    }

    private void drawPanel(GuiGraphicsExtractor g) {
        // miękka poświata
        for (int i = 3; i >= 1; i--) {
            Ui.rrect(g, left - i, top - i, left + PANEL_W + i, top + PANEL_H + i, Ui.GLOW);
        }
        // korpus
        Ui.rrect(g, left, top, left + PANEL_W, top + PANEL_H, Ui.BG);
        // gradient nagłówka
        for (int i = 0; i < HEADER_H; i++) {
            int c = Ui.lerp(Ui.HEAD_TOP, Ui.HEAD_BOT, i / (float) HEADER_H);
            int inset = (i == 0) ? 1 : 0;
            g.fill(left + inset, top + i, left + PANEL_W - inset, top + i + 1, c);
        }
        g.fill(left + 1, top + HEADER_H, left + PANEL_W - 1, top + HEADER_H + 1, Ui.BORDER_SOFT);
        Ui.outline(g, left, top, left + PANEL_W, top + PANEL_H, Ui.BORDER);
    }

    private void drawHeader(GuiGraphicsExtractor g) {
        text(g, "§lCLAN KDR TRACKER", left + PAD, top + 8, Ui.ACCENT_LIGHT);

        String guild = Tracker.myGuild == null ? "?" : Tracker.myGuild;
        text(g, "Clan: §f" + guild, left + PAD, top + 21, Ui.TEXT_DIM);

        // plakietka statusu po prawej
        boolean on = Tracker.active;
        String label = on ? "WAR ACTIVE" : "WAR INACTIVE";
        int base = on ? 0xFF5CFFA8 : 0xFFFF6B7A;
        int pw = font.width(label) + 22;
        int px = left + PANEL_W - PAD - pw;
        int py = top + 11;
        Ui.rrect(g, px, py, px + pw, py + 14, (base & 0x00FFFFFF) | 0x40000000);
        Ui.outline(g, px, py, px + pw, py + 14, base);
        g.fill(px + 7, py + 5, px + 11, py + 9, base); // kropka statusu
        text(g, label, px + 15, py + 3, base);
    }

    private void drawTabs(GuiGraphicsExtractor g, int mx, int my) {
        for (int i = 0; i < TAB_COUNT; i++) {
            int x = tabX(i);
            int y = top + TAB_Y;
            boolean sel = tab == i;
            boolean hov = Ui.inside(mx, my, x, y, TAB_W, TAB_H);

            if (sel) {
                Ui.rrect(g, x, y, x + TAB_W, y + TAB_H, 0x504FB3FF);
                g.fill(x + 3, y + TAB_H - 2, x + TAB_W - 3, y + TAB_H, Ui.ACCENT);
            } else if (hov) {
                Ui.rrect(g, x, y, x + TAB_W, y + TAB_H, 0x224FB3FF);
            }
            textCenter(g, TAB_NAMES[i], x + TAB_W / 2, y + 4, sel ? Ui.TEXT : Ui.TEXT_DIM);
        }
    }

    // ------------------------------------------------------------------ zakładka: Ranking

    private void drawLeaderboard(GuiGraphicsExtractor g, int bx, int by, int bw, int mx, int my) {
        List<Tracker.Stat> rows = Tracker.myRows();
        if (rows.isEmpty()) {
            textCenter(g, "No kills from your clan yet.", bx + bw / 2, by + BODY_H / 2 - 4, Ui.TEXT_DIM);
            return;
        }

        int cName = bx + 30;
        int cK = bx + 210;    // prawa krawędź kolumn
        int cD = bx + 246;
        int cKdr = bx + 298;
        int barX = bx + 312;
        int barW = bw - 312 - 10;

        // nagłówek tabeli
        text(g, "#", bx + 11, by + 5, Ui.TEXT_FAINT);
        text(g, "PLAYER", cName, by + 5, Ui.TEXT_FAINT);
        textRight(g, "K", cK, by + 5, Ui.TEXT_FAINT);
        textRight(g, "D", cD, by + 5, Ui.TEXT_FAINT);
        textRight(g, "KDR", cKdr, by + 5, Ui.TEXT_FAINT);
        if (rows.size() > LB_ROWS) {
            textRight(g, "+" + (rows.size() - LB_ROWS) + " more", bx + bw - 10, by + 5, Ui.TEXT_FAINT);
        }
        g.fill(bx + 6, by + 16, bx + bw - 6, by + 17, Ui.BORDER_SOFT);

        int shown = Math.min(rows.size(), LB_ROWS);
        double maxKdr = 0;
        for (int i = 0; i < shown; i++) {
            double k = rows.get(i).kdr();
            if (Double.isFinite(k)) maxKdr = Math.max(maxKdr, k);
        }

        for (int i = 0; i < shown; i++) {
            Tracker.Stat s = rows.get(i);
            int ry = by + 19 + i * LB_ROW_H;
            boolean hov = Ui.inside(mx, my, bx + 3, ry, bw - 6, LB_ROW_H);

            if (hov) g.fill(bx + 3, ry, bx + bw - 3, ry + LB_ROW_H, Ui.ROW_HOVER);
            else if (i % 2 == 0) g.fill(bx + 3, ry, bx + bw - 3, ry + LB_ROW_H, Ui.ROW_ALT);

            Ui.rankBadge(g, font, bx + 9, ry + 2, i);

            int ty = ry + 3;
            text(g, s.name, cName, ty, i < 3 ? Ui.TEXT : Ui.ACCENT_LIGHT);
            textRight(g, String.valueOf(s.kills), cK, ty, Ui.GREEN);
            textRight(g, String.valueOf(s.deaths), cD, ty, Ui.RED);

            double kdr = s.kdr();
            textRight(g, String.format(Locale.ROOT, "%.2f", kdr), cKdr, ty, Ui.kdrColor(kdr));

            // pasek KDR względem najlepszego z widocznych
            float ratio = (!Double.isFinite(kdr)) ? 1f : (maxKdr <= 0 ? 0f : (float) Math.min(kdr / maxKdr, 1.0));
            g.fill(barX, ry + 5, barX + barW, ry + LB_ROW_H - 5, 0x40000000);
            int fillW = Math.max(ratio > 0 ? 1 : 0, (int) (barW * ratio));
            if (fillW > 0) g.fill(barX, ry + 5, barX + fillW, ry + LB_ROW_H - 5, Ui.kdrColor(kdr));
        }
    }

    // ------------------------------------------------------------------ zakładka: Streaks

    private void drawStreaks(GuiGraphicsExtractor g, int bx, int by, int bw, int mx, int my) {
        List<Tracker.Stat> rows = Tracker.topStreaks();
        if (rows.isEmpty()) {
            textCenter(g, "No killstreaks yet.", bx + bw / 2, by + BODY_H / 2 - 10, Ui.TEXT_DIM);
            textCenter(g, "a streak = kills in a row without dying", bx + bw / 2, by + BODY_H / 2 + 4, Ui.TEXT_FAINT);
            return;
        }

        int cName = bx + 30;
        int cBest = bx + 190;   // prawe krawędzie kolumn
        int cNow = bx + 240;
        int barX = bx + 256;
        int barW = bw - 256 - 10;

        text(g, "#", bx + 11, by + 5, Ui.TEXT_FAINT);
        text(g, "BEST KILLSTREAK", cName, by + 5, Ui.TEXT_FAINT);
        textRight(g, "BEST", cBest, by + 5, Ui.TEXT_FAINT);
        textRight(g, "NOW", cNow, by + 5, Ui.TEXT_FAINT);
        if (rows.size() > LB_ROWS) {
            textRight(g, "+" + (rows.size() - LB_ROWS) + " more", bx + bw - 10, by + 5, Ui.TEXT_FAINT);
        }
        g.fill(bx + 6, by + 16, bx + bw - 6, by + 17, Ui.BORDER_SOFT);

        int shown = Math.min(rows.size(), LB_ROWS);
        int max = Math.max(1, rows.get(0).bestStreak);

        for (int i = 0; i < shown; i++) {
            Tracker.Stat s = rows.get(i);
            int ry = by + 19 + i * LB_ROW_H;
            boolean hov = Ui.inside(mx, my, bx + 3, ry, bw - 6, LB_ROW_H);

            if (hov) g.fill(bx + 3, ry, bx + bw - 3, ry + LB_ROW_H, Ui.ROW_HOVER);
            else if (i % 2 == 0) g.fill(bx + 3, ry, bx + bw - 3, ry + LB_ROW_H, Ui.ROW_ALT);

            Ui.rankBadge(g, font, bx + 9, ry + 2, i);

            int ty = ry + 3;
            int sc = Ui.streakColor(s.bestStreak);
            text(g, s.name, cName, ty, i < 3 ? Ui.TEXT : Ui.ACCENT_LIGHT);
            textRight(g, s.bestStreak + "x", cBest, ty, sc);
            textRight(g, s.streak > 0 ? s.streak + "x" : "-", cNow, ty, s.streak > 0 ? Ui.GREEN : Ui.TEXT_FAINT);

            float ratio = s.bestStreak / (float) max;
            g.fill(barX, ry + 5, barX + barW, ry + LB_ROW_H - 5, 0x40000000);
            int fillW = Math.max(1, (int) (barW * ratio));
            g.fill(barX, ry + 5, barX + fillW, ry + LB_ROW_H - 5, sc);
        }
    }

    // ------------------------------------------------------------------ zakładka: Kill log

    private void drawHistory(GuiGraphicsExtractor g, int bx, int by, int bw, int mx, int my) {
        List<Tracker.Event> hist = Tracker.myHistory();
        if (hist.isEmpty()) {
            textCenter(g, "No kills/deaths yet.", bx + bw / 2, by + BODY_H / 2 - 4, Ui.TEXT_DIM);
            return;
        }

        int shown = Math.min(hist.size(), HIST_ROWS);
        for (int i = 0; i < shown; i++) {
            Tracker.Event e = hist.get(i);
            int ry = by + 5 + i * HIST_ROW_H;
            boolean hov = Ui.inside(mx, my, bx + 3, ry, bw - 6, HIST_ROW_H);

            if (hov) g.fill(bx + 3, ry, bx + bw - 3, ry + HIST_ROW_H, Ui.ROW_HOVER);
            else if (i % 2 == 0) g.fill(bx + 3, ry, bx + bw - 3, ry + HIST_ROW_H, Ui.ROW_ALT);

            boolean mineKill = Tracker.isMine(e.killer.toLowerCase(Locale.ROOT));
            int accent = mineKill ? Ui.GREEN : Ui.RED;
            g.fill(bx + 3, ry + 2, bx + 5, ry + HIST_ROW_H - 2, accent);

            int ty = ry + 3;
            text(g, clock(e.time), bx + 10, ty, Ui.TEXT_FAINT);
            text(g, mineKill ? "[KILL]" : "[DEATH]", bx + 46, ty, accent);

            int x = bx + 90;
            String killer = e.killer;
            text(g, killer, x, ty, mineKill ? Ui.GREEN : Ui.TEXT);
            x += font.width(killer);
            text(g, " killed ", x, ty, Ui.TEXT_DIM);
            x += font.width(" killed ");
            text(g, e.victim, x, ty, mineKill ? Ui.TEXT : Ui.RED);
        }
        if (hist.size() > shown) {
            textRight(g, "+" + (hist.size() - shown) + " older", bx + bw - 8, by + BODY_H - 11, Ui.TEXT_FAINT);
        }
    }

    // ------------------------------------------------------------------ zakładka: Best KDR

    private void drawBest(GuiGraphicsExtractor g, int bx, int by, int bw) {
        int cx = bx + bw / 2;
        Tracker.Stat best = Tracker.bestKdr();
        String minTxt = "min. " + Tracker.BEST_KDR_MIN_KILLS + " kills to qualify";

        if (best == null) {
            textCenter(g, "Nobody has " + Tracker.BEST_KDR_MIN_KILLS + "+ kills yet.", cx, by + BODY_H / 2 - 10, Ui.TEXT_DIM);
            textCenter(g, minTxt, cx, by + BODY_H / 2 + 4, Ui.TEXT_FAINT);
            return;
        }

        textCenter(g, "BEST KDR IN YOUR CLAN", cx, by + 12, Ui.TEXT_DIM);
        textCenter(g, "§l" + best.name, cx, by + 28, Ui.ACCENT_LIGHT);

        // cztery karty: kills / deaths / KDR / best streak
        int cw = 84;
        int gap = 8;
        int total = 4 * cw + 3 * gap;
        int sx = cx - total / 2;
        int cy = by + 50;
        int ch = 36;

        double kdr = best.kdr();
        String[] labels = {"KILLS", "DEATHS", "KDR", "STREAK"};
        String[] values = {
                String.valueOf(best.kills),
                String.valueOf(best.deaths),
                String.format(Locale.ROOT, "%.2f", kdr),
                best.bestStreak + "x"
        };
        int[] colors = {Ui.GREEN, Ui.RED, Ui.GOLD, Ui.ORANGE};

        for (int i = 0; i < 4; i++) {
            int x = sx + i * (cw + gap);
            Ui.rrect(g, x, cy, x + cw, cy + ch, Ui.CARD);
            Ui.outline(g, x, cy, x + cw, cy + ch, Ui.BORDER_SOFT);
            g.fill(x + 8, cy + 1, x + cw - 8, cy + 2, colors[i]);
            textCenter(g, labels[i], x + cw / 2, cy + 8, Ui.TEXT_DIM);
            textCenter(g, "§l" + values[i], x + cw / 2, cy + 21, colors[i]);
        }

        textCenter(g, minTxt, cx, by + 100, Ui.TEXT_FAINT);
    }

    // ------------------------------------------------------------------ zakładka: Wars (historia wojen)

    private int warPages() {
        return Math.max(1, (WarHistory.all().size() + WAR_ROWS - 1) / WAR_ROWS);
    }

    private void drawWars(GuiGraphicsExtractor g, int bx, int by, int bw, int mx, int my, boolean pressed) {
        List<WarHistory.War> wars = WarHistory.all();
        if (warSel >= wars.size()) warSel = -1;
        if (warPage >= warPages()) warPage = warPages() - 1;

        if (wars.isEmpty()) {
            textCenter(g, "No finished wars yet.", bx + bw / 2, by + BODY_H / 2 - 10, Ui.TEXT_DIM);
            textCenter(g, "a war is saved here when you press End War", bx + bw / 2, by + BODY_H / 2 + 4, Ui.TEXT_FAINT);
            return;
        }
        if (warSel >= 0) {
            drawWarDetail(g, bx, by, bw, mx, my, wars.get(warSel), wars.size() - warSel);
            return;
        }

        // ---- lista ----
        text(g, "DATE", bx + 12, by + 5, Ui.TEXT_FAINT);
        textRight(g, "TIME", bx + 138, by + 5, Ui.TEXT_FAINT);
        text(g, "ENEMY", bx + 150, by + 5, Ui.TEXT_FAINT);
        textRight(g, "K/D", bx + 300, by + 5, Ui.TEXT_FAINT);
        textRight(g, "KDR", bx + 350, by + 5, Ui.TEXT_FAINT);
        g.fill(bx + 6, by + 16, bx + bw - 6, by + 17, Ui.BORDER_SOFT);

        int first = warPage * WAR_ROWS;
        int shown = Math.min(WAR_ROWS, wars.size() - first);
        for (int i = 0; i < shown; i++) {
            WarHistory.War w = wars.get(first + i);
            int ry = by + 19 + i * WAR_ROW_H;
            boolean hov = Ui.inside(mx, my, bx + 3, ry, bw - 6, WAR_ROW_H);

            if (hov) g.fill(bx + 3, ry, bx + bw - 3, ry + WAR_ROW_H, Ui.ROW_HOVER);
            else if (i % 2 == 0) g.fill(bx + 3, ry, bx + bw - 3, ry + WAR_ROW_H, Ui.ROW_ALT);
            if (hov && pressed) warSel = first + i;

            boolean good = w.kdr >= 1.0;
            g.fill(bx + 3, ry + 2, bx + 5, ry + WAR_ROW_H - 2, good ? Ui.GREEN : Ui.RED);

            int ty = ry + 3;
            String enemy = (w.opponent == null || w.opponent.isEmpty()) ? "?" : w.opponent;
            text(g, fmtDate(w.startedAt, false), bx + 12, ty, Ui.TEXT);
            textRight(g, clock(w.durationMs), bx + 138, ty, Ui.TEXT_DIM);
            text(g, Ui.clip(font, enemy, 138), bx + 150, ty, Ui.ACCENT_LIGHT);
            textRight(g, "§a" + w.kills + "§7/§c" + w.deaths, bx + 300, ty, Ui.TEXT);
            textRight(g, String.format(Locale.ROOT, "%.2f", w.kdr), bx + 350, ty, Ui.kdrColor(w.kdr));
        }

        // ---- dół: wyczyść + strony ----
        boolean armed = clearArmed && System.currentTimeMillis() - clearArmedAt < 3000;
        if (!armed) clearArmed = false;
        Ui.button(g, font, armed ? "Sure? Click" : "Clear all", bx + 8, by + BODY_H - 16, 70, 12,
                Ui.BTN_RED_BASE, Ui.BTN_RED_HOVER, Ui.BTN_RED_EDGE, mx, my);
        textCenter(g, "click a war for details", bx + bw / 2 - 20, by + BODY_H - 14, Ui.TEXT_FAINT);
        Ui.button(g, font, "<", bx + bw - 62, by + BODY_H - 16, 24, 12,
                Ui.BTN_BLUE_BASE, Ui.BTN_BLUE_HOVER, Ui.BTN_BLUE_EDGE, mx, my);
        Ui.button(g, font, ">", bx + bw - 34, by + BODY_H - 16, 24, 12,
                Ui.BTN_BLUE_BASE, Ui.BTN_BLUE_HOVER, Ui.BTN_BLUE_EDGE, mx, my);
        textRight(g, (warPage + 1) + "/" + warPages(), bx + bw - 68, by + BODY_H - 14, Ui.TEXT_DIM);
    }

    private void drawWarDetail(GuiGraphicsExtractor g, int bx, int by, int bw, int mx, int my,
                               WarHistory.War w, int number) {
        Ui.button(g, font, "< Back", bx + bw - 56, by + 4, 48, 12,
                Ui.BTN_BLUE_BASE, Ui.BTN_BLUE_HOVER, Ui.BTN_BLUE_EDGE, mx, my);

        String enemy = (w.opponent == null || w.opponent.isEmpty()) ? "unknown clan" : w.opponent;
        text(g, "§lWAR #" + number, bx + 10, by + 6, Ui.ACCENT_LIGHT);
        text(g, fmtDate(w.startedAt, true) + "  -  " + clock(w.durationMs), bx + 70, by + 6, Ui.TEXT_DIM);
        text(g, w.guild + " §7vs §f" + enemy, bx + 10, by + 18, Ui.TEXT);

        int diff = w.kills - w.deaths;
        String tot = String.format(Locale.ROOT, "§a%dK §c%dD §e%.2f KDR  %s%d", w.kills, w.deaths, w.kdr,
                diff >= 0 ? "§a+" : "§c", diff);
        text(g, tot, bx + 10, by + 30, Ui.TEXT);
        if (w.streakName != null && w.streak > 0) {
            textRight(g, "Top streak: §f" + w.streakName + " §6" + w.streak + "x", bx + bw - 10, by + 30, Ui.TEXT_DIM);
        }

        // tabela graczy
        int cName = bx + 30, cK = bx + 210, cD = bx + 250, cKdr = bx + 300, cSt = bx + 350;
        text(g, "#", bx + 11, by + 44, Ui.TEXT_FAINT);
        text(g, "PLAYER", cName, by + 44, Ui.TEXT_FAINT);
        textRight(g, "K", cK, by + 44, Ui.TEXT_FAINT);
        textRight(g, "D", cD, by + 44, Ui.TEXT_FAINT);
        textRight(g, "KDR", cKdr, by + 44, Ui.TEXT_FAINT);
        textRight(g, "STREAK", cSt, by + 44, Ui.TEXT_FAINT);
        int shown = Math.min(5, w.players.size());
        if (w.players.size() > shown) {
            textRight(g, "+" + (w.players.size() - shown) + " more", bx + bw - 8, by + BODY_H - 11, Ui.TEXT_FAINT);
        }
        g.fill(bx + 6, by + 55, bx + bw - 6, by + 56, Ui.BORDER_SOFT);

        for (int i = 0; i < shown; i++) {
            WarHistory.Player p = w.players.get(i);
            int ry = by + 58 + i * 11;
            if (i % 2 == 0) g.fill(bx + 3, ry - 1, bx + bw - 3, ry + 10, Ui.ROW_ALT);
            Ui.rankBadge(g, font, bx + 9, ry - 1, i);
            double kdr = WarHistory.kdrOf(p.kills, p.deaths);
            text(g, p.name, cName, ry, i < 3 ? Ui.TEXT : Ui.ACCENT_LIGHT);
            textRight(g, String.valueOf(p.kills), cK, ry, Ui.GREEN);
            textRight(g, String.valueOf(p.deaths), cD, ry, Ui.RED);
            textRight(g, String.format(Locale.ROOT, "%.2f", kdr), cKdr, ry, Ui.kdrColor(kdr));
            textRight(g, p.bestStreak + "x", cSt, ry, Ui.streakColor(p.bestStreak));
        }
    }

    // ------------------------------------------------------------------ zakładka: HUD

    private void drawHudTab(GuiGraphicsExtractor g, int bx, int by, int bw, int mx, int my,
                            boolean pressed, boolean down) {
        text(g, "BACKGROUND", bx + 10, by + 8, Ui.TEXT_FAINT);
        text(g, "OPTIONS", bx + OPT_X, by + 8, Ui.TEXT_FAINT);

        // presety kolorów
        for (int i = 0; i < HudConfig.PRESETS.length; i++) {
            int x = bx + 10 + i * (SW_W + SW_GAP);
            int y = by + 22;
            int rgb = HudConfig.PRESETS[i];
            boolean sel = (HudConfig.bgRgb & 0xFFFFFF) == rgb;
            boolean hov = Ui.inside(mx, my, x, y, SW_W, SW_H);
            Ui.rrect(g, x, y, x + SW_W, y + SW_H, 0xFF000000 | rgb);
            Ui.outline(g, x, y, x + SW_W, y + SW_H, sel ? 0xFFFFFFFF : (hov ? Ui.ACCENT : 0x80FFFFFF));
        }

        // suwaki R / G / B / Opacity
        String[] names = {"Red", "Green", "Blue", "Opacity"};
        int[] colors = {Ui.RED, Ui.GREEN, Ui.ACCENT, Ui.TEXT_DIM};
        int trackX = bx + SLIDER_X;
        if (pressed) {
            for (int i = 0; i < 4; i++) {
                if (Ui.inside(mx, my, trackX - 4, sliderY(by, i) - 1, SLIDER_W + 8, 12)) dragSlider = i;
            }
        }
        if (dragSlider >= 0) {
            if (down) {
                float ratio = Math.max(0f, Math.min(1f, (mx - trackX) / (float) SLIDER_W));
                HudConfig.setChannel(dragSlider, Math.round(ratio * 255f));
            } else {
                dragSlider = -1;
                HudConfig.save();
            }
        }
        for (int i = 0; i < 4; i++) {
            int y = sliderY(by, i);
            int v = HudConfig.channel(i);
            text(g, names[i], bx + 10, y + 1, Ui.TEXT_DIM);
            Ui.slider(g, trackX, y, SLIDER_W, v / 255f, colors[i]);
            String val = i == 3 ? Math.round(v * 100f / 255f) + "%" : String.valueOf(v);
            text(g, val, trackX + SLIDER_W + 8, y + 1, Ui.TEXT);
        }

        // podgląd koloru (na ciemnej szachownicy-podkładce, żeby było widać przezroczystość)
        int py = by + 106;
        g.fill(bx + 10, py, bx + 196, py + 10, 0xFF202028);
        g.fill(bx + 10, py, bx + 196, py + 10, HudConfig.bgArgb());
        Ui.outline(g, bx + 10, py, bx + 196, py + 10, Ui.BORDER_SOFT);

        // przełączniki
        drawToggle(g, "Transparent", bx + OPT_X, by + 22, 126, HudConfig.bgAlpha == 0, mx, my);
        drawToggle(g, "Border", bx + OPT_X, by + 40, 126, HudConfig.border, mx, my);
        drawToggle(g, "Streak line", bx + OPT_X, by + 58, 126, HudConfig.showStreak, mx, my);

        Ui.button(g, font, "Move HUD", bx + OPT_X, by + 80, 60, 16,
                Ui.BTN_GREEN_BASE, Ui.BTN_GREEN_HOVER, Ui.BTN_GREEN_EDGE, mx, my);
        Ui.button(g, font, "Defaults", bx + OPT_X + 66, by + 80, 60, 16,
                Ui.BTN_RED_BASE, Ui.BTN_RED_HOVER, Ui.BTN_RED_EDGE, mx, my);
        text(g, "Move HUD: drag it anywhere", bx + OPT_X, by + 102, Ui.TEXT_FAINT);
    }

    private int sliderY(int by, int i) { return by + 44 + i * 16; }

    private void drawToggle(GuiGraphicsExtractor g, String label, int x, int y, int w, boolean on, int mx, int my) {
        boolean hov = Ui.inside(mx, my, x, y, w, 14);
        Ui.rrect(g, x, y, x + w, y + 14, hov ? 0x304FB3FF : 0x18000000);
        Ui.outline(g, x, y, x + w, y + 14, Ui.BORDER_SOFT);
        // pole wyboru
        Ui.outline(g, x + 4, y + 3, x + 12, y + 11, on ? Ui.GREEN : Ui.TEXT_FAINT);
        if (on) g.fill(x + 6, y + 5, x + 10, y + 9, Ui.GREEN);
        text(g, label, x + 18, y + 3, on ? Ui.TEXT : Ui.TEXT_DIM);
    }

    // ------------------------------------------------------------------ stopka z przyciskami

    private void drawFooter(GuiGraphicsExtractor g, int mx, int my) {
        Ui.button(g, font, "Start War", footX(0), footY(), FOOT_W, FOOT_H,
                Ui.BTN_GREEN_BASE, Ui.BTN_GREEN_HOVER, Ui.BTN_GREEN_EDGE, mx, my);
        Ui.button(g, font, "End War", footX(1), footY(), FOOT_W, FOOT_H,
                Ui.BTN_RED_BASE, Ui.BTN_RED_HOVER, Ui.BTN_RED_EDGE, mx, my);
        Ui.button(g, font, "Close", footX(2), footY(), FOOT_W, FOOT_H,
                Ui.BTN_BLUE_BASE, Ui.BTN_BLUE_HOVER, Ui.BTN_BLUE_EDGE, mx, my);
    }

    // ------------------------------------------------------------------ formatowanie

    private static String clock(long ms) {
        long sec = Math.max(0, ms) / 1000L;
        long h = sec / 3600;
        if (h > 0) return String.format(Locale.ROOT, "%d:%02d:%02d", h, (sec / 60) % 60, sec % 60);
        return String.format(Locale.ROOT, "%02d:%02d", sec / 60, sec % 60);
    }

    private static String fmtDate(long epochMs, boolean full) {
        LocalDateTime t = LocalDateTime.ofInstant(Instant.ofEpochMilli(epochMs), ZoneId.systemDefault());
        return (full ? DATE_LONG : DATE_SHORT).format(t);
    }

    // ------------------------------------------------------------------ pomocnicze tekstowe

    private void text(GuiGraphicsExtractor g, String s, int x, int y, int color) {
        g.text(font, s, x, y, color, true);
    }

    private void textRight(GuiGraphicsExtractor g, String s, int right, int y, int color) {
        text(g, s, right - font.width(s), y, color);
    }

    private void textCenter(GuiGraphicsExtractor g, String s, int cx, int y, int color) {
        text(g, s, cx - font.width(s) / 2, y, color);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
