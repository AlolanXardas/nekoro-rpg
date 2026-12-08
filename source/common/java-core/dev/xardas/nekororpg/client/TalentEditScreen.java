package dev.xardas.nekororpg.client;

import dev.xardas.nekorolibrary.client.FlatButton;
import dev.xardas.nekorolibrary.client.FlatConfirmScreen;
import dev.xardas.nekorolibrary.client.NekoroMenu;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;

import dev.xardas.nekororpg.Skill;
import dev.xardas.nekororpg.talent.TalentDef;

/**
 * The tree editor's fields of one talent. Changes go into a draft; Apply puts them into the tree's working copy,
 * Cancel (or Escape) throws them away. Only texts and numbers are typed; everything else is picked from a list.
 */
final class TalentEditScreen extends NekoroMenu {
    /** Effects the code knows, with an icon each; "" = none yet. */
    static final Map<String, net.minecraft.world.item.Item> EFFECTS = new java.util.LinkedHashMap<>();
    static {
        EFFECTS.put("", Items.PAPER);
        EFFECTS.put("break_speed", Items.GOLDEN_PICKAXE);
        EFFECTS.put("double_drops", Items.DIAMOND);
        EFFECTS.put("vein_miner", Items.RAW_IRON);
        EFFECTS.put("area_miner", Items.IRON_PICKAXE);
        EFFECTS.put("double_jump", Items.FEATHER);
        EFFECTS.put("auto_smelt", Items.FURNACE);
        EFFECTS.put("replant", Items.WHEAT_SEEDS);
        EFFECTS.put("durability", Items.ANVIL);
        EFFECTS.put("xp_boost", Items.EXPERIENCE_BOTTLE);
        EFFECTS.put("double_catch", Items.COD);
        EFFECTS.put("lifesteal", Items.GHAST_TEAR);
        EFFECTS.put("projectile_damage", Items.ARROW);
        EFFECTS.put("damage_reduction", Items.SHIELD);
        EFFECTS.put("twins", Items.EGG);
        EFFECTS.put("extra_output", Items.CRAFTING_TABLE);
        EFFECTS.put("refund_levels", Items.LAPIS_LAZULI);
        EFFECTS.put("pokemon_exp", Items.NAME_TAG);
        EFFECTS.put("attribute", Items.GOLDEN_APPLE);
        EFFECTS.put("block_xp", Items.EXPERIENCE_BOTTLE);
        EFFECTS.put("xp_gain", Items.EXPERIENCE_BOTTLE);
        EFFECTS.put("potion", Items.POTION);
        EFFECTS.put("effect_immunity", Items.MILK_BUCKET);
        EFFECTS.put("less_hunger", Items.COOKED_BEEF);
        EFFECTS.put("held_damage", Items.IRON_SWORD);
        EFFECTS.put("slayer", Items.SKELETON_SKULL);
        EFFECTS.put("execute", Items.NETHERITE_SWORD);
        EFFECTS.put("long_shot", Items.SPECTRAL_ARROW);
        EFFECTS.put("arrow_save", Items.ARROW);
        EFFECTS.put("thorns", Items.CACTUS);
        EFFECTS.put("resist", Items.SHIELD);
        EFFECTS.put("fish_speed", Items.FISHING_ROD);
        EFFECTS.put("growth_aura", Items.BONE_MEAL);
        EFFECTS.put("self_repair", Items.ANVIL);
        EFFECTS.put("extra_loot", Items.ROTTEN_FLESH);
        EFFECTS.put("breed_cooldown", Items.WHEAT);
        EFFECTS.put("fast_growth", Items.EGG);
        EFFECTS.put("well_fed", Items.BREAD);
        EFFECTS.put("anvil_discount", Items.ANVIL);
        EFFECTS.put("shiny_chance", Items.NETHER_STAR);
        EFFECTS.put("friendship", Items.POPPY);
        EFFECTS.put("capture_chance", Items.ENDER_PEARL);
    }
    private static final Set<String> BLOCK_EFFECTS = Set.of("break_speed", "double_drops", "vein_miner", "area_miner", "auto_smelt", "block_xp", "growth_aura");
    private static final Set<String> ITEM_EFFECTS = Set.of("durability", "extra_output", "held_damage", "self_repair");
    private static final String[] OPERATIONS = {"add_value", "add_multiplied_base", "add_multiplied_total"};
    private static final int LABEL_W = 70, ROW = 22, BOX_H = 16, MAX_RANKS = 10;
    private static final int OK = 0xE0E0E0, BAD = 0xFF5555;

