package dev.realitytear.ritual;

import dev.realitytear.block.ModBlocks;
import dev.realitytear.block.RiftAnchorBlock;
import dev.realitytear.block.SeamPylonBlock;
import dev.realitytear.data.TearData;
import dev.realitytear.fx.Vfx;
import dev.realitytear.item.ModItems;
import dev.realitytear.net.Net;
import dev.realitytear.story.Advancements;
import dev.realitytear.story.Story;
import dev.realitytear.util.Fx;
import dev.realitytear.util.Scheduler;
import dev.realitytear.world.Fracture;
import net.minecraft.block.BlockState;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LightningEntity;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.decoration.DisplayEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Act 3: rebuilding the tear. Rift Anchor + 4 Seam Pylons near the Reality Scar + a Tear Key.
 * The pylons light up one by one, beams lock onto the anchor, lightning hits, the sky dims, and
 * the seam is ripped open above the anchor for good.
 */
public final class AnchorRitual {

    public static final int SCAR_RANGE = 16;
    public static final int PYLON_RANGE = 6;

    private static final Set<Long> RUNNING = new HashSet<>();

    private AnchorRitual() {
    }

    public static List<BlockPos> findPylons(ServerWorld w, BlockPos anchor) {
        List<BlockPos> out = new ArrayList<>();
        for (BlockPos bp : BlockPos.iterate(anchor.add(-PYLON_RANGE, -2, -PYLON_RANGE), anchor.add(PYLON_RANGE, 2, PYLON_RANGE))) {
            if (w.getBlockState(bp).isOf(ModBlocks.SEAM_PYLON)) out.add(bp.toImmutable());
        }
        return out;
    }

    public static BlockPos findScar(ServerWorld w, BlockPos anchor) {
        BlockPos best = null;
        double bestD = Double.MAX_VALUE;
        for (BlockPos bp : BlockPos.iterate(anchor.add(-SCAR_RANGE, -8, -SCAR_RANGE), anchor.add(SCAR_RANGE, 8, SCAR_RANGE))) {
            if (w.getBlockState(bp).isOf(ModBlocks.REALITY_SCAR)) {
                double d = bp.getSquaredDistance(anchor);
                if (d < bestD) {
                    bestD = d;
                    best = bp.toImmutable();
                }
            }
        }
        return best;
    }

    private static boolean roomAbove(ServerWorld w, BlockPos anchor) {
        for (int h = 1; h <= 6; h++) {
            if (!w.getBlockState(anchor.up(h)).isReplaceable()) return false;
        }
        return true;
    }

    /** Right-click with an empty hand: say what's still missing. */
    public static void describe(ServerPlayerEntity p, ServerWorld w, BlockPos pos, BlockState state) {
        if (state.get(RiftAnchorBlock.OPEN)) {
            Story.actionbar(p, w.getRegistryKey() == Fracture.WORLD ? "The way home. Step into the tear."
                    : "The seam is open. Step into the tear to cross over.", 0xD7A6FF);
            return;
        }
        int pylons = findPylons(w, pos).size();
        boolean scar = w.getRegistryKey() == Fracture.WORLD || findScar(w, pos) != null;
        String s = "Rift Anchor:  Reality Scar nearby " + (scar ? "✔" : "✘")
                + "   Seam Pylons " + Math.min(4, pylons) + "/4 " + (pylons >= 4 ? "✔" : "✘")
                + "   Room above " + (roomAbove(w, pos) ? "✔" : "✘")
                + "   then use a Tear Key";
        Story.actionbar(p, s, 0xD7A6FF);
        if (pylons < 4) {
            // show where pylons could go
            Vec3d c = Vec3d.ofCenter(pos);
            for (int i = 0; i < 4; i++) {
                double a = i * Math.PI / 2 + Math.PI / 4;
                Fx.p(w, Fx.dust(Fx.CYAN, 1.3f), c.add(Math.cos(a) * 3.5, 0.2, Math.sin(a) * 3.5), 8, 0.15, 0);
            }
        }
    }

