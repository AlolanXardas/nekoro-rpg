package dev.xardas.nekororpg.talent;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.properties.Property;

import dev.xardas.nekororpg.RpgHolder;
import dev.xardas.nekororpg.Skill;
import dev.xardas.nekororpg.placed.PlacedBlocks;

/** What learned talents do. Called by the mixins; everything but breaking speed runs on the server only. */
public final class TalentEffects {
    /** The own player's talents in his game, as the server sent them (set by ClientRpg). */
    public static TalentState clientState;
    public static Talents clientTalents;

    /** The block a player is breaking right now (between destroyBlock's start and end), for its drops. */
    private record Breaking(ServerPlayer player, BlockPos pos, BlockState state, boolean placed) { }

    private static Breaking breaking;
    private static boolean replantPending;
    /** True while the vein miner breaks the extra blocks, so they do not start veins of their own. */
    private static boolean veining;

    private TalentEffects() { }

    private static TalentState state(Player player) {
        if (player instanceof ServerPlayer sp) return RpgHolder.of(sp).talents();
        return player != null && player.isLocalPlayer() ? clientState : null;
    }

    private static Talents talents(Player player) {
        return player instanceof ServerPlayer ? Talents.get() : clientTalents;
    }

    private static double total(ServerPlayer player, String effect, java.util.function.Predicate<TalentDef> filter) {
        return RpgHolder.of(player).talents().total(Talents.get(), effect, filter);
    }

    // ----- breaking speed (both sides, so the player's game and the server agree)

    public static float breakSpeed(Player player, BlockState block, float progress) {
        if (progress <= 0 || player == null) return progress;
        TalentState s = state(player);
        Talents t = talents(player);
        if (s == null || t == null) return progress;
        double bonus = s.total(t, "break_speed", def -> def.matches(block));
        return bonus > 0 ? (float) (progress * (1 + bonus)) : progress;
    }

    // ----- blocks: drops, replanting, vein miner

    public static void beginBreak(ServerPlayer player, ServerLevel level, BlockPos pos, BlockState state) {
        breaking = new Breaking(player, pos.immutable(), state, PlacedBlocks.isPlaced(level, pos));
        replantPending = false;
    }

    /** Block.getDrops for the block being broken: smelting, double drops, the seed for replanting. */
    public static List<ItemStack> drops(List<ItemStack> drops, ServerLevel level, BlockPos pos, Entity entity, ItemStack tool) {
        Breaking b = breaking;
        if (b == null || entity != b.player || !pos.equals(b.pos) || drops.isEmpty()) return drops;
        TalentState s = RpgHolder.of(b.player).talents();
        Talents t = Talents.get();
        BlockState state = b.state;
        List<ItemStack> out = new ArrayList<>(drops);
        boolean grown = ripeOrNoAge(state);

        if (s.total(t, "auto_smelt", def -> def.matches(state)) > 0) {
            for (int i = 0; i < out.size(); i++) {
                ItemStack stack = out.get(i);
                ItemStack smelted = level.getRecipeManager().getRecipeFor(RecipeType.SMELTING, new SingleRecipeInput(stack), level)
                        .map(r -> r.value().getResultItem(level.registryAccess()).copy()).orElse(ItemStack.EMPTY);
                if (!smelted.isEmpty()) {
                    smelted.setCount(smelted.getCount() * stack.getCount());
                    out.set(i, smelted);
                }
            }
        }
        double chance = s.total(t, "double_drops", def -> def.matches(state));
        // not with Silk Touch: an ore block moved by a piston loses its "placed" mark and could be doubled forever
        // crops are always planted by players, so for them only ripeness counts
        boolean natural = !b.placed || age(state) != null;
        if (chance > 0 && natural && grown && !silkTouch(level, tool) && b.player.getRandom().nextDouble() < chance) {
            List<ItemStack> copies = new ArrayList<>();
            for (ItemStack stack : out) copies.add(stack.copy());
            out.addAll(copies);
        }
        if (age(state) != null && grown && s.total(t, "replant", def -> def.matches(state)) > 0) {
            var seed = state.getBlock().asItem();
            for (ItemStack stack : out) {
                if (!stack.isEmpty() && stack.is(seed)) {
                    stack.shrink(1);
                    replantPending = true;
                    break;
                }
            }
        }
        return out;
    }

    public static void endBreak(ServerPlayer player, ServerLevel level, BlockPos pos, BlockState state, boolean broken,
                                net.minecraft.core.Direction face) {
        Breaking b = breaking;
        breaking = null;
        boolean replant = replantPending;
        replantPending = false;
        if (b == null || !broken || player.isCreative()) return;
        if (replant && level.getBlockState(pos).isAir()) {
            BlockState young = state.getBlock().defaultBlockState();
            if (young.canSurvive(level, pos)) level.setBlock(pos, young, Block.UPDATE_ALL);
        }
        if (veining) return;
        if (player.isShiftKeyDown()) vein(player, level, pos, state);
        else if (face != null) area(player, level, pos, state, face);
    }

