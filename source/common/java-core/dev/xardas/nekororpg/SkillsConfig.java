package dev.xardas.nekororpg;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

/** config/Nekoro/RPG/skills.json: the level curve and where every skill gets its XP. */
public final class SkillsConfig {
    static final String DEFAULTS = """
            {
              // XP for the next level = base + per_level x the current level (level 0 to 1 needs "base").
              // Levels have no cap.
              "curve": { "base": 100, "per_level": 20 },
              // Talent points every level gives in its own skill (talents come in a later version).
              "talent_points_per_level": 1,
              // A chat line and a sound when a skill reaches a new level.
              "level_up_message": true,
              // Everyone else sees in chat who reached which level (from level_up_broadcast_min on).
              "level_up_broadcast": true,
              "level_up_broadcast_min": 1,
              // Blocks placed by players give no Mining, Woodcutting or Farming XP. They are remembered in each
              // chunk's own data: at most limit_per_chunk blocks per chunk (the oldest go first), each for
              // forget_after_days Minecraft days (20 minutes each).
              "placed_blocks": { "limit_per_chunk": 4096, "forget_after_days": 100 },
              // With Nekoro Vitals: more or less XP in every skill by the food variety tier (0.5 = +50 %).
              "variety_xp": { "poor": -0.1, "plain": 0, "good": 0.1, "great": 0.25, "excellent": 0.5, "perfect": 1.0 },
              // Every skill can be turned off ("enabled": false): it gets no XP and is not shown.
              // Block and item rules: the first matching rule counts. "match" is an id, a #tag or an id with *
              // (any text), e.g. "dynamictrees:*branch*". XP can have decimals; the rest is kept for later.
              // "mod": the rule counts only when that mod is installed; "without_mod": only when it is not.
              // "times": XP x the value of that block property, or "tree_volume": XP x the logs of wood that fell
              // (Dynamic Trees: a bigger tree gives more, and the stump left after a cut higher up only its own wood).
              "skills": {
                "mining": {
                  "enabled": true,
                  // only when the tool can harvest the block
                  "blocks": [
                    { "match": "minecraft:ancient_debris", "xp": 25 },
                    { "match": "#c:ores", "xp": 6 },
                    { "match": "#minecraft:mineable/pickaxe", "xp": 1 }
                  ]
                },
                "woodcutting": {
                  "enabled": true,
                  // With Dynamic Trees a whole tree falls when a branch breaks, and normal logs give nothing
                  // (they can only be placed blocks there). Trunks thicker than one block are trunk shells around the
                  // middle branch; hitting the shell fells the tree too.
                  "blocks": [
                    { "match": "#dynamictrees:branches", "xp": 2, "times": "tree_volume" },
                    { "match": "#dynamictrees:stripped_branches", "xp": 2, "times": "tree_volume" },
                    { "match": "dynamictrees:trunk_shell", "xp": 2, "times": "tree_volume" },
                    { "match": "#minecraft:logs", "xp": 2, "without_mod": "dynamictrees" }
                  ]
                },
                "farming": {
                  "enabled": true,
                  // "ripe": true = a crop with an "age": counts when fully grown and broken, or when a right click
                  // picks it (its age goes down); planted by players is fine. Other rules count blocks that were
                  // not placed by a player (melons and pumpkins from stems, sugar cane above the planted one...).
                  "blocks": [
                    { "match": "#minecraft:crops", "xp": 2, "ripe": true },
                    { "match": "#c:crops", "xp": 2, "ripe": true },
                    { "match": "nekorovitals:*_crop", "xp": 2, "ripe": true },
                    { "match": "minecraft:nether_wart", "xp": 2, "ripe": true },
                    { "match": "minecraft:cocoa", "xp": 2, "ripe": true },
                    { "match": "minecraft:sweet_berry_bush", "xp": 1, "ripe": true },
                    { "match": "minecraft:melon", "xp": 2 },
                    { "match": "minecraft:pumpkin", "xp": 2 },
                    { "match": "minecraft:sugar_cane", "xp": 0.5 },
                    { "match": "minecraft:cactus", "xp": 0.5 },
                    { "match": "minecraft:bamboo", "xp": 0.2 }
                  ]
                },
                // per_pokemon: a Pokemon fished up with a Cobblemon Poke Rod
                "fishing": { "enabled": true, "xp_per_catch": 10, "per_pokemon": 10 },
                // XP per point of damage (one heart = 2 points) that really hit the mob
                "melee": { "enabled": true, "xp_per_damage": 1, "players": false },
                "archery": { "enabled": true, "xp_per_damage": 1, "players": false },
                // XP per point of damage taken from mobs
                "defense": { "enabled": true, "xp_per_damage": 1.5, "players": false },
                "agility": {
                  "enabled": true,
                  "sprint_per_100_blocks": 3,
                  "walk_per_100_blocks": 1,
                  "swim_per_100_blocks": 3,
                  "per_jump": 0.05
                },
                // Only with Cobblemon. Catching: "capture" XP for levels 1-10, plus "capture_per_10_levels" for every
                // further 10 levels (11-20: 2, 21-30: 3...), times every multiplier the Pokemon has: "shiny" or a
                // Cobblemon species label (legendary, mythical, ultra_beast, paradox...; more can be added).
                // battle_exp: XP per point of Pokemon experience won in battles.
                "taming": {
                  "enabled": true,
                  "capture": 10,
                  "capture_per_10_levels": 10,
                  "capture_multipliers": { "shiny": 2, "legendary": 5, "mythical": 5, "ultra_beast": 3, "paradox": 3 },
                  "battle_exp": 0.1
                },
                // Breeding, taming, milking and shearing animals. Off when Cobblemon is installed, unless
                // "with_cobblemon" is true. The same animal gives milking XP again only after milk_cooldown_seconds.
                "husbandry": {
                  "enabled": true,
                  "with_cobblemon": false,
                  "per_baby": 5,
                  "per_tame": 10,
                  "per_milk": 2,
                  "milk_cooldown_seconds": 300,
                  "per_shear": 3
                },
                // food made at a crafting table, furnace, smoker, campfire or a cooking mod's station
                "cooking": { "enabled": true, "per_hunger_point": 0.5 },
                // tools, weapons and armor: XP per point of durability, at least "min"
                "smithing": { "enabled": true, "per_durability": 0.02, "min": 1 },
                // XP per experience level spent
                "enchanting": { "enabled": true, "table_per_level": 10, "anvil_per_level": 5 }
              }
            }
            """;

