package com.example.levelupabilities;

import com.mojang.serialization.Codec;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ByIdMap;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;

/** 選べる能力の一覧。idはセーブデータに残るので、後から変えないこと。 */
public enum Ability implements StringRepresentable {
    SWIFTNESS("swiftness", 5, 0xFF7CD4FF, Potions.SWIFTNESS,
            Attributes.MOVEMENT_SPEED, 0.05, AttributeModifier.Operation.ADD_MULTIPLIED_BASE),
    STRENGTH("strength", 5, 0xFFFF6B5E, Potions.STRENGTH,
            Attributes.ATTACK_DAMAGE, 1.0, AttributeModifier.Operation.ADD_VALUE),
    VITALITY("vitality", 10, 0xFFFF8FC7, Potions.HEALING,
            Attributes.MAX_HEALTH, 2.0, AttributeModifier.Operation.ADD_VALUE);

    public static final Codec<Ability> CODEC = StringRepresentable.fromEnum(Ability::values);
    public static final StreamCodec<ByteBuf, Ability> STREAM_CODEC = ByteBufCodecs.idMapper(
            ByIdMap.continuous(Ability::ordinal, values(), ByIdMap.OutOfBoundsStrategy.ZERO), Ability::ordinal);

    private final String id;
    private final int maxLevel;
    private final int color;
    private final Holder<Potion> iconPotion;
    private final Holder<Attribute> attribute;
    private final double amountPerLevel;
    private final AttributeModifier.Operation operation;

    Ability(String id, int maxLevel, int color, Holder<Potion> iconPotion,
            Holder<Attribute> attribute, double amountPerLevel, AttributeModifier.Operation operation) {
        this.id = id;
        this.maxLevel = maxLevel;
        this.color = color;
        this.iconPotion = iconPotion;
        this.attribute = attribute;
        this.amountPerLevel = amountPerLevel;
        this.operation = operation;
    }

    public int maxLevel() {
        return maxLevel;
    }

    /** カードの色（ARGB）。 */
    public int color() {
        return color;
    }

    /** カードに描くアイコン。参考元のポーションを使う。 */
    public ItemStack icon() {
        return PotionContents.createItemStack(Items.POTION, iconPotion);
    }

    public Holder<Attribute> attribute() {
        return attribute;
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
