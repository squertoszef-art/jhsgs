package dev.kdrtracker;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

/** Historia zakończonych wojen (zapisywana w config/kdr-tracker-wars.json, najnowsze pierwsze). */
final class WarHistory {

    static final class Player {
        String name;
        int kills, deaths, bestStreak;
    }

    static final class War {
        long startedAt;          // epoch ms
        long durationMs;
        String guild;            // mój klan
        String opponent;         // klan przeciwnika (null = nieznany)
        int kills, deaths;
        double kdr;
        String bestKdrName;      // null = nikt nie miał 5+ zabójstw
        double bestKdr;
        String streakName;       // null = brak serii
        int streak;
        List<Player> players = new ArrayList<>();
    }

    private static final class Store {
        List<War> wars = new ArrayList<>();
    }

    private static final int MAX_WARS = 50;
    private static final int MAX_PLAYERS = 10;

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final List<War> WARS = new ArrayList<>();

    static { load(); }

    private WarHistory() {}

    static List<War> all() { return Collections.unmodifiableList(WARS); }

    static double kdrOf(int kills, int deaths) {
        return deaths == 0 ? kills : (double) kills / deaths;
    }

    /** Zapisuje bieżące statystyki mojego klanu jako zakończoną wojnę (puste wojny są pomijane). */
    static void archive(long startMs, long endMs, String guild, String opponent) {
        List<Tracker.Stat> rows = Tracker.myRows();
        if (rows.isEmpty()) return;

        War w = new War();
        w.startedAt = startMs > 0 ? startMs : endMs;
        w.durationMs = Math.max(0, endMs - w.startedAt);
        w.guild = guild == null ? "?" : guild;
        w.opponent = opponent;

        for (Tracker.Stat s : rows) {
            w.kills += s.kills;
            w.deaths += s.deaths;
        }
        w.kdr = kdrOf(w.kills, w.deaths);

        Tracker.Stat best = Tracker.bestKdr();
        if (best != null) {
            w.bestKdrName = best.name;
            w.bestKdr = best.kdr();
        }
        Tracker.Stat st = Tracker.bestStreak();
        if (st != null) {
            w.streakName = st.name;
            w.streak = st.bestStreak;
        }

        for (int i = 0; i < Math.min(rows.size(), MAX_PLAYERS); i++) {
            Tracker.Stat s = rows.get(i);
            Player p = new Player();
            p.name = s.name;
            p.kills = s.kills;
            p.deaths = s.deaths;
            p.bestStreak = s.bestStreak;
            w.players.add(p);
        }

        WARS.add(0, w);
        while (WARS.size() > MAX_WARS) WARS.remove(WARS.size() - 1);
        save();
    }

    static void clear() {
        WARS.clear();
        save();
    }

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("kdr-tracker-wars.json");
    }

    private static void save() {
        try {
            Store s = new Store();
            s.wars = WARS;
            Files.writeString(file(), GSON.toJson(s));
        } catch (Exception ignored) {}
    }

    private static void load() {
        try {
            Path f = file();
            if (!Files.exists(f)) return;
            Store s = GSON.fromJson(Files.readString(f), Store.class);
            if (s == null || s.wars == null) return;
            for (War w : s.wars) {
                if (w == null) continue;
                if (w.players == null) w.players = new ArrayList<>();
                if (w.guild == null) w.guild = "?";
                WARS.add(w);
            }
        } catch (Exception ignored) {}
    }
}
