package dev.xardas.nekororpg;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;

/** Client to server: learn the next rank of a talent, switch one off or on, or take back a skill's talents. */
public record TalentPayload(String action, String target) implements CustomPacketPayload {
    public static final Type<TalentPayload> TYPE = new Type<>(NekoroRPG.id("talent"));
    public static final StreamCodec<FriendlyByteBuf, TalentPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8, TalentPayload::action, ByteBufCodecs.STRING_UTF8, TalentPayload::target, TalentPayload::new);

    @Override
    public Type<TalentPayload> type() {
        return TYPE;
    }

    /** On the server thread. */
    public void handle(ServerPlayer player) {
        RpgPlayer rpg = RpgHolder.of(player);
        switch (action) {
            case "learn" -> rpg.learn(player, target);
            case "toggle" -> rpg.toggle(target);
            case "double_jump" -> dev.xardas.nekororpg.talent.TalentEffects.airJump(player);
            case "reset" -> {
                Skill skill = Skill.byId(target);
                if (skill != null) rpg.reset(skill);
            }
            default -> { }
        }
    }
}
