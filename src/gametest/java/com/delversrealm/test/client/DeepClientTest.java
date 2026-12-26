package com.delversrealm.test.client;

import static com.delversrealm.test.client.AbyssClientTest.kingdom;
import static com.delversrealm.test.client.DungeonClientTest.check;
import static com.delversrealm.test.client.DungeonClientTest.companions;
import static com.delversrealm.test.client.DungeonClientTest.dungeon;
import static com.delversrealm.test.client.DungeonClientTest.enter;
import static com.delversrealm.test.client.DungeonClientTest.enterRoom;
import static com.delversrealm.test.client.DungeonClientTest.monsters;
import static com.delversrealm.test.client.DungeonClientTest.player;
import static com.delversrealm.test.client.DungeonClientTest.waitUntil;

import com.delversrealm.block.DungeonAltarBlock;
import com.delversrealm.block.ModBlocks;
import com.delversrealm.companion.CompanionContracts;
import com.delversrealm.companion.CompanionJob;
import com.delversrealm.dungeon.AbyssAltars;
import com.delversrealm.dungeon.DungeonAltars;
import com.delversrealm.dungeon.DungeonBuilder;
import com.delversrealm.dungeon.DungeonData;
import com.delversrealm.dungeon.DungeonData.Altar;
import com.delversrealm.dungeon.DungeonLayout;
import com.delversrealm.dungeon.DungeonLayout.Room;
import com.delversrealm.dungeon.DungeonRun;
import com.delversrealm.dungeon.DungeonTheme;
import com.delversrealm.dungeon.Dungeons;
import com.delversrealm.dungeon.RiddleProp;
import com.delversrealm.dungeon.Riddles;
import com.delversrealm.item.ModItems;
import com.delversrealm.ruins.AbyssSites;
import com.delversrealm.ruins.GreatRuins;
import com.delversrealm.world.ModDimensions;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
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
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** The dungeons at the seal towers: "deep_view" looks at the altars and the rooms of all three, "deep" goes through one with a companion, and "riddles" gets all riddles wrong and right, "gaoler", "archbishop" and "light_eater" fight the masters of the three. */
public class DeepClientTest implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext context) {
		for (String suite : new String[] {"deep", "deep_view", "riddles", "gaoler", "archbishop", "light_eater"}) {
			if (!CavernsClientTest.enabled(suite)) {
				continue;
			}
			try (TestSingleplayerContext world = context.worldBuilder().create()) {
				TestServerContext server = world.getServer();
				for (String cmd : new String[] {"gamerule spawn_mobs false", "difficulty normal", "gamemode creative @p"}) {
					server.runCommand(cmd);
				}
				if (suite.equals("deep")) {
					play(context, server, DungeonTheme.GAOL);
				} else if (suite.equals("gaoler")) {
					GaolerClientTest.fight(context, server);
				} else if (suite.equals("archbishop")) {
					ArchbishopClientTest.fight(context, server);
				} else if (suite.equals("light_eater")) {
					LightEaterClientTest.fight(context, server);
				} else if (suite.equals("riddles")) {
					riddles(context, world, server);
				} else {
					server.runOnServer(DeepClientTest::plans);
					altars(context, world, server);
					rooms(context, world, server);
				}
			}
		}
	}

	// ---------------------------------------------------------------- the altars

	/** Goes to that tower and waits until its altar stands there. */
	static Altar go(ClientGameTestContext context, TestServerContext server, int cellX, int cellZ, int tower) {
		BlockPos target = server.computeOnServer(s -> AbyssSites.around(kingdom(s), cellX * AbyssSites.CELL, cellZ * AbyssSites.CELL).get(1 + tower).centre());
		server.runOnServer(s -> {
			player(s).getAbilities().flying = true;
			player(s).onUpdateAbilities();
			player(s).teleportTo(kingdom(s), target.getX() + 0.5, target.getY() + 36.0, target.getZ() + 0.5, Set.of(), 0.0f, 60.0f, true);
		});
		context.waitFor(client -> client.level != null && client.level.dimension() == ModDimensions.ABYSSAL_KINGDOM && client.screen == null, 2400);
		int x = cellX * 2 + tower % 2;
		int z = cellZ * 2 + tower / 2;
		waitUntil(context, server, 1200, "the altar of tower " + tower, s -> DungeonData.get(s).abyssAltars().stream().anyMatch(a -> a.cellX() == x && a.cellZ() == z));
		return server.computeOnServer(s -> DungeonData.get(s).abyssAltars().stream().filter(a -> a.cellX() == x && a.cellZ() == z).findFirst().orElseThrow());
	}

	/** At the eight towers of two cells. */
	private static void altars(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server) {
		context.runOnClient(client -> client.options.hideGui = true);
		int placed = 0;
		for (int i = 0; i < 2 * AbyssSites.TOWERS; i++) {
			int cell = i / AbyssSites.TOWERS;
			int tower = i % AbyssSites.TOWERS;
			Altar altar = go(context, server, cell, 0, tower);
			DungeonTheme theme = AbyssAltars.theme(cell, 0, tower);
			if (altar.base().isEmpty()) {
				System.out.println("[deep] no room for an altar at tower " + tower + " of cell " + cell);
				continue;
			}
			placed++;
			BlockPos base = altar.base().get();
			server.runOnServer(s -> {
				ServerLevel level = kingdom(s);
				check(level.getBlockState(DungeonAltars.altarBlock(base, altar.facing())).is(ModBlocks.DUNGEON_ALTAR), "the altar block");
				double far = GreatRuins.horizontal(AbyssSites.around(level, cell * AbyssSites.CELL, 0).get(1 + tower).centre(), base);
				check(far >= 21.0 && far <= 34.0, "beside its tower: " + far);
				Vec3 eye = base.relative(altar.facing(), 9).getBottomCenter().add(0.0, 5.0, 0.0);
				Vec3 look = base.getBottomCenter().add(0.0, 1.5, 0.0).subtract(eye);
				player(s).teleportTo(level, eye.x, eye.y, eye.z, Set.of(), (float) Math.toDegrees(Math.atan2(-look.x, look.z)),
						(float) -Math.toDegrees(Math.atan2(look.y, look.horizontalDistance())), true);
				System.out.println("[deep] altar of " + theme + " at " + base + " facing " + altar.facing() + ", " + far + " from its tower");
			});
			context.waitTicks(20);
			world.getClientLevel().waitForChunksRender();
			context.waitTicks(10);
			context.takeScreenshot("deep_view_altar_" + i + "_" + theme.id);
		}
		check(placed >= 7, "altars at " + placed + " of 8 towers");
		context.runOnClient(client -> client.options.hideGui = false);
	}

	// ---------------------------------------------------------------- the rooms

	private static BlockPos far(int plan) {
		return new BlockPos(-800_000 - plan * 1000, 0, 0);
	}

	/** Several of each, far away: every room can be walked to, and no wall has a hole. */
	private static void plans(MinecraftServer server) {
		ServerLevel level = server.getLevel(Dungeons.DUNGEON);
		for (int i = 0; i < 12; i++) {
			DungeonLayout plan = DungeonLayout.deep(5000 + i, DungeonTheme.DEEP.get(i % 3));
			long start = System.nanoTime();
			for (Room room : plan.rooms) {
				DungeonBuilder.build(level, plan, far(i), room);
			}
			System.out.println("[deep] plan " + i + " " + plan.theme + ": built in " + (System.nanoTime() - start) / 1_000_000 + " ms");
			for (Room room : plan.rooms) { // as if every fight were won and every riddle solved
				if (room.parent() >= 0 && plan.rooms.get(room.parent()).locks()) {
					DungeonBuilder.door(level, far(i), plan.rooms.get(room.parent()), room.fromParent(), false);
				}
			}
			DungeonClientTest.walk(level, plan, far(i));
			DungeonClientTest.flood(level, plan, far(i));
		}
	}

	private static void rooms(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server) {
		context.runOnClient(client -> client.options.hideGui = true);
		server.runCommand("gamemode spectator @p");
		for (int i = 0; i < 3; i++) {
			DungeonLayout plan = DungeonLayout.deep(5000 + i, DungeonTheme.DEEP.get(i));
			for (int index : new int[] {0, 1, 2, 5, 7, 8, 9}) {
				Room room = plan.rooms.get(index);
				BlockPos centre = far(i).offset(room.floor());
				Direction in = room.fromParent();
				server.runOnServer(s -> {
					Vec3 eye = centre.relative(in, -room.reach(in) + 1).getBottomCenter().add(0.0, 1.4, 0.0);
					player(s).teleportTo(s.getLevel(Dungeons.DUNGEON), eye.x, eye.y, eye.z, Set.of(), in.toYRot(), 3.0f, true);
				});
				context.waitFor(client -> client.level != null && client.level.dimension() == Dungeons.DUNGEON && client.screen == null, 1200);
				context.waitTicks(12);
				world.getClientLevel().waitForChunksRender();
				context.waitTicks(5);
				context.takeScreenshot("deep_view_" + plan.theme.id + "_" + index + "_" + room.type().name().toLowerCase(Locale.ROOT));
			}
		}
	}

	// ---------------------------------------------------------------- one of them from the altar to the gate home

	private static void use(MinecraftServer s, BlockPos altar) {
		ServerPlayer p = player(s);
		p.gameMode.useItemOn(p, p.level(), p.getMainHandItem(), InteractionHand.MAIN_HAND, new BlockHitResult(altar.getCenter(), Direction.UP, altar, false));
	}

	private static void hold(ServerPlayer p, ItemStack stack) {
		p.setItemInHand(InteractionHand.MAIN_HAND, stack);
	}

	private static void play(ClientGameTestContext context, TestServerContext server, DungeonTheme theme) {
		Altar altar = null;
		for (int cell = 0; altar == null; cell++) { // the first tower of that dungeon with an altar
			for (int tower = 0; tower < AbyssSites.TOWERS && altar == null; tower++) {
				altar = AbyssAltars.theme(cell, 0, tower) == theme ? go(context, server, cell, 0, tower) : null;
				altar = altar == null || altar.base().isEmpty() ? null : altar;
			}
		}
		BlockPos base = altar.base().orElseThrow();
		Direction facing = altar.facing();
		BlockPos block = DungeonAltars.altarBlock(base, facing);
		server.runCommand("gamemode survival @p");
		server.runCommand("effect give @p minecraft:resistance infinite 4 true");
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			BlockPos spot = base.relative(facing, 2);
			p.teleportTo(kingdom(s), spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, Set.of(), facing.getOpposite().toYRot(), 0.0f, true);
			CompanionContracts.recruit(kingdom(s), p, base.relative(facing, 3).getBottomCenter(), CompanionJob.WARRIOR).setInvulnerable(true);
			hold(p, new ItemStack(ModItems.ABYSS_SIGIL, DungeonAltarBlock.SIGILS));
			use(s, block);
			check(dungeon(s) == null && p.getMainHandItem().getCount() == DungeonAltarBlock.SIGILS, "sigils are for the castle");
			hold(p, new ItemStack(ModItems.FORGOTTEN_DUNGEON_KEY));
			use(s, block);
			check(dungeon(s) == null && p.getMainHandItem().getCount() == 1, "nor does the key of the other realm fit");
			hold(p, ItemStack.EMPTY);
			use(s, block);
		});
		context.waitTicks(5);
		context.takeScreenshot("deep_1_sealed");
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			hold(p, new ItemStack(ModItems.ABYSS_DUNGEON_KEY, 2));
			p.setShiftKeyDown(true);
			p.getMainHandItem().use(kingdom(s), p, InteractionHand.MAIN_HAND);
			p.setShiftKeyDown(false);
		});
		context.waitTicks(3);
		context.takeScreenshot("deep_1_key_points");
		server.runOnServer(s -> {
			check(AbyssAltars.nearest(kingdom(s), base).getFirst().pos().equals(base) && AbyssAltars.nearest(kingdom(s), base).size() == 3, "the key points here first, and to all three");
			use(s, block);
			check(dungeon(s) != null && player(s).getMainHandItem().getCount() == 1, "its key opens it, long before the king is beaten");
			check(dungeon(s).layout().theme == theme && dungeon(s).realm() == ModDimensions.ABYSSAL_KINGDOM, "the dungeon of this tower");
		});
		waitUntil(context, server, 400, "the gate opens", s -> dungeon(s).phase() == DungeonData.Phase.OPEN);
		context.waitTicks(20);
		context.takeScreenshot("deep_2_open");
		enter(context, server, base, facing);
		context.waitTicks(30);
		context.takeScreenshot("deep_3_entrance");
		server.runOnServer(s -> {
			check(companions(s.getLevel(Dungeons.DUNGEON)).size() == 1, "the companion came along");
			check(DungeonClientTest.left(player(s)) == DungeonRun.FORGOTTEN_HEALING, "how much healing there is");
		});
		for (int index : new int[] {1, 2, 3, 4, 6, 7, 8}) {
			if (server.computeOnServer(s -> dungeon(s).layout().rooms.get(index).type() == DungeonLayout.Type.RIDDLE)) {
				solve(context, server, index);
				continue;
			}
			server.runOnServer(s -> enterRoom(s, dungeon(s).layout().rooms.get(index)));
			waitUntil(context, server, 300, "monsters in room " + index, s -> !monsters(s).isEmpty());
			for (int i = 0; !server.computeOnServer(s -> dungeon(s).cleared(index)); i++) {
				check(i < 60, "room " + index + " can be won");
				context.waitTicks(20);
				server.runOnServer(s -> monsters(s).forEach(m -> {
					m.setInvulnerable(false);
					m.kill(s.getLevel(Dungeons.DUNGEON));
				}));
			}
		}
		context.waitTicks(30);
		context.takeScreenshot("deep_4_won");
		server.runOnServer(s -> {
			check(dungeon(s).completed(), "completed");
			Room last = dungeon(s).layout().last();
			BlockPos gate = DungeonBuilder.arrival(dungeon(s).origin(), last).relative(last.fromParent(), 3);
			check(player(s).level().getBlockState(gate).is(ModBlocks.DUNGEON_GATE), "the gate home");
			player(s).teleportTo(gate.getX() + 0.5, gate.getY(), gate.getZ() + 0.5);
		});
		context.waitFor(client -> client.level != null && client.level.dimension() == ModDimensions.ABYSSAL_KINGDOM && client.screen == null, 1200);
		context.waitTicks(20);
		server.runOnServer(s -> {
			check(player(s).blockPosition().closerThan(base, 4.0), "back at the altar");
			Dungeons.startClosing(kingdom(s), DungeonData.get(s), dungeon(s));
		});
		waitUntil(context, server, 1500, "the dungeon is taken down", s -> dungeon(s) == null);
		server.runOnServer(s -> check(!kingdom(s).getBlockState(block).getValue(DungeonAltarBlock.LIT) && kingdom(s).getBlockState(base.relative(facing, -2)).isAir(), "the altar waits for a new key"));
		System.out.println("[deep] done");
	}

	// ---------------------------------------------------------------- riddles

	private static boolean onwardSealed(MinecraftServer s, int index) {
		Room room = dungeon(s).layout().rooms.get(index);
		return dungeon(s).layout().childrenOf(room).stream().allMatch(child -> DungeonClientTest.sealed(s, room, child.fromParent()));
	}

	/** Goes there and touches what is right until it is solved, as a player would: with the hand, one thing after the other. */
	private static void solve(ClientGameTestContext context, TestServerContext server, int index) {
		server.runOnServer(s -> {
			enterRoom(s, dungeon(s).layout().rooms.get(index));
			check(onwardSealed(s, index), "the way on is sealed before riddle " + index + " is solved");
		});
		for (int i = 0; !server.computeOnServer(s -> dungeon(s).cleared(index)); i++) {
			check(i < 250, "riddle " + index + " can be solved");
			server.runOnServer(s -> {
				List<RiddleProp> next = Riddles.solution(dungeon(s), dungeon(s).layout().rooms.get(index));
				if (!next.isEmpty()) {
					next.getFirst().interact(player(s), InteractionHand.MAIN_HAND, Vec3.ZERO);
				}
			});
			context.waitTicks(8);
		}
		server.runOnServer(s -> check(!onwardSealed(s, index), "the way on is open after riddle " + index));
	}

	/** Stands where one sees all of it. */
	private static void look(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server, int index, String name) {
		look(context, world, server, index, name, -8);
	}

	private static void look(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server, int index, String name, int forward) {
		server.runCommand("title @p clear");
		server.runOnServer(s -> player(s).getInventory().clearContent());
		server.runOnServer(s -> {
			Room room = dungeon(s).layout().rooms.get(index);
			BlockPos spot = dungeon(s).origin().offset(room.floor()).relative(room.fromParent(), forward);
			player(s).teleportTo(player(s).level(), spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, Set.of(), room.fromParent().toYRot(), -4.0f, true);
		});
		context.waitTicks(15);
		world.getClientLevel().waitForChunksRender();
		context.waitTicks(3);
		context.takeScreenshot("riddles_" + name);
	}

	/** Touches something that is wrong, or uses the touches of the lamps up; then waits until it begins again. */
	private static void fail(ClientGameTestContext context, TestServerContext server, int index, String name) {
		boolean burnt = false;
		boolean fought = false;
		for (int round = 0; !(burnt && fought); round++) {
			check(round < 14, "both things happen to those who are wrong: burnt " + burnt + ", attacked " + fought);
			server.runOnServer(s -> player(s).setHealth(player(s).getMaxHealth()));
			List<RiddleProp> before = server.computeOnServer(s -> Riddles.props(dungeon(s), dungeon(s).layout().rooms.get(index)));
			for (int i = 0; server.computeOnServer(s -> Riddles.props(dungeon(s), dungeon(s).layout().rooms.get(index)).stream().noneMatch(p -> p.act() == RiddleProp.Act.NO)); i++) {
				check(i < 60, "it can be got wrong");
				server.runOnServer(s -> {
					Room room = dungeon(s).layout().rooms.get(index);
					List<RiddleProp> right = Riddles.solution(dungeon(s), room);
					if (!right.isEmpty()) {
						Riddles.props(dungeon(s), room).stream().filter(p -> !right.contains(p)).findFirst().orElseThrow().interact(player(s), InteractionHand.MAIN_HAND, Vec3.ZERO);
					}
				});
				context.waitTicks(8);
			}
			for (int i = 0; server.computeOnServer(s -> Riddles.props(dungeon(s), dungeon(s).layout().rooms.get(index)).equals(before)); i++) {
				check(i < 60, "it begins again");
				if (server.computeOnServer(s -> player(s).getHealth() < player(s).getMaxHealth() && monsters(s).isEmpty()) && !burnt) {
					burnt = true;
					context.takeScreenshot("riddles_" + name + "_burnt");
				}
				if (server.computeOnServer(s -> !monsters(s).isEmpty())) {
					if (!fought) {
						fought = true;
						context.waitTicks(10);
						context.takeScreenshot("riddles_" + name + "_attacked");
						server.runOnServer(s -> check(DungeonClientTest.sealed(s, dungeon(s).layout().rooms.get(index), dungeon(s).layout().rooms.get(index).fromParent().getOpposite()), "no way out of it"));
					}
					server.runOnServer(DeepClientTest::strikeDown);
				}
				context.waitTicks(10);
			}
			server.runOnServer(s -> {
				check(!dungeon(s).cleared(index) && onwardSealed(s, index), "a wrong answer opens nothing");
				check(!DungeonClientTest.sealed(s, dungeon(s).layout().rooms.get(index), dungeon(s).layout().rooms.get(index).fromParent().getOpposite()), "but one can go back");
			});
		}
	}

	private static void strikeDown(MinecraftServer s) {
		monsters(s).forEach(m -> {
			m.setInvulnerable(false);
			m.kill(s.getLevel(Dungeons.DUNGEON));
		});
	}

	private static long chests(MinecraftServer s, Room room) {
		return BlockPos.betweenClosedStream(room.inside(dungeon(s).origin())).filter(p -> s.getLevel(Dungeons.DUNGEON).getBlockState(p).is(Blocks.CHEST)).count();
	}

	/** Three dungeons, so that all four riddles come up and each of the three doors is opened once. */
	private static void riddles(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server) {
		Set<DungeonLayout.Riddle> seen = EnumSet.noneOf(DungeonLayout.Riddle.class);
		for (int fate = 0; fate < 3; fate++) {
			DungeonTheme theme = DungeonTheme.DEEP.get(fate);
			Altar altar = null;
			for (int tower = 0; tower < 2 * AbyssSites.TOWERS && altar == null; tower++) {
				int cell = tower / AbyssSites.TOWERS;
				altar = AbyssAltars.theme(cell, 0, tower % AbyssSites.TOWERS) == theme ? go(context, server, cell, 0, tower % AbyssSites.TOWERS) : null;
				altar = altar == null || altar.base().isEmpty() ? null : altar;
			}
			BlockPos base = altar.base().orElseThrow();
			Direction facing = altar.facing();
			long seed = 0; // the lamps and the statues in the first, the lights in the second
			DungeonLayout.Riddle wanted = fate == 0 ? DungeonLayout.Riddle.LAMPS : DungeonLayout.Riddle.ORDER;
			DungeonLayout.Riddle other = fate == 1 ? DungeonLayout.Riddle.LAMPS : DungeonLayout.Riddle.TRUE_ONE;
			while (true) {
				DungeonLayout plan = DungeonLayout.deep(seed, theme);
				List<DungeonLayout.Riddle> kinds = plan.rooms.stream().filter(r -> r.type() == DungeonLayout.Type.RIDDLE).map(plan::riddle).toList();
				if (kinds.contains(wanted) && kinds.contains(other)) {
					break;
				}
				seed++;
			}
			long chosen = seed;
			server.runCommand("gamemode survival @p");
			server.runCommand("effect give @p minecraft:regeneration 1 0 true");
			server.runOnServer(s -> {
				player(s).teleportTo(kingdom(s), base.relative(facing, 2).getX() + 0.5, base.getY(), base.relative(facing, 2).getZ() + 0.5, Set.of(), facing.getOpposite().toYRot(), 0.0f, true);
				var failed = Dungeons.open(kingdom(s), DungeonAltars.altarBlock(base, facing), chosen);
				check(failed.isEmpty() && dungeon(s).layout().theme == theme, "open: " + failed);
			});
			waitUntil(context, server, 400, "the gate opens", s -> dungeon(s).phase() == DungeonData.Phase.OPEN);
			enter(context, server, base, facing);
			for (int index : new int[] {1, 3, 6}) {
				DungeonLayout.Riddle riddle = server.computeOnServer(s -> dungeon(s).layout().riddle(dungeon(s).layout().rooms.get(index)));
				String name = theme.id + "_" + index + "_" + riddle.name().toLowerCase(Locale.ROOT);
				look(context, world, server, index, name);
				check(server.computeOnServer(s -> Riddles.words(dungeon(s), dungeon(s).layout().rooms.get(index))).size() >= 3, "the room says what is to be done");
				check(context.computeOnClient(client -> {
					int boards = 0;
					for (var entity : client.level.entitiesForRendering()) {
						boards += entity instanceof RiddleProp prop && prop.kind() == RiddleProp.Kind.BOARD && prop.distanceTo(client.player) > 7.0f
								&& client.getEntityRenderDispatcher().shouldRender(prop, client.gameRenderer.getMainCamera().getCullFrustum(), client.player.getX(), client.player.getEyeY(), client.player.getZ()) ? 1 : 0;
					}
					return boards;
				}) == 1, "what is written can be seen from the way in");
				if (riddle == DungeonLayout.Riddle.TRUE_ONE) {
					look(context, world, server, index, name + "_near", -3);
				}
				if (riddle == DungeonLayout.Riddle.DOORS) {
					doors(context, server, index, fate, name);
				} else {
					if (riddle == DungeonLayout.Riddle.ORDER) {
						waitUntil(context, server, 300, "a light", s -> Riddles.props(dungeon(s), dungeon(s).layout().rooms.get(index)).stream().anyMatch(p -> p.act() == RiddleProp.Act.SHINE));
						context.takeScreenshot("riddles_" + name + "_shines");
					}
					if (seen.add(riddle)) {
						fail(context, server, index, name);
					}
					solve(context, server, index);
				}
				context.waitTicks(20);
				look(context, world, server, index, name + "_solved");
			}
			// going out and coming back
			server.runOnServer(s -> enterRoom(s, dungeon(s).layout().rooms.get(0)));
			context.waitTicks(20);
			server.runOnServer(s -> {
				for (int index : new int[] {1, 3, 6}) {
					Room room = dungeon(s).layout().rooms.get(index);
					check(index == 1 || Riddles.props(dungeon(s), room).isEmpty(), "nothing stands in riddle room " + index + " while nobody is near");
				}
				Dungeons.startClosing(kingdom(s), DungeonData.get(s), dungeon(s));
			});
			waitUntil(context, server, 1500, "the dungeon is taken down", s -> dungeon(s) == null);
			server.runOnServer(s -> {
				int left = 0;
				for (var entity : s.getLevel(Dungeons.DUNGEON).getAllEntities()) {
					left += entity instanceof RiddleProp ? 1 : 0;
				}
				check(left == 0, left + " things left behind");
			});
			context.waitFor(client -> client.level != null && client.level.dimension() == ModDimensions.ABYSSAL_KINGDOM && client.screen == null, 1200);
		}
		check(seen.size() == 3, "all riddles: " + seen);
		System.out.println("[deep] riddles done");
	}

	/** Opens the good (0), bad (1) or very bad one (2). */
	private static void doors(ClientGameTestContext context, TestServerContext server, int index, int fate, String name) {
		server.runOnServer(s -> {
			Room room = dungeon(s).layout().rooms.get(index);
			check(onwardSealed(s, index) && chests(s, room) == 0, "nothing is given away");
			Riddles.behindDoors(dungeon(s), room).get(fate).interact(player(s), InteractionHand.MAIN_HAND, Vec3.ZERO);
		});
		context.waitTicks(20);
		context.takeScreenshot("riddles_" + name + "_opens");
		if (fate > 0) {
			waitUntil(context, server, 300, "monsters come out", s -> !monsters(s).isEmpty());
			context.waitTicks(10);
			context.takeScreenshot("riddles_" + name + "_monsters");
			server.runOnServer(s -> {
				int tier = dungeon(s).layout().riddleTier(dungeon(s).layout().rooms.get(index));
				check(monsters(s).size() == (fate == 1 ? 3 + tier + tier / 3 : 1 + tier), "how many of them come: " + monsters(s).size() + " at tier " + tier);
				check(!dungeon(s).cleared(index) && chests(s, dungeon(s).layout().rooms.get(index)) == 0, "not before they are beaten");
			});
		}
		for (int i = 0; !server.computeOnServer(s -> dungeon(s).cleared(index)); i++) {
			check(i < 60, "the doors can be got past");
			server.runOnServer(DeepClientTest::strikeDown);
			context.waitTicks(10);
		}
		server.runOnServer(s -> {
			check(chests(s, dungeon(s).layout().rooms.get(index)) == (fate == 1 ? 0 : 1), "treasure behind the good one, and left by the guardian");
			check(!onwardSealed(s, index), "the way on is open");
		});
	}
}
