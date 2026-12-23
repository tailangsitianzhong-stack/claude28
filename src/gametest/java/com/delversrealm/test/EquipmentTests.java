package com.delversrealm.test;

import com.delversrealm.companion.CompanionCommand;
import com.delversrealm.companion.CompanionCommands;
import com.delversrealm.companion.CompanionEntity;
import com.delversrealm.companion.CompanionMenu;
import com.delversrealm.companion.ModEntities;
import com.delversrealm.item.ModItems;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;

/** Phase 2-6: companion armour, off hand, backpack and the equipment screen. */
public class EquipmentTests {
	static void floor(GameTestHelper ctx) {
		for (int x = 0; x < 8; x++) {
			for (int z = 0; z < 8; z++) {
				ctx.setBlock(x, 0, z, Blocks.STONE);
			}
		}
	}

	static ServerPlayer owner(GameTestHelper ctx) {
		ServerPlayer player = ctx.makeMockServerPlayerInLevel();
		player.setGameMode(GameType.SURVIVAL);
		player.getInventory().clearContent(); // without the guide book of a new player, the hand is empty
		BlockPos abs = ctx.absolutePos(new BlockPos(1, 1, 1));
		player.snapTo(abs.getX() + 0.5, abs.getY(), abs.getZ() + 0.5, 0.0f, 0.0f);
		return player;
	}

	static CompanionEntity companion(GameTestHelper ctx, ServerPlayer owner) {
		CompanionEntity c = ModEntities.COMPANION.create(ctx.getLevel(), EntitySpawnReason.MOB_SUMMONED);
		BlockPos abs = ctx.absolutePos(new BlockPos(3, 1, 3));
		c.snapTo(abs.getX() + 0.5, abs.getY(), abs.getZ() + 0.5, 0.0f, 0.0f);
		c.recruit(owner);
		ctx.getLevel().addFreshEntity(c);
		return c;
	}

