"""
Writes the default talent trees of Nekoro RPG: the "skills" part of Talents.DEFAULTS and the talent texts in en_us.json.
Run: python default_trees.py (from any folder). Kept as the source of the default trees.

Trees (user, 2026-12-08): every skill has its own shape and its own bonuses, about what that skill really does;
no tree copies another. One talent per grid cell, one rank each, links only between neighbor cells (also diagonal).
Shapes: Mining a mine shaft with side tunnels, Woodcutting a tree growing from its roots, Farming three crop rows,
Fishing a line with a hook, Melee a sword, Archery a bow and arrow, Defense a shield, Agility a staircase between
jumps and water, Taming a Poke Ball, Husbandry a family tree, Cooking a pot, Smithing an anvil, Enchanting a book.
Skill levels and costs grow with the distance from the start talent; keystones (keys=...) cost more. Each tree
costs more than 100 points (one per skill level up to 100), so players choose.
"""
import json
import os
import re
from collections import deque

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
JAVA = os.path.join(ROOT, "common", "java-core", "dev", "xardas", "nekororpg", "talent", "Talents.java")
LANG = os.path.join(ROOT, "common", "resources", "assets", "nekororpg", "lang", "en_us.json")

PICK = ["#minecraft:mineable/pickaxe"]
DIG = ["#minecraft:mineable/pickaxe", "#minecraft:mineable/shovel"]
ORES = ["#c:ores", "minecraft:ancient_debris"]
LOGS = ["#minecraft:logs", "#dynamictrees:branches", "#dynamictrees:stripped_branches", "dynamictrees:trunk_shell"]
LEAVES = ["#minecraft:leaves"]
CROPS = ["#minecraft:crops", "#c:crops", "nekorovitals:*_crop", "minecraft:nether_wart"]
GOURDS = ["minecraft:melon", "minecraft:pumpkin", "minecraft:sugar_cane", "minecraft:cactus"]
GRASS = ["minecraft:short_grass", "minecraft:tall_grass", "minecraft:fern", "minecraft:large_fern"]
GROWING = CROPS + ["minecraft:sugar_cane", "minecraft:cactus", "minecraft:melon_stem", "minecraft:pumpkin_stem",
                   "minecraft:sweet_berry_bush", "minecraft:cocoa", "minecraft:bamboo"]
PICKAXES = ["#minecraft:pickaxes"]
AXES = ["#minecraft:axes"]
HOES = ["#minecraft:hoes"]
SWORDS = ["#minecraft:swords"]
RODS = ["#minecraft:enchantable/fishing", "#c:tools/fishing_rod", "cobblemon:*_rod"]
BOWS = ["#minecraft:enchantable/bow", "#minecraft:enchantable/crossbow"]
ARMOR = ["#minecraft:enchantable/armor"]
TOOLS = ["#minecraft:pickaxes", "#minecraft:axes", "#minecraft:shovels", "#minecraft:hoes", "minecraft:shears"]
WEAPONS = ["#minecraft:swords", "#minecraft:enchantable/bow", "#minecraft:enchantable/crossbow",
           "#minecraft:enchantable/trident"]
NO_DT = {"without_mod": "dynamictrees"}
COBBLEMON = {"mod": "cobblemon"}


def t(name, desc, effect, value=None, icon=None, **extra):
    """A talent's bonus: name and description (%s = value) go to the language file."""
    o = {"effect": effect}
    if value is not None:
        o["value"] = value
    o.update(extra)
    if icon:
        o["icon"] = icon
    return name, desc, o


def attr(name, desc, attribute, operation, value, icon, **extra):
    return t(name, desc, "attribute", value, icon, attribute=attribute, operation=operation, **extra)


def potion(name, desc, effect, icon, when="always", level=1, **extra):
    return t(name, desc, "potion", level, icon, potion=effect, when=when, **extra)


def study(skill, value=0.1):
    title = skill.capitalize()
    return t(f"{title} Study", f"%s more {title} XP.", "xp_boost", value, "minecraft:experience_bottle")


def care(name, value, items, icon, what):
    return t(name, f"%s chance that {what} takes no damage.", "durability", value, icon, items=items)


def reach(value=0.5):
    return attr("Long Reach", "Reach blocks %s farther.", "minecraft:player.block_interaction_range", "add_value", value,
                "minecraft:stick")


TOP_LEVEL = 85  # skill level of the talents farthest from the start (keystones +10); slow near the start
KEY_COST = 2.0  # keystones weigh this much more in the cost


def tree(skill, grid, bonuses, paths, start, keys=(), needed=None, levels=None, target=150):
    """grid: rows of two-letter keys ("..": empty cell); paths: chains of keys linked one by one; target: points the
    whole tree costs."""
    needed, levels = needed or {}, levels or {}
    cells = {}
    for y, row in enumerate(grid.strip("\n").splitlines()):
        for x, key in enumerate(row.split()):
            if key != "..":
                assert key not in cells, (skill, key)
                cells[key] = (x, y)
    assert set(cells) == set(bonuses), (skill, set(cells) ^ set(bonuses))
    graph = {k: set() for k in cells}
    for chain in paths:
        keys_ = chain.split()
        for a, b in zip(keys_, keys_[1:]):
            (ax, ay), (bx, by) = cells[a], cells[b]
            assert abs(ax - bx) <= 1 and abs(ay - by) <= 1, (skill, a, b)
            graph[a].add(b)
            graph[b].add(a)
    starts = list(start) if isinstance(start, (list, tuple)) else [start]
    depth = {s: 0 for s in starts}
    queue = deque(starts)
    while queue:
        k = queue.popleft()
        for n in sorted(graph[k]):
            if n not in depth:
                depth[n] = depth[k] + 1
                queue.append(n)
    assert set(depth) == set(cells), (skill, set(cells) - set(depth))
    deepest = max(depth.values())
    weight = {k: (1 + 4 * depth[k] / deepest) * (KEY_COST if k in keys else 1) for k in cells}
    scale = target / sum(weight.values())
    nodes = []
    for k, (x, y) in sorted(cells.items(), key=lambda e: (depth[e[0]], e[1][1], e[1][0])):
        f = depth[k] / deepest
        level = levels.get(k, 1 if k in starts else min(100, round(1 + f ** 1.3 * TOP_LEVEL) + (10 if k in keys else 0)))
        # each link is written once, on the talent farther from the start
        requires = sorted(f"{skill}_{n}" for n in graph[k] if depth[n] < depth[k] or (depth[n] == depth[k] and n < k))
        name, desc, o = bonuses[k]
        n = {"id": f"{skill}_{k}", "x": x, "y": y, "ranks": 1, "cost": max(1, round(weight[k] * scale)), "level": level}
        if requires:
            n["requires"] = requires
        n["links_needed"] = 0 if k in starts else needed.get(k, 1)
        n.update(o)
        n["_name"], n["_desc"] = name, desc
        nodes.append(n)
    return nodes


