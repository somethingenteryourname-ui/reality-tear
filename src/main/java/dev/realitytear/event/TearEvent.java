package dev.realitytear.event;

import dev.realitytear.RealityTear;
import dev.realitytear.block.ModBlocks;
import dev.realitytear.data.TearData;
import dev.realitytear.fx.Vfx;
import dev.realitytear.item.ModItems;
import dev.realitytear.net.Net;
import dev.realitytear.story.Advancements;
import dev.realitytear.story.Story;
import dev.realitytear.util.Fx;
import dev.realitytear.util.Scheduler;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.decoration.DisplayEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.item.ItemStack;
import net.minecraft.network.packet.s2c.play.EntityVelocityUpdateS2CPacket;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Act 1. After a while of normal survival, a tear in reality opens in front of the player.
 * Through it is another world. When the player gets close, it violently snaps shut, leaving a
 * Reality Scar, cracked Fractured Stone and Rift Shards behind.
 */
public final class TearEvent {

    /** Two in-game days of play in the Overworld before the tear can happen. */
    public static final int MIN_PLAY_TICKS = 2 * 24000;
    /** Checked every second after that: on average the tear shows up ~10 minutes later. */
    public static final int CHANCE_PER_SECOND = 600;

    private static final Set<UUID> ACTIVE = new HashSet<>();

    private TearEvent() {
    }

    /** Called once a second for every player. */
    public static void secondTick(ServerPlayerEntity p) {
        if (!(p.getEntityWorld() instanceof ServerWorld w) || w.getRegistryKey() != World.OVERWORLD) return;
        TearData d = TearData.get(p);
        if (d.stage() > 0) return;
        int played = d.playTicks() + 20;
        TearData.set(p, d.withPlayTicks(played));
        if (played < MIN_PLAY_TICKS || ACTIVE.contains(p.getUuid())) return;
        if (!p.isOnGround() || p.isTouchingWater() || p.hasVehicle() || p.isSleeping() || p.isSpectator()) return;
        if (Fx.random().nextInt(CHANCE_PER_SECOND) != 0) return;
        start(p);
    }

    public static boolean active(ServerPlayerEntity p) {
        return ACTIVE.contains(p.getUuid());
    }

    /** Find a spot in front of the player with ground under it and room for the tear. */
    private static BlockPos findSpot(ServerWorld w, ServerPlayerEntity p) {
        Vec3d look = p.getRotationVector();
        Vec3d flat = new Vec3d(look.x, 0, look.z);
        if (flat.lengthSquared() < 1e-4) flat = new Vec3d(0, 0, 1);
        flat = flat.normalize();
        int py = MathHelper.floor(p.getY());
        for (int dist = 10; dist >= 5; dist--) {
            Vec3d at = p.getEntityPos().add(flat.multiply(dist));
            int x = MathHelper.floor(at.x), z = MathHelper.floor(at.z);
            for (int dy = 4; dy >= -5; dy--) {
                BlockPos pos = new BlockPos(x, py + dy, z);
                BlockState below = w.getBlockState(pos.down());
                if (!below.isSolidBlock(w, pos.down())) continue;
                boolean room = true;
                for (int h = 0; h < 4; h++) {
                    if (!w.getBlockState(pos.up(h)).isReplaceable()) {
                        room = false;
                        break;
                    }
                }
                if (room) return pos;
            }
        }
        BlockPos fallback = BlockPos.ofFloored(p.getEntityPos().add(flat.multiply(5)));
        return fallback;
    }

