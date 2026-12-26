package com.delversrealm.companion;

import net.minecraft.core.component.DataComponents;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.component.Consumable;

/** What a companion does with her things on her own: eat when hurt, and hand back what she cannot hold. */
public final class CompanionGear {
	/** Ticks between checks (the work itself is cheap, but there is no need to run it every tick). */
	public static final int INTERVAL = 10;
	/** Eats when at or below this share of the maximum health. */
	public static final float EAT_BELOW = 0.5f;

	private CompanionGear() {}

	public static void tick(CompanionEntity c) {
		c.handBack();
		if (c.tickCount % (INTERVAL * 6) == 0) {
			eatIfHurt(c);
		}
	}

	/** Weapons and tools: companions use only the weapon of their job. */
	public static boolean isWeaponOrTool(ItemStack stack) {
		return stack.has(DataComponents.WEAPON) || stack.has(DataComponents.TOOL) || stack.getItem() instanceof ProjectileWeaponItem;
	}

	public static double attackDamage(ItemStack stack) {
		double[] total = {0};
		stack.forEachModifier(EquipmentSlot.MAINHAND, (attribute, modifier) -> {
			if (attribute.equals(Attributes.ATTACK_DAMAGE) && modifier.operation() == AttributeModifier.Operation.ADD_VALUE) {
				total[0] += modifier.amount();
			}
		});
		return total[0];
	}

	/** Ordinary food: not rare, and eating it has no special effect (golden apples, rotten flesh, suspicious stew...). */
	private static boolean isPlainFood(ItemStack stack) {
		Consumable consumable = stack.get(DataComponents.CONSUMABLE);
		return stack.getRarity() == Rarity.COMMON && (consumable == null || consumable.onConsumeEffects().isEmpty());
	}

	/** Eats the cheapest ordinary food in the backpack (never golden apples and other food with special effects). */
	public static boolean eatIfHurt(CompanionEntity c) {
		if (c.getHealth() > c.getMaxHealth() * EAT_BELOW) {
			return false;
		}
		int bestSlot = -1;
		int bestNutrition = Integer.MAX_VALUE;
		for (int i = 0; i < c.getBackpack().getContainerSize(); i++) {
			ItemStack stack = c.getBackpack().getItem(i);
			FoodProperties food = stack.get(DataComponents.FOOD);
			if (food != null && isPlainFood(stack) && !stack.has(DataComponents.USE_REMAINDER)
					&& food.nutrition() < bestNutrition) {
				bestNutrition = food.nutrition();
				bestSlot = i;
			}
		}
		if (bestSlot < 0) {
			return false;
		}
		c.getBackpack().getItem(bestSlot).shrink(1);
		c.getBackpack().setChanged();
		c.heal(Math.max(2.0f, bestNutrition * 2.0f));
		c.playSound(SoundEvents.GENERIC_EAT.value(), 0.8f, 1.0f);
		return true;
	}
}
