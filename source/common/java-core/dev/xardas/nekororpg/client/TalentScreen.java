package dev.xardas.nekororpg.client;

import dev.xardas.nekorolibrary.client.FlatButton;
import dev.xardas.nekorolibrary.client.FlatConfirmScreen;
import dev.xardas.nekorolibrary.client.NekoroMenu;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

import dev.xardas.nekororpg.Skill;
import dev.xardas.nekororpg.talent.TalentDef;
import dev.xardas.nekororpg.talent.TalentState;
import dev.xardas.nekororpg.talent.Talents;

/**
 * One skill's talent tree: click a talent to learn its next rank, right click a learned one to switch it off or on.
 * The server checks every request; this screen only shows what will work.
 */
public final class TalentScreen extends NekoroMenu {
    private static final int NODE = 26, STEP_X = 44, STEP_Y = 40, TREE_W = 4 * STEP_X + NODE;
    private static final int GOLD = 0xFFE0B040, GREEN = 0xFF5FCF5F, GRAY = 0xFF505060, OFF = 0xFF8A6A2A;

    private final Skill skill;
    private FlatButton reset;

    /** back: the Skills menu, where Escape and the Skills side button return to. */
    public TalentScreen(Skill skill, Screen back) {
        super(Component.translatable("nekororpg.talents.title", Component.translatable(skill.translationKey())), "skills", back);
        this.skill = skill;
    }


    @Override
    protected Component header() {
        return Component.translatable("nekororpg.talents.top", Component.translatable(skill.translationKey()), level(), points());
    }

    @Override
    protected int contentHeight() {
        int rows = 0;
        for (TalentDef def : defs()) rows = Math.max(rows, def.y + 1);
        return rows == 0 ? 0 : (rows - 1) * STEP_Y + NODE + 1;
    }

    @Override
    protected void initMenu() {
        reset = addTopButton(topIcon(new ItemStack(net.minecraft.world.item.Items.GRINDSTONE),
                Component.translatable("nekororpg.talents.reset"), b -> confirmReset()));
    }

    private void confirmReset() {
        Component name = Component.translatable(skill.translationKey());
        minecraft.setScreen(new FlatConfirmScreen(yes -> {
            if (yes) ClientRpg.send("reset", skill.id);
            minecraft.setScreen(this);
        }, Component.translatable("nekororpg.talents.reset_confirm", name),
                Component.translatable("nekororpg.talents.reset_confirm.text")));
    }

    private List<TalentDef> defs() {
        Talents t = ClientRpg.talents();
        return t == null ? List.of() : t.of(skill);
    }

    private int level() {
        return ClientRpg.level(ClientRpg.xp.getOrDefault(skill, 0.0));
    }

    private int points() {
        return ClientRpg.points.getOrDefault(skill, 0);
    }

    private TalentState state() {
        TalentState s = ClientRpg.talentState();
        return s == null ? new TalentState() : s;
    }

    // tree layout: columns 0-4 centered, rows from TOP
    private int nodeX(TalentDef def) {
        return contentLeft() + (contentWidth() - TREE_W) / 2 + def.x * STEP_X;
    }

    private int nodeY(TalentDef def) {
        return contentTop() + 1 + def.y * STEP_Y - scroll;
    }

    /** Same checks as the server's RpgPlayer.whyNot. */
    private String whyNot(TalentDef def) {
        TalentState s = state();
        int rank = s.rank(def.id);
        if (rank >= def.ranks) return "max";
        if (level() < def.level(rank + 1)) return "level";
        for (TalentDef.Requirement req : def.requires) if (s.rank(req.id()) < req.rank()) return "requires";
        if (points() < def.cost(rank + 1)) return "points";
        return null;
    }

    private TalentDef at(double mouseX, double mouseY) {
        if (!inContent(mouseX, mouseY)) return null;
        for (TalentDef def : defs()) {
            int x = nodeX(def), y = nodeY(def);
            if (mouseX >= x && mouseX < x + NODE && mouseY >= y && mouseY < y + NODE) return def;
        }
        return null;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        Talents talents = ClientRpg.talents();
        reset.visible = talents != null && talents.allowReset && state().spent(talents, skill) > 0;
        super.render(g, mouseX, mouseY, partialTick);
    }

    @Override
    protected void renderContent(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        Talents talents = ClientRpg.talents();
        List<TalentDef> defs = defs();
        if (defs.isEmpty()) {
            g.drawCenteredString(font, Component.translatable("nekororpg.talents.none"), contentLeft() + contentWidth() / 2,
                    contentTop() + 10, 0xAAAAAA);
            return;
        }
        TalentState s = state();
        // lines first, under the nodes
        for (TalentDef def : defs) {
            for (TalentDef.Requirement req : def.requires) {
                TalentDef from = talents.byId(req.id());
                if (from == null || from.skill != skill) continue;
                line(g, from, def, s.rank(req.id()) >= req.rank() ? GREEN : GRAY);
            }
        }
        TalentDef hovered = at(mouseX, mouseY);
        for (TalentDef def : defs) node(g, def, s, nodeX(def), nodeY(def), def == hovered);
        if (hovered != null) tooltip(tooltip(hovered, s));
    }

