package com.delversrealm.test;

import static com.delversrealm.test.EquipmentTests.floor;
import static com.delversrealm.test.MonsterTests.hurt;
import static com.delversrealm.test.MonsterTests.monster;
import static com.delversrealm.test.MonsterTests.place;
import static com.delversrealm.test.MonsterTests.player;

import com.delversrealm.dungeon.CannonBall;
import com.delversrealm.dungeon.ClockCannon;
import com.delversrealm.dungeon.TimeCore;
import com.delversrealm.enemy.ClockworkRegent;
import com.delversrealm.enemy.DungeonMonster.Action;
import com.delversrealm.enemy.GearDisc;
import com.delversrealm.enemy.ModEnemies;
import com.delversrealm.enemy.WardedBoss;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** The master of the clock tower, his barrier, and the cannons that break it. The whole fight is played in client/ChasmClientTest. */
public class ClockTowerTests {
	private static ClockworkRegent regent(GameTestHelper ctx, double x, double z, boolean ai) {
		return (ClockworkRegent) monster(ctx, ModEnemies.CLOCKWORK_REGENT, x, z, ai);
	}

	private static AABB around(GameTestHelper ctx) {
		return new AABB(ctx.absoluteVec(new Vec3(-1.0, 0.0, -1.0)), ctx.absoluteVec(new Vec3(9.0, 8.0, 9.0)));
	}

	private static void well(GameTestHelper ctx, ServerPlayer player, double x, double z) {
		player.setHealth(player.getMaxHealth());
		player.invulnerableTime = 0;
		player.setDeltaMovement(Vec3.ZERO);
		place(ctx, player, x, z);
	}

	/** The long hand sweeps wide, the short one strikes only along its lane; both when the animation shows it. */
	@GameTest(maxTicks = 130, environment = "delversrealm-test:apart")
	public void hisHandsStrikeWhereTheySay(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer player = player(ctx, 3.5, 5.0);
		ClockworkRegent regent = regent(ctx, 3.5, 1.5, false);
		regent.sweep();
		ctx.runAfterDelay(12, () -> ctx.assertTrue(!hurt(player), "the sweep comes later"));
		ctx.runAfterDelay(17, () -> ctx.assertTrue(hurt(player), "the sweep"));
		ctx.runAfterDelay(35, () -> {
			well(ctx, player, 3.5, 6.0);
			regent.thrust();
		});
		ctx.runAfterDelay(51, () -> ctx.assertTrue(!hurt(player), "the thrust comes later"));
		ctx.runAfterDelay(56, () -> ctx.assertTrue(hurt(player), "the thrust"));
		ctx.runAfterDelay(75, () -> {
			well(ctx, player, 5.4, 5.0);
			regent.thrust();
		});
		ctx.runAfterDelay(96, () -> {
			ctx.assertTrue(!hurt(player), "beside its lane");
			regent.discard();
			ctx.succeed();
		});
	}

	/** Somebody who stands still out of reach is no reason to stand still as well. */
	@GameTest(maxTicks = 400, environment = "delversrealm-test:sun_five")
	public void heSetsOutAgainAfterEveryAttack(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer player = player(ctx, 3.5, 7.4);
		ClockworkRegent regent = regent(ctx, 3.5, 0.6, true);
		for (int i = 0; i < 6; i++) {
			int round = i;
			ctx.runAfterDelay(20 + i * 50, () -> {
				well(ctx, player, 3.5, 7.4);
				Vec3 from = ctx.absoluteVec(new Vec3(3.5, 1.0, 0.6));
				regent.teleportTo(from.x, regent.getY(), from.z);
				regent.setTarget(player);
				regent.thrust();
			});
			// it may just be time for his wheels: then he is not idle either
			ctx.runAfterDelay(20 + i * 50 + 37, () -> ctx.assertTrue(regent.getNavigation().isInProgress() || regent.busy(), "stands there after attack " + round));
		}
		ctx.runAfterDelay(330, () -> {
			regent.discard();
			player.discard();
			ctx.succeed();
		});
	}

