package dev.xardas.nekororpg.talent;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import dev.xardas.nekororpg.JsonFile;
import dev.xardas.nekororpg.NekoroRPG;
import dev.xardas.nekororpg.Platform;
import dev.xardas.nekororpg.Skill;

/**
 * config/Nekoro/RPG/talents.json: every skill's talent tree. The server reads the file and sends the talents that
 * apply (mod conditions checked) to each player's game, which builds the same objects from that text.
 */
public final class Talents {
    static final String DEFAULTS = """
            {
              // Players may take back all talents of a skill and get the points back (button on the talent screen).
              "allow_reset": true,
              // Hunger for every extra block the area miner and vein miner break (4 = one hunger point; breaking a
              // block by hand costs 0.005). 0 = no more than normal.
              "extra_block_exhaustion": 0.2,
              // Talent trees, one list per skill. Each talent:
              //   "id": unique name (its text is in the language file: nekororpg.talent.<id> and .desc);
              //   "x", "y": place in the tree (columns 0-4, rows from 0 at the top);
              //   "ranks": how many times it can be learned; "cost": talent points per rank (one number or a list);
              //   "level": skill level needed for each rank (one number or a list);
              //   "requires": talents needed first, "id" (rank 1) or "id:3" (rank 3);
              //   "effect" and "value" (per rank, e.g. 0.1 x 3 ranks = +30 %):
              //     break_speed (faster breaking of "blocks"), double_drops (chance, "blocks" not placed by players),
              //     vein_miner (sneak while breaking one of "blocks": breaks up to value x rank connected ones),
              //     area_miner (without sneaking: also breaks the 3 x 3 around the broken one, only the same block
              //     and only if it is one of "blocks"; value x rank
              //     layers deep), double_jump (value x rank jumps in the air),
              //     auto_smelt ("blocks" drop what a furnace makes of their drops), replant (ripe crops plant
              //     themselves again from their own seeds), durability (chance that "items" take no damage),
              //     xp_boost (more XP in this skill), double_catch (fishing), lifesteal (heal part of melee
              //     damage), projectile_damage, damage_reduction (from mobs), twins (husbandry), extra_output
              //     (chance of one more crafted "items"; "food" = anything edible), refund_levels (enchanting
              //     table and anvil), pokemon_exp (Cobblemon: more battle experience for your Pokemon),
              //     attribute ("attribute" id, "operation": add_value, add_multiplied_base or add_multiplied_total);
              //   "blocks" / "items": ids, #tags or ids with *; "icon": an item id;
              //   "format": "percent" or "number" to change how the value is shown;
              //   "mod" / "without_mod": the talent exists only with / without that mod.
              // Every learned talent can be switched off and on again on the talent screen (right click).
              "skills": {
                "mining": [
                  { "id": "mining_speed", "x": 1, "y": 0, "ranks": 5, "cost": 1, "level": [1, 5, 10, 20, 30],
                    "effect": "break_speed", "value": 0.1, "blocks": ["#minecraft:mineable/pickaxe"], "icon": "minecraft:golden_pickaxe" },
                  { "id": "pickaxe_care", "x": 3, "y": 0, "ranks": 5, "cost": 1, "level": [2, 6, 12, 22, 32],
                    "effect": "durability", "value": 0.1, "items": ["#minecraft:pickaxes"], "icon": "minecraft:iron_ingot" },
                  { "id": "mining_double", "x": 1, "y": 1, "ranks": 4, "cost": 2, "level": [10, 20, 35, 50], "requires": ["mining_speed:2"],
                    "effect": "double_drops", "value": 0.05, "blocks": ["#c:ores", "minecraft:ancient_debris"], "icon": "minecraft:diamond" },
                  { "id": "vein_miner", "x": 3, "y": 1, "ranks": 3, "cost": 3, "level": [15, 30, 45], "requires": ["pickaxe_care"],
                    "effect": "vein_miner", "value": 8, "blocks": ["#c:ores", "minecraft:ancient_debris"], "icon": "minecraft:raw_iron" },
                  { "id": "area_miner", "x": 0, "y": 2, "ranks": 3, "cost": [4, 3, 3], "level": [20, 40, 60], "requires": ["mining_speed:3"],
                    "effect": "area_miner", "value": 1, "blocks": ["#minecraft:mineable/pickaxe"],
                    "icon": "minecraft:iron_pickaxe" },
                  { "id": "auto_smelt", "x": 2, "y": 2, "ranks": 1, "cost": 5, "level": 25, "requires": ["mining_double", "vein_miner"],
                    "effect": "auto_smelt", "blocks": ["#c:ores"], "icon": "minecraft:furnace" },
                  { "id": "mining_xp", "x": 2, "y": 3, "ranks": 3, "cost": 2, "level": [20, 40, 60], "requires": ["auto_smelt"],
                    "effect": "xp_boost", "value": 0.1, "icon": "minecraft:experience_bottle" }
                ],
                "woodcutting": [
                  { "id": "chop_speed", "x": 1, "y": 0, "ranks": 5, "cost": 1, "level": [1, 5, 10, 20, 30],
                    "effect": "break_speed", "value": 0.1,
                    "blocks": ["#minecraft:logs", "#dynamictrees:branches", "#dynamictrees:stripped_branches", "dynamictrees:trunk_shell"], "icon": "minecraft:golden_axe" },
                  { "id": "axe_care", "x": 3, "y": 0, "ranks": 5, "cost": 1, "level": [2, 6, 12, 22, 32],
                    "effect": "durability", "value": 0.1, "items": ["#minecraft:axes"], "icon": "minecraft:iron_ingot" },
                  { "id": "wood_double", "x": 1, "y": 1, "ranks": 4, "cost": 2, "level": [10, 20, 35, 50], "requires": ["chop_speed:2"],
                    "without_mod": "dynamictrees", "effect": "double_drops", "value": 0.05, "blocks": ["#minecraft:logs"], "icon": "minecraft:oak_log" },
                  { "id": "tree_feller", "x": 3, "y": 1, "ranks": 3, "cost": 3, "level": [15, 30, 45], "requires": ["axe_care"],
                    "without_mod": "dynamictrees", "effect": "vein_miner", "value": 16, "blocks": ["#minecraft:logs"], "icon": "minecraft:oak_sapling" },
                  { "id": "woodcutting_xp", "x": 2, "y": 2, "ranks": 3, "cost": 2, "level": [20, 40, 60], "requires": ["chop_speed:3"],
                    "effect": "xp_boost", "value": 0.1, "icon": "minecraft:experience_bottle" }
                ],
                "farming": [
                  { "id": "harvest", "x": 1, "y": 0, "ranks": 4, "cost": 1, "level": [1, 8, 16, 28],
                    "effect": "vein_miner", "value": 4,
                    "blocks": ["#minecraft:crops", "#c:crops", "nekorovitals:*_crop", "minecraft:nether_wart"], "icon": "minecraft:golden_hoe" },
                  { "id": "replant", "x": 3, "y": 0, "ranks": 1, "cost": 2, "level": 5,
                    "effect": "replant", "blocks": ["#minecraft:crops", "#c:crops", "minecraft:nether_wart"], "icon": "minecraft:wheat_seeds" },
                  { "id": "farming_double", "x": 2, "y": 1, "ranks": 4, "cost": 2, "level": [10, 20, 35, 50], "requires": ["harvest:2"],
                    "effect": "double_drops", "value": 0.05,
                    "blocks": ["#minecraft:crops", "#c:crops", "nekorovitals:*_crop", "minecraft:nether_wart", "minecraft:melon", "minecraft:pumpkin"],
                    "icon": "minecraft:wheat" },
                  { "id": "farming_xp", "x": 2, "y": 2, "ranks": 3, "cost": 2, "level": [20, 40, 60], "requires": ["farming_double"],
                    "effect": "xp_boost", "value": 0.1, "icon": "minecraft:experience_bottle" }
                ],
                "fishing": [
                  { "id": "fishing_luck", "x": 1, "y": 0, "ranks": 4, "cost": 1, "level": [1, 8, 16, 28],
                    "effect": "attribute", "attribute": "minecraft:generic.luck", "operation": "add_value", "value": 0.5, "icon": "minecraft:rabbit_foot" },
                  { "id": "rod_care", "x": 3, "y": 0, "ranks": 3, "cost": 1, "level": [2, 10, 20],
                    "effect": "durability", "value": 0.15, "items": ["#minecraft:enchantable/fishing"], "icon": "minecraft:string" },
                  { "id": "double_catch", "x": 2, "y": 1, "ranks": 4, "cost": 2, "level": [5, 15, 30, 45], "requires": ["fishing_luck:2"],
                    "effect": "double_catch", "value": 0.05, "icon": "minecraft:cod" },
                  { "id": "fishing_xp", "x": 2, "y": 2, "ranks": 3, "cost": 2, "level": [20, 40, 60], "requires": ["double_catch"],
                    "effect": "xp_boost", "value": 0.1, "icon": "minecraft:experience_bottle" }
                ],
                "melee": [
                  { "id": "strength", "x": 1, "y": 0, "ranks": 5, "cost": 1, "level": [1, 5, 10, 20, 30],
                    "effect": "attribute", "attribute": "minecraft:generic.attack_damage", "operation": "add_multiplied_total", "value": 0.03,
                    "icon": "minecraft:iron_sword" },
                  { "id": "swiftness", "x": 3, "y": 0, "ranks": 5, "cost": 1, "level": [2, 6, 12, 22, 32],
                    "effect": "attribute", "attribute": "minecraft:generic.attack_speed", "operation": "add_multiplied_total", "value": 0.03,
                    "icon": "minecraft:feather" },
                  { "id": "sword_care", "x": 1, "y": 1, "ranks": 5, "cost": 1, "level": [5, 10, 15, 25, 35], "requires": ["strength"],
                    "effect": "durability", "value": 0.1, "items": ["#minecraft:swords"], "icon": "minecraft:iron_ingot" },
                  { "id": "lifesteal", "x": 3, "y": 1, "ranks": 3, "cost": 3, "level": [15, 30, 45], "requires": ["strength:3", "swiftness:2"],
                    "effect": "lifesteal", "value": 0.03, "icon": "minecraft:glistering_melon_slice" },
                  { "id": "melee_xp", "x": 2, "y": 2, "ranks": 3, "cost": 2, "level": [20, 40, 60], "requires": ["lifesteal"],
                    "effect": "xp_boost", "value": 0.1, "icon": "minecraft:experience_bottle" }
                ],
                "archery": [
                  { "id": "sharp_arrows", "x": 1, "y": 0, "ranks": 5, "cost": 1, "level": [1, 5, 10, 20, 30],
                    "effect": "projectile_damage", "value": 0.05, "icon": "minecraft:arrow" },
                  { "id": "bow_care", "x": 3, "y": 0, "ranks": 5, "cost": 1, "level": [2, 6, 12, 22, 32],
                    "effect": "durability", "value": 0.1, "items": ["#minecraft:enchantable/bow", "#minecraft:enchantable/crossbow"],
                    "icon": "minecraft:string" },
                  { "id": "archery_xp", "x": 2, "y": 1, "ranks": 3, "cost": 2, "level": [20, 40, 60], "requires": ["sharp_arrows:3"],
                    "effect": "xp_boost", "value": 0.1, "icon": "minecraft:experience_bottle" }
                ],
                "defense": [
                  { "id": "toughness", "x": 1, "y": 0, "ranks": 5, "cost": 1, "level": [1, 5, 10, 20, 30],
                    "effect": "damage_reduction", "value": 0.03, "icon": "minecraft:shield" },
                  { "id": "armor_care", "x": 3, "y": 0, "ranks": 5, "cost": 1, "level": [2, 6, 12, 22, 32],
                    "effect": "durability", "value": 0.1, "items": ["#minecraft:enchantable/armor"], "icon": "minecraft:iron_ingot" },
                  { "id": "vitality", "x": 1, "y": 1, "ranks": 3, "cost": 2, "level": [10, 25, 40], "requires": ["toughness:2"],
                    "effect": "attribute", "attribute": "minecraft:generic.max_health", "operation": "add_value", "value": 2,
                    "icon": "minecraft:golden_apple" },
                  { "id": "steadfast", "x": 3, "y": 1, "ranks": 3, "cost": 1, "level": [8, 18, 28], "requires": ["armor_care"],
                    "effect": "attribute", "attribute": "minecraft:generic.knockback_resistance", "operation": "add_value", "value": 0.1,
                    "format": "percent", "icon": "minecraft:anvil" },
                  { "id": "defense_xp", "x": 2, "y": 2, "ranks": 3, "cost": 2, "level": [20, 40, 60], "requires": ["vitality"],
                    "effect": "xp_boost", "value": 0.1, "icon": "minecraft:experience_bottle" }
                ],
                "agility": [
                  { "id": "quick_feet", "x": 1, "y": 0, "ranks": 5, "cost": 1, "level": [1, 5, 10, 20, 30],
                    "effect": "attribute", "attribute": "minecraft:generic.movement_speed", "operation": "add_multiplied_base", "value": 0.02,
                    "icon": "minecraft:sugar" },
                  { "id": "soft_landing", "x": 3, "y": 0, "ranks": 3, "cost": 1, "level": [3, 10, 20],
                    "effect": "attribute", "attribute": "minecraft:generic.safe_fall_distance", "operation": "add_value", "value": 1,
                    "icon": "minecraft:feather" },
                  { "id": "step_assist", "x": 1, "y": 1, "ranks": 1, "cost": 4, "level": 20, "requires": ["quick_feet:2"],
                    "effect": "attribute", "attribute": "minecraft:generic.step_height", "operation": "add_value", "value": 0.4,
                    "icon": "minecraft:oak_stairs" },
                  { "id": "swimmer", "x": 3, "y": 1, "ranks": 3, "cost": 1, "level": [5, 15, 25], "requires": ["soft_landing"],
                    "effect": "attribute", "attribute": "minecraft:generic.water_movement_efficiency", "operation": "add_value", "value": 0.15,
                    "format": "percent", "icon": "minecraft:prismarine_shard" },
                  { "id": "double_jump", "x": 0, "y": 2, "ranks": 2, "cost": [4, 6], "level": [25, 50], "requires": ["quick_feet:3"],
                    "effect": "double_jump", "value": 1, "icon": "minecraft:rabbit_foot" },
                  { "id": "agility_xp", "x": 2, "y": 2, "ranks": 3, "cost": 2, "level": [20, 40, 60], "requires": ["step_assist"],
                    "effect": "xp_boost", "value": 0.1, "icon": "minecraft:experience_bottle" }
                ],
                "taming": [
                  { "id": "coaching", "x": 1, "y": 0, "ranks": 5, "cost": 1, "level": [1, 5, 10, 20, 30],
                    "effect": "pokemon_exp", "value": 0.05, "icon": "cobblemon:exp_candy_s" },
                  { "id": "taming_xp", "x": 3, "y": 0, "ranks": 3, "cost": 2, "level": [10, 30, 50],
                    "effect": "xp_boost", "value": 0.1, "icon": "minecraft:experience_bottle" }
                ],
                "husbandry": [
                  { "id": "twins", "x": 1, "y": 0, "ranks": 3, "cost": 2, "level": [5, 15, 30],
                    "effect": "twins", "value": 0.1, "icon": "minecraft:egg" },
                  { "id": "husbandry_xp", "x": 3, "y": 0, "ranks": 3, "cost": 2, "level": [10, 30, 50],
                    "effect": "xp_boost", "value": 0.1, "icon": "minecraft:experience_bottle" }
                ],
                "cooking": [
                  { "id": "generous_cook", "x": 1, "y": 0, "ranks": 4, "cost": 1, "level": [3, 10, 20, 35],
                    "effect": "extra_output", "value": 0.05, "items": ["food"], "icon": "minecraft:bread" },
                  { "id": "cooking_xp", "x": 3, "y": 0, "ranks": 3, "cost": 2, "level": [10, 30, 50],
                    "effect": "xp_boost", "value": 0.1, "icon": "minecraft:experience_bottle" }
                ],
                "smithing": [
                  { "id": "tool_care", "x": 1, "y": 0, "ranks": 4, "cost": 1, "level": [3, 10, 20, 35],
                    "effect": "durability", "value": 0.05, "items": ["*:*"], "icon": "minecraft:anvil" },
                  { "id": "smithing_xp", "x": 3, "y": 0, "ranks": 3, "cost": 2, "level": [10, 30, 50],
                    "effect": "xp_boost", "value": 0.1, "icon": "minecraft:experience_bottle" }
                ],
                "enchanting": [
                  { "id": "refund", "x": 1, "y": 0, "ranks": 4, "cost": 1, "level": [3, 10, 20, 35],
                    "effect": "refund_levels", "value": 0.05, "icon": "minecraft:lapis_lazuli" },
                  { "id": "enchanting_xp", "x": 3, "y": 0, "ranks": 3, "cost": 2, "level": [10, 30, 50],
                    "effect": "xp_boost", "value": 0.1, "icon": "minecraft:experience_bottle" }
                ]
              }
            }
            """;

