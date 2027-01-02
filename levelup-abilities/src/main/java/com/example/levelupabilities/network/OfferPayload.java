package com.example.levelupabilities.network;

import com.example.levelupabilities.Ability;
import com.example.levelupabilities.LevelUpAbilities;
import com.example.levelupabilities.Rarity;
import io.netty.buffer.ByteBuf;
import java.util.List;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** サーバー→クライアント：いまの候補と残り回数。候補が空なら「選ぶものはない」。 */
public record OfferPayload(List<Choice> choices, int pendingPicks) implements CustomPacketPayload {
    public static final Type<OfferPayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath(LevelUpAbilities.MOD_ID, "offer"));
    public static final StreamCodec<ByteBuf, OfferPayload> STREAM_CODEC = StreamCodec.composite(
            Choice.STREAM_CODEC.apply(ByteBufCodecs.list()), OfferPayload::choices,
            ByteBufCodecs.VAR_INT, OfferPayload::pendingPicks,
            OfferPayload::new);

    @Override
    public Type<OfferPayload> type() {
        return TYPE;
    }

    /**
     * 上限とレア度は設定で変わるので、サーバーの値を送る。
     *
     * @param currentLevel 選ぶ前の段階。0なら未取得
     */
    public record Choice(Ability ability, int currentLevel, int maxLevel, Rarity rarity) {
        public static final StreamCodec<ByteBuf, Choice> STREAM_CODEC = StreamCodec.composite(
                Ability.STREAM_CODEC, Choice::ability,
                ByteBufCodecs.VAR_INT, Choice::currentLevel,
                ByteBufCodecs.VAR_INT, Choice::maxLevel,
                Rarity.STREAM_CODEC, Choice::rarity,
                Choice::new);
    }
}
