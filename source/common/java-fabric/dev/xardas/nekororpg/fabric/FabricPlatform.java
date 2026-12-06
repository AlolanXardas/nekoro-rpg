package dev.xardas.nekororpg.fabric;

import java.nio.file.Path;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.chunk.LevelChunk;

import dev.xardas.nekororpg.Platform;
import dev.xardas.nekororpg.RpgPayload;
import dev.xardas.nekororpg.placed.PlacedData;

public final class FabricPlatform implements Platform {
    @Override
    public Path configDir() {
        return FabricLoader.getInstance().getConfigDir();
    }

    @Override
    public boolean isModLoaded(String modId) {
        return FabricLoader.getInstance().isModLoaded(modId);
    }

    @Override
    public boolean hasMod(ServerPlayer player) {
        return ServerPlayNetworking.canSend(player, RpgPayload.TYPE);
    }

    @Override
    public void sendToPlayer(ServerPlayer player, CustomPacketPayload payload) {
        if (ServerPlayNetworking.canSend(player, payload.type())) ServerPlayNetworking.send(player, payload);
    }

    @Override
    public PlacedData placed(LevelChunk chunk) {
        return chunk.getAttached(NekoroRPGFabric.PLACED);
    }

    @Override
    public PlacedData placedOrCreate(LevelChunk chunk) {
        return chunk.getAttachedOrCreate(NekoroRPGFabric.PLACED, PlacedData::new);
    }

    @Override
    public void removePlaced(LevelChunk chunk) {
        chunk.removeAttached(NekoroRPGFabric.PLACED);
    }
}