    public static boolean start(ServerPlayerEntity p, ServerWorld w, BlockPos anchor, ItemStack key) {
        BlockState state = w.getBlockState(anchor);
        if (state.get(RiftAnchorBlock.OPEN)) {
            Story.actionbar(p, "The seam is already open here.", 0xD7A6FF);
            return false;
        }
        if (RUNNING.contains(anchor.asLong())) return false;
        List<BlockPos> pylons = findPylons(w, anchor);
        BlockPos scar = findScar(w, anchor);
        if (scar == null || pylons.size() < 4 || !roomAbove(w, anchor)) {
            describe(p, w, anchor, state);
            Fx.sound(w, Vec3d.ofCenter(anchor), SoundEvents.BLOCK_RESPAWN_ANCHOR_DEPLETE, 1f, 1.2f);
            if (scar == null) Story.thought(p, "The anchor has nothing to grip. It has to be within 16 blocks of the Reality Scar.");
            else if (pylons.size() < 4) Story.thought(p, "The seam would just slip away. It needs 4 Seam Pylons within 6 blocks of the anchor.");
            else Story.thought(p, "There's no room for the tear. Clear 6 blocks of space above the anchor.");
            return false;
        }
        if (!p.getAbilities().creativeMode) key.decrement(1);
        run(p, w, anchor, pylons.subList(0, 4), scar);
        return true;
    }

