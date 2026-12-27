package com.delversrealm.test.client;

import static com.delversrealm.test.client.AbyssClientTest.kingdom;
import static com.delversrealm.test.client.BossClientTest.attacking;
import static com.delversrealm.test.client.BossClientTest.boss;
import static com.delversrealm.test.client.DungeonClientTest.check;
import static com.delversrealm.test.client.DungeonClientTest.companions;
import static com.delversrealm.test.client.DungeonClientTest.dungeon;
import static com.delversrealm.test.client.DungeonClientTest.enter;
import static com.delversrealm.test.client.DungeonClientTest.enterRoom;
import static com.delversrealm.test.client.DungeonClientTest.monsters;
import static com.delversrealm.test.client.DungeonClientTest.player;
import static com.delversrealm.test.client.DungeonClientTest.waitUntil;

import com.delversrealm.companion.CompanionItems;
import com.delversrealm.dungeon.Bestiary;
import com.delversrealm.block.DungeonAltarBlock;
import com.delversrealm.block.ModBlocks;
import com.delversrealm.companion.CompanionContracts;
import com.delversrealm.companion.CompanionJob;
import com.delversrealm.dungeon.DungeonAltars;
import com.delversrealm.dungeon.DungeonBuilder;
import com.delversrealm.dungeon.DungeonData;
import com.delversrealm.dungeon.DungeonData.Dungeon;
import com.delversrealm.dungeon.DungeonLayout;
import com.delversrealm.dungeon.DungeonLayout.Room;
import com.delversrealm.dungeon.DungeonLayout.Type;
import com.delversrealm.dungeon.DungeonRun;
import com.delversrealm.dungeon.DungeonTheme;
import com.delversrealm.dungeon.Dungeons;
import com.delversrealm.dungeon.EnemyRole;
import com.delversrealm.dungeon.SealedGate;
import com.delversrealm.enemy.Boss;
import com.delversrealm.enemy.ModEnemies;
import com.delversrealm.item.ModItems;
import com.delversrealm.item.SealedKey;
import com.delversrealm.ruins.AbyssSites;
import com.delversrealm.world.ModDimensions;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** The last adventure from the castle's altar to the crown: sigils, labyrinth, guardians, both fires, the king and the way home. */
public class CastleClientTest implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext context) {
		if (!CavernsClientTest.enabled("castle")) {
			return;
		}
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			TestServerContext server = world.getServer();
			for (String cmd : new String[] {"gamerule spawn_mobs false", "difficulty normal", "gamemode creative @p"}) {
				server.runCommand(cmd);
			}
			server.runOnServer(CastleClientTest::plans);
			AbyssSites.Site site = server.computeOnServer(s -> AbyssSites.castle(kingdom(s), 0, 0));
			BlockPos base = site.altar();
			Direction facing = site.facing();
			open(context, server, base, facing);
			play(context, world, server, base, facing);
		}
	}

	/** Castles built far away: every room can be walked to, and no wall has a hole. */
	private static void plans(MinecraftServer server) {
		ServerLevel level = server.getLevel(Dungeons.DUNGEON);
		for (int i = 0; i < 6; i++) {
			DungeonLayout plan = DungeonLayout.castle(2000 + i);
			BlockPos origin = new BlockPos(-400_000 - i * 1000, 0, 0);
			long start = System.nanoTime();
			for (Room room : plan.rooms) {
				DungeonBuilder.build(level, plan, origin, room);
			}
			System.out.println("[castle] plan " + i + ": " + plan.rooms.size() + " rooms in " + (System.nanoTime() - start) / 1_000_000 + " ms");
			for (Room room : plan.rooms) { // as if every fight were won
				if (room.parent() >= 0 && plan.rooms.get(room.parent()).isFight()) {
					DungeonBuilder.door(level, origin, plan.rooms.get(room.parent()), room.fromParent(), false);
				}
			}
			DungeonClientTest.walk(level, plan, origin);
			DungeonClientTest.flood(level, plan, origin);
		}
	}

	private static void use(MinecraftServer s, BlockPos altar) {
		ServerPlayer p = player(s);
		p.gameMode.useItemOn(p, p.level(), p.getMainHandItem(), InteractionHand.MAIN_HAND, new BlockHitResult(altar.getCenter(), Direction.UP, altar, false));
	}

	private static void open(ClientGameTestContext context, TestServerContext server, BlockPos base, Direction facing) {
		BlockPos altar = DungeonAltars.altarBlock(base, facing);
		server.runOnServer(s -> {
			BlockPos spot = base.relative(facing, 2);
			player(s).teleportTo(kingdom(s), spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, Set.of(), facing.getOpposite().toYRot(), 0.0f, true);
		});
		context.waitFor(client -> client.level != null && client.level.dimension() == ModDimensions.ABYSSAL_KINGDOM && client.screen == null, 2400);
		server.runCommand("gamemode survival @p");
		server.runCommand("effect give @p minecraft:resistance infinite 4 true");
		server.runCommand("effect give @p minecraft:regeneration infinite 0 true");
		context.waitTicks(20);
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			CompanionContracts.recruit(kingdom(s), p, base.relative(facing, 3).getBottomCenter(), CompanionJob.WARRIOR).setInvulnerable(true); // the king is no easy opponent
			p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.DUNGEON_KEY));
			use(s, altar);
			check(dungeon(s) == null && p.getMainHandItem().getCount() == 1, "a dungeon key does nothing here");
			p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.ABYSS_SIGIL, DungeonAltarBlock.SIGILS - 1));
			use(s, altar);
			check(dungeon(s) == null && p.getMainHandItem().getCount() == 2, "two sigils are not enough");
		});
		context.waitTicks(5);
		context.takeScreenshot("castle_1_sealed");
		server.runOnServer(s -> {
			player(s).setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.ABYSS_SIGIL, DungeonAltarBlock.SIGILS + 1));
			use(s, altar);
			check(dungeon(s) != null && player(s).getMainHandItem().getCount() == 1, "three sigils open it");
			check(dungeon(s).layout().theme == DungeonTheme.ABYSS && dungeon(s).realm() == ModDimensions.ABYSSAL_KINGDOM, "the castle's labyrinth");
		});
		waitUntil(context, server, 400, "the gate opens", s -> dungeon(s).phase() == DungeonData.Phase.OPEN);
		context.waitTicks(100);
		context.takeScreenshot("castle_2_open");
	}

	private static Room last(MinecraftServer s) {
		return dungeon(s).layout().last();
	}

	private static void play(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server, BlockPos base, Direction facing) {
		enter(context, server, base, facing);
		context.waitTicks(20);
		context.takeScreenshot("castle_3_entrance");
		server.runOnServer(s -> check(companions(s.getLevel(Dungeons.DUNGEON)).size() == 1, "the companion came along"));
		fires(server);

		// the first guardian waits in the second room
		server.runOnServer(s -> enterRoom(s, dungeon(s).layout().rooms.get(1)));
		clear(context, server, 1);
		server.runOnServer(s -> enterRoom(s, dungeon(s).layout().rooms.get(2)));
		waitUntil(context, server, 300, "a guardian", s -> monsters(s).stream().anyMatch(EnemyRole.GUARDIAN::isRoleOf));
		context.waitTicks(15);
		world.getClientLevel().waitForChunksRender();
		context.takeScreenshot("castle_4_guardian");
		clear(context, server, 2);

		int index = server.computeOnServer(s -> last(s).index());
		server.runOnServer(s -> {
			BlockPos view = dungeon(s).origin().offset(last(s).floor());
			player(s).setGameMode(net.minecraft.world.level.GameType.SPECTATOR);
			BlockPos spot = view.relative(last(s).fromParent(), -10).above(5);
			player(s).teleportTo(player(s).level(), spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, Set.of(), last(s).fromParent().toYRot(), 12.0f, true);
		});
		context.runOnClient(client -> client.options.hideGui = true);
		context.waitTicks(30);
		world.getClientLevel().waitForChunksRender();
		context.takeScreenshot("castle_5_throne");
		context.runOnClient(client -> client.options.hideGui = false);
		server.runCommand("gamemode survival @p");
		server.runOnServer(s -> enterRoom(s, last(s)));
		waitUntil(context, server, 300, "the king", s -> boss(s) != null);
		context.waitTicks(60);
		context.takeScreenshot("castle_6_king_comes");
		waitUntil(context, server, 200, "he has come", s -> !((Boss) boss(s)).isAppearing());
		context.waitTicks(10);
		context.takeScreenshot("castle_6_king");
		server.runOnServer(s -> {
			Mob king = boss(s);
			System.out.println("[castle] king " + king.getType() + " health " + king.getMaxHealth() + " size " + king.getBbWidth() + " x " + king.getBbHeight());
			check(king.getType() == ModEnemies.ABYSS_KING && king.getMaxHealth() >= 450, "the king himself");
			check(Bestiary.has(player(s), Bestiary.Entry.ABYSS_KING) && !Bestiary.hasBeaten(player(s), Bestiary.Entry.ABYSS_KING), "the guide knows it is met");
		});
		waitUntil(context, server, 300, "the floor attacks in the first phase already", s -> attacking(s, 2) > 0);
		server.runOnServer(s -> boss(s).setHealth(boss(s).getMaxHealth() * 0.6f));
		waitUntil(context, server, 20, "a shield", s -> boss(s).isInvulnerable());
		waitUntil(context, server, 80, "the shield ends", s -> !boss(s).isInvulnerable());
		waitUntil(context, server, 2400, "rings across the room", s -> attacking(s, 1) > 100);
		context.waitTicks(4);
		context.takeScreenshot("castle_7_rings");
		server.runOnServer(s -> check(attacking(s, 1) < 27 * 27 * 0.65, "there is safe ground: " + attacking(s, 1)));
		server.runOnServer(s -> boss(s).setHealth(boss(s).getMaxHealth() * 0.2f));
		waitUntil(context, server, 400, "the last phase", s -> monsters(s).stream().anyMatch(EnemyRole.SUPPORT::isRoleOf));
		server.runOnServer(s -> {
			boss(s).setInvulnerable(false);
			boss(s).kill(s.getLevel(Dungeons.DUNGEON));
		});
		waitUntil(context, server, 160, "victory", s -> dungeon(s).cleared(index) && dungeon(s).completed());
		context.waitTicks(15);
		context.takeScreenshot("castle_8_victory");
		Ear ear = Ear.open(context);
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			ServerLevel level = s.getLevel(Dungeons.DUNGEON);
			check(attacking(s, 0) == 0, "the floor is safe");
			check(p.getInventory().countItem(ModItems.ABYSS_CROWN) == 1 && p.getInventory().countItem(CompanionItems.PARTY_CHARTER) == 1, "crown and charter");
			check(Bestiary.hasBeaten(p, Bestiary.Entry.ABYSS_KING), "the guide knows it is beaten");
			int cores = 0;
			for (BlockPos pos : BlockPos.betweenClosed(last(s).inside(dungeon(s).origin()))) {
				if (level.getBlockState(pos).is(Blocks.CHEST) && level.getBlockEntity(pos) instanceof RandomizableContainerBlockEntity chest) {
					check(level.getBlockState(pos.above()).isAir() && level.getBlockState(pos.below()).isSolidRender(), "the chest can be opened");
					cores += chest.countItem(ModItems.DRILL_CORE);
				}
			}
			check(cores >= 2, "the king's treasure: " + cores + " cores");
			p.setItemSlot(EquipmentSlot.HEAD, new ItemStack(ModItems.ABYSS_CROWN));
			BlockPos front = DungeonBuilder.arrival(dungeon(s).origin(), last(s));
			p.teleportTo(level, front.getX() + 0.5, front.getY(), front.getZ() + 0.5, Set.of(), last(s).fromParent().toYRot(), 0.0f, true);
		});
		context.waitTicks(80);
		context.takeScreenshot("castle_9_way_home");
		context.runOnClient(client -> client.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT));
		context.waitTicks(10);
		context.takeScreenshot("castle_10_crown");
		context.runOnClient(client -> client.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON));
		server.runOnServer(s -> check(player(s).getMaxHealth() == 28.0f, "the crown gives health: " + player(s).getMaxHealth()));

		// the gate under the throne, and the key to it
		waitUntil(context, server, 200, "the sealed gate rises", s -> sealed(s) != null && sealed(s).risen(0.0f) >= 1.0f);
		server.runOnServer(s -> {
			BlockPos spot = dungeon(s).origin().offset(last(s).floor()).relative(last(s).fromParent().getOpposite(), 10);
			player(s).teleportTo(player(s).level(), spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, Set.of(), last(s).fromParent().toYRot(), -8.0f, true);
		});
		context.waitTicks(20);
		context.takeScreenshot("castle_11_sealed_gate");
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			SealedGate gate = sealed(s);
			check(gate.position().distanceTo(Vec3.atBottomCenterOf(dungeon(s).origin().offset(last(s).floor()))) < 0.1, "in the middle of the hall");
			check(!p.level().getBlockState(gate.blockPosition()).isAir() && !gate.getBoundingBox().intersects(p.getBoundingBox()), "it is solid, and nobody stands in it");
			p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.ABYSS_SIGIL));
			p.interactOn(gate, InteractionHand.MAIN_HAND, Vec3.ZERO);
			check(gate.state() == SealedGate.State.SHUT, "it takes the key");
			p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.SEALED_KEY));
			p.interactOn(gate, InteractionHand.MAIN_HAND, Vec3.ZERO);
			check(gate.state() == SealedGate.State.UNLOCKING && SealedKey.knowsTheWay(p.getMainHandItem()), "the key opens it, stays, and knows the way");
		});
		waitUntil(context, server, 400, "the sealed gate opens", s -> sealed(s).state() == SealedGate.State.OPEN);
		context.waitTicks(40);
		context.takeScreenshot("castle_12_gate_open");
		ear.close(context, "castle", Set.of(), "monster.sealed_gate.");
		server.runOnServer(s -> check(player(s).level().getBlockState(sealed(s).blockPosition()).is(ModBlocks.DUNGEON_GATE), "one can go in"));

		// home through the gate where the throne was
		server.runOnServer(s -> {
			BlockPos gate = DungeonBuilder.arrival(dungeon(s).origin(), last(s)).relative(last(s).fromParent(), 3);
			check(player(s).level().getBlockState(gate).is(ModBlocks.DUNGEON_GATE), "the gate home");
			player(s).teleportTo(gate.getX() + 0.5, gate.getY(), gate.getZ() + 0.5);
		});
		waitUntil(context, server, 300, "home", s -> player(s).level().dimension() == ModDimensions.ABYSSAL_KINGDOM);
		context.waitFor(client -> client.level != null && client.level.dimension() == ModDimensions.ABYSSAL_KINGDOM && client.screen == null, 600);
		context.waitTicks(20);
		server.runOnServer(s -> {
			check(player(s).blockPosition().closerThan(base, 4.0), "back at the castle's altar");
			Dungeons.startClosing(kingdom(s), DungeonData.get(s), dungeon(s));
		});
		waitUntil(context, server, 1500, "the labyrinth is taken down", s -> dungeon(s) == null);
		server.runOnServer(s -> {
			check(companions(kingdom(s)).size() == 1, "the companion left behind in the labyrinth is brought home");
			check(kingdom(s).getBlockState(base.relative(facing, -2)).isAir(), "the gate is shut");
			check(!kingdom(s).getBlockState(DungeonAltars.altarBlock(base, facing)).getValue(DungeonAltarBlock.LIT), "the altar waits for new sigils");
		});
		System.out.println("[castle] done");
	}

	private static SealedGate sealed(MinecraftServer s) {
		return s.getLevel(Dungeons.DUNGEON).getEntities(ModEnemies.SEALED_GATE, e -> true).stream().findFirst().orElse(null);
	}

	/** Each of the two fires heals once. */
	private static void fires(TestServerContext server) {
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			Dungeon d = dungeon(s);
			List<Room> rests = d.layout().rooms.stream().filter(r -> r.type() == Type.REST).toList();
			check(rests.size() == 2, "two resting rooms");
			var use = UseBlockCallback.EVENT.invoker();
			for (Room rest : rests) {
				BlockPos fire = d.origin().offset(rest.floor());
				var hit = new BlockHitResult(Vec3.atCenterOf(fire), Direction.UP, fire, false);
				for (int i = 0; i < 5; i++) {
					p.setHealth(1.0f);
					p.heal(18.0f);
				}
				check(DungeonClientTest.left(p) == 0.0f, "used up");
				p.setHealth(5.0f);
				use.interact(p, p.level(), InteractionHand.MAIN_HAND, hit);
				check(p.getHealth() == p.getMaxHealth() && DungeonClientTest.left(p) == DungeonRun.HEALING, "rested");
				p.setHealth(5.0f);
				use.interact(p, p.level(), InteractionHand.MAIN_HAND, hit);
				check(p.getHealth() == 5.0f, "only once");
				p.setHealth(p.getMaxHealth());
			}
		});
	}

	private static void clear(ClientGameTestContext context, TestServerContext server, int index) {
		for (int i = 0; i < 60; i++) {
			context.waitTicks(20);
			boolean done = server.computeOnServer(s -> {
				monsters(s).forEach(m -> m.kill(s.getLevel(Dungeons.DUNGEON)));
				return dungeon(s).cleared(index);
			});
			if (done) {
				return;
			}
		}
		throw new AssertionError("room " + index + " was not cleared");
	}
}
