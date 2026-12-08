package dev.xardas.nekororpg.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import dev.xardas.nekororpg.XpEvents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.animal.Animal;

/** Husbandry XP for the player who fed the parents; breed_cooldown and fast_growth talents. */
@Mixin(Animal.class)
public abstract class AnimalMixin {
    @org.spongepowered.asm.mixin.Unique
    private ServerPlayer nekororpg$breeder;

    @Inject(method = "finalizeSpawnChildFromBreeding", at = @At("HEAD"))
    private void nekororpg$beforeFinalize(ServerLevel level, Animal partner, net.minecraft.world.entity.AgeableMob baby, CallbackInfo ci) {
        ServerPlayer player = ((Animal) (Object) this).getLoveCause();
        nekororpg$breeder = player != null ? player : partner.getLoveCause();
    }

    @Inject(method = "finalizeSpawnChildFromBreeding", at = @At("RETURN"))
    private void nekororpg$afterFinalize(ServerLevel level, Animal partner, net.minecraft.world.entity.AgeableMob baby, CallbackInfo ci) {
        ServerPlayer player = nekororpg$breeder;
        nekororpg$breeder = null;
        if (player != null) dev.xardas.nekororpg.talent.TalentEffects.afterBreeding(player, (Animal) (Object) this, partner, baby);
    }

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
