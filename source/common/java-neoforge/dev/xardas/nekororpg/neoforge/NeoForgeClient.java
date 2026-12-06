package dev.xardas.nekororpg.neoforge;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.common.NeoForge;

import dev.xardas.nekororpg.RpgPayload;
import dev.xardas.nekororpg.client.ClientRpg;

/** Client-only NeoForge hooks. */
public final class NeoForgeClient {
    private NeoForgeClient() { }

    public static void init(IEventBus modBus) {
        dev.xardas.nekororpg.api.RpgClientApi.register();
        modBus.addListener((RegisterKeyMappingsEvent event) -> event.register(ClientRpg.SKILLS_KEY));
        var bus = NeoForge.EVENT_BUS;
        bus.addListener((ClientTickEvent.Post event) -> ClientRpg.tick());
        bus.addListener((ClientPlayerNetworkEvent.LoggingIn event) -> ClientRpg.loadConfig());
        bus.addListener((ClientPlayerNetworkEvent.LoggingOut event) -> ClientRpg.reset());
        ClientRpg.sender = payload -> {
            var connection = net.minecraft.client.Minecraft.getInstance().getConnection();
            if (connection != null && connection.hasChannel(payload.type())) {
                net.neoforged.neoforge.network.PacketDistributor.sendToServer(payload);
            }
        };
    }

    public static void receive(RpgPayload payload) {
        ClientRpg.receive(payload.data());
    }
}
