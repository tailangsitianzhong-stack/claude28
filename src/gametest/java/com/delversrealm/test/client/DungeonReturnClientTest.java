package com.delversrealm.test.client;

import static com.delversrealm.test.client.DungeonClientTest.check;
import static com.delversrealm.test.client.DungeonClientTest.companions;
import static com.delversrealm.test.client.DungeonClientTest.dungeon;
import static com.delversrealm.test.client.DungeonClientTest.enter;
import static com.delversrealm.test.client.DungeonClientTest.enterRoom;
import static com.delversrealm.test.client.DungeonClientTest.monsters;
import static com.delversrealm.test.client.DungeonClientTest.player;
import static com.delversrealm.test.client.DungeonClientTest.sealed;
import static com.delversrealm.test.client.DungeonClientTest.waitUntil;

import com.delversrealm.item.ModItems;
import com.delversrealm.companion.CompanionContracts;
import com.delversrealm.companion.CompanionJob;
import com.delversrealm.companion.CompanionMode;
import com.delversrealm.dungeon.DungeonAltars;
import com.delversrealm.dungeon.DungeonData;
import com.delversrealm.dungeon.DungeonData.Dungeon;
import com.delversrealm.dungeon.DungeonLayout.Room;
import com.delversrealm.dungeon.DungeonLayout;
import com.delversrealm.dungeon.DungeonRun;
import com.delversrealm.dungeon.Dungeons;
import com.delversrealm.world.ModDimensions;
import java.util.Set;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.entity.EntityTypeTest;

/** Falling in a dungeon, coming back, and closing the game in the middle of a fight. */
public class DungeonReturnClientTest implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext context) {
		if (!CavernsClientTest.enabled("dungeon_return")) {
			return;
		}
		TestWorldSave save;
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			save = world.getWorldSave();
			TestServerContext server = world.getServer();
			for (String cmd : new String[] {"gamerule spawn_mobs false", "gamerule immediate_respawn true", "difficulty normal"}) {
				server.runCommand(cmd);
			}
			BlockPos altar = DungeonClientTest.findAltar(context, world, server);
			BlockPos base = server.computeOnServer(s -> DungeonData.get(s).altars().get(0).base().orElseThrow());
			Direction facing = server.computeOnServer(s -> DungeonData.get(s).altars().get(0).facing());
			server.runCommand("gamemode survival @p");
			toAltar(server, base);
			server.runOnServer(s -> {
				CompanionContracts.recruit(player(s).level(), player(s), base.getBottomCenter(), CompanionJob.WARRIOR);
				check(Dungeons.open(player(s).level(), altar, 77L).isEmpty(), "opens");
			});
			waitUntil(context, server, 400, "the gate opens", s -> dungeon(s).phase() == DungeonData.Phase.OPEN);
			server.runOnServer(s -> {
				player(s).getInventory().add(new ItemStack(Items.BREAD, 5));
				player(s).setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
			});
			enter(context, server, base, facing);
			context.waitTicks(10);
			startFight(context, server);
			server.runOnServer(s -> {
				ServerPlayer p = player(s);
				check(p.getInventory().countItem(Items.BREAD) == 5, "bread was brought");
				p.getInventory().add(new ItemStack(Items.DIAMOND, 9));
				p.getInventory().add(new ItemStack(Items.BREAD, 3));
				p.setHealth(5.0f);
				p.heal(7.0f);
				check(DungeonClientTest.left(p) == 53.0f, "healing left " + DungeonClientTest.left(p));
			});

