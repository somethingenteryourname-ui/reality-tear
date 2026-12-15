package dev.realitytear.client;

import dev.realitytear.net.Net;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderTickCounter;

import java.util.Random;

/**
 * Full-screen effects drawn over the HUD: reality glitching (static, torn colored bars), flashes,
 * the purple edges of a vision, the sky dimming, and the fade to white at the end.
 */
public final class ScreenFx {

    private static final Random R = new Random();

    private static final int KINDS = 7;
    private static final int[] LEFT = new int[KINDS];
    private static final int[] TOTAL = new int[KINDS];
    private static final float[] STRENGTH = new float[KINDS];
    /** After a fade to white: hold, then fade back out. */
    private static int whiteHold;

    private ScreenFx() {
    }

    public static void start(int kind, int ticks, float strength) {
        if (kind == Net.ENDING) {
            MinecraftClient mc = MinecraftClient.getInstance();
            mc.setScreen(new EndingScreen());
            whiteHold = Math.max(whiteHold, 30);
            return;
        }
        if (kind < 0 || kind >= KINDS) return;
        LEFT[kind] = Math.max(LEFT[kind], ticks);
        TOTAL[kind] = Math.max(1, Math.max(ticks, LEFT[kind]));
        STRENGTH[kind] = Math.max(strength, LEFT[kind] > 0 ? STRENGTH[kind] * 0.5f : 0f);
        if (kind == Net.FADE_WHITE) whiteHold = 0;
    }

    public static void tick() {
        for (int k = 0; k < KINDS; k++) {
            if (LEFT[k] > 0) {
                LEFT[k]--;
                if (k == Net.FADE_WHITE && LEFT[k] == 0) whiteHold = 90;
            }
        }
        if (whiteHold > 0 && LEFT[Net.FADE_WHITE] == 0) whiteHold--;
    }

    public static void reset() {
        for (int k = 0; k < KINDS; k++) LEFT[k] = 0;
        whiteHold = 0;
    }

    private static int argb(float a, int rgb) {
        int al = Math.max(0, Math.min(255, Math.round(a * 255)));
        return (al << 24) | (rgb & 0xFFFFFF);
    }

    private static float fade(int kind) {
        return TOTAL[kind] <= 0 ? 0 : LEFT[kind] / (float) TOTAL[kind];
    }

    public static void render(DrawContext ctx, RenderTickCounter tick) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null) return;
        int w = ctx.getScaledWindowWidth(), h = ctx.getScaledWindowHeight();

        // the sky dims (fades in and out at the ends)
        if (LEFT[Net.DARKEN] > 0) {
            float f = fade(Net.DARKEN);
            float env = Math.min(1f, Math.min((1 - f) * 6, f * 6));
            ctx.fill(0, 0, w, h, argb(STRENGTH[Net.DARKEN] * env * 0.75f, 0x05000A));
        }

        // vision: pulsing purple edges
        if (LEFT[Net.VISION] > 0) {
            float f = fade(Net.VISION);
            float env = Math.min(1f, Math.min((1 - f) * 8, f * 8));
            float pulse = 0.75f + 0.25f * (float) Math.sin(System.currentTimeMillis() / 300.0);
            float a = STRENGTH[Net.VISION] * env * pulse;
            vignette(ctx, w, h, a, 0x3A0A66);
        }

        // flashes
        if (LEFT[Net.FLASH_PURPLE] > 0) {
            float f = fade(Net.FLASH_PURPLE);
            ctx.fill(0, 0, w, h, argb(STRENGTH[Net.FLASH_PURPLE] * f * f * 0.85f, 0xB04DFF));
        }
        if (LEFT[Net.FLASH_WHITE] > 0) {
            float f = fade(Net.FLASH_WHITE);
            ctx.fill(0, 0, w, h, argb(STRENGTH[Net.FLASH_WHITE] * f * f, 0xFFFFFF));
        }

        // glitch: torn bars of color and static
        if (LEFT[Net.GLITCH] > 0) {
            float s = STRENGTH[Net.GLITCH] * (0.4f + 0.6f * fade(Net.GLITCH));
            int bars = 2 + Math.round(s * 16);
            int[] colors = {0xB04DFF, 0x5FF3FF, 0xFF3DD8, 0xFFFFFF, 0x000000, 0x7A2BD6};
            for (int i = 0; i < bars; i++) {
                int y = R.nextInt(Math.max(1, h));
                int bh = 1 + R.nextInt(Math.max(1, (int) (2 + s * 10)));
                int x0 = R.nextInt(3) == 0 ? R.nextInt(Math.max(1, w / 2)) : 0;
                int x1 = R.nextInt(3) == 0 ? x0 + R.nextInt(Math.max(1, w - x0)) : w;
                ctx.fill(x0, y, x1, y + bh, argb(0.25f + R.nextFloat() * 0.5f * s, colors[R.nextInt(colors.length)]));
            }
            int dots = Math.round(s * 160);
            for (int i = 0; i < dots; i++) {
                int x = R.nextInt(Math.max(1, w)), y = R.nextInt(Math.max(1, h));
                int sz = 1 + R.nextInt(3);
                int g = R.nextInt(256);
                ctx.fill(x, y, x + sz, y + sz, argb(0.35f + R.nextFloat() * 0.4f, (g << 16) | (g << 8) | g));
            }
            // a sideways "tear" through the middle of the screen
            if (R.nextInt(4) == 0) {
                int y = R.nextInt(Math.max(1, h));
                ctx.fill(0, y, w, y + 2 + R.nextInt(3), argb(0.6f * s + 0.2f, 0xFFFFFF));
            }
        }

        // the fade to white at the very end
        if (LEFT[Net.FADE_WHITE] > 0 || whiteHold > 0) {
            float a;
            if (LEFT[Net.FADE_WHITE] > 0) {
                float f = 1 - fade(Net.FADE_WHITE);
                a = f * f;
            } else {
                a = Math.min(1f, whiteHold / 40f);
            }
            ctx.fill(0, 0, w, h, argb(a, 0xFFFFFF));
        }
    }

    private static void vignette(DrawContext ctx, int w, int h, float a, int rgb) {
        int steps = 16;
        int bandX = w / 4, bandY = h / 4;
        for (int i = 0; i < steps; i++) {
            float t = 1 - i / (float) steps;
            int col = argb(a * t * t * 0.35f, rgb);
            int x = bandX * i / steps, y = bandY * i / steps;
            int nx = bandX * (i + 1) / steps, ny = bandY * (i + 1) / steps;
            ctx.fill(x, y, nx, h - y, col);              // left
            ctx.fill(w - nx, y, w - x, h - y, col);      // right
            ctx.fill(nx, y, w - nx, ny, col);            // top
            ctx.fill(nx, h - ny, w - nx, h - y, col);    // bottom
        }
    }
}
