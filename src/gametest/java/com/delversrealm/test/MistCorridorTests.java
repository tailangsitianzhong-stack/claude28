package com.delversrealm.test;

import static com.delversrealm.test.EquipmentTests.floor;
import static com.delversrealm.test.MonsterTests.hurt;
import static com.delversrealm.test.MonsterTests.monster;
import static com.delversrealm.test.MonsterTests.place;
import static com.delversrealm.test.MonsterTests.player;

import com.delversrealm.enemy.AntlerKeeper;
import com.delversrealm.enemy.Archer;
import com.delversrealm.enemy.DungeonMonster.Action;
import com.delversrealm.enemy.LampOrb;
import com.delversrealm.enemy.MistDancer;
import com.delversrealm.enemy.MistMirage;
import com.delversrealm.enemy.MistSovereign;
import com.delversrealm.enemy.ModEnemies;
import com.delversrealm.enemy.ResinWeaver;
import com.delversrealm.enemy.Strayfire;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** The monsters of the mist corridor. The sovereign's trial is played in client/ChasmClientTest. */
public class MistCorridorTests {
	private static AABB around(GameTestHelper ctx) {
		return new AABB(ctx.absoluteVec(new Vec3(-2.0, 0.0, -2.0)), ctx.absoluteVec(new Vec3(10.0, 8.0, 12.0)));
	}

	private static void well(GameTestHelper ctx, ServerPlayer player, double x, double z) {
		player.setHealth(player.getMaxHealth());
		player.invulnerableTime = 0;
		player.removeAllEffects();
		player.setDeltaMovement(Vec3.ZERO);
		place(ctx, player, x, z);
	}

	/** It cuts, then is gone into the mist where nothing hurts it, and comes out of it behind who it fights. */
	@GameTest(maxTicks = 100, environment = "delversrealm-test:apart")
	public void theDancerCutsAndFades(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer player = player(ctx, 3.5, 3.4);
		MistDancer dancer = monster(ctx, ModEnemies.MIST_DANCER, 3.5, 2.0, false);
		dancer.cut();
		ctx.runAfterDelay(8, () -> ctx.assertTrue(hurt(player), "cut"));
		ctx.runAfterDelay(20, () -> {
			well(ctx, player, 3.5, 3.4);
			dancer.setNoAi(false);
			dancer.setTarget(player);
			dancer.fade();
		});
		ctx.runAfterDelay(31, () -> {
			ctx.assertTrue(dancer.isInvisible() && dancer.isHidden(), "gone into the mist");
			ctx.assertTrue(!dancer.hurtServer(ctx.getLevel(), ctx.getLevel().damageSources().playerAttack(player), 5.0f), "nothing hurts it there");
		});
		ctx.runAfterDelay(60, () -> {
			ctx.assertTrue(!dancer.isInvisible(), "back again");
			// the player looks towards positive z, so behind is towards negative z
			ctx.assertTrue(dancer.getZ() < player.getZ(), "behind: " + (dancer.getZ() - player.getZ()));
			dancer.discard();
			ctx.succeed();
		});
	}

	@GameTest(maxTicks = 80, environment = "delversrealm-test:apart")
	public void theArcherShootsFire(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer player = player(ctx, 3.5, 4.0); // near: the arrows of monsters scatter
		Archer archer = monster(ctx, ModEnemies.LAMP_ARCHER, 3.5, 0.8, false);
		archer.setTarget(player);
		archer.draw();
		ctx.runAfterDelay(16, () -> ctx.assertTrue(ctx.getLevel().getEntitiesOfClass(AbstractArrow.class, around(ctx)).isEmpty(), "draws first"));
		ctx.runAfterDelay(20, () -> ctx.assertTrue(hurt(player) || ctx.getLevel().getEntitiesOfClass(AbstractArrow.class, around(ctx)).stream().anyMatch(a -> a.isOnFire()), "a burning arrow"));
		ctx.runAfterDelay(34, () -> {
			ctx.assertTrue(hurt(player), "hit by it");
			archer.discard();
			ctx.succeed();
		});
	}

	@GameTest(maxTicks = 80, environment = "delversrealm-test:apart")
	public void theResinHoldsTheFeet(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer player = player(ctx, 3.5, 6.0);
		ServerPlayer beside = player(ctx, 7.0, 6.0);
		ResinWeaver weaver = monster(ctx, ModEnemies.RESIN_WEAVER, 3.5, 0.8, false);
		weaver.weave(player.position());
		ctx.runAfterDelay(15, () -> ctx.assertTrue(!player.hasEffect(MobEffects.SLOWNESS), "seen to come"));
		ctx.runAfterDelay(30, () -> {
			ctx.assertTrue(player.hasEffect(MobEffects.SLOWNESS), "stuck in it");
			ctx.assertTrue(!beside.hasEffect(MobEffects.SLOWNESS), "not who stands aside");
			weaver.discard();
			ctx.succeed();
		});
	}

