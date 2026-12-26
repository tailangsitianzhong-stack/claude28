package com.delversrealm.test.client;

import static com.delversrealm.test.client.DungeonClientTest.check;
import static com.delversrealm.test.client.DungeonClientTest.companions;
import static com.delversrealm.test.client.DungeonClientTest.dungeon;
import static com.delversrealm.test.client.DungeonClientTest.enter;
import static com.delversrealm.test.client.DungeonClientTest.enterRoom;
import static com.delversrealm.test.client.DungeonClientTest.left;
import static com.delversrealm.test.client.DungeonClientTest.monsters;
import static com.delversrealm.test.client.DungeonClientTest.player;
import static com.delversrealm.test.client.DungeonClientTest.waitUntil;

import com.delversrealm.companion.CompanionItems;
import com.delversrealm.block.ModBlocks;
import com.delversrealm.companion.CompanionContracts;
import com.delversrealm.companion.CompanionJob;
import com.delversrealm.dungeon.ClockCannon;
import com.delversrealm.dungeon.Course;
import com.delversrealm.dungeon.Course.Stone;
import com.delversrealm.dungeon.CourseDevice;
import com.delversrealm.dungeon.CourseWork;
import com.delversrealm.dungeon.CourseWork.Kind;
import com.delversrealm.dungeon.Crossing;
import com.delversrealm.dungeon.Courses;
import com.delversrealm.dungeon.DungeonAltars;
import com.delversrealm.dungeon.DungeonBuilder;
import com.delversrealm.dungeon.DungeonData;
import com.delversrealm.dungeon.DungeonData.Altar;
import com.delversrealm.dungeon.DungeonData.Dungeon;
import com.delversrealm.dungeon.DungeonLayout;
import com.delversrealm.dungeon.DungeonLayout.Room;
import com.delversrealm.dungeon.DungeonLayout.Type;
import com.delversrealm.dungeon.DungeonRun;
import com.delversrealm.dungeon.DungeonTheme;
import com.delversrealm.dungeon.Dungeons;
import com.delversrealm.dungeon.RuinAltars;
import com.delversrealm.dungeon.TimeCore;
import com.delversrealm.dungeon.WaypointStele;
import com.delversrealm.enemy.ClockworkRegent;
import com.delversrealm.dungeon.SpiritLantern;
import com.delversrealm.enemy.CogMoth;
import com.delversrealm.enemy.DungeonMonster;
import com.delversrealm.enemy.MistMirage;
import com.delversrealm.enemy.MistSovereign;
import com.delversrealm.enemy.TombScarab;
import com.delversrealm.enemy.TrialPharaoh;
import com.delversrealm.enemy.WardedBoss;
import com.delversrealm.item.ModItems;
import com.delversrealm.item.InfusedKey;
import com.delversrealm.item.Infusion;
import com.delversrealm.item.Techniques;
import com.delversrealm.item.TridentRush;
import com.delversrealm.item.WeaponSwings;
import com.delversrealm.ruins.GreatRuins;
import com.delversrealm.storage.ModComponents;
import com.delversrealm.world.ModDimensions;
import net.minecraft.world.entity.Mob;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.client.CameraType;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

/** The dungeons of the Forgotten Ruins: "chasm", "chasm_tomb" and "chasm_mist" play each from its altar to the gate home, "regent", "pharaoh" and "sovereign" only the masters of the three (with "_more": only the harder chasms of several others), "sun_clocktower", "sun_tomb" and "sun_mist" cross the last chasms of the three opened with a sunlit key and beat their masters, "chasm_view" looks at all three and at their altars. */
public class ChasmClientTest implements FabricClientGameTest {
	private static ServerLevel ruins(MinecraftServer server) {
		return server.getLevel(ModDimensions.FORGOTTEN_RUINS);
	}

	@Override
	public void runTest(ClientGameTestContext context) {
		Map<String, DungeonTheme> suites = new LinkedHashMap<>();
		suites.put("chasm", DungeonTheme.CLOCKTOWER);
		suites.put("chasm_tomb", DungeonTheme.TOMB);
		suites.put("chasm_mist", DungeonTheme.MIST);
		suites.put("chasm_view", null);
		suites.put("regent", DungeonTheme.CLOCKTOWER);
		suites.put("pharaoh", DungeonTheme.TOMB);
		suites.put("sovereign", DungeonTheme.MIST);
		suites.put("sun_clocktower", DungeonTheme.CLOCKTOWER);
		suites.put("sun_tomb", DungeonTheme.TOMB);
		suites.put("sun_mist", DungeonTheme.MIST);
		for (Map.Entry<String, DungeonTheme> suite : suites.entrySet()) {
			boolean more = (suite.getKey() + "_more").equals(System.getenv("DR_CLIENT_TEST"));
			if (!more && !CavernsClientTest.enabled(suite.getKey())) {
				continue;
			}
			try (TestSingleplayerContext world = context.worldBuilder().create()) {
				TestServerContext server = world.getServer();
				for (String cmd : new String[] {"gamerule spawn_mobs false", "difficulty normal", "gamemode creative @p"}) {
					server.runCommand(cmd);
				}
				if (List.of("regent", "pharaoh", "sovereign").contains(suite.getKey())) {
					only(context, server, suite.getValue());
				} else if (suite.getKey().startsWith("sun_")) {
					sunlit(context, server, suite.getValue());
				} else if (more) {
					more(context, server, suite.getValue());
				} else if (suite.getValue() != null) {
					play(context, server, suite.getValue());
				} else {
					server.runOnServer(ChasmClientTest::plans);
					altars(context, world, server);
					rooms(context, world, server);
				}
			}
		}
	}

	// ---------------------------------------------------------------- the altars

	/** Goes to the nearest altar of that dungeon and waits until it stands there. */
	private static Altar go(ClientGameTestContext context, TestServerContext server, DungeonTheme theme) {
		BlockPos target = server.computeOnServer(s -> {
			for (int far = 0; far < 8; far++) { // each part of the realm is large
				for (Direction d : Direction.Plane.HORIZONTAL) {
					for (RuinAltars.Found found : RuinAltars.nearest(ruins(s), BlockPos.ZERO.relative(d, far * 600))) {
						if (found.theme() == theme) {
							return found.pos();
						}
					}
				}
			}
			throw new AssertionError("no ruin of " + theme);
		});
		server.runOnServer(s -> {
			player(s).getAbilities().flying = true;
			player(s).onUpdateAbilities();
			player(s).teleportTo(ruins(s), target.getX() + 0.5, target.getY() + 32.0, target.getZ() + 0.5, Set.of(), 0.0f, 60.0f, true);
		});
		context.waitFor(client -> client.level != null && client.level.dimension() == ModDimensions.FORGOTTEN_RUINS && client.screen == null, 2400);
		int cx = Math.floorDiv(target.getX(), GreatRuins.CELL);
		int cz = Math.floorDiv(target.getZ(), GreatRuins.CELL);
		waitUntil(context, server, 1200, "the altar of " + theme, s -> DungeonData.get(s).ruinAltars().stream().anyMatch(a -> a.cellX() == cx && a.cellZ() == cz));
		return server.computeOnServer(s -> DungeonData.get(s).ruinAltars().stream().filter(a -> a.cellX() == cx && a.cellZ() == cz).findFirst().orElseThrow());
	}

	private static void altars(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server) {
		context.runOnClient(client -> client.options.hideGui = true);
		for (DungeonTheme theme : DungeonTheme.FORGOTTEN) {
			Altar altar = go(context, server, theme);
			check(altar.base().isPresent(), "there was room for the altar of " + theme);
			BlockPos base = altar.base().get();
			server.runOnServer(s -> {
				ServerLevel level = ruins(s);
				check(level.getBlockState(DungeonAltars.altarBlock(base, altar.facing())).is(ModBlocks.DUNGEON_ALTAR), "the altar block");
				double far = GreatRuins.horizontal(GreatRuins.site(level, altar.cellX(), altar.cellZ()).centre(), base);
				check(far >= 20.0 && far <= 29.0, "beside its ruin: " + far);
				Vec3 eye = base.relative(altar.facing(), 4).getBottomCenter().add(0.0, 2.0, 0.0);
				Vec3 middle = base.getBottomCenter().add(0.0, 1.5, 0.0);
				for (int back = 11; back >= 5; back--) { // from as far as no leaves are in the way
					for (int side = -5; side <= 5; side++) {
						Vec3 from = base.relative(altar.facing(), back).relative(altar.facing().getClockWise(), side).getBottomCenter().add(0.0, back * 0.45, 0.0);
						if (from.distanceTo(middle) > eye.distanceTo(middle) && level.getBlockState(BlockPos.containing(from)).isAir()
								&& level.clip(new ClipContext(from, middle, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, player(s))).getType() == HitResult.Type.MISS) {
							eye = from;
						}
					}
				}
				Vec3 look = middle.subtract(eye);
				player(s).teleportTo(level, eye.x, eye.y, eye.z, Set.of(), (float) Math.toDegrees(Math.atan2(-look.x, look.z)),
						(float) -Math.toDegrees(Math.atan2(look.y, look.horizontalDistance())), true);
				System.out.println("[chasm] altar of " + theme + " at " + base + " facing " + altar.facing() + ", ruin " + GreatRuins.site(level, altar.cellX(), altar.cellZ()));
			});
			context.waitTicks(20);
			world.getClientLevel().waitForChunksRender();
			context.waitTicks(10);
			context.takeScreenshot("chasm_view_altar_" + theme.id);
		}
		context.runOnClient(client -> client.options.hideGui = false);
	}

