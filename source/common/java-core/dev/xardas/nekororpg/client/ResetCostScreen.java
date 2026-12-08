package dev.xardas.nekororpg.client;

import dev.xardas.nekorolibrary.client.FlatButton;
import dev.xardas.nekorolibrary.client.NekoroMenu;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import com.google.gson.JsonObject;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import dev.xardas.nekororpg.Skill;
import dev.xardas.nekororpg.talent.Talents;

/**
 * What taking back one skill's talents costs (user, 2026-12-07): an item, how many of it, every how many skill levels
 * one more step is due, and up to which level it is free. A draft like the talent edit screen; Apply puts it into the
 * tree editor's working copy, which Save sends to the server.
 */
final class ResetCostScreen extends NekoroMenu {
    private static final int LABEL_W = 110, ROW = 22, BOX_H = 16;
    private static final String[] NUMBERS = {"count", "every_levels", "free_up_to_level"};

    private final TalentScreen tree;
    private final Skill skill;
    private final JsonObject draft;
    private final List<int[]> labelPlaces = new ArrayList<>();
    private final List<Component> labelTexts = new ArrayList<>();

    /** own: the skill's own values in the working copy ({} = the default). */
    ResetCostScreen(TalentScreen tree, Skill skill, JsonObject own) {
        super(Component.translatable("nekororpg.editor.reset_cost"), "skills", tree);
        this.tree = tree;
        this.skill = skill;
        Talents.ResetCost cost = base().resetCost(own);
        draft = new JsonObject();
        draft.addProperty("item", cost.item());
        draft.addProperty("count", cost.count());
        draft.addProperty("every_levels", cost.everyLevels());
        draft.addProperty("free_up_to_level", cost.freeUpTo());
    }

    private static Talents base() {
        Talents t = ClientRpg.talents();
        return t != null ? t : Talents.fromServer("{}");
    }

    @Override
    protected Component header() {
        return Component.translatable("nekororpg.editor.reset.title", Component.translatable(skill.translationKey()));
    }

    @Override
    protected void initMenu() {
        addTopButton(FlatButton.symbol(0, 0, BUTTON, "✔", Component.translatable("nekororpg.editor.apply"), b -> apply()));
        addTopButton(FlatButton.symbol(0, 0, BUTTON, "←", Component.translatable("nekororpg.editor.cancel"), b -> onClose()));
        labelPlaces.clear();
        labelTexts.clear();
        int x = contentLeft() + LABEL_W, w = Math.min(160, contentWidth() - LABEL_W);
        label("item", 0);
        ItemStack icon = new ItemStack(item());
        FlatButton pick = addRenderableWidget(new FlatButton(x, rowY(0), w, BOX_H, Component.literal("   ").append(icon.getHoverName()),
                b -> pickItem()) {
            @Override
            protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
                super.renderWidget(g, mouseX, mouseY, partialTick);
                g.pose().pushPose();
                g.pose().translate(getX() + 3, getY(), 0);
                g.pose().scale(0.875F, 0.875F, 1);
                g.renderItem(icon, 0, 1);
                g.pose().popPose();
            }
        });
        pick.setTooltip(Tooltip.create(Component.translatable("nekororpg.editor.reset.item.tip")));
        for (int i = 0; i < NUMBERS.length; i++) {
            String key = NUMBERS[i];
            label(key, i + 1);
            EditBox box = new EditBox(font, x, rowY(i + 1), 40, BOX_H, Component.translatable("nekororpg.editor.reset." + key));
            box.setMaxLength(4);
            box.setValue(String.valueOf(draft.get(key).getAsInt()));
            box.setFilter(text -> text.matches("[0-9]*"));
            box.setTooltip(Tooltip.create(Component.translatable("nekororpg.editor.reset." + key + ".tip")));
            box.setResponder(text -> draft.addProperty(key, text.isEmpty() ? 0 : Integer.parseInt(text)));
            addRenderableWidget(box);
        }
    }

    private void label(String key, int row) {
        labelTexts.add(Component.translatable("nekororpg.editor.reset." + key));
        labelPlaces.add(new int[] {contentLeft(), rowY(row) + 4});
    }

    private int rowY(int row) {
        return contentTop() + row * ROW;
    }

    private Item item() {
        ResourceLocation id = ResourceLocation.tryParse(draft.get("item").getAsString());
        return id == null ? Items.AIR : BuiltInRegistries.ITEM.getOptional(id).orElse(Items.AIR);
    }

    private void pickItem() {
        List<ChoiceScreen.Choice> list = new ArrayList<>();
        for (Item item : BuiltInRegistries.ITEM) {
            if (item == Items.AIR) continue;
            ItemStack stack = new ItemStack(item);
            list.add(new ChoiceScreen.Choice(BuiltInRegistries.ITEM.getKey(item).toString(), stack.getHoverName(), stack));
        }
        minecraft.setScreen(new ChoiceScreen(this, Component.translatable("nekororpg.editor.reset.item"), list, false,
                Set.of(draft.get("item").getAsString()), chosen -> draft.addProperty("item", chosen.iterator().next())));
    }

    private void apply() {
        // the same as the file's default -> no own entry, so the default can still be changed for every skill at once
        Talents.ResetCost cost = base().resetCost(draft), fallback = base().resetCost((JsonObject) null);
        tree.setReset(cost.equals(fallback) ? new JsonObject() : draft.deepCopy());
        minecraft.setScreen(tree);
    }

    @Override
    public void onClose() {
        minecraft.setScreen(tree);
    }

    @Override
    protected void renderContent(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        for (int i = 0; i < labelTexts.size(); i++) g.drawString(font, labelTexts.get(i), labelPlaces.get(i)[0], labelPlaces.get(i)[1], 0xC0C0C0);
        // examples, so the numbers are easy to check
        Talents.ResetCost cost = base().resetCost(draft);
        Component name = new ItemStack(item()).getHoverName();
        int y = rowY(NUMBERS.length + 1) + 4;
        for (int level : new int[] {5, 10, 25, 50, 100}) {
            int amount = cost.amount(level);
            Component what = amount <= 0 ? Component.translatable("nekororpg.talents.reset_free")
                    : Component.translatable("nekororpg.talents.reset_cost", amount, name);
            g.drawString(font, Component.translatable("nekororpg.editor.reset.example", level, what), contentLeft(), y, 0x909090);
            y += 11;
        }
    }
}
