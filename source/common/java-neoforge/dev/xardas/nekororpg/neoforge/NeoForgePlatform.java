package dev.xardas.nekororpg.neoforge;

import java.nio.file.Path;

import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.fml.ModList;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.network.PacketDistributor;

import dev.xardas.nekororpg.NekoroRPGNeoForge;
import dev.xardas.nekororpg.Platform;
import dev.xardas.nekororpg.RpgPayload;
import dev.xardas.nekororpg.placed.PlacedData;

public final class NeoForgePlatform implements Platform {
    @Override
    public Path configDir() {
        return FMLPaths.CONFIGDIR.get();
    }

    @Override
    public boolean isModLoaded(String modId) {
        return ModList.get().isLoaded(modId);
    }

    @Override
    public boolean hasMod(ServerPlayer player) {
        return player.connection.hasChannel(RpgPayload.TYPE);
    }

    @Override
    public void sendToPlayer(ServerPlayer player, CustomPacketPayload payload) {
        if (player.connection.hasChannel(payload.type())) PacketDistributor.sendToPlayer(player, payload);
    }

    @Override
    public PlacedData placed(LevelChunk chunk) {
        return chunk.hasData(NekoroRPGNeoForge.PLACED) ? chunk.getData(NekoroRPGNeoForge.PLACED) : null;
    }

    @Override
    public PlacedData placedOrCreate(LevelChunk chunk) {
        return chunk.getData(NekoroRPGNeoForge.PLACED);
    }

    @Override
    public void removePlaced(LevelChunk chunk) {
        chunk.removeData(NekoroRPGNeoForge.PLACED);
    }
}
