package dev.xardas.nekororpg.mixin;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import dev.xardas.nekororpg.XpEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerPlayerGameMode;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** Mining, Woodcutting and Farming XP from broken blocks, Farming XP from crops picked with a right click. */
@Mixin(ServerPlayerGameMode.class)
public abstract class ServerPlayerGameModeMixin {
    @Shadow
    protected ServerLevel level;

    @Shadow
    @Final
    protected ServerPlayer player;

    @Unique
    private BlockState nekororpg$broken;

    @Unique
    private boolean nekororpg$correctTool;

    @Unique
    private BlockState nekororpg$used;

    /** The face of the block the player started to break (for the area miner's plane). */
    @Unique
    private net.minecraft.core.Direction nekororpg$face;

    @Inject(method = "handleBlockBreakAction", at = @At("HEAD"))
    private void nekororpg$face(BlockPos pos, net.minecraft.network.protocol.game.ServerboundPlayerActionPacket.Action action,
                                net.minecraft.core.Direction face, int maxBuildHeight, int sequence, CallbackInfo ci) {
        if (action == net.minecraft.network.protocol.game.ServerboundPlayerActionPacket.Action.START_DESTROY_BLOCK) {
            nekororpg$face = face;
        }
    }

    @Inject(method = "destroyBlock", at = @At("HEAD"))
    private void nekororpg$beforeBreak(BlockPos pos, CallbackInfoReturnable<Boolean> cir) {
        nekororpg$broken = level.getBlockState(pos);
        nekororpg$correctTool = player.hasCorrectToolForDrops(nekororpg$broken);
        dev.xardas.nekororpg.TreeVolume.begin(level, pos, nekororpg$broken);
        dev.xardas.nekororpg.talent.TalentEffects.beginBreak(player, level, pos, nekororpg$broken);
    }

    @Inject(method = "destroyBlock", at = @At("RETURN"))
    private void nekororpg$afterBreak(BlockPos pos, CallbackInfoReturnable<Boolean> cir) {
        BlockState state = nekororpg$broken;
        nekororpg$broken = null;
        if (state == null) {
            dev.xardas.nekororpg.TreeVolume.end();
            return;
        }
        boolean broken = cir.getReturnValueZ() && !player.isCreative() && !player.isSpectator();
        if (broken) XpEvents.blockBroken(player, level, pos, state, nekororpg$correctTool);
        dev.xardas.nekororpg.TreeVolume.end();
        dev.xardas.nekororpg.talent.TalentEffects.endBreak(player, level, pos, state, broken, nekororpg$face);
    }

    @Inject(method = "useItemOn", at = @At("HEAD"))
    private void nekororpg$beforeUse(ServerPlayer who, Level world, ItemStack stack, InteractionHand hand,
                                     BlockHitResult hit, CallbackInfoReturnable<InteractionResult> cir) {
        nekororpg$used = world.getBlockState(hit.getBlockPos());
    }

    @Inject(method = "useItemOn", at = @At("RETURN"))
    private void nekororpg$afterUse(ServerPlayer who, Level world, ItemStack stack, InteractionHand hand,
                                    BlockHitResult hit, CallbackInfoReturnable<InteractionResult> cir) {
        BlockState before = nekororpg$used;
        nekororpg$used = null;
        if (before == null || !cir.getReturnValue().consumesAction() || who.isCreative()) return;
        XpEvents.blockUsed(who, before, world.getBlockState(hit.getBlockPos()));
    }
}
