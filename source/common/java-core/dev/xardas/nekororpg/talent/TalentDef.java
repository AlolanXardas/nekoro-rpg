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
    public final List<Requirement> requires;
    public final String effect;
    /** Per rank: the effect's strength is value x rank. */
    public final double value;
    public final String attribute;
    public final AttributeModifier.Operation operation;
    private final List<Match> blocks, items;
    private final boolean anyFood;
    public final String icon;
    private final String format;

    private TalentDef(Skill skill, JsonObject o) {
        this.skill = skill;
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
        icon = JsonFile.string(o, "icon", skill.icon);
        format = JsonFile.string(o, "format", "");
    }

    /** null when the entry has no id or its mod condition is not met. */
    static TalentDef parse(Skill skill, JsonObject o, java.util.function.Predicate<String> modLoaded) {
        String mod = JsonFile.string(o, "mod", ""), without = JsonFile.string(o, "without_mod", "");
        if (!mod.isEmpty() && !modLoaded.test(mod)) return null;
        if (!without.isEmpty() && modLoaded.test(without)) return null;
        TalentDef def = new TalentDef(skill, o);
        return def.id.isEmpty() ? null : def;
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

    /** Shown as a percent (0.1 = 10 %) or as a plain number (vein size, hearts...). */
    public boolean percent() {
        if (!format.isEmpty()) return format.equals("percent");
        return switch (effect) {
            case "vein_miner", "area_miner", "double_jump", "auto_smelt", "replant" -> false;
            case "attribute" -> operation != AttributeModifier.Operation.ADD_VALUE;
            default -> true;
        };
    }

    public String translationKey() {
        return "nekororpg.talent." + id;
    }
}
