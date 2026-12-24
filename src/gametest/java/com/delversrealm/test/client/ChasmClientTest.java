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

import com.delversrealm.block.ModBlocks;
import com.delversrealm.companion.CompanionContracts;
import com.delversrealm.companion.CompanionJob;
import com.delversrealm.dungeon.Course;
import com.delversrealm.dungeon.Course.Stone;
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
import com.delversrealm.item.ModItems;
import com.delversrealm.item.Techniques;
import com.delversrealm.item.TridentRush;
import com.delversrealm.item.WeaponSwings;
import com.delversrealm.ruins.GreatRuins;
import com.delversrealm.world.ModDimensions;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** The dungeons of the Forgotten Ruins: "chasm" plays one from its altar to the gate home, "chasm_view" looks at all three and at their altars. */
public class ChasmClientTest implements FabricClientGameTest {
	private static ServerLevel ruins(MinecraftServer server) {
		return server.getLevel(ModDimensions.FORGOTTEN_RUINS);
	}

	@Override
	public void runTest(ClientGameTestContext context) {
		for (boolean play : new boolean[] {true, false}) {
			if (!CavernsClientTest.enabled(play ? "chasm" : "chasm_view")) {
				continue;
			}
			try (TestSingleplayerContext world = context.worldBuilder().create()) {
				TestServerContext server = world.getServer();
				for (String cmd : new String[] {"gamerule spawn_mobs false", "difficulty normal", "gamemode creative @p"}) {
					server.runCommand(cmd);
				}
				if (play) {
					play(context, server);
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
							boolean stele = level.getBlockState(pos).is(plan.theme.accent.get()) || level.getBlockState(pos).is(plan.theme.light.get());
							check(level.getBlockState(pos).isAir() || stele && stone.wx() + stone.wz() > 6, "room to stand at " + pos);
							check(pos.getY() > origin.getY() + room.floor().getY() + stone.y() || level.getBlockState(pos.below()).isSolidRender(), "something to stand on at " + pos);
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

	private static void play(ClientGameTestContext context, TestServerContext server) {
		Altar altar = go(context, server, DungeonTheme.CLOCKTOWER);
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
			check(dungeon(s).layout().theme == DungeonTheme.CLOCKTOWER && dungeon(s).realm() == ModDimensions.FORGOTTEN_RUINS, "the dungeon of this part of the realm");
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
		hold(p, new ItemStack(ModItems.COMPANION_CONTRACT));
		BlockPos floor = p.blockPosition().below();
		p.gameMode.useItemOn(p, p.level(), p.getMainHandItem(), InteractionHand.MAIN_HAND, new BlockHitResult(floor.getCenter(), Direction.UP, floor, false));
		check(p.getMainHandItem().is(ModItems.COMPANION_CONTRACT) && companions(p.level()).isEmpty(), "no companions from contracts either");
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
		List<Stone> way = server.computeOnServer(s -> new ArrayList<>(Course.of(dungeon(s).layout(), room).way()));
		server.runOnServer(s -> {
			if (!s.getLevel(Dungeons.DUNGEON).equals(player(s).level())) {
				throw new AssertionError("left the dungeon");
			}
			enterRoom(s, room);
		});
		context.waitTicks(10);
		int falls = 0;
		int at = 0;
		int ticks = 0;
		while (at < way.size() - 1) {
			boolean landed = hop(context, centre, way.get(at), way.get(at + 1));
			ticks++;
			if (landed) {
				at++;
				if (at == way.size() / 2 && (room.index() == 4 || room.index() == 9)) {
					context.takeScreenshot("chasm_6_crossing_" + room.index());
				}
				continue;
			}
			falls++;
			check(falls <= 12, "room " + room.index() + " cannot be crossed: from " + way.get(at) + " to " + way.get(at + 1));
			// back to the stone before the jump; whether a fall leads to the checkpoint has its own test
			Vec3 again = top(centre, way.get(at));
			context.waitTicks(15);
			server.runOnServer(s -> {
				player(s).teleportTo(again.x, again.y, again.z);
				player(s).setHealth(player(s).getMaxHealth());
			});
			context.waitTicks(8);
		}
		System.out.println("[chasm] room " + room.index() + " crossed: " + (way.size() - 1) + " jumps, " + falls + " falls, " + ticks + " tries");
		server.runOnServer(s -> check(player(s).position().distanceTo(top(dungeon(s).origin().offset(room.floor()), way.getLast())) < 5.0, "at the other door"));
		return falls;
	}

	/** One jump from a stone to the next; false if it missed. */
	private static boolean hop(ClientGameTestContext context, BlockPos centre, Stone from, Stone to) {
		Vec3 start = top(centre, from);
		// the ledges are wide: aim at their near edge
		Vec3 goal = new Vec3(Math.clamp(start.x, centre.getX() + to.x() + 0.5, centre.getX() + to.x() + to.wx() - 0.5), centre.getY() + to.y(),
				Math.clamp(start.z, centre.getZ() + to.z() + 0.5, centre.getZ() + to.z() + to.wz() - 0.5));
		Vec3 edge = new Vec3(Math.clamp(goal.x, centre.getX() + from.x() + 0.5, centre.getX() + from.x() + from.wx() - 0.5), start.y,
				Math.clamp(goal.z, centre.getZ() + from.z() + 0.5, centre.getZ() + from.z() + from.wz() - 0.5));
		Vec3 way = goal.subtract(edge).multiply(1.0, 0.0, 1.0).normalize();
		// to the back of the block at the edge, sneaking
		context.getInput().holdKey(options -> options.keyShift);
		walk(context, edge.subtract(way.scale(0.45)), 60);
		context.getInput().releaseKey(options -> options.keyShift);
		context.waitTicks(4);
		boolean jumped = false;
		for (int t = 0; t < 60; t++) {
			int state = context.computeOnClient(client -> {
				LocalPlayer p = client.player;
				Vec3 rest = goal.subtract(p.position()).multiply(1.0, 0.0, 1.0);
				p.setYRot((float) Math.toDegrees(Math.atan2(-way.x, way.z)));
				double out = p.position().subtract(edge).dot(way);
				double speed = p.getDeltaMovement().dot(way);
				// what is left of the speed carries on for a while in the air
				int air = 0;
				double height = p.getY();
				double up = p.getDeltaMovement().y;
				double glide = 0.0;
				double v = speed;
				while (height + up > goal.y && air++ < 30) {
					height += up;
					up = (up - 0.08) * 0.98;
					glide += v;
					v *= 0.91;
				}
				boolean enough = glide >= rest.dot(way);
				return (p.onGround() ? 1 : 0) + (out + speed * 0.546 + 0.13 > 0.62 ? 2 : 0) + (enough ? 4 : 0) + (p.getY() < goal.y - 1.6 && p.getY() < start.y - 0.8 ? 8 : 0)
						+ (enough && glide > rest.dot(way) + 0.35 ? 16 : 0);
			});
			boolean ground = (state & 1) != 0;
			if (!jumped) {
				context.getInput().holdKey(options -> options.keySprint);
				context.getInput().holdKey(options -> options.keyUp);
				if ((state & 2) != 0) {
					context.getInput().holdKey(options -> options.keyJump);
					jumped = true;
				}
			} else if (ground && t > 2 && (state & 8) == 0) {
				let(context);
				context.waitTicks(6);
				return context.computeOnClient(client -> {
					int x = client.player.getBlockX() - centre.getX();
					int z = client.player.getBlockZ() - centre.getZ();
					return client.player.onGround() && Math.abs(client.player.getY() - goal.y) < 0.1
							&& new Stone(x, z, 1, 1, 0).gap(to) == 0.0;
				});
			} else {
				context.getInput().releaseKey(options -> options.keyJump);
				if ((state & 8) != 0) {
					let(context);
					return false;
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
		return false;
	}

	private static void let(ClientGameTestContext context) {
		context.getInput().releaseKey(options -> options.keyUp);
		context.getInput().releaseKey(options -> options.keyDown);
		context.getInput().releaseKey(options -> options.keyJump);
		context.getInput().releaseKey(options -> options.keySprint);
	}

	private static void walk(ClientGameTestContext context, Vec3 to, int ticks) {
		for (int t = 0; t < ticks; t++) {
			double far = context.computeOnClient(client -> {
				Vec3 way = to.subtract(client.player.position()).multiply(1.0, 0.0, 1.0);
				if (way.length() > 0.05) {
					client.player.setYRot((float) Math.toDegrees(Math.atan2(-way.x, way.z)));
				}
				return way.length();
			});
			if (far < 0.12) {
				break;
			}
			context.getInput().holdKey(options -> options.keyUp);
			context.waitTick();
		}
		context.getInput().releaseKey(options -> options.keyUp);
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

	private static void master(ClientGameTestContext context, TestServerContext server, Room last, BlockPos base) {
		server.runOnServer(s -> {
			player(s).setInvulnerable(true);
			enterRoom(s, last);
		});
		waitUntil(context, server, 300, "the master", s -> !monsters(s).isEmpty());
		context.waitTicks(20);
		context.takeScreenshot("chasm_7_master");
		server.runOnServer(s -> System.out.println("[chasm] master: " + monsters(s).stream().map(m -> m.getType().toShortString() + " " + m.getMaxHealth()).toList()));
		clear(context, server, last);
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
