package dev.xardas.nekororpg.fabric;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

import dev.xardas.nekororpg.RpgPayload;
import dev.xardas.nekororpg.client.ClientRpg;

public final class NekoroRPGFabricClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        dev.xardas.nekororpg.api.RpgClientApi.register();
        KeyBindingHelper.registerKeyBinding(ClientRpg.SKILLS_KEY);
        ClientPlayNetworking.registerGlobalReceiver(RpgPayload.TYPE,
                (payload, context) -> context.client().execute(() -> ClientRpg.receive(payload.data())));
        ClientTickEvents.END_CLIENT_TICK.register(client -> ClientRpg.tick());
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> ClientRpg.loadConfig());
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> ClientRpg.reset());
        ClientRpg.sender = payload -> {
            if (ClientPlayNetworking.canSend(payload.type())) ClientPlayNetworking.send(payload);
        };
    }
}