	@GameTest(maxTicks = 100, environment = "delversrealm-test:apart")
	public void hisWheelsRollOverWhoIsInTheirWay(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer player = player(ctx, 3.5, 7.0);
		ServerPlayer beside = player(ctx, 5.8, 6.0);
		ClockworkRegent regent = regent(ctx, 3.5, 0.5, false);
		regent.gears();
		ctx.runAfterDelay(23, () -> ctx.assertTrue(!hurt(player), "nothing thrown yet"));
		ctx.runAfterDelay(26, () -> ctx.assertTrue(ctx.getLevel().getEntitiesOfClass(GearDisc.class, around(ctx)).size() == 1, "one wheel in the first phase"));
		ctx.runAfterDelay(42, () -> {
			ctx.assertTrue(hurt(player), "run over");
			ctx.assertTrue(!hurt(beside), "not who stands aside");
			regent.onDungeonPhase(3);
			regent.gears();
		});
		ctx.runAfterDelay(69, () -> {
			var wheels = ctx.getLevel().getEntitiesOfClass(GearDisc.class, around(ctx).inflate(4.0));
			ctx.assertTrue(wheels.size() == 5, "five in the last: " + wheels.size());
			wheels.forEach(GearDisc::discard);
			regent.discard();
			ctx.succeed();
		});
	}

	/** However hard one strikes: he does not fall before his barrier was broken twice. */
	@GameTest(maxTicks = 260, environment = "delversrealm-test:apart")
	public void theBarrierHoldsUntilItIsBroken(GameTestHelper ctx) {
		floor(ctx);
		var level = ctx.getLevel();
		ServerPlayer player = player(ctx, 3.5, 6.5);
		player.setInvulnerable(true);
		ClockworkRegent regent = regent(ctx, 1.0, 1.0, true);
		var blow = level.damageSources().playerAttack(player);
		regent.onDungeonPhase(1);
		regent.hurtServer(level, blow, 10_000.0f);
		ctx.assertTrue(regent.isAlive() && Math.abs(regent.getHealth() / regent.getMaxHealth() - 0.75f) < 0.001f, "stops at three quarters: " + regent.getHealth());
		regent.onDungeonPhase(2);
		Vec3 middle = ctx.absoluteVec(new Vec3(4.0, 1.0, 4.0));
		regent.withdraw(middle, around(ctx));
		regent.invulnerableTime = 0;
		ctx.assertTrue(!regent.hurtServer(level, blow, 10.0f), "nothing hurts him on his way");
		ctx.runAfterDelay(65, () -> {
			ctx.assertTrue(regent.isGuarding() && regent.shownAction() == Action.GUARD, "he stands behind his barrier: " + regent.shownAction());
			ctx.assertTrue(regent.position().distanceTo(middle) < 0.3, "in the middle: " + regent.position().subtract(middle));
			ctx.assertTrue(!regent.hurtServer(level, blow, 10.0f), "nothing hurts him there");
			Vec3 out = player.position().subtract(regent.position()); // the client of a real player would move it now
			ctx.assertTrue(player.getDeltaMovement().dot(out) > 0.1, "nobody stays inside: " + player.getDeltaMovement());
		});
		ctx.runAfterDelay(140, () -> {
			ctx.assertTrue(regent.isGuarding() && regent.position().distanceTo(middle) < 0.3, "for as long as it takes");
			regent.shatter();
			ctx.assertTrue(regent.isKneeling() && regent.shownAction() == Action.STAGGER, "on his knees");
			ctx.assertTrue(regent.hurtServer(level, blow, 10_000.0f), "now he can be hurt");
			ctx.assertTrue(Math.abs(regent.getHealth() / regent.getMaxHealth() - 0.4f) < 0.001f, "down to the next barrier: " + regent.getHealth());
			regent.setTarget(player);
		});
		ctx.runAfterDelay(215, () -> ctx.assertTrue(regent.isKneeling(), "long enough to strike him"));
		ctx.runAfterDelay(225, () -> {
			ctx.assertTrue(!regent.isKneeling() && !regent.isWarded(), "up again");
			regent.onDungeonPhase(3);
			regent.invulnerableTime = 0;
			regent.hurtServer(level, blow, 10_000.0f);
			ctx.assertTrue(!regent.isAlive(), "and now nothing holds him");
			regent.discard();
			ctx.succeed();
		});
	}

	@GameTest(maxTicks = 200, environment = "delversrealm-test:apart")
	public void whoFailsIsStruckAndHeMends(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer player = player(ctx, 0.5, 0.5);
		player.setInvulnerable(true);
		ClockworkRegent regent = regent(ctx, 4.0, 4.0, true);
		regent.onDungeonPhase(2);
		regent.setHealth(regent.getMaxHealth() * 0.6f);
		regent.withdraw(ctx.absoluteVec(new Vec3(4.0, 1.0, 4.0)), around(ctx));
		ctx.runAfterDelay(50, () -> {
			ctx.assertTrue(regent.isGuarding(), "guards");
			player.setInvulnerable(false);
			player.setHealth(player.getMaxHealth());
			regent.unleash();
		});
		ctx.runAfterDelay(75, () -> ctx.assertTrue(!hurt(player), "it is seen to come"));
		ctx.runAfterDelay(81, () -> {
			ctx.assertTrue(hurt(player) && player.isAlive(), "everybody is struck, but not killed at once: " + player.getHealth());
			ctx.assertTrue(Math.abs(regent.getHealth() / regent.getMaxHealth() - 0.6f - WardedBoss.MENDS) < 0.01f, "15% more: " + regent.getHealth());
			player.setInvulnerable(true);
		});
		ctx.runAfterDelay(140, () -> {
			ctx.assertTrue(regent.isGuarding(), "and it all starts over");
			regent.discard();
			ctx.succeed();
		});
	}

