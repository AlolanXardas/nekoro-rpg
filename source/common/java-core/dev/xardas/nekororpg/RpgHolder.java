package dev.xardas.nekororpg;

import net.minecraft.server.level.ServerPlayer;

/** Added to ServerPlayer by ServerPlayerMixin. */
public interface RpgHolder {
    RpgPlayer nekororpg$rpg();

    static RpgPlayer of(ServerPlayer player) {
        return ((RpgHolder) player).nekororpg$rpg();
    }
}