    /**
     * ripe: only fully grown (the block's "age" at its highest), or picked with a right click.
     * times: a block property the XP is multiplied by, or "".
     */
    public record Rule(Match match, double xp, boolean ripe, String times) { }

    private static SkillsConfig current = new SkillsConfig(JsonFile.parseText(DEFAULTS));

    public final double base, perLevel;
    public final int pointsPerLevel;
    public final boolean levelUpMessage, levelUpBroadcast;
    public final int levelUpBroadcastMin;
    public final int placedLimit;
    public final long placedForgetTicks;
    private final Map<Skill, JsonObject> skills = new EnumMap<>(Skill.class);
    private final JsonObject variety;
    private final Map<Skill, List<Rule>> blocks = new EnumMap<>(Skill.class);

    private SkillsConfig(JsonObject root) {
        JsonObject curve = JsonFile.obj(root, "curve");
        base = Math.max(1, JsonFile.number(curve, "base", 100));
        perLevel = Math.max(0, JsonFile.number(curve, "per_level", 20));
        pointsPerLevel = Math.max(0, JsonFile.integer(root, "talent_points_per_level", 1));
        levelUpMessage = JsonFile.bool(root, "level_up_message", true);
        levelUpBroadcast = JsonFile.bool(root, "level_up_broadcast", true);
        levelUpBroadcastMin = JsonFile.integer(root, "level_up_broadcast_min", 1);
        JsonObject placed = JsonFile.obj(root, "placed_blocks");
        placedLimit = Math.max(0, JsonFile.integer(placed, "limit_per_chunk", 4096));
        placedForgetTicks = (long) (Math.max(0, JsonFile.number(placed, "forget_after_days", 100)) * 24000);
        variety = JsonFile.obj(root, "variety_xp");
        JsonObject all = JsonFile.obj(root, "skills");
        JsonObject defaults = JsonFile.obj(JsonFile.parseText(DEFAULTS), "skills");
        for (Skill skill : Skill.ALL) {
            JsonObject o = all.has(skill.id) ? JsonFile.obj(all, skill.id) : JsonFile.obj(defaults, skill.id);
            skills.put(skill, o);
            List<Rule> rules = new ArrayList<>();
            if (o.has("blocks") && o.get("blocks").isJsonArray()) {
                for (JsonElement e : o.getAsJsonArray("blocks")) {
                    if (!e.isJsonObject()) continue;
                    JsonObject r = e.getAsJsonObject();
                    Match match = Match.parse(JsonFile.string(r, "match", ""));
                    String mod = JsonFile.string(r, "mod", ""), without = JsonFile.string(r, "without_mod", "");
                    if (!mod.isEmpty() && !Platform.INSTANCE.isModLoaded(mod)) continue;
                    if (!without.isEmpty() && Platform.INSTANCE.isModLoaded(without)) continue;
                    if (match != null) rules.add(new Rule(match, JsonFile.number(r, "xp", 0), JsonFile.bool(r, "ripe", false),
                            JsonFile.string(r, "times", "")));
                }
            }
            blocks.put(skill, List.copyOf(rules));
        }
    }