# ----- Mining: a shaft going down with tunnels; left tunnels break faster and wider, right ones follow the ores

def mine_speed(v):
    return t("Mining Speed", "Blocks for pickaxes break %s faster.", "break_speed", v, "minecraft:golden_pickaxe", blocks=PICK)


def double_ores(v):
    return t("Double Ores", "%s chance of double drops from ores.", "double_drops", v, "minecraft:diamond", blocks=ORES)


def pick_care(v):
    return care("Pickaxe Care", v, PICKAXES, "minecraft:iron_ingot", "a pickaxe")


MINING = tree("mining", """
.. .. .. s0 .. .. .. ..
.. .. st s1 l1 l2 .. ..
a3 a2 a1 s2 .. .. .. ..
c1 .. .. s3 o1 o2 o3 ..
c2 .. .. s4 .. .. o4 ..
b3 b2 b1 s5 .. .. q1 ..
.. .. .. s6 p1 p2 p3 ..
.. .. f1 s7 .. .. p4 ..
.. .. .. s8 .. .. .. ..
""", {
    "s0": mine_speed(0.05), "s1": pick_care(0.05), "s2": mine_speed(0.05), "s3": pick_care(0.05),
    "s4": t("Steady Work", "Breaking stone, ores, dirt and gravel costs %s less hunger, also with the area and vein miner.",
            "less_hunger", 0.25, "minecraft:bread", when="breaking", blocks=DIG),
    "s5": mine_speed(0.06), "s6": pick_care(0.06),
    "s7": attr("Underwater Miner", "Mining under water is %s faster.", "minecraft:player.submerged_mining_speed",
               "add_multiplied_base", 1.0, "minecraft:prismarine_shard"),
    "s8": t("Auto Smelt", "Ores drop smelted items.", "auto_smelt", None, "minecraft:furnace", blocks=["#c:ores"]),
    "st": study("mining"), "l1": reach(),
    "l2": potion("Miner's Lamp", "Night Vision while underground.", "minecraft:night_vision", "minecraft:lantern",
                 when="underground"),
    "a1": mine_speed(0.06), "a2": mine_speed(0.06),
    "a3": t("Area Miner", "Mining a block also breaks the same blocks around it, %s layer deep. Sneak to break only one block.",
            "area_miner", 1, "minecraft:iron_pickaxe", blocks=PICK),
    "c1": potion("Miner's Rhythm", "Haste I while holding a pickaxe.", "minecraft:haste", "minecraft:golden_pickaxe",
                 when="holding", items=PICKAXES),
    "c2": attr("Efficient Miner", "+%s mining efficiency, like the Efficiency enchantment.",
               "minecraft:player.mining_efficiency", "add_value", 2, "minecraft:redstone"),
    "b1": mine_speed(0.07), "b2": mine_speed(0.07),
    "b3": t("Deep Area Miner", "Area mining goes %s layer deeper.", "area_miner", 1, "minecraft:diamond_pickaxe", blocks=PICK),
    "o1": double_ores(0.03), "o2": double_ores(0.03),
    "o3": t("Vein Miner", "Sneak while mining an ore to break up to %s more of the vein.", "vein_miner", 8,
            "minecraft:raw_iron", blocks=ORES),
    "o4": t("Ore Wisdom", "Ores drop %s more experience.", "block_xp", 0.5, "minecraft:experience_bottle", blocks=ORES),
    "q1": double_ores(0.04), "p1": double_ores(0.04), "p2": double_ores(0.04),
    "p3": t("Big Veins", "Sneak-mining a vein breaks up to %s more of it.", "vein_miner", 16, "minecraft:raw_gold", blocks=ORES),
    "p4": t("Prospector", "%s chance of double drops from ores.", "double_drops", 0.08, "minecraft:emerald", blocks=ORES),
    "f1": t("Elder's Bane", "Mining Fatigue cannot slow you down.", "effect_immunity", None, "minecraft:prismarine_crystals",
            potions=["minecraft:mining_fatigue"]),
}, ["s0 s1 s2 s3 s4 s5 s6 s7 s8", "s1 st", "s1 l1 l2", "s2 a1 a2 a3 c1 c2 b3 b2 b1 s5", "s3 o1 o2 o3 o4 q1 p3",
    "s6 p1 p2 p3 p4", "s7 f1"], "s0", keys={"s8", "l2", "a3", "b3", "o3", "p3", "p4"})


# ----- Woodcutting: a tree growing from its roots; the trunk chops, the left crown gathers from leaves, the right
# crown works the wood

def chop(v):
    return t("Chopping Speed", "Logs and tree branches break %s faster.", "break_speed", v, "minecraft:golden_axe", blocks=LOGS)


def forager(v):
    return t("Forager", "%s chance of double drops from leaves.", "double_drops", v, "minecraft:apple", blocks=LEAVES)


def carpenter(v):
    return t("Carpenter", "%s chance of one more plank or stick for each one you craft.", "extra_output", v,
             "minecraft:oak_planks", items=["#minecraft:planks", "minecraft:stick"])


def swing(v):
    return t("Lumberjack's Swing", "Axes deal %s more melee damage.", "held_damage", v, "minecraft:iron_axe", items=AXES)


