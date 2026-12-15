package dev.realitytear.block;

import dev.realitytear.item.ModItems;
import dev.realitytear.ritual.AnchorRitual;
import dev.realitytear.ritual.Portals;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.BooleanProperty;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.World;

/**
 * Grips the seam. With 4 Seam Pylons around it near a Reality Scar, a Tear Key opens the tear again
 * above it, and it stays open: walk into it to cross over.
 */
public class RiftAnchorBlock extends Block {

    public static final BooleanProperty OPEN = BooleanProperty.of("open");

    public RiftAnchorBlock(Settings settings) {
        super(settings);
        setDefaultState(getStateManager().getDefaultState().with(OPEN, false));
    }

    @Override
    protected void appendProperties(StateManager.Builder<Block, BlockState> builder) {
        builder.add(OPEN);
    }

    @Override
    protected ActionResult onUseWithItem(ItemStack stack, BlockState state, World world, BlockPos pos, PlayerEntity player,
                                         Hand hand, BlockHitResult hit) {
        if (!stack.isOf(ModItems.TEAR_KEY)) return ActionResult.PASS_TO_DEFAULT_BLOCK_ACTION;
        if (player instanceof ServerPlayerEntity sp && world instanceof ServerWorld sw) {
            return AnchorRitual.start(sp, sw, pos, stack) ? ActionResult.SUCCESS_SERVER : ActionResult.FAIL;
        }
        return ActionResult.SUCCESS;
    }

    @Override
    protected ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player, BlockHitResult hit) {
        if (player instanceof ServerPlayerEntity sp && world instanceof ServerWorld sw) {
            AnchorRitual.describe(sp, sw, pos, state);
        }
        return ActionResult.SUCCESS;
    }

    @Override
    protected void scheduledTick(BlockState state, ServerWorld world, BlockPos pos, Random random) {
        if (state.get(OPEN)) Portals.tickAnchor(world, pos);
    }

    @Override
    public BlockState onBreak(World world, BlockPos pos, BlockState state, PlayerEntity player) {
        if (world instanceof ServerWorld sw) Portals.close(sw, pos);
        return super.onBreak(world, pos, state, player);
    }

    @Override
    public void randomDisplayTick(BlockState state, World world, BlockPos pos, Random random) {
        double x = pos.getX() + 0.5, y = pos.getY() + 1.05, z = pos.getZ() + 0.5;
        world.addParticleClient(ParticleTypes.REVERSE_PORTAL, false, false,
                x + (random.nextDouble() - 0.5) * 0.8, y, z + (random.nextDouble() - 0.5) * 0.8, 0, 0.04, 0);
    }
}
