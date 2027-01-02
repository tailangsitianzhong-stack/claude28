package com.example.levelupabilities;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.ByIdMap;

/** 出にくさ。重みが大きいほど候補に出やすい。 */
public enum Rarity {
    COMMON(60),
    RARE(30),
    EPIC(10);

    public static final StreamCodec<ByteBuf, Rarity> STREAM_CODEC = ByteBufCodecs.idMapper(
            ByIdMap.continuous(Rarity::ordinal, values(), ByIdMap.OutOfBoundsStrategy.ZERO), Rarity::ordinal);

    private final int defaultWeight;

    Rarity(int defaultWeight) {
        this.defaultWeight = defaultWeight;
    }

    public int defaultWeight() {
        return defaultWeight;
    }
}
