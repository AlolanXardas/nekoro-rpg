package dev.xardas.nekororpg;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;

import dev.xardas.nekororpg.talent.TalentDef;
import dev.xardas.nekororpg.talent.TalentEffects;
import dev.xardas.nekororpg.talent.TalentState;
import dev.xardas.nekororpg.talent.Talents;

/**
 * One player's skills: XP in each, learned talents, Agility from the player's statistics, attribute talents,
 * sync to the client.
 */
public final class RpgPlayer {
    private static final String KEY = "nekororpg";
    private static int configGeneration;

    private record Applied(Holder<Attribute> attribute, ResourceLocation id) { }

    private final double[] xp = new double[Skill.ALL.length];
    private final TalentState talents = new TalentState();
    private final List<Applied> applied = new ArrayList<>();
    /** Effects given by potion talents right now (TalentEffects.potions). */
    private final java.util.Set<Holder<net.minecraft.world.effect.MobEffect>> talentPotions = new java.util.HashSet<>();
    private boolean dirty = true;
    private boolean attributesDirty = true;
    /** Talent changes and /skills are sent on the next tick, XP only once a second. */
    private boolean syncNow;
    private int sentGeneration = -1;
    private int attributeGeneration = -1;
    private int tick;
    /** Double jump: jumps made in the air since the player last stood on the ground (not saved). */
    public int airJumps;
    /** Agility: the statistics seen last time; -1 until the first look after joining. */
    private long sprint = -1, walk, swim, jumps;
    /**
     * Health to give back once the attribute talents are on again: the game cuts the saved health down to the
     * maximum without them when the player is loaded. -1 = nothing to give back.
     */
    private float pendingHealth = -1;
    /** Set by /skills: the client opens the screen with the next sync. */
    private boolean open;

    public static void configChanged() {
        configGeneration++;
    }

    public TalentState talents() {
        return talents;
    }

    public double xp(Skill skill) {
        return xp[skill.ordinal()];
    }

    public int level(Skill skill) {
        return SkillsConfig.get().level(xp[skill.ordinal()]);
    }

    public void setXp(ServerPlayer player, Skill skill, double value) {
        int before = level(skill);
        xp[skill.ordinal()] = Math.max(0, value);
        dirty = true;
        int after = level(skill);
        if (after > before) levelUp(player, skill, after);
    }

    /** Adds XP when the skill is on; announces a new level. */
    public void add(ServerPlayer player, Skill skill, double amount) {
        if (amount <= 0 || !SkillsConfig.get().enabled(skill)) return;
        double gained = amount * VitalsLink.multiplier(player) * TalentEffects.xpBoost(player, skill);
        setXp(player, skill, xp[skill.ordinal()] + gained);
    }

    private void levelUp(ServerPlayer player, Skill skill, int level) {
        SkillsConfig config = SkillsConfig.get();
        // English fallbacks: players without the mod on their client see these too
        Component name = Component.translatableWithFallback(skill.translationKey(), skill.englishName());
        if (config.levelUpMessage) {
            Component line = Component.translatableWithFallback("nekororpg.level_up", "%s reached level %s!", name, level)
                    .withStyle(ChatFormatting.GOLD);
            if (config.pointsPerLevel > 0) {
                line = line.copy().append(Component.translatableWithFallback("nekororpg.level_up.points",
                        " +%s talent point", config.pointsPerLevel).withStyle(ChatFormatting.YELLOW));
            }
            player.sendSystemMessage(line);
            player.playNotifySound(SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.5F, 1.3F);
        }
        if (config.levelUpBroadcast && level >= config.levelUpBroadcastMin && player.getServer() != null) {
            Component others = Component.translatableWithFallback("nekororpg.level_up.others", "%s reached %s level %s",
                    player.getDisplayName(), name, level).withStyle(ChatFormatting.GRAY);
            for (ServerPlayer other : player.getServer().getPlayerList().getPlayers()) {
                if (other != player) other.sendSystemMessage(others);
            }
        }
    }

    /** Talent points of a skill not spent yet (never below 0, also when talents.json made talents dearer). */
    public int freePoints(Skill skill) {
        int earned = level(skill) * SkillsConfig.get().pointsPerLevel;
        return Math.max(0, earned - talents.spent(Talents.get(), skill));
    }

