package dev.xardas.nekororpg.placed;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.LevelChunk;

import dev.xardas.nekororpg.Platform;
import dev.xardas.nekororpg.SkillsConfig;

/**
 * Remembers blocks placed by players, so breaking them gives no XP. The marks live in each chunk's own data:
 * nothing is kept in memory for unloaded chunks, and a chunk without marks saves nothing.
 */
public final class PlacedBlocks {
    private PlacedBlocks() { }

    public static void mark(ServerLevel level, BlockPos pos) {
        SkillsConfig config = SkillsConfig.get();
        if (config.placedLimit <= 0) return;
        LevelChunk chunk = level.getChunkAt(pos);
        PlacedData data = Platform.INSTANCE.placedOrCreate(chunk);
        data.put(pos.asLong(), level.getGameTime(), config.placedLimit, config.placedForgetTicks);
        chunk.setUnsaved(true);
    }

    /** Whether a player placed this block, keeping the mark. */
    public static boolean isPlaced(ServerLevel level, BlockPos pos) {
        PlacedData data = Platform.INSTANCE.placed(level.getChunkAt(pos));
        return data != null && data.has(pos.asLong(), level.getGameTime(), SkillsConfig.get().placedForgetTicks);
    }

    /** Whether a player placed this block; forgets it (the block is being broken). */
    public static boolean take(ServerLevel level, BlockPos pos) {
        LevelChunk chunk = level.getChunkAt(pos);
        PlacedData data = Platform.INSTANCE.placed(chunk);
        if (data == null) return false;
        boolean placed = data.take(pos.asLong(), level.getGameTime(), SkillsConfig.get().placedForgetTicks);
        if (data.isEmpty()) Platform.INSTANCE.removePlaced(chunk);
        chunk.setUnsaved(true);
        return placed;
    }
}