WOODCUTTING = tree("woodcutting", """
x0 .. k2 k3 k4 .. ..
x1 k1 .. t5 .. k5 x2
k0 .. .. t4 .. .. k6
.. l1 .. t3 .. r1 ..
.. .. l0 t2 r0 .. ..
.. .. .. t1 .. .. ..
.. .. g1 t0 g2 .. ..
.. g3 .. .. .. g4 ..
""", {
    "t0": chop(0.06),
    "t1": t("Steady Swing", "Chopping costs %s less hunger.", "less_hunger", 0.25, "minecraft:bread", when="breaking",
            blocks=LOGS),
    "t2": chop(0.06),
    "t3": potion("Lumberjack's Rhythm", "Haste I while holding an axe.", "minecraft:haste", "minecraft:golden_axe",
                 when="holding", items=AXES),
    "t4": chop(0.08), "t5": reach(),
    "k3": t("Timber", "Logs and tree branches break %s faster.", "break_speed", 0.25, "minecraft:netherite_axe", blocks=LOGS),
    "g1": care("Axe Care", 0.08, AXES, "minecraft:iron_ingot", "an axe"),
    "g3": care("Tempered Axe", 0.2, AXES, "minecraft:netherite_ingot", "an axe"),
    "g2": study("woodcutting"),
    "g4": attr("Tree Climber", "Fall damage starts %s blocks later.", "minecraft:generic.safe_fall_distance", "add_value", 2,
               "minecraft:vine"),
    "l0": forager(0.05),
    "l1": t("Leaf Shredder", "Leaves break %s faster.", "break_speed", 1.0, "minecraft:shears", blocks=LEAVES),
    "k0": forager(0.05), "k1": forager(0.06),
    "k2": t("Orchard Keeper", "%s chance of double drops from leaves.", "double_drops", 0.12, "minecraft:golden_apple",
            blocks=LEAVES),
    "r0": carpenter(0.1), "r1": swing(0.06), "k6": carpenter(0.1), "k5": swing(0.08),
    "k4": t("Master Carpenter", "%s chance of one more plank or stick for each one you craft.", "extra_output", 0.15,
            "minecraft:crafting_table", items=["#minecraft:planks", "minecraft:stick"]),
    "x1": t("Tree Feller", "Sneak while chopping a log to fell up to %s more logs.", "vein_miner", 16,
            "minecraft:oak_sapling", blocks=["#minecraft:logs"], **NO_DT),
    "x0": t("Big Tree Feller", "Tree felling takes up to %s more logs.", "vein_miner", 32, "minecraft:dark_oak_sapling",
            blocks=["#minecraft:logs"], **NO_DT),
    "x2": t("Double Logs", "%s chance of double drops from logs.", "double_drops", 0.08, "minecraft:oak_log",
            blocks=["#minecraft:logs"], **NO_DT),
}, ["g3 g1 t0 g2 g4", "t0 t1 t2 t3 t4 t5 k3", "t2 l0 l1 k0 k1 k2 k3", "t2 r0 r1 k6 k5 k4 k3", "k0 x1 x0", "k1 x1",
    "k5 x2 k6"], "t0", keys={"k3", "g3", "k2", "k4"})


# ----- Farming: three crop rows joined by paths; harvesting on top, yield in the middle, growth at the bottom

def harvest(v):
    return t("Wide Harvest", "Sneak while harvesting a ripe crop to harvest up to %s more nearby.", "vein_miner", v,
             "minecraft:golden_hoe", blocks=CROPS)


def rich(v):
    return t("Rich Harvest", "%s chance of double drops from ripe crops.", "double_drops", v, "minecraft:wheat",
             blocks=CROPS + GOURDS)


def green(v):
    return t("Green Thumb", "Crops around you grow %s faster.", "growth_aura", v, "minecraft:bone_meal", blocks=GROWING)


FARMING = tree("farming", """
a0 a1 a2 a3 a4 a5
w0 .. .. w1 .. ..
b0 b1 b2 b3 b4 b5
w2 .. .. w3 .. ..
c0 c1 c2 c3 c4 c5
""", {
    "w1": t("Replant", "Harvested ripe crops plant themselves again.", "replant", None, "minecraft:wheat_seeds", blocks=CROPS),
    "a3": harvest(3), "a2": harvest(3), "a1": harvest(4),
    "a0": t("Great Harvest", "Sneak-harvesting takes up to %s more crops.", "vein_miner", 12, "minecraft:diamond_hoe",
            blocks=CROPS),
    "a4": care("Hoe Care", 0.1, HOES, "minecraft:iron_ingot", "a hoe"),
    "a5": care("Tempered Hoe", 0.25, HOES, "minecraft:netherite_ingot", "a hoe"),
    "b3": rich(0.03), "b2": rich(0.03), "b1": rich(0.04),
    "b0": t("Golden Harvest", "%s chance of double drops from ripe crops.", "double_drops", 0.1, "minecraft:golden_carrot",
            blocks=CROPS + GOURDS),
    "b4": t("Seed Finder", "%s chance of double drops from grass and ferns.", "double_drops", 0.25, "minecraft:short_grass",
            blocks=GRASS),
    "b5": t("Gourd Grower", "%s chance of double drops from melons, pumpkins, sugar cane and cactus.", "double_drops", 0.15,
            "minecraft:melon_slice", blocks=GOURDS),
    "w3": study("farming"),
    "c3": green(0.2),
    "c2": t("Steady Hands", "Harvesting costs %s less hunger.", "less_hunger", 0.3, "minecraft:bread", when="breaking",
            blocks=CROPS + GOURDS),
    "c1": green(0.2),
    "c0": t("Fertile Ground", "Crops around you grow %s faster.", "growth_aura", 0.5, "minecraft:moss_block", blocks=GROWING),
    "c4": attr("Quiet Steps", "Sneaking is %s faster.", "minecraft:player.sneaking_speed", "add_value", 0.15,
               "minecraft:leather_boots", format="percent"),
    "c5": reach(),
    "w0": t("Bountiful Harvest", "%s chance of double drops from ripe crops.", "double_drops", 0.06, "minecraft:hay_block",
            blocks=CROPS + GOURDS),
    "w2": t("Rain Dance", "Crops around you grow %s faster.", "growth_aura", 0.3, "minecraft:water_bucket", blocks=GROWING),
}, ["a0 a1 a2 a3 a4 a5", "b0 b1 b2 b3 b4 b5", "c0 c1 c2 c3 c4 c5", "a3 w1 b3", "b3 w3 c3", "a0 w0 b0", "b0 w2 c0"],
    "w1", keys={"a0", "b0", "c0", "a5"}, needed={"w0": 2, "w2": 2})


# ----- Fishing: the rod at the top left, the line going down, the hook at the bottom

def luck(v):
    return attr("Angler's Luck", "+%s luck for better fishing loot.", "minecraft:generic.luck", "add_value", v,
                "minecraft:rabbit_foot")


def bite(v):
    return t("Quick Bite", "Fish and Pokemon bite %s sooner.", "fish_speed", v, "minecraft:fishing_rod")


def catch(v):
    return t("Double Catch", "%s chance to catch everything twice.", "double_catch", v, "minecraft:cod")


