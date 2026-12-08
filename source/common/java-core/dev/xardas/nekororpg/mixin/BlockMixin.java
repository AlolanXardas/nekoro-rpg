package dev.xardas.nekororpg.mixin;

import java.util.List;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import dev.xardas.nekororpg.talent.TalentEffects;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Drops of a block a player breaks: auto smelt, double drops, the seed kept back for replanting; block_xp. */
@Mixin(Block.class)
public abstract class BlockMixin {
    @org.spongepowered.asm.mixin.injection.ModifyVariable(method = "popExperience", at = @At("HEAD"), argsOnly = true)
    private int nekororpg$blockXp(int amount, ServerLevel level, BlockPos pos) {
        return TalentEffects.blockXp(pos, amount);
    }

    @Inject(method = "getDrops(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/entity/BlockEntity;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/item/ItemStack;)Ljava/util/List;",
            at = @At("RETURN"), cancellable = true)
    private static void nekororpg$drops(BlockState state, ServerLevel level, BlockPos pos, BlockEntity blockEntity, Entity entity,
                                        ItemStack tool, CallbackInfoReturnable<List<ItemStack>> cir) {
        List<ItemStack> drops = cir.getReturnValue();
        List<ItemStack> changed = TalentEffects.drops(drops, level, pos, entity, tool);
        if (changed != drops) cir.setReturnValue(changed);
    }
}
