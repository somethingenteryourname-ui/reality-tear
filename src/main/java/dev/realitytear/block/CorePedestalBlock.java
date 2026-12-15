package dev.realitytear.block;

import dev.realitytear.world.Fracture;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.ShapeContext;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.BooleanProperty;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.util.shape.VoxelShapes;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;

/** Holds one Seam Core, out on the edge islands of the Fracture. Taking it wakes the guardians. */
public class CorePedestalBlock extends Block {

    public static final BooleanProperty HAS_CORE = BooleanProperty.of("has_core");

    private static final VoxelShape SHAPE = VoxelShapes.union(
            Block.createCuboidShape(1, 0, 1, 15, 4, 15),
            Block.createCuboidShape(4, 4, 4, 12, 12, 12),
            Block.createCuboidShape(2, 12, 2, 14, 15, 14));

    public CorePedestalBlock(Settings settings) {
        super(settings);
        setDefaultState(getStateManager().getDefaultState().with(HAS_CORE, true));
    }

    @Override
    protected void appendProperties(StateManager.Builder<Block, BlockState> builder) {
        builder.add(HAS_CORE);
    }

    @Override
    protected VoxelShape getOutlineShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
        return SHAPE;
    }

    @Override
    protected ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player, BlockHitResult hit) {
        if (player instanceof ServerPlayerEntity sp && world instanceof ServerWorld sw) {
            if (state.get(HAS_CORE)) {
                Fracture.takeCore(sp, sw, pos, state);
            } else {
                sp.sendMessage(Text.literal("This pedestal is empty. Its core is already yours.").withColor(0xB98CFF), true);
            }
        }
        return ActionResult.SUCCESS;
    }

    @Override
    public void randomDisplayTick(BlockState state, World world, BlockPos pos, Random random) {
        if (!state.get(HAS_CORE)) return;
        for (int i = 0; i < 2; i++) {
            world.addParticleClient(ParticleTypes.END_ROD, false, false,
                    pos.getX() + 0.5 + (random.nextDouble() - 0.5) * 0.5, pos.getY() + 1.3 + random.nextDouble() * 0.4,
                    pos.getZ() + 0.5 + (random.nextDouble() - 0.5) * 0.5, 0, 0.02, 0);
        }
        world.addParticleClient(ParticleTypes.REVERSE_PORTAL, false, false,
                pos.getX() + 0.5, pos.getY() + 1.4, pos.getZ() + 0.5, 0, 0.05, 0);
    }
}
