package dev.realitytear;

import com.mojang.brigadier.CommandDispatcher;
import dev.realitytear.data.TearData;
import dev.realitytear.event.TearEvent;
import dev.realitytear.ritual.Travel;
import dev.realitytear.story.Story;
import dev.realitytear.world.Fracture;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;

/**
 * /realitytear status       - how far along the story you are
 * /realitytear trigger      - (cheats) make the tear happen right now
 * /realitytear fracture     - (cheats) go straight to the Fracture
 * /realitytear home         - (cheats) leave the Fracture
 * /realitytear reset        - (cheats) start the story over
 */
public final class TearCommands {

    private TearCommands() {
    }

    private static final String[] STAGES = {
            "Nothing strange has happened... yet. Keep playing.",
            "You saw the tear. Study what it left behind.",
            "You reopened the seam. Step through.",
            "You're in (or have been to) the Fracture. Find the 4 Seam Cores.",
            "You escaped reality. Probably."};

    public static void register(CommandDispatcher<ServerCommandSource> dispatcher) {
        dispatcher.register(CommandManager.literal("realitytear")
                .then(CommandManager.literal("status").executes(ctx -> {
                    ServerPlayerEntity p = ctx.getSource().getPlayerOrThrow();
                    TearData d = TearData.get(p);
                    p.sendMessage(Text.literal("Reality Tear: " + STAGES[Math.min(4, d.stage())]).withColor(0xD7A6FF), false);
                    int seen = 0;
                    for (String k : Story.VISIONS.keySet()) if (d.knows(k)) seen++;
                    p.sendMessage(Text.literal("Visions seen: " + seen + " / " + Story.VISIONS.size()).withColor(0xAAAAAA), false);
                    if (d.stage() == 0) {
                        int left = Math.max(0, TearEvent.MIN_PLAY_TICKS - d.playTicks()) / 20 / 60;
                        p.sendMessage(Text.literal(left > 0 ? "(It can't happen for at least " + left + " more minutes of play.)"
                                : "(It could happen any time now.)").withColor(0x777777), false);
                    }
                    return 1;
                }))
                .then(CommandManager.literal("trigger")
                        .requires(CommandManager.requirePermissionLevel(CommandManager.GAMEMASTERS_CHECK))
                        .executes(ctx -> {
                            ServerPlayerEntity p = ctx.getSource().getPlayerOrThrow();
                            if (TearEvent.active(p)) return 0;
                            TearEvent.start(p);
                            return 1;
                        }))
                .then(CommandManager.literal("fracture")
                        .requires(CommandManager.requirePermissionLevel(CommandManager.GAMEMASTERS_CHECK))
                        .executes(ctx -> {
                            ServerPlayerEntity p = ctx.getSource().getPlayerOrThrow();
                            ServerWorld w = (ServerWorld) p.getEntityWorld();
                            Travel.goToFracture(p, w.getServer(), w, p.getBlockPos());
                            return 1;
                        }))
                .then(CommandManager.literal("home")
                        .requires(CommandManager.requirePermissionLevel(CommandManager.GAMEMASTERS_CHECK))
                        .executes(ctx -> {
                            ServerPlayerEntity p = ctx.getSource().getPlayerOrThrow();
                            ServerWorld w = (ServerWorld) p.getEntityWorld();
                            if (w.getRegistryKey() != Fracture.WORLD) return 0;
                            Travel.goHome(p, w.getServer());
                            return 1;
                        }))
                .then(CommandManager.literal("reset")
                        .requires(CommandManager.requirePermissionLevel(CommandManager.GAMEMASTERS_CHECK))
                        .executes(ctx -> {
                            ServerPlayerEntity p = ctx.getSource().getPlayerOrThrow();
                            TearData.set(p, TearData.EMPTY);
                            p.sendMessage(Text.literal("Your Reality Tear story was reset.").withColor(0xD7A6FF), false);
                            return 1;
                        })));
    }
}
