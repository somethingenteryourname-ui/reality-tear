package dev.realitytear.fx;

import dev.realitytear.mixin.BlockDisplayInvoker;
import dev.realitytear.mixin.DisplayEntityInvoker;
import dev.realitytear.mixin.ItemDisplayInvoker;
import dev.realitytear.util.Scheduler;
import net.minecraft.block.BlockState;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.CustomModelDataComponent;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.decoration.Brightness;
import net.minecraft.entity.decoration.DisplayEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemDisplayContext;
import net.minecraft.item.ItemStack;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.AffineTransformation;
import net.minecraft.util.math.Vec3d;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 3D effects built from display entities that show the mod's own textures: the tear itself, glows,
 * shockwave rings, beams and floating debris. They are drawn by vanilla, full-bright and smoothly animated.
 * Short effects remove themselves. Long-lived ones (open tears) are owned by {@code Portals}.
 * Anything left behind by a crash or a quit is deleted as soon as it loads again.
 */
public final class Vfx {

    public static final String TAG = "realitytear_fx";

    public enum Sprite {
        CRACK, FLARE, RING, BEAM, GLINT;

        public Item item() {
            return FxItems.get(this);
        }
    }

    private static final Map<DisplayEntity, Long> EXPIRES = new HashMap<>();
    /** Effects that stay until something kills them (open tears). */
    private static final Set<DisplayEntity> KEEP = new HashSet<>();
    private static long tick;

    private Vfx() {
    }

    // ------------------------------------------------------------------ spawning

    private static void setup(ServerWorld w, DisplayEntity d, Vec3d pos, DisplayEntity.BillboardMode mode, int life) {
        DisplayEntityInvoker inv = (DisplayEntityInvoker) d;
        d.refreshPositionAndAngles(pos.x, pos.y, pos.z, 0f, 0f);
        inv.rt$setBillboardMode(mode);
        inv.rt$setBrightness(new Brightness(15, 15));
        inv.rt$setViewRange(8f);
        inv.rt$setShadowRadius(0f);
        inv.rt$setTeleportDuration(3);
        d.addCommandTag(TAG);
        // register BEFORE spawning: the load event deletes any tagged effect it doesn't know about
        if (life > 0) EXPIRES.put(d, tick + life);
        else KEEP.add(d);
        if (!w.spawnEntity(d)) {
            EXPIRES.remove(d);
            KEEP.remove(d);
        }
    }

    /** A glowing textured sprite tinted {@code rgb}. {@code life <= 0} keeps it until {@link #kill}. */
    public static DisplayEntity.ItemDisplayEntity sprite(ServerWorld w, Vec3d pos, Sprite sprite, int rgb,
                                                        DisplayEntity.BillboardMode mode, Vector3f scale, Quaternionf rot, int life) {
        DisplayEntity.ItemDisplayEntity d = EntityType.ITEM_DISPLAY.create(w, SpawnReason.TRIGGERED);
        if (d == null) return null;
        ItemStack stack = new ItemStack(sprite.item());
        stack.set(DataComponentTypes.CUSTOM_MODEL_DATA,
                new CustomModelDataComponent(List.of(), List.of(), List.of(), List.of(0xFF000000 | (rgb & 0xFFFFFF))));
        ItemDisplayInvoker inv = (ItemDisplayInvoker) d;
        inv.rt$setItemStack(stack);
        inv.rt$setItemDisplayContext(ItemDisplayContext.NONE);
        set(d, new Vector3f(), rot, scale, 0);
        setup(w, d, pos, mode, life);
        return d;
    }

    /** A camera-facing glow. */
    public static DisplayEntity.ItemDisplayEntity glow(ServerWorld w, Vec3d pos, Sprite sprite, int rgb, float scale, int life) {
        return sprite(w, pos, sprite, rgb, DisplayEntity.BillboardMode.CENTER, new Vector3f(scale), new Quaternionf(), life);
    }

    /** A tear standing upright and always turning to face whoever looks at it. */
    public static DisplayEntity.ItemDisplayEntity tear(ServerWorld w, Vec3d pos, int rgb, float width, float height, int life) {
        return sprite(w, pos, Sprite.CRACK, rgb, DisplayEntity.BillboardMode.VERTICAL, new Vector3f(width, height, 1f), new Quaternionf(), life);
    }

    /** A flat ring lying on the ground. */
    public static DisplayEntity.ItemDisplayEntity groundRing(ServerWorld w, Vec3d pos, int rgb, float scale, int life) {
        return sprite(w, pos, Sprite.RING, rgb, DisplayEntity.BillboardMode.FIXED, new Vector3f(scale),
                new Quaternionf().rotationX((float) (-Math.PI / 2)), life);
    }

