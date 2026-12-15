package dev.realitytear.client;

import dev.realitytear.RealityTear;
import dev.realitytear.net.ScreenFxS2C;
import dev.realitytear.net.ShakeS2C;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;

public final class RealityTearClient implements ClientModInitializer {

    @Override
    public void onInitializeClient() {
        ClientPlayNetworking.registerGlobalReceiver(ShakeS2C.ID, (payload, context) -> CameraShake.start(payload.strength(), payload.ticks()));
        ClientPlayNetworking.registerGlobalReceiver(ScreenFxS2C.ID, (payload, context) -> ScreenFx.start(payload.kind(), payload.ticks(), payload.strength()));

        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            ScreenFx.reset();
            CameraShake.reset();
        });

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            ScreenFx.tick();
            CameraShake.tick();
        });

        HudElementRegistry.attachElementAfter(VanillaHudElements.HOTBAR, RealityTear.id("screen_fx"), ScreenFx::render);
    }
}
