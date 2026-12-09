package com.jjkfruits.mixin;

import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

import com.mojang.math.Transformation;

import net.minecraft.util.Brightness;
import net.minecraft.world.entity.Display;

/**
 * Lets Blue set how smoothly its block displays glide between positions, and Mahito's domain animate the
 * transformation (pose) of the block displays that make up its hands.
 */
@Mixin(Display.class)
public interface DisplayAccessor {
    @Invoker("setPosRotInterpolationDuration")
    void jjkfruits$setPosRotInterpolationDuration(int duration);

    @Invoker("setTransformation")
    void jjkfruits$setTransformation(Transformation transformation);

    @Invoker("setTransformationInterpolationDuration")
    void jjkfruits$setTransformationInterpolationDuration(int duration);

    @Invoker("setTransformationInterpolationDelay")
    void jjkfruits$setTransformationInterpolationDelay(int ticks);

    @Invoker("setBrightnessOverride")
    void jjkfruits$setBrightnessOverride(@Nullable Brightness brightness);
}