	// ---------------------------------------------------------------- the rooms

	/** Several of each, far away: no wall has a hole, and there is room to stand and to jump on every stone. */
	private static void plans(MinecraftServer server) {
		ServerLevel level = server.getLevel(Dungeons.DUNGEON);
		for (int i = 0; i < 9; i++) {
			DungeonLayout plan = DungeonLayout.forgotten(3000 + i, DungeonTheme.FORGOTTEN.get(i % 3));
			BlockPos origin = far(i);
			long start = System.nanoTime();
			for (Room room : plan.rooms) {
				DungeonBuilder.build(level, plan, origin, room);
			}
			System.out.println("[chasm] plan " + i + " " + plan.theme + ": built in " + (System.nanoTime() - start) / 1_000_000 + " ms");
			for (Room room : plan.rooms) { // as if every fight were won
				if (room.parent() >= 0 && plan.rooms.get(room.parent()).isFight()) {
					DungeonBuilder.door(level, origin, plan.rooms.get(room.parent()), room.fromParent(), false);
				}
				if (room.type() == Type.COURSE) {
					for (Stone stone : Course.of(plan, room).way()) {
						for (BlockPos pos : BlockPos.betweenClosed(origin.offset(room.floor()).offset(stone.x(), stone.y(), stone.z()),
								origin.offset(room.floor()).offset(stone.x() + stone.wx() - 1, stone.y() + 3, stone.z() + stone.wz() - 1))) {
							boolean stele = level.getBlockState(pos).is(ModBlocks.WAYPOINT_STELE);
							check(level.getBlockState(pos).isAir() || stele && stone.wx() + stone.wz() > 6, "room to stand at " + pos);
							check(pos.getY() > origin.getY() + room.floor().getY() + stone.y() || level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP), "something to stand on at " + pos);
						}
					}
				} else if (room.type() == Type.REST) {
					Direction on = plan.childrenOf(room).getFirst().fromParent();
					for (int w = -1; w <= 1; w++) {
						check(level.getBlockState(origin.offset(room.floor()).relative(on, room.reach(on)).relative(on.getClockWise(), w)).isAir(), "the way on from the fire is free");
					}
				}
			}
			DungeonClientTest.flood(level, plan, origin);
		}
	}

	private static BlockPos far(int plan) {
		return new BlockPos(-600_000 - plan * 1000, 0, 0);
	}

	private static void rooms(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server) {
		context.runOnClient(client -> client.options.hideGui = true);
		server.runCommand("gamemode spectator @p");
		for (int i = 0; i < 3; i++) {
			DungeonLayout plan = DungeonLayout.forgotten(3000 + i, DungeonTheme.FORGOTTEN.get(i));
			for (int index : new int[] {1, 3, 5, 6, 9, 11}) {
				Room room = plan.rooms.get(index);
				BlockPos centre = far(i).offset(room.floor());
				Direction in = room.fromParent();
				boolean course = room.type() == Type.COURSE;
				server.runOnServer(s -> {
					Vec3 eye = centre.relative(in, -room.reach(in) + 1).getBottomCenter().add(0.0, course ? 4.5 : 1.2, 0.0);
					player(s).teleportTo(s.getLevel(Dungeons.DUNGEON), eye.x, eye.y, eye.z, Set.of(), in.toYRot(), course ? 32.0f : 8.0f, true);
				});
				context.waitFor(client -> client.level != null && client.level.dimension() == Dungeons.DUNGEON && client.screen == null, 1200);
				context.waitTicks(12);
				world.getClientLevel().waitForChunksRender();
				context.waitTicks(5);
				context.takeScreenshot("chasm_view_" + plan.theme.id + "_" + index + "_" + room.type().name().toLowerCase(java.util.Locale.ROOT));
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
		Altar altar = go(context, server, theme);
		BlockPos base = altar.base().orElseThrow();
		Direction facing = altar.facing();
		BlockPos block = DungeonAltars.altarBlock(base, facing);
		server.runCommand("gamemode survival @p");
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			BlockPos spot = base.relative(facing, 2);
			p.teleportTo(ruins(s), spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, Set.of(), facing.getOpposite().toYRot(), 0.0f, true);
			CompanionContracts.recruit(ruins(s), p, base.relative(facing, 3).getBottomCenter(), CompanionJob.WARRIOR);
			hold(p, new ItemStack(ModItems.DUNGEON_KEY));
			use(s, block);
			check(dungeon(s) == null && p.getMainHandItem().getCount() == 1, "an ordinary dungeon key does nothing here");
			hold(p, new ItemStack(ModItems.FORGOTTEN_DUNGEON_KEY, 2));
			p.getMainHandItem().use(ruins(s), p, InteractionHand.MAIN_HAND);
		});
		context.waitTicks(10);
		context.takeScreenshot("chasm_1_key_points");
		server.runOnServer(s -> {
			player(s).setShiftKeyDown(true);
			player(s).getMainHandItem().use(ruins(s), player(s), InteractionHand.MAIN_HAND);
			player(s).setShiftKeyDown(false);
		});
		context.waitTicks(3);
		context.takeScreenshot("chasm_1_key_points_to_all");
		server.runOnServer(s -> {
			use(s, block);
			check(dungeon(s) != null && player(s).getMainHandItem().getCount() == 1, "its own key opens it");
			check(dungeon(s).layout().theme == theme && dungeon(s).realm() == ModDimensions.FORGOTTEN_RUINS, "the dungeon of this part of the realm");
		});
		waitUntil(context, server, 400, "the gate opens", s -> dungeon(s).phase() == DungeonData.Phase.OPEN);
		context.waitTicks(20);
		context.takeScreenshot("chasm_2_open");
		enter(context, server, base, facing);
		context.waitTicks(30);
		context.takeScreenshot("chasm_3_inside");
		server.runOnServer(s -> {
			// whether it is still loaded out there does not matter; at the end it has to be found where it was
			System.out.println("[chasm] companions inside " + companions(s.getLevel(Dungeons.DUNGEON)).size() + ", loaded outside " + companions(ruins(s)).size());
			check(companions(s.getLevel(Dungeons.DUNGEON)).isEmpty(), "the companion waits outside");
			ServerPlayer p = player(s);
			check(left(p) == DungeonRun.FORGOTTEN_HEALING, "less healing than elsewhere: " + left(p));
			check(Courses.isForgotten(p), "the rules of these dungeons");
			forbidden(p);
		});
		List<Room> rooms = server.computeOnServer(s -> dungeon(s).layout().rooms);
		int falls = 0;
		for (Room room : rooms) {
			switch (room.type()) {
				case COURSE -> {
					if (room.index() == 1) {
						fall(context, server, room);
					}
					falls += cross(context, server, room);
				}
				case COMBAT -> fight(context, server, room);
				case REST -> rest(context, server, room);
				default -> {
				}
			}
		}
		System.out.println("[chasm] fell " + falls + " times in all seven rooms");
		again(context, server, base, facing);
		master(context, server, rooms.getLast(), base);
	}

	/** Crosses the chasms with more than one kind of work in several dungeons, always the same ones. */
	private static void more(ClientGameTestContext context, TestServerContext server, DungeonTheme theme) {
		Altar altar = go(context, server, theme);
		BlockPos base = altar.base().orElseThrow();
		Direction facing = altar.facing();
		server.runCommand("gamemode survival @p");
		int falls = 0;
		int crossed = 0;
		for (long seed = 1; seed <= 4; seed++) {
			long plan = seed;
			server.runOnServer(s -> {
				BlockPos spot = base.relative(facing, 2);
				player(s).teleportTo(ruins(s), spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, Set.of(), facing.getOpposite().toYRot(), 0.0f, true);
				check(Dungeons.open(ruins(s), DungeonAltars.altarBlock(base, facing), plan).isEmpty(), "opened");
			});
			waitUntil(context, server, 400, "the gate opens", s -> dungeon(s).phase() == DungeonData.Phase.OPEN);
			context.waitTicks(20);
			enter(context, server, base, facing);
			context.waitTicks(20);
			System.out.println("[chasm] dungeon " + seed);
			for (Room room : server.computeOnServer(s -> dungeon(s).layout().rooms)) {
				if (room.type() == DungeonLayout.Type.COURSE && room.index() >= 5) {
					falls += cross(context, server, room);
					crossed++;
				}
			}
			server.runOnServer(s -> Dungeons.startClosing(ruins(s), DungeonData.get(s), dungeon(s)));
			waitUntil(context, server, 1500, "the dungeon is taken down", s -> dungeon(s) == null);
			context.waitFor(client -> client.level != null && client.level.dimension() == ModDimensions.FORGOTTEN_RUINS && client.screen == null, 1200);
		}
		System.out.println("[chasm] fell " + falls + " times in " + crossed + " rooms");
	}

	/** Everything that would carry somebody over a chasm. */
	private static void forbidden(ServerPlayer p) {
		hold(p, new ItemStack(Items.ENDER_PEARL, 3));
		p.gameMode.useItem(p, p.level(), p.getMainHandItem(), InteractionHand.MAIN_HAND);
		check(p.getMainHandItem().getCount() == 3 && p.level().getEntities(EntityType.ENDER_PEARL, e -> true).isEmpty(), "no ender pearls");
		hold(p, new ItemStack(Items.WIND_CHARGE, 3));
		p.gameMode.useItem(p, p.level(), p.getMainHandItem(), InteractionHand.MAIN_HAND);
		check(p.getMainHandItem().getCount() == 3, "no wind charges");
		p.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.ELYTRA));
		p.setOnGround(false);
		check(!p.tryToStartFallFlying() && !p.isFallFlying(), "no wings");
		p.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
		hold(p, new ItemStack(ModItems.POSEIDON_TRIDENT));
		check(!TridentRush.start(p), "no rush");
		hold(p, new ItemStack(ModItems.MIST_LONGBOW));
		check(!Techniques.press(p, WeaponSwings.SECOND), "no leap back");
		check(Techniques.press(p, WeaponSwings.THIRD), "but what stays where it is may be done");
		hold(p, new ItemStack(ModItems.THUNDER_SWORD));
		check(!Techniques.press(p, WeaponSwings.THIRD) && !Techniques.press(p, WeaponSwings.SECOND), "no blinking");
		hold(p, new ItemStack(CompanionItems.COMPANION_CONTRACT));
		BlockPos floor = p.blockPosition().below();
		p.gameMode.useItemOn(p, p.level(), p.getMainHandItem(), InteractionHand.MAIN_HAND, new BlockHitResult(floor.getCenter(), Direction.UP, floor, false));
		check(p.getMainHandItem().is(CompanionItems.COMPANION_CONTRACT) && companions(p.level()).isEmpty(), "no companions from contracts either");
		hold(p, ItemStack.EMPTY);
	}

	private static Vec3 top(BlockPos centre, Stone stone) {
		return new Vec3(centre.getX() + stone.middleX(), centre.getY() + stone.y(), centre.getZ() + stone.middleZ());
	}

	/** Off the first stone: two hearts, whatever one wears, and back at the steles. */
	private static void fall(ClientGameTestContext context, TestServerContext server, Room room) {
		server.runOnServer(s -> enterRoom(s, room));
		waitUntil(context, server, 60, "the checkpoint", s -> DungeonRun.of(player(s)).orElseThrow().checkpoint() == room.index());
		context.waitTicks(5);
		context.takeScreenshot("chasm_4_checkpoint");
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			p.setHealth(p.getMaxHealth());
			p.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.NETHERITE_CHESTPLATE));
			p.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 200, 3));
			p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 2000));
			p.addEffect(new MobEffectInstance(MobEffects.JUMP_BOOST, 2000));
			BlockPos centre = dungeon(s).origin().offset(room.floor());
			Vec3 over = null;
			for (int x = -9; x <= 9 && over == null; x++) { // where there is nothing for two blocks around
				for (int z = -9; z <= 9 && over == null; z++) {
					Stone here = new Stone(x, z, 1, 1, 0);
					if (Course.of(dungeon(s).layout(), room).way().stream().allMatch(stone -> stone.gap(here) >= 2.0)) {
						over = centre.offset(x, 1, z).getBottomCenter();
					}
				}
			}
			p.teleportTo(over.x, over.y, over.z);
		});
		waitUntil(context, server, 100, "back at the checkpoint", s -> player(s).getHealth() < player(s).getMaxHealth());
		context.waitTicks(3);
		context.takeScreenshot("chasm_5_back");
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			check(p.getHealth() == p.getMaxHealth() - Courses.HURT, "exactly two hearts in spite of armour and resistance: " + p.getHealth());
			Vec3 place = dungeon(s).origin().offset(room.floor()).relative(room.fromParent(), 1 - room.reach(room.fromParent())).getBottomCenter();
			check(p.position().distanceTo(place) < 1.0, "on the ledge: " + p.position() + " instead of " + place);
			check(!p.hasEffect(MobEffects.SLOW_FALLING) && !p.hasEffect(MobEffects.JUMP_BOOST), "no light feet over a chasm");
			p.removeAllEffects();
			p.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
			p.setHealth(p.getMaxHealth());
		});
	}

	/** Runs and jumps from ledge to ledge with the keys a player has; returns how often that ended in the chasm. */
	private static int cross(ClientGameTestContext context, TestServerContext server, Room room) {
		BlockPos centre = server.computeOnServer(s -> dungeon(s).origin().offset(room.floor()));
		Course course = server.computeOnServer(s -> Course.of(dungeon(s).layout(), room));
		int tier = server.computeOnServer(s -> dungeon(s).layout().tier(room));
		Crossing crossing = new Crossing(course, false, Crossing.spare(tier));
		List<Stone> way = course.way();
		server.runOnServer(s -> {
			if (!s.getLevel(Dungeons.DUNGEON).equals(player(s).level())) {
				throw new AssertionError("left the dungeon");
			}
			enterRoom(s, room);
		});
		context.waitTicks(20);
		look(context, server, room, course, centre);
		if (room.index() <= 4) {
			struck(context, server, room, course, centre);
		}
		int falls = 0;
		int at = 0;
		int ticks = 0;
		double lane = 0.0;
		float health = server.computeOnServer(s -> player(s).getHealth());
		while (at < way.size() - 1) {
			double next = hop(context, centre, course, crossing, at, lane);
			ticks++;
			if (!Double.isNaN(next)) {
				lane = next;
				at++;
				continue;
			}
			falls++;
			int missed = at;
			System.out.println("[chasm] room " + room.index() + " missed from " + at + " to " + (at + 1) + ": " + way.get(at) + " " + way.get(at + 1) + " "
					+ course.works.stream().filter(w -> Math.abs(w.at() - missed) <= 1).toList() + "\n   " + TRACE);
			check(falls <= 12, "room " + room.index() + " cannot be crossed: from " + way.get(at) + " to " + way.get(at + 1));
			// back to the last stone that stays; whether a fall leads to the checkpoint has its own test
			while (at > 0 && stays(course, at)) {
				at--;
			}
			lane = 0.0;
			Vec3 again = at == 0 ? centre.offset(-room.fromParent().getStepX() * 10, 0, -room.fromParent().getStepZ() * 10).getBottomCenter() : top(centre, way.get(at));
			context.waitTicks(CourseWork.CRUMBLED + 20); // until what has crumbled is there again
			server.runOnServer(s -> {
				player(s).teleportTo(again.x, again.y, again.z);
				player(s).setHealth(player(s).getMaxHealth());
			});
			context.waitTicks(8);
		}
		System.out.println("[chasm] room " + room.index() + " crossed: " + (way.size() - 1) + " jumps, " + falls + " falls, " + ticks + " tries, with "
				+ course.works.stream().map(w -> w.kind().toString()).toList() + ", hurt " + (falls == 0 && server.computeOnServer(s -> player(s).getHealth()) < health));
		server.runOnServer(s -> check(player(s).position().distanceTo(top(dungeon(s).origin().offset(room.floor()), way.getLast())) < 5.0, "at the other door"));
		return falls;
	}

	/** Whether it is no place to come back to. */
	private static boolean stays(Course course, int at) {
		return course.works.stream().anyMatch(w -> w.at() == at && w.kind() != Kind.PENDULUM && w.kind() != Kind.DRAFT);
	}

	/** What is there when one comes in: the steles, what moves, and in the harder rooms of the clock tower the moths, which are then sent away. */
	private static void look(ClientGameTestContext context, TestServerContext server, Room room, Course course, BlockPos centre) {
		context.takeScreenshot("chasm_6_room_" + room.index());
		server.runOnServer(s -> {
			ServerLevel level = s.getLevel(Dungeons.DUNGEON);
			AABB inside = room.inside(dungeon(s).origin()).inflate(1.0, 14.0, 1.0);
			int devices = level.getEntitiesOfClass(CourseDevice.class, inside).size();
			check(devices == course.works.stream().filter(CourseWork::moves).count(), "everything that moves is there: " + devices);
			int steles = level.getEntitiesOfClass(WaypointStele.class, inside).size();
			check(steles == (dungeon(s).layout().isCheckpoint(room) ? 2 : 0), "steles: " + steles);
			check(level.getEntitiesOfClass(WaypointStele.class, inside).stream().allMatch(WaypointStele::isLit), "they are lit");
			List<CogMoth> moths = level.getEntitiesOfClass(CogMoth.class, inside);
			int expected = dungeon(s).layout().theme != DungeonTheme.TOMB ? dungeon(s).layout().tier(room) - 1 : 0;
			check(moths.size() == expected, "moths: " + moths.size() + " instead of " + expected);
			moths.forEach(Entity::discard);
			List<TombScarab> scarabs = level.getEntitiesOfClass(TombScarab.class, inside);
			expected = dungeon(s).layout().theme == DungeonTheme.TOMB ? dungeon(s).layout().tier(room) - 1 : 0;
			check(scarabs.size() == expected, "scarabs: " + scarabs.size() + " instead of " + expected + " in room " + room.index() + ", works " + course.works.stream().map(w -> w.kind() + "@" + w.at()).toList()
					+ ", stones " + course.way().size() + ", exit " + course.exit + ", at " + scarabs.stream().map(e -> e.position().subtract(Vec3.atLowerCornerOf(centre))).toList());
			check(scarabs.stream().allMatch(Entity::onGround), "on their stones: " + scarabs.stream().map(e -> e.position().subtract(Vec3.atLowerCornerOf(centre))).toList());
			scarabs.forEach(Entity::discard);
		});
	}

	/** The stele at the door and what moves from close by, and that it really strikes who stands in its way. */
	private static void struck(ClientGameTestContext context, TestServerContext server, Room room, Course course, BlockPos centre) {
		context.runOnClient(client -> client.options.hideGui = true);
		Vec3 stele = server.computeOnServer(s -> s.getLevel(Dungeons.DUNGEON).getEntitiesOfClass(WaypointStele.class, room.inside(dungeon(s).origin()).inflate(1.0))
				.stream().map(Entity::position).min(Comparator.comparingDouble(p -> p.distanceToSqr(top(centre, course.entry)))).orElseThrow());
		Vec3 inwards = Vec3.atLowerCornerOf(room.fromParent().getUnitVec3i());
		see(context, server, stele.add(inwards.scale(1.8)).add(inwards.yRot((float) Math.PI / 2.0f).scale(0.8 * Math.signum(centre.getCenter().subtract(stele).dot(inwards.yRot((float) Math.PI / 2.0f))))), stele.add(0.0, 1.0, 0.0));
		context.takeScreenshot("chasm_6_stele_" + room.index());
		CourseWork work = course.works.stream().filter(CourseWork::moves).filter(w -> w.kind() != Kind.DRAFT).findFirst().orElse(null);
		if (work != null) {
			Vec3 corner = new Vec3(centre.getX(), centre.getY(), centre.getZ());
			Vec3 place = work.kind() == Kind.PENDULUM ? corner.add(work.place()).subtract(0.0, work.length() + 0.5, 0.0)
					: corner.add(work.place()).add(work.kind() == Kind.BOULDER ? new Vec3(work.facing().getStepZ(), 0.0, work.facing().getStepX()) : Vec3.atLowerCornerOf(work.facing().getUnitVec3i()).scale(1.0));
			see(context, server, top(centre, course.way().get(work.kind() == Kind.PENDULUM ? work.at() : work.at() - 1)), place.add(0.0, 1.0, 0.0));
			for (int shot = 0; shot < 6; shot++) {
				context.takeScreenshot("chasm_6_" + work.kind().toString().toLowerCase(Locale.ROOT) + "_" + shot);
				context.waitTicks(11);
			}
			server.runOnServer(s -> player(s).setHealth(player(s).getMaxHealth()));
			boolean hit = false;
			for (int t = 0; t < work.cycle() * 2 + 20 && !hit; t++) {
				hit = server.computeOnServer(s -> {
					if (player(s).getHealth() < player(s).getMaxHealth()) {
						System.out.println("[chasm] " + work.kind() + " takes " + (player(s).getMaxHealth() - player(s).getHealth()));
						return true;
					}
					player(s).teleportTo(place.x, place.y, place.z);
					return false;
				});
				context.waitTick();
			}
			check(hit, "struck by " + work);
		}
		context.runOnClient(client -> client.options.hideGui = false);
		server.runOnServer(s -> {
			enterRoom(s, room);
			player(s).setHealth(player(s).getMaxHealth());
		});
		context.waitTicks(20);
	}

	private static void see(ClientGameTestContext context, TestServerContext server, Vec3 from, Vec3 to) {
		server.runOnServer(s -> {
			Vec3 way = to.subtract(from.add(0.0, 1.62, 0.0));
			player(s).teleportTo(player(s).level(), from.x, from.y, from.z, Set.of(), (float) Math.toDegrees(Math.atan2(-way.x, way.z)),
					(float) Math.toDegrees(-Math.atan2(way.y, way.horizontalDistance())), true);
		});
		context.waitTicks(8);
	}

	/** One jump from a stone to the next at the right moment; on which side of that one is then, or NaN if it missed. */
	private static double hop(ClientGameTestContext context, BlockPos centre, Course course, Crossing crossing, int at, double lane) {
		Vec3 room = new Vec3(centre.getX(), centre.getY(), centre.getZ());
		List<Stone> way = course.way();
		Stone from = way.get(at);
		Stone to = way.get(at + 1);
		CourseWork pad = course.works.stream().filter(w -> w.kind() == Kind.PAD && w.at() == at && to.y() - from.y() > 1).findFirst().orElse(null);
		CourseWork draft = course.works.stream().filter(w -> w.kind() == Kind.DRAFT && w.at() == at).findFirst().orElse(null);
		Vec3 stand = room.add(crossing.stand(at, lane));
		double side = Double.NaN;
		for (int t = 0; t < 700 && Double.isNaN(side); t++) {
			boolean ready = goTo(context, stand, !stays(course, at));
			if (ready) {
				side = context.computeOnClient(client -> crossing.leave(at, lane, client.level.getGameTime()));
			}
			if (Double.isNaN(side)) {
				if (context.computeOnClient(client -> client.player.getY()) < room.y + from.y() - 1.5) {
					let(context);
					return Double.NaN; // it was gone too soon
				}
				context.waitTick();
			}
		}
		check(!Double.isNaN(side), "the right moment never comes on " + from);
		double landing = side;
		context.getInput().releaseKey(options -> options.keyShift);
		Vec3 goal = room.add(crossing.goal(at, landing));
		Vec3 start = stand;
		Vec3 course0 = goal.subtract(start).multiply(1.0, 0.0, 1.0);
		Vec3 ahead = course0.normalize();
		Vec3 edge = pad != null ? room.add(pad.place()) : start.add(ahead.scale(crossing.back(at, lane)));
		double far = goal.subtract(edge).multiply(1.0, 0.0, 1.0).length();
		boolean jumped = false;
		TRACE.setLength(0);
		TRACE.append("goal ").append(goal.subtract(room)).append(" start ").append(start.subtract(room)).append(" lanes ").append(lane).append(" ").append(landing);
		for (int t = 0; t < 140; t++) {
			int state = context.computeOnClient(client -> {
				LocalPlayer p = client.player;
				Vec3 now = p.position().subtract(room);
				TRACE.append(String.format("%n   %d: %.2f %.2f %.2f %s %.0f", client.level.getGameTime() % CourseWork.ALL_CYCLES, now.x, now.y, now.z, p.onGround() ? "stands" : "", p.getHealth()));
				p.setYRot((float) Math.toDegrees(Math.atan2(-ahead.x, ahead.z)));
				double out = p.position().subtract(edge).dot(ahead);
				double speed = p.getDeltaMovement().dot(ahead);
				double rest = far - out;
				if (draft != null && p.getY() < goal.y + 1.6 && out < far / 2.0 + 0.6) {
					rest = far / 2.0 - out;
				}
				// what is left of the speed carries on for a while in the air
				int air = 0;
				double height = p.getY();
				double up = p.getDeltaMovement().y;
				double glide = 0.0;
				double v = speed;
				while ((draft != null || height + up > goal.y || up > 0.0) && air++ < 40) {
					height += up;
					up = (up - 0.08) * 0.98;
					glide += v;
					v *= 0.91;
				}
				boolean enough = glide >= rest;
				double lowest = Math.min(start.y, goal.y);
				return (p.onGround() ? 1 : 0) + (out + speed * 0.546 + 0.13 > 0.68 ? 2 : 0) + (enough ? 4 : 0) + (p.getY() < lowest - (draft != null ? 3.5 : 0.9) ? 8 : 0)
						+ (enough && glide > rest + 0.35 ? 16 : 0);
			});
			boolean ground = (state & 1) != 0;
			if (!jumped) {
				context.getInput().holdKey(options -> options.keySprint);
				context.getInput().holdKey(options -> options.keyUp);
				if (pad != null) {
					jumped = !ground;
				} else if ((state & 2) != 0) {
					context.getInput().holdKey(options -> options.keyJump);
					jumped = true;
				}
			} else if (ground && t > 2 && (state & 8) == 0) {
				let(context);
				return context.computeOnClient(client -> {
					int x = client.player.getBlockX() - centre.getX();
					int z = client.player.getBlockZ() - centre.getZ();
					return Math.abs(client.player.getY() - goal.y) < 0.1 && new Stone(x, z, 1, 1, 0).gap(to) == 0.0;
				}) ? landing : Double.NaN;
			} else {
				context.getInput().releaseKey(options -> options.keyJump);
				if ((state & 8) != 0) {
					let(context);
					return Double.NaN;
				}
				if ((state & 16) != 0) {
					context.getInput().releaseKey(options -> options.keyUp);
					context.getInput().holdKey(options -> options.keyDown);
				} else if ((state & 4) != 0) {
					context.getInput().releaseKey(options -> options.keyUp);
					context.getInput().releaseKey(options -> options.keyDown);
				} else {
					context.getInput().releaseKey(options -> options.keyDown);
					context.getInput().holdKey(options -> options.keyUp);
				}
			}
			context.waitTick();
		}
		let(context);
		return Double.NaN;
	}

	/** How the last jump went, for when it is missed. */
	private static final StringBuilder TRACE = new StringBuilder();

	/** One tick of walking there without slipping off, which takes longer than some stones last; true once one stands there. */
	private static boolean goTo(ClientGameTestContext context, Vec3 to, boolean slowly) {
		int state = context.computeOnClient(client -> {
			LocalPlayer p = client.player;
			Vec3 way = to.subtract(p.position()).multiply(1.0, 0.0, 1.0);
			double rolls = p.getDeltaMovement().horizontalDistance() * 1.25;
			if (way.length() > 0.06) {
				p.setYRot((float) Math.toDegrees(Math.atan2(-way.x, way.z)));
			}
			return (way.length() < (slowly ? 0.13 : 0.2) && rolls < 0.08 ? 1 : 0) + (way.length() < 1.2 ? 2 : 0) + (way.length() > rolls + 0.05 ? 4 : 0) + (p.onGround() ? 8 : 0);
		});
		if ((state & 1) != 0) {
			let(context);
			return (state & 8) != 0;
		}
		if ((state & 2) != 0) {
			if (slowly) {
				context.getInput().holdKey(options -> options.keyShift);
			}
			context.getInput().releaseKey(options -> options.keySprint);
		} else {
			context.getInput().releaseKey(options -> options.keyShift);
			context.getInput().holdKey(options -> options.keySprint);
		}
		if ((state & 4) != 0) {
			context.getInput().holdKey(options -> options.keyUp);
		} else {
			context.getInput().releaseKey(options -> options.keyUp);
		}
		return false;
	}

	private static void let(ClientGameTestContext context) {
		context.getInput().releaseKey(options -> options.keyUp);
		context.getInput().releaseKey(options -> options.keyDown);
		context.getInput().releaseKey(options -> options.keyJump);
		context.getInput().releaseKey(options -> options.keySprint);
		context.getInput().releaseKey(options -> options.keyShift);
	}

	private static void fight(ClientGameTestContext context, TestServerContext server, Room room) {
		server.runOnServer(s -> {
			player(s).setInvulnerable(true);
			enterRoom(s, room);
		});
		waitUntil(context, server, 60, "room " + room.index() + " is sealed", s -> dungeon(s).state(room.index()) == Dungeon.FIGHTING);
		waitUntil(context, server, 200, "monsters in room " + room.index(), s -> !monsters(s).isEmpty());
		server.runOnServer(s -> {
			System.out.println("[chasm] room " + room.index() + ": " + monsters(s).stream().map(m -> m.getType().toShortString() + " " + Math.round(m.getMaxHealth())).toList());
			hold(player(s), new ItemStack(ModItems.POSEIDON_TRIDENT));
			check(!Courses.refuses(player(s)), "in a fight everything is allowed");
			hold(player(s), ItemStack.EMPTY);
		});
		clear(context, server, room);
		server.runOnServer(s -> player(s).setInvulnerable(false));
	}

	private static void clear(ClientGameTestContext context, TestServerContext server, Room room) {
		for (int i = 0; i < 60; i++) {
			context.waitTicks(10);
			if (server.computeOnServer(s -> {
				monsters(s).forEach(m -> m.kill(s.getLevel(Dungeons.DUNGEON)));
				return dungeon(s).cleared(room.index());
			})) {
				return;
			}
		}
		throw new AssertionError("room " + room.index() + " was not cleared");
	}

	private static void rest(ClientGameTestContext context, TestServerContext server, Room room) {
		server.runOnServer(s -> {
			enterRoom(s, room);
			ServerPlayer p = player(s);
			BlockPos fire = dungeon(s).origin().offset(room.floor());
			p.setHealth(1.0f);
			p.heal(8.0f);
			check(left(p) < DungeonRun.FORGOTTEN_HEALING, "some healing is used up");
			UseBlockCallback.EVENT.invoker().interact(p, p.level(), InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(fire), Direction.UP, fire, false));
			check(p.getHealth() == p.getMaxHealth() && left(p) == DungeonRun.FORGOTTEN_HEALING, "rested, to the measure of these dungeons: " + left(p));
		});
		context.waitTicks(5);
	}

	/** Whoever dies and comes back through the gate goes on from the last checkpoint. */
	private static void again(ClientGameTestContext context, TestServerContext server, BlockPos base, Direction facing) {
		server.runOnServer(s -> {
			check(DungeonRun.of(player(s)).orElseThrow().checkpoint() == 10, "the last checkpoint: " + DungeonRun.of(player(s)).orElseThrow().checkpoint());
			BlockPos spot = base.relative(facing, 2);
			player(s).teleportTo(ruins(s), spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, Set.of(), facing.getOpposite().toYRot(), 0.0f, true);
		});
		context.waitFor(client -> client.level != null && client.level.dimension() == ModDimensions.FORGOTTEN_RUINS && client.screen == null, 1200);
		context.waitTicks(30);
		enter(context, server, base, facing);
		context.waitTicks(20);
		server.runOnServer(s -> {
			Room room = dungeon(s).layout().rooms.get(10);
			Vec3 place = dungeon(s).origin().offset(room.floor()).relative(room.fromParent(), 1 - room.reach(room.fromParent())).getBottomCenter();
			check(player(s).position().distanceTo(place) < 1.5, "at the checkpoint: " + player(s).position() + " instead of " + place);
		});
	}

	/** Straight to the master, in a dungeon that is always the same. */
	private static void only(ClientGameTestContext context, TestServerContext server, DungeonTheme theme) {
		Altar altar = go(context, server, theme);
		BlockPos base = altar.base().orElseThrow();
		Direction facing = altar.facing();
		server.runCommand("gamemode survival @p");
		server.runOnServer(s -> {
			BlockPos spot = base.relative(facing, 2);
			player(s).teleportTo(ruins(s), spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, Set.of(), facing.getOpposite().toYRot(), 0.0f, true);
			CompanionContracts.recruit(ruins(s), player(s), base.relative(facing, 3).getBottomCenter(), CompanionJob.WARRIOR);
			check(Dungeons.open(ruins(s), DungeonAltars.altarBlock(base, facing), 1).isEmpty(), "opened");
		});
		waitUntil(context, server, 400, "the gate opens", s -> dungeon(s).phase() == DungeonData.Phase.OPEN);
		context.waitTicks(20);
		enter(context, server, base, facing);
		context.waitTicks(20);
		master(context, server, server.computeOnServer(s -> dungeon(s).layout().rooms.getLast()), base);
	}

	/** The nearest sunlit key of the player. */
	private static ItemStack key(MinecraftServer s) {
		for (int slot = 0; slot < player(s).getInventory().getContainerSize(); slot++) {
			if (InfusedKey.is(player(s).getInventory().getItem(slot))) {
				return player(s).getInventory().getItem(slot);
			}
		}
		return ItemStack.EMPTY;
	}

	/** Opens it with a sunlit key as a player does, crosses its last chasms, and beats the master after having seen what only a sunlit one does. */
	private static void sunlit(ClientGameTestContext context, TestServerContext server, DungeonTheme theme) {
		Altar altar = go(context, server, theme);
		BlockPos base = altar.base().orElseThrow();
		Direction facing = altar.facing();
		BlockPos block = DungeonAltars.altarBlock(base, facing);
		boolean third = theme == DungeonTheme.MIST; // here the key has been in the two others already
		server.runCommand("gamemode survival @p");
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			BlockPos spot = base.relative(facing, 2);
			p.teleportTo(ruins(s), spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, Set.of(), facing.getOpposite().toYRot(), 0.0f, true);
			ItemStack key = new ItemStack(ModItems.FORGOTTEN_DUNGEON_KEY);
			for (int i = 0; i < InfusedKey.COST; i++) {
				check(!InfusedKey.is(key) && Infusion.pour(key), "takes a shard");
			}
			check(InfusedKey.is(key) && !Infusion.takesShards(key), "sunlit");
			hold(p, key);
			for (DungeonTheme other : DungeonTheme.FORGOTTEN) {
				if (third && other != theme) {
					InfusedKey.conquer(p, other);
				}
			}
			ItemStack spent = key.copy();
			spent.set(ModComponents.CONQUERED, List.of(theme.id));
			hold(p, spent);
			use(s, block);
			check(dungeon(s) == null, "not where that key has been already");
			hold(p, key);
			use(s, block);
			check(dungeon(s) != null && dungeon(s).layout().infusion == Infusion.SUN && dungeon(s).layout().theme == theme, "the sunlit dungeon of this part of the realm");
			check(InfusedKey.is(p.getMainHandItem()), "the key stays");
			System.out.println("[sunlit] " + theme + " seed " + dungeon(s).layout().seed);
		});
		context.waitTicks(3);
		context.takeScreenshot("sunlit_1_opens");
		waitUntil(context, server, 400, "the gate opens", s -> dungeon(s).phase() == DungeonData.Phase.OPEN);
		context.waitTicks(20);
		enter(context, server, base, facing);
		context.waitTicks(30);
		context.takeScreenshot("sunlit_2_inside");
		server.runOnServer(s -> check(left(player(s)) == DungeonRun.INFUSED_HEALING, "less healing: " + left(player(s))));
		List<Room> rooms = server.computeOnServer(s -> dungeon(s).layout().rooms);
		int falls = 0;
		for (int i : new int[] {1, 9, 10}) {
			falls += cross(context, server, rooms.get(i));
		}
		System.out.println("[sunlit] fell " + falls + " times in three rooms");
		Room last = rooms.getLast();
		server.runOnServer(s -> {
			player(s).setInvulnerable(true);
			enterRoom(s, last);
		});
		waitUntil(context, server, 300, "the master", s -> !monsters(s).isEmpty());
		waitUntil(context, server, 300, "he is there", s -> !boss(s).isAppearing());
		Vec3 middle = server.computeOnServer(s -> Vec3.atBottomCenterOf(dungeon(s).origin().offset(last.floor())));
		watch(context, server, middle.add(0.0, 0.0, -5.0), middle.add(0.0, 2.0, 0.0));
		server.runOnServer(s -> {
			check(boss(s).isInfused(), "sunlit");
			System.out.println("[sunlit] master: " + boss(s).getMaxHealth());
			player(s).setInvulnerable(false); // he does not see who cannot be hurt
			player(s).addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 12000, 4));
			boss(s).setTarget(player(s));
		});
		DungeonMonster.Action own = switch (theme) {
			case TOMB -> DungeonMonster.Action.SUNFALL;
			case MIST -> DungeonMonster.Action.SUNFLARE;
			default -> DungeonMonster.Action.DIAL;
		};
		// beside him all the time, where his hands are hardly ever free
		int[] ticks = {0};
		context.waitFor(client -> {
			ticks[0]++;
			return client.level.getEntitiesOfClass(WardedBoss.class, client.player.getBoundingBox().inflate(40.0)).stream().anyMatch(b -> b.shownAction() == own && b.shownActionTicks(0.0f) < 20.0f);
		}, 600);
		System.out.println("[sunlit] " + own + " after " + ticks[0] + " ticks beside him");
		watch(context, server, middle.add(0.0, 0.0, -10.0), middle.add(0.0, 1.0, 0.0));
		context.waitTicks(4);
		context.takeScreenshot("sunlit_3_attack_a");
		for (String name : new String[] {"b", "c", "d"}) {
			context.waitTicks(10);
			context.takeScreenshot("sunlit_3_attack_" + name);
		}
		for (int barrier = 1; barrier <= 2; barrier++) {
			strike(server);
			waitUntil(context, server, 200, "he guards", s -> boss(s).isGuarding());
			context.waitTicks(20);
			if (barrier == 1) {
				context.takeScreenshot("sunlit_4_barrier");
				waitUntil(context, server, 800, "35 seconds are over", s -> !boss(s).isGuarding()); // the test does not try
				waitUntil(context, server, 200, "he guards again", s -> boss(s).isGuarding());
			}
			server.runOnServer(s -> {
				boss(s).shatter();
				if (boss(s) instanceof MistSovereign sovereign && sovereign.isHidden()) {
					sovereign.reveal(middle, 0.0f);
				}
			});
			waitUntil(context, server, 200, "he is up again", s -> !boss(s).isKneeling());
		}
		strike(server);
		waitUntil(context, server, 400, "victory", s -> dungeon(s).completed());
		context.waitTicks(20);
		context.takeScreenshot("sunlit_5_victory");
		server.runOnServer(s -> {
			Item treasure = theme == DungeonTheme.TOMB ? ModItems.SUN_CROWN : theme == DungeonTheme.MIST ? ModItems.SUN_DISC : ModItems.SUN_CORE;
			int found = 0;
			for (BlockPos pos : BlockPos.betweenClosed(last.inside(dungeon(s).origin()))) {
				if (player(s).level().getBlockState(pos).is(Blocks.CHEST) && player(s).level().getBlockEntity(pos) instanceof RandomizableContainerBlockEntity chest) {
					found += chest.countItem(treasure);
				}
			}
			check(found == 1, "its treasure: " + found);
			if (third) {
				check(key(s).isEmpty(), "with the third the key is gone");
			} else {
				check(InfusedKey.conquered(key(s)).equals(List.of(theme.id)), "the key remembers it: " + InfusedKey.conquered(key(s)));
			}
		});
	}

	private static WardedBoss boss(MinecraftServer s) {
		return monsters(s).stream().filter(WardedBoss.class::isInstance).map(WardedBoss.class::cast).findFirst().orElseThrow();
	}

	private static List<Mob> guard(MinecraftServer s) {
		return monsters(s).stream().filter(m -> !(m instanceof WardedBoss)).toList();
	}

	private static List<MistMirage> shapes(MinecraftServer s) {
		return player(s).level().getEntitiesOfClass(MistMirage.class, player(s).getBoundingBox().inflate(40.0));
	}

	private static List<SpiritLantern> lanterns(MinecraftServer s) {
		return player(s).level().getEntitiesOfClass(SpiritLantern.class, player(s).getBoundingBox().inflate(40.0));
	}

	private static long lit(MinecraftServer s) {
		return lanterns(s).stream().filter(SpiritLantern::isLit).count();
	}

	/** Walks up to the lantern before a shape, the true one or an empty one, and lights it with the use key as a player does. */
	private static void light(ClientGameTestContext context, TestServerContext server, Vec3 middle, boolean real) {
		Vec3 lantern = server.computeOnServer(s -> {
			MistMirage shape = shapes(s).stream().filter(m -> (m.shownAction() == DungeonMonster.Action.GUARD) == real).findFirst().orElseThrow();
			return lanterns(s).stream().min(Comparator.comparingDouble(l -> l.distanceTo(shape))).orElseThrow().position();
		});
		Vec3 out = lantern.subtract(middle).multiply(1.0, 0.0, 1.0).normalize();
		List<Integer> before = server.computeOnServer(s -> shapes(s).stream().map(Entity::getId).toList());
		for (int time = 1; time <= 6; time++) {
			watch(context, server, lantern.subtract(out.scale(2.0)), lantern.add(0.0, 0.8, 0.0));
			context.waitTicks(4);
			if (!context.computeOnClient(client -> client.hitResult instanceof EntityHitResult hit && hit.getEntity() instanceof SpiritLantern)) {
				System.out.println("[chasm] thrown aside before the lantern, time " + time); // a missile of the sovereign: a player would step up again, too
				context.waitTicks(15);
				continue;
			}
			context.getInput().pressKey(options -> options.keyUse);
			context.waitTicks(12);
			// whether it was right or wrong, there are new shapes now, or none
			if (!server.computeOnServer(s -> shapes(s).stream().map(Entity::getId).toList()).equals(before)) {
				return;
			}
			String now = context.computeOnClient(client -> client.player.position().distanceTo(lantern) + " blocks away, looks at " + client.hitResult + ", screen " + client.screen + ", hand " + client.player.getMainHandItem());
			System.out.println("[chasm] nothing came of the click, time " + time + ": " + now + ", server: " + server.computeOnServer(s -> player(s).position().distanceTo(lantern) + ", lit " + lit(s)));
		}
	}

	/** Strikes it down to the barrier, fails once, finds it twice behind the lanterns, and beats it. */
	private static void sovereign(ClientGameTestContext context, TestServerContext server, Room last) {
		waitUntil(context, server, 200, "it is there", s -> !boss(s).isAppearing());
		Vec3 middle = server.computeOnServer(s -> Vec3.atBottomCenterOf(dungeon(s).origin().offset(last.floor())));
		watch(context, server, middle.add(0.0, 0.0, -10.0), middle.add(0.0, 2.5, 0.0));
		context.waitTicks(15);
		context.takeScreenshot("sovereign_1_there");
		server.runOnServer(s -> {
			player(s).setInvulnerable(false);
			player(s).addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 12000, 4));
			boss(s).setTarget(player(s));
			((MistSovereign) boss(s)).volley();
		});
		context.waitTicks(26);
		context.takeScreenshot("sovereign_2_volley");
		waitUntil(context, server, 300, "it follows", s -> boss(s).distanceTo(player(s)) < 6.0f);
		strike(server);
		server.runOnServer(s -> check(Math.abs(share(s) - 0.75f) < 0.001f, "held at three quarters: " + share(s)));
		waitUntil(context, server, 20, "it withdraws", s -> boss(s).isWarded());
		waitUntil(context, server, 130, "the shapes", s -> !shapes(s).isEmpty());
		// from above and behind: all four shapes and the lanterns before them
		server.runCommand("gamemode spectator @p");
		watch(context, server, middle.add(0.0, 8.0, -10.0), middle.add(0.0, 1.0, 1.0));
		context.waitTicks(30);
		context.takeScreenshot("sovereign_3_shapes");
		server.runCommand("gamemode survival @p");
		server.runOnServer(s -> {
			check(((MistSovereign) boss(s)).isHidden() && boss(s).isInvisible(), "not to be seen");
			check(shapes(s).size() == 4 && lanterns(s).size() == 6, "four shapes, six lanterns: " + shapes(s).size() + ", " + lanterns(s).size());
			check(shapes(s).stream().filter(m -> m.shownAction() == DungeonMonster.Action.GUARD).count() == 1, "one of them is true");
			strikeAt(s, 50.0f);
			check(Math.abs(share(s) - 0.75f) < 0.001f, "nothing hurts it now");
		});
		light(context, server, middle, true);
		context.takeScreenshot("sovereign_4_one_lit");
		server.runOnServer(s -> check(lit(s) == 1 && shapes(s).size() == 4, "one lit, new shapes: " + lit(s) + ", " + shapes(s).size()));
		light(context, server, middle, false);
		context.takeScreenshot("sovereign_4_wrong");
		server.runOnServer(s -> check(lit(s) == 0, "all out again: " + lit(s)));
		waitUntil(context, server, 950, "the time is over", s -> !boss(s).isGuarding());
		server.runOnServer(s -> {
			check(shapes(s).isEmpty() && !boss(s).isInvisible(), "it is there again");
			player(s).removeAllEffects();
			player(s).setHealth(player(s).getMaxHealth());
		});
		watch(context, server, middle.add(0.0, 0.0, -9.0), middle.add(0.0, 2.5, 0.0));
		context.waitTicks(12);
		context.takeScreenshot("sovereign_5_unleash");
		context.waitTicks(30);
		server.runOnServer(s -> {
			check(player(s).getHealth() < player(s).getMaxHealth() && player(s).isAlive(), "everybody is struck: " + player(s).getHealth());
			check(Math.abs(share(s) - 0.9f) < 0.01f, "it mends: " + share(s));
			player(s).addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 12000, 4));
		});
		for (int time = 1; time <= 2; time++) {
			int need = 2 + time;
			waitUntil(context, server, 200, "the shapes", s -> !shapes(s).isEmpty());
			context.waitTicks(10);
			for (int i = 0; i < need; i++) {
				long before = i;
				server.runOnServer(s -> check(lit(s) == before, "lit so far: " + lit(s)));
				light(context, server, middle, true);
				if (i < need - 1) {
					waitUntil(context, server, 100, "lantern " + (i + 1) + " at barrier " + time, s -> lit(s) == before + 1);
				}
				if (i == need - 2) {
					context.takeScreenshot("sovereign_6_lit" + time);
				}
			}
			waitUntil(context, server, 20, "it is found", s -> boss(s).isKneeling());
			server.runOnServer(s -> check(!boss(s).isInvisible() && shapes(s).isEmpty(), "there, and alone"));
			Vec3 at = server.computeOnServer(s -> boss(s).position());
			watch(context, server, at.add(middle.subtract(at).normalize().scale(7.0)), at.add(0.0, 1.5, 0.0));
			context.waitTicks(20);
			context.takeScreenshot("sovereign_7_kneels" + time);
			strike(server);
			if (time == 1) {
				server.runOnServer(s -> check(Math.abs(share(s) - 0.4f) < 0.001f, "held at 40%: " + share(s)));
			}
		}
		context.waitTicks(50);
		context.takeScreenshot("sovereign_8_falls");
		waitUntil(context, server, 200, "it is gone", s -> dungeon(s).cleared(last.index()));
		server.runOnServer(s -> check(lanterns(s).isEmpty() && shapes(s).isEmpty(), "nothing is left behind"));
	}

	/** Strikes the king down to the barrier, fails once, breaks it twice by striking the guard down, and beats the king. */
	private static void pharaoh(ClientGameTestContext context, TestServerContext server, Room last) {
		waitUntil(context, server, 200, "the king is there", s -> !boss(s).isAppearing());
		Vec3 middle = server.computeOnServer(s -> Vec3.atBottomCenterOf(dungeon(s).origin().offset(last.floor())));
		watch(context, server, middle.add(0.0, 0.0, -10.0), middle.add(0.0, 2.5, 0.0));
		context.waitTicks(15);
		context.takeScreenshot("pharaoh_1_there");
		server.runOnServer(s -> {
			player(s).setInvulnerable(false);
			player(s).addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 12000, 4));
			boss(s).setTarget(player(s));
			((TrialPharaoh) boss(s)).sandstorm();
		});
		context.waitTicks(28);
		context.takeScreenshot("pharaoh_2_sandstorm");
		waitUntil(context, server, 200, "the king follows", s -> boss(s).distanceTo(player(s)) < 6.0f);
		strike(server);
		server.runOnServer(s -> check(Math.abs(share(s) - 0.75f) < 0.001f, "held at three quarters: " + share(s)));
		waitUntil(context, server, 20, "he withdraws", s -> boss(s).isWarded());
		waitUntil(context, server, 130, "he guards", s -> boss(s).isGuarding() && !guard(s).isEmpty());
		watch(context, server, middle.add(1.5, 0.0, -10.5), middle.add(0.0, 2.5, 0.0));
		context.waitTicks(30);
		context.takeScreenshot("pharaoh_4_barrier_and_guard");
		server.runOnServer(s -> {
			System.out.println("[chasm] guard: " + guard(s).stream().map(m -> m.getType().toShortString() + " " + Math.round(m.getMaxHealth())).toList());
			check(guard(s).size() == 5, "five of the guard: " + guard(s).size());
			AABB inside = last.inside(dungeon(s).origin());
			check(guard(s).stream().allMatch(m -> inside.contains(m.position())), "in the room: " + guard(s).stream().map(m -> m.position().subtract(middle).toString()).toList());
			strikeAt(s, 50.0f);
			check(Math.abs(share(s) - 0.75f) < 0.001f, "nothing hurts the king now");
		});
		waitUntil(context, server, 950, "the time is over", s -> !boss(s).isGuarding());
		server.runOnServer(s -> {
			check(guard(s).isEmpty(), "the guard is gone");
			player(s).removeAllEffects();
			player(s).setHealth(player(s).getMaxHealth());
		});
		context.waitTicks(15);
		context.takeScreenshot("pharaoh_5_unleash");
		context.waitTicks(30);
		server.runOnServer(s -> {
			check(player(s).getHealth() < player(s).getMaxHealth() && player(s).isAlive(), "everybody is struck: " + player(s).getHealth());
			check(Math.abs(share(s) - 0.9f) < 0.01f, "he mends: " + share(s));
			player(s).addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 12000, 4));
		});
		for (int time = 1; time <= 2; time++) {
			int count = time;
			waitUntil(context, server, 200, "he guards", s -> boss(s).isGuarding() && !guard(s).isEmpty());
			watch(context, server, middle.add(3.0, 0.0, -9.0), middle.add(0.0, 2.0, 0.0));
			context.waitTicks(20);
			context.takeScreenshot("pharaoh_6_guard" + time);
			server.runOnServer(s -> {
				check(guard(s).size() >= (count == 1 ? 5 : 7), "the guard: " + guard(s).size());
				for (Mob mob : guard(s)) {
					mob.invulnerableTime = 0;
					mob.hurtServer(player(s).level(), player(s).damageSources().playerAttack(player(s)), 10_000.0f);
				}
			});
			waitUntil(context, server, 40, "the barrier breaks", s -> boss(s).isKneeling());
			context.waitTicks(24);
			watch(context, server, middle.add(3.0, 0.0, -9.0), middle.add(0.0, 2.0, 0.0));
			context.takeScreenshot("pharaoh_7_kneels" + time);
			strike(server);
			if (time == 1) {
				server.runOnServer(s -> check(Math.abs(share(s) - 0.4f) < 0.001f, "held at 40%: " + share(s)));
			}
		}
		context.waitTicks(50);
		context.takeScreenshot("pharaoh_8_falls");
		waitUntil(context, server, 200, "the king is gone", s -> dungeon(s).cleared(last.index()));
	}

	private static float share(MinecraftServer s) {
		return boss(s).getHealth() / boss(s).getMaxHealth();
	}

	/** Strikes him down to his barrier, fails once, breaks it twice with the cannons as a player would, and beats him. */
	private static void regent(ClientGameTestContext context, TestServerContext server, Room last) {
		waitUntil(context, server, 200, "he is there", s -> !boss(s).isAppearing());
		Vec3 middle = server.computeOnServer(s -> Vec3.atBottomCenterOf(dungeon(s).origin().offset(last.floor())));
		watch(context, server, middle.add(0.0, 0.0, -10.0), middle.add(0.0, 2.5, 0.0));
		context.waitTicks(15);
		context.takeScreenshot("regent_1_there");
		server.runOnServer(s -> {
			player(s).setInvulnerable(false); // he does not see who cannot be hurt
			player(s).addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 12000, 4));
			boss(s).setTarget(player(s));
			((ClockworkRegent) boss(s)).gears();
		});
		context.waitTicks(29);
		context.takeScreenshot("regent_2_wheel");
		try {
			waitUntil(context, server, 200, "he follows", s -> boss(s).distanceTo(player(s)) < 6.0f);
		} catch (AssertionError e) {
			context.takeScreenshot("regent_2_stays");
			throw new AssertionError(e.getMessage() + ", " + server.computeOnServer(s -> "he at " + boss(s).position() + " doing " + boss(s).shownAction() + " after " + boss(s).getTarget()
					+ ", path " + boss(s).getNavigation().getPath() + ", player at " + player(s).position() + ", middle " + middle), e);
		}
		strike(server);
		server.runOnServer(s -> check(Math.abs(share(s) - 0.75f) < 0.001f, "held at three quarters: " + share(s)));
		waitUntil(context, server, 20, "he withdraws", s -> boss(s).isWarded());
		context.waitTicks(10);
		context.takeScreenshot("regent_3_withdraws");
		waitUntil(context, server, 130, "he guards", s -> boss(s).isGuarding() && !cores(s).isEmpty());
		watch(context, server, middle.add(1.5, 0.0, -10.5), middle.add(0.0, 2.5, 0.0));
		context.waitTicks(30);
		context.takeScreenshot("regent_4_barrier");
		context.runOnClient(client -> client.options.setCameraType(CameraType.THIRD_PERSON_BACK));
		context.waitTicks(3);
		context.takeScreenshot("regent_4_barrier_and_cannon");
		context.runOnClient(client -> client.options.setCameraType(CameraType.FIRST_PERSON));
		server.runOnServer(s -> {
			check(cores(s).size() == 3 && cannons(s).size() == 4, "three cores, four cannons: " + cores(s).size() + ", " + cannons(s).size());
			strikeAt(s, 50.0f);
			check(Math.abs(share(s) - 0.75f) < 0.001f, "nothing hurts him now");
			player(s).addEffect(new MobEffectInstance(MobEffects.REGENERATION, 850, 4));
		});
		waitUntil(context, server, 950, "the time is over", s -> !boss(s).isGuarding());
		server.runOnServer(s -> player(s).setHealth(player(s).getMaxHealth())); // the floor has struck it all the while
		server.runOnServer(s -> player(s).removeAllEffects());
		context.waitTicks(15);
		context.takeScreenshot("regent_5_unleash");
		context.waitTicks(15);
		context.takeScreenshot("regent_5_unleashed");
		server.runOnServer(s -> {
			check(player(s).getHealth() < player(s).getMaxHealth() && player(s).isAlive(), "everybody is struck: " + player(s).getHealth());
			check(Math.abs(share(s) - 0.9f) < 0.01f, "he mends: " + share(s));
			player(s).addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 12000, 4));
			check(cannons(s).size() == 4 && cores(s).isEmpty(), "the cannons stay, the cores are gone");
		});
		for (int time = 1; time <= 2; time++) {
			int count = time;
			waitUntil(context, server, 200, "he guards", s -> boss(s).isGuarding() && !cores(s).isEmpty());
			server.runOnServer(s -> check(cores(s).size() == 2 + count, "cores: " + cores(s).size()));
			gunner(context, server, "regent_6_time" + time);
			waitUntil(context, server, 20, "the barrier breaks", s -> boss(s).isKneeling());
			context.waitTicks(24);
			context.takeScreenshot("regent_7_kneels" + time);
			server.runOnServer(s -> check(!player(s).isPassenger() && player(s).position().distanceTo(middle) > 5.0, "the cannon let go: " + player(s).position().subtract(middle)));
			waitUntil(context, server, 40, "the cannons sink", s -> cannons(s).isEmpty());
			strike(server);
			if (time == 1) {
				server.runOnServer(s -> check(Math.abs(share(s) - 0.4f) < 0.001f, "held at 40%: " + share(s)));
			}
		}
		context.waitTicks(50);
		context.takeScreenshot("regent_8_falls");
		waitUntil(context, server, 200, "he is gone", s -> dungeon(s).cleared(last.index()));
	}

	private static void strike(TestServerContext server) {
		server.runOnServer(s -> strikeAt(s, 100_000.0f));
	}

	private static void strikeAt(MinecraftServer s, float damage) {
		boss(s).invulnerableTime = 0;
		boss(s).hurtServer(player(s).level(), player(s).damageSources().playerAttack(player(s)), damage);
	}

	private static List<TimeCore> cores(MinecraftServer s) {
		return player(s).level().getEntitiesOfClass(TimeCore.class, player(s).getBoundingBox().inflate(40.0), c -> !c.isShot());
	}

	private static List<ClockCannon> cannons(MinecraftServer s) {
		return player(s).level().getEntitiesOfClass(ClockCannon.class, player(s).getBoundingBox().inflate(40.0));
	}

	private static void watch(ClientGameTestContext context, TestServerContext server, Vec3 from, Vec3 to) {
		Vec3 way = to.subtract(from.add(0.0, 1.62, 0.0));
		server.runOnServer(s -> player(s).teleportTo(player(s).level(), from.x, from.y, from.z, Set.of(), (float) Math.toDegrees(Math.atan2(-way.x, way.z)),
				(float) -Math.toDegrees(Math.atan2(way.y, way.horizontalDistance())), true));
		context.waitTicks(3);
	}

	/** Walks up to a cannon, gets on it with the use key and shoots with the attack key, both as a player does. */
	private static void gunner(ClientGameTestContext context, TestServerContext server, String name) {
		waitUntil(context, server, 40, "the cannons are up", s -> cannons(s).stream().allMatch(ClockCannon::isReady));
		Vec3 cannon = server.computeOnServer(s -> cannons(s).getFirst().position());
		Vec3 out = cannon.subtract(server.computeOnServer(s -> boss(s).position())).normalize();
		watch(context, server, cannon.add(out.scale(1.9)), cannon.add(0.0, 1.0, 0.0));
		context.getInput().pressKey(options -> options.keyUse);
		waitUntil(context, server, 10, "on the cannon", s -> player(s).getVehicle() instanceof ClockCannon);
		context.waitTicks(6);
		context.takeScreenshot(name + "_on_it");
		int shots = 0;
		context.getInput().holdKey(options -> options.keyAttack);
		for (int t = 0; t < 700 && server.computeOnServer(s -> !cores(s).isEmpty()); t++) {
			context.runOnClient(client -> {
				LocalPlayer p = client.player;
				Vec3 eye = p.getEyePosition();
				TimeCore core = client.level.getEntitiesOfClass(TimeCore.class, p.getBoundingBox().inflate(40.0), c -> !c.isShot()).stream()
						.min(Comparator.comparingDouble(c -> c.distanceToSqr(p))).orElse(null);
				if (core != null) { // where it will be when the ball is there
					double flight = core.middle().distanceTo(eye) / 2.2 + 2.0;
					Vec3 way = core.at(client.level.getGameTime() + flight).add(0.0, TimeCore.MIDDLE, 0.0).subtract(eye);
					p.setYRot((float) Math.toDegrees(Math.atan2(-way.x, way.z)));
					p.setXRot((float) -Math.toDegrees(Math.atan2(way.y, way.horizontalDistance())));
				}
			});
			context.waitTick();
			if (t % 25 == 6 && shots < 4) {
				context.takeScreenshot(name + "_shot" + shots++);
			}
			if (t == 40) {
				context.runOnClient(client -> client.options.setCameraType(CameraType.THIRD_PERSON_BACK));
			} else if (t == 60) {
				context.runOnClient(client -> client.options.setCameraType(CameraType.FIRST_PERSON));
			}
			if (server.computeOnServer(s -> cores(s).isEmpty())) {
				System.out.println("[chasm] all cores shot after " + t + " ticks");
			}
		}
		context.getInput().releaseKey(options -> options.keyAttack);
		context.runOnClient(client -> client.options.setCameraType(CameraType.FIRST_PERSON));
		server.runOnServer(s -> check(cores(s).isEmpty(), "all cores shot"));
	}

	private static void master(ClientGameTestContext context, TestServerContext server, Room last, BlockPos base) {
		server.runOnServer(s -> {
			player(s).setInvulnerable(true);
			enterRoom(s, last);
		});
		waitUntil(context, server, 300, "the master", s -> !monsters(s).isEmpty());
		context.waitTicks(20);
		context.takeScreenshot("chasm_7_master");
		server.runOnServer(s -> System.out.println("[chasm] master: " + monsters(s).stream().map(m -> m.getType().toShortString() + " " + m.getMaxHealth()).toList()));
		if (server.computeOnServer(s -> dungeon(s).layout().theme == DungeonTheme.CLOCKTOWER)) {
			regent(context, server, last);
		} else if (server.computeOnServer(s -> dungeon(s).layout().theme == DungeonTheme.TOMB)) {
			pharaoh(context, server, last);
		} else {
			sovereign(context, server, last);
		}
		waitUntil(context, server, 200, "victory", s -> dungeon(s).completed());
		context.waitTicks(20);
		context.takeScreenshot("chasm_8_victory");
		server.runOnServer(s -> {
			ServerLevel level = s.getLevel(Dungeons.DUNGEON);
			int tablets = 0;
			for (BlockPos pos : BlockPos.betweenClosed(last.inside(dungeon(s).origin()))) {
				if (level.getBlockState(pos).is(Blocks.CHEST) && level.getBlockEntity(pos) instanceof RandomizableContainerBlockEntity chest) {
					tablets += chest.countItem(ModItems.FORGOTTEN_TABLET);
				}
			}
			check(tablets >= 1, "a reward: " + tablets + " tablets");
			BlockPos gate = DungeonBuilder.arrival(dungeon(s).origin(), last).relative(last.fromParent(), 3);
			check(level.getBlockState(gate).is(ModBlocks.DUNGEON_GATE), "the gate home");
			player(s).teleportTo(gate.getX() + 0.5, gate.getY(), gate.getZ() + 0.5);
		});
		waitUntil(context, server, 300, "home", s -> player(s).level().dimension() == ModDimensions.FORGOTTEN_RUINS);
		context.waitFor(client -> client.level != null && client.level.dimension() == ModDimensions.FORGOTTEN_RUINS && client.screen == null, 600);
		context.waitTicks(20);
		server.runOnServer(s -> {
			check(player(s).blockPosition().closerThan(base, 4.0), "back at the altar");
			check(companions(ruins(s)).size() == 1, "where the companion has waited");
			Dungeons.startClosing(ruins(s), DungeonData.get(s), dungeon(s));
		});
		waitUntil(context, server, 1500, "the dungeon is taken down", s -> dungeon(s) == null);
		System.out.println("[chasm] done");
	}
}
