package dev.realitytear.world;

import dev.realitytear.RealityTear;
import dev.realitytear.block.CorePedestalBlock;
import dev.realitytear.block.ModBlocks;
import dev.realitytear.block.RiftAnchorBlock;
import dev.realitytear.item.ModItems;
import dev.realitytear.net.Net;
import dev.realitytear.story.Advancements;
import dev.realitytear.story.Story;
import dev.realitytear.util.Fx;
import dev.realitytear.util.Scheduler;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.LeavesBlock;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * The Fracture: the world behind the seam. An empty dimension (data/realitytear/dimension/fracture.json)
 * that the mod builds by hand the first time someone arrives: broken floating islands, upside-down trees,
 * stolen copies of the Overworld, glowing stepping stones, four Seam Core islands and the Seam Heart.
 */
public final class Fracture {

    public static final RegistryKey<World> WORLD = RegistryKey.of(RegistryKeys.WORLD, RealityTear.id("fracture"));

    public static final BlockPos ARRIVAL_CENTER = new BlockPos(0, 64, 64);
    public static final Vec3d ARRIVAL_POS = new Vec3d(0.5, 65, 59.5);
    public static final BlockPos HOME_ANCHOR = new BlockPos(0, 65, 70);
    public static final BlockPos HEART_CENTER = new BlockPos(0, 72, 0);
    public static final BlockPos HEART = new BlockPos(0, 75, 0);
    /** Island centers (top block height) of the four Seam Core islands. */
    public static final BlockPos[] CORE_ISLANDS = {
            new BlockPos(80, 62, 6), new BlockPos(-78, 70, -8), new BlockPos(6, 58, -82), new BlockPos(58, 82, -58)};

    private static final long SEED = 0x7EA25EA4L;
    private static final int FLAGS = Block.NOTIFY_LISTENERS | Block.FORCE_STATE;
    private static boolean queued;

    private Fracture() {
    }

    public static BlockPos pedestal(int i) {
        return CORE_ISLANDS[i].up();
    }

    // ------------------------------------------------------------------ generation

    public static boolean generated(ServerWorld w) {
        return w.getBlockState(HEART).isOf(ModBlocks.SEAM_HEART);
    }

