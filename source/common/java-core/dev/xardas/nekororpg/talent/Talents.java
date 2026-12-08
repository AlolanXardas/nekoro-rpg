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
    static final String DEFAULTS = String.join("",
            """
            {
              // Players may take back all talents of a skill and get the points back (button on the talent screen).
              "allow_reset": true,
              // What taking back a skill's talents costs: "count" x "item" for every "every_levels" levels of that
              // skill, free up to "free_up_to_level". A skill can have its own values under its id, e.g.
              // "mining": { "item": "minecraft:emerald", "count": 2, "every_levels": 10, "free_up_to_level": 9 }
              // (operators set them in the tree editor). Creative players pay nothing.
              "reset": { "item": "minecraft:diamond", "count": 1, "every_levels": 10, "free_up_to_level": 9 },
              // Hunger for every extra block the area miner and vein miner break (4 = one hunger point; breaking a
              // block by hand costs 0.005). 0 = no more than normal.
              "extra_block_exhaustion": 0.2,
              // Items and XP of the extra blocks the area miner and vein miner break appear at the player's feet.
              "extra_drops_at_player": true,
              // Talent trees, one list per skill. Each talent:
              //   "id": unique name (its text is in the language file: nekororpg.talent.<id> and .desc);
              //   "x", "y": place in the tree (columns 0-7, rows from 0 at the top);
              //   "ranks": how many times it can be learned; "cost": talent points per rank (one number or a list);
              //   "level": skill level needed for each rank (one number or a list);
              //   "requires": talents linked to this one by a line, "id" or "id:3" (counts from rank 3). Links work
              //   both ways, so a path can be walked in any direction;
              //   "links_needed": how many linked talents must be learned first (default: as many as "requires"
              //   lists; 0 = can be learned without any, a starting talent);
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
              //   "mod" / "without_mod": the bonus works only with / without that mod (the talent stays in the tree
              //   and says so);
              //   "name" / "desc": text shown instead of the language file's (%s in desc = the value);
              //   "note": a note only operators see in the tree editor (talents without "effect" do nothing).
              // Operators can edit the trees in game: the book next to the X on a talent screen.
              // Every learned talent can be switched off and on again on the talent screen (right click).
              "skills": {
                "mining": [
                  { "id": "mining_s0", "x": 3, "y": 0, "ranks": 1, "cost": 1, "level": 1, "links_needed": 0, "effect": "break_speed", "value": 0.05, "blocks": ["#minecraft:mineable/pickaxe"], "icon": "minecraft:golden_pickaxe" },
                  { "id": "mining_s1", "x": 3, "y": 1, "ranks": 1, "cost": 2, "level": 5, "requires": ["mining_s0"], "links_needed": 1, "effect": "durability", "value": 0.05, "items": ["#minecraft:pickaxes"], "icon": "minecraft:iron_ingot" },
                  { "id": "mining_st", "x": 2, "y": 1, "ranks": 1, "cost": 2, "level": 11, "requires": ["mining_s1"], "links_needed": 1, "effect": "xp_boost", "value": 0.1, "icon": "minecraft:experience_bottle" },
                  { "id": "mining_l1", "x": 4, "y": 1, "ranks": 1, "cost": 2, "level": 11, "requires": ["mining_s1"], "links_needed": 1, "effect": "attribute", "value": 0.5, "attribute": "minecraft:player.block_interaction_range", "operation": "add_value", "icon": "minecraft:stick" },
                  { "id": "mining_s2", "x": 3, "y": 2, "ranks": 1, "cost": 2, "level": 11, "requires": ["mining_s1"], "links_needed": 1, "effect": "break_speed", "value": 0.05, "blocks": ["#minecraft:mineable/pickaxe"], "icon": "minecraft:golden_pickaxe" },
                  { "id": "mining_l2", "x": 5, "y": 1, "ranks": 1, "cost": 5, "level": 29, "requires": ["mining_l1"], "links_needed": 1, "effect": "potion", "value": 1, "potion": "minecraft:night_vision", "when": "underground", "icon": "minecraft:lantern" },
                  { "id": "mining_a1", "x": 2, "y": 2, "ranks": 1, "cost": 3, "level": 19, "requires": ["mining_s2"], "links_needed": 1, "effect": "break_speed", "value": 0.06, "blocks": ["#minecraft:mineable/pickaxe"], "icon": "minecraft:golden_pickaxe" },
                  { "id": "mining_s3", "x": 3, "y": 3, "ranks": 1, "cost": 3, "level": 19, "requires": ["mining_s2"], "links_needed": 1, "effect": "durability", "value": 0.05, "items": ["#minecraft:pickaxes"], "icon": "minecraft:iron_ingot" },
                  { "id": "mining_a2", "x": 1, "y": 2, "ranks": 1, "cost": 3, "level": 27, "requires": ["mining_a1"], "links_needed": 1, "effect": "break_speed", "value": 0.06, "blocks": ["#minecraft:mineable/pickaxe"], "icon": "minecraft:golden_pickaxe" },
                  { "id": "mining_o1", "x": 4, "y": 3, "ranks": 1, "cost": 3, "level": 27, "requires": ["mining_s3"], "links_needed": 1, "effect": "double_drops", "value": 0.03, "blocks": ["#c:ores", "minecraft:ancient_debris"], "icon": "minecraft:diamond" },
                  { "id": "mining_s4", "x": 3, "y": 4, "ranks": 1, "cost": 3, "level": 27, "requires": ["mining_s3"], "links_needed": 1, "effect": "less_hunger", "value": 0.25, "when": "breaking", "blocks": ["#minecraft:mineable/pickaxe", "#minecraft:mineable/shovel"], "icon": "minecraft:bread" },
                  { "id": "mining_a3", "x": 0, "y": 2, "ranks": 1, "cost": 7, "level": 46, "requires": ["mining_a2"], "links_needed": 1, "effect": "area_miner", "value": 1, "blocks": ["#minecraft:mineable/pickaxe"], "icon": "minecraft:iron_pickaxe" },
                  { "id": "mining_o2", "x": 5, "y": 3, "ranks": 1, "cost": 4, "level": 36, "requires": ["mining_o1"], "links_needed": 1, "effect": "double_drops", "value": 0.03, "blocks": ["#c:ores", "minecraft:ancient_debris"], "icon": "minecraft:diamond" },
                  { "id": "mining_s5", "x": 3, "y": 5, "ranks": 1, "cost": 4, "level": 36, "requires": ["mining_s4"], "links_needed": 1, "effect": "break_speed", "value": 0.06, "blocks": ["#minecraft:mineable/pickaxe"], "icon": "minecraft:golden_pickaxe" },
                  { "id": "mining_c1", "x": 0, "y": 3, "ranks": 1, "cost": 4, "level": 45, "requires": ["mining_a3"], "links_needed": 1, "effect": "potion", "value": 1, "potion": "minecraft:haste", "when": "holding", "items": ["#minecraft:pickaxes"], "icon": "minecraft:golden_pickaxe" },
                  { "id": "mining_o3", "x": 6, "y": 3, "ranks": 1, "cost": 8, "level": 55, "requires": ["mining_o2"], "links_needed": 1, "effect": "vein_miner", "value": 8, "blocks": ["#c:ores", "minecraft:ancient_debris"], "icon": "minecraft:raw_iron" },
                  { "id": "mining_b1", "x": 2, "y": 5, "ranks": 1, "cost": 4, "level": 45, "requires": ["mining_s5"], "links_needed": 1, "effect": "break_speed", "value": 0.07, "blocks": ["#minecraft:mineable/pickaxe"], "icon": "minecraft:golden_pickaxe" },
                  { "id": "mining_s6", "x": 3, "y": 6, "ranks": 1, "cost": 4, "level": 45, "requires": ["mining_s5"], "links_needed": 1, "effect": "durability", "value": 0.06, "items": ["#minecraft:pickaxes"], "icon": "minecraft:iron_ingot" },
                  { "id": "mining_c2", "x": 0, "y": 4, "ranks": 1, "cost": 5, "level": 54, "requires": ["mining_c1"], "links_needed": 1, "effect": "attribute", "value": 2, "attribute": "minecraft:player.mining_efficiency", "operation": "add_value", "icon": "minecraft:redstone" },
                  { "id": "mining_o4", "x": 6, "y": 4, "ranks": 1, "cost": 5, "level": 54, "requires": ["mining_o3"], "links_needed": 1, "effect": "block_xp", "value": 0.5, "blocks": ["#c:ores", "minecraft:ancient_debris"], "icon": "minecraft:experience_bottle" },
                  { "id": "mining_b2", "x": 1, "y": 5, "ranks": 1, "cost": 5, "level": 54, "requires": ["mining_b1"], "links_needed": 1, "effect": "break_speed", "value": 0.07, "blocks": ["#minecraft:mineable/pickaxe"], "icon": "minecraft:golden_pickaxe" },
                  { "id": "mining_p1", "x": 4, "y": 6, "ranks": 1, "cost": 5, "level": 54, "requires": ["mining_s6"], "links_needed": 1, "effect": "double_drops", "value": 0.04, "blocks": ["#c:ores", "minecraft:ancient_debris"], "icon": "minecraft:diamond" },
                  { "id": "mining_s7", "x": 3, "y": 7, "ranks": 1, "cost": 5, "level": 54, "requires": ["mining_s6"], "links_needed": 1, "effect": "attribute", "value": 1.0, "attribute": "minecraft:player.submerged_mining_speed", "operation": "add_multiplied_base", "icon": "minecraft:prismarine_shard" },
                  { "id": "mining_b3", "x": 0, "y": 5, "ranks": 1, "cost": 10, "level": 75, "requires": ["mining_b2", "mining_c2"], "links_needed": 1, "effect": "area_miner", "value": 1, "blocks": ["#minecraft:mineable/pickaxe"], "icon": "minecraft:diamond_pickaxe" },
                  { "id": "mining_q1", "x": 6, "y": 5, "ranks": 1, "cost": 5, "level": 65, "requires": ["mining_o4"], "links_needed": 1, "effect": "double_drops", "value": 0.04, "blocks": ["#c:ores", "minecraft:ancient_debris"], "icon": "minecraft:diamond" },
                  { "id": "mining_p2", "x": 5, "y": 6, "ranks": 1, "cost": 5, "level": 65, "requires": ["mining_p1"], "links_needed": 1, "effect": "double_drops", "value": 0.04, "blocks": ["#c:ores", "minecraft:ancient_debris"], "icon": "minecraft:diamond" },
                  { "id": "mining_f1", "x": 2, "y": 7, "ranks": 1, "cost": 5, "level": 65, "requires": ["mining_s7"], "links_needed": 1, "effect": "effect_immunity", "potions": ["minecraft:mining_fatigue"], "icon": "minecraft:prismarine_crystals" },
                  { "id": "mining_s8", "x": 3, "y": 8, "ranks": 1, "cost": 10, "level": 75, "requires": ["mining_s7"], "links_needed": 1, "effect": "auto_smelt", "blocks": ["#c:ores"], "icon": "minecraft:furnace" },
                  { "id": "mining_p3", "x": 6, "y": 6, "ranks": 1, "cost": 11, "level": 85, "requires": ["mining_p2", "mining_q1"], "links_needed": 1, "effect": "vein_miner", "value": 16, "blocks": ["#c:ores", "minecraft:ancient_debris"], "icon": "minecraft:raw_gold" },
                  { "id": "mining_p4", "x": 6, "y": 7, "ranks": 1, "cost": 12, "level": 96, "requires": ["mining_p3"], "links_needed": 1, "effect": "double_drops", "value": 0.08, "blocks": ["#c:ores", "minecraft:ancient_debris"], "icon": "minecraft:emerald" }
                ],
                "woodcutting": [
                  { "id": "woodcutting_t0", "x": 3, "y": 6, "ranks": 1, "cost": 2, "level": 1, "links_needed": 0, "effect": "break_speed", "value": 0.06, "blocks": ["#minecraft:logs", "#dynamictrees:branches", "#dynamictrees:stripped_branches", "dynamictrees:trunk_shell"], "icon": "minecraft:golden_axe" },
                  { "id": "woodcutting_t1", "x": 3, "y": 5, "ranks": 1, "cost": 2, "level": 8, "requires": ["woodcutting_t0"], "links_needed": 1, "effect": "less_hunger", "value": 0.25, "when": "breaking", "blocks": ["#minecraft:logs", "#dynamictrees:branches", "#dynamictrees:stripped_branches", "dynamictrees:trunk_shell"], "icon": "minecraft:bread" },
                  { "id": "woodcutting_g1", "x": 2, "y": 6, "ranks": 1, "cost": 2, "level": 8, "requires": ["woodcutting_t0"], "links_needed": 1, "effect": "durability", "value": 0.08, "items": ["#minecraft:axes"], "icon": "minecraft:iron_ingot" },
                  { "id": "woodcutting_g2", "x": 4, "y": 6, "ranks": 1, "cost": 2, "level": 8, "requires": ["woodcutting_t0"], "links_needed": 1, "effect": "xp_boost", "value": 0.1, "icon": "minecraft:experience_bottle" },
                  { "id": "woodcutting_t2", "x": 3, "y": 4, "ranks": 1, "cost": 3, "level": 18, "requires": ["woodcutting_t1"], "links_needed": 1, "effect": "break_speed", "value": 0.06, "blocks": ["#minecraft:logs", "#dynamictrees:branches", "#dynamictrees:stripped_branches", "dynamictrees:trunk_shell"], "icon": "minecraft:golden_axe" },
                  { "id": "woodcutting_g3", "x": 1, "y": 7, "ranks": 1, "cost": 7, "level": 28, "requires": ["woodcutting_g1"], "links_needed": 1, "effect": "durability", "value": 0.2, "items": ["#minecraft:axes"], "icon": "minecraft:netherite_ingot" },
                  { "id": "woodcutting_g4", "x": 5, "y": 7, "ranks": 1, "cost": 3, "level": 18, "requires": ["woodcutting_g2"], "links_needed": 1, "effect": "attribute", "value": 2, "attribute": "minecraft:generic.safe_fall_distance", "operation": "add_value", "icon": "minecraft:vine" },
                  { "id": "woodcutting_t3", "x": 3, "y": 3, "ranks": 1, "cost": 4, "level": 29, "requires": ["woodcutting_t2"], "links_needed": 1, "effect": "potion", "value": 1, "potion": "minecraft:haste", "when": "holding", "items": ["#minecraft:axes"], "icon": "minecraft:golden_axe" },
                  { "id": "woodcutting_l0", "x": 2, "y": 4, "ranks": 1, "cost": 4, "level": 29, "requires": ["woodcutting_t2"], "links_needed": 1, "effect": "double_drops", "value": 0.05, "blocks": ["#minecraft:leaves"], "icon": "minecraft:apple" },
                  { "id": "woodcutting_r0", "x": 4, "y": 4, "ranks": 1, "cost": 4, "level": 29, "requires": ["woodcutting_t2"], "links_needed": 1, "effect": "extra_output", "value": 0.1, "items": ["#minecraft:planks", "minecraft:stick"], "icon": "minecraft:oak_planks" },
                  { "id": "woodcutting_t4", "x": 3, "y": 2, "ranks": 1, "cost": 5, "level": 42, "requires": ["woodcutting_t3"], "links_needed": 1, "effect": "break_speed", "value": 0.08, "blocks": ["#minecraft:logs", "#dynamictrees:branches", "#dynamictrees:stripped_branches", "dynamictrees:trunk_shell"], "icon": "minecraft:golden_axe" },
                  { "id": "woodcutting_l1", "x": 1, "y": 3, "ranks": 1, "cost": 5, "level": 42, "requires": ["woodcutting_l0"], "links_needed": 1, "effect": "break_speed", "value": 1.0, "blocks": ["#minecraft:leaves"], "icon": "minecraft:shears" },
                  { "id": "woodcutting_r1", "x": 5, "y": 3, "ranks": 1, "cost": 5, "level": 42, "requires": ["woodcutting_r0"], "links_needed": 1, "effect": "held_damage", "value": 0.06, "items": ["#minecraft:axes"], "icon": "minecraft:iron_axe" },
                  { "id": "woodcutting_t5", "x": 3, "y": 1, "ranks": 1, "cost": 6, "level": 56, "requires": ["woodcutting_t4"], "links_needed": 1, "effect": "attribute", "value": 0.5, "attribute": "minecraft:player.block_interaction_range", "operation": "add_value", "icon": "minecraft:stick" },
                  { "id": "woodcutting_k0", "x": 0, "y": 2, "ranks": 1, "cost": 6, "level": 56, "requires": ["woodcutting_l1"], "links_needed": 1, "effect": "double_drops", "value": 0.05, "blocks": ["#minecraft:leaves"], "icon": "minecraft:apple" },
                  { "id": "woodcutting_k6", "x": 6, "y": 2, "ranks": 1, "cost": 6, "level": 56, "requires": ["woodcutting_r1"], "links_needed": 1, "effect": "extra_output", "value": 0.1, "items": ["#minecraft:planks", "minecraft:stick"], "icon": "minecraft:oak_planks" },
                  { "id": "woodcutting_k3", "x": 3, "y": 0, "ranks": 1, "cost": 14, "level": 81, "requires": ["woodcutting_t5"], "links_needed": 1, "effect": "break_speed", "value": 0.25, "blocks": ["#minecraft:logs", "#dynamictrees:branches", "#dynamictrees:stripped_branches", "dynamictrees:trunk_shell"], "icon": "minecraft:netherite_axe" },
                  { "id": "woodcutting_x1", "x": 0, "y": 1, "ranks": 1, "cost": 7, "level": 71, "requires": ["woodcutting_k0", "woodcutting_k1"], "links_needed": 1, "without_mod": "dynamictrees", "effect": "vein_miner", "value": 16, "blocks": ["#minecraft:logs"], "icon": "minecraft:oak_sapling" },
                  { "id": "woodcutting_k1", "x": 1, "y": 1, "ranks": 1, "cost": 7, "level": 71, "requires": ["woodcutting_k0"], "links_needed": 1, "effect": "double_drops", "value": 0.06, "blocks": ["#minecraft:leaves"], "icon": "minecraft:apple" },
                  { "id": "woodcutting_k5", "x": 5, "y": 1, "ranks": 1, "cost": 7, "level": 71, "requires": ["woodcutting_k6"], "links_needed": 1, "effect": "held_damage", "value": 0.08, "items": ["#minecraft:axes"], "icon": "minecraft:iron_axe" },
                  { "id": "woodcutting_x2", "x": 6, "y": 1, "ranks": 1, "cost": 7, "level": 71, "requires": ["woodcutting_k5", "woodcutting_k6"], "links_needed": 1, "without_mod": "dynamictrees", "effect": "double_drops", "value": 0.08, "blocks": ["#minecraft:logs"], "icon": "minecraft:oak_log" },
                  { "id": "woodcutting_x0", "x": 0, "y": 0, "ranks": 1, "cost": 8, "level": 86, "requires": ["woodcutting_x1"], "links_needed": 1, "without_mod": "dynamictrees", "effect": "vein_miner", "value": 32, "blocks": ["#minecraft:logs"], "icon": "minecraft:dark_oak_sapling" },
                  { "id": "woodcutting_k2", "x": 2, "y": 0, "ranks": 1, "cost": 16, "level": 96, "requires": ["woodcutting_k1", "woodcutting_k3"], "links_needed": 1, "effect": "double_drops", "value": 0.12, "blocks": ["#minecraft:leaves"], "icon": "minecraft:golden_apple" },
                  { "id": "woodcutting_k4", "x": 4, "y": 0, "ranks": 1, "cost": 16, "level": 96, "requires": ["woodcutting_k3", "woodcutting_k5"], "links_needed": 1, "effect": "extra_output", "value": 0.15, "items": ["#minecraft:planks", "minecraft:stick"], "icon": "minecraft:crafting_table" }
                ],
                "farming": [
                  { "id": "farming_w1", "x": 3, "y": 1, "ranks": 1, "cost": 2, "level": 1, "links_needed": 0, "effect": "replant", "blocks": ["#minecraft:crops", "#c:crops", "nekorovitals:*_crop", "minecraft:nether_wart"], "icon": "minecraft:wheat_seeds" },
                  { "id": "farming_a3", "x": 3, "y": 0, "ranks": 1, "cost": 3, "level": 9, "requires": ["farming_w1"], "links_needed": 1, "effect": "vein_miner", "value": 3, "blocks": ["#minecraft:crops", "#c:crops", "nekorovitals:*_crop", "minecraft:nether_wart"], "icon": "minecraft:golden_hoe" },
                  { "id": "farming_b3", "x": 3, "y": 2, "ranks": 1, "cost": 3, "level": 9, "requires": ["farming_w1"], "links_needed": 1, "effect": "double_drops", "value": 0.03, "blocks": ["#minecraft:crops", "#c:crops", "nekorovitals:*_crop", "minecraft:nether_wart", "minecraft:melon", "minecraft:pumpkin", "minecraft:sugar_cane", "minecraft:cactus"], "icon": "minecraft:wheat" },
                  { "id": "farming_a2", "x": 2, "y": 0, "ranks": 1, "cost": 4, "level": 21, "requires": ["farming_a3"], "links_needed": 1, "effect": "vein_miner", "value": 3, "blocks": ["#minecraft:crops", "#c:crops", "nekorovitals:*_crop", "minecraft:nether_wart"], "icon": "minecraft:golden_hoe" },
                  { "id": "farming_a4", "x": 4, "y": 0, "ranks": 1, "cost": 4, "level": 21, "requires": ["farming_a3"], "links_needed": 1, "effect": "durability", "value": 0.1, "items": ["#minecraft:hoes"], "icon": "minecraft:iron_ingot" },
                  { "id": "farming_b2", "x": 2, "y": 2, "ranks": 1, "cost": 4, "level": 21, "requires": ["farming_b3"], "links_needed": 1, "effect": "double_drops", "value": 0.03, "blocks": ["#minecraft:crops", "#c:crops", "nekorovitals:*_crop", "minecraft:nether_wart", "minecraft:melon", "minecraft:pumpkin", "minecraft:sugar_cane", "minecraft:cactus"], "icon": "minecraft:wheat" },
                  { "id": "farming_b4", "x": 4, "y": 2, "ranks": 1, "cost": 4, "level": 21, "requires": ["farming_b3"], "links_needed": 1, "effect": "double_drops", "value": 0.25, "blocks": ["minecraft:short_grass", "minecraft:tall_grass", "minecraft:fern", "minecraft:large_fern"], "icon": "minecraft:short_grass" },
                  { "id": "farming_w3", "x": 3, "y": 3, "ranks": 1, "cost": 4, "level": 21, "requires": ["farming_b3"], "links_needed": 1, "effect": "xp_boost", "value": 0.1, "icon": "minecraft:experience_bottle" },
                  { "id": "farming_a1", "x": 1, "y": 0, "ranks": 1, "cost": 5, "level": 36, "requires": ["farming_a2"], "links_needed": 1, "effect": "vein_miner", "value": 4, "blocks": ["#minecraft:crops", "#c:crops", "nekorovitals:*_crop", "minecraft:nether_wart"], "icon": "minecraft:golden_hoe" },
                  { "id": "farming_a5", "x": 5, "y": 0, "ranks": 1, "cost": 11, "level": 46, "requires": ["farming_a4"], "links_needed": 1, "effect": "durability", "value": 0.25, "items": ["#minecraft:hoes"], "icon": "minecraft:netherite_ingot" },
                  { "id": "farming_b1", "x": 1, "y": 2, "ranks": 1, "cost": 5, "level": 36, "requires": ["farming_b2"], "links_needed": 1, "effect": "double_drops", "value": 0.04, "blocks": ["#minecraft:crops", "#c:crops", "nekorovitals:*_crop", "minecraft:nether_wart", "minecraft:melon", "minecraft:pumpkin", "minecraft:sugar_cane", "minecraft:cactus"], "icon": "minecraft:wheat" },
                  { "id": "farming_b5", "x": 5, "y": 2, "ranks": 1, "cost": 5, "level": 36, "requires": ["farming_b4"], "links_needed": 1, "effect": "double_drops", "value": 0.15, "blocks": ["minecraft:melon", "minecraft:pumpkin", "minecraft:sugar_cane", "minecraft:cactus"], "icon": "minecraft:melon_slice" },
                  { "id": "farming_c3", "x": 3, "y": 4, "ranks": 1, "cost": 5, "level": 36, "requires": ["farming_w3"], "links_needed": 1, "effect": "growth_aura", "value": 0.2, "blocks": ["#minecraft:crops", "#c:crops", "nekorovitals:*_crop", "minecraft:nether_wart", "minecraft:sugar_cane", "minecraft:cactus", "minecraft:melon_stem", "minecraft:pumpkin_stem", "minecraft:sweet_berry_bush", "minecraft:cocoa", "minecraft:bamboo"], "icon": "minecraft:bone_meal" },
                  { "id": "farming_a0", "x": 0, "y": 0, "ranks": 1, "cost": 13, "level": 61, "requires": ["farming_a1"], "links_needed": 1, "effect": "vein_miner", "value": 12, "blocks": ["#minecraft:crops", "#c:crops", "nekorovitals:*_crop", "minecraft:nether_wart"], "icon": "minecraft:diamond_hoe" },
                  { "id": "farming_b0", "x": 0, "y": 2, "ranks": 1, "cost": 13, "level": 61, "requires": ["farming_b1"], "links_needed": 1, "effect": "double_drops", "value": 0.1, "blocks": ["#minecraft:crops", "#c:crops", "nekorovitals:*_crop", "minecraft:nether_wart", "minecraft:melon", "minecraft:pumpkin", "minecraft:sugar_cane", "minecraft:cactus"], "icon": "minecraft:golden_carrot" },
                  { "id": "farming_c2", "x": 2, "y": 4, "ranks": 1, "cost": 7, "level": 51, "requires": ["farming_c3"], "links_needed": 1, "effect": "less_hunger", "value": 0.3, "when": "breaking", "blocks": ["#minecraft:crops", "#c:crops", "nekorovitals:*_crop", "minecraft:nether_wart", "minecraft:melon", "minecraft:pumpkin", "minecraft:sugar_cane", "minecraft:cactus"], "icon": "minecraft:bread" },
                  { "id": "farming_c4", "x": 4, "y": 4, "ranks": 1, "cost": 7, "level": 51, "requires": ["farming_c3"], "links_needed": 1, "effect": "attribute", "value": 0.15, "attribute": "minecraft:player.sneaking_speed", "operation": "add_value", "format": "percent", "icon": "minecraft:leather_boots" },
                  { "id": "farming_w0", "x": 0, "y": 1, "ranks": 1, "cost": 8, "level": 68, "requires": ["farming_a0", "farming_b0"], "links_needed": 2, "effect": "double_drops", "value": 0.06, "blocks": ["#minecraft:crops", "#c:crops", "nekorovitals:*_crop", "minecraft:nether_wart", "minecraft:melon", "minecraft:pumpkin", "minecraft:sugar_cane", "minecraft:cactus"], "icon": "minecraft:hay_block" },
                  { "id": "farming_w2", "x": 0, "y": 3, "ranks": 1, "cost": 8, "level": 68, "requires": ["farming_b0"], "links_needed": 2, "effect": "growth_aura", "value": 0.3, "blocks": ["#minecraft:crops", "#c:crops", "nekorovitals:*_crop", "minecraft:nether_wart", "minecraft:sugar_cane", "minecraft:cactus", "minecraft:melon_stem", "minecraft:pumpkin_stem", "minecraft:sweet_berry_bush", "minecraft:cocoa", "minecraft:bamboo"], "icon": "minecraft:water_bucket" },
                  { "id": "farming_c1", "x": 1, "y": 4, "ranks": 1, "cost": 8, "level": 68, "requires": ["farming_c2"], "links_needed": 1, "effect": "growth_aura", "value": 0.2, "blocks": ["#minecraft:crops", "#c:crops", "nekorovitals:*_crop", "minecraft:nether_wart", "minecraft:sugar_cane", "minecraft:cactus", "minecraft:melon_stem", "minecraft:pumpkin_stem", "minecraft:sweet_berry_bush", "minecraft:cocoa", "minecraft:bamboo"], "icon": "minecraft:bone_meal" },
                  { "id": "farming_c5", "x": 5, "y": 4, "ranks": 1, "cost": 8, "level": 68, "requires": ["farming_c4"], "links_needed": 1, "effect": "attribute", "value": 0.5, "attribute": "minecraft:player.block_interaction_range", "operation": "add_value", "icon": "minecraft:stick" },
                  { "id": "farming_c0", "x": 0, "y": 4, "ranks": 1, "cost": 18, "level": 96, "requires": ["farming_c1", "farming_w2"], "links_needed": 1, "effect": "growth_aura", "value": 0.5, "blocks": ["#minecraft:crops", "#c:crops", "nekorovitals:*_crop", "minecraft:nether_wart", "minecraft:sugar_cane", "minecraft:cactus", "minecraft:melon_stem", "minecraft:pumpkin_stem", "minecraft:sweet_berry_bush", "minecraft:cocoa", "minecraft:bamboo"], "icon": "minecraft:moss_block" }
                ],
                "fishing": [
                  { "id": "fishing_r0", "x": 0, "y": 0, "ranks": 1, "cost": 2, "level": 1, "links_needed": 0, "effect": "durability", "value": 0.08, "items": ["#minecraft:enchantable/fishing", "#c:tools/fishing_rod", "cobblemon:*_rod"], "icon": "minecraft:string" },
                  { "id": "fishing_r1", "x": 1, "y": 0, "ranks": 1, "cost": 3, "level": 4, "requires": ["fishing_r0"], "links_needed": 1, "effect": "fish_speed", "value": 0.1, "icon": "minecraft:fishing_rod" },
                  { "id": "fishing_u0", "x": 0, "y": 1, "ranks": 1, "cost": 5, "level": 14, "requires": ["fishing_r0"], "links_needed": 1, "effect": "durability", "value": 0.25, "items": ["#minecraft:enchantable/fishing", "#c:tools/fishing_rod", "cobblemon:*_rod"], "icon": "minecraft:cobweb" },
                  { "id": "fishing_l0", "x": 2, "y": 0, "ranks": 1, "cost": 3, "level": 8, "requires": ["fishing_r1"], "links_needed": 1, "effect": "attribute", "value": 0.5, "attribute": "minecraft:generic.luck", "operation": "add_value", "icon": "minecraft:rabbit_foot" },
                  { "id": "fishing_l1", "x": 2, "y": 1, "ranks": 1, "cost": 4, "level": 14, "requires": ["fishing_l0"], "links_needed": 1, "effect": "fish_speed", "value": 0.1, "icon": "minecraft:fishing_rod" },
                  { "id": "fishing_st", "x": 3, "y": 1, "ranks": 1, "cost": 5, "level": 19, "requires": ["fishing_l1"], "links_needed": 1, "effect": "xp_boost", "value": 0.1, "icon": "minecraft:experience_bottle" },
                  { "id": "fishing_l2", "x": 2, "y": 2, "ranks": 1, "cost": 5, "level": 19, "requires": ["fishing_l1"], "links_needed": 1, "effect": "attribute", "value": 0.5, "attribute": "minecraft:generic.luck", "operation": "add_value", "icon": "minecraft:rabbit_foot" },
                  { "id": "fishing_l3", "x": 2, "y": 3, "ranks": 1, "cost": 5, "level": 26, "requires": ["fishing_l2"], "links_needed": 1, "effect": "double_catch", "value": 0.04, "icon": "minecraft:cod" },
                  { "id": "fishing_bb", "x": 3, "y": 3, "ranks": 1, "cost": 12, "level": 42, "requires": ["fishing_l3"], "links_needed": 1, "effect": "potion", "value": 1, "potion": "minecraft:luck", "when": "holding", "items": ["#minecraft:enchantable/fishing", "#c:tools/fishing_rod", "cobblemon:*_rod"], "icon": "minecraft:rabbit_foot" },
                  { "id": "fishing_l4", "x": 2, "y": 4, "ranks": 1, "cost": 6, "level": 32, "requires": ["fishing_l3"], "links_needed": 1, "effect": "attribute", "value": 0.5, "attribute": "minecraft:generic.luck", "operation": "add_value", "icon": "minecraft:rabbit_foot" },
                  { "id": "fishing_l5", "x": 2, "y": 5, "ranks": 1, "cost": 6, "level": 39, "requires": ["fishing_l4"], "links_needed": 1, "effect": "double_catch", "value": 0.04, "icon": "minecraft:cod" },
                  { "id": "fishing_fs", "x": 1, "y": 5, "ranks": 1, "cost": 14, "level": 56, "requires": ["fishing_l5"], "links_needed": 1, "effect": "attribute", "value": 1.0, "attribute": "minecraft:generic.luck", "operation": "add_value", "icon": "minecraft:heart_of_the_sea" },
                  { "id": "fishing_l6", "x": 2, "y": 6, "ranks": 1, "cost": 7, "level": 46, "requires": ["fishing_l5"], "links_needed": 1, "effect": "fish_speed", "value": 0.15, "icon": "minecraft:fishing_rod" },
                  { "id": "fishing_h1", "x": 3, "y": 7, "ranks": 1, "cost": 8, "level": 54, "requires": ["fishing_l6"], "links_needed": 1, "effect": "attribute", "value": 2, "attribute": "minecraft:generic.oxygen_bonus", "operation": "add_value", "icon": "minecraft:glass_bottle" },
            """,
            """
                  { "id": "fishing_h2", "x": 4, "y": 7, "ranks": 1, "cost": 8, "level": 61, "requires": ["fishing_h1"], "links_needed": 1, "effect": "attribute", "value": 0.1, "attribute": "minecraft:generic.water_movement_efficiency", "operation": "add_value", "format": "percent", "icon": "minecraft:prismarine_shard" },
                  { "id": "fishing_h3", "x": 5, "y": 6, "ranks": 1, "cost": 18, "level": 79, "requires": ["fishing_h2"], "links_needed": 1, "effect": "double_catch", "value": 0.1, "icon": "minecraft:salmon" },
                  { "id": "fishing_h4", "x": 5, "y": 5, "ranks": 1, "cost": 10, "level": 78, "requires": ["fishing_h3"], "links_needed": 1, "effect": "fish_speed", "value": 0.15, "icon": "minecraft:fishing_rod" },
                  { "id": "fishing_dr", "x": 6, "y": 6, "ranks": 1, "cost": 10, "level": 78, "requires": ["fishing_h3"], "links_needed": 1, "effect": "resist", "value": 0.5, "damage": ["#minecraft:is_drowning"], "icon": "minecraft:turtle_helmet" },
                  { "id": "fishing_h5", "x": 4, "y": 4, "ranks": 1, "cost": 20, "level": 96, "requires": ["fishing_h4"], "links_needed": 1, "effect": "potion", "value": 1, "potion": "minecraft:conduit_power", "when": "in_water", "icon": "minecraft:conduit" }
                ],
                "melee": [
                  { "id": "melee_p0", "x": 3, "y": 0, "ranks": 1, "cost": 1, "level": 1, "links_needed": 0, "effect": "attribute", "value": 0.02, "attribute": "minecraft:generic.attack_damage", "operation": "add_multiplied_total", "icon": "minecraft:iron_sword" },
                  { "id": "melee_st", "x": 2, "y": 0, "ranks": 1, "cost": 2, "level": 6, "requires": ["melee_p0"], "links_needed": 1, "effect": "xp_boost", "value": 0.1, "icon": "minecraft:experience_bottle" },
                  { "id": "melee_p1", "x": 3, "y": 1, "ranks": 1, "cost": 2, "level": 6, "requires": ["melee_p0"], "links_needed": 1, "effect": "durability", "value": 0.06, "items": ["#minecraft:swords", "#minecraft:axes"], "icon": "minecraft:iron_ingot" },
                  { "id": "melee_p2", "x": 3, "y": 2, "ranks": 1, "cost": 3, "level": 13, "requires": ["melee_p1"], "links_needed": 1, "effect": "attribute", "value": 0.02, "attribute": "minecraft:generic.attack_damage", "operation": "add_multiplied_total", "icon": "minecraft:iron_sword" },
                  { "id": "melee_g2", "x": 2, "y": 2, "ranks": 1, "cost": 3, "level": 21, "requires": ["melee_p2"], "links_needed": 1, "effect": "attribute", "value": 0.03, "attribute": "minecraft:generic.attack_speed", "operation": "add_multiplied_total", "icon": "minecraft:feather" },
                  { "id": "melee_g3", "x": 4, "y": 2, "ranks": 1, "cost": 3, "level": 21, "requires": ["melee_p2"], "links_needed": 1, "effect": "attribute", "value": 0.03, "attribute": "minecraft:generic.attack_damage", "operation": "add_multiplied_total", "icon": "minecraft:iron_sword" },
                  { "id": "melee_b0", "x": 3, "y": 3, "ranks": 1, "cost": 3, "level": 21, "requires": ["melee_p2"], "links_needed": 1, "effect": "attribute", "value": 0.03, "attribute": "minecraft:generic.attack_damage", "operation": "add_multiplied_total", "icon": "minecraft:iron_sword" },
                  { "id": "melee_g1", "x": 1, "y": 2, "ranks": 1, "cost": 4, "level": 31, "requires": ["melee_g2"], "links_needed": 1, "effect": "attribute", "value": 0.15, "attribute": "minecraft:player.sweeping_damage_ratio", "operation": "add_value", "format": "percent", "icon": "minecraft:stone_sword" },
                  { "id": "melee_g4", "x": 5, "y": 2, "ranks": 1, "cost": 4, "level": 31, "requires": ["melee_g3"], "links_needed": 1, "effect": "attribute", "value": 0.5, "attribute": "minecraft:player.entity_interaction_range", "operation": "add_value", "icon": "minecraft:trident" },
                  { "id": "melee_b1", "x": 3, "y": 4, "ranks": 1, "cost": 4, "level": 31, "requires": ["melee_b0"], "links_needed": 1, "effect": "lifesteal", "value": 0.015, "icon": "minecraft:glistering_melon_slice" },
                  { "id": "melee_g0", "x": 0, "y": 2, "ranks": 1, "cost": 5, "level": 41, "requires": ["melee_g1"], "links_needed": 1, "effect": "held_damage", "value": 0.08, "items": ["#minecraft:swords"], "icon": "minecraft:diamond_sword" },
                  { "id": "melee_g5", "x": 6, "y": 2, "ranks": 1, "cost": 5, "level": 41, "requires": ["melee_g4"], "links_needed": 1, "effect": "held_damage", "value": 0.1, "items": ["#minecraft:axes"], "icon": "minecraft:diamond_axe" },
                  { "id": "melee_s1", "x": 2, "y": 4, "ranks": 1, "cost": 5, "level": 41, "requires": ["melee_b1"], "links_needed": 1, "effect": "slayer", "value": 0.15, "entities": ["#minecraft:undead"], "icon": "minecraft:bone" },
                  { "id": "melee_s2", "x": 4, "y": 4, "ranks": 1, "cost": 5, "level": 41, "requires": ["melee_b1"], "links_needed": 1, "effect": "slayer", "value": 0.15, "entities": ["#minecraft:arthropod"], "icon": "minecraft:spider_eye" },
                  { "id": "melee_b2", "x": 3, "y": 5, "ranks": 1, "cost": 5, "level": 41, "requires": ["melee_b1"], "links_needed": 1, "effect": "attribute", "value": 0.03, "attribute": "minecraft:generic.attack_damage", "operation": "add_multiplied_total", "icon": "minecraft:iron_sword" },
                  { "id": "melee_d0", "x": 0, "y": 3, "ranks": 1, "cost": 11, "level": 61, "requires": ["melee_g0"], "links_needed": 1, "effect": "attribute", "value": 0.06, "attribute": "minecraft:generic.attack_speed", "operation": "add_multiplied_total", "icon": "minecraft:golden_sword" },
                  { "id": "melee_d1", "x": 6, "y": 3, "ranks": 1, "cost": 11, "level": 61, "requires": ["melee_g5"], "links_needed": 1, "effect": "attribute", "value": 0.06, "attribute": "minecraft:generic.attack_damage", "operation": "add_multiplied_total", "icon": "minecraft:mace" },
                  { "id": "melee_b3", "x": 3, "y": 6, "ranks": 1, "cost": 5, "level": 51, "requires": ["melee_b2"], "links_needed": 1, "effect": "lifesteal", "value": 0.015, "icon": "minecraft:glistering_melon_slice" },
                  { "id": "melee_s3", "x": 2, "y": 6, "ranks": 1, "cost": 6, "level": 62, "requires": ["melee_b3"], "links_needed": 1, "effect": "slayer", "value": 0.15, "entities": ["#minecraft:illager"], "icon": "minecraft:crossbow" },
                  { "id": "melee_s4", "x": 4, "y": 6, "ranks": 1, "cost": 6, "level": 62, "requires": ["melee_b3"], "links_needed": 1, "effect": "extra_loot", "value": 0.1, "entities": ["monster"], "icon": "minecraft:rotten_flesh" },
                  { "id": "melee_b4", "x": 3, "y": 7, "ranks": 1, "cost": 12, "level": 72, "requires": ["melee_b3"], "links_needed": 1, "effect": "execute", "value": 0.25, "icon": "minecraft:netherite_sword" },
                  { "id": "melee_b5", "x": 3, "y": 8, "ranks": 1, "cost": 7, "level": 74, "requires": ["melee_b4"], "links_needed": 1, "effect": "attribute", "value": 0.04, "attribute": "minecraft:generic.attack_damage", "operation": "add_multiplied_total", "icon": "minecraft:iron_sword" },
                  { "id": "melee_s5", "x": 2, "y": 8, "ranks": 1, "cost": 15, "level": 96, "requires": ["melee_b5"], "links_needed": 1, "effect": "lifesteal", "value": 0.03, "icon": "minecraft:ghast_tear" },
                  { "id": "melee_s6", "x": 4, "y": 8, "ranks": 1, "cost": 7, "level": 86, "requires": ["melee_b5"], "links_needed": 1, "effect": "durability", "value": 0.2, "items": ["#minecraft:swords", "#minecraft:axes"], "icon": "minecraft:netherite_ingot" },
                  { "id": "melee_b6", "x": 3, "y": 9, "ranks": 1, "cost": 15, "level": 96, "requires": ["melee_b5"], "links_needed": 1, "effect": "potion", "value": 1, "potion": "minecraft:strength", "when": "low_health", "icon": "minecraft:blaze_powder" }
                ],
                "archery": [
                  { "id": "archery_b3", "x": 0, "y": 3, "ranks": 1, "cost": 2, "level": 1, "links_needed": 0, "effect": "projectile_damage", "value": 0.03, "icon": "minecraft:arrow" },
                  { "id": "archery_b2", "x": 0, "y": 2, "ranks": 1, "cost": 3, "level": 8, "requires": ["archery_b3"], "links_needed": 1, "effect": "durability", "value": 0.08, "items": ["#minecraft:enchantable/bow", "#minecraft:enchantable/crossbow"], "icon": "minecraft:string" },
                  { "id": "archery_a0", "x": 1, "y": 3, "ranks": 1, "cost": 3, "level": 8, "requires": ["archery_b3"], "links_needed": 1, "effect": "projectile_damage", "value": 0.03, "icon": "minecraft:arrow" },
                  { "id": "archery_b4", "x": 0, "y": 4, "ranks": 1, "cost": 3, "level": 8, "requires": ["archery_b3"], "links_needed": 1, "effect": "attribute", "value": 0.02, "attribute": "minecraft:generic.movement_speed", "operation": "add_multiplied_base", "icon": "minecraft:sugar" },
                  { "id": "archery_b1", "x": 0, "y": 1, "ranks": 1, "cost": 4, "level": 18, "requires": ["archery_b2"], "links_needed": 1, "effect": "durability", "value": 0.08, "items": ["#minecraft:enchantable/bow", "#minecraft:enchantable/crossbow"], "icon": "minecraft:string" },
                  { "id": "archery_f1", "x": 1, "y": 2, "ranks": 1, "cost": 4, "level": 18, "requires": ["archery_a0"], "links_needed": 1, "effect": "arrow_save", "value": 0.1, "icon": "minecraft:arrow" },
                  { "id": "archery_a1", "x": 2, "y": 3, "ranks": 1, "cost": 4, "level": 18, "requires": ["archery_a0"], "links_needed": 1, "effect": "long_shot", "value": 0.03, "icon": "minecraft:spectral_arrow" },
                  { "id": "archery_f2", "x": 1, "y": 4, "ranks": 1, "cost": 4, "level": 18, "requires": ["archery_a0"], "links_needed": 1, "effect": "potion", "value": 1, "potion": "minecraft:night_vision", "when": "holding", "items": ["#minecraft:enchantable/bow", "#minecraft:enchantable/crossbow"], "icon": "minecraft:ender_eye" },
                  { "id": "archery_b5", "x": 0, "y": 5, "ranks": 1, "cost": 4, "level": 18, "requires": ["archery_b4"], "links_needed": 1, "effect": "attribute", "value": 0.02, "attribute": "minecraft:generic.movement_speed", "operation": "add_multiplied_base", "icon": "minecraft:sugar" },
                  { "id": "archery_b0", "x": 1, "y": 0, "ranks": 1, "cost": 10, "level": 39, "requires": ["archery_b1"], "links_needed": 1, "effect": "durability", "value": 0.2, "items": ["#minecraft:enchantable/bow", "#minecraft:enchantable/crossbow"], "icon": "minecraft:netherite_ingot" },
                  { "id": "archery_a2", "x": 3, "y": 3, "ranks": 1, "cost": 5, "level": 29, "requires": ["archery_a1"], "links_needed": 1, "effect": "projectile_damage", "value": 0.04, "icon": "minecraft:arrow" },
                  { "id": "archery_st", "x": 2, "y": 4, "ranks": 1, "cost": 5, "level": 29, "requires": ["archery_a1"], "links_needed": 1, "effect": "xp_boost", "value": 0.1, "icon": "minecraft:experience_bottle" },
                  { "id": "archery_b6", "x": 1, "y": 6, "ranks": 1, "cost": 10, "level": 39, "requires": ["archery_b5"], "links_needed": 1, "effect": "attribute", "value": 0.05, "attribute": "minecraft:generic.movement_speed", "operation": "add_multiplied_base", "icon": "minecraft:rabbit_foot" },
                  { "id": "archery_a3", "x": 4, "y": 3, "ranks": 1, "cost": 6, "level": 42, "requires": ["archery_a2"], "links_needed": 1, "effect": "extra_loot", "value": 0.15, "entities": ["animal"], "icon": "minecraft:leather" },
                  { "id": "archery_sn", "x": 4, "y": 2, "ranks": 1, "cost": 14, "level": 66, "requires": ["archery_a3"], "links_needed": 1, "effect": "long_shot", "value": 0.05, "icon": "minecraft:spyglass" },
                  { "id": "archery_a4", "x": 5, "y": 3, "ranks": 1, "cost": 7, "level": 56, "requires": ["archery_a3"], "links_needed": 1, "effect": "projectile_damage", "value": 0.04, "icon": "minecraft:arrow" },
                  { "id": "archery_as", "x": 4, "y": 4, "ranks": 1, "cost": 7, "level": 56, "requires": ["archery_a3"], "links_needed": 1, "effect": "arrow_save", "value": 0.1, "icon": "minecraft:arrow" },
                  { "id": "archery_a5", "x": 6, "y": 3, "ranks": 1, "cost": 8, "level": 71, "requires": ["archery_a4"], "links_needed": 1, "effect": "long_shot", "value": 0.03, "icon": "minecraft:spectral_arrow" },
                  { "id": "archery_h1", "x": 6, "y": 2, "ranks": 1, "cost": 19, "level": 96, "requires": ["archery_a5", "archery_h0"], "links_needed": 1, "effect": "arrow_save", "value": 0.25, "icon": "minecraft:tipped_arrow" },
                  { "id": "archery_h0", "x": 7, "y": 3, "ranks": 1, "cost": 19, "level": 96, "requires": ["archery_a5"], "links_needed": 1, "effect": "projectile_damage", "value": 0.1, "icon": "minecraft:target" },
                  { "id": "archery_h2", "x": 6, "y": 4, "ranks": 1, "cost": 9, "level": 86, "requires": ["archery_a5", "archery_h0"], "links_needed": 1, "effect": "slayer", "value": 0.1, "entities": ["monster"], "icon": "minecraft:zombie_head" }
                ],
                "defense": [
                  { "id": "defense_s3", "x": 3, "y": 0, "ranks": 1, "cost": 2, "level": 1, "links_needed": 0, "effect": "damage_reduction", "value": 0.02, "icon": "minecraft:shield" },
                  { "id": "defense_s2", "x": 2, "y": 0, "ranks": 1, "cost": 3, "level": 9, "requires": ["defense_s3"], "links_needed": 1, "effect": "durability", "value": 0.06, "items": ["#minecraft:enchantable/armor"], "icon": "minecraft:iron_ingot" },
                  { "id": "defense_s4", "x": 4, "y": 0, "ranks": 1, "cost": 3, "level": 9, "requires": ["defense_s3"], "links_needed": 1, "effect": "attribute", "value": 0.1, "attribute": "minecraft:generic.knockback_resistance", "operation": "add_value", "format": "percent", "icon": "minecraft:anvil" },
                  { "id": "defense_c0", "x": 3, "y": 1, "ranks": 1, "cost": 3, "level": 9, "requires": ["defense_s3"], "links_needed": 1, "effect": "attribute", "value": 2, "attribute": "minecraft:generic.max_health", "operation": "add_value", "icon": "minecraft:apple" },
                  { "id": "defense_s1", "x": 1, "y": 0, "ranks": 1, "cost": 4, "level": 21, "requires": ["defense_s2"], "links_needed": 1, "effect": "attribute", "value": 1, "attribute": "minecraft:generic.armor", "operation": "add_value", "icon": "minecraft:leather_chestplate" },
                  { "id": "defense_s5", "x": 5, "y": 0, "ranks": 1, "cost": 4, "level": 21, "requires": ["defense_s4"], "links_needed": 1, "effect": "attribute", "value": 1, "attribute": "minecraft:generic.armor_toughness", "operation": "add_value", "icon": "minecraft:diamond_chestplate" },
                  { "id": "defense_st", "x": 2, "y": 1, "ranks": 1, "cost": 4, "level": 21, "requires": ["defense_s2"], "links_needed": 1, "effect": "xp_boost", "value": 0.1, "icon": "minecraft:experience_bottle" },
                  { "id": "defense_bh", "x": 4, "y": 1, "ranks": 1, "cost": 4, "level": 21, "requires": ["defense_s4"], "links_needed": 1, "effect": "attribute", "value": 1, "attribute": "minecraft:generic.armor", "operation": "add_value", "icon": "minecraft:leather_chestplate" },
                  { "id": "defense_c1", "x": 3, "y": 2, "ranks": 1, "cost": 4, "level": 21, "requires": ["defense_c0"], "links_needed": 1, "effect": "attribute", "value": 2, "attribute": "minecraft:generic.max_health", "operation": "add_value", "icon": "minecraft:apple" },
                  { "id": "defense_s0", "x": 0, "y": 0, "ranks": 1, "cost": 10, "level": 46, "requires": ["defense_s1"], "links_needed": 1, "effect": "durability", "value": 0.15, "items": ["#minecraft:enchantable/armor"], "icon": "minecraft:netherite_ingot" },
                  { "id": "defense_s6", "x": 6, "y": 0, "ranks": 1, "cost": 5, "level": 36, "requires": ["defense_s5"], "links_needed": 1, "effect": "attribute", "value": 0.1, "attribute": "minecraft:generic.knockback_resistance", "operation": "add_value", "format": "percent", "icon": "minecraft:anvil" },
                  { "id": "defense_c2", "x": 3, "y": 3, "ranks": 1, "cost": 10, "level": 46, "requires": ["defense_c1"], "links_needed": 1, "effect": "potion", "value": 1, "potion": "minecraft:regeneration", "when": "low_health", "icon": "minecraft:golden_apple" },
                  { "id": "defense_e0", "x": 0, "y": 1, "ranks": 1, "cost": 6, "level": 51, "requires": ["defense_s0"], "links_needed": 1, "effect": "damage_reduction", "value": 0.02, "icon": "minecraft:shield" },
                  { "id": "defense_e1", "x": 6, "y": 1, "ranks": 1, "cost": 6, "level": 51, "requires": ["defense_s6"], "links_needed": 1, "effect": "resist", "value": 0.25, "damage": ["#minecraft:is_fire"], "icon": "minecraft:magma_cream" },
                  { "id": "defense_c3", "x": 3, "y": 4, "ranks": 1, "cost": 6, "level": 51, "requires": ["defense_c2"], "links_needed": 1, "effect": "attribute", "value": 2, "attribute": "minecraft:generic.max_health", "operation": "add_value", "icon": "minecraft:apple" },
                  { "id": "defense_e2", "x": 0, "y": 2, "ranks": 1, "cost": 8, "level": 68, "requires": ["defense_e0"], "links_needed": 1, "effect": "thorns", "value": 0.15, "icon": "minecraft:cactus" },
                  { "id": "defense_e3", "x": 6, "y": 2, "ranks": 1, "cost": 8, "level": 68, "requires": ["defense_e1"], "links_needed": 1, "effect": "resist", "value": 0.3, "damage": ["#minecraft:is_explosion"], "icon": "minecraft:tnt" },
                  { "id": "defense_pt", "x": 3, "y": 5, "ranks": 1, "cost": 15, "level": 78, "requires": ["defense_c3"], "links_needed": 2, "effect": "potion", "value": 1, "potion": "minecraft:resistance", "when": "low_health", "icon": "minecraft:totem_of_undying" },
                  { "id": "defense_e4", "x": 1, "y": 3, "ranks": 1, "cost": 9, "level": 86, "requires": ["defense_e2"], "links_needed": 1, "effect": "damage_reduction", "value": 0.03, "icon": "minecraft:shield" },
                  { "id": "defense_e5", "x": 5, "y": 3, "ranks": 1, "cost": 9, "level": 86, "requires": ["defense_e3"], "links_needed": 1, "effect": "resist", "value": 0.2, "damage": ["#minecraft:is_projectile"], "icon": "minecraft:arrow" },
                  { "id": "defense_e6", "x": 2, "y": 4, "ranks": 1, "cost": 17, "level": 96, "requires": ["defense_e4", "defense_pt"], "links_needed": 1, "effect": "damage_reduction", "value": 0.06, "icon": "minecraft:iron_chestplate" },
                  { "id": "defense_e7", "x": 4, "y": 4, "ranks": 1, "cost": 9, "level": 86, "requires": ["defense_e5", "defense_pt"], "links_needed": 1, "effect": "effect_immunity", "potions": ["minecraft:poison"], "icon": "minecraft:spider_eye" }
                ],
                "agility": [
                  { "id": "agility_t0", "x": 0, "y": 7, "ranks": 1, "cost": 1, "level": 1, "links_needed": 0, "effect": "attribute", "value": 0.015, "attribute": "minecraft:generic.movement_speed", "operation": "add_multiplied_base", "icon": "minecraft:sugar" },
                  { "id": "agility_t1", "x": 1, "y": 7, "ranks": 1, "cost": 2, "level": 5, "requires": ["agility_t0"], "links_needed": 1, "effect": "less_hunger", "value": 0.2, "when": "sprinting", "icon": "minecraft:cooked_beef" },
                  { "id": "agility_t2", "x": 1, "y": 6, "ranks": 1, "cost": 3, "level": 11, "requires": ["agility_t1"], "links_needed": 1, "effect": "attribute", "value": 0.015, "attribute": "minecraft:generic.movement_speed", "operation": "add_multiplied_base", "icon": "minecraft:sugar" },
                  { "id": "agility_w0", "x": 2, "y": 7, "ranks": 1, "cost": 3, "level": 11, "requires": ["agility_t1"], "links_needed": 1, "effect": "attribute", "value": 0.1, "attribute": "minecraft:generic.water_movement_efficiency", "operation": "add_value", "format": "percent", "icon": "minecraft:prismarine_shard" },
                  { "id": "agility_u0", "x": 1, "y": 5, "ranks": 1, "cost": 3, "level": 19, "requires": ["agility_t2"], "links_needed": 1, "effect": "attribute", "value": 0.04, "attribute": "minecraft:generic.jump_strength", "operation": "add_value", "format": "percent", "icon": "minecraft:slime_ball" },
                  { "id": "agility_t3", "x": 2, "y": 6, "ranks": 1, "cost": 6, "level": 29, "requires": ["agility_t2"], "links_needed": 1, "effect": "attribute", "value": 0.4, "attribute": "minecraft:generic.step_height", "operation": "add_value", "icon": "minecraft:oak_stairs" },
                  { "id": "agility_w1", "x": 3, "y": 6, "ranks": 1, "cost": 3, "level": 19, "requires": ["agility_w0"], "links_needed": 1, "effect": "attribute", "value": 2, "attribute": "minecraft:generic.oxygen_bonus", "operation": "add_value", "icon": "minecraft:turtle_helmet" },
                  { "id": "agility_u1", "x": 2, "y": 4, "ranks": 1, "cost": 7, "level": 37, "requires": ["agility_u0"], "links_needed": 1, "effect": "double_jump", "value": 1, "icon": "minecraft:rabbit_foot" },
                  { "id": "agility_t4", "x": 2, "y": 5, "ranks": 1, "cost": 4, "level": 27, "requires": ["agility_t3"], "links_needed": 1, "effect": "attribute", "value": 0.015, "attribute": "minecraft:generic.movement_speed", "operation": "add_multiplied_base", "icon": "minecraft:sugar" },
                  { "id": "agility_w2", "x": 4, "y": 5, "ranks": 1, "cost": 4, "level": 27, "requires": ["agility_w1"], "links_needed": 1, "effect": "attribute", "value": 0.1, "attribute": "minecraft:generic.water_movement_efficiency", "operation": "add_value", "format": "percent", "icon": "minecraft:prismarine_shard" },
                  { "id": "agility_u2", "x": 3, "y": 3, "ranks": 1, "cost": 4, "level": 36, "requires": ["agility_u1"], "links_needed": 1, "effect": "attribute", "value": 0.04, "attribute": "minecraft:generic.jump_strength", "operation": "add_value", "format": "percent", "icon": "minecraft:slime_ball" },
                  { "id": "agility_w3", "x": 5, "y": 4, "ranks": 1, "cost": 8, "level": 46, "requires": ["agility_w2"], "links_needed": 1, "effect": "potion", "value": 1, "potion": "minecraft:dolphins_grace", "when": "swimming", "icon": "minecraft:heart_of_the_sea" },
                  { "id": "agility_t5", "x": 3, "y": 5, "ranks": 1, "cost": 4, "level": 36, "requires": ["agility_t4"], "links_needed": 1, "effect": "attribute", "value": 1, "attribute": "minecraft:generic.safe_fall_distance", "operation": "add_value", "icon": "minecraft:feather" },
                  { "id": "agility_u3", "x": 4, "y": 2, "ranks": 1, "cost": 5, "level": 45, "requires": ["agility_u2"], "links_needed": 1, "effect": "attribute", "value": -0.25, "attribute": "minecraft:generic.fall_damage_multiplier", "operation": "add_multiplied_base", "icon": "minecraft:phantom_membrane" },
                  { "id": "agility_w4", "x": 6, "y": 3, "ranks": 1, "cost": 5, "level": 45, "requires": ["agility_w3"], "links_needed": 1, "effect": "attribute", "value": 0.15, "attribute": "minecraft:player.sneaking_speed", "operation": "add_value", "format": "percent", "icon": "minecraft:leather_boots" },
                  { "id": "agility_t6", "x": 3, "y": 4, "ranks": 1, "cost": 5, "level": 45, "requires": ["agility_t5"], "links_needed": 1, "effect": "attribute", "value": 0.02, "attribute": "minecraft:generic.movement_speed", "operation": "add_multiplied_base", "icon": "minecraft:sugar" },
                  { "id": "agility_u4", "x": 5, "y": 1, "ranks": 1, "cost": 11, "level": 64, "requires": ["agility_u3"], "links_needed": 1, "effect": "double_jump", "value": 1, "icon": "minecraft:phantom_membrane" },
                  { "id": "agility_w5", "x": 7, "y": 2, "ranks": 1, "cost": 5, "level": 54, "requires": ["agility_w4"], "links_needed": 1, "effect": "effect_immunity", "potions": ["minecraft:slowness"], "icon": "minecraft:honey_bottle" },
                  { "id": "agility_t7", "x": 4, "y": 4, "ranks": 1, "cost": 5, "level": 54, "requires": ["agility_t6"], "links_needed": 1, "effect": "xp_boost", "value": 0.1, "icon": "minecraft:experience_bottle" },
                  { "id": "agility_u5", "x": 6, "y": 0, "ranks": 1, "cost": 12, "level": 75, "requires": ["agility_u4"], "links_needed": 1, "effect": "resist", "value": 0.4, "damage": ["#minecraft:is_fall"], "icon": "minecraft:string" },
                  { "id": "agility_td", "x": 7, "y": 1, "ranks": 1, "cost": 6, "level": 65, "requires": ["agility_w5"], "links_needed": 1, "effect": "attribute", "value": 0.02, "attribute": "minecraft:generic.movement_speed", "operation": "add_multiplied_base", "icon": "minecraft:sugar" },
                  { "id": "agility_t8", "x": 4, "y": 3, "ranks": 1, "cost": 6, "level": 65, "requires": ["agility_t7"], "links_needed": 1, "effect": "attribute", "value": 0.04, "attribute": "minecraft:generic.movement_speed", "operation": "add_multiplied_base", "icon": "minecraft:golden_boots" },
                  { "id": "agility_te", "x": 7, "y": 0, "ranks": 1, "cost": 13, "level": 85, "requires": ["agility_td", "agility_u5"], "links_needed": 1, "effect": "attribute", "value": 0.06, "attribute": "minecraft:generic.movement_speed", "operation": "add_multiplied_base", "icon": "minecraft:wind_charge" },
                  { "id": "agility_tc", "x": 6, "y": 1, "ranks": 1, "cost": 6, "level": 75, "requires": ["agility_td"], "links_needed": 1, "effect": "attribute", "value": 0.02, "attribute": "minecraft:generic.movement_speed", "operation": "add_multiplied_base", "icon": "minecraft:sugar" },
                  { "id": "agility_t9", "x": 5, "y": 3, "ranks": 1, "cost": 6, "level": 75, "requires": ["agility_t8"], "links_needed": 1, "effect": "attribute", "value": 1, "attribute": "minecraft:generic.safe_fall_distance", "operation": "add_value", "icon": "minecraft:feather" },
                  { "id": "agility_ta", "x": 5, "y": 2, "ranks": 1, "cost": 7, "level": 86, "requires": ["agility_t9"], "links_needed": 1, "effect": "less_hunger", "value": 0.2, "when": "sprinting", "icon": "minecraft:cooked_beef" },
                  { "id": "agility_tb", "x": 6, "y": 2, "ranks": 1, "cost": 7, "level": 86, "requires": ["agility_ta", "agility_tc"], "links_needed": 1, "effect": "attribute", "value": 1, "attribute": "minecraft:generic.safe_fall_distance", "operation": "add_value", "icon": "minecraft:feather" }
                ],
                "taming": [
                  { "id": "taming_cc", "x": 3, "y": 3, "ranks": 1, "cost": 2, "level": 1, "links_needed": 0, "mod": "cobblemon", "effect": "pokemon_exp", "value": 0.03, "icon": "cobblemon:exp_candy_s" },
                  { "id": "taming_n2", "x": 2, "y": 3, "ranks": 1, "cost": 3, "level": 8, "requires": ["taming_cc"], "links_needed": 1, "mod": "cobblemon", "effect": "friendship", "value": 0.1, "icon": "cobblemon:soothe_bell" },
                  { "id": "taming_n4", "x": 4, "y": 3, "ranks": 1, "cost": 3, "level": 8, "requires": ["taming_cc"], "links_needed": 1, "mod": "cobblemon", "effect": "capture_chance", "value": 0.03, "icon": "cobblemon:poke_ball" },
                  { "id": "taming_n1", "x": 1, "y": 3, "ranks": 1, "cost": 4, "level": 18, "requires": ["taming_n2"], "links_needed": 1, "mod": "cobblemon", "effect": "friendship", "value": 0.1, "icon": "cobblemon:soothe_bell" },
                  { "id": "taming_n5", "x": 5, "y": 3, "ranks": 1, "cost": 4, "level": 18, "requires": ["taming_n4"], "links_needed": 1, "mod": "cobblemon", "effect": "capture_chance", "value": 0.03, "icon": "cobblemon:poke_ball" },
                  { "id": "taming_m0", "x": 0, "y": 3, "ranks": 1, "cost": 5, "level": 29, "requires": ["taming_n1"], "links_needed": 1, "effect": "xp_boost", "value": 0.1, "icon": "minecraft:experience_bottle" },
                  { "id": "taming_m6", "x": 6, "y": 3, "ranks": 1, "cost": 5, "level": 29, "requires": ["taming_n5"], "links_needed": 1, "effect": "xp_boost", "value": 0.1, "icon": "minecraft:experience_bottle" },
                  { "id": "taming_r0", "x": 0, "y": 2, "ranks": 1, "cost": 6, "level": 42, "requires": ["taming_m0"], "links_needed": 1, "mod": "cobblemon", "effect": "pokemon_exp", "value": 0.04, "icon": "cobblemon:exp_candy_s" },
                  { "id": "taming_r6", "x": 6, "y": 2, "ranks": 1, "cost": 6, "level": 42, "requires": ["taming_m6"], "links_needed": 1, "mod": "cobblemon", "effect": "pokemon_exp", "value": 0.04, "icon": "cobblemon:exp_candy_s" },
                  { "id": "taming_o0", "x": 0, "y": 4, "ranks": 1, "cost": 6, "level": 42, "requires": ["taming_m0"], "links_needed": 1, "mod": "cobblemon", "effect": "friendship", "value": 0.15, "icon": "cobblemon:soothe_bell" },
                  { "id": "taming_o6", "x": 6, "y": 4, "ranks": 1, "cost": 6, "level": 42, "requires": ["taming_m6"], "links_needed": 1, "mod": "cobblemon", "effect": "capture_chance", "value": 0.04, "icon": "cobblemon:poke_ball" },
                  { "id": "taming_r1", "x": 1, "y": 1, "ranks": 1, "cost": 7, "level": 56, "requires": ["taming_r0"], "links_needed": 1, "mod": "cobblemon", "effect": "pokemon_exp", "value": 0.04, "icon": "cobblemon:exp_candy_s" },
                  { "id": "taming_r5", "x": 5, "y": 1, "ranks": 1, "cost": 7, "level": 56, "requires": ["taming_r6"], "links_needed": 1, "mod": "cobblemon", "effect": "pokemon_exp", "value": 0.04, "icon": "cobblemon:exp_candy_s" },
                  { "id": "taming_o1", "x": 1, "y": 5, "ranks": 1, "cost": 13, "level": 66, "requires": ["taming_o0"], "links_needed": 1, "mod": "cobblemon", "effect": "friendship", "value": 0.3, "icon": "cobblemon:friend_ball" },
                  { "id": "taming_o5", "x": 5, "y": 5, "ranks": 1, "cost": 13, "level": 66, "requires": ["taming_o6"], "links_needed": 1, "mod": "cobblemon", "effect": "capture_chance", "value": 0.08, "icon": "cobblemon:ultra_ball" },
                  { "id": "taming_r2", "x": 2, "y": 0, "ranks": 1, "cost": 8, "level": 71, "requires": ["taming_r1"], "links_needed": 1, "mod": "cobblemon", "effect": "pokemon_exp", "value": 0.05, "icon": "cobblemon:exp_candy_s" },
            """,
            """
                  { "id": "taming_r4", "x": 4, "y": 0, "ranks": 1, "cost": 8, "level": 71, "requires": ["taming_r5"], "links_needed": 1, "mod": "cobblemon", "effect": "pokemon_exp", "value": 0.05, "icon": "cobblemon:exp_candy_s" },
                  { "id": "taming_o2", "x": 2, "y": 6, "ranks": 1, "cost": 8, "level": 71, "requires": ["taming_o1"], "links_needed": 1, "mod": "cobblemon", "effect": "shiny_chance", "value": 0.1, "icon": "cobblemon:shiny_stone" },
                  { "id": "taming_o4", "x": 4, "y": 6, "ranks": 1, "cost": 8, "level": 71, "requires": ["taming_o5"], "links_needed": 1, "mod": "cobblemon", "effect": "shiny_chance", "value": 0.1, "icon": "cobblemon:shiny_stone" },
                  { "id": "taming_r3", "x": 3, "y": 0, "ranks": 1, "cost": 17, "level": 96, "requires": ["taming_r2", "taming_r4"], "links_needed": 1, "mod": "cobblemon", "effect": "pokemon_exp", "value": 0.12, "icon": "cobblemon:exp_candy_xl" },
                  { "id": "taming_o3", "x": 3, "y": 6, "ranks": 1, "cost": 17, "level": 96, "requires": ["taming_o2", "taming_o4"], "links_needed": 1, "mod": "cobblemon", "effect": "shiny_chance", "value": 0.3, "icon": "minecraft:nether_star" }
                ],
                "husbandry": [
                  { "id": "husbandry_p0", "x": 0, "y": 0, "ranks": 1, "cost": 2, "level": 1, "links_needed": 0, "effect": "twins", "value": 0.03, "icon": "minecraft:egg" },
                  { "id": "husbandry_p1", "x": 4, "y": 0, "ranks": 1, "cost": 2, "level": 1, "links_needed": 0, "effect": "breed_cooldown", "value": 0.15, "icon": "minecraft:wheat" },
                  { "id": "husbandry_m0", "x": 1, "y": 1, "ranks": 1, "cost": 4, "level": 11, "requires": ["husbandry_p0"], "links_needed": 1, "effect": "twins", "value": 0.03, "icon": "minecraft:egg" },
                  { "id": "husbandry_m1", "x": 3, "y": 1, "ranks": 1, "cost": 4, "level": 11, "requires": ["husbandry_p1"], "links_needed": 1, "effect": "breed_cooldown", "value": 0.15, "icon": "minecraft:wheat" },
                  { "id": "husbandry_c0", "x": 2, "y": 2, "ranks": 1, "cost": 11, "level": 37, "requires": ["husbandry_m0", "husbandry_m1"], "links_needed": 2, "effect": "fast_growth", "value": 0.25, "icon": "minecraft:cake" },
                  { "id": "husbandry_c1", "x": 2, "y": 3, "ranks": 1, "cost": 7, "level": 45, "requires": ["husbandry_c0"], "links_needed": 1, "effect": "xp_boost", "value": 0.1, "icon": "minecraft:experience_bottle" },
                  { "id": "husbandry_d0", "x": 1, "y": 3, "ranks": 1, "cost": 9, "level": 65, "requires": ["husbandry_c1"], "links_needed": 1, "effect": "fast_growth", "value": 0.15, "icon": "minecraft:carrot" },
                  { "id": "husbandry_d1", "x": 3, "y": 3, "ranks": 1, "cost": 9, "level": 65, "requires": ["husbandry_c1"], "links_needed": 1, "effect": "extra_loot", "value": 0.1, "entities": ["animal"], "icon": "minecraft:beef" },
                  { "id": "husbandry_c2", "x": 2, "y": 4, "ranks": 1, "cost": 18, "level": 75, "requires": ["husbandry_c1"], "links_needed": 1, "effect": "twins", "value": 0.1, "icon": "minecraft:turtle_egg" },
                  { "id": "husbandry_e0", "x": 0, "y": 4, "ranks": 1, "cost": 11, "level": 86, "requires": ["husbandry_d0"], "links_needed": 1, "effect": "fast_growth", "value": 0.2, "icon": "minecraft:carrot" },
                  { "id": "husbandry_e1", "x": 4, "y": 4, "ranks": 1, "cost": 11, "level": 86, "requires": ["husbandry_d1"], "links_needed": 1, "effect": "extra_loot", "value": 0.15, "entities": ["animal"], "icon": "minecraft:beef" },
                  { "id": "husbandry_f0", "x": 1, "y": 5, "ranks": 1, "cost": 11, "level": 86, "requires": ["husbandry_c2"], "links_needed": 1, "effect": "twins", "value": 0.05, "icon": "minecraft:egg" },
                  { "id": "husbandry_f1", "x": 3, "y": 5, "ranks": 1, "cost": 11, "level": 86, "requires": ["husbandry_c2"], "links_needed": 1, "effect": "breed_cooldown", "value": 0.2, "icon": "minecraft:wheat" }
                ],
                "cooking": [
                  { "id": "cooking_r3", "x": 3, "y": 2, "ranks": 1, "cost": 2, "level": 1, "links_needed": 0, "effect": "extra_output", "value": 0.04, "items": ["food"], "icon": "minecraft:bread" },
                  { "id": "cooking_v2", "x": 3, "y": 1, "ranks": 1, "cost": 3, "level": 8, "requires": ["cooking_r3"], "links_needed": 1, "effect": "xp_boost", "value": 0.1, "icon": "minecraft:experience_bottle" },
                  { "id": "cooking_r2", "x": 2, "y": 2, "ranks": 1, "cost": 3, "level": 8, "requires": ["cooking_r3"], "links_needed": 1, "effect": "extra_output", "value": 0.04, "items": ["food"], "icon": "minecraft:bread" },
                  { "id": "cooking_r4", "x": 4, "y": 2, "ranks": 1, "cost": 3, "level": 8, "requires": ["cooking_r3"], "links_needed": 1, "effect": "well_fed", "value": 0.08, "icon": "minecraft:cooked_beef" },
                  { "id": "cooking_v0", "x": 2, "y": 0, "ranks": 1, "cost": 5, "level": 18, "requires": ["cooking_v2"], "links_needed": 1, "effect": "xp_boost", "value": 0.1, "icon": "minecraft:experience_bottle" },
                  { "id": "cooking_v1", "x": 4, "y": 0, "ranks": 1, "cost": 5, "level": 18, "requires": ["cooking_v2"], "links_needed": 1, "effect": "well_fed", "value": 0.1, "icon": "minecraft:honey_bottle" },
                  { "id": "cooking_r1", "x": 1, "y": 2, "ranks": 1, "cost": 5, "level": 18, "requires": ["cooking_r2"], "links_needed": 1, "effect": "extra_output", "value": 0.04, "items": ["food"], "icon": "minecraft:bread" },
                  { "id": "cooking_r5", "x": 5, "y": 2, "ranks": 1, "cost": 5, "level": 18, "requires": ["cooking_r4"], "links_needed": 1, "effect": "well_fed", "value": 0.08, "icon": "minecraft:cooked_beef" },
                  { "id": "cooking_h0", "x": 0, "y": 2, "ranks": 1, "cost": 12, "level": 39, "requires": ["cooking_r1"], "links_needed": 1, "effect": "extra_output", "value": 0.1, "items": ["food"], "icon": "minecraft:cake" },
                  { "id": "cooking_h1", "x": 6, "y": 2, "ranks": 1, "cost": 12, "level": 39, "requires": ["cooking_r5"], "links_needed": 1, "effect": "well_fed", "value": 0.2, "icon": "minecraft:rabbit_stew" },
                  { "id": "cooking_w0", "x": 1, "y": 3, "ranks": 1, "cost": 6, "level": 29, "requires": ["cooking_r1"], "links_needed": 1, "effect": "less_hunger", "value": 0.08, "icon": "minecraft:clock" },
                  { "id": "cooking_w1", "x": 5, "y": 3, "ranks": 1, "cost": 12, "level": 39, "requires": ["cooking_r5"], "links_needed": 1, "effect": "effect_immunity", "potions": ["minecraft:hunger"], "icon": "minecraft:rotten_flesh" },
                  { "id": "cooking_w2", "x": 1, "y": 4, "ranks": 1, "cost": 7, "level": 42, "requires": ["cooking_w0"], "links_needed": 1, "effect": "less_hunger", "value": 0.08, "icon": "minecraft:clock" },
                  { "id": "cooking_w3", "x": 5, "y": 4, "ranks": 1, "cost": 14, "level": 52, "requires": ["cooking_w1"], "links_needed": 1, "effect": "effect_immunity", "potions": ["minecraft:poison", "minecraft:nausea"], "icon": "minecraft:pufferfish" },
                  { "id": "cooking_b0", "x": 1, "y": 5, "ranks": 1, "cost": 8, "level": 56, "requires": ["cooking_w2"], "links_needed": 1, "effect": "extra_output", "value": 0.05, "items": ["food"], "icon": "minecraft:bread" },
                  { "id": "cooking_b4", "x": 5, "y": 5, "ranks": 1, "cost": 8, "level": 56, "requires": ["cooking_w3"], "links_needed": 1, "effect": "well_fed", "value": 0.08, "icon": "minecraft:cooked_beef" },
                  { "id": "cooking_b1", "x": 2, "y": 5, "ranks": 1, "cost": 10, "level": 71, "requires": ["cooking_b0"], "links_needed": 1, "effect": "well_fed", "value": 0.08, "icon": "minecraft:cooked_beef" },
                  { "id": "cooking_b3", "x": 4, "y": 5, "ranks": 1, "cost": 10, "level": 71, "requires": ["cooking_b4"], "links_needed": 1, "effect": "less_hunger", "value": 0.1, "icon": "minecraft:clock" },
                  { "id": "cooking_b2", "x": 3, "y": 5, "ranks": 1, "cost": 22, "level": 96, "requires": ["cooking_b1", "cooking_b3"], "links_needed": 1, "effect": "extra_output", "value": 0.12, "items": ["food"], "icon": "minecraft:golden_apple" }
                ],
                "smithing": [
                  { "id": "smithing_w0", "x": 3, "y": 2, "ranks": 1, "cost": 2, "level": 1, "links_needed": 0, "effect": "durability", "value": 0.04, "items": ["#minecraft:pickaxes", "#minecraft:axes", "#minecraft:shovels", "#minecraft:hoes", "minecraft:shears"], "icon": "minecraft:iron_pickaxe" },
                  { "id": "smithing_g3", "x": 3, "y": 1, "ranks": 1, "cost": 3, "level": 11, "requires": ["smithing_w0"], "links_needed": 1, "effect": "durability", "value": 0.04, "items": ["#minecraft:pickaxes", "#minecraft:axes", "#minecraft:shovels", "#minecraft:hoes", "minecraft:shears"], "icon": "minecraft:iron_pickaxe" },
                  { "id": "smithing_w1", "x": 3, "y": 3, "ranks": 1, "cost": 3, "level": 11, "requires": ["smithing_w0"], "links_needed": 1, "effect": "anvil_discount", "value": 0.08, "icon": "minecraft:anvil" },
                  { "id": "smithing_f3", "x": 3, "y": 0, "ranks": 1, "cost": 5, "level": 27, "requires": ["smithing_g3"], "links_needed": 1, "effect": "durability", "value": 0.03, "items": ["*:*"], "icon": "minecraft:smithing_table" },
                  { "id": "smithing_g2", "x": 2, "y": 1, "ranks": 1, "cost": 5, "level": 27, "requires": ["smithing_g3"], "links_needed": 1, "effect": "durability", "value": 0.05, "items": ["#minecraft:enchantable/armor"], "icon": "minecraft:iron_chestplate" },
                  { "id": "smithing_g4", "x": 4, "y": 1, "ranks": 1, "cost": 5, "level": 27, "requires": ["smithing_g3"], "links_needed": 1, "effect": "durability", "value": 0.05, "items": ["#minecraft:swords", "#minecraft:enchantable/bow", "#minecraft:enchantable/crossbow", "#minecraft:enchantable/trident"], "icon": "minecraft:iron_sword" },
                  { "id": "smithing_k3", "x": 3, "y": 4, "ranks": 1, "cost": 5, "level": 27, "requires": ["smithing_w1"], "links_needed": 1, "effect": "anvil_discount", "value": 0.08, "icon": "minecraft:anvil" },
                  { "id": "smithing_f2", "x": 2, "y": 0, "ranks": 1, "cost": 6, "level": 45, "requires": ["smithing_f3"], "links_needed": 1, "effect": "durability", "value": 0.03, "items": ["*:*"], "icon": "minecraft:smithing_table" },
                  { "id": "smithing_f4", "x": 4, "y": 0, "ranks": 1, "cost": 6, "level": 45, "requires": ["smithing_f3"], "links_needed": 1, "effect": "durability", "value": 0.03, "items": ["*:*"], "icon": "minecraft:smithing_table" },
                  { "id": "smithing_g1", "x": 1, "y": 1, "ranks": 1, "cost": 6, "level": 45, "requires": ["smithing_g2"], "links_needed": 1, "effect": "durability", "value": 0.05, "items": ["#minecraft:enchantable/armor"], "icon": "minecraft:iron_chestplate" },
                  { "id": "smithing_g5", "x": 5, "y": 1, "ranks": 1, "cost": 6, "level": 45, "requires": ["smithing_g4"], "links_needed": 1, "effect": "durability", "value": 0.05, "items": ["#minecraft:swords", "#minecraft:enchantable/bow", "#minecraft:enchantable/crossbow", "#minecraft:enchantable/trident"], "icon": "minecraft:iron_sword" },
                  { "id": "smithing_k2", "x": 2, "y": 4, "ranks": 1, "cost": 6, "level": 45, "requires": ["smithing_k3"], "links_needed": 1, "effect": "xp_boost", "value": 0.1, "icon": "minecraft:experience_bottle" },
                  { "id": "smithing_k4", "x": 4, "y": 4, "ranks": 1, "cost": 6, "level": 45, "requires": ["smithing_k3"], "links_needed": 1, "effect": "self_repair", "value": 3, "items": ["*:*"], "icon": "minecraft:grindstone" },
                  { "id": "smithing_f0", "x": 0, "y": 0, "ranks": 1, "cost": 15, "level": 75, "requires": ["smithing_g1"], "links_needed": 1, "effect": "durability", "value": 0.15, "items": ["#minecraft:enchantable/armor"], "icon": "minecraft:netherite_chestplate" },
                  { "id": "smithing_f1", "x": 1, "y": 0, "ranks": 1, "cost": 8, "level": 65, "requires": ["smithing_f0", "smithing_f2"], "links_needed": 1, "effect": "self_repair", "value": 5, "items": ["#minecraft:enchantable/armor"], "icon": "minecraft:chainmail_chestplate" },
                  { "id": "smithing_f5", "x": 5, "y": 0, "ranks": 1, "cost": 8, "level": 65, "requires": ["smithing_f4"], "links_needed": 1, "effect": "self_repair", "value": 5, "items": ["#minecraft:pickaxes", "#minecraft:axes", "#minecraft:shovels", "#minecraft:hoes", "minecraft:shears", "#minecraft:swords", "#minecraft:enchantable/bow", "#minecraft:enchantable/crossbow", "#minecraft:enchantable/trident"], "icon": "minecraft:shears" },
                  { "id": "smithing_f6", "x": 6, "y": 0, "ranks": 1, "cost": 15, "level": 75, "requires": ["smithing_f5", "smithing_g5"], "links_needed": 1, "effect": "durability", "value": 0.15, "items": ["#minecraft:swords", "#minecraft:enchantable/bow", "#minecraft:enchantable/crossbow", "#minecraft:enchantable/trident"], "icon": "minecraft:netherite_sword" },
                  { "id": "smithing_k1", "x": 1, "y": 4, "ranks": 1, "cost": 15, "level": 75, "requires": ["smithing_k2"], "links_needed": 1, "effect": "anvil_discount", "value": 0.2, "icon": "minecraft:damaged_anvil" },
                  { "id": "smithing_k5", "x": 5, "y": 4, "ranks": 1, "cost": 8, "level": 65, "requires": ["smithing_k4"], "links_needed": 1, "effect": "xp_boost", "value": 0.1, "icon": "minecraft:experience_bottle" },
                  { "id": "smithing_hn", "x": 7, "y": 0, "ranks": 1, "cost": 18, "level": 96, "requires": ["smithing_f6"], "links_needed": 1, "effect": "durability", "value": 0.08, "items": ["*:*"], "icon": "minecraft:netherite_block" }
                ],
                "enchanting": [
                  { "id": "enchanting_s1", "x": 3, "y": 1, "ranks": 1, "cost": 1, "level": 1, "links_needed": 0, "effect": "xp_gain", "value": 0.05, "icon": "minecraft:experience_bottle" },
                  { "id": "enchanting_s0", "x": 3, "y": 0, "ranks": 1, "cost": 3, "level": 21, "requires": ["enchanting_s1"], "links_needed": 1, "effect": "xp_boost", "value": 0.1, "icon": "minecraft:experience_bottle" },
                  { "id": "enchanting_l4", "x": 2, "y": 1, "ranks": 1, "cost": 3, "level": 21, "requires": ["enchanting_s1"], "links_needed": 1, "effect": "xp_gain", "value": 0.06, "icon": "minecraft:experience_bottle" },
                  { "id": "enchanting_r3", "x": 4, "y": 1, "ranks": 1, "cost": 3, "level": 21, "requires": ["enchanting_s1"], "links_needed": 1, "effect": "anvil_discount", "value": 0.05, "icon": "minecraft:anvil" },
                  { "id": "enchanting_s2", "x": 3, "y": 2, "ranks": 1, "cost": 3, "level": 21, "requires": ["enchanting_s1"], "links_needed": 1, "effect": "xp_boost", "value": 0.1, "icon": "minecraft:experience_bottle" },
                  { "id": "enchanting_l2", "x": 2, "y": 0, "ranks": 1, "cost": 5, "level": 51, "requires": ["enchanting_l4", "enchanting_s0"], "links_needed": 1, "effect": "refund_levels", "value": 0.04, "icon": "minecraft:lapis_lazuli" },
                  { "id": "enchanting_r0", "x": 4, "y": 0, "ranks": 1, "cost": 5, "level": 51, "requires": ["enchanting_r3", "enchanting_s0"], "links_needed": 1, "effect": "anvil_discount", "value": 0.05, "icon": "minecraft:anvil" },
                  { "id": "enchanting_lk", "x": 1, "y": 1, "ranks": 1, "cost": 10, "level": 61, "requires": ["enchanting_l2", "enchanting_l4", "enchanting_l7"], "links_needed": 4, "effect": "xp_gain", "value": 0.2, "icon": "minecraft:enchanted_book" },
                  { "id": "enchanting_rk", "x": 5, "y": 1, "ranks": 1, "cost": 10, "level": 61, "requires": ["enchanting_r0", "enchanting_r3", "enchanting_r5"], "links_needed": 4, "effect": "anvil_discount", "value": 0.15, "icon": "minecraft:name_tag" },
                  { "id": "enchanting_l7", "x": 2, "y": 2, "ranks": 1, "cost": 5, "level": 51, "requires": ["enchanting_l4", "enchanting_s2"], "links_needed": 1, "effect": "refund_levels", "value": 0.04, "icon": "minecraft:lapis_lazuli" },
                  { "id": "enchanting_r5", "x": 4, "y": 2, "ranks": 1, "cost": 5, "level": 51, "requires": ["enchanting_r3", "enchanting_s2"], "links_needed": 1, "effect": "refund_levels", "value": 0.04, "icon": "minecraft:lapis_lazuli" },
                  { "id": "enchanting_x0", "x": 3, "y": 3, "ranks": 1, "cost": 5, "level": 51, "requires": ["enchanting_s2"], "links_needed": 1, "effect": "refund_levels", "value": 0.04, "icon": "minecraft:lapis_lazuli" },
                  { "id": "enchanting_l0", "x": 0, "y": 0, "ranks": 1, "cost": 7, "level": 86, "requires": ["enchanting_lk"], "links_needed": 1, "effect": "refund_levels", "value": 0.05, "icon": "minecraft:lapis_lazuli" },
                  { "id": "enchanting_l1", "x": 1, "y": 0, "ranks": 1, "cost": 7, "level": 86, "requires": ["enchanting_l0", "enchanting_l2", "enchanting_lk"], "links_needed": 1, "effect": "xp_gain", "value": 0.06, "icon": "minecraft:experience_bottle" },
                  { "id": "enchanting_r1", "x": 5, "y": 0, "ranks": 1, "cost": 7, "level": 86, "requires": ["enchanting_r0", "enchanting_rk"], "links_needed": 1, "effect": "anvil_discount", "value": 0.05, "icon": "minecraft:anvil" },
                  { "id": "enchanting_r2", "x": 6, "y": 0, "ranks": 1, "cost": 13, "level": 96, "requires": ["enchanting_r1", "enchanting_rk"], "links_needed": 1, "effect": "anvil_discount", "value": 0.12, "icon": "minecraft:chipped_anvil" },
                  { "id": "enchanting_l3", "x": 0, "y": 1, "ranks": 1, "cost": 13, "level": 96, "requires": ["enchanting_l0", "enchanting_lk"], "links_needed": 1, "effect": "xp_gain", "value": 0.15, "icon": "minecraft:sculk_catalyst" },
                  { "id": "enchanting_r4", "x": 6, "y": 1, "ranks": 1, "cost": 7, "level": 86, "requires": ["enchanting_r2", "enchanting_rk"], "links_needed": 1, "effect": "xp_gain", "value": 0.06, "icon": "minecraft:experience_bottle" },
                  { "id": "enchanting_l5", "x": 0, "y": 2, "ranks": 1, "cost": 7, "level": 86, "requires": ["enchanting_l3", "enchanting_lk"], "links_needed": 1, "effect": "refund_levels", "value": 0.05, "icon": "minecraft:lapis_lazuli" },
                  { "id": "enchanting_l6", "x": 1, "y": 2, "ranks": 1, "cost": 7, "level": 86, "requires": ["enchanting_l5", "enchanting_l7", "enchanting_lk"], "links_needed": 1, "effect": "xp_gain", "value": 0.06, "icon": "minecraft:experience_bottle" },
                  { "id": "enchanting_r6", "x": 5, "y": 2, "ranks": 1, "cost": 7, "level": 86, "requires": ["enchanting_r5", "enchanting_rk"], "links_needed": 1, "effect": "anvil_discount", "value": 0.05, "icon": "minecraft:anvil" },
                  { "id": "enchanting_r7", "x": 6, "y": 2, "ranks": 1, "cost": 7, "level": 86, "requires": ["enchanting_r4", "enchanting_r6", "enchanting_rk"], "links_needed": 1, "effect": "refund_levels", "value": 0.05, "icon": "minecraft:lapis_lazuli" },
                  { "id": "enchanting_x1", "x": 3, "y": 4, "ranks": 1, "cost": 13, "level": 96, "requires": ["enchanting_x0"], "links_needed": 1, "effect": "refund_levels", "value": 0.1, "icon": "minecraft:lapis_block" }
                ]
              }
            }
            """);

    private static Talents server = parse(JsonFile.parseText(DEFAULTS), true);

    public final boolean allowReset;
    /** Exhaustion for every extra block of the area miner and vein miner (user, 2026-12-03: they should cost hunger). */
    public final double extraBlockExhaustion;
    /** Drops of extra area / vein blocks at the player (user, 2026-12-06: a tunnel left too many items ahead). */
    public final boolean extraDropsAtPlayer;
    private final Map<Skill, List<TalentDef>> bySkill = new EnumMap<>(Skill.class);
    private final Map<String, TalentDef> byId = new HashMap<>();
    /** Every talent's links, both the ones it lists and the ones that list it. */
    private final Map<String, List<TalentDef.Requirement>> links = new HashMap<>();
    private final Map<String, Integer> needed = new HashMap<>();
    private final JsonObject reset;
    /** The talents that apply, as JSON text for the players' games. */
    public final String json;

    private Talents(boolean allowReset, double extraBlockExhaustion, boolean extraDropsAtPlayer,
                    Map<Skill, List<TalentDef>> skills, JsonObject reset, String json) {
        this.allowReset = allowReset;
        this.reset = reset;
        this.extraBlockExhaustion = Math.max(0, extraBlockExhaustion);
        this.extraDropsAtPlayer = extraDropsAtPlayer;
        this.json = json;
        for (Skill skill : Skill.ALL) bySkill.put(skill, List.copyOf(skills.getOrDefault(skill, List.of())));
        bySkill.values().forEach(list -> list.forEach(d -> byId.putIfAbsent(d.id, d)));
        for (TalentDef def : byId.values()) {
            int own = 0;
            for (TalentDef.Requirement req : def.requires) {
                if (!byId.containsKey(req.id()) || req.id().equals(def.id)) continue;
                own++;
                link(def.id, req);
                link(req.id(), new TalentDef.Requirement(def.id, 1));
            }
            needed.put(def.id, def.linksNeeded >= 0 ? def.linksNeeded : own);
        }
    }

    private void link(String id, TalentDef.Requirement other) {
        List<TalentDef.Requirement> list = links.computeIfAbsent(id, k -> new ArrayList<>());
        // a pair listed on both talents counts once
        for (TalentDef.Requirement r : list) if (r.id().equals(other.id())) return;
        list.add(other);
    }

    /** The talents joined to this one by a line. */
    public List<TalentDef.Requirement> links(TalentDef def) {
        return links.getOrDefault(def.id, List.of());
    }

    /** How many linked talents must be learned before this one (0 = a starting talent). */
    public int linksNeeded(TalentDef def) {
        return needed.getOrDefault(def.id, 0);
    }

    /** How many of its linked talents the player has. */
    public int linksTaken(TalentState state, TalentDef def) {
        int n = 0;
        for (TalentDef.Requirement r : links(def)) if (state.rank(r.id()) >= r.rank()) n++;
        return n;
    }

    /**
     * Whether the links allow learning it (user, 2026-12-07, Path of Exile like): a talent opens when enough of its
     * linked talents are learned, from any side. Already learned ranks keep it open.
     */
    public boolean linksMet(TalentState state, TalentDef def) {
        return state.rank(def.id) > 0 || linksTaken(state, def) >= linksNeeded(def);
    }

    /** What taking back a skill's talents costs. */
    public record ResetCost(String item, int count, int everyLevels, int freeUpTo) {
        /** Items needed at this skill level (0 = free). */
        public int amount(int level) {
            if (level <= freeUpTo || count <= 0) return 0;
            return Math.max(count, level / Math.max(1, everyLevels) * count);
        }

        public net.minecraft.world.item.Item itemType() {
            net.minecraft.resources.ResourceLocation id = net.minecraft.resources.ResourceLocation.tryParse(item);
            return id == null ? net.minecraft.world.item.Items.AIR
                    : net.minecraft.core.registries.BuiltInRegistries.ITEM.getOptional(id).orElse(net.minecraft.world.item.Items.AIR);
        }
    }

    public ResetCost resetCost(Skill skill) {
        return resetCost(resetOverride(skill));
    }

    /** The cost with a skill's own values (null or {} = the file's default). */
    public ResetCost resetCost(JsonObject own) {
        JsonObject o = own == null ? reset : own;
        return new ResetCost(JsonFile.string(o, "item", JsonFile.string(reset, "item", "minecraft:diamond")),
                JsonFile.integer(o, "count", JsonFile.integer(reset, "count", 1)),
                JsonFile.integer(o, "every_levels", JsonFile.integer(reset, "every_levels", 10)),
                JsonFile.integer(o, "free_up_to_level", JsonFile.integer(reset, "free_up_to_level", 9)));
    }

    /** A skill's own reset values from the file, or null. */
    public JsonObject resetOverride(Skill skill) {
        JsonElement e = reset.get(skill.id);
        return e != null && e.isJsonObject() ? e.getAsJsonObject() : null;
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
                    TalentDef def = TalentDef.parse(skill, t.getAsJsonObject(), checkMods ? Platform.INSTANCE::isModLoaded : null);
                    if (def == null) continue;
                    if (!seen.add(def.id)) {
                        NekoroRPG.LOGGER.warn("Nekoro RPG: talent id \"{}\" is used twice; only the first counts", def.id);
                        continue;
                    }
                    list.add(def);
                    JsonObject sentEntry = t.getAsJsonObject().deepCopy();
                    if (!def.blocked.isEmpty()) sentEntry.addProperty(TalentDef.BLOCKED, def.blocked);
                    keptList.add(sentEntry);
                }
            }
            out.put(skill, list);
            kept.add(skill.id, keptList);
        }
        JsonObject sent = new JsonObject();
        boolean reset = JsonFile.bool(root, "allow_reset", true);
        sent.addProperty("allow_reset", reset);
        JsonObject resetCost = JsonFile.obj(root, "reset");
        sent.add("reset", resetCost);
        sent.add("skills", kept);
        return new Talents(reset, JsonFile.number(root, "extra_block_exhaustion", 0.2),
                JsonFile.bool(root, "extra_drops_at_player", true), out, resetCost, sent.toString());
    }

    /** The default talents of a skill, as starting points for the tree editor (no mod checks). */
    public static List<TalentDef> defaults(Skill skill) {
        return parse(JsonFile.parseText(DEFAULTS), false).of(skill);
    }

    public static Talents get() {
        return server;
    }

    public static void load() {
        server = parse(JsonFile.read(Platform.INSTANCE.configDir().resolve("Nekoro/RPG/talents.json"), DEFAULTS), true);
    }

    private byte[] packed;

    /** The trees for the players' games, gzip-compressed (an NBT string holds at most 64 KB; the defaults are more). */
    public byte[] packed() {
        if (packed == null) {
            java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
            try (java.util.zip.GZIPOutputStream gz = new java.util.zip.GZIPOutputStream(out)) {
                gz.write(json.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            } catch (java.io.IOException e) {
                throw new java.io.UncheckedIOException(e);
            }
            packed = out.toByteArray();
        }
        return packed;
    }

    /** The talents the server sent as packed() bytes (client side). */
    public static Talents fromServer(byte[] packed) {
        try (java.util.zip.GZIPInputStream gz = new java.util.zip.GZIPInputStream(new java.io.ByteArrayInputStream(packed))) {
            return fromServer(new String(gz.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8));
        } catch (java.io.IOException e) {
            NekoroRPG.LOGGER.warn("Nekoro RPG: could not read the talents from the server", e);
            return parse(new JsonObject(), false);
        }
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
