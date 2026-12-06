package dev.xardas.nekororpg;

import com.mojang.logging.LogUtils;
import net.minecraft.resources.ResourceLocation;
import org.slf4j.Logger;

/** Shared names; the entry points are NekoroRPGNeoForge and NekoroRPGFabric. */
public final class NekoroRPG {
    public static final String MOD_ID = "nekororpg";
    public static final Logger LOGGER = LogUtils.getLogger();

    private NekoroRPG() { }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }

    /** Loads every config file again (server start and /reload). */
    public static void reload() {
        SkillsConfig.load();
        dev.xardas.nekororpg.talent.Talents.load();
        Unpacking.clearCache();
        RpgPlayer.configChanged();
    }
}