FISHING = tree("fishing", """
r0 r1 l0 .. .. .. ..
u0 .. l1 st .. .. ..
.. .. l2 .. .. .. ..
.. .. l3 bb .. .. ..
.. .. l4 .. h5 .. ..
.. fs l5 .. .. h4 ..
.. .. l6 .. .. h3 dr
.. .. .. h1 h2 .. ..
""", {
    "r0": care("Rod Care", 0.08, RODS, "minecraft:string", "a fishing rod"),
    "u0": care("Unbreakable Line", 0.25, RODS, "minecraft:cobweb", "a fishing rod"),
    "r1": bite(0.1), "l0": luck(0.5), "l1": bite(0.1), "st": study("fishing"), "l2": luck(0.5), "l3": catch(0.04),
    "bb": potion("Lucky Charm", "Luck I while holding a fishing rod.", "minecraft:luck", "minecraft:rabbit_foot",
                 when="holding", items=RODS),
    "l4": luck(0.5), "l5": catch(0.04),
    "fs": attr("Fortune of the Sea", "+%s luck for better fishing loot.", "minecraft:generic.luck", "add_value", 1.0,
               "minecraft:heart_of_the_sea"),
    "l6": bite(0.15),
    "h1": attr("Deep Breath", "+%s oxygen under water.", "minecraft:generic.oxygen_bonus", "add_value", 2,
               "minecraft:glass_bottle"),
    "h2": attr("Swimmer", "%s faster swimming.", "minecraft:generic.water_movement_efficiency", "add_value", 0.1,
               "minecraft:prismarine_shard", format="percent"),
    "h3": t("Full Net", "%s chance to catch everything twice.", "double_catch", 0.1, "minecraft:salmon"),
    "h4": bite(0.15),
    "h5": potion("Sea's Blessing", "Conduit Power while in water.", "minecraft:conduit_power", "minecraft:conduit",
                 when="in_water"),
    "dr": t("Waterproof", "%s less drowning damage.", "resist", 0.5, "minecraft:turtle_helmet",
            damage=["#minecraft:is_drowning"]),
}, ["r0 r1 l0 l1 l2 l3 l4 l5 l6 h1 h2 h3 h4 h5", "r0 u0", "l1 st", "l3 bb", "l5 fs", "h3 dr"], "r0",
    keys={"u0", "fs", "h3", "h5", "bb"})


# ----- Melee: a sword pointing down; swords on the left of the guard, axes on the right, the blade for every fight

def strength(v):
    return attr("Strength", "%s more melee damage.", "minecraft:generic.attack_damage", "add_multiplied_total", v,
                "minecraft:iron_sword")


def swift(v):
    return attr("Swiftness", "%s faster attacks.", "minecraft:generic.attack_speed", "add_multiplied_total", v,
                "minecraft:feather")


def lifesteal(v):
    return t("Lifesteal", "Heals %s of the melee damage you deal.", "lifesteal", v, "minecraft:glistering_melon_slice")


def slayer(name, what, tag, icon):
    return t(name, f"%s more damage to {what}.", "slayer", 0.15, icon, entities=[tag])


MELEE = tree("melee", """
.. .. st p0 .. .. ..
.. .. .. p1 .. .. ..
g0 g1 g2 p2 g3 g4 g5
d0 .. .. b0 .. .. d1
.. .. s1 b1 s2 .. ..
.. .. .. b2 .. .. ..
.. .. s3 b3 s4 .. ..
.. .. .. b4 .. .. ..
.. .. s5 b5 s6 .. ..
.. .. .. b6 .. .. ..
""", {
    "st": study("melee"), "p0": strength(0.02),
    "p1": care("Weapon Care", 0.06, SWORDS + AXES, "minecraft:iron_ingot", "a sword or axe"),
    "p2": strength(0.02), "g2": swift(0.03),
    "g1": attr("Sweeping Edge", "+%s sweeping attack damage.", "minecraft:player.sweeping_damage_ratio", "add_value", 0.15,
               "minecraft:stone_sword", format="percent"),
    "g0": t("Sword Mastery", "Swords deal %s more damage.", "held_damage", 0.08, "minecraft:diamond_sword", items=SWORDS),
    "d0": attr("Flurry", "%s faster attacks.", "minecraft:generic.attack_speed", "add_multiplied_total", 0.06,
               "minecraft:golden_sword"),
    "g3": strength(0.03),
    "g4": attr("Long Arms", "Reach enemies %s blocks farther.", "minecraft:player.entity_interaction_range", "add_value", 0.5,
               "minecraft:trident"),
    "g5": t("Axe Mastery", "Axes deal %s more damage.", "held_damage", 0.1, "minecraft:diamond_axe", items=AXES),
    "d1": attr("Brute", "%s more melee damage.", "minecraft:generic.attack_damage", "add_multiplied_total", 0.06,
               "minecraft:mace"),
    "b0": strength(0.03), "b1": lifesteal(0.015), "b2": strength(0.03), "b3": lifesteal(0.015),
    "b4": t("Finisher", "%s more melee damage to enemies under a third of their health.", "execute", 0.25,
            "minecraft:netherite_sword"),
    "b5": strength(0.04),
    "b6": potion("Berserker", "Strength I while your health is low.", "minecraft:strength", "minecraft:blaze_powder",
                 when="low_health"),
    "s1": slayer("Undead Slayer", "the undead", "#minecraft:undead", "minecraft:bone"),
    "s2": slayer("Bug Slayer", "spiders, bees and other arthropods", "#minecraft:arthropod", "minecraft:spider_eye"),
    "s3": slayer("Illager Bane", "illagers", "#minecraft:illager", "minecraft:crossbow"),
    "s4": t("Looter", "%s chance that a monster you kill drops its loot twice.", "extra_loot", 0.1, "minecraft:rotten_flesh",
            entities=["monster"]),
    "s5": t("Vampire", "Heals %s of the melee damage you deal.", "lifesteal", 0.03, "minecraft:ghast_tear"),
    "s6": care("Tempered Blade", 0.2, SWORDS + AXES, "minecraft:netherite_ingot", "a sword or axe"),
}, ["st p0 p1 p2 b0 b1 b2 b3 b4 b5 b6", "p2 g2 g1 g0 d0", "p2 g3 g4 g5 d1", "b1 s1", "b1 s2", "b3 s3", "b3 s4", "b5 s5",
    "b5 s6"], "p0", keys={"d0", "d1", "b4", "b6", "s5"})


# ----- Archery: a bow on the left (care above the grip, footwork below), the arrow flying right

def sharp(v):
    return t("Sharp Arrows", "Your arrows deal %s more damage.", "projectile_damage", v, "minecraft:arrow")


def bow_care(v):
    return care("Bow Care", v, BOWS, "minecraft:string", "a bow or crossbow")


def feet(v):
    return attr("Light Feet", "%s faster walking.", "minecraft:generic.movement_speed", "add_multiplied_base", v,
                "minecraft:sugar")


def long_shot(v):
    return t("Long Shot", "Arrows deal %s more damage for every 10 blocks they fly.", "long_shot", v,
             "minecraft:spectral_arrow")