    /** An item shown as a big floating 3D object (a shard, a core...). */
    public static DisplayEntity.ItemDisplayEntity item(ServerWorld w, Vec3d pos, ItemStack stack, float scale, int life) {
        DisplayEntity.ItemDisplayEntity d = EntityType.ITEM_DISPLAY.create(w, SpawnReason.TRIGGERED);
        if (d == null) return null;
        ItemDisplayInvoker inv = (ItemDisplayInvoker) d;
        inv.rt$setItemStack(stack.copy());
        inv.rt$setItemDisplayContext(ItemDisplayContext.FIXED);
        set(d, new Vector3f(), new Quaternionf(), new Vector3f(scale), 0);
        setup(w, d, pos, DisplayEntity.BillboardMode.FIXED, life);
        return d;
    }

    /** A real block shown at any size and rotation (floating debris). */
    public static DisplayEntity.BlockDisplayEntity block(ServerWorld w, Vec3d pos, BlockState state, float scale, int life) {
        DisplayEntity.BlockDisplayEntity d = EntityType.BLOCK_DISPLAY.create(w, SpawnReason.TRIGGERED);
        if (d == null) return null;
        ((BlockDisplayInvoker) d).rt$setBlockState(state);
        // block displays grow from a corner: center them on the position
        set(d, new Vector3f(-scale / 2f), new Quaternionf(), new Vector3f(scale), 0);
        setup(w, d, pos, DisplayEntity.BillboardMode.FIXED, life);
        return d;
    }

    // ------------------------------------------------------------------ animating

    /** Sets the shape now, or smoothly over {@code ticks}. */
    public static void set(DisplayEntity d, Vector3f translation, Quaternionf rotation, Vector3f scale, int ticks) {
        if (d == null) return;
        DisplayEntityInvoker inv = (DisplayEntityInvoker) d;
        inv.rt$setTransformation(new AffineTransformation(translation, rotation, scale, new Quaternionf()));
        inv.rt$setInterpolationDuration(Math.max(0, ticks));
        inv.rt$setStartInterpolation(0);
    }

    public static void scaleTo(DisplayEntity d, float scale, int ticks) {
        set(d, new Vector3f(), new Quaternionf(), new Vector3f(scale), ticks);
    }

    public static void scaleTo(DisplayEntity d, Vector3f scale, Quaternionf rot, int ticks) {
        set(d, new Vector3f(), rot, scale, ticks);
    }

    /** Block displays: keep them centered while scaling/rotating. */
    public static void blockTo(DisplayEntity d, float scale, Quaternionf rot, int ticks) {
        if (d == null) return;
        Vector3f half = new Vector3f(-scale / 2f);
        Vector3f t = rot.transform(half, new Vector3f());
        set(d, t, rot, new Vector3f(scale), ticks);
    }

    /** Spawned shapes can't animate on their first tick, so animations start one tick later. */
    public static void next(Entity owner, Runnable r) {
        Scheduler.later(owner, 1, r);
    }

    /** Grow a camera-facing sprite from its spawn size to {@code to}, hold, then shrink away. */
    public static void pulse(Entity owner, DisplayEntity d, float to, int grow, int hold, int shrink) {
        if (d == null) return;
        next(owner, () -> scaleTo(d, to, grow));
        if (shrink > 0) Scheduler.later(owner, 1 + grow + hold, () -> scaleTo(d, 0.01f, shrink));
    }

    public static void moveTo(DisplayEntity d, Vec3d pos) {
        if (d == null || d.isRemoved()) return;
        d.refreshPositionAfterTeleport(pos);
    }

    public static void kill(DisplayEntity d) {
        if (d == null) return;
        EXPIRES.remove(d);
        KEEP.remove(d);
        if (!d.isRemoved()) d.discard();
    }

    public static void killAll(List<? extends DisplayEntity> list) {
        if (list == null) return;
        for (DisplayEntity d : list) kill(d);
    }

    public static boolean alive(DisplayEntity d) {
        return d != null && !d.isRemoved();
    }

    // ------------------------------------------------------------------ lifecycle

    public static void tick() {
        tick++;
        List<DisplayEntity> done = new ArrayList<>();
        for (Map.Entry<DisplayEntity, Long> e : EXPIRES.entrySet()) {
            if (e.getKey().isRemoved() || e.getValue() <= tick) done.add(e.getKey());
        }
        for (DisplayEntity d : done) kill(d);
        KEEP.removeIf(Entity::isRemoved);
    }

    /** Effects left behind by a crash/quit get deleted as soon as their chunk loads. */
    public static void onEntityLoad(Entity entity) {
        if (entity instanceof DisplayEntity d && d.getCommandTags().contains(TAG)
                && !EXPIRES.containsKey(d) && !KEEP.contains(d)) {
            d.discard();
        }
    }

    public static void clearAll() {
        for (DisplayEntity d : new ArrayList<>(EXPIRES.keySet())) {
            if (!d.isRemoved()) d.discard();
        }
        for (DisplayEntity d : new ArrayList<>(KEEP)) {
            if (!d.isRemoved()) d.discard();
        }
        EXPIRES.clear();
        KEEP.clear();
    }
}
