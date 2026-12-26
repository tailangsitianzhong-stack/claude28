package com.delversrealm.test.client;

import static com.delversrealm.test.client.AbyssClientTest.kingdom;
import static com.delversrealm.test.client.DungeonClientTest.check;
import static com.delversrealm.test.client.DungeonClientTest.dungeon;
import static com.delversrealm.test.client.DungeonClientTest.enter;
import static com.delversrealm.test.client.DungeonClientTest.enterRoom;
import static com.delversrealm.test.client.DungeonClientTest.monsters;
import static com.delversrealm.test.client.DungeonClientTest.player;
import static com.delversrealm.test.client.DungeonClientTest.waitUntil;

import com.delversrealm.dungeon.AbyssAltars;
import com.delversrealm.dungeon.Breach;
import com.delversrealm.dungeon.DungeonAltars;
import com.delversrealm.dungeon.DungeonData;
import com.delversrealm.dungeon.DungeonData.Altar;
import com.delversrealm.dungeon.DungeonLayout.Room;
import com.delversrealm.dungeon.DungeonTheme;
import com.delversrealm.dungeon.Dungeons;
import com.delversrealm.enemy.DungeonMonster.Action;
import com.delversrealm.enemy.GaolEye;
import com.delversrealm.enemy.GaolerHand;
import com.delversrealm.enemy.GaolerHand.Deed;
import com.delversrealm.enemy.GaolerKing;
import com.delversrealm.item.ModItems;
import com.delversrealm.ruins.AbyssSites;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.phys.Vec3;

/** The gaoler king in his own room, from the entrance to the reward: all he does while he fits in it, and all he does from outside. */
final class GaolerClientTest {
	private GaolerClientTest() {}

	static GaolerKing king(MinecraftServer s) {
		return player(s).level().getEntitiesOfClass(GaolerKing.class, player(s).getBoundingBox().inflate(60.0)).getFirst();
	}

	static Breach breach(MinecraftServer s) {
		return king(s).breach();
	}

	private static GaolerHand hand(MinecraftServer s, boolean right) {
		return king(s).hands().get(right ? 0 : 1);
	}

	private static List<GaolEye> eyes(MinecraftServer s) {
		return player(s).level().getEntitiesOfClass(GaolEye.class, player(s).getBoundingBox().inflate(60.0));
	}

	private static float share(MinecraftServer s) {
		return king(s).getHealth() / king(s).getMaxHealth();
	}

