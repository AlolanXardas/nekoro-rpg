package dev.xardas.nekororpg.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import dev.xardas.nekororpg.XpEvents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.animal.Animal;

/** Husbandry XP for the player who fed the parents. */
@Mixin(Animal.class)
public abstract class AnimalMixin {
    @Inject(method = "spawnChildFromBreeding", at = @At("HEAD"))
    private void nekororpg$bred(ServerLevel level, Animal partner, CallbackInfo ci) {
        ServerPlayer player = ((Animal) (Object) this).getLoveCause();
        if (player == null) player = partner.getLoveCause();
        if (player != null) {
            XpEvents.bred(player);
            dev.xardas.nekororpg.talent.TalentEffects.bred(player, level, (Animal) (Object) this, partner);
        }
    }
}
