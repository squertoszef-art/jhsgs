package dev.kdrtracker;

import java.nio.file.Files;
import java.nio.file.Path;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

/** Ustawienia HUD-a (pozycja, kolor tła, przezroczystość) – config/kdr-tracker-hud.json. */
final class HudConfig {
    static final int DEFAULT_X = 6;
    static final int DEFAULT_Y = 6;
    static final int DEFAULT_RGB = 0x0A1B3A;
    static final int DEFAULT_ALPHA = 0x99;

    /** Gotowe kolory tła (RGB) – granat, czerń, grafit, fiolet, zieleń, czerwień, brąz, morski. */
    static final int[] PRESETS = {
            0x0A1B3A, 0x000000, 0x1E1E24, 0x2A1245, 0x0F3B2A, 0x45121A, 0x4A2E0A, 0x0E3A44
    };

    static int x = DEFAULT_X;
    static int y = DEFAULT_Y;
    static int bgRgb = DEFAULT_RGB;     // 0xRRGGBB
    static int bgAlpha = DEFAULT_ALPHA; // 0 = całkowicie przezroczyste
    static boolean border = true;
    static boolean showStreak = true;

    private static int lastAlpha = DEFAULT_ALPHA;

    private static final class Data {
        int x = DEFAULT_X;
        int y = DEFAULT_Y;
        int bgRgb = DEFAULT_RGB;
        int bgAlpha = DEFAULT_ALPHA;
        boolean border = true;
        boolean showStreak = true;
    }

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    static { load(); }

    private HudConfig() {}

    static int bgArgb() { return (bgAlpha << 24) | (bgRgb & 0xFFFFFF); }

    static int channel(int idx) {
        return switch (idx) {
            case 0 -> (bgRgb >> 16) & 255;
            case 1 -> (bgRgb >> 8) & 255;
            case 2 -> bgRgb & 255;
            default -> bgAlpha;
        };
    }

    /** idx: 0 = R, 1 = G, 2 = B, 3 = przezroczystość (alpha). */
    static void setChannel(int idx, int v) {
        v = Math.max(0, Math.min(255, v));
        int r = (bgRgb >> 16) & 255, g = (bgRgb >> 8) & 255, b = bgRgb & 255;
        switch (idx) {
            case 0 -> r = v;
            case 1 -> g = v;
            case 2 -> b = v;
            default -> {
                bgAlpha = v;
                if (v > 0) lastAlpha = v;
            }
        }
        bgRgb = (r << 16) | (g << 8) | b;
    }

    static void setPreset(int rgb) {
        bgRgb = rgb & 0xFFFFFF;
        if (bgAlpha == 0) bgAlpha = lastAlpha > 0 ? lastAlpha : DEFAULT_ALPHA; // wybór koloru = chcę go widzieć
        save();
    }

    static void toggleTransparent() {
        if (bgAlpha > 0) {
            lastAlpha = bgAlpha;
            bgAlpha = 0;
        } else {
            bgAlpha = lastAlpha > 0 ? lastAlpha : DEFAULT_ALPHA;
        }
        save();
    }

    static void resetPosition() {
        x = DEFAULT_X;
        y = DEFAULT_Y;
        save();
    }

    static void resetAll() {
        x = DEFAULT_X;
        y = DEFAULT_Y;
        bgRgb = DEFAULT_RGB;
        bgAlpha = DEFAULT_ALPHA;
        lastAlpha = DEFAULT_ALPHA;
        border = true;
        showStreak = true;
        save();
    }

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("kdr-tracker-hud.json");
    }

    static void save() {
        try {
            Data d = new Data();
            d.x = x;
            d.y = y;
            d.bgRgb = bgRgb;
            d.bgAlpha = bgAlpha;
            d.border = border;
            d.showStreak = showStreak;
            Files.writeString(file(), GSON.toJson(d));
        } catch (Exception ignored) {}
    }

    private static void load() {
        try {
            Path f = file();
            if (!Files.exists(f)) return;
            Data d = GSON.fromJson(Files.readString(f), Data.class);
            if (d == null) return;
            x = Math.max(0, d.x);
            y = Math.max(0, d.y);
            bgRgb = d.bgRgb & 0xFFFFFF;
            bgAlpha = Math.max(0, Math.min(255, d.bgAlpha));
            if (bgAlpha > 0) lastAlpha = bgAlpha;
            border = d.border;
            showStreak = d.showStreak;
        } catch (Exception ignored) {}
    }
}
