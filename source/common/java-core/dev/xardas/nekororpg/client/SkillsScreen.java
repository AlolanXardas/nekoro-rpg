package dev.xardas.nekororpg.client;

import dev.xardas.nekorolibrary.client.FlatButton;
import dev.xardas.nekorolibrary.client.NekoroMenu;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import dev.xardas.nekororpg.Skill;

/** Every shown skill as a card: icon, name, level, progress to the next level, free talent points. */
public final class SkillsScreen extends NekoroMenu implements NekoroMenu.Root {
    private static final int CARD_W = 148, CARD_H = 44, GAP = 4, ICON = 26;
    private static final int BAR_COLOR = 0xFF5FCF5F;

    /** parent: the screen to go back to (the inventory when opened from its dot), or null. */
    public SkillsScreen(Screen parent) {
        super(Component.translatable("nekororpg.screen.title"), "skills", parent);
    }


    @Override
    protected Component header() {
        if (!ClientRpg.known) return Component.empty();
        int totalLevel = 0;
        for (Skill skill : ClientRpg.shown) totalLevel += ClientRpg.level(ClientRpg.xp.getOrDefault(skill, 0.0));
        return Component.translatable("nekororpg.screen.total", totalLevel);
    }

    private int columns() {
        return Mth.clamp((contentWidth() + GAP) / (CARD_W + GAP), 1, 3);
    }

    private int gridLeft() {
        int cols = columns();
        return contentLeft() + (contentWidth() - (cols * CARD_W + (cols - 1) * GAP)) / 2;
    }

    @Override
    protected int contentHeight() {
        int rows = (ClientRpg.shown.size() + columns() - 1) / columns();
        return Math.max(0, rows * (CARD_H + GAP) - GAP);
    }

    @Override
    protected void renderContent(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        if (!ClientRpg.known) {
            graphics.drawCenteredString(font, Component.translatable("nekororpg.screen.no_data"),
                    contentLeft() + contentWidth() / 2, contentTop(), 0xAAAAAA);
            return;
        }
        Skill hovered = cardAt(mouseX, mouseY);
        int cols = columns(), left = gridLeft();
        for (int i = 0; i < ClientRpg.shown.size(); i++) {
            Skill skill = ClientRpg.shown.get(i);
            int x = left + (i % cols) * (CARD_W + GAP);
            int y = contentTop() + (i / cols) * (CARD_H + GAP) - scroll;
            card(graphics, skill, x, y, skill == hovered);
        }
        if (hovered != null) tooltip(tooltip(hovered));
    }

    /** The skill card under the mouse, or null. */
    private Skill cardAt(double mouseX, double mouseY) {
        if (!inContent(mouseX, mouseY)) return null;
        int cols = columns(), left = gridLeft();
        for (int i = 0; i < ClientRpg.shown.size(); i++) {
            int x = left + (i % cols) * (CARD_W + GAP);
            int y = contentTop() + (i / cols) * (CARD_H + GAP) - scroll;
            if (mouseX >= x && mouseX < x + CARD_W && mouseY >= y && mouseY < y + CARD_H) return ClientRpg.shown.get(i);
        }
        return null;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (super.mouseClicked(mouseX, mouseY, button)) return true;
        Skill skill = ClientRpg.known && button == 0 ? cardAt(mouseX, mouseY) : null;
        if (skill != null) {
            minecraft.setScreen(new TalentScreen(skill, this));
            playClick();
            return true;
        }
        return false;
    }