    /** Starts the whole scene (also used by /realitytear trigger). */
    public static void start(ServerPlayerEntity p) {
        if (!(p.getEntityWorld() instanceof ServerWorld w)) return;
        if (!ACTIVE.add(p.getUuid())) return;
        BlockPos spot = findSpot(w, p);
        Vec3d base = Vec3d.ofBottomCenter(spot);
        Vec3d mid = base.add(0, 2.6, 0);
        RealityTear.LOG.info("A tear in reality opened for {} at {}", p.getName().getString(), spot);

        List<DisplayEntity> shapes = new ArrayList<>();
        List<DisplayEntity.BlockDisplayEntity> debris = new ArrayList<>();
        List<BlockState> debrisStates = new ArrayList<>();
        final int[] state = {0}; // 0 = opening/open, 1 = closing
        final int[] closeAge = {-1};
        final DisplayEntity[] crack = new DisplayEntity[1];
        final DisplayEntity[] core = new DisplayEntity[1];
        final BlockPos[] light = new BlockPos[1];

        // ---- t=0: the world flickers
        Net.screen(p, Net.GLITCH, 30, 0.45f);
        Net.shakePlayer(p, 0.6f, 20);
        Fx.sound(w, p.getEntityPos(), SoundEvents.AMBIENT_CAVE, 2f, 0.6f);
        Fx.sound(w, p.getEntityPos(), SoundEvents.BLOCK_BEACON_DEACTIVATE, 1.5f, 0.5f);
        Story.actionbar(p, "...did the air just flicker?", 0xAAAAAA);

        Scheduler.run(null, age -> {
            if (p.isRemoved() || p.getEntityWorld() != w) {
                cleanup(shapes, debris, w, light[0]);
                ACTIVE.remove(p.getUuid());
                return true;
            }
            double distToTear = Math.sqrt(Math.pow(p.getX() - base.x, 2) + Math.pow(p.getZ() - base.z, 2));

            // ---- t=0..60: sparks, a thin line of light being drawn in the air
            if (age < 60) {
                if (age % 2 == 0) {
                    double h = 0.2 + (age / 60.0) * 5.0;
                    Fx.zigzag(w, ParticleTypes.ELECTRIC_SPARK, mid.add(0, -h / 2, 0), mid.add(0, h / 2, 0), 6, 0.15);
                }
                if (age % 10 == 0) Fx.sound(w, mid, SoundEvents.BLOCK_AMETHYST_BLOCK_RESONATE, 1.2f, 0.5f + age / 60f);
                if (age == 30) Net.screen(p, Net.GLITCH, 12, 0.3f);
            }

            // ---- t=60: it RIPS open
            if (age == 60) {
                crack[0] = Vfx.tear(w, mid, Fx.PURPLE, 0.06f, 0.4f, -1);
                core[0] = Vfx.glow(w, mid, Vfx.Sprite.FLARE, Fx.VIOLET, 0.5f, -1);
                if (crack[0] != null) shapes.add(crack[0]);
                if (core[0] != null) shapes.add(core[0]);
                Vfx.next(null, () -> {
                    Vfx.scaleTo(crack[0], new Vector3f(2.4f, 5.2f, 1f), new Quaternionf(), 12);
                    Vfx.scaleTo(core[0], 5.5f, 12);
                });
                DisplayEntity ring = Vfx.groundRing(w, base.add(0, 0.08, 0), Fx.PURPLE, 0.5f, 40);
                Vfx.next(null, () -> Vfx.scaleTo(ring, new Vector3f(12f), new Quaternionf().rotationX((float) (-Math.PI / 2)), 24));
                Fx.sound(w, mid, SoundEvents.BLOCK_END_PORTAL_SPAWN, 1.6f, 0.7f);
                Fx.sound(w, mid, SoundEvents.ENTITY_GENERIC_EXPLODE, 1.0f, 0.5f);
                Net.screen(p, Net.FLASH_PURPLE, 16, 0.6f);
                Fx.boom(w, mid, 2.2f, 40);
                Fx.p(w, ParticleTypes.REVERSE_PORTAL, mid, 120, 1.0, 2.0, 1.0, 0.4);
                Fx.ringOut(w, ParticleTypes.END_ROD, base.add(0, 0.2, 0), 0.5, 40, 0.5);
                p.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 140, 1, false, false, false));
                // a light so the scene isn't pitch black at night
                BlockPos lp = spot.up(1);
                if (w.getBlockState(lp).isAir()) {
                    w.setBlockState(lp, Blocks.LIGHT.getDefaultState(), Block.NOTIFY_LISTENERS);
                    light[0] = lp;
                }
                // chunks of the ground get ripped up and float around the tear
                for (int i = 0; i < 9; i++) {
                    BlockPos gp = spot.add(Fx.random().nextInt(7) - 3, -1, Fx.random().nextInt(7) - 3);
                    BlockState gs = w.getBlockState(gp);
                    if (gs.isAir() || gs.hasBlockEntity() || !gs.isOpaque()) gs = Blocks.DIRT.getDefaultState();
                    DisplayEntity.BlockDisplayEntity b = Vfx.block(w, Vec3d.ofCenter(gp), gs, 0.5f, -1);
                    if (b != null) {
                        debris.add(b);
                        debrisStates.add(gs);
                        shapes.add(b);
                    }
                }
            }

            // ---- t=60..: the tear is open. Breathing, pulling, whispering.
            if (age > 60 && state[0] == 0) {
                int t = age - 60;
                if (t % 2 == 0) {
                    Fx.p(w, ParticleTypes.REVERSE_PORTAL, mid, 6, 0.6, 2.0, 0.6, 0.05);
                    Fx.p(w, Fx.dust(Fx.PURPLE, 1.3f), mid, 3, 1.0, 2.4, 1.0, 0);
                }
                if (t % 3 == 0) Fx.implode(w, ParticleTypes.PORTAL, mid, 4.0, 6, 0.6);
                if (t % 5 == 0) Fx.p(w, ParticleTypes.END_ROD, mid, 2, 0.4, 2.0, 0.4, 0.02);
                if (t % 20 == 0) {
                    // breathe
                    float f = (t / 20) % 2 == 0 ? 1.08f : 0.94f;
                    Vfx.scaleTo(crack[0], new Vector3f(2.4f * f, 5.2f * (2f - f), 1f), new Quaternionf(), 20);
                    Fx.sound(w, mid, SoundEvents.ENTITY_WARDEN_HEARTBEAT, 1.4f, 0.6f + Math.min(0.8f, t / 200f));
                }
                if (t % 50 == 0) Fx.sound(w, mid, SoundEvents.BLOCK_PORTAL_AMBIENT, 1.2f, 0.6f);
                // debris orbits slowly
                if (t % 5 == 0) {
                    for (int i = 0; i < debris.size(); i++) {
                        double a = t * 0.04 + i * Math.PI * 2 / debris.size();
                        double r = 2.2 + (i % 3) * 0.6;
                        Vec3d to = mid.add(Math.cos(a) * r, Math.sin(t * 0.05 + i) * 0.8 - 0.5 + (i % 3) * 0.6, Math.sin(a) * r);
                        Vfx.moveTo(debris.get(i), to);
                        Vfx.blockTo(debris.get(i), 0.5f + (i % 2) * 0.2f,
                                new Quaternionf().rotationXYZ((float) (t * 0.07 + i), (float) (t * 0.05), (float) (i * 0.3)), 5);
                    }
                }
                if (t == 40) Story.actionbar(p, "There's... something on the other side.", 0xD7A6FF);
                if (t == 110) Story.actionbar(p, "Grass growing the wrong way. A sky with no sun. Get closer...", 0xD7A6FF);
                // it closes when the player gets too close, or after a while
                if ((t > 30 && distToTear < 3.6) || t >= 260) {
                    state[0] = 1;
                    closeAge[0] = age;
                }
            }

            // ---- closing: it SNAPS shut
            if (state[0] == 1) {
                int c = age - closeAge[0];
                if (c == 0) {
                    Vfx.scaleTo(crack[0], new Vector3f(3.2f, 5.6f, 1f), new Quaternionf(), 3);
                    Fx.sound(w, mid, SoundEvents.BLOCK_RESPAWN_ANCHOR_DEPLETE, 2f, 0.5f);
                    Net.screen(p, Net.GLITCH, 10, 0.8f);
                    Fx.implode(w, ParticleTypes.REVERSE_PORTAL, mid, 5, 80, 1.2);
                }
                if (c == 4) {
                    Vfx.scaleTo(crack[0], new Vector3f(0.02f, 6.0f, 1f), new Quaternionf(), 3);
                    Vfx.scaleTo(core[0], 0.3f, 4);
                }
                if (c == 8) {
                    Vfx.scaleTo(crack[0], new Vector3f(0.01f, 0.01f, 1f), new Quaternionf(), 3);
                    // the shockwave
                    Fx.sound(w, mid, SoundEvents.BLOCK_GLASS_BREAK, 3f, 0.5f);
                    Fx.sound(w, mid, SoundEvents.ENTITY_WARDEN_SONIC_BOOM, 2f, 0.7f);
                    Fx.sound(w, mid, SoundEvents.ENTITY_GENERIC_EXPLODE, 2f, 0.6f);
                    Net.screen(p, Net.FLASH_WHITE, 28, 1f);
                    Fx.boom(w, mid, 3.5f, 48);
                    w.spawnParticles(ParticleTypes.EXPLOSION_EMITTER, mid.x, mid.y, mid.z, 1, 0, 0, 0, 0);
                    Fx.shockwave(null, w, ParticleTypes.END_ROD, base.add(0, 0.3, 0), 12, 12, 70);
                    Fx.shockwave(null, w, Fx.dust(Fx.PURPLE, 2f), base.add(0, 0.6, 0), 10, 10, 50);
                    DisplayEntity ring = Vfx.groundRing(w, base.add(0, 0.1, 0), Fx.WHITE, 1f, 20);
                    Vfx.next(null, () -> Vfx.scaleTo(ring, new Vector3f(26f), new Quaternionf().rotationX((float) (-Math.PI / 2)), 14));
                    // throw the player back
                    Vec3d away = p.getEntityPos().subtract(base).multiply(1, 0, 1);
                    if (away.lengthSquared() < 1e-3) away = new Vec3d(1, 0, 0);
                    away = away.normalize();
                    p.setVelocity(away.x * 1.3, 0.55, away.z * 1.3);
                    p.velocityDirty = true;
                    p.networkHandler.sendPacket(new EntityVelocityUpdateS2CPacket(p));
                    p.addStatusEffect(new StatusEffectInstance(StatusEffects.NAUSEA, 100, 0, false, false, false));
                    p.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOW_FALLING, 60, 0, false, false, false));
                    // debris drops
                    for (DisplayEntity.BlockDisplayEntity b : debris) {
                        Vfx.moveTo(b, new Vec3d(b.getX(), base.y + 0.25, b.getZ()));
                        Vfx.blockTo(b, 0.35f, new Quaternionf(), 6);
                    }
                    scar(w, spot, p);
                }
                if (c == 12) {
                    for (DisplayEntity d : shapes) if (d != crack[0] && d != core[0] && !(d instanceof DisplayEntity.BlockDisplayEntity)) Vfx.kill(d);
                    Vfx.kill(crack[0]);
                    Vfx.kill(core[0]);
                }
                if (c == 40) {
                    for (int i = 0; i < debris.size(); i++) {
                        DisplayEntity.BlockDisplayEntity b = debris.get(i);
                        Fx.p(w, Fx.block(debrisStates.get(i)), b.getEntityPos(), 12, 0.2, 0.1);
                        Vfx.kill(b);
                    }
                    if (light[0] != null && w.getBlockState(light[0]).isOf(Blocks.LIGHT)) w.setBlockState(light[0], Blocks.AIR.getDefaultState());
                    Story.title(p, Text.literal("It closed.").styled(st -> st.withBold(true).withColor(0xB04DFF)),
                            Text.literal("...what was that?").withColor(0xAAAAAA), 10, 70, 30);
                    Fx.sound(w, p.getEntityPos(), SoundEvents.BLOCK_BEACON_DEACTIVATE, 1f, 0.6f);
                }
                if (c == 140) {
                    Story.thought(p, "The air still tastes like static. Whatever was on the other side... it saw you.");
                    Story.thought(p, "It left something behind. The shards on the ground are humming.");
                    Story.next(p, "Pick up the Rift Shards and right-click one to study it.");
                }
                if (c >= 141) {
                    ACTIVE.remove(p.getUuid());
                    return true;
                }
            }
            return false;
        });
    }

    private static void cleanup(List<DisplayEntity> shapes, List<DisplayEntity.BlockDisplayEntity> debris, ServerWorld w, BlockPos light) {
        Vfx.killAll(shapes);
        Vfx.killAll(debris);
        if (light != null && w.getBlockState(light).isOf(Blocks.LIGHT)) w.setBlockState(light, Blocks.AIR.getDefaultState());
    }

    /** What the tear leaves behind: the scar, cracked stone around it and the shards. */
    private static void scar(ServerWorld w, BlockPos spot, ServerPlayerEntity p) {
        BlockPos scarPos = spot;
        BlockState at = w.getBlockState(spot);
        if (!at.isReplaceable()) scarPos = spot.up();
        w.setBlockState(scarPos, ModBlocks.REALITY_SCAR.getDefaultState());
        int cracked = 0;
        for (int tries = 0; tries < 120 && cracked < 22; tries++) {
            int dx = Fx.random().nextInt(9) - 4, dz = Fx.random().nextInt(9) - 4;
            if (dx * dx + dz * dz > 18) continue;
            for (int dy = 1; dy >= -2; dy--) {
                BlockPos bp = scarPos.add(dx, dy - 1, dz);
                BlockState st = w.getBlockState(bp);
                if (st.isAir() || st.hasBlockEntity() || st.isOf(Blocks.BEDROCK) || st.isOf(ModBlocks.REALITY_SCAR)
                        || st.isOf(ModBlocks.FRACTURED_STONE) || !st.isOpaqueFullCube() || st.isIn(BlockTags.LOGS)) continue;
                if (!w.getBlockState(bp.up()).isReplaceable() && !w.getBlockState(bp.up()).isOf(ModBlocks.REALITY_SCAR)) continue;
                w.setBlockState(bp, ModBlocks.FRACTURED_STONE.getDefaultState());
                Fx.p(w, ParticleTypes.REVERSE_PORTAL, Vec3d.ofCenter(bp).add(0, 0.6, 0), 6, 0.3, 0.05);
                cracked++;
                break;
            }
        }
        Vec3d drop = Vec3d.ofCenter(scarPos).add(0, 1.0, 0);
        for (int i = 0; i < 7; i++) {
            ItemEntity item = new ItemEntity(w, drop.x, drop.y, drop.z, new ItemStack(ModItems.RIFT_SHARD));
            double a = i * Math.PI * 2 / 7;
            item.setVelocity(Math.cos(a) * 0.18, 0.35, Math.sin(a) * 0.18);
            item.setToDefaultPickupDelay();
            w.spawnEntity(item);
        }
        final BlockPos scarAt = scarPos.toImmutable();
        TearData.update(p, d -> d.withScar(scarAt).atLeast(1));
        Advancements.grant(p, "root");
        Advancements.grant(p, "the_tear");
    }

    public static void clear() {
        ACTIVE.clear();
    }

    /** For tests / commands: run on the server with any player. */
    public static void forceFor(MinecraftServer server, ServerPlayerEntity p) {
        start(p);
    }
}
