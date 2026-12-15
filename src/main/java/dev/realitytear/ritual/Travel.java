package dev.realitytear.ritual;

import dev.realitytear.data.TearData;
import dev.realitytear.net.Net;
import dev.realitytear.story.Advancements;
import dev.realitytear.story.Story;
import dev.realitytear.util.Fx;
import dev.realitytear.world.Fracture;
import net.minecraft.block.BlockState;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Heightmap;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Crossing through an open tear: Overworld to the Fracture and back. */
public final class Travel {

    private static final Map<UUID, Long> COOLDOWN = new HashMap<>();

    private Travel() {
    }

    public static void enter(ServerPlayerEntity p, ServerWorld from, BlockPos anchor) {
        MinecraftServer server = from.getServer();
        long now = server.getTicks();
        Long until = COOLDOWN.get(p.getUuid());
        if (until != null && now < until) return;
        COOLDOWN.put(p.getUuid(), now + 100);

        Vec3d mid = Portals.tearCenter(anchor);
        Fx.sound(from, mid, SoundEvents.BLOCK_PORTAL_TRAVEL, 0.5f, 1.4f);
        Fx.sound(from, mid, SoundEvents.ENTITY_ENDERMAN_TELEPORT, 1.2f, 0.5f);
        Fx.p(from, ParticleTypes.REVERSE_PORTAL, p.getEntityPos().add(0, 1, 0), 60, 0.4, 1.0, 0.4, 0.3);
        Net.screen(p, Net.FLASH_PURPLE, 34, 1f);
        Net.screen(p, Net.GLITCH, 16, 0.7f);

        if (from.getRegistryKey() == Fracture.WORLD) goHome(p, server);
        else goToFracture(p, server, from, anchor);
    }

    public static void goToFracture(ServerPlayerEntity p, MinecraftServer server, ServerWorld from, BlockPos anchor) {
        ServerWorld f = server.getWorld(Fracture.WORLD);
        if (f == null) {
            p.sendMessage(Text.literal("The Fracture dimension is missing (is the mod's data pack turned off?)").withColor(0xFF5555), false);
            return;
        }
        if (from.getRegistryKey() == net.minecraft.world.World.OVERWORLD) {
            TearData.update(p, d -> d.withReturn(anchor));
        }
        Fracture.ensureGenerated(f);
        Vec3d at = Fracture.ARRIVAL_POS;
        p.teleport(f, at.x, at.y, at.z, Set.of(), 180f, 5f, false);
        p.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOW_FALLING, 100, 0, false, false, false));
        p.fallDistance = 0;
        Fx.sound(f, at, SoundEvents.BLOCK_END_PORTAL_SPAWN, 0.6f, 1.6f);
        Fx.p(f, ParticleTypes.REVERSE_PORTAL, at.add(0, 1, 0), 80, 0.5, 1.0, 0.5, 0.3);
        boolean first = TearData.get(p).stage() < 3;
        TearData.update(p, d -> d.atLeast(3));
        Advancements.grant(p, "fracture");
        Story.title(p, Text.literal("The Fracture").styled(st -> st.withBold(true).withColor(0xB04DFF)),
                Text.literal("the other side of the seam").withColor(0xD7A6FF), 10, 70, 30);
        if (first) {
            dev.realitytear.util.Scheduler.later(p, 80, () -> {
                Story.thought(p, "Islands of broken stone, hanging in nothing. Trees grow upside down from their bottoms.");
                Story.thought(p, "So THIS is what's behind the world. Bits of it are floating out there... a field, a tree. Copies.");
            });
            dev.realitytear.util.Scheduler.later(p, 200, () -> {
                Story.visionLine(p, "The seam here is held shut by four stitches. Pull them out, and you can tear your way out of this reality for good.");
                Story.next(p, "Find the 4 Seam Cores on the outer islands and bring them to the Seam Heart in the middle. The Seam Lens points the way. The tear behind you leads home.");
            });
        }
    }

    public static void goHome(ServerPlayerEntity p, MinecraftServer server) {
        ServerWorld ow = server.getOverworld();
        TearData d = TearData.get(p);
        BlockPos center = d.returnBlockPos();
        if (center == null) center = ow.getTopPosition(Heightmap.Type.MOTION_BLOCKING, BlockPos.ORIGIN);
        BlockPos spot = safeSpot(ow, center);
        p.teleport(ow, spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, Set.of(), p.getYaw(), 5f, false);
        p.fallDistance = 0;
        Fx.sound(ow, Vec3d.ofCenter(spot), SoundEvents.BLOCK_END_PORTAL_SPAWN, 0.5f, 1.8f);
        Fx.p(ow, ParticleTypes.REVERSE_PORTAL, Vec3d.ofCenter(spot), 60, 0.5, 1.0, 0.5, 0.3);
    }

    private static boolean standable(ServerWorld w, BlockPos feet) {
        BlockState below = w.getBlockState(feet.down());
        return below.isSolidBlock(w, feet.down()) && w.getBlockState(feet).isReplaceable() && w.getBlockState(feet.up()).isReplaceable()
                && !w.getBlockState(feet).isOf(dev.realitytear.block.ModBlocks.RIFT_ANCHOR);
    }

    /** A spot to stand on near {@code center}, outside the tear itself. */
    public static BlockPos safeSpot(ServerWorld w, BlockPos center) {
        w.getChunk(center.getX() >> 4, center.getZ() >> 4);
        for (int r = 2; r <= 5; r++) {
            for (int i = 0; i < 16; i++) {
                double a = i * Math.PI * 2 / 16;
                int x = center.getX() + (int) Math.round(Math.cos(a) * r);
                int z = center.getZ() + (int) Math.round(Math.sin(a) * r);
                for (int dy = 2; dy >= -3; dy--) {
                    BlockPos feet = new BlockPos(x, center.getY() + dy, z);
                    if (standable(w, feet)) return feet;
                }
            }
        }
        return w.getTopPosition(Heightmap.Type.MOTION_BLOCKING, center.add(3, 0, 0));
    }

    public static void clear() {
        COOLDOWN.clear();
    }
}