			// falling: the companion waits at the altar, the gate stays open, the room resets
			server.runOnServer(s -> player(s).kill(player(s).level()));
			waitUntil(context, server, 400, "respawning", s -> player(s).isAlive() && player(s).level() == s.overworld());
			waitUntil(context, server, 200, "the room resets", s -> dungeon(s).state(1) == Dungeon.WAITING);
			context.waitTicks(20);
			server.runOnServer(s -> {
				ServerPlayer p = player(s);
				check(p.getInventory().countItem(Items.BREAD) == 5 && p.getItemBySlot(EquipmentSlot.CHEST).is(Items.IRON_CHESTPLATE), "what was brought is kept");
				check(p.getInventory().countItem(Items.DIAMOND) == 0, "loot is lost");
				check(p.getInventory().countItem(ModItems.GUIDE_BOOK) == 1, "the guide book stays with its reader");
				check(s.getLevel(Dungeons.DUNGEON).getEntities(EntityTypeTest.forClass(ItemEntity.class), e -> e.getItem().is(Items.BREAD) || e.getItem().is(Items.DIAMOND)).isEmpty(), "nothing was dropped twice");
				check(p.getHealth() == p.getMaxHealth(), "full health after respawning");
				p.setHealth(10.0f);
				p.heal(4.0f);
				check(p.getHealth() == 14.0f && DungeonClientTest.left(p) == 53.0f, "outside healing is free");
			});
			toAltar(server, base);
			waitUntil(context, server, 400, "the companion is at the altar", s -> companions(s.getLevel(ModDimensions.CRYSTAL_CAVERNS)).size() == 1);
			server.runOnServer(s -> {
				check(companions(s.getLevel(Dungeons.DUNGEON)).isEmpty(), "and not in the dungeon");
				check(dungeon(s).phase() == DungeonData.Phase.OPEN, "the dungeon is still open");
			});
			enter(context, server, base, facing);
			context.waitTicks(10);
			server.runOnServer(s -> check(DungeonClientTest.left(player(s)) == 53.0f, "coming back does not restore the healing"));
			server.runCommand("effect give @p minecraft:resistance infinite 4 true");
			startFight(context, server);
		}

		// the game was closed during the fight
		try (TestSingleplayerContext world = save.open()) {
			TestServerContext server = world.getServer();
			context.waitTicks(40);
			server.runOnServer(s -> {
				ServerPlayer p = player(s);
				check(DungeonClientTest.left(p) == 53.0f && DungeonRun.of(p).orElseThrow().brought().size() == 3, "the run was saved"); // bread, chestplate, guide book
				check(p.level().dimension() == Dungeons.DUNGEON, "still in the dungeon, in " + p.level().dimension());
				check(DungeonData.get(s).altars().size() >= 1 && dungeon(s) != null && dungeon(s).phase() == DungeonData.Phase.OPEN, "the dungeon was saved");
			});
			waitUntil(context, server, 300, "the fight starts over", s -> dungeon(s).state(1) == Dungeon.FIGHTING && !monsters(s).isEmpty());
			int count = server.computeOnServer(s -> monsters(s).size());
			check(count <= 6, "the old monsters did not stay as well: " + count);
			server.runOnServer(s -> {
				Room room = dungeon(s).layout().rooms.get(1);
				check(sealed(s, room, room.fromParent().getOpposite()), "sealed again");
			});
			System.out.println("[dungeon] falling and reloading work, monsters after reload: " + count);
			leftFarBehind(context, server);
		}
	}

	/** A companion told to stay at the entrance of a long dungeon is out of the loaded area when its owner leaves from the far end. */
	private static void leftFarBehind(ClientGameTestContext context, TestServerContext server) {
		BlockPos base = server.computeOnServer(s -> DungeonData.get(s).altars().get(0).base().orElseThrow());
		Direction facing = server.computeOnServer(s -> DungeonData.get(s).altars().get(0).facing());
		// a dungeon that closes with someone inside sends them to the altar
		server.runOnServer(s -> Dungeons.startClosing(s.getLevel(ModDimensions.CRYSTAL_CAVERNS), DungeonData.get(s), dungeon(s)));
		waitUntil(context, server, 200, "sent out", s -> player(s).level().dimension() == ModDimensions.CRYSTAL_CAVERNS);
		waitUntil(context, server, 600, "taken down", s -> dungeon(s) == null);
		long seed = 0;
		while (distance(seed) < 200.0) {
			seed++;
		}
		long far = seed;
		context.waitTicks(20);
		server.runOnServer(s -> {
			check(companions(player(s).level()).size() == 1, "the companion came out too, found " + companions(player(s).level()).size());
			companions(player(s).level()).get(0).snapTo(base.getBottomCenter());
			check(Dungeons.open(player(s).level(), DungeonAltars.altarBlock(base, facing), far).isEmpty(), "opens again");
		});
		waitUntil(context, server, 600, "the gate opens", s -> dungeon(s).phase() == DungeonData.Phase.OPEN);
		enter(context, server, base, facing);
		context.waitTicks(10);
		server.runOnServer(s -> {
			check(companions(player(s).level()).size() == 1, "came along");
			companions(player(s).level()).get(0).setMode(CompanionMode.STAY);
			player(s).setGameMode(GameType.SPECTATOR); // no fights on the way
			BlockPos end = dungeon(s).origin().offset(dungeon(s).layout().last().floor());
			player(s).teleportTo(end.getX() + 0.5, end.getY(), end.getZ() + 0.5);
		});
		waitUntil(context, server, 1200, "the companion is unloaded", s -> companions(player(s).level()).isEmpty());
		toAltar(server, base);
		context.waitTicks(20);
		server.runOnServer(s -> {
			System.out.println("[dungeon] left behind; home at once: " + companions(player(s).level()).size());
			Dungeons.startClosing(player(s).level(), DungeonData.get(s), dungeon(s));
		});
		waitUntil(context, server, 1200, "taken down", s -> dungeon(s) == null);
		waitUntil(context, server, 100, "the companion is home again", s -> companions(player(s).level()).size() == 1);
		System.out.println("[dungeon] the companion left " + (int) distance(far) + " blocks behind is home again");
	}

	private static double distance(long seed) {
		BlockPos end = DungeonLayout.generate(seed).last().floor();
		return Math.hypot(end.getX(), end.getZ());
	}

	private static void toAltar(TestServerContext server, BlockPos base) {
		server.runOnServer(s -> player(s).teleportTo(s.getLevel(ModDimensions.CRYSTAL_CAVERNS), base.getX() + 0.5, base.getY(), base.getZ() + 0.5, Set.of(), 0.0f, 0.0f, true));
	}

	private static void startFight(ClientGameTestContext context, TestServerContext server) {
		server.runOnServer(s -> enterRoom(s, dungeon(s).layout().rooms.get(1)));
		waitUntil(context, server, 300, "monsters appear", s -> dungeon(s).state(1) == Dungeon.FIGHTING && !monsters(s).isEmpty());
	}
}
