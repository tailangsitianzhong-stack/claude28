package com.delversrealm.test;

import com.delversrealm.block.ModBlocks;
import com.delversrealm.item.ArmorSet;
import com.delversrealm.item.ModItems;
import com.delversrealm.item.InfusionMenu;
import com.delversrealm.item.Infusion;
import com.delversrealm.storage.ModComponents;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.equipment.ArmorType;

/** The altars of the sun and of the abyss, and what the shards and souls poured on them make of the arms and armour of those four sets. */
public class SunUpgradeTests {
	private static final ArmorType[] PIECES = {ArmorType.HELMET, ArmorType.CHESTPLATE, ArmorType.LEGGINGS, ArmorType.BOOTS};
	private static final int[] COSTS = {3, 6, 4, 3};

	private static double give(ItemStack stack, Holder<Attribute> attribute, double base, EquipmentSlot slot) {
		return stack.getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY).compute(attribute, base, slot);
	}

	private static ItemStack filled(Item item) {
		ItemStack stack = new ItemStack(item);
		while (Infusion.pour(stack)) {
		}
		return stack;
	}

	@GameTest
	public void theWeaponsGrowWithEveryShardAndMostWithTheLast(GameTestHelper ctx) {
		for (Item item : new Item[] {ModItems.SAND_KING_TWINBLADES, ModItems.MIST_LONGBOW, ModItems.WITHERED_KING_AXE, ModItems.SOULFIRE_STAFF}) {
			ItemStack weapon = new ItemStack(item);
			var mark = Infusion.of(weapon) == Infusion.SUN ? ModComponents.SUNLIT : ModComponents.ABYSSAL;
			weapon.setDamageValue(123);
			weapon.set(DataComponents.CUSTOM_NAME, Component.literal("mine"));
			double before = give(weapon, Attributes.ATTACK_DAMAGE, 1.0, EquipmentSlot.MAINHAND);
			double speed = give(weapon, Attributes.ATTACK_SPEED, 4.0, EquipmentSlot.MAINHAND);
			ctx.assertTrue(Infusion.cost(weapon) == 8, "eight shards");
			double last = before;
			for (int shard = 1; shard < 8; shard++) {
				ctx.assertTrue(Infusion.pour(weapon) && Infusion.power(weapon) == shard && !weapon.has(mark), "shard " + shard);
				double now = give(weapon, Attributes.ATTACK_DAMAGE, 1.0, EquipmentSlot.MAINHAND);
				ctx.assertTrue(now > last && now - last < before * 0.02, "a little more: " + last + " -> " + now);
				last = now;
			}
			ctx.assertTrue(last < before * 1.08, "not much before it is full: " + last);
			ctx.assertTrue(Infusion.pour(weapon) && weapon.has(mark) && !weapon.has(ModComponents.INFUSED_POWER), "full");
			double full = give(weapon, Attributes.ATTACK_DAMAGE, 1.0, EquipmentSlot.MAINHAND);
			ctx.assertTrue(Math.abs(full - before * 1.2) < 0.001 && full - last > before * 0.12, "a great step at the end: " + last + " -> " + full);
			ctx.assertTrue(give(weapon, Attributes.ATTACK_SPEED, 4.0, EquipmentSlot.MAINHAND) == speed, "as fast");
			ctx.assertTrue(weapon.is(item) && weapon.getDamageValue() == 123 && weapon.getHoverName().getString().equals("mine"), "still the same one");
			ctx.assertTrue(!Infusion.pour(weapon) && Infusion.power(weapon) == 8, "takes no more");
		}
		ctx.succeed();
	}

	@GameTest
	public void everyPieceOfTheFourSetsGainsAPointWhenFull(GameTestHelper ctx) {
		for (ArmorSet set : new ArmorSet[] {ArmorSet.SAND_KING, ArmorSet.MIST, ArmorSet.WITHERED_KING, ArmorSet.SOULFIRE}) {
			for (int i = 0; i < PIECES.length; i++) {
				EquipmentSlot slot = PIECES[i].getSlot();
				ItemStack plain = new ItemStack(set.get(PIECES[i]));
				ItemStack half = plain.copy();
				ctx.assertTrue(Infusion.cost(half) == COSTS[i], set + " " + PIECES[i] + " costs " + Infusion.cost(half));
				Infusion.pour(half);
				ItemStack full = filled(set.get(PIECES[i]));
				ctx.assertTrue(full.has(set == ArmorSet.SAND_KING || set == ArmorSet.MIST ? ModComponents.SUNLIT : ModComponents.ABYSSAL) && ArmorSet.of(full) == set, "still of its set");
				for (var attribute : List.of(Attributes.ARMOR, Attributes.ARMOR_TOUGHNESS)) {
					double was = give(plain, attribute, 0.0, slot);
					double between = give(half, attribute, 0.0, slot);
					ctx.assertTrue(between > was && between < was + 0.5, set + " " + PIECES[i] + " gains a little: " + was + " -> " + between);
					ctx.assertTrue(Math.abs(give(full, attribute, 0.0, slot) - was - 1.0) < 0.001, set + " " + PIECES[i] + " gains a point");
				}
				ctx.assertTrue(give(full, Attributes.KNOCKBACK_RESISTANCE, 0.0, slot) == give(plain, Attributes.KNOCKBACK_RESISTANCE, 0.0, slot), "holds as before");
			}
		}
		ctx.assertTrue(Infusion.cost(new ItemStack(Items.DIAMOND_SWORD)) == 0 && Infusion.cost(new ItemStack(ModItems.THUNDER_SWORD)) == 0
				&& !Infusion.pour(new ItemStack(Items.NETHERITE_HELMET)), "nothing else takes shards");
		ctx.succeed();
	}

	/** The sets of the abyss stay ahead of whatever sun shards make of the two below them. */
	@GameTest
	public void theAbyssStaysAhead(GameTestHelper ctx) {
		for (var attribute : List.of(Attributes.ARMOR, Attributes.ARMOR_TOUGHNESS, Attributes.KNOCKBACK_RESISTANCE)) {
			for (ArmorSet abyss : new ArmorSet[] {ArmorSet.WITHERED_KING, ArmorSet.SOULFIRE}) {
				for (ArmorSet set : new ArmorSet[] {ArmorSet.SAND_KING, ArmorSet.MIST}) {
					double theirs = 0.0;
					double sunlit = 0.0;
					for (ArmorType piece : PIECES) {
						theirs += give(new ItemStack(abyss.get(piece)), attribute, 0.0, piece.getSlot());
						sunlit += give(filled(set.get(piece)), attribute, 0.0, piece.getSlot());
					}
					ctx.assertTrue(theirs > sunlit, abyss + " over sunlit " + set + ": " + theirs + " to " + sunlit);
				}
			}
		}
		ctx.succeed();
	}

	@GameTest
	public void theAltarPoursThePlayersShardsOneAtATime(GameTestHelper ctx) {
		EquipmentTests.floor(ctx);
		BlockPos at = new BlockPos(2, 1, 2);
		ctx.setBlock(at, ModBlocks.SUN_ALTAR);
		ServerPlayer player = EquipmentTests.owner(ctx);
		BlockPos abs = ctx.absolutePos(at);
		player.snapTo(abs.getX() + 1.5, abs.getY(), abs.getZ() + 0.5, 0.0f, 0.0f);
		InfusionMenu menu = new InfusionMenu(1, player.getInventory(), ContainerLevelAccess.create(ctx.getLevel(), abs), Infusion.SUN);
		ctx.assertTrue(menu.stillValid(player), "at the altar");
		ctx.assertTrue(!menu.getSlot(0).mayPlace(new ItemStack(Items.DIAMOND_SWORD)) && menu.getSlot(0).mayPlace(new ItemStack(ModItems.MIST_LONGBOW)), "only what takes shards");

		player.getInventory().setItem(0, new ItemStack(ModItems.MIST_LONGBOW));
		menu.clicked(menu.slots.size() - 9, 0, ContainerInput.QUICK_MOVE, player); // shift-click from the first hotbar slot
		ctx.assertTrue(menu.piece().is(ModItems.MIST_LONGBOW) && player.getInventory().getItem(0).isEmpty(), "on the altar: " + menu.piece());
		ctx.assertTrue(!menu.clickMenuButton(player, InfusionMenu.POUR) && Infusion.power(menu.piece()) == 0, "no shards, nothing");

		player.getInventory().setItem(5, new ItemStack(ModItems.SUN_SHARD, 3));
		for (int i = 0; i < 3; i++) {
			ctx.assertTrue(menu.clickMenuButton(player, InfusionMenu.POUR), "poured");
		}
		ctx.assertTrue(Infusion.power(menu.piece()) == 3 && Infusion.SUN.carried(player) == 0 && !menu.clickMenuButton(player, InfusionMenu.POUR), "one shard a time");
		menu.removed(player);
		ItemStack back = ItemStack.EMPTY;
		for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
			if (player.getInventory().getItem(i).is(ModItems.MIST_LONGBOW)) {
				back = player.getInventory().getItem(i);
			}
		}
		ctx.assertTrue(Infusion.power(back) == 3, "comes back with what it was given");

		// taken up again, it goes on where it was, and takes only what it still lacks
		InfusionMenu again = new InfusionMenu(2, player.getInventory(), ContainerLevelAccess.create(ctx.getLevel(), abs), Infusion.SUN);
		again.getSlot(0).set(back.copy());
		player.getInventory().clearContent();
		player.getInventory().setItem(0, new ItemStack(ModItems.SUN_SHARD, 7));
		int poured = 0;
		while (again.clickMenuButton(player, InfusionMenu.POUR)) {
			poured++;
		}
		ctx.assertTrue(poured == 5 && again.piece().has(ModComponents.SUNLIT) && Infusion.SUN.carried(player) == 2, "full after five more: " + poured);
		ctx.succeed();
	}

	@GameTest
	public void theAltarIsMadeOnACraftingTable(GameTestHelper ctx) {
		List<ItemStack> grid = new ArrayList<>();
		for (char place : " S AGA A ".toCharArray()) {
			grid.add(new ItemStack(place == 'S' ? ModItems.SUN_SHARD : place == 'A' ? ModItems.ANCIENT_SHARD : place == 'G' ? Items.GOLD_BLOCK : Items.AIR));
		}
		CraftingInput input = CraftingInput.of(3, 3, grid);
		ItemStack made = ctx.getLevel().recipeAccess().getRecipeFor(RecipeType.CRAFTING, input, ctx.getLevel()).map(r -> r.value().assemble(input)).orElse(ItemStack.EMPTY);
		ctx.assertTrue(made.is(ModBlocks.SUN_ALTAR.asItem()), "the altar: " + made);
		ctx.succeed();
	}
}
