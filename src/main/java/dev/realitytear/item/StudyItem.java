package dev.realitytear.item;

import dev.realitytear.story.Story;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.world.World;

/** Rift residue: right-click to study it and have the vision it holds. Never used up. */
public class StudyItem extends Item {

    public final String insight;

    public StudyItem(Settings settings, String insight) {
        super(settings);
        this.insight = insight;
    }

    @Override
    public ActionResult use(World world, PlayerEntity user, Hand hand) {
        ItemStack stack = user.getStackInHand(hand);
        if (user instanceof ServerPlayerEntity sp) {
            Story.study(sp, insight);
            sp.getItemCooldownManager().set(stack, 40);
            return ActionResult.SUCCESS_SERVER;
        }
        return ActionResult.SUCCESS;
    }
}