    private final TalentScreen tree;
    private final Skill skill;
    /** The talent in the working copy (not in it yet when isNew). */
    private final JsonObject entry;
    private final boolean isNew;
    private final JsonObject draft;
    private final List<Label> labels = new ArrayList<>();

    private record Label(Component text, int x, int y, int color) { }

    TalentEditScreen(TalentScreen tree, Skill skill, JsonObject entry, boolean isNew) {
        super(Component.translatable("nekororpg.editor.talent"), "skills", tree);
        this.tree = tree;
        this.skill = skill;
        this.entry = entry;
        this.isNew = isNew;
        this.draft = entry.deepCopy();
        // texts from the language file become the draft's own, so they can be changed
        String key = "nekororpg.talent." + id();
        if (!draft.has("name") && I18n.exists(key)) draft.addProperty("name", raw(key));
        if (!draft.has("desc") && I18n.exists(key + ".desc")) draft.addProperty("desc", raw(key + ".desc"));
    }

    /** A language file text as written, with its %s (I18n.get would format it without values). */
    private static String raw(String key) {
        return net.minecraft.locale.Language.getInstance().getOrDefault(key);
    }

    static Component effectName(String effect) {
        return Component.translatable("nekororpg.effect." + (effect.isEmpty() ? "none" : effect));
    }

    private static Component effectDesc(String effect) {
        return Component.translatable("nekororpg.effect." + (effect.isEmpty() ? "none" : effect) + ".desc");
    }

    private String id() {
        return entry.has("id") ? entry.get("id").getAsString() : "";
    }

    private String effect() {
        return string("effect", "");
    }

    private TalentDef preview() {
        return TalentDef.edited(skill, draft);
    }

    @Override
    protected Component header() {
        return Component.translatable("nekororpg.editor.editing", string("name", id()));
    }

    @Override
    protected void initMenu() {
        addTopButton(FlatButton.symbol(0, 0, BUTTON, "✔", Component.translatable("nekororpg.editor.apply"), b -> apply()));
        addTopButton(FlatButton.symbol(0, 0, BUTTON, "←", Component.translatable("nekororpg.editor.cancel"), b -> onClose()));
        if (!isNew) addTopButton(topIcon(new ItemStack(Items.BARRIER), Component.translatable("nekororpg.editor.delete"), b -> confirmDelete()));
        labels.clear();
        int row = 0;

        EditBox name = box(0, row, false, "name", string("name", ""));
        name.setResponder(text -> put("name", text.trim()));
        pickButton(1, row++, "icon", itemName(string("icon", skill.icon)), icon(string("icon", skill.icon)), this::pickIcon);

        EditBox desc = box(0, row++, true, "desc", string("desc", ""));
        desc.setResponder(text -> put("desc", text.trim()));

        pickButton(0, row, "effect", effectName(effect()), new ItemStack(EFFECTS.getOrDefault(effect(), Items.PAPER)), this::pickEffect)
                .setTooltip(Tooltip.create(effectDesc(effect())));
        if (!effect().isEmpty() && !effect().equals("auto_smelt") && !effect().equals("replant")) {
            EditBox value = box(1, row, false, "value", plain("value"));
            value.setWidth(60);
            value.setFilter(s -> s.matches("[0-9]*([.,][0-9]*)?"));
            value.setResponder(text -> {
                try {
                    if (text.isBlank()) draft.remove("value");
                    else draft.addProperty("value", Double.parseDouble(text.replace(',', '.')));
                    value.setTextColor(OK);
                } catch (NumberFormatException e) {
                    value.setTextColor(BAD);
                }
            });
        }
        row++;

        // ranks, then the cost and level of each rank
        int ranks = Math.max(1, Math.min(MAX_RANKS, integer("ranks", 1)));
        int rx = fieldX(0, false);
        labels.add(new Label(Component.translatable("nekororpg.editor.field.ranks"), rx - LABEL_W, rowY(row) + 4, 0xC0C0C0));
        addRenderableWidget(new FlatButton(rx, rowY(row), 16, BOX_H, Component.literal("-"), b -> setRanks(ranks - 1))).active = ranks > 1;
        labels.add(new Label(Component.literal(String.valueOf(ranks)), rx + 22, rowY(row) + 4, 0xFFFFFF));
        addRenderableWidget(new FlatButton(rx + 34, rowY(row), 16, BOX_H, Component.literal("+"), b -> setRanks(ranks + 1))).active = ranks < MAX_RANKS;
        for (int r = 0; r < ranks; r++) {
            labels.add(new Label(Component.literal(String.valueOf(r + 1)), perRankX(r) + 11, rowY(row) + 4, 0x909090));
        }
        row++;
        perRank(row++, "cost", ranks, 1);
        perRank(row++, "level", ranks, 0);

        pickButton(0, row, "requires", needsText(), ItemStack.EMPTY, this::pickNeeds);
        // how many of the links must be learned first; empty = all of the ones listed here
        EditBox needed = box(1, row++, false, "links_needed", draft.has("links_needed") ? plain("links_needed") : "");
        needed.setWidth(28);
        needed.setMaxLength(1);
        needed.setFilter(text -> text.matches("[0-8]?"));
        needed.setHint(Component.literal(String.valueOf(ownLinks())).withStyle(ChatFormatting.DARK_GRAY));
        needed.setResponder(text -> {
            if (text.isEmpty()) draft.remove("links_needed");
            else draft.addProperty("links_needed", Integer.parseInt(text));
        });
        if (BLOCK_EFFECTS.contains(effect())) {
            pickButton(0, row++, "blocks", matchesText("blocks", true), ItemStack.EMPTY, () -> pickMatches("blocks", true)).setWidth(fieldW(true));
        } else if (ITEM_EFFECTS.contains(effect())) {
            pickButton(0, row++, "items", matchesText("items", false), ItemStack.EMPTY, () -> pickMatches("items", false)).setWidth(fieldW(true));
        } else if (effect().equals("attribute")) {
            pickButton(0, row, "attribute", attributeName(string("attribute", "")), ItemStack.EMPTY, this::pickAttribute);
            pickButton(1, row++, "operation", Component.translatable("nekororpg.operation." + string("operation", OPERATIONS[0])),
                    ItemStack.EMPTY, this::pickOperation);
        }
        EditBox note = box(0, row++, true, "note", string("note", ""));
        note.setResponder(text -> put("note", text.trim()));

    }

