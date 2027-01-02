package com.example.levelupabilities;

import com.mojang.serialization.Codec;
import io.netty.buffer.ByteBuf;
import java.util.function.Supplier;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ByIdMap;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import org.jspecify.annotations.Nullable;

/**
 * 選べる能力の一覧。idはセーブデータに残るので、後から変えないこと。
 * 通信では並び順を使うので、追加は末尾にする。
 */
public enum Ability implements StringRepresentable {
    SWIFTNESS("swiftness", 5, 0xFF7CD4FF, potion(Potions.SWIFTNESS),
            Attributes.MOVEMENT_SPEED, 0.05, AttributeModifier.Operation.ADD_MULTIPLIED_BASE),
    STRENGTH("strength", 5, 0xFFFF6B5E, potion(Potions.STRENGTH),
            Attributes.ATTACK_DAMAGE, 1.0, AttributeModifier.Operation.ADD_VALUE),
    VITALITY("vitality", 10, 0xFFFF8FC7, potion(Potions.HEALING),
            Attributes.MAX_HEALTH, 2.0, AttributeModifier.Operation.ADD_VALUE),
    HASTE("haste", 5, 0xFFFFD84D, item(Items.GOLDEN_SWORD),
            Attributes.ATTACK_SPEED, 0.08, AttributeModifier.Operation.ADD_MULTIPLIED_BASE),
    LEAPING("leaping", 3, 0xFF8CF06A, potion(Potions.LEAPING),
            Attributes.JUMP_STRENGTH, 0.10, AttributeModifier.Operation.ADD_MULTIPLIED_BASE),
    FEATHER_FALLING("feather_falling", 5, 0xFFE8E8F0, item(Items.FEATHER),
            Attributes.SAFE_FALL_DISTANCE, 2.0, AttributeModifier.Operation.ADD_VALUE),
    /** ステータスにないので、ダメージを受ける時に{@link AbilityManager}で減らす。 */
    PROTECTION("protection", 5, 0xFFB0B8C8, item(Items.IRON_CHESTPLATE)),
    MINING("mining", 5, 0xFFC89660, item(Items.IRON_PICKAXE),
            Attributes.BLOCK_BREAK_SPEED, 0.15, AttributeModifier.Operation.ADD_MULTIPLIED_BASE),
    NIGHT_VISION("night_vision", 0xFF6C7CFF, potion(Potions.NIGHT_VISION), MobEffects.NIGHT_VISION),
    FIRE_RESISTANCE("fire_resistance", 0xFFFF9A3C, potion(Potions.FIRE_RESISTANCE), MobEffects.FIRE_RESISTANCE),
    WATER_BREATHING("water_breathing", 0xFF4AD6C8, potion(Potions.WATER_BREATHING), MobEffects.WATER_BREATHING),
    // ここから下は{@link CombatAbilities}で処理する
    FIRE_ARROW("fire_arrow", 1, 0xFFFF7A1A, item(Items.FIRE_CHARGE)),
    POISON_ARROW("poison_arrow", 3, 0xFF6FBF3F, tippedArrow(Potions.POISON)),
    SLOWNESS_ARROW("slowness_arrow", 3, 0xFF8AA0C0, tippedArrow(Potions.SLOWNESS)),
    MULTISHOT("multishot", 2, 0xFFD0A0FF, item(Items.CROSSBOW)),
    VAMPIRISM("vampirism", 3, 0xFFD03048, item(Items.GHAST_TEAR)),
    THORNS("thorns", 3, 0xFF3FA050, item(Items.CACTUS));

    public static final Codec<Ability> CODEC = StringRepresentable.fromEnum(Ability::values);
    public static final StreamCodec<ByteBuf, Ability> STREAM_CODEC = ByteBufCodecs.idMapper(
            ByIdMap.continuous(Ability::ordinal, values(), ByIdMap.OutOfBoundsStrategy.ZERO), Ability::ordinal);

