package dev.xardas.nekororpg;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Server to client: XP of every skill, free talent points, the level curve, and "open the skills screen". */
public record RpgPayload(CompoundTag data) implements CustomPacketPayload {
    public static final Type<RpgPayload> TYPE = new Type<>(NekoroRPG.id("skills"));
    public static final StreamCodec<FriendlyByteBuf, RpgPayload> STREAM_CODEC =
            StreamCodec.composite(ByteBufCodecs.COMPOUND_TAG, RpgPayload::data, RpgPayload::new);

    @Override
    public Type<RpgPayload> type() {
        return TYPE;
    }
}
