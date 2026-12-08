package dev.xardas.nekororpg.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.minecraft.core.component.DataComponents;
import net.minecraft.util.Unit;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ProjectileWeaponItem;

/** arrow_save talents: a shot that keeps its arrow, like Infinity (the arrow cannot be picked up). */
@Mixin(ProjectileWeaponItem.class)
public abstract class ProjectileWeaponItemMixin {
    @Inject(method = "useAmmo", at = @At("HEAD"), cancellable = true)
    private static void nekororpg$saveArrow(ItemStack weapon, ItemStack ammo, LivingEntity shooter, boolean intangible,
                                            CallbackInfoReturnable<ItemStack> cir) {
        if (intangible || ammo.isEmpty() || !dev.xardas.nekororpg.talent.TalentEffects.saveArrow(shooter)) return;
        ItemStack shot = ammo.copyWithCount(1);
        shot.set(DataComponents.INTANGIBLE_PROJECTILE, Unit.INSTANCE);
        cir.setReturnValue(shot);
    }
}
