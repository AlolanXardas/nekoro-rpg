package dev.xardas.nekororpg.fabric;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;

import dev.xardas.nekororpg.CobblemonXp;
import dev.xardas.nekororpg.NekoroRPG;
import dev.xardas.nekororpg.RpgCommands;
import dev.xardas.nekororpg.RpgPayload;
import dev.xardas.nekororpg.placed.PlacedData;

/** Fabric entry point: connects Fabric API events to the shared code. */
public final class NekoroRPGFabric implements ModInitializer {
    /** Player-placed blocks of a chunk, saved with the chunk. */
    public static final AttachmentType<PlacedData> PLACED =
            AttachmentRegistry.createPersistent(NekoroRPG.id("placed_blocks"), PlacedData.CODEC);

    @Override
    public void onInitialize() {
        PayloadTypeRegistry.playS2C().register(RpgPayload.TYPE, RpgPayload.STREAM_CODEC);
        PayloadTypeRegistry.playC2S().register(dev.xardas.nekororpg.TalentPayload.TYPE, dev.xardas.nekororpg.TalentPayload.STREAM_CODEC);
        net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.registerGlobalReceiver(dev.xardas.nekororpg.TalentPayload.TYPE,
                (payload, context) -> context.server().execute(() -> payload.handle(context.player())));
        ServerLifecycleEvents.SERVER_STARTING.register(server -> {
            NekoroRPG.reload();
            CobblemonXp.init();
        });
        ServerLifecycleEvents.END_DATA_PACK_RELOAD.register((server, resources, success) -> NekoroRPG.reload());
        CommandRegistrationCallback.EVENT.register((dispatcher, registries, environment) -> RpgCommands.register(dispatcher));
    }
}