    private final String id;
    private final int maxLevel;
    private final int color;
    private final Supplier<ItemStack> icon;
    private final @Nullable Holder<Attribute> attribute;
    private final double amountPerLevel;
    private final AttributeModifier.@Nullable Operation operation;
    private final @Nullable Holder<MobEffect> effect;

    /** ステータスを上げる能力。 */
    Ability(String id, int maxLevel, int color, Supplier<ItemStack> icon,
            Holder<Attribute> attribute, double amountPerLevel, AttributeModifier.Operation operation) {
        this(id, maxLevel, color, icon, attribute, amountPerLevel, operation, null);
    }

    /** 状態効果が常に付く能力。段階は1だけ。 */
    Ability(String id, int color, Supplier<ItemStack> icon, Holder<MobEffect> effect) {
        this(id, 1, color, icon, null, 0, null, effect);
    }

    /** 個別の処理で効果を出す能力。 */
    Ability(String id, int maxLevel, int color, Supplier<ItemStack> icon) {
        this(id, maxLevel, color, icon, null, 0, null, null);
    }

    Ability(String id, int maxLevel, int color, Supplier<ItemStack> icon, @Nullable Holder<Attribute> attribute,
            double amountPerLevel, AttributeModifier.@Nullable Operation operation, @Nullable Holder<MobEffect> effect) {
        this.id = id;
        this.maxLevel = maxLevel;
        this.color = color;
        this.icon = icon;
        this.attribute = attribute;
        this.amountPerLevel = amountPerLevel;
        this.operation = operation;
        this.effect = effect;
    }

    private static Supplier<ItemStack> potion(Holder<Potion> potion) {
        return () -> PotionContents.createItemStack(Items.POTION, potion);
    }

    private static Supplier<ItemStack> tippedArrow(Holder<Potion> potion) {
        return () -> PotionContents.createItemStack(Items.TIPPED_ARROW, potion);
    }

    private static Supplier<ItemStack> item(Item item) {
        return () -> new ItemStack(item);
    }

    /** 設定ファイルの初期値。実際の上限は{@link Config#maxLevel}を使う。 */
    public int maxLevel() {
        return maxLevel;
    }

    /** 設定ファイルで指定できる上限の最大値。壊れた強さにならない範囲にする。 */
    public int levelLimit() {
        return switch (this) {
            case FIRE_ARROW, NIGHT_VISION, FIRE_RESISTANCE, WATER_BREATHING -> 1;
            case MULTISHOT -> 5;
            case SLOWNESS_ARROW -> 6;
            case LEAPING, POISON_ARROW, VAMPIRISM, THORNS -> 10;
            case VITALITY -> 40;
            default -> 20;
        };
    }

    public Rarity defaultRarity() {
        return switch (this) {
            case MULTISHOT, VAMPIRISM, FIRE_RESISTANCE -> Rarity.EPIC;
            case PROTECTION, NIGHT_VISION, FIRE_ARROW, POISON_ARROW, SLOWNESS_ARROW, THORNS -> Rarity.RARE;
            default -> Rarity.COMMON;
        };
    }

    /** カードの色（ARGB）。 */
    public int color() {
        return color;
    }

    /** カードに描くアイコン。参考元のポーションや道具を使う。 */
    public ItemStack icon() {
        return icon.get();
    }

    /** ステータスを上げる能力でなければnull。 */
    public @Nullable Holder<Attribute> attribute() {
        return attribute;
    }

    /** 状態効果が付く能力でなければnull。 */
    public @Nullable Holder<MobEffect> effect() {
        return effect;
    }

    public Identifier modifierId() {
        return Identifier.fromNamespaceAndPath(LevelUpAbilities.MOD_ID, id);
    }

    public AttributeModifier modifier(int level) {
        return new AttributeModifier(modifierId(), amountPerLevel * level, operation);
    }

    public Component displayName() {
        return Component.translatable("ability." + LevelUpAbilities.MOD_ID + "." + id);
    }

    public Component description() {
        return Component.translatable("ability." + LevelUpAbilities.MOD_ID + "." + id + ".desc");
    }

    @Override
    public String getSerializedName() {
        return id;
    }
}