    /** Builds the arrival island right away and queues the rest over the next ticks. */
    public static void ensureGenerated(ServerWorld w) {
        if (!w.getBlockState(ARRIVAL_CENTER).isOf(ModBlocks.FRACTURED_STONE) && !w.getBlockState(ARRIVAL_CENTER).isOf(ModBlocks.GLITCH_BLOCK)) {
            RealityTear.LOG.info("Building the arrival island of the Fracture");
            island(w, ARRIVAL_CENTER, 11, SEED, 1.0, true);
            set(w, ARRIVAL_CENTER, ModBlocks.GLITCH_BLOCK.getDefaultState());
            // flat landing pad and the way home
            for (int dx = -2; dx <= 2; dx++) for (int dz = -3; dz <= 3; dz++) {
                set(w, new BlockPos(dx, 64, 59 + dz), ModBlocks.FRACTURED_STONE.getDefaultState());
                for (int h = 1; h <= 3; h++) set(w, new BlockPos(dx, 64 + h, 59 + dz), Blocks.AIR.getDefaultState());
            }
            for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) {
                set(w, HOME_ANCHOR.add(dx, -1, dz), Blocks.CRYING_OBSIDIAN.getDefaultState());
                for (int h = 0; h <= 7; h++) if (dx != 0 || dz != 0 || h > 0) set(w, HOME_ANCHOR.add(dx, h, dz), Blocks.AIR.getDefaultState());
            }
            set(w, HOME_ANCHOR, ModBlocks.RIFT_ANCHOR.getDefaultState().with(RiftAnchorBlock.OPEN, true));
            w.scheduleBlockTick(HOME_ANCHOR, ModBlocks.RIFT_ANCHOR, 2);
        }
        if (generated(w) || queued) return;
        queued = true;
        List<Runnable> jobs = buildJobs(w);
        RealityTear.LOG.info("Building the rest of the Fracture ({} parts)", jobs.size());
        final int[] i = {0};
        Scheduler.run(null, age -> {
            if (i[0] >= jobs.size()) {
                queued = false;
                RealityTear.LOG.info("The Fracture is ready");
                return true;
            }
            jobs.get(i[0]++).run();
            return false;
        });
    }

    private static List<Runnable> buildJobs(ServerWorld w) {
        List<Runnable> jobs = new ArrayList<>();
        Random r = new Random(SEED);
        // the four core islands
        for (int i = 0; i < 4; i++) {
            final int k = i;
            jobs.add(() -> coreIsland(w, k));
        }
        // stolen pieces of the Overworld
        jobs.add(() -> memoryIsland(w, new BlockPos(-36, 80, 42), SEED + 11));
        jobs.add(() -> memoryIsland(w, new BlockPos(44, 54, 40), SEED + 12));
        // lots of small broken islands
        for (int i = 0; i < 24; i++) {
            double a = r.nextDouble() * Math.PI * 2;
            double dist = 28 + r.nextDouble() * 92;
            int x = (int) (Math.cos(a) * dist), z = (int) (Math.sin(a) * dist);
            int y = 44 + r.nextInt(52);
            int rad = 3 + r.nextInt(5);
            long s = SEED + 100 + i;
            BlockPos c = new BlockPos(x, y, z);
            if (tooClose(c, rad)) continue;
            boolean tree = r.nextInt(3) == 0;
            jobs.add(() -> {
                island(w, c, rad, s, 1.0, false);
                if (tree) hangingTree(w, c, rad, new Random(s));
            });
        }
        // floating glitch shards
        for (int i = 0; i < 18; i++) {
            BlockPos c = new BlockPos(r.nextInt(220) - 110, 40 + r.nextInt(70), r.nextInt(220) - 110);
            if (tooClose(c, 3)) continue;
            long s = SEED + 300 + i;
            jobs.add(() -> shardCluster(w, c, new Random(s)));
        }
        // stepping stones: arrival -> heart -> every core island
        jobs.add(() -> path(w, ARRIVAL_CENTER, 11, HEART_CENTER, 19));
        for (int i = 0; i < 4; i++) {
            final int k = i;
            jobs.add(() -> path(w, HEART_CENTER, 19, CORE_ISLANDS[k], 11));
        }
        // the heart last: it is also the "everything is built" marker
        jobs.add(() -> heartIsland(w));
        return jobs;
    }

    private static boolean tooClose(BlockPos c, int rad) {
        if (c.getSquaredDistance(HEART_CENTER) < Math.pow(rad + 26, 2)) return true;
        if (c.getSquaredDistance(ARRIVAL_CENTER) < Math.pow(rad + 18, 2)) return true;
        for (BlockPos core : CORE_ISLANDS) if (c.getSquaredDistance(core) < Math.pow(rad + 18, 2)) return true;
        return false;
    }

    private static void set(ServerWorld w, BlockPos pos, BlockState st) {
        if (pos.getY() < w.getBottomY() + 1 || pos.getY() > 250) return;
        w.setBlockState(pos, st, FLAGS);
    }

    /** Smooth 2D value noise in 0..1. */
    private static double noise(double x, double z, long seed) {
        int x0 = (int) Math.floor(x), z0 = (int) Math.floor(z);
        double fx = x - x0, fz = z - z0;
        fx = fx * fx * (3 - 2 * fx);
        fz = fz * fz * (3 - 2 * fz);
        double a = hash(x0, z0, seed), b = hash(x0 + 1, z0, seed), c = hash(x0, z0 + 1, seed), d = hash(x0 + 1, z0 + 1, seed);
        return (a + (b - a) * fx) + ((c + (d - c) * fx) - (a + (b - a) * fx)) * fz;
    }

    private static double hash(int x, int z, long seed) {
        long h = seed ^ (x * 0x9E3779B97F4A7C15L) ^ (z * 0xC2B2AE3D27D4EB4FL);
        h ^= (h >>> 31);
        h *= 0xBF58476D1CE4E5B9L;
        h ^= (h >>> 29);
        return (h & 0xFFFFFF) / (double) 0xFFFFFF;
    }

    private static BlockState stone(Random r, int depthFromTop) {
        int n = r.nextInt(100);
        if (depthFromTop <= 1) {
            if (n < 6) return ModBlocks.GLITCH_BLOCK.getDefaultState();
            if (n < 10) return Blocks.CRYING_OBSIDIAN.getDefaultState();
            return ModBlocks.FRACTURED_STONE.getDefaultState();
        }
        if (n < 62) return ModBlocks.FRACTURED_STONE.getDefaultState();
        if (n < 78) return Blocks.OBSIDIAN.getDefaultState();
        if (n < 86) return Blocks.CRYING_OBSIDIAN.getDefaultState();
        if (n < 93) return Blocks.AMETHYST_BLOCK.getDefaultState();
        return Blocks.BLACKSTONE.getDefaultState();
    }

    /**
     * A floating island: a rough disc on top that narrows to a jagged point underneath.
     * {@code top} is the height of the top block in the middle.
     */
    public static void island(ServerWorld w, BlockPos top, int radius, long seed, double hills, boolean decorate) {
        Random r = new Random(seed);
        int reach = radius + 4;
        for (int dx = -reach; dx <= reach; dx++) {
            for (int dz = -reach; dz <= reach; dz++) {
                double n = noise((top.getX() + dx) * 0.18, (top.getZ() + dz) * 0.18, seed);
                double edge = radius * (0.78 + 0.42 * n);
                double d = Math.sqrt(dx * dx + dz * dz);
                if (d >= edge) continue;
                double f = 1 - d / edge;
                int y0 = top.getY() + (int) Math.round(f * f * 2.2 * hills * noise((top.getX() + dx) * 0.3, (top.getZ() + dz) * 0.3, seed + 7));
                double dn = noise((top.getX() + dx) * 0.25, (top.getZ() + dz) * 0.25, seed + 33);
                int depth = (int) Math.round(1 + Math.pow(f, 0.7) * radius * (0.6 + 0.8 * dn));
                for (int y = y0 - depth; y <= y0; y++) {
                    set(w, new BlockPos(top.getX() + dx, y, top.getZ() + dz), stone(r, y0 - y));
                }
                if (decorate && r.nextInt(100) < 4 && d < edge - 1) {
                    set(w, new BlockPos(top.getX() + dx, y0 + 1, top.getZ() + dz), Blocks.AMETHYST_CLUSTER.getDefaultState());
                }
                if (decorate && r.nextInt(220) == 0 && d < edge - 2) {
                    int h = 2 + r.nextInt(3);
                    for (int k = 1; k <= h; k++) set(w, new BlockPos(top.getX() + dx, y0 + k, top.getZ() + dz),
                            (k == h ? ModBlocks.GLITCH_BLOCK : Blocks.CRYING_OBSIDIAN).getDefaultState());
                }
            }
        }
    }

    /** A tree growing upside down from the bottom of an island. */
    private static void hangingTree(ServerWorld w, BlockPos top, int radius, Random r) {
        int x = top.getX() + r.nextInt(3) - 1, z = top.getZ() + r.nextInt(3) - 1;
        int y = top.getY();
        while (y > top.getY() - radius * 3 && !w.getBlockState(new BlockPos(x, y, z)).isAir()) y--;
        int len = 4 + r.nextInt(3);
        BlockState log = Blocks.PALE_OAK_LOG.getDefaultState();
        BlockState leaves = Blocks.PALE_OAK_LEAVES.getDefaultState().with(LeavesBlock.PERSISTENT, true);
        for (int k = 0; k < len; k++) set(w, new BlockPos(x, y - k, z), log);
        BlockPos crown = new BlockPos(x, y - len, z);
        for (int dx = -2; dx <= 2; dx++) for (int dy = -2; dy <= 1; dy++) for (int dz = -2; dz <= 2; dz++) {
            if (dx * dx + dy * dy + dz * dz > 5 + r.nextInt(2)) continue;
            BlockPos lp = crown.add(dx, dy, dz);
            if (w.getBlockState(lp).isAir()) set(w, lp, leaves);
        }
        set(w, crown, log);
    }

    /** A chunk of the Overworld that got pulled through: grass, flowers, a tree, a broken wall. */
    private static void memoryIsland(ServerWorld w, BlockPos top, long seed) {
        Random r = new Random(seed);
        island(w, top, 7, seed, 0.6, false);
        for (int dx = -9; dx <= 9; dx++) for (int dz = -9; dz <= 9; dz++) {
            for (int y = top.getY() + 3; y >= top.getY() - 3; y--) {
                BlockPos p = top.add(dx, y - top.getY(), dz);
                BlockState st = w.getBlockState(p);
                if (st.isAir()) continue;
                if (w.getBlockState(p.up()).isAir()) {
                    set(w, p, Blocks.GRASS_BLOCK.getDefaultState());
                    set(w, p.down(), Blocks.DIRT.getDefaultState());
                    int f = r.nextInt(14);
                    if (f == 0) set(w, p.up(), Blocks.POPPY.getDefaultState());
                    else if (f == 1) set(w, p.up(), Blocks.DANDELION.getDefaultState());
                    else if (f < 5) set(w, p.up(), Blocks.SHORT_GRASS.getDefaultState());
                }
                break;
            }
        }
        // an ordinary oak tree... far from home
        BlockPos base = top.add(2, 1, -1);
        while (w.getBlockState(base).isAir() && base.getY() > top.getY() - 3) base = base.down();
        base = base.up();
        for (int k = 0; k < 5; k++) set(w, base.up(k), Blocks.OAK_LOG.getDefaultState());
        BlockState leaves = Blocks.OAK_LEAVES.getDefaultState().with(LeavesBlock.PERSISTENT, true);
        for (int dx = -2; dx <= 2; dx++) for (int dy = 3; dy <= 6; dy++) for (int dz = -2; dz <= 2; dz++) {
            if (Math.abs(dx) + Math.abs(dz) + Math.max(0, dy - 5) * 2 > 3) continue;
            BlockPos lp = base.add(dx, dy, dz);
            if (w.getBlockState(lp).isAir()) set(w, lp, leaves);
        }
        // a broken cobblestone wall, half of it missing
        for (int k = -3; k <= 1; k++) {
            int h = 1 + r.nextInt(3);
            BlockPos wp = top.add(k, 1, 3);
            while (w.getBlockState(wp).isAir() && wp.getY() > top.getY() - 3) wp = wp.down();
            for (int y = 1; y <= h; y++) set(w, wp.up(y), (r.nextBoolean() ? Blocks.COBBLESTONE : Blocks.MOSSY_COBBLESTONE).getDefaultState());
        }
    }

    private static void shardCluster(ServerWorld w, BlockPos c, Random r) {
        int n = 4 + r.nextInt(6);
        for (int i = 0; i < n; i++) {
            BlockPos p = c.add(r.nextInt(5) - 2, r.nextInt(5) - 2, r.nextInt(5) - 2);
            set(w, p, (r.nextInt(3) == 0 ? Blocks.AMETHYST_BLOCK : ModBlocks.GLITCH_BLOCK).getDefaultState());
        }
    }

    /** Glowing 2x2 stepping stones between two islands, easy jumps all the way. */
    private static void path(ServerWorld w, BlockPos from, int fromR, BlockPos to, int toR) {
        Vec3d a = Vec3d.ofCenter(from), b = Vec3d.ofCenter(to);
        Vec3d flat = new Vec3d(b.x - a.x, 0, b.z - a.z);
        double len = flat.length();
        Vec3d dir = flat.normalize();
        double start = fromR - 2, end = len - toR + 2;
        int steps = Math.max(1, (int) Math.ceil((end - start) / 3.0));
        for (int i = 0; i <= steps; i++) {
            double t = start + (end - start) * i / steps;
            double f = t / len;
            int y = (int) Math.round(from.getY() + (to.getY() - from.getY()) * f);
            int x = (int) Math.floor(a.x + dir.x * t), z = (int) Math.floor(a.z + dir.z * t);
            BlockState st = (i % 2 == 0 ? ModBlocks.GLITCH_BLOCK : ModBlocks.FRACTURED_STONE).getDefaultState();
            // only over the void: no stones sitting on top of an island
            boolean overLand = false;
            for (int dy = 0; dy <= 8 && !overLand; dy++) {
                if (!w.getBlockState(new BlockPos(x, y - dy, z)).isAir() || !w.getBlockState(new BlockPos(x + 1, y - dy, z + 1)).isAir()) overLand = true;
            }
            if (overLand) continue;
            for (int dx = 0; dx <= 1; dx++) for (int dz = 0; dz <= 1; dz++) {
                BlockPos p = new BlockPos(x + dx, y, z + dz);
                if (w.getBlockState(p).isAir()) set(w, p, st);
                for (int h = 1; h <= 2; h++) {
                    BlockState above = w.getBlockState(p.up(h));
                    if (above.isOf(Blocks.AMETHYST_CLUSTER)) set(w, p.up(h), Blocks.AIR.getDefaultState());
                }
            }
        }
    }

    private static void coreIsland(ServerWorld w, int i) {
        BlockPos c = CORE_ISLANDS[i];
        island(w, c, 11, SEED + 50 + i, 0.0, true);
        // a ring of broken pillars
        for (int k = 0; k < 6; k++) {
            double a = k * Math.PI / 3 + i;
            BlockPos base = c.add((int) Math.round(Math.cos(a) * 6), 1, (int) Math.round(Math.sin(a) * 6));
            int h = 2 + (k * 7 + i) % 4;
            for (int y = 0; y < h; y++) set(w, base.up(y), (y == h - 1 ? ModBlocks.GLITCH_BLOCK : Blocks.CRYING_OBSIDIAN).getDefaultState());
        }
        for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) {
            set(w, c.add(dx, 0, dz), (Math.abs(dx) == 2 || Math.abs(dz) == 2 ? Blocks.CRYING_OBSIDIAN : Blocks.POLISHED_BLACKSTONE).getDefaultState());
            for (int h = 1; h <= 3; h++) set(w, c.add(dx, h, dz), Blocks.AIR.getDefaultState());
        }
        set(w, pedestal(i), ModBlocks.CORE_PEDESTAL.getDefaultState().with(CorePedestalBlock.HAS_CORE, true));
    }

    private static void heartIsland(ServerWorld w) {
        BlockPos c = HEART_CENTER;
        island(w, c, 19, SEED + 1, 0.0, true);
        // stepped dais
        for (int dx = -6; dx <= 6; dx++) for (int dz = -6; dz <= 6; dz++) {
            double d = Math.sqrt(dx * dx + dz * dz);
            if (d > 6.4) continue;
            set(w, c.add(dx, 0, dz), (d > 5.4 ? Blocks.CRYING_OBSIDIAN : Blocks.POLISHED_BLACKSTONE).getDefaultState());
            for (int h = 1; h <= 12; h++) set(w, c.add(dx, h, dz), Blocks.AIR.getDefaultState());
            if (d <= 4.4) set(w, c.add(dx, 1, dz), (d > 3.5 ? Blocks.AMETHYST_BLOCK : Blocks.POLISHED_BLACKSTONE).getDefaultState());
            if (d <= 2.4) set(w, c.add(dx, 2, dz), (d > 1.5 ? ModBlocks.GLITCH_BLOCK : Blocks.CRYING_OBSIDIAN).getDefaultState());
        }
        // eight tall glitch pillars around the heart
        for (int k = 0; k < 8; k++) {
            double a = k * Math.PI / 4;
            BlockPos base = c.add((int) Math.round(Math.cos(a) * 11), 1, (int) Math.round(Math.sin(a) * 11));
            int h = 6 + (k % 3) * 2;
            for (int y = 0; y < h; y++) set(w, base.up(y), (y % 3 == 2 ? ModBlocks.GLITCH_BLOCK : Blocks.OBSIDIAN).getDefaultState());
            set(w, base.up(h), Blocks.AMETHYST_CLUSTER.getDefaultState());
        }
        set(w, HEART, ModBlocks.SEAM_HEART.getDefaultState());
        w.scheduleBlockTick(HEART, ModBlocks.SEAM_HEART, 2);
    }

    // ------------------------------------------------------------------ gameplay

    /** Where the Seam Lens should point: the nearest pedestal that still has a core, else the heart. */
    public static BlockPos nextGoal(ServerWorld w, ServerPlayerEntity p) {
        BlockPos best = null;
        double bestD = Double.MAX_VALUE;
        boolean carrying = false;
        for (int k = 0; k < p.getInventory().size(); k++) if (p.getInventory().getStack(k).isOf(ModItems.SEAM_CORE)) carrying = true;
        for (int i = 0; i < 4; i++) {
            BlockPos ped = pedestal(i);
            BlockState st = w.getBlockState(ped);
            if (st.isOf(ModBlocks.CORE_PEDESTAL) && st.get(CorePedestalBlock.HAS_CORE)) {
                double d = ped.getSquaredDistance(p.getBlockPos());
                if (d < bestD) {
                    bestD = d;
                    best = ped;
                }
            }
        }
        if (best == null || (carrying && w.getBlockState(HEART).isOf(ModBlocks.SEAM_HEART) && bestD > HEART.getSquaredDistance(p.getBlockPos()) * 4)) {
            return HEART;
        }
        return best;
    }

    /** Taking a Seam Core out of its pedestal: the Fracture fights back. */
    public static void takeCore(ServerPlayerEntity p, ServerWorld w, BlockPos pos, BlockState state) {
        w.setBlockState(pos, state.with(CorePedestalBlock.HAS_CORE, false));
        p.getInventory().offerOrDrop(new ItemStack(ModItems.SEAM_CORE));
        Vec3d c = Vec3d.ofCenter(pos).add(0, 0.8, 0);
        Fx.sound(w, c, SoundEvents.BLOCK_BEACON_DEACTIVATE, 1.5f, 0.6f);
        Fx.sound(w, c, SoundEvents.BLOCK_SCULK_SHRIEKER_SHRIEK, 1.5f, 0.8f);
        Fx.p(w, ParticleTypes.REVERSE_PORTAL, c, 80, 0.5, 0.6);
        Fx.shockwave(null, w, ParticleTypes.END_ROD, c, 9, 10, 50);
        Net.screen(p, Net.GLITCH, 20, 0.6f);
        Fx.boom(w, c, 1.8f, 30);
        Advancements.grant(p, "seam_core");
        Story.actionbar(p, "You pulled out a stitch. The Fracture noticed.", 0xFF6BD6);
        // guardians tear themselves out of the air
        Scheduler.later(null, 30, () -> {
            for (int i = 0; i < 5; i++) {
                double a = i * Math.PI * 2 / 5;
                Vec3d at = c.add(Math.cos(a) * 5, i < 3 ? 2.5 : 0.5, Math.sin(a) * 5);
                Fx.p(w, ParticleTypes.REVERSE_PORTAL, at, 40, 0.3, 0.6, 0.3, 0.2);
                Fx.sound(w, at, SoundEvents.ENTITY_ENDERMAN_TELEPORT, 1f, 0.5f);
                MobEntity m = i < 3 ? EntityType.VEX.create(w, SpawnReason.EVENT) : EntityType.ZOMBIE.create(w, SpawnReason.EVENT);
                if (m == null) continue;
                m.refreshPositionAndAngles(at.x, at.y, at.z, 0f, 0f);
                if (i < 3) {
                    m.setCustomName(Text.literal("Glitch Wraith").withColor(0xB04DFF));
                } else {
                    m.setCustomName(Text.literal("Hollow Echo").withColor(0x777777));
                    m.equipStack(EquipmentSlot.HEAD, new ItemStack(Items.BLACK_STAINED_GLASS));
                    m.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED, 20 * 600, 0, false, false, false));
                }
                m.setPersistent();
                m.setTarget(p);
                w.spawnEntity(m);
            }
        });
        int left = 0;
        for (int i = 0; i < 4; i++) {
            BlockState st = w.getBlockState(pedestal(i));
            if (st.isOf(ModBlocks.CORE_PEDESTAL) && st.get(CorePedestalBlock.HAS_CORE)) left++;
        }
        if (left == 0) Story.next(p, "That was the last one. Bring the Seam Cores to the Seam Heart in the middle of the Fracture.");
        else Story.next(p, left + " Seam Core" + (left == 1 ? "" : "s") + " left out there.");
    }

    /** Falling into the void here doesn't kill you: the Fracture spits you back out. */
    public static void voidRescue(ServerPlayerEntity p) {
        if (!(p.getEntityWorld() instanceof ServerWorld w) || w.getRegistryKey() != WORLD) return;
        if (p.getY() > 12 || p.isSpectator()) return;
        p.teleport(w, ARRIVAL_POS.x, ARRIVAL_POS.y, ARRIVAL_POS.z, java.util.Set.of(), 180f, 5f, false);
        p.fallDistance = 0;
        p.setVelocity(0, 0, 0);
        p.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOW_FALLING, 60, 0, false, false, false));
        p.damage(w, w.getDamageSources().magic(), 4f);
        Net.screen(p, Net.GLITCH, 20, 0.8f);
        Net.screen(p, Net.FLASH_PURPLE, 20, 0.7f);
        Fx.sound(w, ARRIVAL_POS, SoundEvents.ENTITY_ENDERMAN_TELEPORT, 1f, 0.5f);
        Story.actionbar(p, "The Fracture spits you back out. That stung.", 0xFF6BD6);
    }

    public static void clear() {
        queued = false;
    }
}
