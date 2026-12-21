package com.delversrealm.test;

import com.delversrealm.item.ModItems;
import com.delversrealm.radar.OreRadar;
import com.delversrealm.storage.ModComponents;
import com.delversrealm.storage.PortableStorage;
import com.delversrealm.storage.StorageContainer;
import com.delversrealm.storage.StorageContents;
import com.delversrealm.storage.StorageMenu;
import com.mojang.serialization.JsonOps;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;

import java.util.List;
import java.util.Map;

public class StorageAndRadarTests {
	private static final int WALL_Z = 4;
	private static final BlockPos CENTER = new BlockPos(4, 4, WALL_Z);

	// ---- helpers ----

	private static void buildWall(GameTestHelper ctx) {
		for (int x = 1; x <= 7; x++) {
			for (int y = 1; y <= 7; y++) {
				ctx.setBlock(x, y, WALL_Z, Blocks.STONE);
			}
		}
	}

	private static ServerPlayer playerAt(GameTestHelper ctx, BlockPos rel, Item held) {
		ServerPlayer player = ctx.makeMockServerPlayerInLevel();
		player.setGameMode(GameType.SURVIVAL);
		BlockPos abs = ctx.absolutePos(rel);
		player.snapTo(abs.getX() + 0.5, abs.getY() + 0.5 - player.getEyeHeight(), abs.getZ() - 2.5, 0.0f, 0.0f);
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(held));
		return player;
	}

	private static ServerPlayer minerFacingWall(GameTestHelper ctx, Item held) {
		return playerAt(ctx, CENTER, held);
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

	private static List<ItemEntity> drops(GameTestHelper ctx) {
		AABB area = new AABB(ctx.absolutePos(CENTER)).inflate(4);
		return ctx.getLevel().getEntitiesOfClass(ItemEntity.class, area);
	}

	private static ItemStack storageWith(ServerPlayer player, int slot) {
		ItemStack storage = new ItemStack(ModItems.PORTABLE_STORAGE);
		player.getInventory().setItem(slot, storage);
		return storage;
	}

	private static void breakCenter(GameTestHelper ctx, ServerPlayer player) {
		ctx.assertTrue(player.gameMode.destroyBlock(ctx.absolutePos(CENTER)), "destroyBlock failed");
	}

	// ---- auto pickup ----

	@GameTest
	public void autoPickupWithDrillFillsInventory(GameTestHelper ctx) {
		buildWall(ctx);
		ServerPlayer player = minerFacingWall(ctx, ModItems.DRILL_PICK_MK1);
		breakCenter(ctx, player);
		ctx.runAfterDelay(2, () -> {
			ctx.assertTrue(count(player, Items.COBBLESTONE) == 9, "expected 9 cobblestone in inventory, got " + count(player, Items.COBBLESTONE));
			ctx.assertTrue(drops(ctx).isEmpty(), "no item entities should remain, found " + drops(ctx).size());
			ctx.succeed();
		});
	}

	@GameTest
	public void noAutoPickupWithPlainPickaxe(GameTestHelper ctx) {
		buildWall(ctx);
		ServerPlayer player = minerFacingWall(ctx, Items.DIAMOND_PICKAXE);
		breakCenter(ctx, player);
		ctx.runAfterDelay(2, () -> {
			ctx.assertTrue(count(player, Items.COBBLESTONE) == 0, "plain pickaxe must not auto-pickup");
			ctx.assertTrue(drops(ctx).size() == 1, "the drop should stay on the ground, found " + drops(ctx).size());
			ctx.succeed();
		});
	}

	@GameTest
	public void autoPickupPrefersPortableStorage(GameTestHelper ctx) {
		buildWall(ctx);
		ServerPlayer player = minerFacingWall(ctx, ModItems.DRILL_PICK_MK1);
		ItemStack storage = storageWith(player, 9);
		breakCenter(ctx, player);
		ctx.runAfterDelay(2, () -> {
			Identifier cobble = BuiltInRegistries.ITEM.getKey(Items.COBBLESTONE);
			int stored = PortableStorage.contents(storage).count(cobble);
			ctx.assertTrue(stored == 9, "storage should hold 9 cobblestone, holds " + stored);
			ctx.assertTrue(count(player, Items.COBBLESTONE) == 0, "inventory should hold none, holds " + count(player, Items.COBBLESTONE));
			ctx.succeed();
		});
	}

	@GameTest
	public void autoPickupOverflowStaysOnGround(GameTestHelper ctx) {
		buildWall(ctx);
		ServerPlayer player = minerFacingWall(ctx, ModItems.DRILL_PICK_MK1);
		Inventory inv = player.getInventory();
		for (int i = 1; i < 36; i++) {
			inv.setItem(i, new ItemStack(Items.DIRT, 64)); // a full inventory
		}
		breakCenter(ctx, player);
		ctx.runAfterDelay(2, () -> {
			ctx.assertTrue(count(player, Items.COBBLESTONE) == 0, "a full inventory must not accept drops");
			ctx.assertTrue(!drops(ctx).isEmpty(), "drops must stay on the ground when there is no room");
			ctx.succeed();
		});
	}

	// ---- portable storage ----

	@GameTest
	public void storageStoresOnlyPlainStackables(GameTestHelper ctx) {
		ItemStack storage = new ItemStack(ModItems.PORTABLE_STORAGE);
		ItemStack pick = new ItemStack(Items.DIAMOND_PICKAXE);
		ItemStack cobble = new ItemStack(Items.COBBLESTONE, 100);
		ItemStack named = new ItemStack(Items.COBBLESTONE, 10);
		named.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, net.minecraft.network.chat.Component.literal("keep me"));
		ctx.assertTrue(PortableStorage.deposit(storage, pick) == 0, "tools are not storable");
		ctx.assertTrue(PortableStorage.deposit(storage, named) == 0, "customised stacks are not storable");
		ctx.assertTrue(PortableStorage.deposit(storage, cobble) == 100 && cobble.isEmpty(), "100 cobblestone should be stored");
		ItemStack out = PortableStorage.withdraw(storage, BuiltInRegistries.ITEM.getKey(Items.COBBLESTONE), 1000);
		ctx.assertTrue(out.getCount() == 64, "withdraw is capped at one stack, got " + out.getCount());
		ctx.assertTrue(PortableStorage.contents(storage).count(BuiltInRegistries.ITEM.getKey(Items.COBBLESTONE)) == 36, "36 should remain");
		ctx.succeed();
	}

	@GameTest
	public void storageHasTypeLimit(GameTestHelper ctx) {
		ItemStack storage = new ItemStack(ModItems.PORTABLE_STORAGE);
		int stored = 0;
		for (Item item : BuiltInRegistries.ITEM) {
			ItemStack one = new ItemStack(item, 1);
			if (!PortableStorage.isStorable(one)) {
				continue;
			}
			if (stored < PortableStorage.MAX_TYPES) {
				ctx.assertTrue(PortableStorage.deposit(storage, one) == 1, "type " + stored + " should fit");
				stored++;
			} else {
				ctx.assertTrue(PortableStorage.deposit(storage, one) == 0, "type beyond the limit must be rejected");
				break;
			}
		}
		ctx.assertTrue(stored == PortableStorage.MAX_TYPES, "expected to fill all " + PortableStorage.MAX_TYPES + " types, got " + stored);
		ctx.succeed();
	}

	@GameTest
	public void storageContentsSurviveSerialization(GameTestHelper ctx) {
		StorageContents original = new StorageContents(Map.of(
				BuiltInRegistries.ITEM.getKey(Items.IRON_INGOT), 12345,
				BuiltInRegistries.ITEM.getKey(Items.COAL), 7));
		var json = StorageContents.CODEC.encodeStart(JsonOps.INSTANCE, original).getOrThrow();
		StorageContents decoded = StorageContents.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();
		ctx.assertTrue(original.equals(decoded), "codec round trip must preserve contents: " + json);
		ctx.succeed();
	}

	@GameTest
	public void storageViewAndMenuMoveItems(GameTestHelper ctx) {
		ServerPlayer player = playerAt(ctx, CENTER, Items.AIR);
		ItemStack storage = storageWith(player, 9);
		PortableStorage.deposit(storage, new ItemStack(Items.COAL, 200));
		StorageContainer container = new StorageContainer(storage);

		ItemStack shown = container.getItem(0);
		ctx.assertTrue(shown.is(Items.COAL) && shown.getCount() == 64, "slot 0 should show a stack of 64 coal, shows " + shown);

		StorageMenu menu = new StorageMenu(1, player.getInventory(), container);
		menu.quickMoveStack(player, 0);
		ctx.assertTrue(count(player, Items.COAL) == 64, "shift-click should move 64 coal to the inventory, moved " + count(player, Items.COAL));
		ctx.assertTrue(PortableStorage.contents(storage).count(BuiltInRegistries.ITEM.getKey(Items.COAL)) == 136, "136 should remain in storage");

		// inventory -> storage: place iron in main inventory slot 10 (menu index 54 + 1)
		player.getInventory().setItem(10, new ItemStack(Items.IRON_INGOT, 30));
		menu.quickMoveStack(player, StorageContainer.SIZE + 1);
		ctx.assertTrue(player.getInventory().getItem(10).isEmpty(), "iron should leave the inventory");
		ctx.assertTrue(PortableStorage.contents(storage).count(BuiltInRegistries.ITEM.getKey(Items.IRON_INGOT)) == 30, "30 iron should be stored");
		ctx.succeed();
	}

	@GameTest
	public void depositAllKeepsHotbar(GameTestHelper ctx) {
		ServerPlayer player = playerAt(ctx, CENTER, Items.AIR);
		ItemStack storage = storageWith(player, 20);
		player.getInventory().setItem(3, new ItemStack(Items.COBBLESTONE, 32));   // hotbar: stays
		player.getInventory().setItem(12, new ItemStack(Items.COBBLESTONE, 64));  // main: stored
		player.getInventory().setItem(13, new ItemStack(Items.DIAMOND_SWORD));    // tool: stays
		int stored = PortableStorage.depositAll(player);
		ctx.assertTrue(stored == 64, "only the main-inventory cobblestone is stored, stored " + stored);
		ctx.assertTrue(player.getInventory().getItem(3).getCount() == 32, "hotbar must be untouched");
		ctx.assertTrue(player.getInventory().getItem(13).is(Items.DIAMOND_SWORD), "tools must stay");
		ctx.assertTrue(PortableStorage.contents(storage).count(BuiltInRegistries.ITEM.getKey(Items.COBBLESTONE)) == 64, "64 stored");
		ctx.succeed();
	}

	// ---- ore radar ----

	@GameTest
	public void oreRadarMarksNearbyOresAndExpires(GameTestHelper ctx) {
		ctx.setBlock(3, 3, 4, Blocks.DIAMOND_ORE);
		ctx.setBlock(5, 3, 4, Blocks.IRON_ORE);
		ctx.setBlock(4, 5, 4, Blocks.STONE); // not an ore
		ServerPlayer player = playerAt(ctx, new BlockPos(4, 3, 4), ModItems.ORE_RADAR);
		int found = OreRadar.scan(player, 3);
		ctx.assertTrue(found == 2, "expected 2 ores, found " + found);

		AABB area = new AABB(ctx.absolutePos(new BlockPos(4, 3, 4))).inflate(4);
		List<Display.BlockDisplay> markers = ctx.getLevel().getEntitiesOfClass(Display.BlockDisplay.class, area, e -> e.entityTags().contains(OreRadar.TAG));
		ctx.assertTrue(markers.size() == 2, "expected 2 glowing markers, found " + markers.size());
		ctx.assertTrue(markers.stream().allMatch(Display.BlockDisplay::hasGlowingTag) || markers.stream().allMatch(m -> m.isCurrentlyGlowing()),
				"markers must glow");

		OreRadar.clearAll(ctx.getLevel().getServer());
		List<Display.BlockDisplay> after = ctx.getLevel().getEntitiesOfClass(Display.BlockDisplay.class, area, e -> e.entityTags().contains(OreRadar.TAG));
		ctx.assertTrue(after.isEmpty(), "markers must be removed on expiry, " + after.size() + " left");
		ctx.succeed();
	}

	@GameTest
	public void oreRadarReportsNothingWhenNoOres(GameTestHelper ctx) {
		ServerPlayer player = playerAt(ctx, new BlockPos(4, 3, 4), ModItems.ORE_RADAR);
		ctx.assertTrue(OreRadar.scan(player, 2) == 0, "no ores nearby -> 0 markers");
		ctx.succeed();
	}
}
