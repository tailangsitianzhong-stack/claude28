package com.example.levelupabilities;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * プレイヤーごとに保存するデータ。
 *
 * @param highestLevel これまでの最高経験値レベル。{@link #UNSET}なら未記録
 * @param pendingPicks まだ選んでいない回数
 * @param levels       取得済みの能力と段階
 * @param offer        いま提示している候補。開き直しても変わらないように保存する
 */
public record AbilityData(int highestLevel, int pendingPicks, Map<Ability, Integer> levels, List<Ability> offer) {
    public static final int UNSET = -1;
    public static final AbilityData EMPTY = new AbilityData(UNSET, 0, Map.of(), List.of());

    public static final MapCodec<AbilityData> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.INT.optionalFieldOf("highest_level", UNSET).forGetter(AbilityData::highestLevel),
            Codec.INT.optionalFieldOf("pending_picks", 0).forGetter(AbilityData::pendingPicks),
            Codec.unboundedMap(Ability.CODEC, Codec.INT).optionalFieldOf("levels", Map.of()).forGetter(AbilityData::levels),
            Ability.CODEC.listOf().optionalFieldOf("offer", List.of()).forGetter(AbilityData::offer)
    ).apply(i, AbilityData::new));

    public AbilityData {
        levels = Map.copyOf(levels);
        offer = List.copyOf(offer);
    }

    public int levelOf(Ability ability) {
        return levels.getOrDefault(ability, 0);
    }

    public AbilityData withHighestLevel(int newHighest, int addedPicks) {
        return new AbilityData(newHighest, pendingPicks + addedPicks, levels, offer);
    }

    public AbilityData withOffer(List<Ability> newOffer) {
        return new AbilityData(highestLevel, pendingPicks, levels, newOffer);
    }

    /** 能力を1段階上げ、選択回数を1つ使い、候補を空にする。 */
    public AbilityData withPicked(Ability ability) {
        Map<Ability, Integer> newLevels = new EnumMap<>(Ability.class);
        newLevels.putAll(levels);
        newLevels.merge(ability, 1, Integer::sum);
        return new AbilityData(highestLevel, pendingPicks - 1, newLevels, List.of());
    }
}
