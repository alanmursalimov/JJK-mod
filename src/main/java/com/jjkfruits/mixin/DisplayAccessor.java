package com.jjkfruits.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

import net.minecraft.world.entity.Display;

/** Lets Blue set how smoothly its block displays glide between positions. */
@Mixin(Display.class)
public interface DisplayAccessor {
    @Invoker("setPosRotInterpolationDuration")
    void jjkfruits$setPosRotInterpolationDuration(int duration);
}