    public static SkillsConfig get() {
        return current;
    }

    public static void load() {
        current = new SkillsConfig(JsonFile.read(Platform.INSTANCE.configDir().resolve("Nekoro/RPG/skills.json"), DEFAULTS));
    }

    public boolean enabled(Skill skill) {
        if (skill == Skill.TAMING && !Platform.INSTANCE.isModLoaded("cobblemon")) return false;
        if (skill == Skill.HUSBANDRY && Platform.INSTANCE.isModLoaded("cobblemon")
                && !JsonFile.bool(skills.get(skill), "with_cobblemon", false)) return false;
        return JsonFile.bool(skills.get(skill), "enabled", true);
    }

    /** A number of a skill's settings, e.g. number(FISHING, "xp_per_catch", 10). */
    public double number(Skill skill, String key, double fallback) {
        return JsonFile.number(skills.get(skill), key, fallback);
    }

    public boolean bool(Skill skill, String key, boolean fallback) {
        return JsonFile.bool(skills.get(skill), key, fallback);
    }

    /** A skill's object of numbers, e.g. the Taming capture multipliers (empty when missing). */
    public Map<String, Double> numbers(Skill skill, String key) {
        Map<String, Double> out = new java.util.LinkedHashMap<>();
        JsonObject o = skills.get(skill);
        if (o.has(key) && o.get(key).isJsonObject()) {
            for (Map.Entry<String, JsonElement> e : o.getAsJsonObject(key).entrySet()) {
                if (e.getValue().isJsonPrimitive() && e.getValue().getAsJsonPrimitive().isNumber()) {
                    out.put(e.getKey(), e.getValue().getAsDouble());
                }
            }
        }
        return out;
    }

    /** Nekoro Vitals: the XP bonus of a food variety tier (0 for unknown tiers). */
    public double varietyBonus(String tier) {
        return JsonFile.number(variety, tier, 0);
    }

    public List<Rule> blocks(Skill skill) {
        return blocks.get(skill);
    }

    /** XP needed to go from this level to the next one. */
    public double toNext(int level) {
        return base + perLevel * level;
    }

    /** XP needed in total to reach this level from 0. */
    public double total(int level) {
        return base * level + perLevel * (double) level * (level - 1) / 2;
    }

    /** The level reached with this much XP in total. */
    public int level(double xp) {
        if (xp <= 0) return 0;
        int level;
        if (perLevel <= 0) {
            level = (int) Math.floor(xp / base);
        } else {
            // perLevel/2 L^2 + (base - perLevel/2) L - xp = 0
            double a = perLevel / 2, b = base - perLevel / 2;
            level = (int) Math.floor((-b + Math.sqrt(b * b + 4 * a * xp)) / (2 * a));
        }
        while (level > 0 && total(level) > xp) level--;
        while (total(level + 1) <= xp) level++;
        return level;
    }
}
