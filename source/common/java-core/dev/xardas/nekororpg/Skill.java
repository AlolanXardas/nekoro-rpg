package dev.xardas.nekororpg;

import java.util.Locale;

/** Every skill, in the order of the skills screen. Groups only order the screen. */
public enum Skill {
    MINING(Group.GATHERING, "minecraft:iron_pickaxe"),
    WOODCUTTING(Group.GATHERING, "minecraft:iron_axe"),
    FARMING(Group.GATHERING, "minecraft:wheat"),
    FISHING(Group.GATHERING, "minecraft:fishing_rod"),
    MELEE(Group.COMBAT, "minecraft:iron_sword"),
    ARCHERY(Group.COMBAT, "minecraft:bow"),
    DEFENSE(Group.COMBAT, "minecraft:shield"),
    AGILITY(Group.COMBAT, "minecraft:feather"),
    TAMING(Group.POKEMON, "cobblemon:poke_ball"),
    HUSBANDRY(Group.POKEMON, "minecraft:lead"),
    COOKING(Group.CRAFTING, "minecraft:bread"),
    SMITHING(Group.CRAFTING, "minecraft:anvil"),
    ENCHANTING(Group.CRAFTING, "minecraft:enchanting_table");

    public enum Group { GATHERING, COMBAT, POKEMON, CRAFTING }

    public static final Skill[] ALL = values();

    public final Group group;
    /** Item shown on the skills screen (Taming falls back to an ender pearl without Cobblemon). */
    public final String icon;
    public final String id = name().toLowerCase(Locale.ROOT);

    Skill(Group group, String icon) {
        this.group = group;
        this.icon = icon;
    }

    public String translationKey() {
        return "nekororpg.skill." + id;
    }

    /** The name for players without the mod on their client ("Mining"). */
    public String englishName() {
        return id.substring(0, 1).toUpperCase(Locale.ROOT) + id.substring(1);
    }

    public static Skill byId(String id) {
        for (Skill skill : ALL) if (skill.id.equals(id)) return skill;
        return null;
    }
}
