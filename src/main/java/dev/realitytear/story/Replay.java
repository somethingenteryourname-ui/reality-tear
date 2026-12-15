package dev.realitytear.story;

import dev.realitytear.data.TearData;
import dev.realitytear.fx.Vfx;
import dev.realitytear.mixin.BlockDisplayInvoker;
import dev.realitytear.net.Net;
import dev.realitytear.util.Fx;
import dev.realitytear.util.Scheduler;
import net.minecraft.block.Blocks;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LightningEntity;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.decoration.DisplayEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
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
import java.util.List;

/**
 * "How It Happened": looking at the Reality Scar through the Seam Lens replays the tear as a ghostly
 * scene: lightning, the seam splitting, and a dark figure on the other side that looks just like you.
 */
public final class Replay {

    private Replay() {
    }

    /** A box made of a block display, turned by {@code yaw} radians (used for the shadow figure). */
    private static DisplayEntity.BlockDisplayEntity box(ServerWorld w, Vec3d center, net.minecraft.block.BlockState state,
                                                        float sx, float sy, float sz, float yaw) {
        DisplayEntity.BlockDisplayEntity d = Vfx.block(w, center, state, 1f, 400);
        if (d != null) {
            ((BlockDisplayInvoker) d).rt$setBlockState(state);
            Quaternionf rot = new Quaternionf().rotationY(yaw);
            Vector3f t = rot.transform(new Vector3f(-sx / 2, -sy / 2, -sz / 2), new Vector3f());
            Vfx.set(d, t, rot, new Vector3f(sx, sy, sz), 0);
        }
        return d;
    }

    /** Where each part of the figure goes, standing at {@code f} and facing {@code dir}. */
    private static Vec3d[] figureParts(Vec3d f, Vec3d dir) {
        Vec3d side = new Vec3d(dir.z, 0, -dir.x);
        Vec3d head = f.add(0, 1.65, 0);
        Vec3d eyeBase = head.add(dir.multiply(0.26)).add(0, 0.03, 0);
        return new Vec3d[]{head, f.add(0, 1.02, 0), f.add(0, 0.36, 0),
                eyeBase.add(side.multiply(0.11)), eyeBase.add(side.multiply(-0.11)),
                f.add(0, 1.0, 0).add(side.multiply(0.36)), f.add(0, 1.0, 0).add(side.multiply(-0.36))};
    }

