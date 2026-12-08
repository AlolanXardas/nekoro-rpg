package dev.xardas.nekororpg.client;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import com.google.gson.JsonObject;
import com.mojang.blaze3d.platform.InputConstants;

import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;

import dev.xardas.nekororpg.JsonFile;
import dev.xardas.nekororpg.TalentPayload;
import dev.xardas.nekororpg.talent.TalentEffects;
import dev.xardas.nekororpg.talent.TalentState;
import dev.xardas.nekororpg.talent.Talents;
import dev.xardas.nekororpg.Platform;
import dev.xardas.nekororpg.Skill;

/** The own player's skills as the server sent them, the key of the skills screen, and the "+XP" line. */
public final class ClientRpg {
    public static final String CATEGORY = "key.categories.nekororpg";
    /** No default key (user's rule); /skills, /n skills and /nekoro rpg skills open the screen too. */
    public static final KeyMapping SKILLS_KEY = new KeyMapping("key.nekororpg.skills", InputConstants.UNKNOWN.getValue(), CATEGORY);

    private static final String CLIENT_DEFAULTS = """
            {
              // A line above the hotbar when a skill gets XP: "+3 Mining (Level 4, 45%)".
              "xp_popup": true,
              // Smaller gains (walking for Agility...) are added up until they reach this much.
              "xp_popup_min": 1
            }
            """;

    public static boolean known;
    static final Map<Skill, Double> xp = new EnumMap<>(Skill.class);
    public static final Map<Skill, Integer> points = new EnumMap<>(Skill.class);
    public static final List<Skill> shown = new ArrayList<>();
    static double base = 100, perLevel = 20;
    private static boolean popups = true;
    private static double popupMin = 1;
    /** XP gained and not shown yet, per skill; shown together (once a second at most) when big enough. */
    private static final Map<Skill, Double> pending = new EnumMap<>(Skill.class);

    /** Sends to the server; set by the loader (NeoForge PacketDistributor, Fabric ClientPlayNetworking). */
    public static java.util.function.Consumer<TalentPayload> sender = payload -> { };

    private ClientRpg() { }

    static void send(String action, String target) {
        sender.accept(new TalentPayload(action, target));
    }

    static Talents talents() {
        return TalentEffects.clientTalents;
    }

    static TalentState talentState() {
        return TalentEffects.clientState;
    }

    public static void loadConfig() {
        Path file = Platform.INSTANCE.configDir().resolve("Nekoro/RPG/client.json");
        JsonObject root = JsonFile.read(file, CLIENT_DEFAULTS);
        popups = JsonFile.bool(root, "xp_popup", true);
        popupMin = Math.max(0, JsonFile.number(root, "xp_popup_min", 1));
    }

    public static void receive(CompoundTag data) {
        CompoundTag values = data.getCompound("xp");
        CompoundTag free = data.getCompound("points");
        base = data.getDouble("base");
        perLevel = data.getDouble("per_level");
        shown.clear();
        ListTag list = data.getList("skills", Tag.TAG_STRING);
        for (int i = 0; i < list.size(); i++) {
            Skill skill = Skill.byId(list.getString(i));
            if (skill != null) shown.add(skill);
        }
        for (Skill skill : Skill.ALL) {
            double now = values.getDouble(skill.id);
            Double before = xp.get(skill);
            if (known && before != null && now > before + 1e-6) pending.merge(skill, now - before, Double::sum);
            xp.put(skill, now);
            points.put(skill, free.getInt(skill.id));
        }
        if (data.contains("talent_defs")) TalentEffects.clientTalents = Talents.fromServer(data.getByteArray("talent_defs"));
        if (TalentEffects.clientState == null) TalentEffects.clientState = new TalentState();
        TalentEffects.clientState.load(data.getCompound("talents"));
        known = true;
        if (popups && !pending.isEmpty()) showPopup();
        if (data.getBoolean("open")) Minecraft.getInstance().setScreen(new SkillsScreen(null));
    }

    private static void showPopup() {
        Component line = null;
        for (var it = pending.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<Skill, Double> e = it.next();
            Skill skill = e.getKey();
            double gained = e.getValue();
            if (gained < popupMin) continue;
            it.remove(); // the EnumMap entry is dead after this: use skill and gained only
            String amount = gained >= 10 || Math.abs(gained - Math.rint(gained)) < 0.05
                    ? String.valueOf(Math.round(gained)) : String.format(java.util.Locale.ROOT, "%.1f", gained);
            double total = xp.get(skill);
            int level = level(total);
            int percent = (int) Math.floor(100 * (total - total(level)) / toNext(level));
            Component part = Component.translatable("nekororpg.popup", amount, Component.translatable(skill.translationKey()),
                    level, percent);
            line = line == null ? part : line.copy().append("   ").append(part);
        }
        if (line != null) Minecraft.getInstance().gui.setOverlayMessage(line.copy().withStyle(ChatFormatting.AQUA), false);
    }

    public static List<Skill> shownSkills() {
        return List.copyOf(shown);
    }

    public static void reset() {
        known = false;
        xp.clear();
        points.clear();
        shown.clear();
        pending.clear();
        TalentEffects.clientState = null;
        TalentEffects.clientTalents = null;
    }

    /** Called every client tick: the skills key. */
    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        while (SKILLS_KEY.consumeClick()) {
            if (mc.player != null && mc.screen == null) mc.setScreen(new SkillsScreen(null));
        }
        DoubleJump.tick(mc);
    }

    // the same curve as SkillsConfig, with the numbers the server sent
    static double toNext(int level) {
        return base + perLevel * level;
    }

    static double total(int level) {
        return base * level + perLevel * (double) level * (level - 1) / 2;
    }

    static int level(double value) {
        int level = 0;
        if (value <= 0) return 0;
        if (perLevel <= 0) {
            level = (int) Math.floor(value / Math.max(1, base));
        } else {
            double a = perLevel / 2, b = base - perLevel / 2;
            level = (int) Math.floor((-b + Math.sqrt(b * b + 4 * a * value)) / (2 * a));
        }
        while (level > 0 && total(level) > value) level--;
        while (total(level + 1) <= value) level++;
        return level;
    }
}