	/** Gets on, fires at a core, cannot fire again at once, and gets off. */
	@GameTest(maxTicks = 160, environment = "delversrealm-test:apart")
	public void theCannonBreaksTheCores(GameTestHelper ctx) {
		floor(ctx);
		var level = ctx.getLevel();
		ServerPlayer gunner = player(ctx, 0.8, 0.8);
		ClockCannon cannon = ClockCannon.rise(level, ctx.absoluteVec(new Vec3(3.5, 1.0, 1.5)), 0.0f);
		ctx.assertTrue(!cannon.interact(gunner, InteractionHand.MAIN_HAND, Vec3.ZERO).consumesAction(), "not while it rises");
		TimeCore core = TimeCore.fly(level, ctx.absoluteVec(new Vec3(3.5, 0.0, -0.8)), Math.PI / 2.0, 0.0, 0);
		ctx.runAfterDelay(30, () -> {
			ctx.assertTrue(cannon.interact(gunner, InteractionHand.MAIN_HAND, Vec3.ZERO).consumesAction() && gunner.getVehicle() == cannon, "on it");
			ServerPlayer other = player(ctx, 6.0, 1.0);
			ctx.assertTrue(!cannon.interact(other, InteractionHand.MAIN_HAND, Vec3.ZERO).consumesAction() && !cannon.fire(other), "only one at a time");
			other.discard();
		});
		ctx.runAfterDelay(40, () -> {
			Vec3 way = core.at(level.getGameTime() + 4).add(0.0, TimeCore.MIDDLE, 0.0).subtract(gunner.getEyePosition());
			gunner.setYRot((float) (Math.toDegrees(Math.atan2(way.z, way.x)) - 90.0));
			gunner.setXRot((float) -Math.toDegrees(Math.atan2(way.y, way.horizontalDistance())));
			ctx.assertTrue(cannon.fire(gunner), "fires");
			ctx.assertTrue(!cannon.fire(gunner), "has to be loaded again");
		});
		ctx.runAfterDelay(50, () -> ctx.assertTrue(core.isShot(), "the core is hit"));
		ctx.runAfterDelay(68, () -> {
			ctx.assertTrue(core.isRemoved(), "and gone");
			ctx.assertTrue(cannon.fire(gunner), "loaded");
			gunner.stopRiding();
			ctx.assertTrue(!cannon.isVehicle() && gunner.position().distanceTo(cannon.position()) < 2.5, "off it: " + gunner.position().subtract(cannon.position()));
			cannon.sink();
		});
		ctx.runAfterDelay(95, () -> {
			ctx.assertTrue(cannon.isRemoved(), "back in the floor");
			ctx.succeed();
		});
	}

	@GameTest(maxTicks = 90, environment = "delversrealm-test:apart")
	public void theBarrierStopsTheBalls(GameTestHelper ctx) {
		floor(ctx);
		var level = ctx.getLevel();
		ServerPlayer gunner = player(ctx, 0.5, 0.5);
		gunner.setInvulnerable(true);
		ClockworkRegent regent = regent(ctx, 4.0, 4.0, true);
		regent.withdraw(ctx.absoluteVec(new Vec3(4.0, 1.0, 4.0)), around(ctx));
		Vec3 from = ctx.absoluteVec(new Vec3(4.0, 3.0, 0.3));
		Vec3 way = new Vec3(0.0, 0.0, 1.0);
		ctx.runAfterDelay(40, () -> CannonBall.fire(level, gunner, from, way));
		ctx.runAfterDelay(50, () -> {
			ctx.assertTrue(regent.getHealth() == regent.getMaxHealth(), "unhurt behind the barrier");
			ctx.assertTrue(level.getEntitiesOfClass(CannonBall.class, around(ctx).inflate(8.0)).isEmpty(), "the ball is gone");
			regent.shatter();
			CannonBall.fire(level, gunner, from, way);
		});
		ctx.runAfterDelay(60, () -> {
			ctx.assertTrue(regent.getHealth() < regent.getMaxHealth(), "hurt without it");
			regent.discard();
			ctx.succeed();
		});
	}
}