    /** An L-shaped line from the bottom of one node to the top of another. */
    private void line(GuiGraphics g, TalentDef from, TalentDef to, int color) {
        int x1 = nodeX(from) + NODE / 2, y1 = nodeY(from) + NODE;
        int x2 = nodeX(to) + NODE / 2, y2 = nodeY(to);
        if (y2 <= y1) {
            // side by side: a straight line between the edges
            int ya = nodeY(from) + NODE / 2;
            int xa = Math.min(x1, x2) + NODE / 2, xb = Math.max(x1, x2) - NODE / 2;
            g.fill(xa, ya, xb, ya + 2, color);
            return;
        }
        int mid = (y1 + y2) / 2;
        g.fill(x1 - 1, y1, x1 + 1, mid + 1, color);
        g.fill(Math.min(x1, x2) - 1, mid - 1, Math.max(x1, x2) + 1, mid + 1, color);
        g.fill(x2 - 1, mid - 1, x2 + 1, y2, color);
    }

    private void node(GuiGraphics g, TalentDef def, TalentState s, int x, int y, boolean over) {
        int rank = s.rank(def.id);
        String why = whyNot(def);
        int border = rank > 0 ? (s.isOn(def.id) ? GOLD : OFF) : why == null ? GREEN : GRAY;
        g.fill(x, y, x + NODE, y + NODE, rank > 0 ? 0xF0302818 : 0xF0101018);
        g.renderOutline(x, y, NODE, NODE, border);
        if (over) g.renderOutline(x - 1, y - 1, NODE + 2, NODE + 2, 0xFFFFFFFF);
        g.renderItem(icon(def), x + 5, y + 4);
        if (rank == 0 && why != null) g.fill(x + 1, y + 1, x + NODE - 1, y + NODE - 1, 0x90000000);
        String text = rank + "/" + def.ranks;
        g.pose().pushPose();
        g.pose().translate(0, 0, 200);
        g.pose().scale(0.5F, 0.5F, 1);
        g.drawString(font, text, (x + NODE - 2) * 2 - font.width(text), (y + NODE - 5) * 2, rank >= def.ranks ? 0xFFE0B040 : 0xFFFFFFFF);
        g.pose().popPose();
    }

    private static ItemStack icon(TalentDef def) {
        ResourceLocation id = ResourceLocation.tryParse(def.icon);
        return id == null ? new ItemStack(net.minecraft.world.item.Items.BOOK)
                : BuiltInRegistries.ITEM.getOptional(id).map(ItemStack::new).orElseGet(() -> new ItemStack(net.minecraft.world.item.Items.BOOK));
    }

    private static String amount(TalentDef def, int rank) {
        double v = def.value * rank;
        if (def.percent()) {
            double pct = v * 100;
            return Math.abs(pct - Math.rint(pct)) < 0.05 ? Math.round(pct) + "%" : String.format(Locale.ROOT, "%.1f%%", pct);
        }
        return Math.abs(v - Math.rint(v)) < 0.005 ? String.valueOf(Math.round(v)) : String.format(Locale.ROOT, "%.1f", v);
    }

    private List<Component> tooltip(TalentDef def, TalentState s) {
        List<Component> lines = new ArrayList<>();
        int rank = s.rank(def.id);
        lines.add(Component.translatable(def.translationKey()).withStyle(ChatFormatting.GOLD));
        lines.add(Component.translatable(def.translationKey() + ".desc", amount(def, Math.max(rank, 1))).withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("nekororpg.talents.rank", rank, def.ranks).withStyle(ChatFormatting.WHITE));
        if (rank > 0 && rank < def.ranks) {
            lines.add(Component.translatable("nekororpg.talents.next", amount(def, rank + 1)).withStyle(ChatFormatting.DARK_AQUA));
        }
        if (rank > 0 && !s.isOn(def.id)) lines.add(Component.translatable("nekororpg.talents.off").withStyle(ChatFormatting.RED));
        if (rank < def.ranks) {
            int need = def.level(rank + 1);
            lines.add(Component.translatable("nekororpg.talents.cost", def.cost(rank + 1))
                    .withStyle(points() >= def.cost(rank + 1) ? ChatFormatting.LIGHT_PURPLE : ChatFormatting.RED));
            if (need > 0) {
                lines.add(Component.translatable("nekororpg.talents.needs_level", need)
                        .withStyle(level() >= need ? ChatFormatting.GREEN : ChatFormatting.RED));
            }
            Talents talents = ClientRpg.talents();
            for (TalentDef.Requirement req : def.requires) {
                TalentDef other = talents == null ? null : talents.byId(req.id());
                Component name = other == null ? Component.literal(req.id()) : Component.translatable(other.translationKey());
                lines.add(Component.translatable("nekororpg.talents.needs", name, req.rank())
                        .withStyle(s.rank(req.id()) >= req.rank() ? ChatFormatting.GREEN : ChatFormatting.RED));
            }
        } else {
            lines.add(Component.translatable("nekororpg.talents.max").withStyle(ChatFormatting.GOLD));
        }
        String why = whyNot(def);
        if (why == null) lines.add(Component.translatable("nekororpg.talents.click_learn").withStyle(ChatFormatting.GREEN));
        if (rank > 0) {
            lines.add(Component.translatable(s.isOn(def.id) ? "nekororpg.talents.right_click_off" : "nekororpg.talents.right_click_on")
                    .withStyle(ChatFormatting.DARK_GRAY));
        }
        return lines;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (super.mouseClicked(mouseX, mouseY, button)) return true;
        TalentDef def = at(mouseX, mouseY);
        if (def != null) {
            if (button == 0 && whyNot(def) == null) {
                ClientRpg.send("learn", def.id);
                SkillsScreen.playClick();
                return true;
            }
            if (button == 1 && state().rank(def.id) > 0) {
                ClientRpg.send("toggle", def.id);
                SkillsScreen.playClick();
                return true;
            }
        }
        return false;
    }

}