def saver(v):
    return t("Arrow Saver", "%s chance that a shot uses no arrow.", "arrow_save", v, "minecraft:arrow")


ARCHERY = tree("archery", """
.. b0 .. .. .. .. .. ..
b1 .. .. .. .. .. .. ..
b2 f1 .. .. sn .. h1 ..
b3 a0 a1 a2 a3 a4 a5 h0
b4 f2 st .. as .. h2 ..
b5 .. .. .. .. .. .. ..
.. b6 .. .. .. .. .. ..
""", {
    "b3": sharp(0.03), "b2": bow_care(0.08), "b1": bow_care(0.08),
    "b0": care("Tempered Bow", 0.2, BOWS, "minecraft:netherite_ingot", "a bow or crossbow"),
    "b4": feet(0.02), "b5": feet(0.02),
    "b6": attr("Hit and Run", "%s faster walking.", "minecraft:generic.movement_speed", "add_multiplied_base", 0.05,
               "minecraft:rabbit_foot"),
    "a0": sharp(0.03), "f1": saver(0.1),
    "f2": potion("Night Hunter", "Night Vision while holding a bow or crossbow.", "minecraft:night_vision",
                 "minecraft:ender_eye", when="holding", items=BOWS),
    "a1": long_shot(0.03), "st": study("archery"), "a2": sharp(0.04),
    "a3": t("Hunter's Bounty", "%s chance that an animal you kill drops its loot twice.", "extra_loot", 0.15,
            "minecraft:leather", entities=["animal"]),
    "sn": t("Sniper", "Arrows deal %s more damage for every 10 blocks they fly.", "long_shot", 0.05, "minecraft:spyglass"),
    "as": saver(0.1), "a4": sharp(0.04), "a5": long_shot(0.03),
    "h1": t("Infinite Quiver", "%s chance that a shot uses no arrow.", "arrow_save", 0.25, "minecraft:tipped_arrow"),
    "h2": t("Monster Hunter", "%s more damage to monsters.", "slayer", 0.1, "minecraft:zombie_head", entities=["monster"]),
    "h0": t("Deadeye", "Your arrows deal %s more damage.", "projectile_damage", 0.1, "minecraft:target"),
}, ["b0 b1 b2 b3 b4 b5 b6", "b3 a0 a1 a2 a3 a4 a5 h0", "a0 f1", "a0 f2", "a1 st", "a3 sn", "a3 as", "a5 h1 h0",
    "a5 h2 h0"], "b3", keys={"b0", "b6", "h0", "h1", "sn"})


# ----- Defense: a shield; armor along the top rim, mobs down the left edge, the elements down the right edge,
# health down the middle to the point

def tough(v):
    return t("Toughness", "%s less damage from mobs.", "damage_reduction", v, "minecraft:shield")


def vital(v):
    return attr("Vitality", "+%s max health.", "minecraft:generic.max_health", "add_value", v, "minecraft:apple")


def steady(v):
    return attr("Steadfast", "%s knockback resistance.", "minecraft:generic.knockback_resistance", "add_value", v,
                "minecraft:anvil", format="percent")


def thick():
    return attr("Thick Skin", "+%s armor.", "minecraft:generic.armor", "add_value", 1, "minecraft:leather_chestplate")


DEFENSE = tree("defense", """
s0 s1 s2 s3 s4 s5 s6
e0 .. st c0 bh .. e1
e2 .. .. c1 .. .. e3
.. e4 .. c2 .. e5 ..
.. .. e6 c3 e7 .. ..
.. .. .. pt .. .. ..
""", {
    "s3": tough(0.02), "s2": care("Armor Care", 0.06, ARMOR, "minecraft:iron_ingot", "armor"), "s1": thick(),
    "s0": care("Tempered Armor", 0.15, ARMOR, "minecraft:netherite_ingot", "armor"),
    "s4": steady(0.1),
    "s5": attr("Bulwark", "+%s armor toughness.", "minecraft:generic.armor_toughness", "add_value", 1,
               "minecraft:diamond_chestplate"),
    "s6": steady(0.1), "st": study("defense"), "bh": thick(),
    "e0": tough(0.02),
    "e2": t("Thorns", "Mobs that hit you take %s of the damage back.", "thorns", 0.15, "minecraft:cactus"),
    "e4": tough(0.03),
    "e6": t("Iron Skin", "%s less damage from mobs.", "damage_reduction", 0.06, "minecraft:iron_chestplate"),
    "e1": t("Fireproof", "%s less fire and lava damage.", "resist", 0.25, "minecraft:magma_cream",
            damage=["#minecraft:is_fire"]),
    "e3": t("Blast Proof", "%s less explosion damage.", "resist", 0.3, "minecraft:tnt", damage=["#minecraft:is_explosion"]),
    "e5": t("Arrow Ward", "%s less damage from arrows and other projectiles.", "resist", 0.2, "minecraft:arrow",
            damage=["#minecraft:is_projectile"]),
    "e7": t("Antidote", "Poison cannot affect you.", "effect_immunity", None, "minecraft:spider_eye",
            potions=["minecraft:poison"]),
    "c0": vital(2), "c1": vital(2),
    "c2": potion("Second Wind", "Regeneration I while your health is low.", "minecraft:regeneration",
                 "minecraft:golden_apple", when="low_health"),
    "c3": vital(2),
    "pt": potion("Last Stand", "Resistance I while your health is low.", "minecraft:resistance",
                 "minecraft:totem_of_undying", when="low_health"),
}, ["s0 s1 s2 s3 s4 s5 s6", "s0 e0 e2 e4 e6 pt", "s6 e1 e3 e5 e7 pt", "s3 c0 c1 c2 c3 pt", "s2 st", "s4 bh"], "s3",
    keys={"s0", "e6", "c2", "pt"}, needed={"pt": 2})


# ----- Agility: a staircase run from the bottom left to the top right; jumps above it, water below it

def quick(v):
    return attr("Quick Feet", "%s faster walking.", "minecraft:generic.movement_speed", "add_multiplied_base", v,
                "minecraft:sugar")


def soft():
    return attr("Soft Landing", "Fall damage starts %s blocks later.", "minecraft:generic.safe_fall_distance", "add_value", 1,
                "minecraft:feather")


def endurance():
    return t("Endurance", "Sprinting costs %s less hunger.", "less_hunger", 0.2, "minecraft:cooked_beef", when="sprinting")


def high_jump():
    return attr("High Jump", "+%s jump strength.", "minecraft:generic.jump_strength", "add_value", 0.04,
                "minecraft:slime_ball", format="percent")


