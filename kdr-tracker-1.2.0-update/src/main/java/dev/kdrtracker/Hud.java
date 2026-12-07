package dev.kdrtracker;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Nakładka z topką klanu podczas wojny. Pozycję i kolor tła ustawia HudConfig. */
final class Hud {
    private static final int TOP_ROWS = 5;
    private static final int PAD = 6;
    private static final int LINE = 11;

    private Hud() {}

    /** Zebrane dane + wymiary nakładki (używane też przez edytor pozycji). */
    static final class Frame {
        List<Tracker.Stat> rows;
        boolean sample;            // true = dane przykładowe (podgląd w edytorze)
        int shown, pending;
        int totalK, totalD;
        String guild, totalStr, bestStr, streakStr;
        String[] kd, kdr;
        int nameW, kdW, kdrW;
        int w, h;
    }

    // ------------------------------------------------------------------ render (HudElement)

    static void render(GuiGraphicsExtractor g, DeltaTracker delta) {
        if (!Tracker.active || !Tracker.hudVisible) return;
        Font f = Minecraft.getInstance().font;
        Frame fr = frame(f, false);
        draw(g, f, fr, Math.max(0, HudConfig.x), Math.max(0, HudConfig.y));
    }

    // ------------------------------------------------------------------ dane i pomiary

    private static Tracker.Stat sample(String name, int k, int d, int best) {
        Tracker.Stat s = new Tracker.Stat();
        s.name = name;
        s.kills = k;
        s.deaths = d;
        s.bestStreak = best;
        return s;
    }

    /** preview = true: gdy brak danych, pokazuje przykładowe wiersze (do ustawiania HUD-a). */
    static Frame frame(Font f, boolean preview) {
        Frame fr = new Frame();
        List<Tracker.Stat> rows = Tracker.myRows();
        if (preview && rows.isEmpty()) {
            rows = new ArrayList<>();
            rows.add(sample("Player_1", 14, 4, 6));
            rows.add(sample("Player_2", 9, 5, 4));
            rows.add(sample("Player_3", 5, 5, 2));
            fr.sample = true;
        }
        fr.rows = rows;
        fr.shown = Math.min(rows.size(), TOP_ROWS);
        fr.guild = Tracker.myGuild == null ? "?" : Tracker.myGuild;
        fr.pending = fr.sample ? 0 : Tracker.pendingLookups();

        int nameW = 50, kdW = 0, kdrW = f.width("0.00");
        fr.kd = new String[fr.shown];
        fr.kdr = new String[fr.shown];
        for (Tracker.Stat s : rows) {
            fr.totalK += s.kills;
            fr.totalD += s.deaths;
        }
        for (int i = 0; i < fr.shown; i++) {
            Tracker.Stat s = rows.get(i);
            nameW = Math.max(nameW, f.width(s.name));
            fr.kd[i] = "§a" + s.kills + "§7/§c" + s.deaths;
            fr.kdr[i] = String.format(Locale.ROOT, "%.2f", s.kdr());
            kdW = Math.max(kdW, f.width(fr.kd[i]));
            kdrW = Math.max(kdrW, f.width(fr.kdr[i]));
        }
        fr.nameW = nameW;
        fr.kdW = kdW;
        fr.kdrW = kdrW;

        double totalKdr = fr.totalD == 0 ? fr.totalK : fr.totalK / (double) fr.totalD;
        fr.totalStr = String.format(Locale.ROOT, "§a%dK §c%dD §e%.2f", fr.totalK, fr.totalD, totalKdr);

        Tracker.Stat best = fr.sample ? rows.get(0) : Tracker.bestKdr();
        fr.bestStr = best == null
                ? "§7-"
                : String.format(Locale.ROOT, "§f%s §e%.2f", best.name, best.kdr());

        Tracker.Stat streak = fr.sample ? rows.get(0) : Tracker.bestStreak();
        fr.streakStr = streak == null
                ? "§7-"
                : String.format(Locale.ROOT, "§f%s §6%dx", streak.name, streak.bestStreak);

        int rowsW = Ui.BADGE_W + 6 + nameW + 10 + kdW + 8 + kdrW;
        int contentW = Math.max(
                Math.max(rowsW, f.width("§lCLAN WAR") + 14 + f.width(fr.guild)),
                Math.max(f.width("Total") + 12 + f.width(fr.totalStr),
                         f.width("Best KDR") + 12 + f.width(fr.bestStr)));
        if (HudConfig.showStreak) {
            contentW = Math.max(contentW, f.width("Top streak") + 12 + f.width(fr.streakStr));
        }
        if (fr.pending > 0) {
            contentW = Math.max(contentW, f.width("Resolving clans: " + fr.pending + " left"));
        }
        fr.w = contentW + 2 * PAD + 4;

        int lines = 1 + (fr.pending > 0 ? 1 : 0) + Math.max(fr.shown, 1) + 2 + (HudConfig.showStreak ? 1 : 0);
        fr.h = PAD * 2 + lines * LINE + 8; // +8 na dwa separatory
        return fr;
    }

