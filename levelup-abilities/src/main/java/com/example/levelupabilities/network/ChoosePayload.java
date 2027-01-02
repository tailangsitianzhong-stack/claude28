package com.example.levelupabilities.network;

import com.example.levelupabilities.LevelUpAbilities;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** クライアント→サーバー：選んだ候補の番号（0始まり）。 */
public record ChoosePayload(int index) implements CustomPacketPayload {
    public static final Type<ChoosePayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath(LevelUpAbilities.MOD_ID, "choose"));
    public static final StreamCodec<ByteBuf, ChoosePayload> STREAM_CODEC =
            ByteBufCodecs.VAR_INT.map(ChoosePayload::new, ChoosePayload::index);

    @Override
    public Type<ChoosePayload> type() {
        return TYPE;
    }
}