def swimmer():
    return attr("Swimmer", "%s faster swimming.", "minecraft:generic.water_movement_efficiency", "add_value", 0.1,
                "minecraft:prismarine_shard", format="percent")


AGILITY = tree("agility", """
.. .. .. .. .. .. u5 te
.. .. .. .. .. u4 tc td
.. .. .. .. u3 ta tb w5
.. .. .. u2 t8 t9 w4 ..
.. .. u1 t6 t7 w3 .. ..
.. u0 t4 t5 w2 .. .. ..
.. t2 t3 w1 .. .. .. ..
t0 t1 w0 .. .. .. .. ..
""", {
    "t0": quick(0.015), "t1": endurance(), "t2": quick(0.015),
    "t3": attr("Step Assist", "Walk up full blocks without jumping.", "minecraft:generic.step_height", "add_value", 0.4,
               "minecraft:oak_stairs"),
    "t4": quick(0.015), "t5": soft(), "t6": quick(0.02), "t7": study("agility"),
    "t8": attr("Sprinter", "%s faster walking.", "minecraft:generic.movement_speed", "add_multiplied_base", 0.04,
               "minecraft:golden_boots"),
    "t9": soft(), "ta": endurance(), "tb": soft(), "tc": quick(0.02), "td": quick(0.02),
    "te": attr("Wind Runner", "%s faster walking.", "minecraft:generic.movement_speed", "add_multiplied_base", 0.06,
               "minecraft:wind_charge"),
    "u0": high_jump(),
    "u1": t("Double Jump", "Press jump in the air to jump again, up to %s times.", "double_jump", 1, "minecraft:rabbit_foot"),
    "u2": high_jump(),
    "u3": attr("Featherweight", "Fall damage %s.", "minecraft:generic.fall_damage_multiplier", "add_multiplied_base", -0.25,
               "minecraft:phantom_membrane"),
    "u4": t("Triple Jump", "+%s jump in the air, on top of Double Jump.", "double_jump", 1, "minecraft:phantom_membrane"),
    "u5": t("Cat Landing", "%s less fall damage.", "resist", 0.4, "minecraft:string", damage=["#minecraft:is_fall"]),
    "w0": swimmer(),
    "w1": attr("Diver", "+%s oxygen under water.", "minecraft:generic.oxygen_bonus", "add_value", 2, "minecraft:turtle_helmet"),
    "w2": swimmer(),
    "w3": potion("Dolphin Kick", "Dolphin's Grace while swimming.", "minecraft:dolphins_grace", "minecraft:heart_of_the_sea",
                 when="swimming"),
    "w4": attr("Quiet Steps", "Sneaking is %s faster.", "minecraft:player.sneaking_speed", "add_value", 0.15,
               "minecraft:leather_boots", format="percent"),
    "w5": t("Unstoppable", "Slowness cannot affect you.", "effect_immunity", None, "minecraft:honey_bottle",
            potions=["minecraft:slowness"]),
}, ["t0 t1 t2 t3 t4 t5 t6 t7 t8 t9 ta tb tc td te", "t2 u0 u1 u2 u3 u4 u5 te", "t1 w0 w1 w2 w3 w4 w5 td"], "t0",
    keys={"t3", "te", "u1", "u4", "u5", "w3"})


# ----- Taming (Cobblemon): a Poke Ball; battles in the red top, friendship, catching and shinies in the white bottom

def coach(v):
    return t("Coaching", "Your Pokemon get %s more battle experience.", "pokemon_exp", v, "cobblemon:exp_candy_s", **COBBLEMON)


def friend(v):
    return t("Friendship", "Your Pokemon gain %s more friendship.", "friendship", v, "cobblemon:soothe_bell", **COBBLEMON)


def lucky(v):
    return t("Lucky Ball", "%s chance that a failed Poke Ball throw catches after all.", "capture_chance", v,
             "cobblemon:poke_ball", **COBBLEMON)


def shiny(v):
    return t("Shiny Hunter", "Pokemon appear shiny %s more often for you.", "shiny_chance", v, "cobblemon:shiny_stone",
             **COBBLEMON)


TAMING = tree("taming", """
.. .. r2 r3 r4 .. ..
.. r1 .. .. .. r5 ..
r0 .. .. .. .. .. r6
m0 n1 n2 cc n4 n5 m6
o0 .. .. .. .. .. o6
.. o1 .. .. .. o5 ..
.. .. o2 o3 o4 .. ..
""", {
    "cc": coach(0.03), "n2": friend(0.1), "n1": friend(0.1), "n4": lucky(0.03), "n5": lucky(0.03),
    "m0": study("taming"), "m6": study("taming"),
    "r0": coach(0.04), "r1": coach(0.04), "r2": coach(0.05),
    "r3": t("Great Coach", "Your Pokemon get %s more battle experience.", "pokemon_exp", 0.12, "cobblemon:exp_candy_xl",
            **COBBLEMON),
    "r4": coach(0.05), "r5": coach(0.04), "r6": coach(0.04),
    "o0": friend(0.15),
    "o1": t("Best Friends", "Your Pokemon gain %s more friendship.", "friendship", 0.3, "cobblemon:friend_ball", **COBBLEMON),
    "o2": shiny(0.1),
    "o3": t("Shiny Charm", "Pokemon appear shiny %s more often for you.", "shiny_chance", 0.3, "minecraft:nether_star",
            **COBBLEMON),
    "o4": shiny(0.1),
    "o5": t("Master Catcher", "%s chance that a failed Poke Ball throw catches after all.", "capture_chance", 0.08,
            "cobblemon:ultra_ball", **COBBLEMON),
    "o6": lucky(0.04),
}, ["m0 r0 r1 r2 r3 r4 r5 r6 m6", "m0 o0 o1 o2 o3 o4 o5 o6 m6", "m0 n1 n2 cc n4 n5 m6"], "cc",
    keys={"r3", "o1", "o3", "o5"})


# ----- Husbandry (only without Cobblemon): a family tree with two parents at the top

def twins(v):
    return t("Twins", "%s chance of a second baby when breeding.", "twins", v, "minecraft:egg")


def recovery(v):
    return t("Quick Recovery", "Parents can breed again %s sooner.", "breed_cooldown", v, "minecraft:wheat")


def growth(v):
    return t("Fast Growth", "Babies you breed grow up %s sooner.", "fast_growth", v, "minecraft:carrot")


def butcher(v):
    return t("Butcher", "%s chance that an animal you kill drops its loot twice.", "extra_loot", v, "minecraft:beef",
             entities=["animal"])


