package com.delversrealm.test.client;

import com.delversrealm.item.ArmorSet;
import com.delversrealm.dungeon.DungeonTheme;
import com.delversrealm.block.DungeonTrapBlock;
import com.delversrealm.block.ModBlocks;
import com.delversrealm.companion.CompanionContracts;
import com.delversrealm.companion.CompanionEntity;
import com.delversrealm.companion.CompanionJob;
import com.delversrealm.companion.CompanionMode;
import com.delversrealm.dungeon.DungeonAltars;
import com.delversrealm.dungeon.DungeonBuilder;
import com.delversrealm.dungeon.DungeonData;
import com.delversrealm.dungeon.DungeonData.Dungeon;
import com.delversrealm.dungeon.DungeonFight;
import com.delversrealm.dungeon.DungeonLayout;
import com.delversrealm.dungeon.DungeonLayout.Room;
import com.delversrealm.dungeon.DungeonLayout.Type;
import com.delversrealm.dungeon.DungeonRun;
import com.delversrealm.dungeon.Dungeons;
import com.delversrealm.dungeon.Tide;
import com.delversrealm.dungeon.EnemyRole;
import com.delversrealm.item.ModItems;
import com.delversrealm.world.ModDimensions;
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** Finds an altar, plays a whole dungeon from the key to the reward, and checks that many dungeons can be walked through. */
public class DungeonClientTest implements FabricClientGameTest {
	private static final Set<EnemyRole> ROLES = java.util.Collections.synchronizedSet(java.util.EnumSet.noneOf(EnemyRole.class));

	static void check(boolean ok, String message) {
		if (!ok) {
			throw new AssertionError(message);
		}
	}

	static ServerPlayer player(MinecraftServer server) {
		return server.getPlayerList().getPlayers().get(0);
	}

	static Dungeon dungeon(MinecraftServer server) {
		List<Dungeon> all = DungeonData.get(server).dungeons();
		return all.isEmpty() ? null : all.get(all.size() - 1);
	}

	static List<? extends CompanionEntity> companions(ServerLevel level) {
		return level.getEntities(EntityTypeTest.forClass(CompanionEntity.class), c -> true);
	}

	static void waitUntil(ClientGameTestContext context, TestServerContext server, int ticks, String what,
			java.util.function.Predicate<MinecraftServer> done) {
		for (int t = 0; t < ticks; t += 5) {
			boolean ok = server.computeOnServer(done::test);
			if (ok) {
				return;
			}
			context.waitTicks(5);
		}
		throw new AssertionError("timed out: " + what);
	}

