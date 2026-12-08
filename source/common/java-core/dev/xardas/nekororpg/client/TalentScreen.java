package dev.xardas.nekororpg.client;

import dev.xardas.nekorolibrary.client.FlatButton;
import dev.xardas.nekorolibrary.client.FlatConfirmScreen;
import dev.xardas.nekorolibrary.client.NekoroMenu;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import org.lwjgl.glfw.GLFW;

import com.mojang.math.Axis;

import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import dev.xardas.nekororpg.JsonFile;
import dev.xardas.nekororpg.Skill;
import dev.xardas.nekororpg.talent.TalentDef;
import dev.xardas.nekororpg.talent.TalentState;
import dev.xardas.nekororpg.talent.Talents;

/**
 * One skill's talent tree: click a talent to learn its next rank, right click a learned one to switch it off or on.
 * The server checks every request; this screen only shows what will work. Links work both ways: a talent opens when
 * enough of its linked talents are learned.
 * Operators also get the tree editor (book next to the X): a grid where every talent fills one cell, ready talents to
 * drag in the right panel, and the modes Delete, Link and Move (one at a time). Changes stay in a working copy until
 * Save sends the tree to the server, which writes talents.json for everyone.
 */
public final class TalentScreen extends NekoroMenu {
    static final int NODE = 26, STEP_X = 44, STEP_Y = 40;
    private static final int GOLD = 0xFFE0B040, GREEN = 0xFF5FCF5F, HALF = 0xFF7F9A7F, GRAY = 0xFF505060, OFF = 0xFF8A6A2A;
    private static final int CELL = 0x30FFFFFF, SELECTED = 0xFFFFFF60, LINK = 0xFFB0B0C0;
    private static final int ROW_H = 18, PANEL_HEAD = 13;

    /** Editor modes (user, 2026-12-07): only one at a time; NONE = click to change or add a talent. */
    enum Mode {
        NONE(0, Items.AIR), DELETE(GLFW.GLFW_KEY_D, Items.BARRIER), LINK(GLFW.GLFW_KEY_L, Items.CHAIN), MOVE(GLFW.GLFW_KEY_M, Items.PISTON);

        final int key;
        final net.minecraft.world.item.Item icon;

        Mode(int key, net.minecraft.world.item.Item icon) {
            this.key = key;
            this.icon = icon;
        }

        String id() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    /** Extra ready talents besides the defaults of each skill. */
    private static final Map<Skill, List<String>> EXTRA_TEMPLATES = new EnumMap<>(Skill.class);
    static {
        EXTRA_TEMPLATES.put(Skill.MINING, List.of("""
                { "name": "Stone Mining Speed", "desc": "Stone and deepslate break %s faster.", "effect": "break_speed",
                  "value": 0.1, "blocks": ["minecraft:stone", "minecraft:deepslate"], "icon": "minecraft:stone_pickaxe" }"""));
    }

    private final Skill skill;
    private FlatButton reset;

    // ----- tree editor (operators)
    private record Snapshot(List<JsonObject> talents, JsonObject reset) { }

    /** The working copy of this skill's talents while editing, else null. */
    private List<JsonObject> work;
    /** The skill's own reset cost in the working copy ({} = the default). */
    private JsonObject workReset = new JsonObject();
    private List<TalentDef> workDefs = List.of();
    /** Earlier states for Undo, and the current one (pushed when the next change comes). */
    private final Deque<Snapshot> undo = new ArrayDeque<>();
    private Snapshot last;
    private Mode mode = Mode.NONE;
    /** Saved: the tree shown stays the working copy until the server's new talents arrive. */
    private Talents savedFrom;
    private String selected;
    private TalentDef dragging;
    private boolean dragMoved;
    private double dragX, dragY;
    /** Ready talents of the right panel, and the one being dragged from there. */
    private List<JsonObject> templates = List.of();
    private List<TalentDef> templateDefs = List.of();
    private int draggingTemplate = -1;
    private int panelScroll;

    /** back: the Skills menu, where Escape and the Skills side button return to. */
    public TalentScreen(Skill skill, Screen back) {
        super(Component.translatable("nekororpg.talents.title", Component.translatable(skill.translationKey())), "skills", back);
        this.skill = skill;
    }

    @Override
    protected Component header() {
        if (editing()) {
            MutableComponent top = Component.translatable("nekororpg.editor.top", Component.translatable(skill.translationKey()));
            if (mode != Mode.NONE) top.append(" · ").append(Component.translatable("nekororpg.editor.mode." + mode.id() + ".name"));
            return top;
        }
        return Component.translatable("nekororpg.talents.top", Component.translatable(skill.translationKey()), level(), points());
    }

    private boolean editing() {
        return work != null;
    }

    private boolean changed() {
        return !undo.isEmpty();
    }

    private boolean operator() {
        return minecraft != null && minecraft.player != null && minecraft.player.hasPermissions(2);
    }

    @Override
    protected boolean rightPanel() {
        return editing();
    }