    /**
     * Area miner: the blocks around the broken one, in the plane of the face that was hit (3 x 3), and with more ranks
     * also behind it (value x rank = depth). Only the same block as the first one (user, 2026-12-03: mining stone must
     * not take the dirt and gravel around it), that the tool can harvest and that holds no items (block entities).
     */
    private static void area(ServerPlayer player, ServerLevel level, BlockPos start, BlockState state,
                             net.minecraft.core.Direction face) {
        int depth = (int) Math.round(total(player, "area_miner", def -> def.matches(state)));
        // instantly broken blocks (grass, flowers) do not start an area
        if (depth <= 0 || state.getDestroySpeed(level, start) <= 0) return;
        float hardness = state.getDestroySpeed(level, start);
        net.minecraft.core.Direction.Axis axis = face.getAxis();
        net.minecraft.core.Direction into = face.getOpposite();
        veining = true;
        try {
            for (int d = 0; d < depth; d++) {
                for (int a = -1; a <= 1; a++) {
                    for (int b = -1; b <= 1; b++) {
                        if (d == 0 && a == 0 && b == 0) continue;
                        BlockPos p = switch (axis) {
                            case X -> start.offset(0, a, b);
                            case Y -> start.offset(a, 0, b);
                            case Z -> start.offset(a, b, 0);
                        };
                        p = p.relative(into, d);
                        BlockState there = level.getBlockState(p);
                        if (there.isAir() || there.hasBlockEntity() || !there.is(state.getBlock())) continue;
                        float h = there.getDestroySpeed(level, p);
                        if (h < 0 || h > hardness + 0.5f) continue;
                        if (!player.hasCorrectToolForDrops(there) || !matchesArea(player, there)) continue;
                        ItemStack tool = player.getMainHandItem();
                        if (tool.isDamageableItem() && tool.getMaxDamage() - tool.getDamageValue() <= 1) return;
                        if (player.gameMode.destroyBlock(p)) extraHunger(player);
                    }
                }
            }
        } finally {
            veining = false;
        }
    }

    /** The hunger of one extra block broken by the area or vein miner (talents.json extra_block_exhaustion). */
    private static void extraHunger(ServerPlayer player) {
        double exhaustion = Talents.get().extraBlockExhaustion;
        if (exhaustion > 0) player.causeFoodExhaustion((float) exhaustion);
    }

    private static boolean matchesArea(ServerPlayer player, BlockState state) {
        return total(player, "area_miner", def -> def.matches(state)) > 0;
    }

    private static void vein(ServerPlayer player, ServerLevel level, BlockPos start, BlockState state) {
        int limit = (int) Math.round(total(player, "vein_miner", def -> def.matches(state)));
        if (limit <= 0) return;
        boolean crop = age(state) != null;
        Block block = state.getBlock();
        Set<BlockPos> seen = new HashSet<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        seen.add(start);
        queue.add(start);
        int broken = 0;
        veining = true;
        try {
            while (!queue.isEmpty() && broken < limit) {
                BlockPos at = queue.poll();
                for (BlockPos next : BlockPos.betweenClosed(at.offset(-1, -1, -1), at.offset(1, 1, 1))) {
                    if (broken >= limit) break;
                    if (seen.contains(next)) continue;
                    BlockPos p = next.immutable();
                    seen.add(p);
                    BlockState there = level.getBlockState(p);
                    if (!there.is(block) || (crop && !ripeOrNoAge(there))) continue;
                    if (!crop && !player.hasCorrectToolForDrops(there)) continue;
                    ItemStack tool = player.getMainHandItem();
                    if (tool.isDamageableItem() && tool.getMaxDamage() - tool.getDamageValue() <= 1) return;
                    if (player.gameMode.destroyBlock(p)) {
                        extraHunger(player);
                        broken++;
                        queue.add(p);
                    }
                }
            }
        } finally {
            veining = false;
        }
    }

