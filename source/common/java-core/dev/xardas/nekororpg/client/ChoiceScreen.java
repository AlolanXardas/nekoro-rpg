package dev.xardas.nekororpg.client;

import dev.xardas.nekorolibrary.client.FlatButton;
import dev.xardas.nekorolibrary.client.NekoroMenu;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Consumer;

import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/**
 * A list to pick from, for the tree editor: one choice (a click picks it and goes back) or several (click to tick,
 * then ✔ at the top). Long lists get a search box. ←, X and Escape go back without a change.
 */
final class ChoiceScreen extends NekoroMenu {
    /** One row: the value written to the file, what the player sees, an icon, and an optional gray note. */
    record Choice(String value, Component label, ItemStack icon, Component note, List<Component> tooltip) {
        Choice(String value, Component label, ItemStack icon) {
            this(value, label, icon, Component.empty(), List.of());
        }
    }

    private static final int ROW = 20, SEARCH_H = 22;

    private final Screen back;
    private final List<Choice> all;
    private final boolean many;
    private final Set<String> picked;
    private final Consumer<Set<String>> done;
    private List<Choice> shown;
    private EditBox search;
    private String query = "";

    /** many: several may be ticked; picked: the values chosen now; done gets the new choice (one value when !many). */
    ChoiceScreen(Screen back, Component title, List<Choice> choices, boolean many, Set<String> picked, Consumer<Set<String>> done) {
        super(title, "skills", back);
        this.back = back;
        this.all = choices;
        this.many = many;
        this.picked = new LinkedHashSet<>(picked);
        this.done = done;
        this.shown = choices;
    }

    private boolean searchable() {
        return all.size() > 12;
    }

    @Override
    protected Component header() {
        return getTitle();
    }

    private int listTop() {
        return contentTop() + (searchable() ? SEARCH_H : 0);
    }

    private int listBottom() {
        return contentBottom();
    }

    @Override
    protected int contentHeight() {
        return (searchable() ? SEARCH_H : 0) + shown.size() * ROW;
    }

    @Override
    protected void initMenu() {
        if (searchable()) {
            search = addRenderableWidget(new EditBox(font, contentLeft(), contentTop(), contentWidth(), 16,
                    Component.translatable("nekororpg.picker.search")));
            search.setHint(Component.translatable("nekororpg.picker.search").withStyle(ChatFormatting.DARK_GRAY));
            search.setValue(query);
            search.setResponder(text -> {
                query = text;
                filter();
            });
            setInitialFocus(search);
        }
        if (many) {
            addTopButton(FlatButton.symbol(0, 0, BUTTON, "✔", Component.translatable("nekororpg.editor.apply"), b -> {
                done.accept(picked);
                minecraft.setScreen(back);
            }));
        }
        addTopButton(FlatButton.symbol(0, 0, BUTTON, "←", Component.translatable("nekororpg.editor.cancel"), b -> minecraft.setScreen(back)));
        filter();
    }

    private void filter() {
        String q = query.trim().toLowerCase(Locale.ROOT);
        if (q.isEmpty()) {
            shown = all;
        } else {
            List<Choice> out = new ArrayList<>();
            for (Choice c : all) {
                if (c.label().getString().toLowerCase(Locale.ROOT).contains(q) || c.value().toLowerCase(Locale.ROOT).contains(q)) out.add(c);
            }
            shown = out;
        }
        scroll = 0;
    }

    private int rowY(int i) {
        return listTop() + i * ROW - scroll;
    }

    private int rowAt(double mouseX, double mouseY) {
        if (mouseX < contentLeft() || mouseX >= contentRight() || mouseY < listTop() || mouseY >= listBottom()) return -1;
        int i = (int) Math.floor((mouseY - listTop() + scroll) / ROW);
        return i >= 0 && i < shown.size() ? i : -1;
    }

    @Override
    protected void renderContent(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        g.enableScissor(contentLeft() - 2, listTop(), contentRight() + 2, listBottom());
        int hover = rowAt(mouseX, mouseY);
        int first = Math.max(0, scroll / ROW), last = Math.min(shown.size(), first + (listBottom() - listTop()) / ROW + 2);
        for (int i = first; i < last; i++) {
            Choice c = shown.get(i);
            int y = rowY(i), x = contentLeft();
            boolean on = picked.contains(c.value());
            if (i == hover) g.fill(x, y, contentRight(), y + ROW - 2, 0x40FFFFFF);
            else if (on && !many) g.fill(x, y, contentRight(), y + ROW - 2, 0x3060C060);
            if (many) {
                g.renderOutline(x + 2, y + 4, 10, 10, 0xFFA0A0A0);
                if (on) g.fill(x + 4, y + 6, x + 10, y + 12, 0xFF5FCF5F);
                x += 16;
            }
            if (!c.icon().isEmpty()) g.renderItem(c.icon(), x + 1, y + 1);
            int tx = x + 22;
            g.drawString(font, c.label(), tx, y + 5, 0xFFFFFF);
            if (!c.note().getString().isEmpty()) {
                g.drawString(font, c.note(), tx + font.width(c.label()) + 8, y + 5, 0x909090);
            }
        }
        g.disableScissor();
        if (shown.isEmpty()) {
            g.drawCenteredString(font, Component.translatable("nekororpg.picker.nothing"), contentLeft() + contentWidth() / 2, listTop() + 6, 0xAAAAAA);
        }
        if (hover >= 0 && !shown.get(hover).tooltip().isEmpty()) tooltip(shown.get(hover).tooltip());
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (super.mouseClicked(mouseX, mouseY, button)) return true;
        int i = rowAt(mouseX, mouseY);
        if (i < 0 || button != 0) return false;
        String value = shown.get(i).value();
        playClick();
        if (many) {
            if (!picked.remove(value)) picked.add(value);
            return true;
        }
        done.accept(Set.of(value));
        minecraft.setScreen(back);
        return true;
    }

    @Override
    public void onClose() {
        minecraft.setScreen(back);
    }
}
