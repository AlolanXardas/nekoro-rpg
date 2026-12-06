package dev.xardas.nekororpg.api;

import dev.xardas.nekorolibrary.client.NekoroMenus;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.gui.screens.Screen;

import dev.xardas.nekororpg.Skill;
import dev.xardas.nekororpg.client.ClientRpg;

/** Client side, for other mods (read through reflection): the skills this server has on. Keep it stable. */
public final class RpgClientApi {
    private RpgClientApi() { }

    /** Ids of the skills the server has on, in order; empty before the server sent them or without RPG there. */
    public static List<String> shownSkills() {
        List<String> out = new ArrayList<>();
        for (Skill skill : ClientRpg.shownSkills()) out.add(skill.id);
        return out;
    }

    /** The Skills menu (for the side buttons of the other Nekoro menus); Escape goes back to parent. */
    public static Screen menu(Screen parent) {
        return new dev.xardas.nekororpg.client.SkillsScreen(parent);
    }

    private static int freePoints() {
        int sum = 0;
        for (Skill skill : ClientRpg.shown) sum += ClientRpg.points.getOrDefault(skill, 0);
        return sum;
    }

    /** The inventory dot in the Nekoro menus' dot list: purple with talent points to spend, else 0. */
    public static int dotColor() {
        return ClientRpg.known && freePoints() > 0 ? 0xFFD088FF : 0;
    }

    public static List<net.minecraft.network.chat.Component> dotTooltip() {
        int free = freePoints();
        if (!ClientRpg.known || free <= 0) return List.of();
        return List.of(net.minecraft.network.chat.Component.translatable("nekororpg.dot.points", free)
                .withStyle(net.minecraft.ChatFormatting.LIGHT_PURPLE));
    }

    /** Adds this mod's menu to the Nekoro menus (Nekoro Library); called from the client setup. */
    public static void register() {
        NekoroMenus.register(NekoroMenus.Menu.of("skills", 10, RpgClientApi::menu).dot(RpgClientApi::dotColor, RpgClientApi::dotTooltip));
    }
}
