package com.delversrealm.test;

import static com.delversrealm.test.EquipmentTests.floor;
import static com.delversrealm.test.MonsterTests.hurt;
import static com.delversrealm.test.MonsterTests.monster;
import static com.delversrealm.test.MonsterTests.place;
import static com.delversrealm.test.MonsterTests.player;

import com.delversrealm.enemy.Archer;
import com.delversrealm.enemy.DungeonMonster.Action;
import com.delversrealm.enemy.Executioner;
import com.delversrealm.enemy.HurledAxe;
import com.delversrealm.enemy.ModEnemies;
import com.delversrealm.enemy.SpearShot;
import com.delversrealm.enemy.TombBlade;
import com.delversrealm.enemy.TombScarab;
import com.delversrealm.enemy.TrialPharaoh;
import com.delversrealm.enemy.WrapPriest;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** The monsters of the trial corridor. The king's trial is played in client/ChasmClientTest. */
public class TrialCorridorTests {
	private static AABB around(GameTestHelper ctx) {
		return new AABB(ctx.absoluteVec(new Vec3(-1.0, 0.0, -1.0)), ctx.absoluteVec(new Vec3(9.0, 8.0, 9.0)));
	}

	private static void well(GameTestHelper ctx, ServerPlayer player, double x, double z) {
		player.setHealth(player.getMaxHealth());
		player.invulnerableTime = 0;
		player.removeAllEffects();
		player.setDeltaMovement(Vec3.ZERO);
		place(ctx, player, x, z);
	}

	/** Both swords cut, the second right after the first. */
	@GameTest(maxTicks = 60, environment = "delversrealm-test:apart")
	public void theBladeCutsTwice(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer player = player(ctx, 3.5, 3.6);
		TombBlade blade = monster(ctx, ModEnemies.TOMB_BLADE, 3.5, 1.5, false);
		float[] after = new float[1];
		blade.attack();
		ctx.runAfterDelay(5, () -> ctx.assertTrue(!hurt(player), "not yet"));
		ctx.runAfterDelay(9, () -> {
			ctx.assertTrue(hurt(player), "the first sword");
			after[0] = player.getHealth();
			place(ctx, player, 3.5, 3.6);
		});
		ctx.runAfterDelay(15, () -> {
			ctx.assertTrue(player.getHealth() < after[0], "and the second: " + player.getHealth() + " after " + after[0]);
			blade.discard();
			ctx.succeed();
		});
	}

	@GameTest(maxTicks = 80, environment = "delversrealm-test:apart")
	public void theWardenThrowsItsSpear(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer player = player(ctx, 3.5, 6.5);
		Archer warden = monster(ctx, ModEnemies.SPEAR_WARDEN, 3.5, 0.8, false);
		warden.setTarget(player);
		warden.draw();
		ctx.runAfterDelay(17, () -> ctx.assertTrue(!hurt(player), "draws back first"));
		ctx.runAfterDelay(20, () -> ctx.assertTrue(ctx.getLevel().getEntitiesOfClass(SpearShot.class, around(ctx)).size() == 1 || hurt(player), "a spear flies"));
		ctx.runAfterDelay(30, () -> {
			ctx.assertTrue(hurt(player), "hit by it: " + player.getHealth());
			warden.discard();
			ctx.succeed();
		});
	}

	@GameTest(maxTicks = 80, environment = "delversrealm-test:apart")
	public void theWrappingsHoldTheFeet(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer player = player(ctx, 3.5, 6.0);
		ServerPlayer beside = player(ctx, 5.8, 6.0);
		WrapPriest priest = monster(ctx, ModEnemies.WRAP_PRIEST, 3.5, 0.8, false);
		priest.bind();
		ctx.runAfterDelay(15, () -> ctx.assertTrue(!hurt(player), "seen to come"));
		ctx.runAfterDelay(22, () -> {
			ctx.assertTrue(hurt(player) && player.hasEffect(MobEffects.SLOWNESS), "bound: " + player.getHealth());
			ctx.assertTrue(!hurt(beside) && !beside.hasEffect(MobEffects.SLOWNESS), "not who stands aside");
			priest.discard();
			ctx.succeed();
		});
	}

	/** It bites, and once it has lost half its health it swells up and is gone, throwing away who is near. */
	@GameTest(maxTicks = 120, environment = "delversrealm-test:apart")
	public void theScarabBitesAndBursts(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer player = player(ctx, 3.5, 3.0);
		TombScarab scarab = monster(ctx, ModEnemies.TOMB_SCARAB, 3.5, 2.0, false);
		scarab.bite();
		ctx.runAfterDelay(8, () -> {
			ctx.assertTrue(hurt(player), "bitten");
			well(ctx, player, 3.5, 4.0);
			scarab.setNoAi(false);
			scarab.setHealth(scarab.getMaxHealth() / 2.0f);
		});
		ctx.runAfterDelay(16, () -> ctx.assertTrue(scarab.shownAction() == Action.BURST && !hurt(player), "swells first: " + scarab.shownAction()));
		ctx.runAfterDelay(34, () -> ctx.assertTrue(hurt(player), "bursts"));
		ctx.runAfterDelay(42, () -> {
			ctx.assertTrue(scarab.isRemoved(), "and is gone");
			ctx.succeed();
		});
	}

	@GameTest(maxTicks = 120, environment = "delversrealm-test:apart")
	public void theExecutionerChopsAndThrows(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer player = player(ctx, 3.5, 4.0);
		Executioner executioner = monster(ctx, ModEnemies.JACKAL_EXECUTIONER, 3.5, 1.0, false);
		executioner.chop();
		ctx.runAfterDelay(12, () -> ctx.assertTrue(!hurt(player), "raises the axe first"));
		ctx.runAfterDelay(17, () -> ctx.assertTrue(hurt(player), "brought down"));
		ctx.runAfterDelay(40, () -> {
			well(ctx, player, 3.5, 7.0);
			executioner.setTarget(player);
			executioner.hurl();
		});
		ctx.runAfterDelay(58, () -> ctx.assertTrue(!hurt(player), "not yet thrown"));
		ctx.runAfterDelay(61, () -> ctx.assertTrue(ctx.getLevel().getEntitiesOfClass(HurledAxe.class, around(ctx)).size() == 1 || hurt(player), "it flies"));
		ctx.runAfterDelay(72, () -> {
			ctx.assertTrue(hurt(player), "hit by it: " + player.getHealth());
			executioner.discard();
			ctx.succeed();
		});
	}

	/** The sandstorm widens as it goes and throws back who stands in it, once; behind the king there is none of it. */
	@GameTest(maxTicks = 100, environment = "delversrealm-test:apart")
	public void theKingSendsASandstorm(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer player = player(ctx, 3.5, 6.5);
		ServerPlayer behind = player(ctx, 3.5, 0.0);
		TrialPharaoh king = (TrialPharaoh) monster(ctx, ModEnemies.TRIAL_PHARAOH, 3.5, 2.0, false);
		king.sandstorm();
		ctx.runAfterDelay(21, () -> ctx.assertTrue(!hurt(player), "seen to come"));
		ctx.runAfterDelay(40, () -> {
			ctx.assertTrue(hurt(player) && player.hasEffect(MobEffects.SLOWNESS), "in the sand: " + player.getHealth());
			ctx.assertTrue(!hurt(behind), "not behind him");
			ctx.assertTrue(player.getMaxHealth() - player.getHealth() < 15.0f, "only once: " + player.getHealth());
			king.discard();
			ctx.succeed();
		});
	}
}
