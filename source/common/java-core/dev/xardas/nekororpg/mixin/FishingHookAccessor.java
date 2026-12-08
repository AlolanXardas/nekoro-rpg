package dev.xardas.nekororpg.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import net.minecraft.world.entity.projectile.FishingHook;

/** fish_speed talents: the time a vanilla hook still waits before a fish comes. */
@Mixin(FishingHook.class)
public interface FishingHookAccessor {
    @Accessor("timeUntilLured")
    int nekororpg$getTimeUntilLured();

    @Accessor("timeUntilLured")
    void nekororpg$setTimeUntilLured(int value);
}
