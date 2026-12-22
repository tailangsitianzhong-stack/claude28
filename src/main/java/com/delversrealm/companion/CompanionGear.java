package com.delversrealm.companion;

import java.util.function.Predicate;
import java.util.function.ToDoubleFunction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.component.Consumable;
import net.minecraft.world.level.block.Blocks;

/** Things a companion does with its backpack on its own: pick the right tool, and eat when hurt. */
public final class CompanionGear {
	/** Ticks between checks (the work itself is cheap, but there is no need to run it every tick). */
	public static final int INTERVAL = 10;
	/** Eats when at or below this share of the maximum health. */
	public static final float EAT_BELOW = 0.5f;

	private CompanionGear() {}

	public static void tick(CompanionEntity c) {
		LivingEntity target = c.getTarget();
		if (target != null && target.isAlive()) {
			equipBest(c, CompanionGear::isWeapon, CompanionGear::attackDamage);
		} else if (c.getMode() == CompanionMode.MINE) {
			equipBest(c, stack -> stack.is(ItemTags.PICKAXES), stack -> stack.getDestroySpeed(Blocks.STONE.defaultBlockState()));
		}
		if (c.tickCount % (INTERVAL * 6) == 0) {
			eatIfHurt(c);
		}
	}

	public static boolean isWeapon(ItemStack stack) {
		return stack.is(ItemTags.SWORDS) || stack.is(ItemTags.AXES);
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

	/**
	 * Swaps the main hand with the best matching item from the backpack when that beats what is held now.
	 * The old main-hand item takes the backpack slot, so the swap always fits.
	 */
	public static boolean equipBest(CompanionEntity c, Predicate<ItemStack> wanted, ToDoubleFunction<ItemStack> score) {
		ItemStack held = c.getMainHandItem();
		double bestScore = wanted.test(held) ? score.applyAsDouble(held) : -1.0;
		int bestSlot = -1;
		for (int i = 0; i < c.getBackpack().getContainerSize(); i++) {
			ItemStack candidate = c.getBackpack().getItem(i);
			if (!candidate.isEmpty() && wanted.test(candidate)) {
				double s = score.applyAsDouble(candidate);
				if (s > bestScore + 1e-6) {
					bestScore = s;
					bestSlot = i;
				}
			}
		}
		if (bestSlot < 0) {
			return false;
		}
		ItemStack chosen = c.getBackpack().getItem(bestSlot);
		c.getBackpack().setItem(bestSlot, held.copy());
		c.setItemSlot(EquipmentSlot.MAINHAND, chosen);
		return true;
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