    private static boolean silkTouch(ServerLevel level, ItemStack tool) {
        if (tool == null || tool.isEmpty()) return false;
        return level.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT)
                .getHolder(net.minecraft.world.item.enchantment.Enchantments.SILK_TOUCH)
                .map(h -> net.minecraft.world.item.enchantment.EnchantmentHelper.getItemEnchantmentLevel(h, tool) > 0).orElse(false);
    }

    private static IntegerProperty age(BlockState state) {
        for (Property<?> p : state.getProperties()) {
            if (p instanceof IntegerProperty i && p.getName().equals("age")) return i;
        }
        return null;
    }

    /** Fully grown crops, and every block without an "age". */
    private static boolean ripeOrNoAge(BlockState state) {
        IntegerProperty age = age(state);
        if (age == null) return true;
        int max = age.getPossibleValues().stream().mapToInt(Integer::intValue).max().orElse(0);
        return state.getValue(age) >= max;
    }

    // ----- items, combat, fishing, breeding, crafting, enchanting

    /** Durability damage an item really takes: each point may be saved. */
    public static int durability(ItemStack stack, ServerPlayer player, int amount) {
        if (player == null || amount <= 0) return amount;
        double chance = Math.min(1, total(player, "durability", def -> def.matches(stack)));
        if (chance <= 0) return amount;
        RandomSource random = player.getRandom();
        int left = amount;
        for (int i = 0; i < amount; i++) if (random.nextDouble() < chance) left--;
        return left;
    }

    /** Damage before armor: arrows of a player hit harder, players take less from mobs. */
    public static float incomingDamage(LivingEntity target, DamageSource source, float amount) {
        if (amount <= 0 || target.level().isClientSide) return amount;
        if (source.getEntity() instanceof ServerPlayer shooter && source.getDirectEntity() instanceof Projectile) {
            amount *= (float) (1 + total(shooter, "projectile_damage", def -> true));
        }
        if (target instanceof ServerPlayer player && source.getEntity() instanceof LivingEntity attacker
                && !(attacker instanceof Player)) {
            amount *= (float) Math.max(0, 1 - total(player, "damage_reduction", def -> true));
        }
        return amount;
    }

    /** Melee damage really dealt: part of it heals the attacker. */
    public static void meleeDealt(ServerPlayer player, float dealt) {
        double part = total(player, "lifesteal", def -> true);
        if (part > 0) player.heal((float) (dealt * part));
    }

    /** Fishing: the caught items, maybe twice. */
    public static void caught(ServerPlayer player, Collection<ItemStack> items) {
        double chance = total(player, "double_catch", def -> true);
        if (chance <= 0 || player.getRandom().nextDouble() >= chance) return;
        try {
            List<ItemStack> copies = new ArrayList<>();
            for (ItemStack stack : items) copies.add(stack.copy());
            items.addAll(copies);
        } catch (UnsupportedOperationException ignored) {
            // a mod passed a list that cannot grow; then there is no second catch
        }
    }

    public static void bred(ServerPlayer player, ServerLevel level, Animal parent, Animal partner) {
        double chance = total(player, "twins", def -> true);
        if (chance <= 0 || player.getRandom().nextDouble() >= chance) return;
        AgeableMob baby = parent.getBreedOffspring(level, partner);
        if (baby == null) return;
        baby.setBaby(true);
        baby.moveTo(parent.getX(), parent.getY(), parent.getZ(), 0, 0);
        level.addFreshEntityWithPassengers(baby);
    }

    /** Crafted or cooked items: maybe one more of each. */
    public static void crafted(ServerPlayer player, ItemStack stack, int amount) {
        if (stack.isEmpty() || amount <= 0) return;
        double chance = total(player, "extra_output", def -> def.matches(stack));
        if (chance <= 0 || dev.xardas.nekororpg.Unpacking.packable(player.serverLevel(), stack)) return;
        int extra = 0;
        for (int i = 0; i < amount; i++) if (player.getRandom().nextDouble() < chance) extra++;
        if (extra == 0) return;
        ItemStack bonus = stack.copyWithCount(extra);
        if (!player.getInventory().add(bonus)) player.drop(bonus, false);
    }

    /** Enchanting table or anvil: whether the levels just spent come back. */
    public static boolean refund(ServerPlayer player) {
        double chance = total(player, "refund_levels", def -> true);
        return chance > 0 && player.getRandom().nextDouble() < chance;
    }

    /** Cobblemon: battle experience for the player's Pokemon. */
    public static int pokemonExp(ServerPlayer player, int experience) {
        double bonus = total(player, "pokemon_exp", def -> true);
        return bonus > 0 ? (int) Math.round(experience * (1 + bonus)) : experience;
    }

    /** Double jump: how many jumps in the air the player's game may make (client side). */
    public static int clientAirJumps() {
        if (clientState == null || clientTalents == null) return 0;
        return (int) Math.round(clientState.total(clientTalents, "double_jump", def -> true));
    }

    /** The player's game made a jump in the air: no fall damage from before it, if the talent allows another one. */
    public static void airJump(ServerPlayer player) {
        dev.xardas.nekororpg.RpgPlayer rpg = RpgHolder.of(player);
        int allowed = (int) Math.round(total(player, "double_jump", def -> true));
        if (rpg.airJumps >= allowed) return;
        rpg.airJumps++;
        player.resetFallDistance();
    }

    /** XP multiplier of a skill (xp_boost talents of that skill). */
    public static double xpBoost(ServerPlayer player, Skill skill) {
        return 1 + total(player, "xp_boost", def -> def.skill == skill);
    }
}
