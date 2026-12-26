package com.delversrealm.test.client;

import static com.delversrealm.test.client.AbyssClientTest.kingdom;
import static com.delversrealm.test.client.DungeonClientTest.check;
import static com.delversrealm.test.client.DungeonClientTest.dungeon;
import static com.delversrealm.test.client.DungeonClientTest.enter;
import static com.delversrealm.test.client.DungeonClientTest.enterRoom;
import static com.delversrealm.test.client.DungeonClientTest.monsters;
import static com.delversrealm.test.client.DungeonClientTest.player;
import static com.delversrealm.test.client.DungeonClientTest.waitUntil;

import com.delversrealm.client.DarkHall;
import com.delversrealm.dungeon.AbyssAltars;
import com.delversrealm.dungeon.DungeonAltars;
import com.delversrealm.dungeon.DungeonData;
import com.delversrealm.dungeon.DungeonData.Altar;
import com.delversrealm.dungeon.DungeonLayout.Room;
import com.delversrealm.dungeon.DungeonTheme;
import com.delversrealm.dungeon.Dungeons;
import com.delversrealm.dungeon.FirePlace;
import com.delversrealm.enemy.DungeonMonster.Action;
import com.delversrealm.enemy.LightEater;
import com.delversrealm.enemy.ShadeThrall;
import com.delversrealm.ruins.AbyssSites;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

/** The light eater in his palace, from the entrance to the reward: fire is carried with real clicks, and he does all he can do. */
final class LightEaterClientTest {
	private LightEaterClientTest() {}

	private static LightEater eater(MinecraftServer s) {
		return player(s).level().getEntitiesOfClass(LightEater.class, player(s).getBoundingBox().inflate(60.0)).getFirst();
	}

	private static Room last(MinecraftServer s) {
		return dungeon(s).layout().last();
	}

	/** A place on the floor: away from the door, to the right of that, up. */
	private static Vec3 at(MinecraftServer s, double ahead, double right, double up) {
		Direction f = last(s).fromParent();
		Direction r = f.getClockWise();
		return Vec3.atBottomCenterOf(dungeon(s).origin().offset(last(s).floor())).add(f.getStepX() * ahead + r.getStepX() * right, up, f.getStepZ() * ahead + r.getStepZ() * right);
	}

