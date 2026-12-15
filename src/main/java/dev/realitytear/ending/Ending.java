package dev.realitytear.ending;

import dev.realitytear.RealityTear;
import dev.realitytear.block.CorePedestalBlock;
import dev.realitytear.block.ModBlocks;
import dev.realitytear.block.SeamHeartBlock;
import dev.realitytear.data.TearData;
import dev.realitytear.fx.Vfx;
import dev.realitytear.item.ModItems;
import dev.realitytear.net.Net;
import dev.realitytear.ritual.Portals;
import dev.realitytear.ritual.Travel;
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
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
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
import java.util.UUID;

/**
 * Act 4, the ending. All four Seam Cores go into the Seam Heart: the Fracture shatters, the giant tear
 * swallows the sky, the figure that looks like you takes your hand, everything goes white, and you wake
 * up in a world that feels a little more real. Then the credits roll.
 */
public final class Ending {

    private static final Set<UUID> RUNNING = new HashSet<>();

    private Ending() {
    }

    public static boolean insertCore(ServerPlayerEntity p, ServerWorld w, BlockPos pos, BlockState state, ItemStack stack) {
        int cores = state.get(SeamHeartBlock.CORES);
        if (cores >= 4 || RUNNING.contains(p.getUuid())) return false;
        if (!p.getAbilities().creativeMode) stack.decrement(1);
        int now = cores + 1;
        w.setBlockState(pos, state.with(SeamHeartBlock.CORES, now));
        Vec3d c = Vec3d.ofCenter(pos).add(0, 1.2, 0);
        Fx.sound(w, c, SoundEvents.BLOCK_END_PORTAL_FRAME_FILL, 1.5f, 0.6f + now * 0.15f);
        Fx.sound(w, c, SoundEvents.BLOCK_BEACON_POWER_SELECT, 1.5f, 0.6f + now * 0.15f);
        Fx.p(w, ParticleTypes.END_ROD, c, 40, 0.4, 0.2);
        Fx.shockwave(null, w, Fx.dust(0xFFF2B0, 1.6f), c, 8, 10, 50);
        Net.screen(p, Net.FLASH_PURPLE, 12, 0.5f);
        Portals.tickHeart(w, pos, now);
        if (now < 4) {
            Story.actionbar(p, "The Seam Heart takes the core. " + now + " / 4", 0xFFF2B0);
            return true;
        }
        start(p, w, pos);
        return true;
    }

