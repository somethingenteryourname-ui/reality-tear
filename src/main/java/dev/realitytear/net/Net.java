package dev.realitytear.net;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.Vec3d;

public final class Net {

    /** Static, colored bars and torn slices across the screen. */
    public static final int GLITCH = 0;
    /** A white flash that fades out. */
    public static final int FLASH_WHITE = 1;
    /** A purple flash that fades out. */
    public static final int FLASH_PURPLE = 2;
    /** Purple vignette around the edges (visions). */
    public static final int VISION = 3;
    /** The screen goes darker (the sky "dims"). */
    public static final int DARKEN = 4;
    /** Opens the ending credits. */
    public static final int ENDING = 5;
    /** A slow fade up to white, held at the end. */
    public static final int FADE_WHITE = 6;

    private Net() {
    }

    /** Payload types must be registered on both client and server. */
    public static void initCommon() {
        PayloadTypeRegistry.playS2C().register(ShakeS2C.ID, ShakeS2C.CODEC);
        PayloadTypeRegistry.playS2C().register(ScreenFxS2C.ID, ScreenFxS2C.CODEC);
    }

    public static void screen(ServerPlayerEntity p, int kind, int ticks, float strength) {
        if (ServerPlayNetworking.canSend(p, ScreenFxS2C.ID)) {
            ServerPlayNetworking.send(p, new ScreenFxS2C(kind, ticks, strength));
        }
    }

    /** Screen effect for everyone within {@code radius}. */
    public static void screenNear(ServerWorld w, Vec3d at, double radius, int kind, int ticks, float strength) {
        for (ServerPlayerEntity p : w.getPlayers()) {
            if (p.getEntityPos().distanceTo(at) <= radius) screen(p, kind, ticks, strength);
        }
    }

    public static void shakePlayer(ServerPlayerEntity p, float strength, int ticks) {
        if (ServerPlayNetworking.canSend(p, ShakeS2C.ID)) {
            ServerPlayNetworking.send(p, new ShakeS2C(strength, ticks));
        }
    }

    /** Camera shake for everyone near a big moment. */
    public static void shake(ServerWorld w, Vec3d at, float strength, double radius) {
        for (ServerPlayerEntity p : w.getPlayers()) {
            double d = p.getEntityPos().distanceTo(at);
            if (d > radius) continue;
            float s = (float) (strength * (1.0 - d / radius * 0.7));
            if (s < 0.15f) continue;
            shakePlayer(p, s, (int) (10 + strength * 6));
        }
    }
}
