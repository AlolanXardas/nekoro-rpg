package dev.xardas.nekororpg.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import dev.xardas.nekororpg.XpEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** Cooking and Smithing XP: every result slot (crafting, furnaces, smithing table, most mods' stations) calls this. */
@Mixin(ItemStack.class)
public abstract class ItemStackMixin {
    @Inject(method = "onCraftedBy", at = @At("HEAD"))
    private void nekororpg$crafted(Level level, Player player, int amount, CallbackInfo ci) {
        if (player instanceof ServerPlayer serverPlayer) {
            XpEvents.crafted(serverPlayer, (ItemStack) (Object) this, amount);
            dev.xardas.nekororpg.talent.TalentEffects.crafted(serverPlayer, (ItemStack) (Object) this, amount);
        }
    }

    /** durability talents: some damage points are saved. */
    @org.spongepowered.asm.mixin.injection.ModifyVariable(method = "hurtAndBreak(ILnet/minecraft/server/level/ServerLevel;Lnet/minecraft/server/level/ServerPlayer;Ljava/util/function/Consumer;)V",
            at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private int nekororpg$durability(int amount, int same, net.minecraft.server.level.ServerLevel level, ServerPlayer player) {
        return dev.xardas.nekororpg.talent.TalentEffects.durability((ItemStack) (Object) this, player, amount);
    }
}
