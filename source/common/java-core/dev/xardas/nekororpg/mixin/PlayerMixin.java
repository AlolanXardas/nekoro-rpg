package dev.xardas.nekororpg.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import dev.xardas.nekororpg.XpEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Shearable;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.animal.MushroomCow;
import net.minecraft.world.entity.animal.goat.Goat;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Enchanting XP from the enchanting table (levels spent); Husbandry XP for milking and shearing animals. */
@Mixin(Player.class)
public abstract class PlayerMixin {
    /** The item in the hand when an entity interaction started (the bucket is gone at RETURN). */
    @Unique
    private Item nekororpg$held;

    @Inject(method = "interactOn", at = @At("HEAD"))
    private void nekororpg$interactStart(Entity entity, InteractionHand hand, CallbackInfoReturnable<InteractionResult> cir) {
        nekororpg$held = ((Player) (Object) this).getItemInHand(hand).getItem();
    }

    /** Covers both loaders: NeoForge shears through the item, vanilla and Fabric through the sheep. */
    @Inject(method = "interactOn", at = @At("RETURN"))
    private void nekororpg$interactEnd(Entity entity, InteractionHand hand, CallbackInfoReturnable<InteractionResult> cir) {
        Item held = nekororpg$held;
        nekororpg$held = null;
        if (!((Object) this instanceof ServerPlayer player) || player.isCreative() || held == null
                || !cir.getReturnValue().consumesAction() || !(entity instanceof Animal animal) || animal.isBaby()) return;
        if (held == Items.SHEARS && animal instanceof Shearable) {
            XpEvents.sheared(player);
        } else if ((held == Items.BUCKET && (animal instanceof Cow || animal instanceof Goat))
                || (held == Items.BOWL && animal instanceof MushroomCow)) {
            XpEvents.milked(player, animal);
        }
    }

    /** less_hunger talents. */
    @org.spongepowered.asm.mixin.injection.ModifyVariable(method = "causeFoodExhaustion", at = @At("HEAD"), argsOnly = true)
    private float nekororpg$exhaustion(float amount) {
        return dev.xardas.nekororpg.talent.TalentEffects.exhaustion((Player) (Object) this, amount);
    }

    /** xp_gain talents. */
    @org.spongepowered.asm.mixin.injection.ModifyVariable(method = "giveExperiencePoints", at = @At("HEAD"), argsOnly = true)
    private int nekororpg$xpGain(int amount) {
        return dev.xardas.nekororpg.talent.TalentEffects.xpGain((Player) (Object) this, amount);
    }

    /** well_fed talents. */
    @Inject(method = "eat(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/food/FoodProperties;)Lnet/minecraft/world/item/ItemStack;",
            at = @At("HEAD"))
    private void nekororpg$ate(net.minecraft.world.level.Level level, ItemStack stack, net.minecraft.world.food.FoodProperties food,
                               CallbackInfoReturnable<ItemStack> cir) {
        dev.xardas.nekororpg.talent.TalentEffects.ate((Player) (Object) this, food);
    }

    @Inject(method = "onEnchantmentPerformed", at = @At("HEAD"))
    private void nekororpg$enchanted(ItemStack stack, int levels, CallbackInfo ci) {
        if ((Object) this instanceof ServerPlayer player && !player.isCreative()) XpEvents.enchanted(player, levels);
    }

    /** refund_levels talents: the levels just spent may come back. */
    @Inject(method = "onEnchantmentPerformed", at = @At("RETURN"))
    private void nekororpg$refund(ItemStack stack, int levels, CallbackInfo ci) {
        if ((Object) this instanceof ServerPlayer player && !player.isCreative() && levels > 0
                && dev.xardas.nekororpg.talent.TalentEffects.refund(player)) {
            player.giveExperienceLevels(levels);
        }
    }
}
