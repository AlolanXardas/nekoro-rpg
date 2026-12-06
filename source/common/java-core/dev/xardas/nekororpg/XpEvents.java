package dev.xardas.nekororpg;

import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.properties.Property;

import dev.xardas.nekororpg.placed.PlacedBlocks;

/** Where skills get their XP; called by the mixins and the Cobblemon hooks, on the server only. */
public final class XpEvents {
    private XpEvents() { }

    private static void add(ServerPlayer player, Skill skill, double amount) {
        RpgHolder.of(player).add(player, skill, amount);
    }

    /** The first matching block rule of a skill, or null. */
    private static SkillsConfig.Rule rule(Skill skill, BlockState state) {
        for (SkillsConfig.Rule rule : SkillsConfig.get().blocks(skill)) {
            if (rule.match().test(state.getBlockHolder())) return rule;
        }
        return null;
    }

    /** The "age" property of a crop, or null for blocks without one. */
    private static IntegerProperty age(BlockState state) {
        for (Property<?> p : state.getProperties()) {
            if (p instanceof IntegerProperty i && p.getName().equals("age")) return i;
        }
        return null;
    }

    /** The rule's XP, times the block property it names (tree_volume rules are given by TreeVolume instead). */
    private static double xp(SkillsConfig.Rule rule, BlockState state) {
        if (rule.times().isEmpty()) return rule.xp();
        for (Property<?> p : state.getProperties()) {
            if (p instanceof IntegerProperty i && p.getName().equals(rule.times())) return rule.xp() * state.getValue(i);
        }
        return rule.xp();
    }

    private static boolean ripe(BlockState state, IntegerProperty age) {
        int max = age.getPossibleValues().stream().mapToInt(Integer::intValue).max().orElse(0);
        return state.getValue(age) >= max;
    }

    /** A player broke a block (survival or adventure); correctTool was checked before the block was gone. */
    public static void blockBroken(ServerPlayer player, ServerLevel level, BlockPos pos, BlockState state, boolean correctTool) {
        boolean placed = PlacedBlocks.take(level, pos);
        SkillsConfig.Rule farming = rule(Skill.FARMING, state);
        if (farming != null) {
            // crops are planted by the player, so only the growth counts
            IntegerProperty age = farming.ripe() ? age(state) : null;
            boolean counts = farming.ripe() ? age == null || ripe(state, age) : !placed;
            if (counts) add(player, Skill.FARMING, xp(farming, state));
            return;
        }
        if (placed) return;
        SkillsConfig.Rule wood = rule(Skill.WOODCUTTING, state);
        if (wood != null) {
            // Dynamic Trees fells the tree a tick later; TreeVolume gives the XP for the wood that fell then
            if (TreeVolume.TIMES.equals(wood.times())) TreeVolume.later(player, wood.xp());
            else add(player, Skill.WOODCUTTING, xp(wood, state));
            return;
        }
        if (!correctTool) return;
        SkillsConfig.Rule mining = rule(Skill.MINING, state);
        if (mining != null) add(player, Skill.MINING, xp(mining, state));
    }

    /** Woodcutting XP for a felled Dynamic Trees tree (TreeVolume). */
    static void woodcutting(ServerPlayer player, double amount) {
        add(player, Skill.WOODCUTTING, amount);
    }

    /** A right click lowered the age of a crop: picked without breaking it (berries, stake crops...). */
    public static void blockUsed(ServerPlayer player, BlockState before, BlockState after) {
        if (before.getBlock() != after.getBlock()) return;
        IntegerProperty age = age(before);
        if (age == null || !after.hasProperty(age) || after.getValue(age) >= before.getValue(age)) return;
        SkillsConfig.Rule farming = rule(Skill.FARMING, before);
        if (farming != null && farming.ripe()) add(player, Skill.FARMING, farming.xp());
    }