    // ----- layout

    private int half() {
        return (contentWidth() - 8) / 2;
    }

    private int fieldX(int col, boolean wide) {
        return contentLeft() + (wide ? 0 : col * (half() + 8)) + LABEL_W;
    }

    private int fieldW(boolean wide) {
        return (wide ? contentWidth() : half()) - LABEL_W;
    }

    private int rowY(int row) {
        return contentTop() + row * ROW;
    }

    private int perRankX(int r) {
        return fieldX(0, false) + 60 + r * 32;
    }

    private EditBox box(int col, int row, boolean wide, String name, String value) {
        int x = fieldX(col, wide), y = rowY(row);
        labels.add(new Label(Component.translatable("nekororpg.editor.field." + name), x - LABEL_W, y + 4, 0xC0C0C0));
        EditBox box = new EditBox(font, x, y, fieldW(wide), BOX_H, Component.translatable("nekororpg.editor.field." + name));
        box.setMaxLength(1000);
        box.setValue(value);
        box.moveCursorToStart(false);
        box.setTooltip(Tooltip.create(Component.translatable("nekororpg.editor.field." + name + ".tip")));
        return addRenderableWidget(box);
    }

    /** A button that shows the current choice and opens a list. */
    private FlatButton pickButton(int col, int row, String name, Component text, ItemStack icon, Runnable open) {
        int x = fieldX(col, false), y = rowY(row);
        labels.add(new Label(Component.translatable("nekororpg.editor.field." + name), x - LABEL_W, y + 4, 0xC0C0C0));
        Component shown = icon.isEmpty() ? text : Component.literal("   ").append(text);
        FlatButton b = addRenderableWidget(new FlatButton(x, y, fieldW(false), BOX_H, shown, button -> open.run()) {
            @Override
            protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
                super.renderWidget(g, mouseX, mouseY, partialTick);
                if (!icon.isEmpty()) {
                    g.pose().pushPose();
                    g.pose().translate(getX() + 3, getY(), 0);
                    g.pose().scale(0.875F, 0.875F, 1);
                    g.renderItem(icon, 0, 1);
                    g.pose().popPose();
                }
            }
        });
        if (b.getMessage().getString().isBlank() || icon.isEmpty()) {
            b.setTooltip(Tooltip.create(Component.translatable("nekororpg.editor.field." + name + ".tip")));
        }
        return b;
    }

    /** One number box per rank; all the same -> one number in the file, else a list. */
    private void perRank(int row, String key, int ranks, int fallback) {
        labels.add(new Label(Component.translatable("nekororpg.editor.field." + key), fieldX(0, false) - LABEL_W, rowY(row) + 4, 0xC0C0C0));
        int[] values = values(key, ranks, fallback);
        for (int r = 0; r < ranks; r++) {
            int rank = r;
            EditBox box = new EditBox(font, perRankX(r), rowY(row), 28, BOX_H, Component.translatable("nekororpg.editor.rank_n", r + 1));
            box.setMaxLength(4);
            box.setValue(String.valueOf(values[r]));
            box.setFilter(s -> s.matches("[0-9]*"));
            box.setTooltip(Tooltip.create(Component.translatable("nekororpg.editor.field." + key + ".tip")));
            box.setResponder(text -> {
                int[] now = values(key, ranks, fallback);
                now[rank] = text.isEmpty() ? 0 : Integer.parseInt(text);
                writeValues(key, now);
            });
            addRenderableWidget(box);
        }
    }

    // ----- reading and writing the draft

    private int[] values(String key, int ranks, int fallback) {
        int[] out = new int[ranks];
        JsonElement e = draft.get(key);
        int last = fallback;
        for (int i = 0; i < ranks; i++) {
            if (e != null && e.isJsonArray()) {
                if (i < e.getAsJsonArray().size()) last = e.getAsJsonArray().get(i).getAsInt();
            } else if (e != null && e.isJsonPrimitive()) {
                last = e.getAsInt();
            }
            out[i] = last;
        }
        return out;
    }

    private void writeValues(String key, int[] values) {
        boolean same = true;
        for (int v : values) same &= v == values[0];
        if (same) {
            draft.addProperty(key, values[0]);
        } else {
            JsonArray a = new JsonArray();
            for (int v : values) a.add(v);
            draft.add(key, a);
        }
    }

    private void setRanks(int ranks) {
        int old = Math.max(1, integer("ranks", 1));
        ranks = Math.max(1, Math.min(MAX_RANKS, ranks));
        int[] cost = values("cost", old, 1), level = values("level", old, 0);
        draft.addProperty("ranks", ranks);
        writeValues("cost", java.util.Arrays.copyOf(extend(cost, ranks), ranks));
        writeValues("level", java.util.Arrays.copyOf(extend(level, ranks), ranks));
        rebuildWidgets();
    }

    /** New ranks copy the last one. */
    private static int[] extend(int[] values, int size) {
        int[] out = java.util.Arrays.copyOf(values, Math.max(size, values.length));
        for (int i = values.length; i < out.length; i++) out[i] = values.length == 0 ? 0 : values[values.length - 1];
        return out;
    }

    private void put(String key, String value) {
        if (value.isEmpty()) draft.remove(key);
        else draft.addProperty(key, value);
    }

    private String string(String key, String fallback) {
        return draft.has(key) && draft.get(key).isJsonPrimitive() ? draft.get(key).getAsString() : fallback;
    }

    private int integer(String key, int fallback) {
        try {
            return draft.has(key) ? draft.get(key).getAsInt() : fallback;
        } catch (Exception e) {
            return fallback;
        }
    }

    private List<String> strings(String key) {
        List<String> out = new ArrayList<>();
        JsonElement e = draft.get(key);
        if (e == null) return out;
        if (e.isJsonArray()) e.getAsJsonArray().forEach(x -> out.add(x.getAsString()));
        else out.add(e.getAsString());
        return out;
    }

    private void putList(String key, List<String> values) {
        if (values.isEmpty()) {
            draft.remove(key);
            return;
        }
        JsonArray a = new JsonArray();
        values.forEach(a::add);
        draft.add(key, a);
    }

    private String plain(String key) {
        JsonElement e = draft.get(key);
        if (e == null || !e.isJsonPrimitive()) return "";
        double d = e.getAsDouble();
        return d == Math.rint(d) && Math.abs(d) < 1e9 ? String.valueOf((long) d) : String.format(Locale.ROOT, "%s", d);
    }

    // ----- names shown on the buttons

    private static ItemStack icon(String id) {
        ResourceLocation rl = ResourceLocation.tryParse(id);
        return rl == null ? ItemStack.EMPTY : BuiltInRegistries.ITEM.getOptional(rl).map(ItemStack::new).orElse(ItemStack.EMPTY);
    }

    private static Component itemName(String id) {
        ItemStack stack = icon(id);
        return stack.isEmpty() ? Component.literal(id) : stack.getHoverName();
    }

    private static Component attributeName(String id) {
        if (id.isEmpty()) return Component.translatable("nekororpg.picker.none");
        ResourceLocation rl = ResourceLocation.tryParse(id);
        Attribute a = rl == null ? null : BuiltInRegistries.ATTRIBUTE.get(rl);
        return a == null ? Component.literal(id) : Component.translatable(a.getDescriptionId());
    }

    /** Links listed on this talent that lead to talents of the tree (the default of links_needed). */
    private int ownLinks() {
        int n = 0;
        for (String req : strings("requires")) {
            String id = req.contains(":") ? req.substring(0, req.lastIndexOf(':')) : req;
            if (!id.equals(id()) && tree.workDef(id) != null) n++;
        }
        return n;
    }

    private Component needsText() {
        List<String> parts = new ArrayList<>();
        for (String req : strings("requires")) {
            int colon = req.lastIndexOf(':');
            String id = colon > 0 ? req.substring(0, colon) : req;
            String rank = colon > 0 ? " " + req.substring(colon + 1) : "";
            TalentDef def = tree.workDef(id);
            parts.add((def == null ? id : def.nameText().getString()) + rank);
        }
        return summary(parts);
    }

    private Component matchesText(String key, boolean blocks) {
        List<String> parts = new ArrayList<>();
        for (String m : strings(key)) parts.add(matchName(m, blocks).getString());
        return summary(parts);
    }

    private static Component summary(List<String> parts) {
        if (parts.isEmpty()) return Component.translatable("nekororpg.picker.none");
        if (parts.size() <= 3) return Component.literal(String.join(", ", parts));
        return Component.translatable("nekororpg.picker.more", String.join(", ", parts.subList(0, 3)), parts.size() - 3);
    }

    /** "food", "#c:ores", an id or an id with *, as the player reads it. */
    private static Component matchName(String match, boolean blocks) {
        if (match.equals("food")) return Component.translatable("nekororpg.picker.food");
        if (match.startsWith("#")) {
            ResourceLocation rl = ResourceLocation.tryParse(match.substring(1));
            return rl == null ? Component.literal(match) : tagName(rl, blocks ? "block" : "item");
        }
        if (match.contains("*")) return Component.literal(match);
        ResourceLocation rl = ResourceLocation.tryParse(match);
        if (rl == null) return Component.literal(match);
        if (blocks) return BuiltInRegistries.BLOCK.getOptional(rl).map(Block::getName).map(c -> (Component) c).orElse(Component.literal(match));
        return BuiltInRegistries.ITEM.getOptional(rl).map(i -> (Component) i.getDescription()).orElse(Component.literal(match));
    }

    /** "Group: Ores" from the tag's own translation when there is one, else from its path. */
    private static Component tagName(ResourceLocation tag, String kind) {
        String key = "tag." + kind + "." + tag.getNamespace() + "." + tag.getPath().replace('/', '.');
        String fallback = pretty(tag.getPath());
        return Component.translatable("nekororpg.picker.group", Component.translatableWithFallback(key, fallback));
    }

    private static String pretty(String path) {
        String s = path.replace('/', ' ').replace('_', ' ');
        return s.isEmpty() ? s : Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }

    // ----- the lists

    private void pickEffect() {
        List<ChoiceScreen.Choice> list = new ArrayList<>();
        for (Map.Entry<String, Item> e : EFFECTS.entrySet()) {
            list.add(new ChoiceScreen.Choice(e.getKey(), effectName(e.getKey()), new ItemStack(e.getValue()),
                    effectDesc(e.getKey()), List.of()));
        }
        minecraft.setScreen(new ChoiceScreen(this, Component.translatable("nekororpg.editor.field.effect"), list, false,
                Set.of(effect()), chosen -> {
                    String next = chosen.iterator().next();
                    put("effect", next);
                    if (!next.equals("attribute")) {
                        draft.remove("attribute");
                        draft.remove("operation");
                    }
                }));
    }

    private void pickIcon() {
        List<ChoiceScreen.Choice> list = new ArrayList<>();
        for (Item item : BuiltInRegistries.ITEM) {
            if (item == Items.AIR) continue;
            ItemStack stack = new ItemStack(item);
            list.add(new ChoiceScreen.Choice(BuiltInRegistries.ITEM.getKey(item).toString(), stack.getHoverName(), stack));
        }
        minecraft.setScreen(new ChoiceScreen(this, Component.translatable("nekororpg.editor.field.icon"), list, false,
                Set.of(string("icon", skill.icon)), chosen -> put("icon", chosen.iterator().next())));
    }

    private void pickNeeds() {
        List<ChoiceScreen.Choice> list = new ArrayList<>();
        for (TalentDef def : tree.workDefsView()) {
            if (def.id.equals(id())) continue;
            list.add(new ChoiceScreen.Choice(def.id, def.nameText(), TalentScreen.icon(def)));
        }
        // ticked: the ids needed now; a needed rank ("id:3") is kept when the talent stays ticked
        List<String> now = strings("requires");
        Set<String> picked = new LinkedHashSet<>();
        for (String req : now) picked.add(req.contains(":") ? req.substring(0, req.lastIndexOf(':')) : req);
        minecraft.setScreen(new ChoiceScreen(this, Component.translatable("nekororpg.editor.field.requires"), list, true, picked, chosen -> {
            List<String> out = new ArrayList<>();
            for (String id : chosen) {
                String kept = id;
                for (String req : now) if (req.startsWith(id + ":")) kept = req;
                out.add(kept);
            }
            putList("requires", out);
        }));
    }

    private void pickMatches(String key, boolean blocks) {
        List<ChoiceScreen.Choice> list = new ArrayList<>();
        if (!blocks) {
            list.add(new ChoiceScreen.Choice("food", Component.translatable("nekororpg.picker.food"), new ItemStack(Items.BREAD)));
        }
        if (blocks) addTags(list, BuiltInRegistries.BLOCK, "block", b -> new ItemStack(b.asItem()));
        else addTags(list, BuiltInRegistries.ITEM, "item", ItemStack::new);
        if (blocks) {
            for (Block block : BuiltInRegistries.BLOCK) {
                ItemStack stack = new ItemStack(block.asItem());
                if (stack.isEmpty()) continue;
                list.add(new ChoiceScreen.Choice(BuiltInRegistries.BLOCK.getKey(block).toString(), block.getName(), stack));
            }
        } else {
            for (Item item : BuiltInRegistries.ITEM) {
                if (item == Items.AIR) continue;
                ItemStack stack = new ItemStack(item);
                list.add(new ChoiceScreen.Choice(BuiltInRegistries.ITEM.getKey(item).toString(), stack.getHoverName(), stack));
            }
        }
        // entries the lists do not offer (ids with *) stay as they are
        List<String> now = strings(key);
        Set<String> offered = new java.util.HashSet<>();
        list.forEach(c -> offered.add(c.value()));
        for (String m : now) if (!offered.contains(m)) list.add(0, new ChoiceScreen.Choice(m, Component.literal(m), ItemStack.EMPTY));
        minecraft.setScreen(new ChoiceScreen(this, Component.translatable("nekororpg.editor.field." + key), list, true,
                new LinkedHashSet<>(now), chosen -> putList(key, new ArrayList<>(chosen))));
    }

    private static <T> void addTags(List<ChoiceScreen.Choice> list, Registry<T> registry, String kind,
                                    java.util.function.Function<T, ItemStack> icon) {
        List<TagKey<T>> tags = new ArrayList<>(registry.getTagNames().toList());
        // vanilla and common (c:) groups first, then the other mods' ones
        tags.sort(java.util.Comparator.<TagKey<T>>comparingInt(t -> switch (t.location().getNamespace()) {
            case "minecraft" -> 0;
            case "c" -> 1;
            default -> 2;
        }).thenComparing(t -> t.location().toString()));
        for (TagKey<T> tag : tags) {
            HolderSet.Named<T> set = registry.getTag(tag).orElse(null);
            if (set == null || set.size() == 0) continue;
            ItemStack stack = ItemStack.EMPTY;
            List<Component> tip = new ArrayList<>();
            tip.add(Component.literal("#" + tag.location()).withStyle(ChatFormatting.DARK_GRAY));
            int n = 0;
            for (Holder<T> h : set) {
                ItemStack s = icon.apply(h.value());
                if (stack.isEmpty() && !s.isEmpty()) stack = s;
                if (n < 6 && !s.isEmpty()) tip.add(s.getHoverName().copy().withStyle(ChatFormatting.GRAY));
                n++;
            }
            if (n > 6) tip.add(Component.translatable("nekororpg.picker.and_more", n - 6).withStyle(ChatFormatting.GRAY));
            list.add(new ChoiceScreen.Choice("#" + tag.location(), tagName(tag.location(), kind), stack,
                    Component.literal("#" + tag.location()), tip));
        }
    }

    private void pickAttribute() {
        List<ChoiceScreen.Choice> list = new ArrayList<>();
        for (Attribute a : BuiltInRegistries.ATTRIBUTE) {
            ResourceLocation id = BuiltInRegistries.ATTRIBUTE.getKey(a);
            list.add(new ChoiceScreen.Choice(id.toString(), Component.translatable(a.getDescriptionId()), ItemStack.EMPTY,
                    Component.literal(id.toString()), List.of()));
        }
        minecraft.setScreen(new ChoiceScreen(this, Component.translatable("nekororpg.editor.field.attribute"), list, false,
                Set.of(string("attribute", "")), chosen -> put("attribute", chosen.iterator().next())));
    }

    private void pickOperation() {
        List<ChoiceScreen.Choice> list = new ArrayList<>();
        for (String op : OPERATIONS) {
            list.add(new ChoiceScreen.Choice(op, Component.translatable("nekororpg.operation." + op), ItemStack.EMPTY,
                    Component.translatable("nekororpg.operation." + op + ".desc"), List.of()));
        }
        minecraft.setScreen(new ChoiceScreen(this, Component.translatable("nekororpg.editor.field.operation"), list, false,
                Set.of(string("operation", OPERATIONS[0])), chosen -> {
                    String op = chosen.iterator().next();
                    put("operation", op.equals(OPERATIONS[0]) ? "" : op);
                }));
    }

    // ----- apply, cancel, delete

    private void apply() {
        // a name equal to the language file's text is not written, so translations keep working
        String key = "nekororpg.talent." + id();
        if (I18n.exists(key) && string("name", "").equals(raw(key))) draft.remove("name");
        if (I18n.exists(key + ".desc") && string("desc", "").equals(raw(key + ".desc"))) draft.remove("desc");
        for (String k : new ArrayList<>(entry.keySet())) entry.remove(k);
        for (Map.Entry<String, JsonElement> e : draft.entrySet()) entry.add(e.getKey(), e.getValue().deepCopy());
        if (isNew) tree.add(entry);
        tree.markChanged();
        minecraft.setScreen(tree);
    }

    private void confirmDelete() {
        minecraft.setScreen(new FlatConfirmScreen(yes -> {
            if (yes) {
                tree.delete(id());
                minecraft.setScreen(tree);
            } else {
                minecraft.setScreen(this);
            }
        }, Component.translatable("nekororpg.editor.delete_confirm"), Component.translatable("nekororpg.editor.delete_confirm.text")));
    }

    @Override
    public void onClose() {
        minecraft.setScreen(tree);
    }

    @Override
    protected void renderContent(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        for (Label label : labels) g.drawString(font, label.text(), label.x(), label.y(), label.color());
        // what the value means, next to its box
        TalentDef def = preview();
        if (def != null && def.works() && !effect().equals("auto_smelt") && !effect().equals("replant")) {
            g.drawString(font, Component.translatable("nekororpg.editor.per_rank", TalentScreen.amount(def, 1)),
                    fieldX(1, false) + 66, rowY(2) + 4, 0x909090);
        }
        if (def != null) {
            Component d = def.descText(TalentScreen.amount(def, 1));
            if (!d.getString().isEmpty()) {
                String text = Component.translatable("nekororpg.editor.preview", d).getString();
                int max = contentWidth();
                if (font.width(text) > max) text = font.plainSubstrByWidth(text, max - font.width("...")) + "...";
                g.drawString(font, text, contentLeft(), contentBottom() - BOX_H + 4, 0x909090);
            }
        }
    }
}
