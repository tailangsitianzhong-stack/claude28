package com.example.levelupabilities;

import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;
import net.neoforged.neoforge.common.ModConfigSpec;
import org.jspecify.annotations.Nullable;

/**
 * config/levelupabilities-common.toml の内容。値はサーバー側（一人用なら自分のPC）のものが使われる。
 * 保存するとゲーム中でも反映される。
 */
public final class Config {
    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.BooleanValue KEEP_ON_DEATH;
    private static final Map<Rarity, ModConfigSpec.IntValue> WEIGHTS = new EnumMap<>(Rarity.class);
    private static final Map<Ability, Entry> ENTRIES = new EnumMap<>(Ability.class);

    /** @param maxLevel 段階が1しかない能力ではnull */
    public record Entry(ModConfigSpec.BooleanValue enabled, ModConfigSpec.@Nullable IntValue maxLevel,
                        ModConfigSpec.EnumValue<Rarity> rarity) {}

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();

        KEEP_ON_DEATH = builder
                .comment("true: 死んでも能力を引き継ぐ。次にもらえるのは、過去の最高レベルを超えた時。",
                        "false: 死ぬと能力をすべて失う。")
                .define("keepAbilitiesOnDeath", false);

        builder.comment("レア度ごとの出やすさ。大きいほど出やすい。0にするとそのレア度は出ない。").push("rarityWeights");
        for (Rarity rarity : Rarity.values()) {
            WEIGHTS.put(rarity, builder.defineInRange(rarity.name().toLowerCase(Locale.ROOT), rarity.defaultWeight(), 0, 1000));
        }
        builder.pop();

        builder.comment("能力ごとの設定。enabled=falseにすると候補に出ず、取得済みでも効果が止まる。").push("abilities");
        for (Ability ability : Ability.values()) {
            builder.push(ability.getSerializedName());
            ModConfigSpec.BooleanValue enabled = builder.define("enabled", true);
            ModConfigSpec.IntValue maxLevel = ability.levelLimit() == 1 ? null
                    : builder.defineInRange("maxLevel", ability.maxLevel(), 1, ability.levelLimit());
            ModConfigSpec.EnumValue<Rarity> rarity = builder.comment("COMMON / RARE / EPIC")
                    .defineEnum("rarity", ability.defaultRarity());
            ENTRIES.put(ability, new Entry(enabled, maxLevel, rarity));
            builder.pop();
        }
        builder.pop();

        SPEC = builder.build();
    }

    private Config() {}

    public static Entry entry(Ability ability) {
        return ENTRIES.get(ability);
    }

    public static ModConfigSpec.IntValue weightValue(Rarity rarity) {
        return WEIGHTS.get(rarity);
    }

    public static boolean isEnabled(Ability ability) {
        return ENTRIES.get(ability).enabled().get();
    }

    public static int maxLevel(Ability ability) {
        ModConfigSpec.IntValue value = ENTRIES.get(ability).maxLevel();
        return value == null ? ability.maxLevel() : value.get();
    }

    public static Rarity rarity(Ability ability) {
        return ENTRIES.get(ability).rarity().get();
    }

    public static int weight(Ability ability) {
        return WEIGHTS.get(rarity(ability)).get();
    }
}