	static void hold(ServerPlayer player, Item item) {
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item));
	}

	private static int count(ServerPlayer player, Item item) {
		int n = 0;
		for (ItemStack s : player.getInventory().getNonEquipmentItems()) {
			if (s.is(item)) {
				n += s.getCount();
			}
		}
		return n;
	}

	@GameTest
	public void armourIsWornInTheMatchingSlot(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer player = owner(ctx);
		CompanionEntity c = companion(ctx, player);
		double before = c.getAttributeValue(Attributes.ARMOR);
		hold(player, Items.DIAMOND_HELMET);
		c.mobInteract(player, InteractionHand.MAIN_HAND);
		ctx.assertTrue(c.getItemBySlot(EquipmentSlot.HEAD).is(Items.DIAMOND_HELMET), "helmet goes on the head");
		ctx.assertTrue(c.getMainHandItem().isEmpty(), "armour must not end up in the hand");
		hold(player, Items.IRON_BOOTS);
		c.mobInteract(player, InteractionHand.MAIN_HAND);
		ctx.assertTrue(c.getItemBySlot(EquipmentSlot.FEET).is(Items.IRON_BOOTS), "boots go on the feet");
		// A better helmet swaps the old one back to the player.
		hold(player, Items.NETHERITE_HELMET);
		c.mobInteract(player, InteractionHand.MAIN_HAND);
		ctx.assertTrue(c.getItemBySlot(EquipmentSlot.HEAD).is(Items.NETHERITE_HELMET), "new helmet worn");
		ctx.assertTrue(count(player, Items.DIAMOND_HELMET) == 1, "old helmet returned");
		ctx.runAfterDelay(3, () -> { // equipment attribute modifiers are applied on the next tick
			ctx.assertTrue(c.getAttributeValue(Attributes.ARMOR) >= before + 5, "armour raises the companion's armour value: " + c.getAttributeValue(Attributes.ARMOR));
			ctx.succeed();
		});
	}

	@GameTest
	public void shieldGoesToTheOffHand(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer player = owner(ctx);
		CompanionEntity c = companion(ctx, player);
		hold(player, Items.SHIELD);
		c.mobInteract(player, InteractionHand.MAIN_HAND);
		ctx.assertTrue(c.getOffhandItem().is(Items.SHIELD), "shield in the off hand");
		ctx.assertTrue(c.getMainHandItem().isEmpty(), "main hand stays free");
		ctx.succeed();
	}

	@GameTest
	public void sneakingOpensTheEquipmentMenu(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer player = owner(ctx);
		CompanionEntity c = companion(ctx, player);
		player.setShiftKeyDown(true);
		c.mobInteract(player, InteractionHand.MAIN_HAND);
		ctx.assertTrue(player.containerMenu instanceof CompanionMenu menu && menu.companion() == c, "menu opened for this companion");
		ctx.assertTrue(player.containerMenu.slots.size() == CompanionMenu.MENU_SIZE + 36, "5 equipment + 9 bag + 36 inventory slots, got " + player.containerMenu.slots.size());
		ctx.succeed();
	}

	@GameTest
	public void menuSlotsOnlyTakeMatchingEquipment(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer player = owner(ctx);
		CompanionEntity c = companion(ctx, player);
		CompanionMenu menu = new CompanionMenu(1, player.getInventory(), c);
		ctx.assertTrue(menu.getSlot(0).mayPlace(new ItemStack(Items.IRON_HELMET)), "head accepts a helmet");
		ctx.assertTrue(!menu.getSlot(0).mayPlace(new ItemStack(Items.IRON_BOOTS)), "head rejects boots");
		ctx.assertTrue(!menu.getSlot(3).mayPlace(new ItemStack(Items.IRON_CHESTPLATE)), "feet reject a chestplate");
		ctx.assertTrue(menu.getSlot(4).mayPlace(new ItemStack(Items.SHIELD)), "the other hand takes a shield");
		ctx.assertTrue(!menu.getSlot(4).mayPlace(new ItemStack(Items.DIAMOND_SWORD)), "but no weapon");
		ctx.assertTrue(!menu.getSlot(CompanionMenu.BACKPACK_START).mayPlace(new ItemStack(Items.DIAMOND_SWORD)), "the bag takes no weapon either");
		ctx.assertTrue(!menu.getSlot(4).mayPlace(new ItemStack(ModItems.EMPTY_CONTRACT)), "contracts are never equipment");
		ctx.assertTrue(CompanionMenu.MENU_SIZE == 14, "one row for the bag");
		ctx.succeed();
	}

	@GameTest
	public void shiftClickMovesItemsBetweenPlayerAndCompanion(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer player = owner(ctx);
		CompanionEntity c = companion(ctx, player);
		player.getInventory().add(new ItemStack(Items.IRON_CHESTPLATE));
		player.getInventory().add(new ItemStack(Items.COBBLESTONE, 10));
		CompanionMenu menu = new CompanionMenu(1, player.getInventory(), c);
		for (int i = CompanionMenu.MENU_SIZE; i < menu.slots.size(); i++) {
			var slot = menu.getSlot(i);
			if (slot.getItem().is(Items.IRON_CHESTPLATE) || slot.getItem().is(Items.COBBLESTONE)) {
				menu.quickMoveStack(player, i);
			}
		}
		ctx.assertTrue(c.getItemBySlot(EquipmentSlot.CHEST).is(Items.IRON_CHESTPLATE), "chestplate shift-clicks onto the chest slot");
		ctx.assertTrue(c.getBackpack().countItem(Items.COBBLESTONE) == 10, "other items go to the backpack");
		ctx.assertTrue(count(player, Items.COBBLESTONE) == 0, "and leave the player's inventory");
		// ...and back again.
		menu.quickMoveStack(player, 1);
		ctx.assertTrue(c.getItemBySlot(EquipmentSlot.CHEST).isEmpty() && count(player, Items.IRON_CHESTPLATE) == 1, "chestplate returns to the player");
		ctx.succeed();
	}

	@GameTest
	public void backpackAndArmourSurviveSaveAndSealing(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer player = owner(ctx);
		CompanionEntity c = companion(ctx, player);
		c.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
		c.getBackpack().addItem(new ItemStack(Items.DIAMOND, 5));
		TagValueOutput out = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, ctx.getLevel().registryAccess());
		c.saveWithoutId(out);
		CompanionEntity copy = ModEntities.COMPANION.create(ctx.getLevel(), EntitySpawnReason.LOAD);
		copy.load(TagValueInput.create(ProblemReporter.DISCARDING, ctx.getLevel().registryAccess(), out.buildResult()));
		ctx.assertTrue(copy.getItemBySlot(EquipmentSlot.CHEST).is(Items.IRON_CHESTPLATE), "armour persists");
		ctx.assertTrue(copy.getBackpack().countItem(Items.DIAMOND) == 5, "backpack persists");
		ctx.succeed();
	}

	@GameTest
	public void fullPocketsFillTheBackpackBeforeDropping(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer player = owner(ctx);
		CompanionEntity c = companion(ctx, player);
		for (int i = 0; i < player.getInventory().getNonEquipmentItems().size(); i++) {
			player.getInventory().setItem(i, new ItemStack(Items.DIRT, 64)); // nothing else fits
		}
		c.deliver(ctx.getLevel(), new ItemStack(Items.DIAMOND, 3));
		ctx.assertTrue(c.getBackpack().countItem(Items.DIAMOND) == 3, "loot goes into the backpack");
		ctx.assertTrue(ctx.getLevel().getEntitiesOfClass(ItemEntity.class, c.getBoundingBox().inflate(3)).isEmpty(), "nothing dropped on the floor");
		ctx.succeed();
	}

	@GameTest
	public void deathDropsGearAndBackpack(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer player = owner(ctx);
		CompanionEntity c = companion(ctx, player);
		c.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.DIAMOND_HELMET));
		c.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD));
		c.getBackpack().addItem(new ItemStack(Items.GOLD_INGOT, 7));
		c.hurtServer(ctx.getLevel(), ctx.getLevel().damageSources().genericKill(), 1000.0f);
		ctx.runAfterDelay(2, () -> {
			int helmets = 0, shields = 0, gold = 0;
			for (ItemEntity item : ctx.getLevel().getEntitiesOfClass(ItemEntity.class, c.getBoundingBox().inflate(6))) {
				ItemStack s = item.getItem();
				helmets += s.is(Items.DIAMOND_HELMET) ? 1 : 0;
				shields += s.is(Items.SHIELD) ? 1 : 0;
				gold += s.is(Items.GOLD_INGOT) ? s.getCount() : 0;
			}
			ctx.assertTrue(helmets == 1 && shields == 1, "all worn gear drops: helmet=" + helmets + " shield=" + shields);
			ctx.assertTrue(ctx.getLevel().getEntitiesOfClass(ItemEntity.class, c.getBoundingBox().inflate(6), i -> i.getItem().is(Items.DIAMOND_AXE) || i.getItem().is(Items.DIAMOND_PICKAXE)).isEmpty(), "the built-in weapon is not loot");
			ctx.assertTrue(gold == 7, "the backpack drops too, gold=" + gold);
			ctx.succeed();
		});
	}

	@GameTest
	public void returnCommandHandsBackAllEquipment(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer player = owner(ctx);
		CompanionEntity c = companion(ctx, player);
		c.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.IRON_LEGGINGS));
		c.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD));
		c.getBackpack().addItem(new ItemStack(Items.APPLE, 2));
		CompanionCommands.execute(player, CompanionCommand.RETURN_ITEM, CompanionCommands.ALL);
		ctx.assertTrue(c.getItemBySlot(EquipmentSlot.LEGS).isEmpty() && c.getOffhandItem().isEmpty(), "worn and held items are gone");
		ctx.assertTrue(count(player, Items.IRON_LEGGINGS) == 1 && count(player, Items.SHIELD) == 1, "and back with the owner");
		ctx.assertTrue(c.getBackpack().countItem(Items.APPLE) == 2, "the backpack stays with the companion");
		ctx.succeed();
	}
}