	private static void well(MinecraftServer s) {
		ServerPlayer p = player(s);
		p.removeAllEffects();
		p.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 12000, 2, false, false));
		p.setHealth(p.getMaxHealth());
		p.clearFire();
		p.invulnerableTime = 0;
		p.setDeltaMovement(Vec3.ZERO);
	}

	private static boolean hurt(MinecraftServer s) {
		return player(s).getHealth() < player(s).getMaxHealth();
	}

	private static void stand(ClientGameTestContext context, TestServerContext server, double ahead, double right, double toAhead, double toRight, double toUp) {
		server.runOnServer(s -> {
			Vec3 from = at(s, ahead, right, 0.0);
			Vec3 way = at(s, toAhead, toRight, toUp).subtract(from.add(0.0, 1.62, 0.0));
			player(s).teleportTo(player(s).level(), from.x, from.y, from.z, Set.of(), (float) Math.toDegrees(Math.atan2(-way.x, way.z)),
					(float) -Math.toDegrees(Math.atan2(way.y, way.horizontalDistance())), true);
			well(s);
		});
		context.waitTicks(3);
	}

	/** He stands there and looks at the player, and does nothing by himself. */
	private static void faced(MinecraftServer s, double ahead, double right) {
		Vec3 where = at(s, ahead, right, 0.0);
		eater(s).setNoAi(true);
		eater(s).teleportTo(where.x, where.y, where.z);
		eater(s).setDeltaMovement(Vec3.ZERO);
		eater(s).setTarget(player(s));
		eater(s).lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.FEET, player(s).position());
		eater(s).setYBodyRot(eater(s).getYRot());
	}

	private static void where(TestServerContext server, String what) {
		System.out.println("[eater] " + what + ": " + server.computeOnServer(s -> eater(s).shownAction() + " " + eater(s).actionTicks() + ", no ai " + eater(s).isNoAi()
				+ ", at " + eater(s).position().subtract(at(s, 0, 0, 0)) + ", player " + player(s).position().subtract(at(s, 0, 0, 0)) + ", way on " + last(s).fromParent()));
	}

	private static void idle(ClientGameTestContext context, TestServerContext server) {
		waitUntil(context, server, 260, "he does nothing", s -> !eater(s).busy());
	}

	private static float strike(MinecraftServer s, float damage) {
		float before = eater(s).getHealth();
		eater(s).invulnerableTime = 0;
		eater(s).hurtServer(player(s).level(), player(s).damageSources().playerAttack(player(s)), damage);
		return before - eater(s).getHealth();
	}

	/** Clicks on the thing at that place, from two blocks towards the middle. */
	private static void click(ClientGameTestContext context, TestServerContext server, double ahead, double right) {
		double share = 1.0 - 2.4 / Math.hypot(ahead, right);
		for (int time = 1; time <= 5; time++) {
			stand(context, server, ahead * share, right * share, ahead, right, 1.0);
			context.waitTicks(3);
			boolean aimed = context.computeOnClient(client -> client.hitResult instanceof EntityHitResult hit && hit.getEntity() instanceof FirePlace);
			if (aimed) {
				context.getInput().pressKey(options -> options.keyUse);
				context.waitTicks(4);
				return;
			}
		}
		throw new AssertionError("no fire place there: " + context.computeOnClient(client -> String.valueOf(client.hitResult)));
	}

	static void fight(ClientGameTestContext context, TestServerContext server) {
		Altar altar = null;
		for (int cell = 0; altar == null; cell++) {
			for (int tower = 0; tower < AbyssSites.TOWERS && altar == null; tower++) {
				altar = AbyssAltars.theme(cell, 0, tower) == DungeonTheme.PALACE ? DeepClientTest.go(context, server, cell, 0, tower) : null;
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
		server.runOnServer(s -> {
			enterRoom(s, last(s));
			player(s).getInventory().clearContent();
			well(s);
		});
		context.waitTicks(20);
		stand(context, server, -9.5, 0.0, 0.0, 0.0, 2.0);
		context.waitTicks(15);
		context.takeScreenshot("eater_01_hall");
		waitUntil(context, server, 300, "the master", s -> !monsters(s).isEmpty());
		for (int at : new int[] {26, 44, 70, 86, 98}) {
			waitUntil(context, server, 60, "his entrance", s -> eater(s).tickCount >= at);
			context.takeScreenshot("eater_02_comes_" + at);
		}
		waitUntil(context, server, 60, "he is there", s -> !eater(s).isAppearing());
		light(context, server);
		moves(context, server);
		alone(context, server);
		second(context, server);
		falls(context, server);
		System.out.println("[eater] done");
	}

	// ---------------------------------------------------------------- how he is made to burn

	private static void light(ClientGameTestContext context, TestServerContext server) {
		server.runOnServer(s -> {
			System.out.println("[eater] health " + eater(s).getMaxHealth());
			faced(s, 7.0, 0.0);
			check(strike(s, 20.0f) == 0.0f, "nothing hurts him");
		});
		stand(context, server, -8.0, 4.0, 7.0, 0.0, 2.0);
		context.waitTicks(60);
		context.takeScreenshot("eater_03_dark");
		where(server, "eater_03_dark");
		float dark = context.computeOnClient(client -> DarkHall.amount(1.0f));
		check(dark > 0.1f, "it is dark: " + dark);
		click(context, server, -9.0, 9.0);
		server.runOnServer(s -> check(eater(s).fires().flame(player(s)) != null, "they carry a flame"));
		stand(context, server, -6.0, 6.0, 5.0, 0.0, 1.5);
		context.waitTicks(25);
		context.takeScreenshot("eater_04_carried");
		context.runOnClient(client -> client.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
		context.waitTicks(8);
		context.takeScreenshot("eater_04_carried_seen");
		where(server, "eater_04_carried_seen");
		context.runOnClient(client -> client.options.setCameraType(CameraType.FIRST_PERSON));
		click(context, server, -5.0, 0.0);
		server.runOnServer(s -> check(eater(s).fires().lit().size() == 1 && eater(s).fires().flame(player(s)) == null, "the stand burns"));
		stand(context, server, -10.5, 3.0, -4.0, 0.0, 1.5);
		context.waitTicks(20);
		context.takeScreenshot("eater_05_lit");
		where(server, "eater_05_lit");
		server.runOnServer(s -> faced(s, -4.0, -1.8));
		waitUntil(context, server, 60, "he catches fire", s -> eater(s).scorched() > 0.6f);
		context.takeScreenshot("eater_06_scorched");
		where(server, "eater_06_scorched");
		waitUntil(context, server, 60, "the shroud burns", s -> eater(s).isDoing(Action.BURNED) && eater(s).actionTicks() >= 9);
		context.takeScreenshot("eater_06_burnt");
		waitUntil(context, server, 60, "he kneels", s -> eater(s).isDoing(Action.EXPOSED) && eater(s).actionTicks() >= 20);
		context.takeScreenshot("eater_07_exposed");
		server.runOnServer(s -> check(strike(s, 20.0f) > 15.0f, "now he can be hurt"));
		stand(context, server, -8.2, -1.8, -4.0, -1.8, 1.8);
		context.waitTicks(3);
		context.takeScreenshot("eater_07_exposed_near");
		where(server, "eater_07_exposed_near");
		waitUntil(context, server, 200, "he gets up", s -> eater(s).isDoing(Action.RECOVER) && eater(s).actionTicks() >= 19);
		context.takeScreenshot("eater_08_recovers");
		idle(context, server);
		server.runOnServer(s -> check(eater(s).isShrouded() && eater(s).fires().lit().isEmpty(), "shrouded, and the light is out"));
	}

	// ---------------------------------------------------------------- what he does

	private static void moves(ClientGameTestContext context, TestServerContext server) {
		stand(context, server, -9.0, 2.5, -2.0, 0.0, 1.0);
		server.runOnServer(s -> {
			faced(s, -1.0, 0.0);
			eater(s).lunge();
		});
		context.waitTicks(11);
		context.takeScreenshot("eater_10_lunge_lane");
		where(server, "eater_10_lunge_lane");
		waitUntil(context, server, 20, "he throws himself", s -> eater(s).actionTicks() >= 16);
		context.takeScreenshot("eater_10_lunge");
		idle(context, server);
		stand(context, server, -8.5, 0.0, 0.0, 0.0, 1.5);
		server.runOnServer(s -> {
			faced(s, -1.5, 0.0);
			eater(s).devour();
		});
		context.waitTicks(14);
		context.takeScreenshot("eater_11_devour_fan");
		Vec3 from = server.computeOnServer(s -> player(s).position());
		context.waitTicks(16);
		context.takeScreenshot("eater_11_devour_draws");
		waitUntil(context, server, 30, "he bites", s -> eater(s).actionTicks() >= 42);
		Vec3 to = server.computeOnServer(s -> player(s).position());
		System.out.println("[eater] drawn " + to.distanceTo(from) + ", hurt " + server.computeOnServer(LightEaterClientTest::hurt));
		check(to.distanceTo(from) > 1.5, "drawn towards him: " + to.distanceTo(from));
		idle(context, server);
		stand(context, server, -6.0, 3.0, 0.0, 0.0, 1.5);
		server.runOnServer(s -> {
			faced(s, 0.0, 0.0);
			eater(s).slam();
		});
		waitUntil(context, server, 40, "the slam", s -> eater(s).actionTicks() >= 25);
		context.takeScreenshot("eater_12_slam");
		idle(context, server);
		stand(context, server, -3.4, 0.0, 0.0, 0.0, 2.0);
		server.runOnServer(s -> {
			faced(s, 0.0, 0.0);
			eater(s).sweep();
		});
		context.waitTicks(9);
		context.takeScreenshot("eater_13_claws_raised");
		waitUntil(context, server, 10, "the claws", s -> eater(s).actionTicks() >= 13);
		context.takeScreenshot("eater_13_claws");
		idle(context, server);
		stand(context, server, -8.0, -4.0, -3.0, 0.0, 1.0);
		server.runOnServer(s -> {
			faced(s, 3.0, 0.0);
			eater(s).vanishTo(at(s, -3.0, 0.0, 0.0), 0.0);
		});
		context.waitTicks(12);
		context.takeScreenshot("eater_14_vanishes");
		context.waitTicks(20);
		context.takeScreenshot("eater_14_marks");
		waitUntil(context, server, 40, "he comes out", s -> eater(s).isDoing(Action.APPEAR) && eater(s).actionTicks() >= 14);
		context.takeScreenshot("eater_14_appears");
		idle(context, server);
	}

	/** With a will of his own: he goes after whoever carries a flame, and puts out what is left to burn. */
	private static void alone(ClientGameTestContext context, TestServerContext server) {
		click(context, server, 9.0, -9.0);
		stand(context, server, -8.0, 0.0, 0.0, 0.0, 1.5);
		server.runOnServer(s -> {
			faced(s, 6.0, 0.0);
			eater(s).setTarget(null);
			eater(s).setNoAi(false);
		});
		waitUntil(context, server, 300, "he comes and hits", LightEaterClientTest::hurt);
		waitUntil(context, server, 20, "the flame is out", s -> eater(s).fires().flame(player(s)) == null);
		context.takeScreenshot("eater_15_hits");
		server.runOnServer(s -> eater(s).setNoAi(true));
		idle(context, server);
		stand(context, server, -9.0, 5.0, 0.0, 0.0, 1.5);
		FirePlace[] far = new FirePlace[1];
		server.runOnServer(s -> {
			faced(s, -4.0, -6.5);
			far[0] = eater(s).fires().stands().stream().min(java.util.Comparator.comparingDouble(e -> e.position().distanceTo(at(s, 0.0, 5.0, 0.0)))).orElseThrow();
			eater(s).fires().light(far[0]);
			player(s).setInvulnerable(true);
			eater(s).setNoAi(false);
		});
		waitUntil(context, server, 400, "he puts it out, or burns", s -> eater(s).isDoing(Action.SNUFF) && eater(s).actionTicks() >= 12 || eater(s).isBurnt());
		context.takeScreenshot("eater_16_snuff");
		where(server, "eater_16_snuff");
		System.out.println("[eater] left alone: " + server.computeOnServer(s -> eater(s).shownAction() + ", lit " + far[0].isLit()));
		server.runOnServer(s -> {
			player(s).setInvulnerable(false);
			eater(s).setNoAi(true);
		});
		idle(context, server);
	}

	// ---------------------------------------------------------------- darker and darker

	private static void burnTo(ClientGameTestContext context, TestServerContext server, float share) {
		server.runOnServer(s -> {
			faced(s, 0.0, 0.0);
			eater(s).burn();
		});
		context.waitTicks(30);
		server.runOnServer(s -> {
			strike(s, 10000.0f);
			check(Math.abs(eater(s).getHealth() / eater(s).getMaxHealth() - share) < 0.01f, "to the end of the phase: " + eater(s).getHealth());
		});
	}

	private static void second(ClientGameTestContext context, TestServerContext server) {
		stand(context, server, -9.0, 3.0, 0.0, 0.0, 1.5);
		server.runOnServer(s -> eater(s).fires().stands().forEach(eater(s).fires()::light));
		context.waitTicks(12);
		context.takeScreenshot("eater_20_all_lit");
		burnTo(context, server, 0.5f);
		waitUntil(context, server, 60, "darker", s -> eater(s).dark() == 2 && eater(s).fires().lit().isEmpty());
		context.waitTicks(4);
		context.takeScreenshot("eater_21_darkness");
		waitUntil(context, server, 160, "shades", s -> shades(s).size() == 2);
		context.waitTicks(10);
		context.takeScreenshot("eater_22_shades");
		context.waitTicks(60);
		stand(context, server, -6.5, 1.5, 0.0, 0.0, 1.0); // so that they come into the light
		server.runOnServer(s -> {
			eater(s).fires().light(eater(s).fires().stands().stream().min(java.util.Comparator.comparingDouble(e -> e.distanceTo(player(s)))).orElseThrow());
		});
		waitUntil(context, server, 240, "the light burns them", s -> {
			if (eater(s).fires().lit().isEmpty()) { // he may put it out before they come: a player lights it again
				eater(s).fires().light(eater(s).fires().stands().stream().min(java.util.Comparator.comparingDouble(e -> e.distanceTo(player(s)))).orElseThrow());
			}
			player(s).setHealth(player(s).getMaxHealth()); // they go for the player, and into the light
			return shades(s).isEmpty();
		});
		idle(context, server);
		burnTo(context, server, 0.25f);
		waitUntil(context, server, 60, "darkest", s -> eater(s).dark() == 3);
		idle(context, server);
		stand(context, server, -9.0, 3.0, 0.0, 0.0, 1.5);
		context.waitTicks(60);
		context.takeScreenshot("eater_23_darkest");
		server.runOnServer(s -> {
			well(s);
			faced(s, 5.0, 0.0);
			eater(s).setNoAi(false);
		});
		for (int i = 0; i < 6; i++) { // some of the fight as it is
			context.waitTicks(25);
			context.takeScreenshot("eater_24_fights_" + i);
			server.runOnServer(LightEaterClientTest::well);
		}
		server.runOnServer(s -> eater(s).setNoAi(true));
		waitUntil(context, server, 260, "he does nothing", s -> !eater(s).busy());
	}

	private static List<ShadeThrall> shades(MinecraftServer s) {
		return player(s).level().getEntitiesOfClass(ShadeThrall.class, eater(s).fires().inside(), Entity::isAlive);
	}

	private static void falls(ClientGameTestContext context, TestServerContext server) {
		stand(context, server, -7.0, 2.0, 0.0, 0.0, 1.5);
		server.runOnServer(s -> {
			faced(s, 0.0, 0.0);
			eater(s).burn();
		});
		context.waitTicks(30);
		List<FirePlace> stands = server.computeOnServer(s -> eater(s).fires().stands());
		server.runOnServer(s -> {
			LightEater eater = eater(s);
			strike(s, 10000.0f);
			check(!eater.isAlive(), "beaten: " + eater.getHealth());
		});
		int before = 0;
		for (int at : new int[] {14, 32, 50, 72, 88, 100}) {
			context.waitTicks(at - before);
			before = at;
			context.takeScreenshot("eater_30_falls_" + at);
		}
		server.runOnServer(s -> check(stands.stream().allMatch(FirePlace::isLit), "all of them burn"));
		waitUntil(context, server, 200, "victory", s -> dungeon(s).completed());
		context.waitTicks(40);
		stand(context, server, -9.0, 0.0, 6.0, 0.0, 2.0);
		context.waitTicks(40);
		context.takeScreenshot("eater_31_after");
		float dark = context.computeOnClient(client -> DarkHall.amount(1.0f));
		check(dark < 0.02f, "light again: " + dark);
	}
}
