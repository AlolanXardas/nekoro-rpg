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

    private static boolean targetsLoaded;

    /**
     * Loads the classes the talent mixins change, so a mixin that no longer fits fails at server start instead of
     * the first time a player fishes or uses an anvil.
     */
    private static void loadMixinTargets() {
        if (targetsLoaded) return;
        targetsLoaded = true;
        for (Class<?> c : new Class<?>[] {net.minecraft.world.entity.player.Player.class, net.minecraft.world.inventory.AnvilMenu.class,
                net.minecraft.world.entity.projectile.FishingHook.class, net.minecraft.world.item.ProjectileWeaponItem.class,
                net.minecraft.world.entity.animal.Animal.class, net.minecraft.world.entity.LivingEntity.class}) {
            LOGGER.debug("Nekoro RPG: talent mixins on {}", c.getName());
        }
    }

    /** Loads every config file again (server start and /reload). */
    public static void reload() {
        loadMixinTargets();
        SkillsConfig.load();
        dev.xardas.nekororpg.talent.Talents.load();
        Unpacking.clearCache();
        RpgPlayer.configChanged();
    }
}
