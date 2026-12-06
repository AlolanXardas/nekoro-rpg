package dev.xardas.nekororpg.mixin;

import java.util.Collection;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import dev.xardas.nekororpg.XpEvents;
import net.minecraft.advancements.critereon.FishingRodHookedTrigger;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.item.ItemStack;

/**
 * Fishing XP: the advancement trigger every rod calls when it is pulled in, with the caught items (empty when it
 * pulled an entity). Cobblemon's Poke Rod has its own retrieve, but it calls this too.
 */
@Mixin(FishingRodHookedTrigger.class)
public abstract class FishingRodHookedTriggerMixin {
    @Inject(method = "trigger", at = @At("HEAD"))
    private void nekororpg$caught(ServerPlayer player, ItemStack rod, FishingHook hook, Collection<ItemStack> items, CallbackInfo ci) {
        if (items.isEmpty()) return;
        XpEvents.fished(player);
        // called before the items are spawned, so a second catch can still be added
        dev.xardas.nekororpg.talent.TalentEffects.caught(player, items);
    }
}
