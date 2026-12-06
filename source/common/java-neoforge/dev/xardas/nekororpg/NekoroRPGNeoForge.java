package dev.xardas.nekororpg;

import java.util.function.Supplier;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.server.ServerStartingEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import dev.xardas.nekororpg.neoforge.NeoForgeClient;
import dev.xardas.nekororpg.placed.PlacedData;

/** NeoForge entry point: connects NeoForge's events to the shared code. */
@Mod(NekoroRPG.MOD_ID)
public final class NekoroRPGNeoForge {
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, NekoroRPG.MOD_ID);
    /** Player-placed blocks of a chunk; chunks without any save nothing. */
    public static final Supplier<AttachmentType<PlacedData>> PLACED = ATTACHMENTS.register("placed_blocks",
            () -> AttachmentType.builder(PlacedData::new).serialize(PlacedData.CODEC, data -> !data.isEmpty()).build());

    public NekoroRPGNeoForge(IEventBus modBus) {
        ATTACHMENTS.register(modBus);
        // optional: players with the mod can join servers without it (the screen then says so)
        modBus.addListener((RegisterPayloadHandlersEvent event) -> event.registrar("1").optional()
                .playToClient(RpgPayload.TYPE, RpgPayload.STREAM_CODEC,
                        (RpgPayload payload, IPayloadContext context) -> context.enqueueWork(
                                () -> NeoForgeClient.receive(payload)))
                .playToServer(TalentPayload.TYPE, TalentPayload.STREAM_CODEC,
                        (TalentPayload payload, IPayloadContext context) -> context.enqueueWork(() -> {
                            if (context.player() instanceof net.minecraft.server.level.ServerPlayer player) payload.handle(player);
                        })));
        var bus = NeoForge.EVENT_BUS;
        bus.addListener((ServerStartingEvent event) -> {
            NekoroRPG.reload();
            CobblemonXp.init();
        });
        bus.addListener((AddReloadListenerEvent event) -> NekoroRPG.reload());
        bus.addListener((RegisterCommandsEvent event) -> RpgCommands.register(event.getDispatcher()));
        if (FMLEnvironment.dist.isClient()) NeoForgeClient.init(modBus);
    }
}