	/** Healed, so that the next blow shows; and it holds out. */
	static void well(MinecraftServer s) {
		ServerPlayer p = player(s);
		p.removeAllEffects();
		p.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 12000, 2, false, false));
		p.setHealth(p.getMaxHealth());
		p.invulnerableTime = 0;
		p.setDeltaMovement(Vec3.ZERO);
	}

	private static boolean hurt(MinecraftServer s) {
		return player(s).getHealth() < player(s).getMaxHealth();
	}

	/** To a place in the room: towards the wall he looks through, to the right of it; looking to another. */
	static void stand(ClientGameTestContext context, TestServerContext server, double away, double along, double toAway, double toAlong, double toUp) {
		server.runOnServer(s -> {
			Direction f = breach(s).forward();
			Vec3 from = breach(s).at(f, away, along, 0.0);
			Vec3 way = breach(s).at(f, toAway, toAlong, toUp).subtract(from.add(0.0, 1.62, 0.0));
			player(s).stopRiding();
			player(s).teleportTo(player(s).level(), from.x, from.y, from.z, Set.of(), (float) Math.toDegrees(Math.atan2(-way.x, way.z)),
					(float) -Math.toDegrees(Math.atan2(way.y, way.horizontalDistance())), true);
			well(s);
		});
		context.waitTicks(2);
	}

	static float strike(MinecraftServer s, LivingEntity what, float damage) {
		float before = king(s).getHealth();
		king(s).invulnerableTime = 0;
		what.invulnerableTime = 0;
		what.hurtServer(player(s).level(), player(s).damageSources().playerAttack(player(s)), damage);
		return before - king(s).getHealth();
	}

	private static void quiet(ClientGameTestContext context, TestServerContext server) {
		server.runOnServer(s -> { // whatever he does until then
			well(s);
			player(s).addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 12000, 4, false, false));
			player(s).addEffect(new MobEffectInstance(MobEffects.REGENERATION, 12000, 4, false, false));
		});
		waitUntil(context, server, 400, "both hands are away and he does nothing", s -> king(s).hands().stream().allMatch(GaolerHand::isAway) && !king(s).busy() && eyes(s).isEmpty());
	}

	/** Through an altar into the room where he waits. */
	static Room meet(ClientGameTestContext context, TestServerContext server) {
		Altar altar = null;
		for (int cell = 0; altar == null; cell++) {
			for (int tower = 0; tower < AbyssSites.TOWERS && altar == null; tower++) {
				altar = AbyssAltars.theme(cell, 0, tower) == DungeonTheme.GAOL ? DeepClientTest.go(context, server, cell, 0, tower) : null;
				altar = altar == null || altar.base().isEmpty() ? null : altar;
			}
		}
		BlockPos base = altar.base().orElseThrow();
		Direction facing = altar.facing();
		server.runCommand("gamemode survival @p");
		server.runOnServer(s -> {
			BlockPos spot = base.relative(facing, 2);
			player(s).teleportTo(kingdom(s), spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, Set.of(), facing.getOpposite().toYRot(), 0.0f, true);
			check(Dungeons.open(kingdom(s), DungeonAltars.altarBlock(base, facing), 1).isEmpty(), "opened");
		});
		waitUntil(context, server, 400, "the gate opens", s -> dungeon(s).phase() == DungeonData.Phase.OPEN);
		context.waitTicks(20);
		enter(context, server, base, facing);
		Room last = server.computeOnServer(s -> dungeon(s).layout().last());
		server.runOnServer(s -> {
			enterRoom(s, last);
			player(s).getInventory().clearContent();
			well(s);
		});
		waitUntil(context, server, 300, "the master", s -> !monsters(s).isEmpty());
		return last;
	}

	static void fight(ClientGameTestContext context, TestServerContext server) {
		Room last = meet(context, server);
		List<String> walls = server.computeOnServer(s -> walls(s, last));
		for (int at : new int[] {16, 26, 50, 84}) {
			waitUntil(context, server, 60, "his entrance", s -> king(s).tickCount >= at);
			context.takeScreenshot("gaoler_01_comes_" + at);
		}
		waitUntil(context, server, 60, "he is there", s -> !king(s).isAppearing());
		small(context, server);
		grows(context, server);
		giant(context, server);
		falls(context, server, last, walls);
		System.out.println("[gaoler] done");
	}

	/** All blocks of the room and four beyond its walls. */
	private static List<String> walls(MinecraftServer s, Room last) {
		var inside = last.inside(dungeon(s).origin()).inflate(5.0);
		return BlockPos.betweenClosedStream(inside).map(pos -> pos.toShortString() + " " + player(s).level().getBlockState(pos)).toList();
	}

	// ---------------------------------------------------------------- while he fits in the room

	private static void small(ClientGameTestContext context, TestServerContext server) {
		server.runOnServer(s -> check(king(s).getMaxHealth() > 570.0f && king(s).getMaxHealth() < 580.0f, "his health: " + king(s).getMaxHealth()));
		stand(context, server, -9.0, 0.0, 0.0, 0.0, 2.0);
		waitUntil(context, server, 100, "nothing yet", s -> !king(s).busy());
		server.runOnServer(s -> {
			well(s);
			king(s).setTarget(player(s));
			king(s).lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.FEET, player(s).position());
			king(s).setYBodyRot(king(s).getYRot());
			king(s).chain();
		});
		context.waitTicks(16);
		context.takeScreenshot("gaoler_02_chain_lane");
		double far = server.computeOnServer(s -> (double) king(s).distanceTo(player(s)));
		context.waitTicks(10);
		context.takeScreenshot("gaoler_02_chain_flies");
		context.waitTicks(3);
		context.takeScreenshot("gaoler_02_chain_drags");
		waitUntil(context, server, 12, "dragged to him from " + far, s -> hurt(s) && king(s).distanceTo(player(s)) < 5.0f);
		waitUntil(context, server, 30, "and the hammer follows", s -> king(s).isDoing(Action.ATTACK));
		context.waitTicks(9);
		context.takeScreenshot("gaoler_03_hammer_raised");
		context.waitTicks(5);
		context.takeScreenshot("gaoler_03_hammer");
		stand(context, server, -6.0, 4.0, 0.0, 0.0, 2.0);
		waitUntil(context, server, 100, "done with that", s -> !king(s).busy());
		server.runOnServer(s -> {
			well(s);
			king(s).slam();
		});
		context.waitTicks(20);
		context.takeScreenshot("gaoler_04_slam_raised");
		context.waitTicks(6);
		context.takeScreenshot("gaoler_04_slam_ring");
		waitUntil(context, server, 100, "done with that as well", s -> !king(s).busy());
	}

	// ---------------------------------------------------------------- how he grows

	private static void grows(ClientGameTestContext context, TestServerContext server) {
		server.runOnServer(s -> {
			well(s);
			strike(s, king(s), 100_000.0f);
			check(Math.abs(share(s) - 0.5f) < 0.001f, "one blow does not get him past the middle: " + share(s));
		});
		waitUntil(context, server, 20, "he grows", s -> king(s).isDoing(Action.TRANSFORM));
		stand(context, server, -10.0, 3.0, 0.0, 0.0, 2.5);
		server.runOnServer(s -> check(strike(s, king(s), 50.0f) == 0.0f, "nothing hurts him now"));
		context.waitTicks(20);
		context.takeScreenshot("gaoler_05_grows");
		context.waitTicks(25);
		context.takeScreenshot("gaoler_05_grown");
		waitUntil(context, server, 40, "gone", s -> king(s).isGrown());
		stand(context, server, -7.0, 0.0, 12.0, 0.0, 4.5);
		context.waitTicks(20);
		context.takeScreenshot("gaoler_06_trembles");
		context.waitTicks(20);
		context.takeScreenshot("gaoler_06_trembles_more");
		waitUntil(context, server, 60, "breaks in", s -> king(s).isDoing(Action.EMERGE));
		context.waitTicks(4);
		context.takeScreenshot("gaoler_06_breaks_04");
		context.waitTicks(4);
		context.takeScreenshot("gaoler_06_breaks_08");
		context.waitTicks(4);
		context.takeScreenshot("gaoler_06_breaks_12");
		context.waitTicks(10);
		context.takeScreenshot("gaoler_06_breaks_22");
		waitUntil(context, server, 60, "roars", s -> king(s).isDoing(Action.ROAR));
		context.waitTicks(20);
		context.takeScreenshot("gaoler_06_roars");
		waitUntil(context, server, 60, "looks in", s -> king(s).isGiant());
		server.runOnServer(s -> {
			check(monsters(s).size() == 1, "nobody helps him");
			check(player(s).isAlive() && player(s).position().y > breach(s).at(breach(s).forward(), 0.0, 0.0, -0.5).y, "still in the room");
		});
	}

	// ---------------------------------------------------------------- from outside

	private static void giant(ClientGameTestContext context, TestServerContext server) {
		waitUntil(context, server, 20, "his hands", s -> king(s).hands().size() == 2);
		quiet(context, server);
		// he faces the door: his right hand comes through the wall to the left of whoever looks at him
		server.runOnServer(s -> king(s).send(true, 0.0, Deed.SLAM));
		stand(context, server, -8.0, 1.0, 0.0, -10.0, 1.5);
		for (int at : new int[] {4, 13, 40, 46, 58}) {
			int now = at;
			waitUntil(context, server, 80, "the slam", s -> since(s, true) >= now);
			context.takeScreenshot("gaoler_07_slam_" + (at < 10 ? "0" + at : at));
		}
		server.runOnServer(s -> check(!hand(s, true).isAway(), "it is there"));
		waitUntil(context, server, 40, "lies", s -> hand(s, true).isLying());
		server.runOnServer(s -> {
			float whole = strike(s, hand(s, true), 20.0f);
			float masked = strike(s, king(s), 20.0f);
			System.out.println("[gaoler] a hand takes " + whole + ", the mask " + masked + " of 20");
			check(whole > 10.0f && Math.abs(masked - whole / 2.0f) < 0.1f, "the mask halves blows: " + whole + ", " + masked);
			strike(s, hand(s, true), 40.0f);
		});
		context.waitTicks(4);
		context.takeScreenshot("gaoler_07_drawn_back");
		waitUntil(context, server, 30, "drawn back after so much", s -> hand(s, true).isAway());

		quiet(context, server);
		server.runOnServer(s -> king(s).send(false, 0.0, Deed.SWEEP));
		stand(context, server, -9.0, -2.0, 2.0, 9.0, 1.5);
		for (int at : new int[] {28, 37, 42, 47}) {
			int now = at;
			waitUntil(context, server, 80, "the sweep", s -> since(s, false) >= now);
			context.takeScreenshot("gaoler_08_sweep_" + at);
		}
		quiet(context, server);
		server.runOnServer(s -> king(s).send(true, 2.0, Deed.SWEEP));
		stand(context, server, 1.0, -9.5, 0.0, 0.0, 1.5);
		waitUntil(context, server, 80, "swept away", GaolerClientTest::hurt);
		quiet(context, server);

		stand(context, server, 0.0, -9.5, 0.0, -13.0, 1.0);
		server.runOnServer(s -> king(s).send(true, 0.0, Deed.GRAB));
		waitUntil(context, server, 80, "it has come in", s -> since(s, true) >= 20);
		stand(context, server, 0.0, -9.5, 0.0, -13.0, 1.0);
		context.waitTicks(10);
		context.takeScreenshot("gaoler_09_grab_opens");
		waitUntil(context, server, 40, "caught", s -> hand(s, true).held() == player(s) && player(s).getVehicle() == hand(s, true));
		context.waitTicks(4);
		context.runOnClient(client -> client.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK));
		context.waitTicks(3);
		context.takeScreenshot("gaoler_09_grab_held");
		context.runOnClient(client -> client.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON));
		waitUntil(context, server, 40, "let go", s -> !player(s).isPassenger());
		server.runOnServer(s -> check(hurt(s), "crushed"));

		quiet(context, server);
		stand(context, server, 2.0, 2.0, -6.0, 13.0, 5.0);
		server.runOnServer(s -> king(s).openEyes());
		waitUntil(context, server, 10, "two eyes", s -> eyes(s).size() == 2);
		for (int i = 0; i < 2; i++) { // look at one of them
			Vec3 eye = server.computeOnServer(s -> eyes(s).getFirst().middle());
			server.runOnServer(s -> look(player(s), eye));
			context.waitTicks(i == 0 ? 7 : 16);
			context.takeScreenshot("gaoler_10_eye_" + (i == 0 ? "opens" : "aims"));
		}
		waitUntil(context, server, 40, "it burns", s -> hurt(s) && eyes(s).stream().anyMatch(e -> e.isDoing(Action.FIRE)));
		context.takeScreenshot("gaoler_10_eye_burns");
		server.runOnServer(s -> look(player(s), breach(s).at(breach(s).forward(), 0.0, 0.0, 0.5)));
		context.waitTicks(3);
		context.takeScreenshot("gaoler_10_eye_line");
		quiet(context, server);
		server.runOnServer(s -> king(s).openEyes());
		waitUntil(context, server, 30, "open", s -> eyes(s).size() == 2 && eyes(s).stream().allMatch(GaolEye::isOut));
		server.runOnServer(s -> check(strike(s, eyes(s).getFirst(), 10.0f) > 5.0f && eyes(s).getFirst().isDoing(Action.CLOSE), "an eye that is hit closes"));
		quiet(context, server);

		stand(context, server, -6.0, 0.0, 12.0, 0.0, 4.0);
		server.runOnServer(s -> king(s).breatheNow());
		context.waitTicks(18);
		context.takeScreenshot("gaoler_11_breath_warns");
		waitUntil(context, server, 40, "draws breath", s -> king(s).isDoing(Action.ROAR) && king(s).actionTicks() >= 19);
		context.takeScreenshot("gaoler_11_breath");
		context.waitTicks(3);
		context.takeScreenshot("gaoler_11_breath_rolls");
		waitUntil(context, server, 20, "burnt", GaolerClientTest::hurt);
		waitUntil(context, server, 60, "breathed out", s -> !king(s).busy());

		quiet(context, server);
		stand(context, server, -11.0, 0.0, 12.0, 0.0, 4.0);
		server.runOnServer(s -> {
			king(s).setHealth(king(s).getMaxHealth() * 0.24f);
			player(s).addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 12000, 4, false, false));
		});
		waitUntil(context, server, 40, "furious", s -> king(s).isFurious());
		server.runOnServer(s -> king(s).openEyes());
		waitUntil(context, server, 60, "four eyes", s -> eyes(s).size() == 4);
		context.waitTicks(30);
		context.takeScreenshot("gaoler_12_furious");
		context.waitTicks(50);
		context.takeScreenshot("gaoler_12_furious_later");
		// left to himself for a while he goes on, and nobody is hurt who is not in the room
		int[] seen = new int[2];
		for (int i = 0; i < 40; i++) {
			int side = i % 2 == 0 ? 8 : -8;
			if (i % 5 == 0) {
				stand(context, server, i % 3 - 1.0, side, 0.0, 0.0, 1.5);
				server.runOnServer(s -> player(s).addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 12000, 4, false, false)));
			}
			context.waitTicks(10);
			long out = server.computeOnServer(s -> king(s).hands().stream().filter(h -> !h.isAway()).count());
			seen[0] = Math.max(seen[0], (int) out);
			seen[1] += out > 0 ? 1 : 0;
		}
		System.out.println("[gaoler] hands out at once " + seen[0] + ", seen " + seen[1] + " of 40 times");
		check(seen[0] == 2 && seen[1] > 15, "both hands: " + seen[0] + ", " + seen[1]);
	}

	/** Ticks since that hand began to come in. */
	private static int since(MinecraftServer s, boolean right) {
		GaolerHand hand = hand(s, right);
		if (hand.shownAction() == null || hand.isLying()) {
			return hand.isLying() ? 100 : 0;
		}
		return switch (hand.shownAction()) {
			case EMERGE -> hand.actionTicks();
			case SLAM, SWEEP, GRAB -> 16 + hand.actionTicks();
			default -> 0;
		};
	}

	private static void look(ServerPlayer p, Vec3 at) {
		Vec3 way = at.subtract(p.getEyePosition());
		p.teleportTo(p.level(), p.getX(), p.getY(), p.getZ(), Set.of(), (float) Math.toDegrees(Math.atan2(-way.x, way.z)), (float) -Math.toDegrees(Math.atan2(way.y, way.horizontalDistance())), true);
	}

	// ---------------------------------------------------------------- his end

	private static void falls(ClientGameTestContext context, TestServerContext server, Room last, List<String> walls) {
		stand(context, server, -5.0, 0.0, 12.0, 0.0, 4.5);
		server.runOnServer(s -> {
			player(s).addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 12000, 4, false, false));
			strike(s, king(s), 100_000.0f);
			check(!king(s).isAlive(), "beaten: " + king(s).getHealth());
		});
		for (int at : new int[] {12, 32, 50, 66, 86}) {
			waitUntil(context, server, 60, "his end", s -> player(s).level().getEntitiesOfClass(GaolerKing.class, player(s).getBoundingBox().inflate(60.0)).stream().allMatch(k -> k.deathTime >= at));
			context.takeScreenshot("gaoler_13_falls_" + at);
		}
		waitUntil(context, server, 200, "victory", s -> dungeon(s).completed());
		context.waitTicks(20);
		context.takeScreenshot("gaoler_14_victory");
		server.runOnServer(s -> {
			ServerLevel level = s.getLevel(Dungeons.DUNGEON);
			check(level.getEntitiesOfClass(LivingEntity.class, player(s).getBoundingBox().inflate(60.0), e -> !(e instanceof ServerPlayer)).isEmpty(), "nothing of him is left: "
					+ level.getEntitiesOfClass(LivingEntity.class, player(s).getBoundingBox().inflate(60.0)).stream().map(Entity::getType).toList());
			int souls = 0;
			for (BlockPos pos : BlockPos.betweenClosed(last.inside(dungeon(s).origin()))) {
				if (level.getBlockState(pos).is(Blocks.CHEST) && level.getBlockEntity(pos) instanceof RandomizableContainerBlockEntity chest) {
					souls += chest.countItem(ModItems.ABYSS_SOUL);
				}
			}
			check(souls >= 4, "a reward: " + souls + " souls");
			List<String> now = walls(s, last);
			int inner = 0;
			for (int i = 0; i < now.size(); i++) { // the gate and the chest are new, and doors are open
				if (!now.get(i).equals(walls.get(i))) {
					inner++;
					check(!now.get(i).contains("barrier") && !now.get(i).contains("black_concrete") || walls.get(i).contains("barrier"), "whole again: " + now.get(i) + " was " + walls.get(i));
				}
			}
			System.out.println("[gaoler] " + inner + " of " + now.size() + " blocks differ after the fight");
			check(inner < 120, "blocks that differ: " + inner);
		});
	}
}