	@GameTest(maxTicks = 80, environment = "delversrealm-test:apart")
	public void theStrayfireBurstsWhenStruck(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer player = player(ctx, 3.5, 3.5);
		Strayfire fire = monster(ctx, ModEnemies.STRAYFIRE, 3.5, 2.5, true);
		fire.setHealth(fire.getMaxHealth() / 2.0f);
		ctx.runAfterDelay(8, () -> ctx.assertTrue(fire.shownAction() == Action.BURST && !hurt(player), "swells first: " + fire.shownAction()));
		ctx.runAfterDelay(26, () -> ctx.assertTrue(hurt(player), "bursts"));
		ctx.runAfterDelay(34, () -> {
			ctx.assertTrue(fire.isRemoved(), "and is gone");
			ctx.succeed();
		});
	}

	@GameTest(maxTicks = 120, environment = "delversrealm-test:apart")
	public void theKeeperSmashesAndCharges(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer player = player(ctx, 3.5, 4.0);
		AntlerKeeper keeper = monster(ctx, ModEnemies.ANTLER_KEEPER, 3.5, 1.2, false);
		keeper.smash();
		ctx.runAfterDelay(9, () -> ctx.assertTrue(!hurt(player), "raises the hammer first"));
		ctx.runAfterDelay(14, () -> ctx.assertTrue(hurt(player), "brought down"));
		ctx.runAfterDelay(30, () -> {
			well(ctx, player, 3.5, 6.5);
			keeper.setTarget(player);
			keeper.charge();
		});
		ctx.runAfterDelay(45, () -> ctx.assertTrue(!hurt(player), "paws the ground first"));
		ctx.runAfterDelay(62, () -> {
			ctx.assertTrue(hurt(player), "run down");
			ctx.assertTrue(keeper.getZ() > ctx.absoluteVec(new Vec3(0.0, 0.0, 3.0)).z, "has run: " + keeper.position());
			keeper.discard();
			ctx.succeed();
		});
	}

	@GameTest(maxTicks = 140, environment = "delversrealm-test:apart")
	public void theSovereignSendsItsLightsAndComesBehind(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer player = player(ctx, 4.0, 7.0);
		MistSovereign sovereign = (MistSovereign) monster(ctx, ModEnemies.MIST_SOVEREIGN, 4.0, 0.5, false);
		sovereign.setTarget(player);
		sovereign.volley();
		ctx.runAfterDelay(20, () -> ctx.assertTrue(!hurt(player), "seen to come"));
		ctx.runAfterDelay(25, () -> ctx.assertTrue(ctx.getLevel().getEntitiesOfClass(LampOrb.class, around(ctx)).size() >= 3 || hurt(player), "lights fly"));
		ctx.runAfterDelay(50, () -> {
			ctx.assertTrue(hurt(player), "hit by one");
			sovereign.setTarget(player);
			sovereign.blink();
		});
		ctx.runAfterDelay(80, () -> {
			ctx.assertTrue(sovereign.getZ() < player.getZ() && sovereign.distanceTo(player) < 4.5, "behind: " + sovereign.position().subtract(player.position()));
			sovereign.discard();
			ctx.succeed();
		});
	}

	/** Behind the lanterns it is not to be seen nor struck, and its empty shapes are not anything at all. */
	@GameTest(maxTicks = 60, environment = "delversrealm-test:apart")
	public void theShapesCannotBeTouched(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer player = player(ctx, 3.5, 6.0);
		MistSovereign sovereign = (MistSovereign) monster(ctx, ModEnemies.MIST_SOVEREIGN, 2.0, 1.0, false);
		MistMirage shape = monster(ctx, ModEnemies.MIST_MIRAGE, 6.0, 1.0, false);
		shape.show(false);
		sovereign.vanish();
		ctx.runAfterDelay(5, () -> {
			ctx.assertTrue(sovereign.isInvisible() && !sovereign.isPickable(), "gone");
			ctx.assertTrue(!shape.isPickable() && !shape.hurtServer(ctx.getLevel(), ctx.getLevel().damageSources().playerAttack(player), 100.0f), "nothing there");
			ctx.assertTrue(shape.shownAction() == Action.POSE_FAKE, "the wrong hand: " + shape.shownAction());
			sovereign.reveal(sovereign.position(), 0.0f);
			ctx.assertTrue(!sovereign.isInvisible() && sovereign.isPickable(), "there again");
			sovereign.discard();
			shape.discard();
			ctx.succeed();
		});
	}
}
