package com.delversrealm.item;

import com.delversrealm.DelversRealm;
import com.delversrealm.companion.CompanionEntity;
import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.component.ItemAttributeModifiers;

/** What the crown of the Abyssal Kingdom does: as good as a netherite helmet, more health, and stronger companions. */
public final class AbyssCrown {
	private static final double RANGE = 24.0;
	private static final int REFRESH = 40;

	private AbyssCrown() {}

	static Item.Properties properties(Item.Properties props) {
		ItemAttributeModifiers.Builder modifiers = ItemAttributeModifiers.builder();
		add(modifiers, Attributes.ARMOR, 3.0);
		add(modifiers, Attributes.ARMOR_TOUGHNESS, 3.0);
		add(modifiers, Attributes.KNOCKBACK_RESISTANCE, 0.1);
		add(modifiers, Attributes.MAX_HEALTH, 8.0);
		return props.equippable(EquipmentSlot.HEAD).attributes(modifiers.build()).enchantable(15);
	}

	private static void add(ItemAttributeModifiers.Builder modifiers, Holder<Attribute> attribute, double amount) {
		modifiers.add(attribute, new AttributeModifier(DelversRealm.id("abyss_crown"), amount, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.HEAD);
	}

	/** Called every tick of a companion on the server. */
	public static void encourage(CompanionEntity companion) {
		if (companion.tickCount % REFRESH != 0) {
			return;
		}
		LivingEntity owner = companion.getOwner();
		if (owner != null && owner.isAlive() && owner.level() == companion.level() && owner.distanceTo(companion) <= RANGE
				&& owner.getItemBySlot(EquipmentSlot.HEAD).is(ModItems.ABYSS_CROWN)) {
			companion.addEffect(new MobEffectInstance(MobEffects.STRENGTH, REFRESH * 2 + 10, 0, true, false));
			companion.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, REFRESH * 2 + 10, 0, true, false));
		}
	}
}
