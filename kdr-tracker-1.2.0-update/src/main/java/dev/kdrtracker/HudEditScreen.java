package dev.kdrtracker;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * Edytor pozycji HUD-a: przeciągnij nakładkę myszką w dowolne miejsce (z przyciąganiem do krawędzi
 * i środka ekranu) albo dopracuj pozycję strzałkami. Esc / Done zapisuje i wraca do okna trackera.
 */
public class HudEditScreen extends Screen {

    private static final int SNAP = 4;     // odległość przyciągania w px
    private static final int MARGIN = 6;   // domyślny margines od krawędzi

    private boolean prevDown;
    private boolean dragging;
    private int grabX, grabY;
    private boolean snapV, snapH;          // czy aktualnie przyciągnięto do środka (do rysowania prowadnic)

    public HudEditScreen() {
        super(Component.literal("Move HUD"));
    }

    // ------------------------------------------------------------------ układ przycisków

    private int baseY() { return height - 34; }
    private int doneX() { return width / 2 - 120; }
    private int resetX() { return width / 2 - 54; }
    private int arrowX(int i) { return width / 2 + 28 + i * 22; }

    @Override
    protected void init() {
        prevDown = Mouse.leftDown(); // klik, który otworzył ekran, nie może być odczytany jako początek przeciągania
        dragging = false;

        addHidden("Done", doneX(), baseY(), 60, 18, () -> onClose());
        addHidden("Reset", resetX(), baseY(), 70, 18, () -> HudConfig.resetPosition());
        addHidden("<", arrowX(0), baseY(), 18, 18, () -> nudge(-1, 0));
        addHidden("^", arrowX(1), baseY(), 18, 18, () -> nudge(0, -1));
        addHidden("v", arrowX(2), baseY(), 18, 18, () -> nudge(0, 1));
        addHidden(">", arrowX(3), baseY(), 18, 18, () -> nudge(1, 0));
    }

    private void addHidden(String label, int x, int y, int w, int h, Runnable action) {
        Button b = Button.builder(Component.literal(label), btn -> action.run())
                .bounds(x, y, w, h)
                .build();
        b.setAlpha(0f);
        addRenderableWidget(b);
    }

    private void nudge(int dx, int dy) {
        Hud.Frame fr = Hud.frame(font, true);
        HudConfig.x = Math.max(0, Math.min(Math.max(0, width - fr.w), HudConfig.x + dx));
        HudConfig.y = Math.max(0, Math.min(Math.max(0, height - fr.h), HudConfig.y + dy));
        HudConfig.save();
    }

    // ------------------------------------------------------------------ tło

    /** Tylko lekki filtr, żeby świat gry był dobrze widoczny. (Bez @Override celowo – jak w KdrScreen.) */
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        g.fill(0, 0, width, height, 0x28000814);
    }

    // ------------------------------------------------------------------ render

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(g, mouseX, mouseY, partialTick);

        Font f = font;
        Hud.Frame fr = Hud.frame(f, true);
        int maxX = Math.max(0, width - fr.w);
        int maxY = Math.max(0, height - fr.h);

        boolean down = Mouse.leftDown();
        boolean pressed = down && !prevDown;
        prevDown = down;

        // pozycja zapisana w configu mogła wypaść poza ekran (np. po zmianie rozmiaru okna)
        int x = Math.max(0, Math.min(maxX, HudConfig.x));
        int y = Math.max(0, Math.min(maxY, HudConfig.y));

        boolean over = Ui.inside(mouseX, mouseY, x, y, fr.w, fr.h);
        if (pressed && over) {
            dragging = true;
            grabX = mouseX - x;
            grabY = mouseY - y;
        }
        snapV = false;
        snapH = false;
        if (dragging) {
            if (down) {
                int nx = mouseX - grabX;
                int ny = mouseY - grabY;
                int cx = (width - fr.w) / 2;
                int cy = (height - fr.h) / 2;
                nx = snap(nx, new int[] {MARGIN, cx, width - fr.w - MARGIN});
                ny = snap(ny, new int[] {MARGIN, cy, height - fr.h - MARGIN});
                snapV = nx == cx;
                snapH = ny == cy;
                x = Math.max(0, Math.min(maxX, nx));
                y = Math.max(0, Math.min(maxY, ny));
                HudConfig.x = x;
                HudConfig.y = y;
            } else {
                dragging = false;
                HudConfig.save();
            }
        } else {
            HudConfig.x = x;
            HudConfig.y = y;
        }

        // prowadnice środka ekranu podczas przeciągania
        if (dragging && snapV) g.fill(width / 2, 0, width / 2 + 1, height, 0x805CC8FF);
        if (dragging && snapH) g.fill(0, height / 2, width, height / 2 + 1, 0x805CC8FF);

        // HUD + ramka edycji
        Hud.draw(g, f, fr, x, y);
        int frame = dragging ? Ui.GREEN : (over ? Ui.ACCENT : 0x805CC8FF);
        Ui.outline(g, x - 2, y - 2, x + fr.w + 2, y + fr.h + 2, frame);

        // podpowiedź
        String hint = Mouse.available()
                ? "Drag the HUD anywhere  -  Esc or Done to save"
                : "Mouse drag unavailable - use the arrow buttons";
        String pos = "x " + x + "   y " + y;
        centered(g, hint, width / 2, baseY() - 24, Ui.ACCENT_LIGHT);
        centered(g, pos, width / 2, baseY() - 13, Ui.TEXT_DIM);

        // przyciski
        Ui.button(g, f, "Done", doneX(), baseY(), 60, 18,
                Ui.BTN_GREEN_BASE, Ui.BTN_GREEN_HOVER, Ui.BTN_GREEN_EDGE, mouseX, mouseY);
        Ui.button(g, f, "Reset pos", resetX(), baseY(), 70, 18,
                Ui.BTN_RED_BASE, Ui.BTN_RED_HOVER, Ui.BTN_RED_EDGE, mouseX, mouseY);
        String[] arrows = {"<", "^", "v", ">"};
        for (int i = 0; i < 4; i++) {
            Ui.button(g, f, arrows[i], arrowX(i), baseY(), 18, 18,
                    Ui.BTN_BLUE_BASE, Ui.BTN_BLUE_HOVER, Ui.BTN_BLUE_EDGE, mouseX, mouseY);
        }
    }

    private static int snap(int v, int[] targets) {
        for (int t : targets) if (Math.abs(v - t) <= SNAP) return t;
        return v;
    }

    private void centered(GuiGraphicsExtractor g, String s, int cx, int y, int color) {
        g.text(font, s, cx - font.width(s) / 2, y, color, true);
    }

    // ------------------------------------------------------------------ wyjście

    @Override
    public void onClose() {
        HudConfig.save();
        minecraft.setScreen(new KdrScreen(KdrScreen.TAB_HUD));
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