    @Override
    protected int contentHeight() {
        int rows = 0;
        for (TalentDef def : defs()) rows = Math.max(rows, def.y + 1);
        if (editing()) rows += 2;   // room to add talents below the tree
        return rows == 0 ? 0 : (rows - 1) * STEP_Y + NODE + 1;
    }

    @Override
    protected void initMenu() {
        if (operator()) {
            FlatButton edit = addTopButton(topIcon(new ItemStack(Items.WRITABLE_BOOK),
                    Component.translatable(editing() ? "nekororpg.editor.stop" : "nekororpg.editor.start"), b -> toggleEditing()));
            edit.selected = editing();
        }
        if (editing()) {
            boolean open = changed() && savedFrom == null;
            addTopButton(FlatButton.symbol(0, 0, BUTTON, "✔", Component.translatable("nekororpg.editor.save"), b -> save())).active = open;
            addTopButton(FlatButton.symbol(0, 0, BUTTON, "←", Component.translatable("nekororpg.editor.undo_all"), b -> confirmUndo())).active = open;
            addTopButton(topIcon(new ItemStack(Items.CLOCK), Component.translatable("nekororpg.editor.undo"), b -> undoOne())).active = open;
            for (Mode m : new Mode[] {Mode.MOVE, Mode.LINK, Mode.DELETE}) {
                FlatButton b = addTopButton(topIcon(new ItemStack(m.icon), Component.translatable("nekororpg.editor.mode." + m.id()), x -> setMode(m)));
                b.selected = mode == m;
                b.active = savedFrom == null;
            }
            addTopButton(topIcon(new ItemStack(Items.GRINDSTONE), Component.translatable("nekororpg.editor.reset_cost"),
                    b -> minecraft.setScreen(new ResetCostScreen(this, skill, workReset)))).active = savedFrom == null;
            reset = null;
        } else {
            reset = addTopButton(topIcon(new ItemStack(Items.GRINDSTONE), resetTooltip(), b -> confirmReset()));
        }
    }

    // ----- reset

    /** Items the reset costs now (0 = free). */
    private int resetAmount() {
        Talents talents = ClientRpg.talents();
        if (talents == null || minecraft.player == null || minecraft.player.getAbilities().instabuild) return 0;
        Talents.ResetCost cost = talents.resetCost(skill);
        return cost.itemType() == Items.AIR ? 0 : cost.amount(level());
    }

    private Component resetCostText() {
        int amount = resetAmount();
        if (amount <= 0) return Component.translatable("nekororpg.talents.reset_free");
        return Component.translatable("nekororpg.talents.reset_cost", amount, new ItemStack(ClientRpg.talents().resetCost(skill).itemType()).getHoverName());
    }

    private boolean canPayReset() {
        int amount = resetAmount();
        return amount <= 0 || minecraft.player.getInventory().countItem(ClientRpg.talents().resetCost(skill).itemType()) >= amount;
    }

    private Component resetTooltip() {
        if (minecraft == null || ClientRpg.talents() == null) return Component.translatable("nekororpg.talents.reset");
        return Component.translatable("nekororpg.talents.reset").append("\n")
                .append(resetCostText().copy().withStyle(canPayReset() ? ChatFormatting.GRAY : ChatFormatting.RED));
    }

    private void confirmReset() {
        Component name = Component.translatable(skill.translationKey());
        int amount = resetAmount();
        Component text = amount <= 0 ? Component.translatable("nekororpg.talents.reset_confirm.text")
                : Component.translatable("nekororpg.talents.reset_confirm.paid", resetCostText());
        minecraft.setScreen(new FlatConfirmScreen(yes -> {
            if (yes) ClientRpg.send("reset", skill.id);
            minecraft.setScreen(this);
        }, Component.translatable("nekororpg.talents.reset_confirm", name), text));
    }

    // ----- data