    /** Damage that really took health (after armor and absorption). */
    public static void hurt(LivingEntity target, DamageSource source, float dealt) {
        if (dealt <= 0 || target.level().isClientSide) return;
        SkillsConfig config = SkillsConfig.get();
        Entity attacker = source.getEntity();
        if (attacker instanceof ServerPlayer player && attacker != target && !player.isCreative()) {
            boolean ownPet = target instanceof OwnableEntity pet && player.getUUID().equals(pet.getOwnerUUID());
            if (!ownPet) {
                Skill skill = source.getDirectEntity() instanceof Projectile ? Skill.ARCHERY
                        : source.isDirect() ? Skill.MELEE : null;
                if (skill != null && (!(target instanceof ServerPlayer) || config.bool(skill, "players", false))) {
                    add(player, skill, dealt * config.number(skill, "xp_per_damage", 1));
                }
                if (skill == Skill.MELEE) dev.xardas.nekororpg.talent.TalentEffects.meleeDealt(player, dealt);
            }
        }
        if (target instanceof ServerPlayer player && attacker instanceof LivingEntity && attacker != target
                && (!(attacker instanceof ServerPlayer) || config.bool(Skill.DEFENSE, "players", false))) {
            add(player, Skill.DEFENSE, dealt * config.number(Skill.DEFENSE, "xp_per_damage", 1.5));
        }
    }

    public static void fished(ServerPlayer player) {
        add(player, Skill.FISHING, SkillsConfig.get().number(Skill.FISHING, "xp_per_catch", 10));
    }

    public static void fishedPokemon(ServerPlayer player) {
        add(player, Skill.FISHING, SkillsConfig.get().number(Skill.FISHING, "per_pokemon", 10));
    }

    public static void bred(ServerPlayer player) {
        add(player, Skill.HUSBANDRY, SkillsConfig.get().number(Skill.HUSBANDRY, "per_baby", 5));
    }

    public static void tamed(ServerPlayer player) {
        if (!player.isCreative()) add(player, Skill.HUSBANDRY, SkillsConfig.get().number(Skill.HUSBANDRY, "per_tame", 10));
    }

    public static void sheared(ServerPlayer player) {
        add(player, Skill.HUSBANDRY, SkillsConfig.get().number(Skill.HUSBANDRY, "per_shear", 3));
    }

    /** Game time of the last milking that gave XP, per animal (only while loaded; a cow can be milked forever). */
    private static final java.util.Map<net.minecraft.world.entity.Entity, Long> MILKED = new java.util.WeakHashMap<>();

    public static void milked(ServerPlayer player, net.minecraft.world.entity.Entity animal) {
        SkillsConfig config = SkillsConfig.get();
        long now = animal.level().getGameTime();
        Long last = MILKED.get(animal);
        if (last != null && now - last < config.number(Skill.HUSBANDRY, "milk_cooldown_seconds", 300) * 20) return;
        MILKED.put(animal, now);
        add(player, Skill.HUSBANDRY, config.number(Skill.HUSBANDRY, "per_milk", 2));
    }

    /** Taken from a crafting, furnace, smithing or other result slot (ItemStack.onCraftedBy). */
    public static void crafted(ServerPlayer player, ItemStack stack, int amount) {
        if (stack.isEmpty() || amount <= 0) return;
        SkillsConfig config = SkillsConfig.get();
        FoodProperties food = stack.get(DataComponents.FOOD);
        if (food != null) {
            // unpacking a crate or block of food is no cooking (and could be repeated forever)
            if (Unpacking.packable(player.serverLevel(), stack)) return;
            add(player, Skill.COOKING, amount * food.nutrition() * config.number(Skill.COOKING, "per_hunger_point", 0.5));
        } else if (stack.isDamageableItem()) {
            double each = Math.max(config.number(Skill.SMITHING, "min", 1),
                    stack.getMaxDamage() * config.number(Skill.SMITHING, "per_durability", 0.02));
            add(player, Skill.SMITHING, amount * each);
        }
    }

    public static void enchanted(ServerPlayer player, int levels) {
        add(player, Skill.ENCHANTING, levels * SkillsConfig.get().number(Skill.ENCHANTING, "table_per_level", 10));
    }

    public static void anvil(ServerPlayer player, int levels) {
        add(player, Skill.ENCHANTING, levels * SkillsConfig.get().number(Skill.ENCHANTING, "anvil_per_level", 5));
    }

    /** multiplier: the product of the capture multipliers the Pokemon has (shiny, legendary...). */
    public static void captured(ServerPlayer player, int pokemonLevel, double multiplier) {
        SkillsConfig c = SkillsConfig.get();
        int tens = Math.max(0, (pokemonLevel - 1) / 10);
        double xp = c.number(Skill.TAMING, "capture", 10) + tens * c.number(Skill.TAMING, "capture_per_10_levels", 10);
        add(player, Skill.TAMING, xp * multiplier);
    }

    public static void battleExp(ServerPlayer player, int experience) {
        add(player, Skill.TAMING, experience * SkillsConfig.get().number(Skill.TAMING, "battle_exp", 0.1));
    }
}
