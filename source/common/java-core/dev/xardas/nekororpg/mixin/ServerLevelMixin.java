package dev.xardas.nekororpg.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import dev.xardas.nekororpg.talent.TalentEffects;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;

/** Items and XP of the extra blocks the area miner and vein miner break appear at the player (any mod's drops). */
@Mixin(ServerLevel.class)
public abstract class ServerLevelMixin {
    @Inject(method = "addFreshEntity", at = @At("HEAD"))
    private void nekororpg$moveDrop(Entity entity, CallbackInfoReturnable<Boolean> cir) {
        TalentEffects.moveDrop((ServerLevel) (Object) this, entity);
    }
}