    /** The cutscene. Also used by the visual test. */
    public static void run(ServerPlayerEntity p, ServerWorld w, BlockPos anchor, List<BlockPos> pylons, BlockPos scar) {
        RUNNING.add(anchor.asLong());
        Vec3d top = Vec3d.ofCenter(anchor).add(0, 0.6, 0);
        Vec3d mid = Vec3d.ofBottomCenter(anchor).add(0, 3.7, 0);
        List<DisplayEntity> shapes = new ArrayList<>();
        final DisplayEntity[] crystal = new DisplayEntity[1];
        final DisplayEntity[] halo = new DisplayEntity[1];
        final DisplayEntity[] crack = new DisplayEntity[1];

        Story.actionbar(p, "The key turns. Something on the other side turns with it.", 0xD7A6FF);
        Fx.sound(w, top, SoundEvents.BLOCK_END_PORTAL_FRAME_FILL, 1.5f, 0.6f);
        Fx.sound(w, top, SoundEvents.BLOCK_BEACON_ACTIVATE, 1.5f, 0.5f);

        Scheduler.run(null, age -> {
            if (!w.getBlockState(anchor).isOf(ModBlocks.RIFT_ANCHOR)) {
                Vfx.killAll(shapes);
                RUNNING.remove(anchor.asLong());
                return true;
            }
            // ---- t=10..90: pylons light up one at a time, beams lock onto the anchor
            for (int i = 0; i < pylons.size(); i++) {
                BlockPos py = pylons.get(i);
                Vec3d pt = Vec3d.ofCenter(py).add(0, 0.6, 0);
                int on = 10 + i * 20;
                if (age == on) {
                    BlockState ps = w.getBlockState(py);
                    if (ps.isOf(ModBlocks.SEAM_PYLON)) w.setBlockState(py, ps.with(SeamPylonBlock.LIT, true));
                    DisplayEntity g = Vfx.glow(w, pt, Vfx.Sprite.FLARE, Fx.CYAN, 0.2f, 300 - on);
                    if (g != null) {
                        shapes.add(g);
                        Vfx.next(null, () -> Vfx.scaleTo(g, 1.6f, 6));
                    }
                    Fx.sound(w, pt, SoundEvents.BLOCK_RESPAWN_ANCHOR_CHARGE, 1.4f, 0.7f + i * 0.2f);
                    Fx.p(w, ParticleTypes.END_ROD, pt, 30, 0.2, 0.15);
                }
                if (age > on && age < 215 && age % 2 == 0) {
                    Fx.line(w, Fx.dust(Fx.CYAN, 0.9f), pt, top.add(0, 0.4, 0), 0.35, 1, 0.02);
                    if (age % 6 == 0) Fx.line(w, ParticleTypes.END_ROD, pt, top.add(0, 0.4, 0), 1.2, 1, 0.05);
                }
            }
            // ---- t=90: the sky dims, a crystal of the seam rises
            if (age == 90) {
                Net.screenNear(w, top, 48, Net.DARKEN, 160, 0.55f);
                Fx.sound(w, top, SoundEvents.ENTITY_ELDER_GUARDIAN_CURSE, 1.0f, 0.5f);
                crystal[0] = Vfx.item(w, top.add(0, 0.3, 0), new ItemStack(ModItems.RESONANT_SHARD), 0.4f, 140);
                halo[0] = Vfx.glow(w, top.add(0, 0.3, 0), Vfx.Sprite.FLARE, Fx.PURPLE, 0.5f, 140);
                if (crystal[0] != null) shapes.add(crystal[0]);
                if (halo[0] != null) shapes.add(halo[0]);
            }
            if (age > 90 && age < 200) {
                double f = (age - 90) / 110.0;
                Vec3d c = top.add(0, 0.3 + f * 2.8, 0);
                if (age % 4 == 0) {
                    Vfx.moveTo(crystal[0], c);
                    Vfx.moveTo(halo[0], c);
                    Vfx.set(crystal[0], new Vector3f(), new Quaternionf().rotationY((float) (age * 0.25)), new Vector3f((float) (0.9 + f * 1.4)), 4);
                    Vfx.scaleTo(halo[0], (float) (1.5 + f * 4), 4);
                }
                Fx.spiral(w, ParticleTypes.REVERSE_PORTAL, Vec3d.ofBottomCenter(anchor).add(0, 0.3, 0), 2.6 - f * 1.6, 5.5, 2, 10, age * 0.3);
                if (age % 3 == 0) Fx.implode(w, Fx.dust(Fx.PURPLE, 1.4f), c, 5, 6, 0.5);
                int beat = Math.max(4, 24 - (int) (f * 20));
                if (age % beat == 0) Fx.sound(w, c, SoundEvents.ENTITY_WARDEN_HEARTBEAT, 1.6f, 0.8f + (float) f);
                if (age % 20 == 0) {
                    Net.shake(w, c, (float) (0.5 + f * 2), 40);
                    Net.screenNear(w, c, 40, Net.GLITCH, 6, (float) (0.15 + f * 0.4));
                }
            }
            // cosmetic lightning on the pylons
            if (age == 110 || age == 135 || age == 160 || age == 185) {
                BlockPos py = pylons.get(((age - 110) / 25) % pylons.size());
                LightningEntity bolt = EntityType.LIGHTNING_BOLT.create(w, SpawnReason.TRIGGERED);
                if (bolt != null) {
                    bolt.refreshPositionAfterTeleport(Vec3d.ofBottomCenter(py).add(0, 1, 0));
                    bolt.setCosmetic(true);
                    w.spawnEntity(bolt);
                }
            }
            // ---- t=200: the seam is ripped open
            if (age == 200) {
                Vfx.kill(crystal[0]);
                Vfx.kill(halo[0]);
                crack[0] = Vfx.tear(w, mid, Fx.PURPLE, 0.05f, 0.5f, 40);
                if (crack[0] != null) shapes.add(crack[0]);
                Vfx.next(null, () -> Vfx.scaleTo(crack[0], new Vector3f(2.4f, 5.2f, 1f), new Quaternionf(), 10));
                Fx.sound(w, mid, SoundEvents.BLOCK_END_PORTAL_SPAWN, 2f, 0.6f);
                Fx.sound(w, mid, SoundEvents.ENTITY_WITHER_SPAWN, 1.2f, 0.8f);
                Fx.sound(w, mid, SoundEvents.ENTITY_GENERIC_EXPLODE, 1.5f, 0.5f);
                Net.screenNear(w, mid, 48, Net.FLASH_PURPLE, 26, 1f);
                Fx.boom(w, mid, 3.5f, 48);
                w.spawnParticles(ParticleTypes.EXPLOSION_EMITTER, mid.x, mid.y, mid.z, 1, 0, 0, 0, 0);
                Fx.shockwave(null, w, ParticleTypes.END_ROD, Vec3d.ofBottomCenter(anchor).add(0, 0.3, 0), 14, 14, 80);
                DisplayEntity ring = Vfx.groundRing(w, Vec3d.ofBottomCenter(anchor).add(0, 1.05, 0), Fx.PURPLE, 1f, 24);
                Vfx.next(null, () -> Vfx.scaleTo(ring, new Vector3f(22f), new Quaternionf().rotationX((float) (-Math.PI / 2)), 18));
                Fx.p(w, ParticleTypes.REVERSE_PORTAL, mid, 200, 1.0, 2.5, 1.0, 0.6);
            }
            // ---- t=225: it stays open
            if (age == 225) {
                Vfx.kill(crack[0]);
                w.setBlockState(anchor, w.getBlockState(anchor).with(RiftAnchorBlock.OPEN, true));
                Portals.tickAnchor(w, anchor);
                TearData.update(p, d -> d.atLeast(2));
                Advancements.grant(p, "rebuilt");
                Story.title(p, Text.literal("THE SEAM IS OPEN").styled(st -> st.withBold(true).withColor(0xB04DFF)),
                        Text.literal("Step through.").withColor(0xD7A6FF), 10, 70, 30);
            }
            if (age == 300) {
                Story.thought(p, "It's holding. The figure from the replay isn't there... but the grass on the other side is growing the wrong way.");
                Story.next(p, "Walk into the tear to cross into the Fracture. You can come back the same way.");
            }
            if (age >= 300) {
                Vfx.killAll(shapes);
                RUNNING.remove(anchor.asLong());
                return true;
            }
            return false;
        });
    }

    public static void clear() {
        RUNNING.clear();
    }
}