    private static Talents server = parse(JsonFile.parseText(DEFAULTS), true);

    public final boolean allowReset;
    /** Exhaustion for every extra block of the area miner and vein miner (user, 2026-12-03: they should cost hunger). */
    public final double extraBlockExhaustion;
    private final Map<Skill, List<TalentDef>> bySkill = new EnumMap<>(Skill.class);
    private final Map<String, TalentDef> byId = new HashMap<>();
    /** The talents that apply, as JSON text for the players' games. */
    public final String json;

    private Talents(boolean allowReset, double extraBlockExhaustion, Map<Skill, List<TalentDef>> skills, String json) {
        this.allowReset = allowReset;
        this.extraBlockExhaustion = Math.max(0, extraBlockExhaustion);
        this.json = json;
        for (Skill skill : Skill.ALL) bySkill.put(skill, List.copyOf(skills.getOrDefault(skill, List.of())));
        bySkill.values().forEach(list -> list.forEach(d -> byId.putIfAbsent(d.id, d)));
    }

    /** checkMods: drop talents whose "mod" / "without_mod" condition fails (the client gets them already checked). */
    private static Talents parse(JsonObject root, boolean checkMods) {
        JsonObject skills = JsonFile.obj(root, "skills");
        Map<Skill, List<TalentDef>> out = new EnumMap<>(Skill.class);
        JsonObject kept = new JsonObject();
        java.util.Set<String> seen = new java.util.HashSet<>();
        for (Skill skill : Skill.ALL) {
            List<TalentDef> list = new ArrayList<>();
            JsonArray keptList = new JsonArray();
            JsonElement e = skills.get(skill.id);
            if (e != null && e.isJsonArray()) {
                for (JsonElement t : e.getAsJsonArray()) {
                    if (!t.isJsonObject()) continue;
                    TalentDef def = TalentDef.parse(skill, t.getAsJsonObject(),
                            checkMods ? Platform.INSTANCE::isModLoaded : mod -> true);
                    if (def == null) continue;
                    if (!seen.add(def.id)) {
                        NekoroRPG.LOGGER.warn("Nekoro RPG: talent id \"{}\" is used twice; only the first counts", def.id);
                        continue;
                    }
                    list.add(def);
                    keptList.add(t);
                }
            }
            out.put(skill, list);
            kept.add(skill.id, keptList);
        }
        JsonObject sent = new JsonObject();
        boolean reset = JsonFile.bool(root, "allow_reset", true);
        sent.addProperty("allow_reset", reset);
        sent.add("skills", kept);
        return new Talents(reset, JsonFile.number(root, "extra_block_exhaustion", 0.2), out, sent.toString());
    }

    public static Talents get() {
        return server;
    }

    public static void load() {
        server = parse(JsonFile.read(Platform.INSTANCE.configDir().resolve("Nekoro/RPG/talents.json"), DEFAULTS), true);
    }

    /** The talents the server sent (client side). */
    public static Talents fromServer(String json) {
        try {
            return parse(JsonFile.parseText(json), false);
        } catch (Exception e) {
            NekoroRPG.LOGGER.warn("Nekoro RPG: could not read the talents from the server", e);
            return parse(new JsonObject(), false);
        }
    }

    public List<TalentDef> of(Skill skill) {
        return bySkill.get(skill);
    }

    public TalentDef byId(String id) {
        return byId.get(id);
    }

    public Iterable<TalentDef> all() {
        return byId.values();
    }
}
