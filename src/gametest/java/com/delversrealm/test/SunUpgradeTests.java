package com.delversrealm.test;

import com.delversrealm.item.ArmorSet;
import com.delversrealm.item.ModItems;
import com.delversrealm.storage.ModComponents;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.equipment.ArmorType;

/** What sun shards make of the arms and armour of the Sand King and the Mist Hunter. */
public class SunUpgradeTests {
	/** Crafts on a table: the piece in the middle and shards in the other places marked S. */
	private static ItemStack craft(GameTestHelper ctx, ItemStack piece, String pattern) {
		List<ItemStack> grid = new ArrayList<>();
		for (char place : pattern.toCharArray()) {
			grid.add(place == 'S' ? new ItemStack(ModItems.SUN_SHARD) : place == 'A' ? piece.copy() : ItemStack.EMPTY);
		}
		CraftingInput input = CraftingInput.of(3, 3, grid);
		return ctx.getLevel().recipeAccess().getRecipeFor(RecipeType.CRAFTING, input, ctx.getLevel()).map(r -> r.value().assemble(input)).orElse(ItemStack.EMPTY);
	}

	private static double give(ItemStack stack, net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> attribute, double base, EquipmentSlot slot) {
		return stack.getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY).compute(attribute, base, slot);
	}

	@GameTest
	public void theTwoWeaponsDealAFifthMore(GameTestHelper ctx) {
		for (Item item : new Item[] {ModItems.SAND_KING_TWINBLADES, ModItems.MIST_LONGBOW}) {
			ItemStack worn = new ItemStack(item);
			worn.setDamageValue(123);
			worn.set(DataComponents.CUSTOM_NAME, Component.literal("mine"));
			double before = give(worn, Attributes.ATTACK_DAMAGE, 1.0, EquipmentSlot.MAINHAND);
			ItemStack made = craft(ctx, worn, "SSSSASSSS");
			ctx.assertTrue(made.is(item) && made.has(ModComponents.SUNLIT), "upgraded: " + made);
			ctx.assertTrue(made.getDamageValue() == 123 && made.getHoverName().getString().equals("mine"), "it is still the same one");
			double after = give(made, Attributes.ATTACK_DAMAGE, 1.0, EquipmentSlot.MAINHAND);
			ctx.assertTrue(Math.abs(after - before * 1.2) < 0.001, "a fifth more: " + before + " -> " + after);
			ctx.assertTrue(give(made, Attributes.ATTACK_SPEED, 4.0, EquipmentSlot.MAINHAND) == give(worn, Attributes.ATTACK_SPEED, 4.0, EquipmentSlot.MAINHAND), "as fast");
			ctx.assertTrue(craft(ctx, made, "SSSSASSSS").isEmpty(), "only once");
		}
		ctx.succeed();
	}

	@GameTest
	public void everyPieceOfTheTwoSetsGainsAPoint(GameTestHelper ctx) {
		String[] patterns = {" S SAS   ", "SSSSAS S ", " S SAS S ", " S SAS   "};
		ArmorType[] pieces = {ArmorType.HELMET, ArmorType.CHESTPLATE, ArmorType.LEGGINGS, ArmorType.BOOTS};
		for (ArmorSet set : new ArmorSet[] {ArmorSet.SAND_KING, ArmorSet.MIST}) {
			for (int i = 0; i < pieces.length; i++) {
				ItemStack plain = new ItemStack(set.get(pieces[i]));
				EquipmentSlot slot = pieces[i].getSlot();
				ItemStack made = craft(ctx, plain, patterns[i]);
				ctx.assertTrue(made.is(set.get(pieces[i])) && made.has(ModComponents.SUNLIT), set + " " + pieces[i] + " upgraded: " + made);
				ctx.assertTrue(ArmorSet.of(made) == set, "still of its set");
				for (var attribute : List.of(Attributes.ARMOR, Attributes.ARMOR_TOUGHNESS)) {
					ctx.assertTrue(give(made, attribute, 0.0, slot) == give(plain, attribute, 0.0, slot) + 1.0, set + " " + pieces[i] + " gains a point");
				}
				ctx.assertTrue(give(made, Attributes.KNOCKBACK_RESISTANCE, 0.0, slot) == give(plain, Attributes.KNOCKBACK_RESISTANCE, 0.0, slot), "holds as before");
				ctx.assertTrue(craft(ctx, made, patterns[i]).isEmpty(), "only once");
			}
		}
		ctx.succeed();
	}

	/** The sets of the abyss stay ahead of whatever sun shards make of the two below them. */
	@GameTest
	public void theAbyssStaysAhead(GameTestHelper ctx) {
		String[] patterns = {" S SAS   ", "SSSSAS S ", " S SAS S ", " S SAS   "};
		ArmorType[] pieces = {ArmorType.HELMET, ArmorType.CHESTPLATE, ArmorType.LEGGINGS, ArmorType.BOOTS};
		for (var attribute : List.of(Attributes.ARMOR, Attributes.ARMOR_TOUGHNESS, Attributes.KNOCKBACK_RESISTANCE)) {
			for (ArmorSet abyss : new ArmorSet[] {ArmorSet.WITHERED_KING, ArmorSet.SOULFIRE}) {
				for (ArmorSet set : new ArmorSet[] {ArmorSet.SAND_KING, ArmorSet.MIST}) {
					double theirs = 0.0;
					double sunlit = 0.0;
					for (int i = 0; i < pieces.length; i++) {
						theirs += give(new ItemStack(abyss.get(pieces[i])), attribute, 0.0, pieces[i].getSlot());
						sunlit += give(craft(ctx, new ItemStack(set.get(pieces[i])), patterns[i]), attribute, 0.0, pieces[i].getSlot());
					}
					ctx.assertTrue(theirs > sunlit, abyss + " over sunlit " + set + ": " + theirs + " to " + sunlit);
				}
			}
		}
		ctx.succeed();
	}
}