HUSBANDRY = tree("husbandry", """
p0 .. .. .. p1
.. m0 .. m1 ..
.. .. c0 .. ..
.. d0 c1 d1 ..
e0 .. c2 .. e1
.. f0 .. f1 ..
""", {
    "p0": twins(0.03), "m0": twins(0.03), "p1": recovery(0.15), "m1": recovery(0.15),
    "c0": t("Family", "Babies you breed grow up %s sooner.", "fast_growth", 0.25, "minecraft:cake"),
    "c1": study("husbandry"), "d0": growth(0.15), "e0": growth(0.2), "d1": butcher(0.1), "e1": butcher(0.15),
    "c2": t("Big Family", "%s chance of a second baby when breeding.", "twins", 0.1, "minecraft:turtle_egg"),
    "f0": twins(0.05), "f1": recovery(0.2),
}, ["p0 m0 c0 m1 p1", "c0 c1 c2", "c1 d0 e0", "c1 d1 e1", "c2 f0", "c2 f1"], ["p0", "p1"],
    keys={"c0", "c2"}, needed={"c0": 2}, target=110)


# ----- Cooking: a pot with steam; making more food on the left rim, more from each meal on the right rim, a strong
# stomach in the walls and the bottom

def cook(v):
    return t("Generous Cook", "%s chance of one more of each food you make.", "extra_output", v, "minecraft:bread",
             items=["food"])


def fed(v):
    return t("Well Fed", "Food fills %s more hunger and saturation.", "well_fed", v, "minecraft:cooked_beef")


def slow(v):
    return t("Slow Metabolism", "You get hungry %s slower.", "less_hunger", v, "minecraft:clock")


COOKING = tree("cooking", """
.. .. v0 .. v1 .. ..
.. .. .. v2 .. .. ..
h0 r1 r2 r3 r4 r5 h1
.. w0 .. .. .. w1 ..
.. w2 .. .. .. w3 ..
.. b0 b1 b2 b3 b4 ..
""", {
    "r3": cook(0.04), "r2": cook(0.04), "r1": cook(0.04),
    "h0": t("Feast Maker", "%s chance of one more of each food you make.", "extra_output", 0.1, "minecraft:cake",
            items=["food"]),
    "r4": fed(0.08), "r5": fed(0.08),
    "h1": t("Hearty Meals", "Food fills %s more hunger and saturation.", "well_fed", 0.2, "minecraft:rabbit_stew"),
    "v2": study("cooking"), "v0": study("cooking"),
    "v1": t("Taste Tester", "Food fills %s more hunger and saturation.", "well_fed", 0.1, "minecraft:honey_bottle"),
    "w0": slow(0.08), "w2": slow(0.08),
    "w1": t("Iron Stomach", "Hunger from bad food cannot affect you.", "effect_immunity", None, "minecraft:rotten_flesh",
            potions=["minecraft:hunger"]),
    "w3": t("Strong Stomach", "Poison and Nausea cannot affect you.", "effect_immunity", None, "minecraft:pufferfish",
            potions=["minecraft:poison", "minecraft:nausea"]),
    "b0": cook(0.05), "b1": fed(0.08),
    "b2": t("Master Chef", "%s chance of one more of each food you make.", "extra_output", 0.12, "minecraft:golden_apple",
            items=["food"]),
    "b3": slow(0.1), "b4": fed(0.08),
}, ["h0 r1 r2 r3 r4 r5 h1", "r3 v2 v0", "v2 v1", "r1 w0 w2 b0 b1 b2 b3 b4 w3 w1 r5"], "r3",
    keys={"h0", "h1", "b2", "w1", "w3"})


# ----- Smithing: an anvil; the face keeps every item whole, the middle splits tools, armor and weapons, the base
# makes repairs cheaper

def mw(v):
    return t("Masterwork", "%s chance that any item takes no damage.", "durability", v, "minecraft:smithing_table",
             items=["*:*"])


def thrift(v):
    return t("Thrifty Repair", "Anvil uses cost %s fewer levels.", "anvil_discount", v, "minecraft:anvil")


SMITHING = tree("smithing", """
f0 f1 f2 f3 f4 f5 f6 hn
.. g1 g2 g3 g4 g5 .. ..
.. .. .. w0 .. .. .. ..
.. .. .. w1 .. .. .. ..
.. k1 k2 k3 k4 k5 .. ..
""", {
    "w0": care("Tool Care", 0.04, TOOLS, "minecraft:iron_pickaxe", "a tool"),
    "w1": thrift(0.08), "k3": thrift(0.08), "k2": study("smithing"),
    "k1": t("Master Smith", "Anvil uses cost %s fewer levels.", "anvil_discount", 0.2, "minecraft:damaged_anvil"),
    "k4": t("Maintenance", "Held and worn items mend %s durability per minute.", "self_repair", 3, "minecraft:grindstone",
            items=["*:*"]),
    "k5": study("smithing"),
    "g3": care("Tool Care", 0.04, TOOLS, "minecraft:iron_pickaxe", "a tool"),
    "g2": care("Armor Care", 0.05, ARMOR, "minecraft:iron_chestplate", "armor"),
    "g1": care("Armor Care", 0.05, ARMOR, "minecraft:iron_chestplate", "armor"),
    "g4": care("Weapon Care", 0.05, WEAPONS, "minecraft:iron_sword", "a weapon"),
    "g5": care("Weapon Care", 0.05, WEAPONS, "minecraft:iron_sword", "a weapon"),
    "f0": care("Tempered Armor", 0.15, ARMOR, "minecraft:netherite_chestplate", "armor"),
    "f1": t("Armor Upkeep", "Worn armor mends %s durability per minute.", "self_repair", 5,
            "minecraft:chainmail_chestplate", items=ARMOR),
    "f2": mw(0.03), "f3": mw(0.03), "f4": mw(0.03),
    "f5": t("Tool Upkeep", "Held tools and weapons mend %s durability per minute.", "self_repair", 5, "minecraft:shears",
            items=TOOLS + WEAPONS),
    "f6": care("Tempered Weapons", 0.15, WEAPONS, "minecraft:netherite_sword", "a weapon"),
    "hn": t("Grandmaster", "%s chance that any item takes no damage.", "durability", 0.08, "minecraft:netherite_block",
            items=["*:*"]),
}, ["f0 f1 f2 f3 f4 f5 f6 hn", "g1 g2 g3 g4 g5", "g1 f0", "g3 f3", "g5 f6", "g3 w0 w1 k3", "k1 k2 k3 k4 k5"], "w0",
    keys={"k1", "f0", "f6", "hn"})


# ----- Enchanting: an open book with a ribbon; experience on the left page, the anvil on the right page; the middle of
# each page needs four of the talents around it