    /**
     * A skill card: "Mining: Level 9", the XP bar with its numbers on it, "Points: 5", and the skill's picture in a
     * square box on the right.
     */
    private void card(GuiGraphics g, Skill skill, int x, int y, boolean over) {
        double xp = ClientRpg.xp.getOrDefault(skill, 0.0);
        int level = ClientRpg.level(xp);
        double into = xp - ClientRpg.total(level), need = ClientRpg.toNext(level);
        int color = BAR_COLOR;

        FlatButton.box(g, over ? FlatButton.PANEL_HIGHLIGHTED : FlatButton.PANEL, x, y, CARD_W, CARD_H);

        int boxX = x + CARD_W - 5 - ICON, boxY = y + (CARD_H - ICON) / 2;
        FlatButton.box(g, FlatButton.ICON_BOX, boxX, boxY, ICON, ICON);
        g.pose().pushPose();
        g.pose().translate(boxX + ICON / 2f - 10, boxY + ICON / 2f - 10, 0);
        g.pose().scale(1.25F, 1.25F, 1);
        g.renderItem(icon(skill), 0, 0);
        g.pose().popPose();

        int textX = x + 5, right = boxX - 5, textW = right - textX;
        Component head = Component.translatable(skill.translationKey()).append(": ")
                .append(Component.translatable("nekororpg.screen.level", level).withStyle(s -> s.withColor(levelColor(level))));
        int headW = font.width(head);
        if (headW > textW) {
            float scale = (float) textW / headW;
            g.pose().pushPose();
            g.pose().translate(textX, y + 5, 0);
            g.pose().scale(scale, scale, 1);
            g.drawString(font, head, 0, 0, 0xFFFFFF);
            g.pose().popPose();
        } else {
            g.drawString(font, head, textX, y + 5, 0xFFFFFF);
        }

        // the XP numbers sit on the bar
        g.fill(textX, y + 16, right, y + 26, 0xFF2A2A30);
        g.fill(textX, y + 16, textX + (int) Math.round(textW * Mth.clamp(into / need, 0, 1)), y + 26, color);
        g.drawCenteredString(font, Component.translatable("nekororpg.screen.progress", (long) Math.floor(into), (long) need),
                textX + textW / 2, y + 17, 0xFFFFFF);

        int free = ClientRpg.points.getOrDefault(skill, 0);
        g.drawString(font, Component.translatable("nekororpg.screen.points_short", free), textX, y + 31,
                free > 0 ? 0xD088FF : 0x808080);
    }

    private static final int[] LEVEL_COLORS = {0x55FF55, 0xFFFF55, 0xFFAA00, 0xFF5555};

    /** Like the rankings in Nekoro Multiplayer's Tab list: green at 1 to red at 100, purple above, gray at 0. */
    static int levelColor(int level) {
        if (level <= 0) return 0xAAAAAA;
        if (level > 100) return 0xC070FF;
        double pos = (level - 1) / 99.0 * (LEVEL_COLORS.length - 1);
        int i = Math.min(LEVEL_COLORS.length - 2, (int) pos);
        double t = pos - i;
        int a = LEVEL_COLORS[i], b = LEVEL_COLORS[i + 1];
        int r = (int) Math.round(((a >> 16) & 0xFF) * (1 - t) + ((b >> 16) & 0xFF) * t);
        int gr = (int) Math.round(((a >> 8) & 0xFF) * (1 - t) + ((b >> 8) & 0xFF) * t);
        int bl = (int) Math.round((a & 0xFF) * (1 - t) + (b & 0xFF) * t);
        return (r << 16) | (gr << 8) | bl;
    }

    static ItemStack icon(Skill skill) {
        return BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(skill.icon)).map(ItemStack::new)
                .orElseGet(() -> new ItemStack(Items.ENDER_PEARL));
    }

    private static List<Component> tooltip(Skill skill) {
        List<Component> lines = new ArrayList<>();
        lines.add(Component.translatable(skill.translationKey()).withStyle(ChatFormatting.WHITE));
        lines.add(Component.translatable("nekororpg.skill." + skill.id + ".how").withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("nekororpg.screen.total_xp", (long) Math.floor(ClientRpg.xp.getOrDefault(skill, 0.0)))
                .withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("nekororpg.screen.points", ClientRpg.points.getOrDefault(skill, 0))
                .withStyle(ChatFormatting.LIGHT_PURPLE));
        lines.add(Component.translatable("nekororpg.screen.open_talents").withStyle(ChatFormatting.DARK_GRAY));
        return lines;
    }
}
