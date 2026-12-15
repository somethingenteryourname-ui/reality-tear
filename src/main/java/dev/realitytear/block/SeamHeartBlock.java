package dev.realitytear.block;

import dev.realitytear.ending.Ending;
import dev.realitytear.item.ModItems;
import dev.realitytear.ritual.Portals;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.IntProperty;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.World;

/** The center of the Fracture. Put all four Seam Cores in it to tear your way out of reality. */
public class SeamHeartBlock extends Block {

    public static final IntProperty CORES = IntProperty.of("cores", 0, 4);

    public SeamHeartBlock(Settings settings) {
        super(settings);
        setDefaultState(getStateManager().getDefaultState().with(CORES, 0));
    }

    @Override
    protected void appendProperties(StateManager.Builder<Block, BlockState> builder) {
        builder.add(CORES);
    }

    @Override
    protected ActionResult onUseWithItem(ItemStack stack, BlockState state, World world, BlockPos pos, PlayerEntity player,
                                         Hand hand, BlockHitResult hit) {
        if (!stack.isOf(ModItems.SEAM_CORE)) return ActionResult.PASS_TO_DEFAULT_BLOCK_ACTION;
        if (player instanceof ServerPlayerEntity sp && world instanceof ServerWorld sw) {
            return Ending.insertCore(sp, sw, pos, state, stack) ? ActionResult.SUCCESS_SERVER : ActionResult.FAIL;
        }
        return ActionResult.SUCCESS;
    }

    @Override
    protected ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player, BlockHitResult hit) {
        if (player instanceof ServerPlayerEntity sp) {
            int c = state.get(CORES);
            sp.sendMessage(Text.literal("The Seam Heart: " + c + " / 4 Seam Cores. "
                    + (c < 4 ? "Find the rest on the outer islands." : "It's ready.")).withColor(0xFFF2B0), true);
        }
        return ActionResult.SUCCESS;
    }

    @Override
    protected void scheduledTick(BlockState state, ServerWorld world, BlockPos pos, Random random) {
        Portals.tickHeart(world, pos, state.get(CORES));
    }

    @Override
    public void randomDisplayTick(BlockState state, World world, BlockPos pos, Random random) {
        for (int i = 0; i < 3; i++) {
            world.addParticleClient(ParticleTypes.END_ROD, false, false,
                    pos.getX() + 0.5 + (random.nextDouble() - 0.5) * 2, pos.getY() + 1 + random.nextDouble() * 2,
                    pos.getZ() + 0.5 + (random.nextDouble() - 0.5) * 2, 0, 0.04, 0);
        }
    }
}
