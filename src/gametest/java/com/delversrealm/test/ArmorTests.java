package com.delversrealm.test;

import com.delversrealm.companion.CompanionEntity;
import com.delversrealm.companion.CompanionJob;
import com.delversrealm.item.ArmorSet;
import com.delversrealm.item.ModItems;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.equipment.ArmorType;
import net.minecraft.core.registries.Registries;

/** Phase 8: the armour of the dungeons. */
public class ArmorTests {
	@GameTest(maxTicks = 40)
	public void theVerdantSetProtectsLikeDiamond(GameTestHelper ctx) {
		EquipmentTests.floor(ctx);
		Mob royal = PerkTests.husk(ctx, 2, 2, 20);
		Mob diamond = PerkTests.husk(ctx, 5, 5, 20);
		for (ArmorType piece : ArmorSet.VERDANT_KING.pieces()) {
			royal.setItemSlot(piece.getSlot(), new ItemStack(ArmorSet.VERDANT_KING.get(piece)));
		}
		diamond.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.DIAMOND_HELMET));
		diamond.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.DIAMOND_CHESTPLATE));
		diamond.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.DIAMOND_LEGGINGS));
		diamond.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.DIAMOND_BOOTS));
		ctx.runAfterDelay(5, () -> {
			ctx.assertTrue(royal.getArmorValue() == 22, "2 of its own and 20: " + royal.getArmorValue());
			ctx.assertTrue(royal.getArmorValue() == diamond.getArmorValue(), "armour of diamond: " + diamond.getArmorValue());
			ctx.assertTrue(royal.getAttributeValue(Attributes.ARMOR_TOUGHNESS) == 8.0, "toughness: " + royal.getAttributeValue(Attributes.ARMOR_TOUGHNESS));
			ctx.succeed();
		});
	}

	@GameTest
	public void everyPieceFitsItsPlaceAndCanBeEnchantedAndRepaired(GameTestHelper ctx) {
		var enchantments = ctx.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
		for (ArmorSet set : ArmorSet.values()) {
			ctx.assertTrue(set.items().size() == 4, "four pieces of " + set);
			for (ArmorType piece : set.pieces()) {
				ItemStack stack = new ItemStack(set.get(piece));
				ctx.assertTrue(ArmorSet.of(stack) == set, "belongs to " + set);
				for (var enchantment : java.util.List.of(Enchantments.PROTECTION, Enchantments.UNBREAKING, Enchantments.MENDING, Enchantments.BINDING_CURSE)) {
					ctx.assertTrue(enchantments.getOrThrow(enchantment).value().canEnchant(stack), enchantment + " on " + stack);
				}
				ctx.assertTrue(enchantments.getOrThrow(Enchantments.FEATHER_FALLING).value().canEnchant(stack) == (piece == ArmorType.BOOTS), "feather falling on boots only");
				ctx.assertTrue(!stack.is(ItemTags.TRIMMABLE_ARMOR), "a trim would not be seen");
			}
		}
		ctx.assertTrue(new ItemStack(ArmorSet.VERDANT_KING.get(ArmorType.BOOTS)).isValidRepairItem(new ItemStack(ModItems.MOSSY_SHARD)), "repaired with what the ruins leave");
		ctx.assertTrue(ArmorSet.of(ItemStack.EMPTY) == null, "nothing is no armour");
		ctx.succeed();
	}

	@GameTest(maxTicks = 40)
	public void companionsMayWearIt(GameTestHelper ctx) {
		EquipmentTests.floor(ctx);
		ServerPlayer player = EquipmentTests.owner(ctx);
		CompanionEntity companion = PerkTests.companion(ctx, player, CompanionJob.WARRIOR, 1, 3, 3);
		double before = companion.getArmorValue();
		ItemStack chest = new ItemStack(ArmorSet.VERDANT_KING.get(ArmorType.CHESTPLATE));
		ctx.assertTrue(companion.canWear(EquipmentSlot.CHEST, chest) && !companion.canWear(EquipmentSlot.HEAD, chest), "in its place alone");
		companion.setItemSlot(EquipmentSlot.CHEST, chest);
		ctx.runAfterDelay(5, () -> {
			ctx.assertTrue(companion.getArmorValue() == before + 8, "it protects her: " + companion.getArmorValue());
			player.discard();
			ctx.succeed();
		});
	}
}
