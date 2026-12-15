package dev.realitytear.item;

import dev.realitytear.data.TearData;
import dev.realitytear.story.Replay;
import dev.realitytear.story.Story;
import dev.realitytear.util.Fx;
import dev.realitytear.world.Fracture;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/**
 * Seam Lens: near the Reality Scar it replays how the tear happened. Anywhere else it draws a
 * trail toward the seam (in the Fracture: toward the next Seam Core, then the Seam Heart).
 */
public class SeamLensItem extends Item {

    public SeamLensItem(Settings settings) {
        super(settings);
    }

    @Override
    public ActionResult use(World world, PlayerEntity user, Hand hand) {
        ItemStack stack = user.getStackInHand(hand);
        if (!(user instanceof ServerPlayerEntity sp) || !(world instanceof ServerWorld w)) return ActionResult.SUCCESS;
        sp.getItemCooldownManager().set(stack, 30);
        Fx.sound(w, sp.getEntityPos(), SoundEvents.ITEM_SPYGLASS_USE, 1f, 0.7f);

        BlockPos target;
        String what;
        if (w.getRegistryKey() == Fracture.WORLD) {
            target = Fracture.nextGoal(w, sp);
            what = target != null && target.equals(Fracture.HEART) ? "the Seam Heart" : "a Seam Core";
        } else {
            TearData d = TearData.get(sp);
            BlockPos scar = d.scarPos();
            if (scar == null || d.stage() < 1) {
                Story.actionbar(sp, "Through the lens your world looks... normal. Too normal.", 0xAAAAAA);
                return ActionResult.SUCCESS_SERVER;
            }
            if (scar.isWithinDistance(sp.getBlockPos(), 14) && w.getRegistryKey() == World.OVERWORLD) {
                Replay.start(sp, scar);
                return ActionResult.SUCCESS_SERVER;
            }
            if (w.getRegistryKey() != World.OVERWORLD) {
                Story.actionbar(sp, "The lens is blank here. The seam is back in the Overworld.", 0xB98CFF);
                return ActionResult.SUCCESS_SERVER;
            }
            target = scar;
            what = "the Reality Scar";
        }
        if (target == null) {
            Story.actionbar(sp, "The lens shows no more loose seams.", 0xB98CFF);
            return ActionResult.SUCCESS_SERVER;
        }
        Vec3d eye = sp.getEyePos();
        Vec3d to = Vec3d.ofCenter(target).subtract(eye);
        double dist = to.length();
        Vec3d dir = to.normalize();
        for (double t = 1.5; t < Math.min(14, dist); t += 0.5) {
            Fx.p(w, Fx.dust(Fx.PURPLE, 1.1f), eye.add(dir.multiply(t)).add(0, -0.3, 0), 1, 0.02, 0);
            if (((int) (t * 2)) % 4 == 0) Fx.p(w, net.minecraft.particle.ParticleTypes.END_ROD, eye.add(dir.multiply(t)).add(0, -0.3, 0), 1, 0.01, 0);
        }
        Story.actionbar(sp, "The seam pulls you " + compass(dir) + ", toward " + what + " (" + (int) dist + " blocks).", 0xD7A6FF);
        return ActionResult.SUCCESS_SERVER;
    }

    static String compass(Vec3d d) {
        double ang = Math.toDegrees(Math.atan2(-d.x, d.z)); // minecraft yaw: 0 = south (+z)
        if (ang < 0) ang += 360;
        String[] names = {"south", "south-west", "west", "north-west", "north", "north-east", "east", "south-east"};
        return names[(int) Math.round(ang / 45.0) % 8];
    }
}
