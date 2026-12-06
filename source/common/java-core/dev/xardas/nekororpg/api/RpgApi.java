package dev.xardas.nekororpg.api;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.server.level.ServerPlayer;

import dev.xardas.nekororpg.RpgHolder;
import dev.xardas.nekororpg.Skill;
import dev.xardas.nekororpg.SkillsConfig;

/**
 * For other mods (Nekoro Multiplayer's skill rankings, read through reflection): server side only.
 * Offline players' XP is in their player data file: compound "nekororpg", compound "xp", skill id to double.
 * Keep these method names and signatures stable.
 */
public final class RpgApi {
    private RpgApi() { }

    /** Every skill id, in the screen's order; the index is stable for one version of the mod. */
    public static List<String> skillIds() {
        List<String> out = new ArrayList<>();
        for (Skill skill : Skill.ALL) out.add(skill.id);
        return out;
    }

    /** Whether the skill is on (in the config, and Taming only with Cobblemon). */
    public static boolean enabled(String id) {
        Skill skill = Skill.byId(id);
        return skill != null && SkillsConfig.get().enabled(skill);
    }

    public static double xp(ServerPlayer player, String id) {
        Skill skill = Skill.byId(id);
        return skill == null ? 0 : RpgHolder.of(player).xp(skill);
    }

    /** The level reached with this much XP in total. */
    public static int level(double xp) {
        return SkillsConfig.get().level(xp);
    }
}
