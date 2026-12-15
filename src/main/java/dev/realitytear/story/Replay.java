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

    /** A box made of a block display (used for the shadow figure). */
    private static DisplayEntity.BlockDisplayEntity box(ServerWorld w, Vec3d center, float sx, float sy, float sz) {
        DisplayEntity.BlockDisplayEntity d = Vfx.block(w, center, Blocks.BLACK_CONCRETE.getDefaultState(), 1f, 400);
        if (d != null) {
            ((BlockDisplayInvoker) d).rt$setBlockState(Blocks.BLACK_CONCRETE.getDefaultState());
            Vfx.set(d, new Vector3f(-sx / 2, -sy / 2, -sz / 2), new Quaternionf(), new Vector3f(sx, sy, sz), 0);
        }
        return d;
    }

    public static void start(ServerPlayerEntity p, BlockPos scar) {
        if (Story.busy(p)) return;
        ServerWorld w = (ServerWorld) p.getEntityWorld();
        boolean first = !TearData.get(p).knows("replay");
        Story.Vision v = Story.VISIONS.get("replay");
        Story.markBusy(p, true);

        Vec3d base = Vec3d.ofBottomCenter(scar).add(0, 1, 0);
        Vec3d mid = base.add(0, 2.4, 0);
        // the figure stands "behind" the tear, on the far side from the player
        Vec3d toPlayer = p.getEntityPos().subtract(base).multiply(1, 0, 1);
        if (toPlayer.lengthSquared() < 1e-3) toPlayer = new Vec3d(0, 0, 1);
        Vec3d away = toPlayer.normalize().multiply(-1);

        List<DisplayEntity> shapes = new ArrayList<>();
        final DisplayEntity[] tear = new DisplayEntity[1];
        final DisplayEntity[] figure = new DisplayEntity[3];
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
                Vfx.next(null, () -> Vfx.scaleTo(tear[0], new Vector3f(2.0f, 4.6f, 1f), new Quaternionf(), 30));
                Fx.sound(w, mid, SoundEvents.BLOCK_END_PORTAL_SPAWN, 0.8f, 1.3f);
            }
            if (age > 30 && age % 3 == 0) {
                Fx.p(w, Fx.dust(0x9FE8FF, 1.0f), mid, 3, 0.7, 2.0, 0.7, 0);
                Fx.p(w, ParticleTypes.REVERSE_PORTAL, mid, 2, 0.5, 2.0, 0.5, 0.02);
            }
            // ---- t=90: a figure on the other side
            if (age == 90 && first) {
                Vec3d f = base.add(away.multiply(3.5));
                figure[0] = box(w, f.add(0, 1.65, 0), 0.5f, 0.5f, 0.5f);   // head
                figure[1] = box(w, f.add(0, 1.0, 0), 0.5f, 0.75f, 0.28f);  // body
                figure[2] = box(w, f.add(0, 0.35, 0), 0.42f, 0.7f, 0.25f); // legs
                for (DisplayEntity d : figure) if (d != null) shapes.add(d);
                Fx.sound(w, f, SoundEvents.ENTITY_ENDERMAN_STARE, 0.8f, 0.6f);
                Net.screen(p, Net.GLITCH, 8, 0.3f);
            }
            // the figure slowly steps closer
            if (first && age > 90 && age < 260 && age % 10 == 0) {
                double step = (age - 90) / 170.0 * 1.6;
                Vec3d f = base.add(away.multiply(3.5 - step));
                if (figure[0] != null) Vfx.moveTo(figure[0], f.add(0, 1.65, 0));
                if (figure[1] != null) Vfx.moveTo(figure[1], f.add(0, 1.0, 0));
                if (figure[2] != null) Vfx.moveTo(figure[2], f.add(0, 0.35, 0));
                Fx.p(w, ParticleTypes.SMOKE, f.add(0, 1, 0), 3, 0.2, 0.5, 0.2, 0.01);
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
