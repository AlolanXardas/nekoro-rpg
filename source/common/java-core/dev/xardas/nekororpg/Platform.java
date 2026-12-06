package dev.xardas.nekororpg;

import java.nio.file.Path;
import java.util.ServiceLoader;

import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.chunk.LevelChunk;

import dev.xardas.nekororpg.placed.PlacedData;

/** The few things that differ between NeoForge and Fabric. Each loader project provides one implementation. */
public interface Platform {
    Platform INSTANCE = ServiceLoader.load(Platform.class, Platform.class.getClassLoader()).findFirst()
            .orElseThrow(() -> new IllegalStateException("No Platform for this mod loader"));

    Path configDir();

    boolean isModLoaded(String modId);

    /** Whether the player's game has this mod (can get its payloads). */
    boolean hasMod(ServerPlayer player);

    /** Sends only when the player's game has this mod. */
    void sendToPlayer(ServerPlayer player, CustomPacketPayload payload);

    /** Player-placed blocks of this chunk, saved with the chunk; null when it has none. */
    PlacedData placed(LevelChunk chunk);

    /** The same, created when missing. */
    PlacedData placedOrCreate(LevelChunk chunk);

    /** Drops the chunk's (empty) data, so nothing is saved for it. */
    void removePlaced(LevelChunk chunk);
}
