package dev.realitytear.ritual;

import dev.realitytear.block.ModBlocks;
import dev.realitytear.block.RiftAnchorBlock;
import dev.realitytear.fx.Vfx;
import dev.realitytear.util.Fx;
import net.minecraft.block.BlockState;
import net.minecraft.entity.decoration.DisplayEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Open tears that stay: above an open Rift Anchor (walk in to cross over) and the giant one above the
 * Seam Heart. Driven by the block's scheduled ticks, so they keep working after a reload.
 */
public final class Portals {

    private static final Map<String, List<DisplayEntity>> LIVE = new HashMap<>();
    public static final int ANCHOR_INTERVAL = 4;
    public static final int HEART_INTERVAL = 5;

    private Portals() {
    }

    private static String key(ServerWorld w, BlockPos pos) {
        return w.getRegistryKey().getValue() + "|" + pos.asLong();
    }

    private static boolean intact(List<DisplayEntity> list) {
        if (list == null || list.isEmpty()) return false;
        for (DisplayEntity d : list) if (!Vfx.alive(d)) return false;
        return true;
    }

    public static Vec3d tearCenter(BlockPos anchor) {
        return Vec3d.ofBottomCenter(anchor).add(0, 4.1, 0);
    }

    public static void tickAnchor(ServerWorld w, BlockPos pos) {
        BlockState st = w.getBlockState(pos);
        if (!st.isOf(ModBlocks.RIFT_ANCHOR) || !st.get(RiftAnchorBlock.OPEN)) {
            close(w, pos);
            return;
        }
        w.scheduleBlockTick(pos, ModBlocks.RIFT_ANCHOR, ANCHOR_INTERVAL);
        String k = key(w, pos);
        Vec3d mid = tearCenter(pos);
        long time = w.getTime();
        List<DisplayEntity> list = LIVE.get(k);
        if (!intact(list)) {
            if (list != null) Vfx.killAll(list);
            list = new ArrayList<>();
            DisplayEntity crack = Vfx.tear(w, mid, Fx.PURPLE, 3.4f, 6.2f, -1);
            DisplayEntity glow = Vfx.glow(w, mid, Vfx.Sprite.FLARE, Fx.VIOLET, 7.5f, -1);
            if (crack != null) list.add(crack);
            if (glow != null) list.add(glow);
            LIVE.put(k, list);
        }
        // breathe
        if (time % 40 < ANCHOR_INTERVAL && list.size() > 0) {
            boolean big = (time / 40) % 2 == 0;
            Vfx.scaleTo(list.get(0), new Vector3f(big ? 3.7f : 3.2f, big ? 6.0f : 6.5f, 1f), new Quaternionf(), 40);
            if (list.size() > 1) Vfx.scaleTo(list.get(1), big ? 8.2f : 7.0f, 40);
        }
        Fx.p(w, ParticleTypes.REVERSE_PORTAL, mid, 5, 0.6, 2.0, 0.6, 0.04);
        Fx.p(w, Fx.dust(Fx.PURPLE, 1.2f), mid, 2, 0.9, 2.3, 0.9, 0);
        if (time % 12 == 0) Fx.p(w, ParticleTypes.END_ROD, mid, 1, 0.4, 2.0, 0.4, 0.02);
        if (time % 80 < ANCHOR_INTERVAL) Fx.sound(w, mid, SoundEvents.BLOCK_PORTAL_AMBIENT, 0.7f, 0.6f);

        // anyone stepping into the tear crosses over
        Box inside = new Box(pos.getX() - 0.4, pos.getY() + 1, pos.getZ() - 0.4, pos.getX() + 1.4, pos.getY() + 7.0, pos.getZ() + 1.4);
        for (ServerPlayerEntity p : w.getEntitiesByClass(ServerPlayerEntity.class, inside, pl -> pl.isAlive() && !pl.isSpectator())) {
            Travel.enter(p, w, pos);
        }
    }

    public static void close(ServerWorld w, BlockPos pos) {
        List<DisplayEntity> list = LIVE.remove(key(w, pos));
        if (list != null) Vfx.killAll(list);
    }

    /** The giant tear above the Seam Heart, with one glowing orb for each core put in. */
    public static void tickHeart(ServerWorld w, BlockPos pos, int cores) {
        if (!w.getBlockState(pos).isOf(ModBlocks.SEAM_HEART)) {
            close(w, pos);
            return;
        }
        w.scheduleBlockTick(pos, ModBlocks.SEAM_HEART, HEART_INTERVAL);
        String k = key(w, pos);
        Vec3d mid = Vec3d.ofBottomCenter(pos).add(0, 8, 0);
        long time = w.getTime();
        List<DisplayEntity> list = LIVE.get(k);
        if (!intact(list) || list.size() != 2 + cores) {
            if (list != null) Vfx.killAll(list);
            list = new ArrayList<>();
            DisplayEntity crack = Vfx.tear(w, mid, 0xE0B0FF, 5.4f, 10.5f, -1);
            DisplayEntity glow = Vfx.glow(w, mid, Vfx.Sprite.FLARE, Fx.PURPLE, 10f, -1);
            if (crack != null) list.add(crack);
            if (glow != null) list.add(glow);
            for (int i = 0; i < cores; i++) {
                DisplayEntity orb = Vfx.glow(w, mid, Vfx.Sprite.GLINT, 0xFFF2B0, 1.8f, -1);
                if (orb != null) list.add(orb);
            }
            LIVE.put(k, list);
        }
        if (time % 60 < HEART_INTERVAL) {
            boolean big = (time / 60) % 2 == 0;
            Vfx.scaleTo(list.get(0), new Vector3f(big ? 5.8f : 5.0f, big ? 10.0f : 11.0f, 1f), new Quaternionf(), 60);
        }
        // orbs circle the tear
        for (int i = 2; i < list.size(); i++) {
            double a = time * 0.03 + (i - 2) * Math.PI / 2;
            Vfx.moveTo(list.get(i), Vec3d.ofBottomCenter(pos).add(Math.cos(a) * 3.2, 2.2 + Math.sin(time * 0.05 + i) * 0.3, Math.sin(a) * 3.2));
        }
        Fx.p(w, ParticleTypes.REVERSE_PORTAL, mid, 8, 1.0, 4.0, 1.0, 0.05);
        if (time % 10 == 0) Fx.p(w, ParticleTypes.END_ROD, mid, 2, 1.0, 4.0, 1.0, 0.03);
        if (time % 100 < HEART_INTERVAL) Fx.sound(w, mid, SoundEvents.BLOCK_BEACON_AMBIENT, 2f, 0.5f);
    }

    public static void clear() {
        for (List<DisplayEntity> l : LIVE.values()) Vfx.killAll(l);
        LIVE.clear();
    }
}
