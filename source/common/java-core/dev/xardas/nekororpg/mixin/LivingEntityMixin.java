package dev.xardas.nekororpg.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import dev.xardas.nekororpg.XpEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;

/** Melee, Archery and Defense XP: the health (and absorption) a hit really took. */
@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin {
    @Unique
    private float nekororpg$healthBefore = -1;

    /** projectile_damage and damage_reduction talents, before armor. */
    @org.spongepowered.asm.mixin.injection.ModifyVariable(method = "hurt", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private float nekororpg$talentDamage(float amount, DamageSource source) {
        return dev.xardas.nekororpg.talent.TalentEffects.incomingDamage((LivingEntity) (Object) this, source, amount);
    }

    /** effect_immunity talents. */
    @Inject(method = "canBeAffected", at = @At("RETURN"), cancellable = true)
    private void nekororpg$immune(net.minecraft.world.effect.MobEffectInstance effect, CallbackInfoReturnable<Boolean> cir) {
        if (cir.getReturnValueZ() && dev.xardas.nekororpg.talent.TalentEffects.immune((LivingEntity) (Object) this, effect)) {
            cir.setReturnValue(false);
        }
    }

    @org.spongepowered.asm.mixin.Shadow
    protected abstract void dropFromLootTable(DamageSource source, boolean hitByPlayer);

    @Unique
    private static boolean nekororpg$secondLoot;

    /** extra_loot talents: the loot table of a mob the player killed is rolled once more. */
    @Inject(method = "dropFromLootTable", at = @At("TAIL"))
    private void nekororpg$extraLoot(DamageSource source, boolean hitByPlayer, org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) {
        if (nekororpg$secondLoot || !dev.xardas.nekororpg.talent.TalentEffects.extraLoot((LivingEntity) (Object) this, source)) return;
        nekororpg$secondLoot = true;
        try {
            dropFromLootTable(source, hitByPlayer);
        } finally {
            nekororpg$secondLoot = false;
        }
    }

    @Inject(method = "hurt", at = @At("HEAD"))
    private void nekororpg$beforeHurt(DamageSource source, float amount, CallbackInfoReturnable<Boolean> cir) {
        LivingEntity self = (LivingEntity) (Object) this;
        nekororpg$healthBefore = self.getHealth() + self.getAbsorptionAmount();
    }

    @Inject(method = "hurt", at = @At("RETURN"))
    private void nekororpg$afterHurt(DamageSource source, float amount, CallbackInfoReturnable<Boolean> cir) {
        float before = nekororpg$healthBefore;
        nekororpg$healthBefore = -1;
        if (before < 0 || !cir.getReturnValueZ()) return;
        LivingEntity self = (LivingEntity) (Object) this;
        XpEvents.hurt(self, source, before - Math.max(0, self.getHealth()) - self.getAbsorptionAmount());
    }
}
