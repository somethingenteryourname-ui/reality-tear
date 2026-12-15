package dev.realitytear.mixin;

import net.minecraft.entity.decoration.Brightness;
import net.minecraft.entity.decoration.DisplayEntity;
import net.minecraft.util.math.AffineTransformation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Lets the mod drive display entities (used for the 3D tear effects). */
@Mixin(DisplayEntity.class)
public interface DisplayEntityInvoker {

    @Invoker("setTransformation")
    void rt$setTransformation(AffineTransformation transformation);

    @Invoker("setInterpolationDuration")
    void rt$setInterpolationDuration(int ticks);

    @Invoker("setStartInterpolation")
    void rt$setStartInterpolation(int ticks);

    @Invoker("setTeleportDuration")
    void rt$setTeleportDuration(int ticks);

    @Invoker("setBillboardMode")
    void rt$setBillboardMode(DisplayEntity.BillboardMode mode);

    @Invoker("setBrightness")
    void rt$setBrightness(Brightness brightness);

    @Invoker("setViewRange")
    void rt$setViewRange(float range);

    @Invoker("setShadowRadius")
    void rt$setShadowRadius(float radius);
}