    public static void start(ServerPlayerEntity p, ServerWorld w, BlockPos heart) {
        if (!RUNNING.add(p.getUuid())) return;
        RealityTear.LOG.info("{} is escaping reality", p.getName().getString());
        Vec3d c = Vec3d.ofBottomCenter(heart);
        Vec3d sky = c.add(0, 9, 0);
        List<DisplayEntity> shapes = new ArrayList<>();
        final DisplayEntity[] giant = new DisplayEntity[2];
        int total = 330;

        Story.markBusy(p, true);
        Net.screen(p, Net.DARKEN, 240, 0.6f);
        p.addStatusEffect(new StatusEffectInstance(StatusEffects.RESISTANCE, total + 40, 4, false, false, false));
        Story.visionLine(p, "The Seam Heart is singing. All four stitches... gone.");
        Fx.sound(w, sky, SoundEvents.BLOCK_BEACON_ACTIVATE, 2f, 0.5f);
        Fx.sound(w, sky, SoundEvents.ENTITY_ELDER_GUARDIAN_CURSE, 1.5f, 0.5f);

        Scheduler.run(null, age -> {
            if (p.isRemoved()) {
                Vfx.killAll(shapes);
                RUNNING.remove(p.getUuid());
                Story.markBusy(p, false);
                return true;
            }
            // ---- the sky splits: a huge tear opens above the heart and keeps growing
            if (age == 10) {
                giant[0] = Vfx.tear(w, sky, 0xF2D9FF, 4f, 10f, total);
                giant[1] = Vfx.glow(w, sky, Vfx.Sprite.FLARE, Fx.PURPLE, 10f, total);
                for (DisplayEntity d : giant) if (d != null) shapes.add(d);
                Vfx.next(null, () -> {
                    Vfx.scaleTo(giant[0], new Vector3f(16f, 30f, 1f), new Quaternionf(), 180);
                    Vfx.scaleTo(giant[1], 40f, 180);
                });
                Fx.sound(w, sky, SoundEvents.BLOCK_END_PORTAL_SPAWN, 3f, 0.5f);
                Fx.boom(w, sky, 3f, 80);
            }
            if (age > 10 && age < 260) {
                double f = (age - 10) / 250.0;
                if (age % 2 == 0) {
                    Fx.p(w, ParticleTypes.REVERSE_PORTAL, sky, 20, 3 + f * 6, 5 + f * 8, 3 + f * 6, 0.2);
                    Fx.implode(w, Fx.dust(Fx.WHITE, 2f), sky, 14, 6, 1.0);
                }
                // the Fracture shatters: copies of its blocks fly up into the tear
                if (age % 3 == 0) {
                    for (int i = 0; i < 2; i++) {
                        double a = Fx.rand(0, Math.PI * 2), r = Fx.rand(8, 22);
                        BlockPos bp = BlockPos.ofFloored(c.add(Math.cos(a) * r, Fx.rand(-6, 2), Math.sin(a) * r));
                        BlockState st = w.getBlockState(bp);
                        if (st.isAir()) st = ModBlocks.FRACTURED_STONE.getDefaultState();
                        DisplayEntity.BlockDisplayEntity b = Vfx.block(w, Vec3d.ofCenter(bp), st, 0.9f, 60);
                        if (b != null) {
                            Vfx.next(null, () -> {
                                Vfx.moveTo(b, sky.add(Fx.rand(-3, 3), Fx.rand(-2, 6), Fx.rand(-3, 3)));
                                Vfx.blockTo(b, 0.2f, new Quaternionf().rotationXYZ((float) Fx.rand(0, 6), (float) Fx.rand(0, 6), 0), 50);
                            });
                        }
                    }
                }
                if (age % 20 == 0) {
                    Net.shake(w, sky, (float) (1 + f * 3), 80);
                    Net.screen(p, Net.GLITCH, 8, (float) (0.2 + f * 0.6));
                    Fx.sound(w, sky, SoundEvents.ENTITY_WARDEN_HEARTBEAT, 2f, 0.6f + (float) f);
                }
                if (age % 37 == 0) {
                    LightningEntity bolt = EntityType.LIGHTNING_BOLT.create(w, SpawnReason.TRIGGERED);
                    if (bolt != null) {
                        double a = Fx.rand(0, Math.PI * 2);
                        bolt.refreshPositionAfterTeleport(c.add(Math.cos(a) * 12, 1, Math.sin(a) * 12));
                        bolt.setCosmetic(true);
                        w.spawnEntity(bolt);
                    }
                }
            }
            // ---- the story's last lines
            if (age == 60) Story.visionLine(p, "The Fracture is coming apart around you. Islands crack and drift up into the light.");
            if (age == 120) Story.visionLine(p, "In the tear, the figure again. It's you. It always was: the real you, on the outside.");
            if (age == 170) {
                Story.visionLine(p, "It reaches through and takes your hand.");
                p.addStatusEffect(new StatusEffectInstance(StatusEffects.LEVITATION, 90, 2, false, false, false));
                Fx.sound(w, p.getEntityPos(), SoundEvents.ITEM_TOTEM_USE, 1.2f, 0.8f);
            }
            if (age == 200) {
                Net.screen(p, Net.FADE_WHITE, 110, 1f);
                Fx.sound(w, p.getEntityPos(), SoundEvents.BLOCK_BEACON_POWER_SELECT, 2f, 0.5f);
            }
            if (age == 230) Story.visionLine(p, "Then everything goes white.");
            // ---- t=290: wake up at home
            if (age == 290) {
                p.removeStatusEffect(StatusEffects.LEVITATION);
                Travel.goHome(p, w.getServer());
                p.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOW_FALLING, 100, 0, false, false, false));
                p.getInventory().offerOrDrop(new ItemStack(ModItems.SHARD_OF_THE_REAL));
                TearData.update(p, d -> d.atLeast(4));
                Advancements.grant(p, "escaped");
                // the heart and pedestals reset, so the Fracture can be visited (and escaped) again
                BlockState hs = w.getBlockState(heart);
                if (hs.isOf(ModBlocks.SEAM_HEART)) w.setBlockState(heart, hs.with(SeamHeartBlock.CORES, 0));
                for (int i = 0; i < 4; i++) {
                    BlockPos ped = Fracture.pedestal(i);
                    BlockState ps = w.getBlockState(ped);
                    if (ps.isOf(ModBlocks.CORE_PEDESTAL)) w.setBlockState(ped, ps.with(CorePedestalBlock.HAS_CORE, true));
                }
                Vfx.killAll(shapes);
            }
            if (age == 300) {
                Net.screen(p, Net.ENDING, 0, 0f);
            }
            if (age >= total) {
                RUNNING.remove(p.getUuid());
                Story.markBusy(p, false);
                Scheduler.later(p, 200, () -> {
                    Story.thought(p, "You wake up in the grass. The sun is out. Everything looks the same...");
                    Story.thought(p, "...but it feels more real than it ever did. Doesn't it?");
                    Story.title(p, Text.literal("You escaped.").styled(st -> st.withBold(true).withColor(0xFFF2B0)),
                            Text.literal("...probably.").withColor(0xAAAAAA), 10, 80, 30);
                });
                return true;
            }
            return false;
        });
    }

    public static void clear() {
        RUNNING.clear();
    }
}