    // ----- talents (asked for by the player's game, checked here)

    /** Why a talent's next rank cannot be learned now, or null when it can. */
    public String whyNot(TalentDef def) {
        int rank = talents.rank(def.id);
        if (!SkillsConfig.get().enabled(def.skill)) return "skill_off";
        if (rank >= def.ranks) return "max";
        if (level(def.skill) < def.level(rank + 1)) return "level";
        if (!Talents.get().linksMet(talents, def)) return "requires";
        if (freePoints(def.skill) < def.cost(rank + 1)) return "points";
        return null;
    }

    public void learn(ServerPlayer player, String id) {
        TalentDef def = Talents.get().byId(id);
        if (def == null || whyNot(def) != null) return;
        talents.setRank(def.id, talents.rank(def.id) + 1);
        talents.setOn(def.id, true);
        talentsChanged();
        player.playNotifySound(SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.4F, 1.8F);
    }

    public void toggle(String id) {
        TalentDef def = Talents.get().byId(id);
        if (def == null || talents.rank(id) <= 0) return;
        talents.setOn(id, !talents.isOn(id));
        talentsChanged();
    }

    /** Takes back a skill's talents after paying the reset cost (creative players pay nothing). */
    public void reset(ServerPlayer player, Skill skill) {
        Talents all = Talents.get();
        if (!all.allowReset || talents.spent(all, skill) <= 0) return;
        Talents.ResetCost cost = all.resetCost(skill);
        int amount = player.getAbilities().instabuild ? 0 : cost.amount(level(skill));
        net.minecraft.world.item.Item item = cost.itemType();
        if (amount > 0 && item != net.minecraft.world.item.Items.AIR) {
            var inventory = player.getInventory();
            if (inventory.countItem(item) < amount) {
                player.sendSystemMessage(Component.translatableWithFallback("nekororpg.talents.reset_missing",
                        "Taking back these talents costs %s x %s.", amount, new net.minecraft.world.item.ItemStack(item).getHoverName())
                        .withStyle(ChatFormatting.RED));
                return;
            }
            inventory.clearOrCountMatchingItems(stack -> stack.is(item), amount, player.inventoryMenu.getCraftSlots());
            player.containerMenu.broadcastChanges();
            player.inventoryMenu.slotsChanged(inventory);
        }
        talents.clear(all, skill);
        talentsChanged();
    }

    private void talentsChanged() {
        dirty = true;
        syncNow = true;
        attributesDirty = true;
    }

    // ----- ticking

    public void requestOpen() {
        open = true;
        dirty = true;
        syncNow = true;
    }

    public void tick(ServerPlayer player) {
        if (airJumps > 0 && (player.onGround() || player.isInWater() || player.onClimbable() || player.getAbilities().flying)) airJumps = 0;
        if (attributesDirty || attributeGeneration != configGeneration) applyAttributes(player);
        boolean second = ++tick % 20 == 0;
        if (!player.isSpectator()) {
            dev.xardas.nekororpg.talent.TalentEffects.fishing(player);
            if (second) {
                dev.xardas.nekororpg.talent.TalentEffects.potions(player, talentPotions);
                dev.xardas.nekororpg.talent.TalentEffects.growth(player);
                dev.xardas.nekororpg.talent.TalentEffects.repair(player);
            }
        }
        if (!second && !syncNow) return;
        if (second) agility(player);
        // talent changes are sent at once, so the screen answers a click without waiting
        if (dirty || sentGeneration != configGeneration) sync(player);
    }

    /** Attribute talents as modifiers that are not saved: they are put on again after joining and respawning. */
    private void applyAttributes(ServerPlayer player) {
        attributesDirty = false;
        attributeGeneration = configGeneration;
        for (Applied a : applied) {
            AttributeInstance instance = player.getAttribute(a.attribute());
            if (instance != null) instance.removeModifier(a.id());
        }
        applied.clear();
        for (TalentState.Active active : talents.active(Talents.get(), "attribute")) {
            TalentDef def = active.def();
            ResourceLocation attrId = ResourceLocation.tryParse(def.attribute);
            ResourceLocation id = ResourceLocation.tryBuild(NekoroRPG.MOD_ID, "talent/" + def.id);
            if (attrId == null || id == null) continue;
            Holder<Attribute> attribute = BuiltInRegistries.ATTRIBUTE.getHolder(attrId).orElse(null);
            AttributeInstance instance = attribute == null ? null : player.getAttribute(attribute);
            if (instance == null) continue;
            instance.removeModifier(id);
            instance.addTransientModifier(new AttributeModifier(id, active.value(), def.operation));
            applied.add(new Applied(attribute, id));
        }
        if (pendingHealth > 0) {
            if (pendingHealth > player.getHealth()) player.setHealth(Math.min(pendingHealth, player.getMaxHealth()));
            pendingHealth = -1;
        }
    }

