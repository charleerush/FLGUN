package com.sixpo.fleshgun.client;

import com.sixpo.fleshgun.MeatPile;
import com.sixpo.fleshgun.Net;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;
import net.minecraftforge.client.gui.overlay.ForgeGui;

/** The rotating-needle skill check drawn while you are stuck. */
public class SkillCheck {
    private static Net.SkillStart check;
    private static long startedAt, flashUntil;
    private static float frozen = -1, progress;
    private static int lastResult;

    public static void start(Net.SkillStart m) {
        check = m;
        startedAt = System.nanoTime();
        frozen = -1;
        progress = m.progress();
    }

    public static void result(Net.SkillResult m) {
        lastResult = m.result();
        progress = m.progress();
        flashUntil = System.nanoTime() + 450_000_000L;
    }

    public static void clear() {
        check = null;
        progress = 0;
        flashUntil = 0;
    }

    private static boolean stuck() {
        var p = Minecraft.getInstance().player;
        return p != null && p.getVehicle() instanceof MeatPile;
    }

    /** Needle angle in degrees; negative while still in the warning beat. */
    private static float angle() {
        float ticks = (System.nanoTime() - startedAt) / 50_000_000f - check.warn();
        return ticks < 0 ? -1 : ticks / check.period() * 360;
    }

    static void press() {
        if (check == null || frozen >= 0 || !stuck()) return;
        float a = angle();
        if (a < 0) return;
        frozen = Math.min(a, 360);
        Net.CHANNEL.sendToServer(new Net.SkillPress(check.id(), frozen));
    }

    static void tick() {
        if (check != null && frozen < 0 && angle() >= 360) {     // full turn without a press
            frozen = 360;
            Net.CHANNEL.sendToServer(new Net.SkillPress(check.id(), -1));
        }
    }

    public static void draw(ForgeGui gui, GuiGraphics g, float partial, int width, int height) {
        if (!stuck()) return;
        int cx = width / 2, cy = height / 2 - 10;
        g.drawCenteredString(gui.getFont(), "Stuck in meat", cx, cy + 46, 0xFFFF6666);
        g.fill(cx - 51, cy + 58, cx + 51, cy + 66, 0xFF000000);
        g.fill(cx - 50, cy + 59, cx - 50 + (int) progress, cy + 65, 0xFFC0202A);

        boolean flashing = System.nanoTime() < flashUntil;
        if (flashing) {
            String word = lastResult == 2 ? "GREAT" : lastResult == 1 ? "GOOD" : "MISSED";
            int color = lastResult == 2 ? 0xFFFFE066 : lastResult == 1 ? 0xFFFFFFFF : 0xFFFF3030;
            g.drawCenteredString(gui.getFont(), word, cx, cy - 48, color);
        }
        if (check == null || (frozen >= 0 && !flashing)) return;
        float needle = frozen >= 0 ? frozen : angle();
        if (needle < 0) return;

        for (int a = 0; a < 360; a += 3) dot(g, cx, cy, a, 34, 1, 0xFF888888);
        for (float a = check.zoneStart(); a <= check.zoneStart() + check.zone(); a += 2) {
            boolean great = a <= check.zoneStart() + check.great();
            dot(g, cx, cy, a, 34, great ? 3 : 2, great ? 0xFFFFE066 : 0xFFFFFFFF);
        }
        for (int r = 8; r <= 38; r += 2) dot(g, cx, cy, needle, r, 1, 0xFFFF2020);
        g.drawCenteredString(gui.getFont(), "SPACE", cx, cy - 4, 0xFFFFFFFF);
    }

    private static void dot(GuiGraphics g, int cx, int cy, float degrees, int radius, int size, int color) {
        float rad = degrees * Mth.DEG_TO_RAD;
        int x = cx + Math.round(Mth.sin(rad) * radius), y = cy - Math.round(Mth.cos(rad) * radius);
        g.fill(x - size, y - size, x + size, y + size, color);
    }
}
