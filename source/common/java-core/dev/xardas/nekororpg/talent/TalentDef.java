package dev.xardas.nekororpg.talent;

import java.util.ArrayList;
import java.util.List;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

import dev.xardas.nekororpg.JsonFile;
import dev.xardas.nekororpg.Match;
import dev.xardas.nekororpg.Skill;

/** One talent of talents.json: where it sits in its skill's tree, what it costs and needs, and what it does. */
public final class TalentDef {
    /** Another talent needed first, at least at this rank. */
    public record Requirement(String id, int rank) { }

    public final String id;
    public final Skill skill;
    public final int x, y, ranks;
    private final int[] costs, levels;
    /** Talents linked to this one by a line, written on this talent (links work both ways, see Talents.linksMet). */
    public final List<Requirement> requires;
    /** How many linked talents must be learned first; -1 = as many as "requires" lists. */
    public final int linksNeeded;
    /** Why the bonus does nothing on this server: "mod:<id>" (that mod is missing), "without:<id>" (that mod is there), or "". */
    public final String blocked;
    public final String effect;
    /** Per rank: the effect's strength is value x rank. */
    public final double value;
    public final String attribute;
    public final AttributeModifier.Operation operation;
    private final List<Match> blocks, items, entities, damage;
    private final boolean anyFood, anyMonster, anyAnimal;
    /** potion: the effect it gives; effect_immunity: the effects it keeps away. */
    public final List<String> potions;
    /** When the bonus works (potion, less_hunger): always, underground, in_water, holding, sprinting, sneaking,
     *  swimming, low_health, riding, burning, breaking. */
    public final String when;
    public final String icon;
    private final String format;
    /** Shown instead of the language file's text when set (talents made in the tree editor). */
    public final String name, desc;
    /** A note only operators see in the tree editor (e.g. a bonus that has no effect yet). */
    public final String note;
    /** The talent's entry as written in talents.json, for the tree editor. */
    public final JsonObject raw;

    private TalentDef(Skill skill, JsonObject o, String blocked) {
        this.skill = skill;
        this.blocked = blocked;
        id = JsonFile.string(o, "id", "");
        x = JsonFile.integer(o, "x", 0);
        y = JsonFile.integer(o, "y", 0);
        ranks = Math.max(1, JsonFile.integer(o, "ranks", 1));
        costs = perRank(o, "cost", ranks, 1);
        levels = perRank(o, "level", ranks, 0);
        requires = new ArrayList<>();
        for (String text : JsonFile.strings(o, "requires")) {
            int colon = text.lastIndexOf(':');
            // "mining_speed" or "mining_speed:3" (talent ids have no colon of their own)
            if (colon > 0) {
                try {
                    requires.add(new Requirement(text.substring(0, colon), Integer.parseInt(text.substring(colon + 1))));
                    continue;
                } catch (NumberFormatException ignored) { }
            }
            requires.add(new Requirement(text, 1));
        }
        linksNeeded = o.has("links_needed") ? Math.max(0, JsonFile.integer(o, "links_needed", 0)) : -1;
        effect = JsonFile.string(o, "effect", "");
        value = JsonFile.number(o, "value", 0);
        attribute = JsonFile.string(o, "attribute", "");
        operation = switch (JsonFile.string(o, "operation", "add_value")) {
            case "add_multiplied_base" -> AttributeModifier.Operation.ADD_MULTIPLIED_BASE;
            case "add_multiplied_total" -> AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL;
            default -> AttributeModifier.Operation.ADD_VALUE;
        };
        blocks = matches(JsonFile.strings(o, "blocks"));
        List<String> itemTexts = JsonFile.strings(o, "items");
        anyFood = itemTexts.contains("food");
        items = matches(itemTexts.stream().filter(t -> !t.equals("food")).toList());
        List<String> entityTexts = JsonFile.strings(o, "entities");
        anyMonster = entityTexts.contains("monster");
        anyAnimal = entityTexts.contains("animal");
        entities = matches(entityTexts.stream().filter(t -> !t.equals("monster") && !t.equals("animal")).toList());
        damage = matches(JsonFile.strings(o, "damage"));
        List<String> potionTexts = new ArrayList<>(JsonFile.strings(o, "potions"));
        String one = JsonFile.string(o, "potion", "");
        if (!one.isEmpty()) potionTexts.add(0, one);
        potions = List.copyOf(potionTexts);
        when = JsonFile.string(o, "when", "always");
        icon = JsonFile.string(o, "icon", skill.icon);
        format = JsonFile.string(o, "format", "");
        name = JsonFile.string(o, "name", "");
        desc = JsonFile.string(o, "desc", "");
        note = JsonFile.string(o, "note", "");
        raw = o.deepCopy();
        raw.remove(BLOCKED);
    }

    /** The server's verdict on the mod conditions, sent along with each talent. */
    static final String BLOCKED = "_blocked";

