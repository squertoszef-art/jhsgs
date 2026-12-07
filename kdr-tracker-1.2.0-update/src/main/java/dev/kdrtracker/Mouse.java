package dev.kdrtracker;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

import net.minecraft.client.Minecraft;

/**
 * Odczyt stanu lewego przycisku myszy.
 *
 * Służy do przeciągania HUD-a i suwaków. Robimy to przez refleksję (Minecraft.mouseHandler.isLeftPressed),
 * dzięki czemu nie zależymy od zmiennych sygnatur mouseClicked/mouseDragged w Screen – jeśli metoda
 * kiedyś zniknie, mod dalej działa, tylko przeciąganie/suwaki są wyłączone (zostają strzałki i presety).
 */
final class Mouse {
    private static Field handlerField;
    private static Method leftMethod;
    private static boolean failed;

    private Mouse() {}

    static boolean leftDown() {
        if (failed) return false;
        try {
            if (handlerField == null) {
                handlerField = Minecraft.class.getField("mouseHandler");
                leftMethod = handlerField.getType().getMethod("isLeftPressed");
            }
            Object handler = handlerField.get(Minecraft.getInstance());
            return handler != null && (Boolean) leftMethod.invoke(handler);
        } catch (Throwable t) {
            failed = true;
            System.err.println("[kdrtracker] Cannot read mouse state, drag & sliders disabled: " + t);
            return false;
        }
    }

    /** false, jeśli odczyt myszy się nie udał (przeciąganie niedostępne). */
    static boolean available() { return !failed; }
}
