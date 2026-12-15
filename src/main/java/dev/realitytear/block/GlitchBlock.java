package dev.realitytear.block;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.World;

/** A block that can't decide what it is. Flickers and sparks. */
public class GlitchBlock extends Block {

    public GlitchBlock(Settings settings) {
        super(settings);
    }

    @Override
    public void randomDisplayTick(BlockState state, World world, BlockPos pos, Random random) {
        if (random.nextInt(3) != 0) return;
        double x = pos.getX() + random.nextDouble(), y = pos.getY() + 1.02, z = pos.getZ() + random.nextDouble();
        world.addParticleClient(random.nextBoolean() ? ParticleTypes.ELECTRIC_SPARK : ParticleTypes.REVERSE_PORTAL,
                false, false, x, y, z, 0, 0.03, 0);
    }
}