    private void agility(ServerPlayer player) {
        var stats = player.getStats();
        long s = stats.getValue(Stats.CUSTOM.get(Stats.SPRINT_ONE_CM));
        long w = stats.getValue(Stats.CUSTOM.get(Stats.WALK_ONE_CM));
        long sw = stats.getValue(Stats.CUSTOM.get(Stats.SWIM_ONE_CM));
        long j = stats.getValue(Stats.CUSTOM.get(Stats.JUMP));
        if (sprint >= 0) {
            SkillsConfig c = SkillsConfig.get();
            double gained = Math.max(0, s - sprint) / 10000.0 * c.number(Skill.AGILITY, "sprint_per_100_blocks", 3)
                    + Math.max(0, w - walk) / 10000.0 * c.number(Skill.AGILITY, "walk_per_100_blocks", 1)
                    + Math.max(0, sw - swim) / 10000.0 * c.number(Skill.AGILITY, "swim_per_100_blocks", 3)
                    + Math.max(0, j - jumps) * c.number(Skill.AGILITY, "per_jump", 0.05);
            add(player, Skill.AGILITY, gained);
        }
        sprint = s;
        walk = w;
        swim = sw;
        jumps = j;
    }

    private void sync(ServerPlayer player) {
        SkillsConfig config = SkillsConfig.get();
        CompoundTag tag = new CompoundTag();
        CompoundTag values = new CompoundTag();
        CompoundTag points = new CompoundTag();
        ListTag shown = new ListTag();
        for (Skill skill : Skill.ALL) {
            values.putDouble(skill.id, xp[skill.ordinal()]);
            points.putInt(skill.id, freePoints(skill));
            if (config.enabled(skill)) shown.add(StringTag.valueOf(skill.id));
        }
        tag.put("xp", values);
        tag.put("points", points);
        tag.put("skills", shown);
        tag.putDouble("base", config.base);
        tag.putDouble("per_level", config.perLevel);
        tag.put("talents", talents.save());
        // the trees only after joining and when talents.json changed
        if (sentGeneration != configGeneration) tag.putByteArray("talent_defs", Talents.get().packed());
        if (open) tag.putBoolean("open", true);
        Platform.INSTANCE.sendToPlayer(player, new RpgPayload(tag));
        open = false;
        dirty = false;
        syncNow = false;
        sentGeneration = configGeneration;
    }

    public void save(CompoundTag tag) {
        CompoundTag own = new CompoundTag();
        CompoundTag values = new CompoundTag();
        for (Skill skill : Skill.ALL) {
            if (xp[skill.ordinal()] > 0) values.putDouble(skill.id, xp[skill.ordinal()]);
        }
        own.put("xp", values);
        own.put("talents", talents.save());
        tag.put(KEY, own);
    }

    public void load(CompoundTag tag) {
        CompoundTag own = tag.getCompound(KEY);
        CompoundTag values = own.getCompound("xp");
        for (Skill skill : Skill.ALL) xp[skill.ordinal()] = values.getDouble(skill.id);
        talents.load(own.getCompound("talents"));
        // the player's own saved health, before the game cut it to the maximum without the talents
        if (tag.contains("Health")) pendingHealth = tag.getFloat("Health");
        dirty = true;
        attributesDirty = true;
    }

    /**
     * Skills and talents are kept after death and when coming back from the End. health: the old player's health
     * when it is kept (coming back from the End), otherwise -1.
     */
    public void copyFrom(RpgPlayer old, float health) {
        System.arraycopy(old.xp, 0, xp, 0, xp.length);
        talents.copyFrom(old.talents);
        pendingHealth = health;
        dirty = true;
        attributesDirty = true;
    }
}
