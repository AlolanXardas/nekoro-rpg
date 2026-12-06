package dev.xardas.nekororpg.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import dev.xardas.nekororpg.XpEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.item.ItemStack;

/** Enchanting XP from the anvil (levels spent). */
@Mixin(AnvilMenu.class)
public abstract class AnvilMenuMixin {
    @Inject(method = "onTake", at = @At("HEAD"))
    private void nekororpg$anvil(Player player, ItemStack stack, CallbackInfo ci) {
        nekororpg$refund = 0;
        if (player instanceof ServerPlayer serverPlayer && !player.isCreative()) {
            int cost = ((AnvilMenu) (Object) this).getCost();
            XpEvents.anvil(serverPlayer, cost);
            if (cost > 0 && dev.xardas.nekororpg.talent.TalentEffects.refund(serverPlayer)) nekororpg$refund = cost;
        }
    }

    @org.spongepowered.asm.mixin.Unique
    private int nekororpg$refund;

    /** refund_levels talents: given back after onTake took the cost. */
    @Inject(method = "onTake", at = @At("RETURN"))
    private void nekororpg$anvilRefund(Player player, ItemStack stack, CallbackInfo ci) {
        if (nekororpg$refund > 0) player.giveExperienceLevels(nekororpg$refund);
        nekororpg$refund = 0;
    }
}