	@Override
	public void runTest(ClientGameTestContext context) {
		if (!CavernsClientTest.enabled("dungeon")) {
			return;
		}
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			TestServerContext server = world.getServer();
			for (String cmd : new String[] {"gamerule spawn_mobs false", "gamemode creative @p", "difficulty normal"}) {
				server.runCommand(cmd);
			}
			server.runOnServer(DungeonClientTest::walkability);
			BlockPos altar = findAltar(context, world, server);
			play(context, world, server, altar);
			pictures(context, world, server);
		}
	}

	private static final Set<java.util.UUID> SEEN = new java.util.HashSet<>();
	private static final java.util.Map<net.minecraft.world.item.Item, Integer> LEFT = new java.util.HashMap<>();

	// ---------------------------------------------------------------- altar

	static BlockPos findAltar(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server) {
		BlockPos expected = server.computeOnServer(s -> DungeonAltars.nearest(s.getLevel(ModDimensions.CRYSTAL_CAVERNS), BlockPos.ZERO).orElseThrow());
		server.runCommand("gamemode spectator @p");
		server.runCommand("execute in delversrealm:crystal_caverns run tp @p " + expected.getX() + " 80 " + expected.getZ());
		waitUntil(context, server, 400, "an altar is placed", s -> !DungeonData.get(s).altars().isEmpty());
		return server.computeOnServer(s -> {
			DungeonData.Altar a = DungeonData.get(s).altars().get(0);
			check(a.base().isPresent(), "there was room for the altar");
			BlockPos base = a.base().get();
			System.out.println("[dungeon] altar at " + base + ", expected near " + expected);
			ServerLevel caverns = s.getLevel(ModDimensions.CRYSTAL_CAVERNS);
			check(caverns.getBlockState(DungeonAltars.altarBlock(base, a.facing())).is(ModBlocks.DUNGEON_ALTAR), "the altar block");
			check(Math.hypot(base.getX() - expected.getX(), base.getZ() - expected.getZ()) < 24, "where the key points");
			return DungeonAltars.altarBlock(base, a.facing());
		});
	}

	// ---------------------------------------------------------------- playing

	private static void play(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server, BlockPos altar) {
		server.runCommand("gamemode survival @p");
		server.runCommand("effect give @p minecraft:resistance infinite 4 true");
		BlockPos base = server.computeOnServer(s -> DungeonData.get(s).altars().get(0).base().orElseThrow());
		Direction facing = server.computeOnServer(s -> DungeonData.get(s).altars().get(0).facing());
		server.runOnServer(s -> {
			player(s).teleportTo(player(s).level(), base.relative(facing, 3).getX() + 0.5, base.getY(), base.relative(facing, 3).getZ() + 0.5, Set.of(),
					facing.getOpposite().toYRot(), 5.0f, true);
			player(s).setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.EMBER_DUNGEON_KEY, 2));
		});
		context.runOnClient(client -> client.options.hideGui = true);
		context.waitTicks(20);
		world.getClientLevel().waitForChunksRender();
		context.takeScreenshot("dungeon_altar_sealed");
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(altar), Direction.UP, altar, false);
			p.gameMode.useItemOn(p, p.level(), p.getMainHandItem(), InteractionHand.MAIN_HAND, hit);
			check(p.getMainHandItem().getCount() == 1, "one key is used up");
			check(dungeon(s) != null, "a dungeon is planned");
			check(dungeon(s).layout().theme == DungeonTheme.EMBER, "of the key's theme: " + dungeon(s).layout().theme);
			p.gameMode.useItemOn(p, p.level(), p.getMainHandItem(), InteractionHand.MAIN_HAND, hit);
			check(p.getMainHandItem().getCount() == 1 && DungeonData.get(s).dungeons().size() == 1, "no second one while it is open");
		});
		long start = System.nanoTime();
		waitUntil(context, server, 400, "the gate opens", s -> dungeon(s).phase() == DungeonData.Phase.OPEN);
		System.out.println("[dungeon] built in " + (System.nanoTime() - start) / 1_000_000 + " ms, " + server.computeOnServer(s -> dungeon(s).layout().rooms.size()) + " rooms");
		context.waitTicks(20);
		context.takeScreenshot("dungeon_altar_open");

		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			CompanionContracts.recruit(p.level(), p, base.getBottomCenter(), CompanionJob.WARRIOR);
			CompanionContracts.recruit(p.level(), p, base.getBottomCenter(), CompanionJob.PRIEST);
		});
		context.waitTicks(20);
		enter(context, server, base, facing);
		world.getClientLevel().waitForChunksRender();
		context.waitTicks(10);
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			check(companions(p.level()).size() == 2, "both companions came along, found " + companions(p.level()).size());
			protection(p, dungeon(s));
			healing(p, dungeon(s));
		});
		context.runOnClient(client -> client.options.hideGui = false);
		context.waitTicks(3);
		context.takeScreenshot("dungeon_entrance");

		int rooms = server.computeOnServer(s -> dungeon(s).layout().rooms.size());
		boolean first = true;
		for (int i = 1; i < rooms; i++) {
			int index = i;
			if (server.computeOnServer(s -> dungeon(s).layout().rooms.get(index).isFight())) {
				fight(context, server, index, first);
				first = false;
			}
		}
		System.out.println("[dungeon] roles met " + ROLES);
		System.out.println("[dungeon] materials left " + LEFT);
		check(LEFT.getOrDefault(ModItems.EMBER_IRON, 0) >= 8 && LEFT.getOrDefault(ModItems.EMBER_CORE, 0) >= 2, "enough for blade and hilt in two visits: " + LEFT);
		check(ROLES.contains(EnemyRole.FRONT) && ROLES.contains(EnemyRole.RANGED) && ROLES.contains(EnemyRole.GUARDIAN) && ROLES.contains(EnemyRole.BOSS), "roles " + ROLES);
		server.runOnServer(s -> {
			Dungeon d = dungeon(s);
			check(d.completed(), "conquered");
			ServerLevel level = s.getLevel(Dungeons.DUNGEON);
			int chests = 0;
			int gates = 0;
			for (BlockPos pos : BlockPos.betweenClosed(d.layout().last().inside(d.origin()))) {
				BlockState state = level.getBlockState(pos);
				gates += state.is(ModBlocks.DUNGEON_GATE) ? 1 : 0;
				if (state.is(Blocks.CHEST) && level.getBlockEntity(pos) instanceof RandomizableContainerBlockEntity chest) {
					chests++;
					check(!chest.isEmpty(), "the reward chest has loot");
					for (int slot = 0; slot < chest.getContainerSize(); slot++) {
						if (!chest.getItem(slot).isEmpty()) {
							System.out.println("[dungeon] reward " + chest.getItem(slot));
						}
					}
				}
			}
			check(chests == 1 && gates == 6, "a chest and a gate home: " + chests + ", " + gates);
			// one companion is told to stay behind, and something is dropped on the floor
			companions(level).get(0).setMode(CompanionMode.STAY);
			BlockPos c = d.origin().offset(d.layout().last().floor()).east(3);
			level.addFreshEntity(new ItemEntity(level, c.getX() + 0.5, c.getY() + 0.5, c.getZ() + 0.5, new ItemStack(Items.NETHER_STAR)));
		});
		context.waitTicks(20);
		context.takeScreenshot("dungeon_conquered");

		// home through the gate in the final chamber
		server.runOnServer(s -> {
			Dungeon d = dungeon(s);
			for (BlockPos pos : BlockPos.betweenClosed(d.layout().last().inside(d.origin()))) {
				if (player(s).level().getBlockState(pos).is(ModBlocks.DUNGEON_GATE)) {
					player(s).teleportTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
					break;
				}
			}
		});
		waitUntil(context, server, 300, "going home", s -> player(s).level().dimension() == ModDimensions.CRYSTAL_CAVERNS);
		context.waitTicks(20);
		server.runOnServer(s -> {
			check(player(s).blockPosition().closerThan(base, 6), "back at the altar, at " + player(s).blockPosition());
			// one who waits far away, in chunks no longer loaded, only returns when the dungeon is taken down
			System.out.println("[dungeon] companions home at once: " + companions(player(s).level()).size());
			Dungeons.startClosing(player(s).level(), DungeonData.get(s), dungeon(s));
		});
		BlockPos origin = server.computeOnServer(s -> dungeon(s).origin());
		DungeonLayout layout = server.computeOnServer(s -> dungeon(s).layout());
		waitUntil(context, server, 600, "the dungeon is taken down", s -> dungeon(s) == null);
		context.waitTicks(5);
		server.runOnServer(s -> {
			ServerLevel level = s.getLevel(Dungeons.DUNGEON);
			for (Room room : layout.rooms) {
				for (BlockPos pos : BlockPos.betweenClosed(room.inside(origin).inflate(3.0))) {
					check(level.getBlockState(pos).isAir(), "nothing is left at " + pos + ": " + level.getBlockState(pos));
				}
			}
			check(level.getForceLoadedChunks().isEmpty(), "no chunks stay loaded");
			ServerPlayer p = player(s);
			check(companions(p.level()).size() == 2, "nobody is lost, found " + companions(p.level()).size());
			check(!p.level().getBlockState(base).is(ModBlocks.DUNGEON_GATE), "gate closed");
			boolean star = !p.level().getEntities(EntityTypeTest.forClass(ItemEntity.class), e -> e.getItem().is(Items.NETHER_STAR)).isEmpty()
					|| p.getInventory().hasAnyMatching(i -> i.is(Items.NETHER_STAR));
			check(star, "lost items turn up at the altar");
		});
	}

	static void enter(ClientGameTestContext context, TestServerContext server, BlockPos base, Direction facing) {
		server.runOnServer(s -> {
			BlockPos gate = base.relative(facing, -2);
			check(player(s).level().getBlockState(gate).is(ModBlocks.DUNGEON_GATE), "the altar's gate is open");
			player(s).teleportTo(gate.getX() + 0.5, gate.getY(), gate.getZ() + 0.5);
		});
		waitUntil(context, server, 300, "entering", s -> player(s).level().dimension() == Dungeons.DUNGEON);
		context.waitFor(client -> client.level != null && client.level.dimension() == Dungeons.DUNGEON && client.screen == null, 600);
	}

	/** Strikes a husk in the whole umbral set; returns how much that healed. */
	private static float drink(ServerPlayer p) {
		ArmorSet.UMBRAL.pieces().forEach(piece -> p.setItemSlot(piece.getSlot(), new ItemStack(ArmorSet.UMBRAL.get(piece))));
		var husk = net.minecraft.world.entity.EntityType.HUSK.create(p.level(), net.minecraft.world.entity.EntitySpawnReason.TRIGGERED);
		husk.snapTo(p.position());
		float before = p.getHealth();
		husk.hurtServer(p.level(), p.level().damageSources().playerAttack(p), 19.0f);
		husk.discard();
		ArmorSet.UMBRAL.pieces().forEach(piece -> p.setItemSlot(piece.getSlot(), ItemStack.EMPTY));
		return p.getHealth() - before;
	}

	/** Food does not heal, other healing runs out, and the campfire restores it once. */
	private static void healing(ServerPlayer p, Dungeon d) {
		float full = p.getMaxHealth();
		p.setHealth(4.0f);
		p.getFoodData().eat(20, 1.0f);
		for (int i = 0; i < 200; i++) {
			p.getFoodData().tick(p);
		}
		check(p.getHealth() == 4.0f, "a full stomach does not heal, health " + p.getHealth());
		p.heal(10.0f);
		check(p.getHealth() == 14.0f && left(p) == DungeonRun.HEALING - 10.0f, "healing uses up the supply: " + left(p));
		p.heal(100.0f);
		check(p.getHealth() == full && left(p) == DungeonRun.HEALING - 16.0f, "only what was missing counts: " + left(p));
		p.setHealth(5.0f);
		float drunk = drink(p);
		check(drunk > 1.0f && Math.abs(left(p) - (DungeonRun.HEALING - 16.0f - drunk)) < 0.01f, "what the umbral set drinks counts too: " + drunk + ", " + left(p));
		for (int i = 0; i < 5; i++) {
			p.setHealth(1.0f);
			p.heal(18.0f);
		}
		check(left(p) == 0.0f, "used up");
		p.setHealth(5.0f);
		check(drink(p) == 0.0f, "nothing left to drink either");
		p.setHealth(5.0f);
		p.heal(3.0f);
		check(p.getHealth() == 5.0f, "no more healing");

		Room rest = d.layout().rooms.stream().filter(r -> r.type() == Type.REST).findFirst().orElseThrow();
		BlockPos fire = d.origin().offset(rest.floor());
		check(p.level().getBlockState(fire).is(Blocks.CAMPFIRE), "the campfire");
		var use = net.fabricmc.fabric.api.event.player.UseBlockCallback.EVENT.invoker();
		var hit = new BlockHitResult(Vec3.atCenterOf(fire), Direction.UP, fire, false);
		use.interact(p, p.level(), InteractionHand.MAIN_HAND, hit);
		check(p.getHealth() == full && left(p) == DungeonRun.HEALING, "rested");
		p.setHealth(5.0f);
		use.interact(p, p.level(), InteractionHand.MAIN_HAND, hit);
		check(p.getHealth() == 5.0f, "only once");
		p.setHealth(full);
	}

	static float left(ServerPlayer p) {
		return DungeonRun.of(p).orElseThrow().healing();
	}

	/** Walls hold, pots break, and nothing can be placed. */
	private static void protection(ServerPlayer p, Dungeon d) {
		BlockPos floor = p.blockPosition().below();
		check(!p.gameMode.destroyBlock(floor) && !p.level().getBlockState(floor).isAir(), "the floor cannot be dug");
		ItemStack held = p.getMainHandItem();
		p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.COBBLESTONE, 5));
		var result = net.fabricmc.fabric.api.event.player.UseBlockCallback.EVENT.invoker()
				.interact(p, p.level(), InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(floor), Direction.UP, floor, false));
		check(result == net.minecraft.world.InteractionResult.FAIL, "no building, got " + result);
		p.setItemInHand(InteractionHand.MAIN_HAND, held);
		for (BlockPos pos : BlockPos.betweenClosed(d.layout().entrance().inside(d.origin()))) {
			if (p.level().getBlockState(pos).is(Blocks.DECORATED_POT)) {
				check(p.gameMode.destroyBlock(pos.immutable()), "pots can be smashed");
				return;
			}
		}
	}

	static boolean sealed(MinecraftServer server, Room room, Direction side) {
		BlockPos door = dungeon(server).origin().offset(room.floor()).relative(side, room.reach(side) + 1);
		return server.getLevel(Dungeons.DUNGEON).getBlockState(door).is(ModBlocks.DUNGEON_SEAL);
	}

	static List<Mob> monsters(MinecraftServer server) {
		return server.getLevel(Dungeons.DUNGEON).getEntitiesOfClass(Mob.class, player(server).getBoundingBox().inflate(40), m -> m.isAlive() && m.entityTags().contains(DungeonFight.TAG));
	}

	private static void fight(ClientGameTestContext context, TestServerContext server, int index, boolean leaveOnce) {
		server.runOnServer(s -> {
			Room room = dungeon(s).layout().rooms.get(index);
			for (Room child : dungeon(s).layout().childrenOf(room)) {
				check(sealed(s, room, child.fromParent()), "the way on is sealed from the start in room " + index);
			}
			check(!sealed(s, room, room.fromParent().getOpposite()), "the way in is open");
			enterRoom(s, room);
		});
		waitUntil(context, server, 60, "room " + index + " is sealed", s -> dungeon(s).state(index) == Dungeon.FIGHTING);
		waitUntil(context, server, 200, "monsters appear in room " + index, s -> !monsters(s).isEmpty());
		if (leaveOnce) {
			// running away (or falling) resets the room
			server.runOnServer(s -> {
				BlockPos out = DungeonBuilder.arrival(dungeon(s).origin(), dungeon(s).layout().entrance());
				player(s).teleportTo(out.getX() + 0.5, out.getY(), out.getZ() + 0.5);
			});
			waitUntil(context, server, 200, "the room resets", s -> dungeon(s).state(index) == Dungeon.WAITING);
			server.runOnServer(s -> {
				check(monsters(s).isEmpty(), "its monsters are gone");
				Room room = dungeon(s).layout().rooms.get(index);
				check(!sealed(s, room, room.fromParent().getOpposite()), "its way in is open again");
				enterRoom(s, room);
			});
			waitUntil(context, server, 300, "monsters appear again", s -> !monsters(s).isEmpty());
		}
		boolean last = server.computeOnServer(s -> dungeon(s).layout().rooms.get(index).type() == Type.FINAL);
		if (leaveOnce || last) {
			context.waitTicks(15);
			context.takeScreenshot("dungeon_fight_" + (last ? "final" : "first"));
		}
		int most = 0;
		for (int round = 0; round < 200 && server.computeOnServer(s -> !dungeon(s).cleared(index)); round++) {
			most = Math.max(most, server.computeOnServer(s -> {
				List<Mob> all = monsters(s);
				for (Mob m : all) {
					for (EnemyRole role : EnemyRole.values()) {
						if (role.isRoleOf(m)) {
							ROLES.add(role);
						}
					}
				}
				all.forEach(m -> m.kill((ServerLevel) m.level()));
				// what they leave behind, before anybody picks it up
				for (ItemEntity item : s.getLevel(Dungeons.DUNGEON).getEntities(EntityTypeTest.forClass(ItemEntity.class), e -> true)) {
					if ((item.getItem().is(ModItems.EMBER_IRON) || item.getItem().is(ModItems.EMBER_CORE)) && SEEN.add(item.getUUID())) {
						LEFT.merge(item.getItem().getItem(), item.getItem().getCount(), Integer::sum);
					}
				}
				return all.size();
			}));
			context.waitTicks(5);
		}
		int biggest = most;
		server.runOnServer(s -> {
			Room room = dungeon(s).layout().rooms.get(index);
			check(dungeon(s).cleared(index), "room " + index + " is cleared");
			check(!sealed(s, room, room.fromParent().getOpposite()), "the way back is open");
			for (Room child : dungeon(s).layout().childrenOf(room)) {
				check(!sealed(s, room, child.fromParent()), "the way on is open");
			}
			System.out.println("[dungeon] room " + index + " " + room.type() + " " + room.shape() + " " + room.feature() + " depth " + room.depth() + ": biggest wave " + biggest);
			check(companions(s.getLevel(Dungeons.DUNGEON)).size() == 2, "companions are still here, found " + companions(s.getLevel(Dungeons.DUNGEON)).size());
		});
	}

	static void enterRoom(MinecraftServer s, Room room) {
		BlockPos spot = dungeon(s).origin().offset(room.floor()).relative(room.fromParent(), 2 - room.reach(room.fromParent()));
		player(s).teleportTo(player(s).level(), spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, Set.of(), room.fromParent().toYRot(), 5.0f, true);
	}

	// ---------------------------------------------------------------- many dungeons

	/** Builds dungeons far away and checks that every room can be reached on foot and that no wall has a hole. */
	private static void walkability(MinecraftServer server) {
		ServerLevel level = server.getLevel(Dungeons.DUNGEON);
		check(level != null, "the dungeon dimension exists");
		long worst = 0;
		int total = 0;
		int n = 18;
		int tidal = 0;
		java.util.Map<String, Integer> traps = new java.util.TreeMap<>();
		for (int i = 0; i < n; i++) {
			DungeonLayout plan = DungeonLayout.generate(1000 + i);
			BlockPos origin = new BlockPos(1_000_000 + i * 2048, 0, 0);
			for (Room room : plan.rooms) {
				long start = System.nanoTime();
				DungeonBuilder.build(level, plan, origin, room);
				worst = Math.max(worst, (System.nanoTime() - start) / 1_000_000);
				total++;
			}
			walk(level, plan, origin);
			flood(level, plan, origin);
			for (Room room : plan.rooms) {
				BlockPos c = origin.offset(room.floor());
				if (Tide.comesTo(plan, room)) {
					int dry = 0;
					for (int x = -room.hx(); x < room.hx(); x++) {
						for (int z = -room.hz(); z < room.hz(); z++) {
							boolean stand = true;
							for (int j = 0; j < 4; j++) {
								BlockPos pos = c.offset(x + j % 2, 0, z + j / 2);
								stand &= room.contains(x + j % 2, z + j / 2) && level.getBlockState(pos).isSolidRender() && passable(level, pos.above()) && passable(level, pos.above(2));
							}
							dry += stand ? 1 : 0;
						}
					}
					check(dry >= 2, "dry stands in the tidal " + room.feature() + " room of seed " + plan.seed + ": " + dry);
					tidal++;
				}
				for (BlockPos pos : BlockPos.betweenClosed(c.offset(-15, -6, -15), c.offset(14, 8, 14))) {
					BlockState state = level.getBlockState(pos);
					if (state.getBlock() instanceof DungeonTrapBlock) {
						traps.merge(net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath(), 1, Integer::sum);
						check(!plan.entrance().inside(origin).inflate(1.0).contains(Vec3.atCenterOf(pos)), "no traps in the entrance");
						if (state.is(ModBlocks.DART_TRAP) || state.is(ModBlocks.ARC_COIL)) {
							check(level.getBlockState(pos.relative(state.getValue(DungeonTrapBlock.Darts.FACING))).isAir(), "darts can fly at " + pos);
						} else if (state.is(ModBlocks.LEECH_CRYSTAL)) {
							check(Direction.Plane.HORIZONTAL.stream().anyMatch(d -> level.getBlockState(pos.relative(d)).isAir()), "one can get at the crystal at " + pos);
						} else {
							check(level.getBlockState(pos.above()).isAir(), "nothing stands on the trap at " + pos);
						}
					}
				}
			}
		}
		System.out.println("[dungeon] traps " + traps + ", rooms with a tide " + tidal);
		check(tidal > 0, "a tide somewhere");
		check(traps.size() == 10, "every kind of trap is used");
		System.out.println("[dungeon] " + n + " dungeons with " + total + " rooms can be walked; slowest room " + worst + " ms");
	}

	private static boolean passable(ServerLevel level, BlockPos pos) {
		BlockState state = level.getBlockState(pos);
		return state.is(ModBlocks.DUNGEON_SEAL) || state.getCollisionShape(level, pos).isEmpty();
	}

	static void walk(ServerLevel level, DungeonLayout plan, BlockPos origin) {
		BlockPos start = DungeonBuilder.arrival(origin, plan.entrance());
		Set<BlockPos> seen = new HashSet<>(Set.of(start));
		ArrayDeque<BlockPos> queue = new ArrayDeque<>(seen);
		while (!queue.isEmpty()) {
			BlockPos at = queue.poll();
			for (Direction d : Direction.Plane.HORIZONTAL) {
				for (int dy = -1; dy <= 1; dy++) {
					BlockPos next = at.relative(d).above(dy);
					boolean headroom = dy <= 0 ? passable(level, at.relative(d).above()) : passable(level, at.above(2));
					if (headroom && passable(level, next) && passable(level, next.above()) && !passable(level, next.below()) && seen.add(next)) {
						queue.add(next);
					}
				}
			}
		}
		for (Room room : plan.rooms) {
			if (room.parent() >= 0) {
				BlockPos inside = origin.offset(room.floor()).relative(room.fromParent(), 1 - room.reach(room.fromParent()));
				check(seen.contains(inside), "seed " + plan.seed + ": room " + room.index() + " " + room.type() + " can be reached at " + inside);
			}
		}
	}

	static void flood(ServerLevel level, DungeonLayout plan, BlockPos origin) {
		BlockPos start = DungeonBuilder.arrival(origin, plan.entrance());
		Set<BlockPos> seen = new HashSet<>(Set.of(start));
		ArrayDeque<BlockPos> queue = new ArrayDeque<>(seen);
		while (!queue.isEmpty()) {
			BlockPos at = queue.poll();
			for (Direction d : Direction.values()) {
				BlockPos next = at.relative(d);
				if (!seen.contains(next) && passable(level, next)) {
					seen.add(next);
					queue.add(next);
					check(seen.size() < 120_000, "seed " + plan.seed + ": there is a hole in the walls");
				}
			}
		}
	}

	// ---------------------------------------------------------------- pictures

	/** One picture of each kind of trap at work, wherever the first ones are found. */
	private static void trapPictures(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server) {
		for (var block : List.of(ModBlocks.SPIKE_TRAP, ModBlocks.RUNE_PLATE, ModBlocks.FLAME_VENT, ModBlocks.GEYSER_VENT, ModBlocks.CURRENT_VENT)) {
			BlockPos[] found = server.computeOnServer(s -> {
				ServerLevel level = s.getLevel(Dungeons.DUNGEON);
				for (int i = 0; i < 18; i++) {
					DungeonLayout plan = DungeonLayout.generate(1000 + i);
					for (Room room : plan.rooms) {
						if (room.parent() <= 0) {
							continue;
						}
						// the corridor just before this room
						Direction d = room.fromParent();
						BlockPos door = new BlockPos(1_000_000 + i * 2048, 0, 0).offset(room.floor()).relative(d, -room.reach(d) - 1);
						for (int t = 1; t < 5; t++) {
							BlockPos pos = door.relative(d, -t).below();
							if (level.getBlockState(pos).is(block)) {
								return new BlockPos[] {pos, pos.relative(d, 4).above(), new BlockPos((int) d.getOpposite().toYRot(), 0, 0)};
							}
						}
					}
				}
				return null;
			});
			check(found != null, "a corridor with " + block);
			server.runCommand("execute in delversrealm:dungeon run tp @p " + found[1].getX() + " " + (found[1].getY() + 0.6) + " " + found[1].getZ() + " " + found[2].getX() + " 30");
			context.waitTicks(20);
			world.getClientLevel().waitForChunksRender();
			server.runOnServer(s -> {
				ServerLevel level = s.getLevel(Dungeons.DUNGEON);
				if (block == ModBlocks.SPIKE_TRAP) {
					for (BlockPos p : BlockPos.betweenClosed(found[0].offset(-1, 0, -1), found[0].offset(1, 0, 1))) {
						if (level.getBlockState(p).is(block)) {
							level.setBlock(p, level.getBlockState(p).setValue(DungeonTrapBlock.PHASE, 2), 2);
						}
					}
				}
			});
			if (block != ModBlocks.SPIKE_TRAP && block != ModBlocks.RUNE_PLATE) {
				waitUntil(context, server, 200, "it is active", s -> s.getLevel(Dungeons.DUNGEON).getBlockState(found[0]).getValue(DungeonTrapBlock.PHASE) == 2);
				context.waitTicks(12);
			} else {
				context.waitTicks(5);
			}
			context.takeScreenshot("dungeon_trap_" + net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(block).getPath());
		}
	}

	private static void pictures(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server) {
		server.runCommand("gamemode spectator @p");
		context.runOnClient(client -> {
			client.options.hideGui = true;
			client.options.fov().set(90);
		});
		trapPictures(context, world, server);
		Set<String> taken = new HashSet<>();
		for (int i = 0; i < 18; i++) {
			DungeonLayout plan = DungeonLayout.generate(1000 + i);
			// the fortress was seen while playing; of the sea and the storm, which have something of their own in them, every kind of room
			boolean own = plan.theme == com.delversrealm.dungeon.DungeonTheme.OCEAN || plan.theme == com.delversrealm.dungeon.DungeonTheme.STORM
					|| plan.theme == com.delversrealm.dungeon.DungeonTheme.BLOOD;
			if (plan.theme == com.delversrealm.dungeon.DungeonTheme.EMBER || !own && taken.stream().filter(n -> !n.contains(":")).count() >= 3) {
				continue;
			}
			for (Room room : plan.rooms) {
				String name = room.type() == Type.COMBAT ? room.feature().name() : room.type().name();
				if (room.type() == Type.ENTRANCE || !taken.add((own ? plan.theme.id + ":" : "") + name)) {
					continue;
				}
				BlockPos c = new BlockPos(1_000_000 + i * 2048, 0, 0).offset(room.floor()).relative(room.fromParent(), 1 - room.reach(room.fromParent()));
				server.runCommand("execute in delversrealm:dungeon run tp @p " + c.getX() + " " + (c.getY() + 1.5) + " " + c.getZ() + " " + room.fromParent().toYRot() + " 10");
				context.waitTicks(20);
				world.getClientLevel().waitForChunksRender();
				context.takeScreenshot("dungeon_room_" + plan.theme.id + "_" + name.toLowerCase(java.util.Locale.ROOT));
			}
		}
	}
}
