package dev.xardas.nekororpg.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import dev.xardas.nekororpg.RpgHolder;
import dev.xardas.nekororpg.RpgPlayer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;

/** Keeps each player's skills: saved with the player, kept after death, ticked. */
@Mixin(ServerPlayer.class)
public abstract class ServerPlayerMixin implements RpgHolder {
    @Unique
    private final RpgPlayer nekororpg$rpg = new RpgPlayer();

    @Override
    public RpgPlayer nekororpg$rpg() {
        return nekororpg$rpg;
    }

    @Inject(method = "addAdditionalSaveData", at = @At("TAIL"))
    private void nekororpg$save(CompoundTag tag, CallbackInfo ci) {
        nekororpg$rpg.save(tag);
    }

    @Inject(method = "readAdditionalSaveData", at = @At("TAIL"))
    private void nekororpg$load(CompoundTag tag, CallbackInfo ci) {
        nekororpg$rpg.load(tag);
    }

    @Inject(method = "restoreFrom", at = @At("TAIL"))
    private void nekororpg$restore(ServerPlayer old, boolean keepEverything, CallbackInfo ci) {
        nekororpg$rpg.copyFrom(((RpgHolder) old).nekororpg$rpg(), keepEverything ? old.getHealth() : -1);
    }

    @Inject(method = "tick", at = @At("TAIL"))
    private void nekororpg$tick(CallbackInfo ci) {
        nekororpg$rpg.tick((ServerPlayer) (Object) this);
        dev.xardas.nekororpg.TreeVolume.tick((ServerPlayer) (Object) this);
    }
}
