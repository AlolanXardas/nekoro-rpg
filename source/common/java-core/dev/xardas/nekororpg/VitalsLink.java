package dev.xardas.nekororpg;

import java.lang.reflect.Method;

import net.minecraft.server.level.ServerPlayer;

/**
 * Nekoro Vitals: the food variety tier changes the XP of every skill (skills.json "variety_xp"). Read through
 * Vitals' VitalsApi by reflection, so neither mod needs the other.
 */
public final class VitalsLink {
    private static boolean tried;
    private static Method tier;

    private VitalsLink() { }

    private static synchronized boolean init() {
        if (tried) return tier != null;
        tried = true;
        if (!Platform.INSTANCE.isModLoaded("nekorovitals")) return false;
        try {
            tier = Class.forName("dev.xardas.nekorovitals.api.VitalsApi", true, VitalsLink.class.getClassLoader())
                    .getMethod("varietyTier", ServerPlayer.class);
            NekoroRPG.LOGGER.info("Nekoro RPG: Nekoro Vitals found, food variety changes skill XP");
        } catch (Throwable t) {
            NekoroRPG.LOGGER.warn("Nekoro RPG: Nekoro Vitals found, but its food variety could not be read", t);
            tier = null;
        }
        return tier != null;
    }

    /** The XP multiplier from the player's food variety tier (1 without Vitals). */
    public static double multiplier(ServerPlayer player) {
        if (!init()) return 1;
        try {
            String name = (String) tier.invoke(null, player);
            if (name == null || name.isEmpty()) return 1;
            return Math.max(0, 1 + SkillsConfig.get().varietyBonus(name));
        } catch (Exception e) {
            return 1;
        }
    }
}