    /** A talent of the tree editor's working copy (no mod conditions); null without an id. */
    public static TalentDef edited(Skill skill, JsonObject o) {
        try {
            TalentDef def = new TalentDef(skill, o, "");
            return def.id.isEmpty() ? null : def;
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * null when the entry has no id. A talent whose mod condition fails stays in the tree (so paths through it
     * still work) but its bonus does nothing (user, 2026-12-07). modLoaded null: the condition was checked by the
     * server and comes in the entry.
     */
    static TalentDef parse(Skill skill, JsonObject o, java.util.function.Predicate<String> modLoaded) {
        TalentDef def = new TalentDef(skill, o, modLoaded == null ? JsonFile.string(o, BLOCKED, "") : blocked(o, modLoaded));
        return def.id.isEmpty() ? null : def;
    }

    static String blocked(JsonObject o, java.util.function.Predicate<String> modLoaded) {
        String mod = JsonFile.string(o, "mod", ""), without = JsonFile.string(o, "without_mod", "");
        if (!mod.isEmpty() && !modLoaded.test(mod)) return "mod:" + mod;
        if (!without.isEmpty() && modLoaded.test(without)) return "without:" + without;
        return "";
    }

    private static int[] perRank(JsonObject o, String key, int ranks, int fallback) {
        int[] out = new int[ranks];
        JsonElement e = o.get(key);
        if (e != null && e.isJsonArray()) {
            JsonArray a = e.getAsJsonArray();
            int last = fallback;
            for (int i = 0; i < ranks; i++) {
                if (i < a.size() && a.get(i).isJsonPrimitive()) last = a.get(i).getAsInt();
                out[i] = last;
            }
        } else {
            java.util.Arrays.fill(out, e != null && e.isJsonPrimitive() ? e.getAsInt() : fallback);
        }
        return out;
    }

    private static List<Match> matches(List<String> texts) {
        List<Match> out = new ArrayList<>();
        for (String t : texts) {
            Match m = Match.parse(t);
            if (m != null) out.add(m);
        }
        return out;
    }

    /** Talent points the given rank (1 = the first) costs. */
    public int cost(int rank) {
        return costs[Math.min(Math.max(rank, 1), ranks) - 1];
    }

    /** Skill level needed for the given rank. */
    public int level(int rank) {
        return levels[Math.min(Math.max(rank, 1), ranks) - 1];
    }

    /** Points spent on the first "rank" ranks. */
    public int spent(int rank) {
        int sum = 0;
        for (int r = 1; r <= Math.min(rank, ranks); r++) sum += cost(r);
        return sum;
    }

    /** Whether the talent works on this block (talents without a "blocks" list work on none). */
    public boolean matches(BlockState state) {
        for (Match m : blocks) if (m.test(state.getBlockHolder())) return true;
        return false;
    }

    /** Whether the talent works on this item ("food" = anything edible). */
    public boolean matches(ItemStack stack) {
        if (anyFood && stack.get(DataComponents.FOOD) != null) return true;
        for (Match m : items) if (m.testItem(stack.getItemHolder())) return true;
        return false;
    }

    /** Whether the talent works on this mob ("monster" = any hostile mob, "animal" = any animal). */
    public boolean matches(net.minecraft.world.entity.Entity entity) {
        if (anyMonster && entity instanceof net.minecraft.world.entity.monster.Enemy) return true;
        if (anyAnimal && entity instanceof net.minecraft.world.entity.animal.Animal) return true;
        for (Match m : entities) if (m.testEntity(entity.getType().builtInRegistryHolder())) return true;
        return false;
    }

    /** Whether the talent has an entity list (talents without one work on every mob). */
    public boolean anyEntity() {
        return entities.isEmpty() && !anyMonster && !anyAnimal;
    }

    /** Whether the talent works on this kind of damage. */
    public boolean matches(net.minecraft.world.damagesource.DamageSource source) {
        for (Match m : damage) if (m.testDamage(source.typeHolder())) return true;
        return false;
    }

    /** Whether the talent lists this mob effect (potion, effect_immunity). */
    public boolean listsPotion(net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect> effect) {
        String key = effect.unwrapKey().map(k -> k.location().toString()).orElse("");
        for (String p : potions) {
            if (p.equals(key) || (!p.contains(":") && ("minecraft:" + p).equals(key))) return true;
        }
        return false;
    }

    /** Whether the talent's items list matches (talents without items work with anything). */
    public boolean hasItems() {
        return !items.isEmpty() || anyFood;
    }

    /** Shown as a percent (0.1 = 10 %) or as a plain number (vein size, hearts...). */
    public boolean percent() {
        if (!format.isEmpty()) return format.equals("percent");
        return switch (effect) {
            case "vein_miner", "area_miner", "double_jump", "auto_smelt", "replant", "potion", "effect_immunity", "self_repair" -> false;
            case "attribute" -> operation != AttributeModifier.Operation.ADD_VALUE;
            default -> true;
        };
    }

    public String translationKey() {
        return "nekororpg.talent." + id;
    }

    /** Whether the talent does something yet (a talent without an effect does not). */
    public boolean works() {
        return !effect.isEmpty();
    }

    /** Whether its bonus works on this server (see blocked). */
    public boolean active() {
        return works() && blocked.isEmpty();
    }

    /** The line that says why the bonus does nothing here, or null. */
    public net.minecraft.network.chat.Component blockedText() {
        if (blocked.startsWith("mod:")) {
            return net.minecraft.network.chat.Component.translatableWithFallback("nekororpg.talents.needs_mod",
                    "Its bonus needs the mod %s", blocked.substring(4));
        }
        if (blocked.startsWith("without:")) {
            return net.minecraft.network.chat.Component.translatableWithFallback("nekororpg.talents.without_mod",
                    "Its bonus does nothing with the mod %s", blocked.substring(8));
        }
        return null;
    }

    public net.minecraft.network.chat.Component nameText() {
        return name.isEmpty() ? net.minecraft.network.chat.Component.translatableWithFallback(translationKey(), id)
                : net.minecraft.network.chat.Component.literal(name);
    }

    /** The description with the value put in for %s; empty when there is none. */
    public net.minecraft.network.chat.Component descText(String amount) {
        return desc.isEmpty() ? net.minecraft.network.chat.Component.translatableWithFallback(translationKey() + ".desc", "", amount)
                : net.minecraft.network.chat.Component.literal(desc.replace("%s", amount));
    }
}