    // ------------------------------------------------------------------ rysowanie

    static void draw(GuiGraphicsExtractor g, Font f, Frame fr, int x, int y) {
        int w = fr.w, h = fr.h;

        // ---- tło (kolor i przezroczystość z HudConfig; alpha 0 = bez tła) ----
        boolean bg = HudConfig.bgAlpha > 0;
        if (bg && HudConfig.border) Ui.rrect(g, x - 1, y - 1, x + w + 1, y + h + 1, Ui.GLOW);
        if (bg) Ui.rrect(g, x, y, x + w, y + h, HudConfig.bgArgb());
        if (HudConfig.border) {
            Ui.outline(g, x, y, x + w, y + h, 0x804FB3FF);
            g.fill(x + 1, y + 2, x + 3, y + h - 2, Ui.ACCENT); // akcent z lewej
        }

        int left = x + PAD + 3;
        int right = x + w - PAD;
        int ty = y + PAD;

        // ---- nagłówek ----
        g.text(f, "§lCLAN WAR", left, ty, Ui.ACCENT_LIGHT, true);
        g.text(f, fr.guild, right - f.width(fr.guild), ty, Ui.TEXT_DIM, true);
        ty += LINE;

        if (fr.pending > 0) {
            g.text(f, "Resolving clans: " + fr.pending + " left", left, ty, Ui.TEXT_FAINT, true);
            ty += LINE;
        }

        g.fill(left, ty, right, ty + 1, Ui.BORDER_SOFT);
        ty += 4;

        // ---- topka (plakietki z miejscem) ----
        if (fr.shown == 0) {
            g.text(f, "No kills yet", left, ty, Ui.TEXT_DIM, true);
            ty += LINE;
        }
        int kdrRight = right;
        int kdRight = right - fr.kdrW - 8;
        for (int i = 0; i < fr.shown; i++) {
            Tracker.Stat s = fr.rows.get(i);
            Ui.rankBadge(g, f, left, ty - 1, i);
            g.text(f, s.name, left + Ui.BADGE_W + 6, ty, i < 3 ? Ui.TEXT : Ui.ACCENT_LIGHT, true);
            g.text(f, fr.kd[i], kdRight - f.width(fr.kd[i]), ty, Ui.TEXT, true);
            g.text(f, fr.kdr[i], kdrRight - f.width(fr.kdr[i]), ty, Ui.kdrColor(s.kdr()), true);
            ty += LINE;
        }

        g.fill(left, ty + 1, right, ty + 2, Ui.BORDER_SOFT);
        ty += 4;

        // ---- podsumowanie ----
        g.text(f, "Total", left, ty, Ui.TEXT_DIM, true);
        g.text(f, fr.totalStr, right - f.width(fr.totalStr), ty, Ui.TEXT, true);
        ty += LINE;

        g.text(f, "Best KDR", left, ty, Ui.TEXT_DIM, true);
        g.text(f, fr.bestStr, right - f.width(fr.bestStr), ty, Ui.TEXT, true);

        if (HudConfig.showStreak) {
            ty += LINE;
            g.text(f, "Top streak", left, ty, Ui.TEXT_DIM, true);
            g.text(f, fr.streakStr, right - f.width(fr.streakStr), ty, Ui.TEXT, true);
        }
    }
}
