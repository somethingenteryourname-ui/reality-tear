package dev.realitytear.story;

import dev.realitytear.RealityTear;
import net.minecraft.advancement.AdvancementEntry;
import net.minecraft.advancement.AdvancementProgress;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;

import java.util.ArrayList;
import java.util.List;

/** Grants the mod's advancements (data/realitytear/advancement/*.json) from code. */
public final class Advancements {

    private Advancements() {
    }

    public static void grant(ServerPlayerEntity p, String name) {
        try {
            var server = ((ServerWorld) p.getEntityWorld()).getServer();
            if (server == null) return;
            AdvancementEntry adv = server.getAdvancementLoader().get(RealityTear.id(name));
            if (adv == null) return;
            AdvancementProgress progress = p.getAdvancementTracker().getProgress(adv);
            if (progress.isDone()) return;
            List<String> todo = new ArrayList<>();
            for (String crit : progress.getUnobtainedCriteria()) todo.add(crit);
            for (String crit : todo) p.getAdvancementTracker().grantCriterion(adv, crit);
        } catch (Throwable t) {
            RealityTear.LOG.warn("Could not grant advancement {}", name, t);
        }
    }
}
