package dev.xardas.nekororpg.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import dev.xardas.nekororpg.XpEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Player;

/** Husbandry XP for taming wolves, cats, parrots and other tamable animals. */
@Mixin(TamableAnimal.class)
public abstract class TamableAnimalMixin {
    @Inject(method = "tame", at = @At("HEAD"))
    private void nekororpg$tamed(Player player, CallbackInfo ci) {
        if (player instanceof ServerPlayer serverPlayer && !((TamableAnimal) (Object) this).isTame()) XpEvents.tamed(serverPlayer);
    }
}
