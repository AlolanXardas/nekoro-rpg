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
    /** Upper limits whatever talents.json says, so a typo in the tree editor cannot freeze the server. */
    public static final int MAX_AREA_DEPTH = 16, MAX_VEIN = 1024, MAX_AIR_JUMPS = 10;

    /** The own player's talents in his game, as the server sent them (set by ClientRpg). */
    public static TalentState clientState;
    public static Talents clientTalents;

    /** The block a player is breaking right now (between destroyBlock's start and end), for its drops. */
    private record Breaking(ServerPlayer player, BlockPos pos, BlockState state, boolean placed) { }

    private static Breaking breaking;
    private static boolean replantPending;
    /** True while the vein miner breaks the extra blocks, so they do not start veins of their own. */
    private static boolean veining;
    /** The player whose extra area / vein blocks are breaking now: their items and XP orbs go to his feet. */
    private static ServerPlayer dropsTo;
    /** The player whose area or vein miner is breaking extra blocks right now (their hunger counts as breaking). */
    private static ServerPlayer extraFor;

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
        // capped whatever talents.json says (an editor value of 999999 froze the server loading chunks, 2026-12-06)
        int depth = (int) Math.min(MAX_AREA_DEPTH, Math.round(total(player, "area_miner", def -> def.matches(state))));
        // instantly broken blocks (grass, flowers) do not start an area
        if (depth <= 0 || state.getDestroySpeed(level, start) <= 0) return;
        float hardness = state.getDestroySpeed(level, start);
        net.minecraft.core.Direction.Axis axis = face.getAxis();
        net.minecraft.core.Direction into = face.getOpposite();
        veining = true;
        extraFor = player;
        dropsTo = Talents.get().extraDropsAtPlayer ? player : null;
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
                        if (!level.isLoaded(p)) continue;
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
            extraFor = null;
            dropsTo = null;
        }
    }

    /** ServerLevel.addFreshEntity: an item or XP orb of an extra area / vein block is put at the player's feet. */
    public static void moveDrop(ServerLevel level, Entity entity) {
        ServerPlayer player = dropsTo;
        if (player == null || player.level() != level) return;
        if (!(entity instanceof net.minecraft.world.entity.item.ItemEntity)
                && !(entity instanceof net.minecraft.world.entity.ExperienceOrb)) return;
        entity.setPos(player.getX(), player.getY(), player.getZ());
        entity.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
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
        int limit = (int) Math.min(MAX_VEIN, Math.round(total(player, "vein_miner", def -> def.matches(state))));
        if (limit <= 0) return;
        boolean crop = age(state) != null;
        Block block = state.getBlock();
        Set<BlockPos> seen = new HashSet<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        seen.add(start);
        queue.add(start);
        int broken = 0;
        veining = true;
        extraFor = player;
        dropsTo = Talents.get().extraDropsAtPlayer ? player : null;
        try {
            while (!queue.isEmpty() && broken < limit) {
                BlockPos at = queue.poll();
                for (BlockPos next : BlockPos.betweenClosed(at.offset(-1, -1, -1), at.offset(1, 1, 1))) {
                    if (broken >= limit) break;
                    if (seen.contains(next)) continue;
                    BlockPos p = next.immutable();
                    seen.add(p);
                    if (!level.isLoaded(p)) continue;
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
            extraFor = null;
            dropsTo = null;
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

    /** True while thorns damage is dealt, so it does not bounce back again. */
    private static boolean thorns;

    /**
     * Damage before armor. Players' hits: projectile_damage and long_shot (arrows), held_damage and execute (melee),
     * slayer (both, against the listed mobs). Players hit: damage_reduction (from mobs), resist (listed damage types),
     * thorns (melee hits of mobs).
     */
    public static float incomingDamage(LivingEntity target, DamageSource source, float amount) {
        if (amount <= 0 || target.level().isClientSide) return amount;
        if (source.getEntity() instanceof ServerPlayer attacker && attacker != target) {
            Entity direct = source.getDirectEntity();
            boolean shot = direct instanceof Projectile;
            boolean melee = direct == attacker;
            double bonus = 0;
            if (shot) {
                bonus += total(attacker, "projectile_damage", def -> true);
                double steps = Math.min(5, attacker.distanceTo(target) / 10.0);
                bonus += total(attacker, "long_shot", def -> true) * steps;
            }
            if (melee) {
                ItemStack held = attacker.getMainHandItem();
                bonus += total(attacker, "held_damage", def -> def.matches(held));
                if (target.getHealth() <= target.getMaxHealth() * 0.3f) bonus += total(attacker, "execute", def -> true);
            }
            if (shot || melee) bonus += total(attacker, "slayer", def -> def.matches(target));
            if (bonus > 0) amount *= (float) (1 + bonus);
        }
        if (target instanceof ServerPlayer player) {
            if (source.getEntity() instanceof LivingEntity attacker && !(attacker instanceof Player)) {
                amount *= (float) Math.max(0, 1 - total(player, "damage_reduction", def -> true));
                double back = total(player, "thorns", def -> true);
                if (back > 0 && !thorns && source.getDirectEntity() == attacker && attacker.isAlive()) {
                    thorns = true;
                    try {
                        attacker.hurt(player.damageSources().thorns(player), (float) (amount * back));
                    } finally {
                        thorns = false;
                    }
                }
            }
            double resist = Math.min(0.8, total(player, "resist", def -> def.matches(source)));
            if (resist > 0) amount *= (float) (1 - resist);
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
        int allowed = (int) Math.min(MAX_AIR_JUMPS, Math.round(total(player, "double_jump", def -> true)));
        if (rpg.airJumps >= allowed) return;
        rpg.airJumps++;
        player.resetFallDistance();
    }

    /** XP multiplier of a skill (xp_boost talents of that skill). */
    public static double xpBoost(ServerPlayer player, Skill skill) {
        return 1 + total(player, "xp_boost", def -> def.skill == skill);
    }

    // ----- conditions, potions, hunger, XP

    /** Whether a talent's "when" holds for the player right now. */
    public static boolean when(ServerPlayer p, TalentDef def) {
        return switch (def.when) {
            case "underground" -> p.getY() < p.level().getSeaLevel() && !p.level().canSeeSky(p.blockPosition().above());
            case "in_water" -> p.isInWater();
            case "swimming" -> p.isSwimming() || p.isUnderWater();
            case "holding" -> def.matches(p.getMainHandItem()) || def.matches(p.getOffhandItem());
            case "sprinting" -> p.isSprinting();
            case "sneaking" -> p.isShiftKeyDown();
            case "low_health" -> p.getHealth() <= p.getMaxHealth() * 0.4f;
            case "riding" -> p.isPassenger();
            case "burning" -> p.isOnFire();
            case "breaking" -> {
                Breaking b = breaking;
                yield (b != null && b.player == p && (!def.raw.has("blocks") || def.matches(b.state))) || extraFor == p;
            }
            default -> true;
        };
    }

    /** Effects given by potion talents (refreshed once a second, removed when their condition ends). */
    public static void potions(ServerPlayer p, Set<net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect>> mine) {
        java.util.Map<net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect>, Integer> want = new java.util.HashMap<>();
        for (TalentState.Active a : RpgHolder.of(p).talents().active(Talents.get(), "potion")) {
            TalentDef def = a.def();
            if (def.potions.isEmpty() || !when(p, def)) continue;
            net.minecraft.resources.ResourceLocation id = net.minecraft.resources.ResourceLocation.tryParse(def.potions.get(0));
            if (id == null) continue;
            net.minecraft.core.registries.BuiltInRegistries.MOB_EFFECT.getHolder(id)
                    .ifPresent(h -> want.merge(h, (int) Math.max(1, Math.round(a.value())), Integer::sum));
        }
        for (var h : new ArrayList<>(mine)) {
            if (want.containsKey(h)) continue;
            mine.remove(h);
            net.minecraft.world.effect.MobEffectInstance cur = p.getEffect(h);
            if (cur != null && cur.isAmbient() && cur.getDuration() <= duration(h)) p.removeEffect(h);
        }
        for (var e : want.entrySet()) {
            var h = e.getKey();
            int amp = Math.min(4, e.getValue() - 1), dur = duration(h);
            net.minecraft.world.effect.MobEffectInstance cur = p.getEffect(h);
            if (cur == null || cur.getAmplifier() < amp || (cur.getAmplifier() == amp && cur.isAmbient() && cur.getDuration() < dur - 20)) {
                if (cur != null && cur.getAmplifier() < amp) p.removeEffect(h);
                p.addEffect(new net.minecraft.world.effect.MobEffectInstance(h, dur, amp, true, false, true));
            }
            mine.add(h);
        }
    }

    /** Night vision flickers in its last 10 seconds, so it is given for longer. */
    private static int duration(net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect> h) {
        return h.is(net.minecraft.world.effect.MobEffects.NIGHT_VISION) ? 300 : 60;
    }

    /** effect_immunity: the listed effects cannot be put on the player. */
    public static boolean immune(LivingEntity entity, net.minecraft.world.effect.MobEffectInstance effect) {
        return entity instanceof ServerPlayer p && total(p, "effect_immunity", def -> def.listsPotion(effect.getEffect())) > 0;
    }

    /** less_hunger: exhaustion the player really gets. */
    public static float exhaustion(Player player, float amount) {
        if (!(player instanceof ServerPlayer p) || amount <= 0) return amount;
        double less = Math.min(0.9, total(p, "less_hunger", def -> when(p, def)));
        return less > 0 ? (float) (amount * (1 - less)) : amount;
    }

    /** block_xp: experience orbs from the block the player is breaking. */
    public static int blockXp(BlockPos pos, int amount) {
        Breaking b = breaking;
        if (b == null || amount <= 0 || !pos.equals(b.pos)) return amount;
        return scaled(b.player, amount, total(b.player, "block_xp", def -> def.matches(b.state)));
    }

    /** xp_gain: experience points the player picks up. */
    public static int xpGain(Player player, int amount) {
        if (!(player instanceof ServerPlayer p) || amount <= 0) return amount;
        return scaled(p, amount, total(p, "xp_gain", def -> true));
    }

    /** amount x (1 + bonus), the fraction rounded up by chance. */
    private static int scaled(ServerPlayer p, int amount, double bonus) {
        if (bonus <= 0) return amount;
        double v = amount * (1 + bonus);
        int whole = (int) v;
        return whole + (p.getRandom().nextDouble() < v - whole ? 1 : 0);
    }

    /** arrow_save: whether a bow or crossbow shot keeps its arrow. */
    public static boolean saveArrow(LivingEntity shooter) {
        if (!(shooter instanceof ServerPlayer p) || p.isCreative()) return false;
        double chance = total(p, "arrow_save", def -> true);
        return chance > 0 && p.getRandom().nextDouble() < chance;
    }

    // ----- every tick or second (RpgPlayer)

    private static java.lang.reflect.Field pokeRodWait;
    private static boolean pokeRodLooked;

    /** fish_speed: the cast hook waits less for a bite (vanilla rods and Cobblemon's Poke Rods). */
    public static void fishing(ServerPlayer p) {
        net.minecraft.world.entity.projectile.FishingHook hook = p.fishing;
        if (hook == null) return;
        double chance = total(p, "fish_speed", def -> true);
        if (chance <= 0 || p.getRandom().nextDouble() >= chance) return;
        if (hook.getClass() == net.minecraft.world.entity.projectile.FishingHook.class) {
            var acc = (dev.xardas.nekororpg.mixin.FishingHookAccessor) hook;
            if (acc.nekororpg$getTimeUntilLured() > 1) acc.nekororpg$setTimeUntilLured(acc.nekororpg$getTimeUntilLured() - 1);
            return;
        }
        if (!pokeRodLooked) {
            pokeRodLooked = true;
            try {
                java.lang.reflect.Field f = hook.getClass().getDeclaredField("waitCountdown");
                f.setAccessible(true);
                pokeRodWait = f;
            } catch (Exception ignored) {
                // another mod's hook: no faster bites there
            }
        }
        java.lang.reflect.Field f = pokeRodWait;
        if (f == null || f.getDeclaringClass() != hook.getClass()) return;
        try {
            int wait = f.getInt(hook);
            if (wait > 1) f.setInt(hook, wait - 1);
        } catch (Exception ignored) {
        }
    }

    /** growth_aura: extra growth for the listed crops around the player (value 1.0 = about twice as fast). */
    public static void growth(ServerPlayer p) {
        double bonus = total(p, "growth_aura", def -> true);
        if (bonus <= 0) return;
        double attempts = bonus * 6;
        RandomSource random = p.getRandom();
        int n = (int) attempts + (random.nextDouble() < attempts - (int) attempts ? 1 : 0);
        ServerLevel level = p.serverLevel();
        for (int i = 0; i < n; i++) {
            BlockPos pos = p.blockPosition().offset(random.nextInt(9) - 4, random.nextInt(5) - 2, random.nextInt(9) - 4);
            BlockState state = level.getBlockState(pos);
            if (!state.isRandomlyTicking() || total(p, "growth_aura", def -> def.matches(state)) <= 0) continue;
            state.randomTick(level, pos, random);
        }
    }

    /** self_repair: held and worn items mend value points per minute. */
    public static void repair(ServerPlayer p) {
        if (RpgHolder.of(p).talents().active(Talents.get(), "self_repair").isEmpty()) return;
        for (net.minecraft.world.entity.EquipmentSlot slot : net.minecraft.world.entity.EquipmentSlot.values()) {
            ItemStack stack = p.getItemBySlot(slot);
            if (stack.isEmpty() || !stack.isDamaged()) continue;
            double perMinute = total(p, "self_repair", def -> def.matches(stack));
            if (perMinute > 0 && p.getRandom().nextDouble() < perMinute / 60.0) stack.setDamageValue(stack.getDamageValue() - 1);
        }
    }

    // ----- mobs, animals, food, anvil

    /** extra_loot: whether a mob killed by the player drops its loot once more. */
    public static boolean extraLoot(LivingEntity mob, DamageSource source) {
        if (mob instanceof Player || !(source.getEntity() instanceof ServerPlayer p)) return false;
        double chance = total(p, "extra_loot", def -> def.anyEntity() || def.matches(mob));
        return chance > 0 && p.getRandom().nextDouble() < chance;
    }

    /** After breeding: breed_cooldown (parents ready sooner) and fast_growth (the baby grows up sooner). */
    public static void afterBreeding(ServerPlayer p, Animal parent, Animal partner, AgeableMob baby) {
        double cooldown = Math.min(0.9, total(p, "breed_cooldown", def -> true));
        if (cooldown > 0) {
            parent.setAge((int) (parent.getAge() * (1 - cooldown)));
            partner.setAge((int) (partner.getAge() * (1 - cooldown)));
        }
        double growth = Math.min(0.9, total(p, "fast_growth", def -> true));
        if (growth > 0 && baby != null && baby.getAge() < 0) baby.setAge((int) (baby.getAge() * (1 - growth)));
    }

    /** well_fed: food gives more hunger and saturation. */
    public static void ate(Player player, net.minecraft.world.food.FoodProperties food) {
        if (!(player instanceof ServerPlayer p) || food == null || food.nutrition() <= 0) return;
        double bonus = total(p, "well_fed", def -> true);
        if (bonus <= 0) return;
        double v = food.nutrition() * bonus;
        int extra = (int) v + (p.getRandom().nextDouble() < v - (int) v ? 1 : 0);
        if (extra > 0) p.getFoodData().eat(extra, food.saturation() / (2f * food.nutrition()));
    }

    /** anvil_discount: the level cost of an anvil use (never below 1). */
    public static int anvilCost(Player player, int cost) {
        if (!(player instanceof ServerPlayer p) || cost <= 1) return cost;
        double less = Math.min(0.75, total(p, "anvil_discount", def -> true));
        return less > 0 ? Math.max(1, (int) Math.round(cost * (1 - less))) : cost;
    }

    // ----- Cobblemon (called by CobblemonXp)

    /** shiny_chance: the shiny rate (1 in rate) of a Pokemon rolled for this player. */
    public static float shinyRate(ServerPlayer p, float rate) {
        double bonus = total(p, "shiny_chance", def -> true);
        return bonus > 0 ? (float) (rate / (1 + bonus)) : rate;
    }

    /** friendship: friendship gained by the player's Pokemon. */
    public static int friendship(ServerPlayer p, int before, int after) {
        if (after <= before) return after;
        double bonus = total(p, "friendship", def -> true);
        return bonus > 0 ? Math.min(255, before + scaled(p, after - before, bonus)) : after;
    }

    /** capture_chance: whether a failed Poke Ball throw catches after all. */
    public static boolean rescueCapture(ServerPlayer p) {
        double chance = total(p, "capture_chance", def -> true);
        return chance > 0 && p.getRandom().nextDouble() < chance;
    }
}
