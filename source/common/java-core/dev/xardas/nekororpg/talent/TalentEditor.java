package dev.xardas.nekororpg.talent;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.stream.JsonReader;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import dev.xardas.nekororpg.JsonFile;
import dev.xardas.nekororpg.NekoroRPG;
import dev.xardas.nekororpg.Platform;
import dev.xardas.nekororpg.RpgPlayer;
import dev.xardas.nekororpg.Skill;

/**
 * The server side of the talent tree editor: an operator sends one skill's edited tree and its reset cost, which
 * replace that skill's list and "reset" entry in talents.json for the whole server. Talents whose mod condition fails
 * are sent to players too, so the operator's tree is complete. The file is written again with one talent per line;
 * the old one is kept as talents.json.bak.
 */
public final class TalentEditor {
    /** Talent ids: lower case letters, digits and "_" (they are also language keys). */
    public static final Pattern ID = Pattern.compile("[a-z0-9_]+");
    private static final Gson GSON = new GsonBuilder().disableHtmlEscaping().create();

    private TalentEditor() { }

    /** target = skill id, a line break, then {"talents": [...], "reset": {...}} ({} = the default reset cost). */
    public static void save(ServerPlayer player, String target) {
        if (!player.hasPermissions(2)) return;
        int nl = target.indexOf('\n');
        Skill skill = nl < 0 ? null : Skill.byId(target.substring(0, nl));
        if (skill == null) return;
        JsonArray edited;
        JsonObject reset;
        try {
            JsonReader reader = new JsonReader(new java.io.StringReader(target.substring(nl + 1)));
            reader.setLenient(true);
            JsonObject sent = JsonParser.parseReader(reader).getAsJsonObject();
            edited = sent.getAsJsonArray("talents");
            reset = JsonFile.obj(sent, "reset");
            for (String key : new String[] {"count", "every_levels", "free_up_to_level"}) {
                if (reset.has(key)) reset.addProperty(key, Math.max(0, reset.get(key).getAsInt()));
            }
            if (reset.has("item") && net.minecraft.resources.ResourceLocation.tryParse(reset.get("item").getAsString()) == null) {
                throw new IllegalArgumentException("bad item");
            }
        } catch (Exception e) {
            fail(player, "nekororpg.editor.bad_data", "The tree could not be read.");
            return;
        }
        Path file = Platform.INSTANCE.configDir().resolve("Nekoro/RPG/talents.json");
        JsonObject root = JsonFile.read(file, Talents.DEFAULTS);
        JsonObject skills = JsonFile.obj(root, "skills");
        // ids of every other skill's talents
        Set<String> taken = new HashSet<>();
        for (Map.Entry<String, JsonElement> entry : skills.entrySet()) {
            if (!entry.getValue().isJsonArray() || entry.getKey().equals(skill.id)) continue;
            for (JsonElement t : entry.getValue().getAsJsonArray()) {
                if (t.isJsonObject()) taken.add(JsonFile.string(t.getAsJsonObject(), "id", ""));
            }
        }
        JsonArray list = new JsonArray();
        Set<String> ids = new HashSet<>();
        for (JsonElement t : edited) {
            if (!t.isJsonObject()) continue;
            t.getAsJsonObject().remove(TalentDef.BLOCKED);
            String id = JsonFile.string(t.getAsJsonObject(), "id", "");
            if (!ID.matcher(id).matches() || taken.contains(id) || !ids.add(id)) {
                fail(player, "nekororpg.editor.bad_id", "The talent id \"%s\" is empty or already used.", id);
                return;
            }
            list.add(t);
        }
        skills.add(skill.id, list);
        JsonObject resets = JsonFile.obj(root, "reset");
        if (!root.has("reset")) {
            // the defaults the code uses, written out so the skill's own entry has them beside it
            resets = JsonFile.obj(JsonFile.parseText(Talents.DEFAULTS), "reset");
        }
        if (reset.size() == 0) resets.remove(skill.id);
        else resets.add(skill.id, reset);
        root.add("reset", resets);
        // "skills" stays last in the file
        root.remove("skills");
        root.add("skills", skills);
        try {
            if (Files.exists(file)) Files.copy(file, file.resolveSibling("talents.json.bak"), StandardCopyOption.REPLACE_EXISTING);
            Files.writeString(file, write(root), StandardCharsets.UTF_8);
        } catch (Exception e) {
            NekoroRPG.LOGGER.error("Nekoro RPG: could not write {}", file, e);
            fail(player, "nekororpg.editor.write_failed", "talents.json could not be written; see the log.");
            return;
        }
        Talents.load();
        RpgPlayer.configChanged();
        NekoroRPG.LOGGER.info("{} saved the {} talent tree ({} talents)", player.getGameProfile().getName(), skill.id, list.size());
        player.sendSystemMessage(Component.translatableWithFallback("nekororpg.editor.saved", "Saved the %s talent tree.",
                Component.translatableWithFallback(skill.translationKey(), skill.englishName())).withStyle(ChatFormatting.GREEN));
    }

    private static void fail(ServerPlayer player, String key, String fallback, Object... args) {
        player.sendSystemMessage(Component.translatableWithFallback(key, fallback, args).withStyle(ChatFormatting.RED));
    }

    /** The comments of the default file, then the settings, then every skill's talents one per line. */
    static String write(JsonObject root) {
        StringBuilder out = new StringBuilder("{\n");
        for (String line : Talents.DEFAULTS.split("\n")) {
            if (line.trim().startsWith("//")) out.append("  ").append(line.trim()).append('\n');
            if (line.contains("\"skills\"")) break;
        }
        boolean first = true;
        for (Map.Entry<String, JsonElement> entry : root.entrySet()) {
            if (entry.getKey().equals("skills")) continue;
            out.append(first ? "" : ",\n").append("  ").append(GSON.toJson(entry.getKey())).append(": ").append(GSON.toJson(entry.getValue()));
            first = false;
        }
        out.append(first ? "" : ",\n").append("  \"skills\": {");
        boolean firstSkill = true;
        for (Map.Entry<String, JsonElement> entry : JsonFile.obj(root, "skills").entrySet()) {
            out.append(firstSkill ? "\n" : ",\n").append("    ").append(GSON.toJson(entry.getKey())).append(": [");
            firstSkill = false;
            JsonArray talents = entry.getValue().isJsonArray() ? entry.getValue().getAsJsonArray() : new JsonArray();
            for (int i = 0; i < talents.size(); i++) {
                out.append(i == 0 ? "\n" : ",\n").append("      ").append(GSON.toJson(talents.get(i)));
            }
            out.append(talents.isEmpty() ? "]" : "\n    ]");
        }
        out.append("\n  }\n}\n");
        return out.toString();
    }
}
