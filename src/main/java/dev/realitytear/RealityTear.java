package dev.realitytear;

import dev.realitytear.block.ModBlocks;
import dev.realitytear.data.TearData;
import dev.realitytear.ending.Ending;
import dev.realitytear.event.TearEvent;
import dev.realitytear.fx.FxItems;
import dev.realitytear.fx.Vfx;
import dev.realitytear.item.ModItems;
import dev.realitytear.net.Net;
import dev.realitytear.ritual.AnchorRitual;
import dev.realitytear.ritual.Portals;
import dev.realitytear.ritual.Travel;
import dev.realitytear.story.Story;
import dev.realitytear.util.Scheduler;
import dev.realitytear.world.Fracture;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class RealityTear implements ModInitializer {

    public static final String MOD_ID = "realitytear";
    public static final Logger LOG = LoggerFactory.getLogger("Reality Tear");

    public static Identifier id(String path) {
        return Identifier.of(MOD_ID, path);
    }

    @Override
    public void onInitialize() {
        TearData.init();
        ModItems.init();
        ModBlocks.init();
        ModItems.initGroup();
        FxItems.init();
        Net.initCommon();

        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
                TearCommands.register(dispatcher));

        ServerTickEvents.END_SERVER_TICK.register(server -> {
            Scheduler.tick();
            Vfx.tick();
            boolean second = server.getTicks() % 20 == 0;
            for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) {
                if (second) TearEvent.secondTick(p);
                if (server.getTicks() % 5 == 0) Fracture.voidRescue(p);
            }
        });

        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            Story.unbusy(handler.getPlayer().getUuid());
        });

        ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> Story.unbusy(newPlayer.getUuid()));

        ServerEntityEvents.ENTITY_LOAD.register((entity, world) -> Vfx.onEntityLoad(entity));

        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            Scheduler.clear();
            Portals.clear();
            Vfx.clearAll();
            Story.clear();
            TearEvent.clear();
            AnchorRitual.clear();
            Travel.clear();
            Ending.clear();
            Fracture.clear();
        });

        LOG.info("Reality Tear loaded. Something is wrong with the world.");
    }
}