    private List<TalentDef> defs() {
        if (editing()) return workDefs;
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

    // ----- layout: the editor shows the whole grid; otherwise the tree is centered

    private int columns() {
        return Math.max(1, (contentWidth() - NODE) / STEP_X + 1);
    }

    private int gridLeft() {
        return contentLeft() + (contentWidth() - ((columns() - 1) * STEP_X + NODE)) / 2;
    }

    private int treeLeft() {
        if (editing()) return gridLeft();
        int min = Integer.MAX_VALUE, max = 0;
        for (TalentDef def : defs()) {
            min = Math.min(min, def.x);
            max = Math.max(max, def.x);
        }
        if (min == Integer.MAX_VALUE) return gridLeft();
        return contentLeft() + (contentWidth() - ((max - min) * STEP_X + NODE)) / 2 - min * STEP_X;
    }

    private int cellX(int column) {
        return treeLeft() + column * STEP_X;
    }

    private int cellY(int row) {
        return contentTop() + 1 + row * STEP_Y - scroll;
    }

    private int nodeX(TalentDef def) {
        return cellX(def.x);
    }

    private int nodeY(TalentDef def) {
        return cellY(def.y);
    }

    /** The grid cell under the mouse in the editor: {column, row}, or null outside the grid. */
    private int[] cellAt(double mouseX, double mouseY) {
        if (!inContent(mouseX, mouseY)) return null;
        int col = (int) Math.floor((mouseX - gridLeft() + (STEP_X - NODE) / 2.0) / STEP_X);
        int row = (int) Math.floor((mouseY - (contentTop() + 1 - scroll) + (STEP_Y - NODE) / 2.0) / STEP_Y);
        if (col < 0 || col >= columns() || row < 0) return null;
        return new int[] {col, row};
    }

    private TalentDef inCell(int col, int row) {
        for (TalentDef def : defs()) if (def.x == col && def.y == row) return def;
        return null;
    }

    /** Same checks as the server's RpgPlayer.whyNot. */
    private String whyNot(TalentDef def) {
        TalentState s = state();
        int rank = s.rank(def.id);
        if (rank >= def.ranks) return "max";
        if (level() < def.level(rank + 1)) return "level";
        Talents talents = ClientRpg.talents();
        if (talents != null && !talents.linksMet(s, def)) return "requires";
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

    // ----- drawing

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        if (savedFrom != null && ClientRpg.talents() != savedFrom) {
            // the server's new trees arrived: the saved tree is the real one now
            stopEditing();
        }
        if (editing() && !operator()) stopEditing();
        Talents talents = ClientRpg.talents();
        if (reset != null) {
            reset.visible = talents != null && talents.allowReset && state().spent(talents, skill) > 0;
            reset.active = reset.visible && canPayReset();
        }
        super.render(g, mouseX, mouseY, partialTick);
        if (editing()) renderPanel(g, mouseX, mouseY);
    }

    @Override
    protected void renderContent(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        List<TalentDef> defs = defs();
        if (editing()) {
            renderEditor(g, mouseX, mouseY);
            return;
        }
        Talents talents = ClientRpg.talents();
        if (defs.isEmpty()) {
            g.drawCenteredString(font, Component.translatable(operator() ? "nekororpg.talents.none_operator" : "nekororpg.talents.none"),
                    contentLeft() + contentWidth() / 2, contentTop() + 10, 0xAAAAAA);
            return;
        }
        TalentState s = state();
        // lines first, under the nodes: green when both ends are learned, paler when one is
        for (TalentDef def : defs) {
            for (TalentDef.Requirement req : def.requires) {
                TalentDef from = talents.byId(req.id());
                if (from == null || from.skill != skill) continue;
                boolean a = s.rank(req.id()) >= req.rank(), b = s.rank(def.id) > 0;
                line(g, from, def, a && b ? GREEN : a || b ? HALF : GRAY);
            }
        }
        TalentDef hovered = at(mouseX, mouseY);
        for (TalentDef def : defs) node(g, def, s, nodeX(def), nodeY(def), def == hovered);
        if (hovered != null) tooltip(tooltip(hovered, s));
    }

    private void renderEditor(GuiGraphics g, int mouseX, int mouseY) {
        int rows = Math.max((contentHeight() - NODE - 1) / STEP_Y + 1, (contentBottom() - contentTop() + scroll) / STEP_Y + 1);
        for (int row = 0; row < rows; row++) {
            for (int col = 0; col < columns(); col++) g.renderOutline(cellX(col), cellY(row), NODE, NODE, CELL);
        }
        for (TalentDef def : workDefs) {
            for (TalentDef.Requirement req : def.requires) {
                TalentDef from = byWorkId(req.id());
                if (from != null) line(g, from, def, LINK);
            }
        }
        TalentDef hovered = at(mouseX, mouseY);
        TalentDef linkFrom = mode == Mode.LINK && selected != null ? byWorkId(selected) : null;
        if (linkFrom != null && inContent(mouseX, mouseY)) {
            // the link being made follows the mouse
            float x1 = nodeX(linkFrom) + NODE / 2F, y1 = nodeY(linkFrom) + NODE / 2F;
            segment(g, x1, y1, mouseX, mouseY, NODE / 2F, 0, SELECTED);
        }
        boolean placing = (dragging != null && dragMoved) || draggingTemplate >= 0;
        int[] target = placing ? cellAt(mouseX, mouseY) : null;
        if (target != null) g.fill(cellX(target[0]), cellY(target[1]), cellX(target[0]) + NODE, cellY(target[1]) + NODE, 0x40FFFFFF);
        for (TalentDef def : workDefs) {
            if (def == dragging && dragMoved) continue;
            editNode(g, def, nodeX(def), nodeY(def), def == hovered);
        }
        if (dragging != null && dragMoved) {
            g.pose().pushPose();
            g.pose().translate(0, 0, 300);
            editNode(g, dragging, mouseX - NODE / 2, mouseY - NODE / 2, false);
            g.pose().popPose();
        } else if (placing) {
            return;
        } else if (hovered != null) {
            tooltip(editTooltip(hovered));
        } else if (mode == Mode.NONE) {
            int[] cell = cellAt(mouseX, mouseY);
            if (cell != null) {
                g.renderOutline(cellX(cell[0]), cellY(cell[1]), NODE, NODE, 0x80FFFFFF);
                tooltip(List.of(Component.translatable("nekororpg.editor.click_add").withStyle(ChatFormatting.GRAY)));
            }
        }
    }

    /** The ready talents in the right panel. */
    private void renderPanel(GuiGraphics g, int mouseX, int mouseY) {
        int x = rightLeft(), w = rightWidth(), top = listTop(), bottom = panelBottom();
        g.drawString(font, Component.translatable("nekororpg.editor.templates"), x + 2, rightTop() + 2, 0xC0C0C0);
        panelScroll = Mth.clamp(panelScroll, 0, panelMaxScroll());
        int hovered = templateAt(mouseX, mouseY);
        g.enableScissor(x, top, x + w, bottom);
        for (int i = 0; i < templateDefs.size(); i++) {
            int y = top + i * ROW_H - panelScroll;
            if (y + ROW_H < top || y > bottom) continue;
            if (i == hovered) g.fill(x, y, x + w, y + ROW_H, 0x30FFFFFF);
            TalentDef def = templateDefs.get(i);
            g.renderItem(icon(def), x + 1, y + 1);
            String name = def.nameText().getString();
            if (font.width(name) > w - 22) name = font.plainSubstrByWidth(name, w - 22 - font.width("...")) + "...";
            g.drawString(font, name, x + 20, y + 5, 0xE0E0E0);
        }
        g.disableScissor();
        if (draggingTemplate >= 0 && draggingTemplate < templateDefs.size()) {
            g.pose().pushPose();
            g.pose().translate(0, 0, 300);
            editNode(g, templateDefs.get(draggingTemplate), mouseX - NODE / 2, mouseY - NODE / 2, false);
            g.pose().popPose();
        } else if (hovered >= 0) {
            TalentDef def = templateDefs.get(hovered);
            List<Component> lines = new ArrayList<>();
            lines.add(def.nameText().copy().withStyle(ChatFormatting.GOLD));
            addDesc(lines, def, 1);
            if (def.works()) lines.add(effectLine(def));
            lines.add(Component.translatable("nekororpg.editor.template_drag").withStyle(ChatFormatting.DARK_GRAY));
            tooltip(lines);
        }
    }

    private int listTop() {
        return rightTop() + PANEL_HEAD;
    }

    private int panelBottom() {
        return height - MARGIN - 4;
    }

    private int panelMaxScroll() {
        return Math.max(0, templateDefs.size() * ROW_H - (panelBottom() - listTop()));
    }

    /** The ready talent under the mouse, or -1. */
    private int templateAt(double mouseX, double mouseY) {
        if (!editing() || mouseX < rightLeft() || mouseX >= rightLeft() + rightWidth() || mouseY < listTop() || mouseY >= panelBottom()) {
            return -1;
        }
        int i = (int) ((mouseY - listTop() + panelScroll) / ROW_H);
        return i >= 0 && i < templateDefs.size() ? i : -1;
    }

    /** A straight line between two nodes, from edge to edge (any angle, so diagonal links work too). */
    private void line(GuiGraphics g, TalentDef from, TalentDef to, int color) {
        float x1 = nodeX(from) + NODE / 2F, y1 = nodeY(from) + NODE / 2F;
        float x2 = nodeX(to) + NODE / 2F, y2 = nodeY(to) + NODE / 2F;
        segment(g, x1, y1, x2, y2, NODE / 2F, NODE / 2F, color);
    }

    /** A 2 px line from (x1, y1) to (x2, y2), cut off by the squares of the given half sizes around its ends. */
    private static void segment(GuiGraphics g, float x1, float y1, float x2, float y2, float startHalf, float endHalf, int color) {
        float dx = x2 - x1, dy = y2 - y1, len = (float) Math.sqrt(dx * dx + dy * dy);
        if (len < 1) return;
        float ux = dx / len, uy = dy / len, axis = Math.max(Math.abs(ux), Math.abs(uy));
        float start = startHalf / axis, end = endHalf / axis;
        if (len <= start + end) return;
        g.pose().pushPose();
        g.pose().translate(x1 + ux * start, y1 + uy * start, 0);
        g.pose().mulPose(Axis.ZP.rotation((float) Math.atan2(dy, dx)));
        g.fill(0, -1, Math.round(len - start - end), 1, color);
        g.pose().popPose();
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
        smallText(g, rank + "/" + def.ranks, x + NODE - 2, y + NODE - 5, true, rank >= def.ranks ? 0xFFE0B040 : 0xFFFFFFFF);
        // a bonus that needs a mod the server does not have
        if (!def.blocked.isEmpty()) smallText(g, "!", x + 3, y + 2, false, 0xFFFF5555);
    }

    private void editNode(GuiGraphics g, TalentDef def, int x, int y, boolean over) {
        boolean sel = def.id.equals(selected);
        g.fill(x, y, x + NODE, y + NODE, 0xF0101018);
        g.renderOutline(x, y, NODE, NODE, def.works() ? GOLD : 0xFFA05050);
        if (sel) g.renderOutline(x - 1, y - 1, NODE + 2, NODE + 2, SELECTED);
        else if (over) g.renderOutline(x - 1, y - 1, NODE + 2, NODE + 2, 0xFFFFFFFF);
        g.renderItem(icon(def), x + 5, y + 4);
        smallText(g, String.valueOf(def.ranks), x + NODE - 2, y + NODE - 5, true, 0xFFFFFFFF);
        // how many linked talents it needs (0 = a starting talent)
        smallText(g, String.valueOf(neededInWork(def)), x + 3, y + 2, false, 0xFF80D0FF);
    }

    /** Half-size text; right: x is the right end. */
    private void smallText(GuiGraphics g, String text, int x, int y, boolean right, int color) {
        g.pose().pushPose();
        g.pose().translate(0, 0, 200);
        g.pose().scale(0.5F, 0.5F, 1);
        g.drawString(font, text, right ? x * 2 - font.width(text) : x * 2, y * 2, color);
        g.pose().popPose();
    }

    static ItemStack icon(TalentDef def) {
        ResourceLocation id = ResourceLocation.tryParse(def.icon);
        return id == null ? new ItemStack(Items.BOOK)
                : BuiltInRegistries.ITEM.getOptional(id).map(ItemStack::new).orElseGet(() -> new ItemStack(Items.BOOK));
    }

    static String amount(TalentDef def, int rank) {
        double v = def.value * rank;
        if (def.percent()) {
            double pct = v * 100;
            return Math.abs(pct - Math.rint(pct)) < 0.05 ? Math.round(pct) + "%" : String.format(Locale.ROOT, "%.1f%%", pct);
        }
        return Math.abs(v - Math.rint(v)) < 0.005 ? String.valueOf(Math.round(v)) : String.format(Locale.ROOT, "%.1f", v);
    }

    private static void addDesc(List<Component> lines, TalentDef def, int rank) {
        Component desc = def.descText(amount(def, Math.max(rank, 1)));
        if (!desc.getString().isEmpty()) lines.add(desc.copy().withStyle(ChatFormatting.GRAY));
    }

    private List<Component> tooltip(TalentDef def, TalentState s) {
        List<Component> lines = new ArrayList<>();
        int rank = s.rank(def.id);
        lines.add(def.nameText().copy().withStyle(ChatFormatting.GOLD));
        addDesc(lines, def, rank);
        if (!def.works()) lines.add(Component.translatable("nekororpg.talents.not_working").withStyle(ChatFormatting.DARK_RED));
        Component blocked = def.blockedText();
        if (blocked != null) lines.add(blocked.copy().withStyle(ChatFormatting.RED));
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
            int links = talents == null ? 0 : talents.linksNeeded(def);
            if (rank == 0 && links > 0) {
                lines.add(Component.translatable("nekororpg.talents.links", links, talents.linksTaken(s, def))
                        .withStyle(talents.linksMet(s, def) ? ChatFormatting.GREEN : ChatFormatting.RED));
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

    private List<Component> editTooltip(TalentDef def) {
        List<Component> lines = new ArrayList<>();
        lines.add(def.nameText().copy().withStyle(ChatFormatting.GOLD));
        lines.add(Component.literal(def.id).withStyle(ChatFormatting.DARK_GRAY));
        addDesc(lines, def, 1);
        lines.add(def.works() ? effectLine(def) : Component.translatable("nekororpg.talents.not_working").withStyle(ChatFormatting.DARK_RED));
        lines.add(Component.translatable("nekororpg.editor.ranks_line", def.ranks, costs(def), levels(def)).withStyle(ChatFormatting.LIGHT_PURPLE));
        int need = neededInWork(def);
        lines.add((need == 0 ? Component.translatable("nekororpg.editor.start_talent") : Component.translatable("nekororpg.talents.links_plain", need))
                .withStyle(ChatFormatting.AQUA));
        if (!def.note.isEmpty()) lines.add(Component.translatable("nekororpg.editor.note_line", def.note).withStyle(ChatFormatting.AQUA));
        String hint = switch (mode) {
            case NONE -> "edit";
            case DELETE -> "delete";
            case MOVE -> "move";
            case LINK -> selected == null ? "link_start" : selected.equals(def.id) ? "link_cancel" : "link";
        };
        lines.add(Component.translatable("nekororpg.editor.hint." + hint).withStyle(ChatFormatting.DARK_GRAY));
        return lines;
    }

    /** "Break speed: 10% per rank"; effects without a value only by name. */
    private static Component effectLine(TalentDef def) {
        Component name = TalentEditScreen.effectName(def.effect);
        boolean noValue = def.effect.equals("auto_smelt") || def.effect.equals("replant");
        return (noValue ? name.copy() : Component.translatable("nekororpg.editor.effect_line", name, amount(def, 1))).withStyle(ChatFormatting.WHITE);
    }

    private static String costs(TalentDef def) {
        List<String> out = new ArrayList<>();
        for (int r = 1; r <= def.ranks; r++) out.add(String.valueOf(def.cost(r)));
        return String.join(", ", out);
    }

    private static String levels(TalentDef def) {
        List<String> out = new ArrayList<>();
        for (int r = 1; r <= def.ranks; r++) out.add(String.valueOf(def.level(r)));
        return String.join(", ", out);
    }

    /** Links needed in the working copy: as set, else as many as the talent's own links to talents that exist. */
    private int neededInWork(TalentDef def) {
        if (def.linksNeeded >= 0) return def.linksNeeded;
        int n = 0;
        for (TalentDef.Requirement req : def.requires) if (!req.id().equals(def.id) && byWorkId(req.id()) != null) n++;
        return n;
    }

    // ----- editing

    private void toggleEditing() {
        if (!editing()) {
            Talents talents = ClientRpg.talents();
            if (talents == null) return;
            work = new ArrayList<>();
            for (TalentDef def : talents.of(skill)) work.add(def.raw.deepCopy());
            JsonObject own = talents.resetOverride(skill);
            workReset = own == null ? new JsonObject() : own.deepCopy();
            undo.clear();
            last = snapshot();
            mode = Mode.NONE;
            selected = null;
            scroll = 0;
            panelScroll = 0;
            buildTemplates();
            refresh();
            rebuildWidgets();
            return;
        }
        if (!changed() || savedFrom != null) {
            stopEditing();
            return;
        }
        minecraft.setScreen(new FlatConfirmScreen(yes -> {
            if (yes) stopEditing();
            minecraft.setScreen(this);
        }, Component.translatable("nekororpg.editor.discard"), Component.translatable("nekororpg.editor.discard.text")));
    }

    /** Back to the tree as it was saved, still editing. */
    private void confirmUndo() {
        minecraft.setScreen(new FlatConfirmScreen(yes -> {
            if (yes) {
                work = null;
                toggleEditing();
            }
            minecraft.setScreen(this);
        }, Component.translatable("nekororpg.editor.discard"), Component.translatable("nekororpg.editor.discard.text")));
    }

    private void stopEditing() {
        work = null;
        workDefs = List.of();
        undo.clear();
        last = null;
        savedFrom = null;
        dragging = null;
        draggingTemplate = -1;
        mode = Mode.NONE;
        scroll = 0;
        rebuildWidgets();
    }

    private void setMode(Mode m) {
        mode = mode == m ? Mode.NONE : m;
        selected = null;
        rebuildWidgets();
    }

    private Snapshot snapshot() {
        List<JsonObject> copy = new ArrayList<>();
        for (JsonObject o : work) copy.add(o.deepCopy());
        return new Snapshot(copy, workReset.deepCopy());
    }

    private void undoOne() {
        if (undo.isEmpty() || savedFrom != null) return;
        Snapshot before = undo.pop();
        work = new ArrayList<>();
        for (JsonObject o : before.talents()) work.add(o.deepCopy());
        workReset = before.reset().deepCopy();
        last = snapshot();
        selected = null;
        refresh();
        rebuildWidgets();
    }

    /** The defaults of this skill as one-rank talents, with their texts copied in (the new talents get new ids). */
    private void buildTemplates() {
        List<JsonObject> out = new ArrayList<>();
        for (String text : EXTRA_TEMPLATES.getOrDefault(skill, List.of())) out.add(JsonFile.parseText(text));
        for (TalentDef def : Talents.defaults(skill)) {
            JsonObject o = def.raw.deepCopy();
            String key = def.translationKey();
            if (!o.has("name") && I18n.exists(key)) o.addProperty("name", rawText(key));
            if (!o.has("desc") && I18n.exists(key + ".desc")) o.addProperty("desc", rawText(key + ".desc"));
            for (String k : new String[] {"id", "x", "y", "requires", "links_needed"}) o.remove(k);
            out.add(o);
        }
        List<TalentDef> shown = new ArrayList<>();
        List<JsonObject> kept = new ArrayList<>();
        java.util.Set<String> seen = new java.util.HashSet<>();
        for (JsonObject o : out) {
            o.addProperty("ranks", 1);
            o.addProperty("cost", 1);
            o.addProperty("level", 0);
            // the default trees repeat the same talent down a path: one of each is enough here
            if (!seen.add(o.toString())) continue;
            JsonObject withId = o.deepCopy();
            withId.addProperty("id", "template");
            TalentDef def = TalentDef.edited(skill, withId);
            if (def == null) continue;
            kept.add(o);
            shown.add(def);
        }
        templates = kept;
        templateDefs = shown;
    }

    private static String rawText(String key) {
        return net.minecraft.locale.Language.getInstance().getOrDefault(key);
    }

    /** After a change of the working copy. */
    void refresh() {
        List<TalentDef> out = new ArrayList<>();
        for (JsonObject o : work) {
            TalentDef def = TalentDef.edited(skill, o);
            if (def != null) out.add(def);
        }
        workDefs = out;
        // the edit screen changes the copy while it is open; this screen builds its buttons again when shown
        if (minecraft != null && minecraft.screen == this) rebuildWidgets();
    }

    /** After every change: the state before it goes to Undo. */
    void markChanged() {
        if (last != null) undo.push(last);
        last = snapshot();
        refresh();
    }

    JsonObject workEntry(String id) {
        if (work == null) return null;
        for (JsonObject o : work) if (id.equals(o.has("id") ? o.get("id").getAsString() : "")) return o;
        return null;
    }

    /** A new talent from the edit screen's Apply. */
    void add(JsonObject o) {
        work.add(o);
        selected = o.get("id").getAsString();
    }

    /** The reset cost screen's Apply ({} = the default). */
    void setReset(JsonObject reset) {
        workReset = reset;
        markChanged();
    }

    TalentDef workDef(String id) {
        return byWorkId(id);
    }

    List<TalentDef> workDefsView() {
        return workDefs;
    }

    private TalentDef byWorkId(String id) {
        for (TalentDef def : workDefs) if (def.id.equals(id)) return def;
        return null;
    }

    /** Ids no talent of this tree or of another skill uses. */
    boolean idFree(String id, JsonObject except) {
        for (JsonObject o : work) if (o != except && o.has("id") && o.get("id").getAsString().equals(id)) return false;
        Talents talents = ClientRpg.talents();
        if (talents != null) {
            for (TalentDef def : talents.all()) if (def.skill != skill && def.id.equals(id)) return false;
        }
        return true;
    }

    private String newId() {
        int n = 1;
        String base = skill.id + "_talent_";
        while (!idFree(base + n, null)) n++;
        return base + n;
    }

    void delete(String id) {
        JsonObject o = workEntry(id);
        if (o == null) return;
        work.remove(o);
        for (JsonObject other : work) {
            JsonArray req = requires(other);
            if (req == null) continue;
            JsonArray out = new JsonArray();
            for (JsonElement e : req) if (!refersTo(e.getAsString(), id)) out.add(e);
            if (out.isEmpty()) other.remove("requires");
            else other.add("requires", out);
        }
        if (id.equals(selected)) selected = null;
        markChanged();
    }

    private static JsonArray requires(JsonObject o) {
        JsonElement e = o.get("requires");
        if (e == null) return null;
        if (e.isJsonArray()) return e.getAsJsonArray();
        JsonArray a = new JsonArray();
        a.add(e.getAsString());
        return a;
    }

    private static boolean refersTo(String requirement, String id) {
        return requirement.equals(id) || requirement.startsWith(id + ":");
    }

    /** Links two talents ("to" needs "from"), or takes the link away when they are linked either way. */
    private void toggleLink(String from, String to) {
        JsonObject a = workEntry(from), b = workEntry(to);
        if (a == null || b == null || from.equals(to)) return;
        boolean removed = unlink(b, from) | unlink(a, to);
        if (!removed) {
            JsonArray req = requires(b);
            JsonArray out = req == null ? new JsonArray() : req;
            out.add(from);
            b.add("requires", out);
        }
        markChanged();
    }

    /** Removes "id" from the talent's links; whether it was there. */
    private static boolean unlink(JsonObject o, String id) {
        JsonArray req = requires(o);
        if (req == null) return false;
        JsonArray out = new JsonArray();
        boolean removed = false;
        for (JsonElement e : req) {
            if (refersTo(e.getAsString(), id)) removed = true;
            else out.add(e);
        }
        if (out.isEmpty()) o.remove("requires");
        else o.add("requires", out);
        return removed;
    }

    private void addTalent(int col, int row) {
        JsonObject o = new JsonObject();
        o.addProperty("id", newId());
        o.addProperty("x", col);
        o.addProperty("y", row);
        o.addProperty("ranks", 1);
        o.addProperty("cost", 1);
        o.addProperty("level", 0);
        o.addProperty("name", Component.translatable("nekororpg.editor.new_name").getString());
        minecraft.setScreen(new TalentEditScreen(this, skill, o, true));
    }

    private void addFromTemplate(int index, int col, int row) {
        JsonObject o = new JsonObject();
        o.addProperty("id", newId());
        o.addProperty("x", col);
        o.addProperty("y", row);
        templates.get(index).entrySet().forEach(e -> o.add(e.getKey(), e.getValue().deepCopy()));
        work.add(o);
        selected = o.get("id").getAsString();
        markChanged();
    }

    private void move(TalentDef def, int col, int row) {
        JsonObject o = workEntry(def.id);
        if (o == null || (def.x == col && def.y == row)) return;
        TalentDef other = inCell(col, row);
        if (other != null) {
            // the talent in the way takes the moved one's place
            JsonObject p = workEntry(other.id);
            if (p != null) {
                p.addProperty("x", def.x);
                p.addProperty("y", def.y);
            }
        }
        o.addProperty("x", col);
        o.addProperty("y", row);
        markChanged();
    }

    private void openEdit(TalentDef def) {
        selected = def.id;
        JsonObject o = workEntry(def.id);
        if (o != null) minecraft.setScreen(new TalentEditScreen(this, skill, o, false));
    }

    private void save() {
        for (JsonObject o : work) {
            String id = o.has("id") ? o.get("id").getAsString() : "";
            if (id.isEmpty() || !idFree(id, o)) return;   // the edit screen shows the problem
        }
        JsonArray list = new JsonArray();
        work.forEach(list::add);
        JsonObject sent = new JsonObject();
        sent.add("talents", list);
        sent.add("reset", workReset);
        savedFrom = ClientRpg.talents();
        ClientRpg.send("edit", skill.id + "\n" + sent);
        rebuildWidgets();
    }

    @Override
    public void onClose() {
        if (editing() && changed() && savedFrom == null) {
            minecraft.setScreen(new FlatConfirmScreen(yes -> {
                if (yes) {
                    stopEditing();
                    minecraft.setScreen(parent);
                } else {
                    minecraft.setScreen(this);
                }
            }, Component.translatable("nekororpg.editor.discard"), Component.translatable("nekororpg.editor.discard.text")));
            return;
        }
        super.onClose();
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (super.mouseClicked(mouseX, mouseY, button)) return true;
        TalentDef def = at(mouseX, mouseY);
        if (editing()) {
            if (savedFrom != null) return false;
            int template = templateAt(mouseX, mouseY);
            if (template >= 0) {
                if (button != 0) return false;
                draggingTemplate = template;
                playClick();
                return true;
            }
            if (button == 1 && def != null) {
                openEdit(def);
                playClick();
                return true;
            }
            if (button != 0) return false;
            switch (mode) {
                case NONE -> {
                    int[] cell = cellAt(mouseX, mouseY);
                    if (def != null) openEdit(def);
                    else if (cell != null && inCell(cell[0], cell[1]) == null) addTalent(cell[0], cell[1]);
                    else return false;
                }
                case DELETE -> {
                    if (def == null) return false;
                    delete(def.id);
                }
                case LINK -> {
                    if (def == null) {
                        selected = null;
                        return false;
                    }
                    if (selected == null || selected.equals(def.id) || byWorkId(selected) == null) {
                        selected = def.id.equals(selected) ? null : def.id;
                    } else {
                        // chained: the second talent is selected next, so a path is linked click by click
                        toggleLink(selected, def.id);
                        selected = def.id;
                    }
                }
                case MOVE -> {
                    if (def == null) return false;
                    selected = def.id;
                    dragging = def;
                    dragMoved = false;
                    dragX = mouseX;
                    dragY = mouseY;
                }
            }
            playClick();
            return true;
        }
        if (def != null) {
            if (button == 0 && whyNot(def) == null) {
                ClientRpg.send("learn", def.id);
                playClick();
                return true;
            }
            if (button == 1 && state().rank(def.id) > 0) {
                ClientRpg.send("toggle", def.id);
                playClick();
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dx, double dy) {
        if (button == 0 && draggingTemplate >= 0) return true;
        if (dragging != null && button == 0) {
            if (Math.abs(mouseX - dragX) > 3 || Math.abs(mouseY - dragY) > 3) dragMoved = true;
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dx, dy);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (button == 0 && draggingTemplate >= 0) {
            int index = draggingTemplate;
            draggingTemplate = -1;
            int[] cell = editing() ? cellAt(mouseX, mouseY) : null;
            if (cell != null && inCell(cell[0], cell[1]) == null && index < templates.size()) addFromTemplate(index, cell[0], cell[1]);
            return true;
        }
        if (dragging != null && button == 0) {
            TalentDef moved = dragging;
            boolean wasMoved = dragMoved;
            dragging = null;
            dragMoved = false;
            if (wasMoved) {
                int[] cell = cellAt(mouseX, mouseY);
                if (cell != null) move(moved, cell[0], cell[1]);
            }
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (editing() && mouseX >= rightLeft() && mouseX < rightLeft() + rightWidth() && mouseY >= listTop() && mouseY < panelBottom()) {
            panelScroll = Mth.clamp(panelScroll - (int) (scrollY * 12), 0, panelMaxScroll());
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (editing() && savedFrom == null) {
            if (keyCode == GLFW.GLFW_KEY_Z && hasControlDown()) {
                undoOne();
                return true;
            }
            for (Mode m : Mode.values()) {
                if (m != Mode.NONE && keyCode == m.key && modifiers == 0) {
                    setMode(m);
                    return true;
                }
            }
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    /** Ids of this tree's talents in the working copy (for the edit screen's "requires" check). */
    Set<String> workIds() {
        Set<String> out = new HashSet<>();
        for (TalentDef def : workDefs) out.add(def.id);
        return out;
    }
}