def wisdom(v):
    return t("Wisdom", "Experience orbs give %s more experience.", "xp_gain", v, "minecraft:experience_bottle")


def refund(v):
    return t("Refund", "%s chance to get the levels back after enchanting or using an anvil.", "refund_levels", v,
             "minecraft:lapis_lazuli")


def discount(v):
    return t("Anvil Discount", "Anvil uses cost %s fewer levels.", "anvil_discount", v, "minecraft:anvil")


ENCHANTING = tree("enchanting", """
l0 l1 l2 s0 r0 r1 r2
l3 lk l4 s1 r3 rk r4
l5 l6 l7 s2 r5 r6 r7
.. .. .. x0 .. .. ..
.. .. .. x1 .. .. ..
""", {
    "s1": wisdom(0.05), "s0": study("enchanting"), "s2": study("enchanting"), "x0": refund(0.04),
    "x1": t("Arcane Thrift", "%s chance to get the levels back after enchanting or using an anvil.", "refund_levels", 0.1,
            "minecraft:lapis_block"),
    "l2": refund(0.04), "l4": wisdom(0.06), "l7": refund(0.04), "l1": wisdom(0.06), "l6": wisdom(0.06), "l0": refund(0.05),
    "l3": t("Deep Wisdom", "Experience orbs give %s more experience.", "xp_gain", 0.15, "minecraft:sculk_catalyst"),
    "l5": refund(0.05),
    "lk": t("Lore Keeper", "Experience orbs give %s more experience.", "xp_gain", 0.2, "minecraft:enchanted_book"),
    "r0": discount(0.05), "r3": discount(0.05), "r5": refund(0.04), "r1": discount(0.05), "r6": discount(0.05),
    "r2": t("Master of Anvils", "Anvil uses cost %s fewer levels.", "anvil_discount", 0.12, "minecraft:chipped_anvil"),
    "r4": wisdom(0.06), "r7": refund(0.05),
    "rk": t("Anvil Sage", "Anvil uses cost %s fewer levels.", "anvil_discount", 0.15, "minecraft:name_tag"),
}, ["s0 s1 s2 x0 x1", "l2 l1 l0 l3 l5 l6 l7 l4 l2", "s0 l2", "s1 l4", "s2 l7", "r0 r1 r2 r4 r7 r6 r5 r3 r0", "s0 r0",
    "s1 r3", "s2 r5"] + [f"lk {k}" for k in ("l0", "l1", "l2", "l3", "l4", "l5", "l6", "l7")]
   + [f"rk {k}" for k in ("r0", "r1", "r2", "r3", "r4", "r5", "r6", "r7")], "s1",
    keys={"x1", "l3", "r2", "lk", "rk"}, needed={"lk": 4, "rk": 4})

TREES = {"mining": MINING, "woodcutting": WOODCUTTING, "farming": FARMING, "fishing": FISHING, "melee": MELEE,
         "archery": ARCHERY, "defense": DEFENSE, "agility": AGILITY, "taming": TAMING, "husbandry": HUSBANDRY,
         "cooking": COOKING, "smithing": SMITHING, "enchanting": ENCHANTING}

ORDER = ["id", "x", "y", "ranks", "cost", "level", "requires", "links_needed", "without_mod", "mod", "effect", "value",
         "attribute", "operation", "format", "potion", "potions", "when", "blocks", "items", "entities", "damage", "icon"]


def line(n):
    o = {k: n[k] for k in ORDER if k in n}
    return "{ " + ", ".join(json.dumps(k) + ": " + json.dumps(v) for k, v in o.items()) + " }"


def main():
    indent = " " * 18
    parts = []
    for skill, nodes in TREES.items():
        ids = [n["id"] for n in nodes]
        assert len(ids) == len(set(ids)), skill
        cells = [(n["x"], n["y"]) for n in nodes]
        assert len(cells) == len(set(cells)), skill
        assert max(n["x"] for n in nodes) <= 7, skill
        parts.append(" " * 16 + json.dumps(skill) + ": [\n" + ",\n".join(indent + line(n) for n in nodes) + "\n" + " " * 16 + "]")
    skills = '"skills": {\n' + ",\n".join(parts) + "\n" + " " * 14 + "}"
    java = open(JAVA, encoding="utf-8").read()
    # DEFAULTS is one or more text blocks joined at run time (one Java constant may not be longer than 64 KB)
    m = re.search(r"static final String DEFAULTS = (.*?);\n\n    private static Talents server", java, re.S)
    text = "".join(re.findall(r'"""\n(.*?\n)            """', m.group(1), re.S))
    start = text.index('"skills": {')
    end = text.rindex("\n            }\n")
    text = text[:start] + skills + text[end:]
    text = text.replace('//   "x", "y": place in the tree (columns 0-4, rows from 0 at the top);',
                        '//   "x", "y": place in the tree (columns 0-7, rows from 0 at the top);')
    chunks, cur = [], ""
    for ln in text.splitlines(keepends=True):
        if len(cur) + len(ln) > 30000:
            chunks.append(cur)
            cur = ""
        cur += ln
    chunks.append(cur)
    joined = "String.join(\"\",\n" + ",\n".join('            """\n' + c + '            """' for c in chunks) + ")"
    java = java[:m.start(1)] + joined + java[m.end(1):]
    open(JAVA, "w", encoding="utf-8", newline="\n").write(java)

    lang = open(LANG, encoding="utf-8").read()
    texts = {}
    for nodes in TREES.values():
        for n in nodes:
            texts[f"nekororpg.talent.{n['id']}"] = n["_name"]
            texts[f"nekororpg.talent.{n['id']}.desc"] = n["_desc"]
    data = json.loads(lang)
    # texts of earlier generated trees (mining_a1, mining_bridge_1, mining_mastery, mining_s0...) go; <skill>_xp stays
    for k in [k for k in data if re.match(r"nekororpg\.talent\.[a-z]+_([a-d]\d+|[a-z][a-z0-9]|bridge_\d|mastery)(\.desc)?$", k)
              and not re.match(r"nekororpg\.talent\.[a-z]+_xp(\.desc)?$", k)]:
        del data[k]
    data.update(texts)
    open(LANG, "w", encoding="utf-8", newline="\n").write(json.dumps(data, indent=2, ensure_ascii=False) + "\n")
    for skill, nodes in TREES.items():
        print(f"{skill}: {len(nodes)} talents, {sum(n['cost'] for n in nodes)} points, "
              f"levels {min(n['level'] for n in nodes)}-{max(n['level'] for n in nodes)}")


if __name__ == "__main__":
    main()