    public static void start(ServerPlayerEntity p, BlockPos scar) {
        if (Story.busy(p)) return;
        ServerWorld w = (ServerWorld) p.getEntityWorld();
        boolean first = !TearData.get(p).knows("replay");
        Story.Vision v = Story.VISIONS.get("replay");
        Story.markBusy(p, true);

        Vec3d base = Vec3d.ofBottomCenter(scar).add(0, 1, 0);
        Vec3d mid = base.add(0, 2.9, 0);
        // the figure stands "behind" the tear, on the far side from the player
        Vec3d toPlayer = p.getEntityPos().subtract(base).multiply(1, 0, 1);
        if (toPlayer.lengthSquared() < 1e-3) toPlayer = new Vec3d(0, 0, 1);

        List<DisplayEntity> shapes = new ArrayList<>();
        final DisplayEntity[] tear = new DisplayEntity[1];
        final DisplayEntity[] figure = new DisplayEntity[7];
        final Vec3d toward = toPlayer.normalize();
        final float yaw = (float) Math.atan2(toward.x, toward.z);
        int total = first ? 330 : 170;

        Net.screen(p, Net.VISION, total, 1f);
        Net.screen(p, Net.GLITCH, 16, 0.5f);
        p.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, total, 3, false, false, false));
        Story.title(p, Text.literal(""), Text.literal("~ " + v.title() + " ~").styled(st -> st.withItalic(true).withColor(Story.VISION_COLOR)), 10, 60, 20);
        Fx.sound(w, mid, SoundEvents.AMBIENT_CAVE, 1.5f, 0.5f);

        Scheduler.run(p, age -> {
            // ---- t=20: lightning strikes the seam (just a picture of it)
            if (age == 20) {
                LightningEntity bolt = EntityType.LIGHTNING_BOLT.create(w, SpawnReason.TRIGGERED);
                if (bolt != null) {
                    bolt.refreshPositionAfterTeleport(base);
                    bolt.setCosmetic(true);
                    w.spawnEntity(bolt);
                }
                Net.screen(p, Net.FLASH_WHITE, 12, 0.7f);
            }
            // ---- t=30: the ghost of the tear splits open again
            if (age == 30) {
                tear[0] = Vfx.tear(w, mid, 0x9FE8FF, 0.05f, 0.3f, total - 20);
                if (tear[0] != null) shapes.add(tear[0]);
                Vfx.next(null, () -> Vfx.scaleTo(tear[0], new Vector3f(3.0f, 5.8f, 1f), new Quaternionf(), 30));
                Fx.sound(w, mid, SoundEvents.BLOCK_END_PORTAL_SPAWN, 0.8f, 1.3f);
            }
            if (age > 30 && age % 3 == 0) {
                Fx.p(w, Fx.dust(0x9FE8FF, 1.0f), mid, 3, 0.7, 2.0, 0.7, 0);
                Fx.p(w, ParticleTypes.REVERSE_PORTAL, mid, 2, 0.5, 2.0, 0.5, 0.02);
            }
            // ---- t=90: a figure on the other side. Black, with white eyes, and exactly your size.
            if (age == 90 && first) {
                Vec3d f = base.add(toward.multiply(0.3));
                Vec3d[] at = figureParts(f, toward);
                net.minecraft.block.BlockState black = Blocks.BLACK_CONCRETE.getDefaultState();
                net.minecraft.block.BlockState white = Blocks.WHITE_CONCRETE.getDefaultState();
                figure[0] = box(w, at[0], black, 0.5f, 0.5f, 0.5f, yaw);    // head
                figure[1] = box(w, at[1], black, 0.5f, 0.76f, 0.26f, yaw);  // body
                figure[2] = box(w, at[2], black, 0.46f, 0.72f, 0.24f, yaw); // legs
                figure[3] = box(w, at[3], white, 0.09f, 0.06f, 0.04f, yaw); // eyes
                figure[4] = box(w, at[4], white, 0.09f, 0.06f, 0.04f, yaw);
                figure[5] = box(w, at[5], black, 0.2f, 0.74f, 0.22f, yaw);  // arms
                figure[6] = box(w, at[6], black, 0.2f, 0.74f, 0.22f, yaw);
                for (DisplayEntity d : figure) if (d != null) shapes.add(d);
                Fx.sound(w, f, SoundEvents.ENTITY_ENDERMAN_STARE, 0.8f, 0.6f);
                Fx.p(w, ParticleTypes.SMOKE, f.add(0, 1, 0), 30, 0.3, 0.8, 0.3, 0.02);
                Net.screen(p, Net.GLITCH, 8, 0.3f);
            }
            // the figure slowly steps out toward you
            if (first && age > 90 && age < 260 && age % 10 == 0) {
                double step = (age - 90) / 170.0 * 1.5;
                Vec3d f = base.add(toward.multiply(0.3 + step));
                Vec3d[] at = figureParts(f, toward);
                for (int i = 0; i < figure.length; i++) {
                    if (figure[i] != null) Vfx.moveTo(figure[i], at[i]);
                }
                Fx.p(w, ParticleTypes.SMOKE, f.add(0, 0.2, 0), 3, 0.2, 0.1, 0.2, 0.01);
            }
            // it waves (one arm swings up and down)
            if (first && age > 150 && age < 250 && age % 10 == 0 && figure[5] != null) {
                Quaternionf rot = new Quaternionf().rotationY(yaw).rotateZ((age / 10) % 2 == 0 ? 2.6f : 2.1f);
                Vector3f t = rot.transform(new Vector3f(-0.1f, -0.06f, -0.11f), new Vector3f());
                Vfx.set(figure[5], t, rot, new Vector3f(0.2f, 0.74f, 0.22f), 10);
            }
            if (age % 30 == 0) Fx.sound(w, mid, SoundEvents.ENTITY_WARDEN_HEARTBEAT, 1f, 0.8f);
            // story lines
            if (first) {
                int gap = 45;
                if (age >= 40 && (age - 40) % gap == 0) {
                    int line = (age - 40) / gap;
                    if (line < v.lines().size()) Story.visionLine(p, v.lines().get(line));
                }
            } else if (age == 40) {
                Story.visionLine(p, "The lens shows the moment again. The figure is gone this time... or just hiding.");
            }
            // ---- the end: it snaps shut, like before
            if (age == total - 20) {
                Vfx.scaleTo(tear[0], new Vector3f(0.01f, 5f, 1f), new Quaternionf(), 3);
                Fx.sound(w, mid, SoundEvents.BLOCK_GLASS_BREAK, 1.5f, 0.6f);
                Net.screen(p, Net.FLASH_WHITE, 16, 0.8f);
                Fx.boom(w, mid, 1.5f, 20);
                for (DisplayEntity d : figure) Vfx.kill(d);
            }
            if (age >= total) {
                Vfx.killAll(shapes);
                Story.markBusy(p, false);
                if (first) Story.learn(p, "replay", v);
                else Story.next(p, v.next());
                return true;
            }
            return false;
        });
    }
}
