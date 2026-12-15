package dev.realitytear.block;

import dev.realitytear.item.ModItems;
import dev.realitytear.story.Story;
import dev.realitytear.util.Fx;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvents;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.IntProperty;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.World;

/**
 * Where the tear closed. It can't be broken, it hums, and it slowly builds up "static"
 * that can be collected with a glass bottle.
 */
public class RealityScarBlock extends Block {

    public static final IntProperty CHARGE = IntProperty.of("charge", 0, 3);

    public RealityScarBlock(Settings settings) {
        super(settings);
        setDefaultState(getStateManager().getDefaultState().with(CHARGE, 3));
    }

    @Override
    protected void appendProperties(StateManager.Builder<Block, BlockState> builder) {
        builder.add(CHARGE);
    }

    @Override
    protected void randomTick(BlockState state, ServerWorld world, BlockPos pos, Random random) {
        int c = state.get(CHARGE);
        if (c < 3 && random.nextInt(6) == 0) {
            world.setBlockState(pos, state.with(CHARGE, c + 1));
            Fx.p(world, ParticleTypes.ELECTRIC_SPARK, Vec3d.ofCenter(pos).add(0, 0.6, 0), 8, 0.3, 0.05);
        }
    }

    @Override
    public void randomDisplayTick(BlockState state, World world, BlockPos pos, Random random) {
        double x = pos.getX() + 0.5, y = pos.getY() + 1.0, z = pos.getZ() + 0.5;
        for (int i = 0; i < 2 + state.get(CHARGE); i++) {
            world.addParticleClient(ParticleTypes.REVERSE_PORTAL, false, false,
                    x + (random.nextDouble() - 0.5) * 0.9, y + random.nextDouble() * 0.6, z + (random.nextDouble() - 0.5) * 0.9,
                    0, 0.02 + random.nextDouble() * 0.04, 0);
        }
        if (random.nextInt(4) == 0) {
            world.addParticleClient(ParticleTypes.END_ROD, false, false,
                    x + (random.nextDouble() - 0.5) * 0.6, y + 0.1, z + (random.nextDouble() - 0.5) * 0.6, 0, 0.05, 0);
        }
    }

    @Override
    protected ActionResult onUseWithItem(ItemStack stack, BlockState state, World world, BlockPos pos, PlayerEntity player,
                                         Hand hand, BlockHitResult hit) {
        if (!stack.isOf(Items.GLASS_BOTTLE)) return ActionResult.PASS_TO_DEFAULT_BLOCK_ACTION;
        if (!(player instanceof ServerPlayerEntity sp) || !(world instanceof ServerWorld sw)) return ActionResult.SUCCESS;
        int c = state.get(CHARGE);
        Vec3d at = Vec3d.ofCenter(pos).add(0, 0.6, 0);
        if (c <= 0) {
            sp.sendMessage(Text.literal("The scar is quiet. It needs time to build up static again.").withColor(0xB98CFF), true);
            Fx.sound(sw, at, SoundEvents.BLOCK_AMETHYST_BLOCK_RESONATE, 0.6f, 0.5f);
            return ActionResult.FAIL;
        }
        sw.setBlockState(pos, state.with(CHARGE, c - 1));
        if (!sp.getAbilities().creativeMode) stack.decrement(1);
        sp.getInventory().offerOrDrop(new ItemStack(ModItems.BOTTLED_STATIC));
        Fx.sound(sw, at, SoundEvents.ITEM_BOTTLE_FILL, 1f, 0.6f);
        Fx.sound(sw, at, SoundEvents.BLOCK_RESPAWN_ANCHOR_CHARGE, 0.7f, 1.6f);
        Fx.p(sw, ParticleTypes.ELECTRIC_SPARK, at, 20, 0.3, 0.2);
        Fx.p(sw, ParticleTypes.REVERSE_PORTAL, at, 30, 0.3, 0.1);
        Story.hint(sp, "static_bottled");
        return ActionResult.SUCCESS_SERVER;
    }

    @Override
    protected ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player, BlockHitResult hit) {
        if (player instanceof ServerPlayerEntity sp) {
            int c = state.get(CHARGE);
            sp.sendMessage(Text.literal("The Reality Scar hums. Static: " + "▮".repeat(c) + "▯".repeat(3 - c)
                    + "  (use a Glass Bottle to collect it)").withColor(0xB98CFF), true);
        }
        return ActionResult.SUCCESS;
    }
}
