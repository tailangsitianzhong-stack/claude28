package com.delversrealm.test;

import static com.delversrealm.test.EquipmentTests.floor;
import static com.delversrealm.test.MonsterTests.entranceAndEnd;
import static com.delversrealm.test.MonsterTests.hurt;
import static com.delversrealm.test.MonsterTests.monster;
import static com.delversrealm.test.MonsterTests.place;
import static com.delversrealm.test.MonsterTests.player;

import com.delversrealm.enemy.Acolyte;
import com.delversrealm.enemy.Archer;
import com.delversrealm.enemy.BloodGolem;
import com.delversrealm.enemy.BloodSoldier;
import com.delversrealm.enemy.Boss;
import com.delversrealm.enemy.CrystalSpike;
import com.delversrealm.enemy.ModEnemies;
import com.delversrealm.enemy.Seraph;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;

/** The monsters of the Crimson Soul: they drink the life of whom they hit, and crystal comes out of the floor. */
public class BloodTests {
	@GameTest(maxTicks = 260)
	public void theReaperComesAndGoesWithCrystal(GameTestHelper ctx) {
		entranceAndEnd(ctx, ModEnemies.BLOOD_REAPER);
	}

	/** A blow mends it by four fifths of its damage, once, however many it hits. */
	@GameTest(maxTicks = 100)
	public void theReaperDrinks(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer player = player(ctx, 3.5, 6.0);
		player.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(100.0);
		player.setHealth(100.0f);
		player(ctx, 5.0, 6.0);
		Boss boss = monster(ctx, ModEnemies.BLOOD_REAPER, 3.5, 2.6, false);
		boss.setHealth(100.0f);
		boss.sweep();
		ctx.runAfterDelay(14, () -> ctx.assertTrue(!hurt(player) && boss.getHealth() == 100.0f, "too early"));
		ctx.runAfterDelay(20, () -> {
			ctx.assertTrue(hurt(player) && Math.abs(boss.getHealth() - 108.8f) < 0.1f, "mended: " + boss.getHealth());
			boss.discard();
			ctx.succeed();
		});
	}

	/** Its blow mends it; when it falls, its crystal bursts a second later. */
	@GameTest(maxTicks = 80)
	public void theSoldierDrinksAndBursts(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer player = player(ctx, 3.5, 4.0);
		ServerPlayer away = player(ctx, 3.5, 7.0);
		BloodSoldier soldier = monster(ctx, ModEnemies.BLOOD_SOLDIER, 3.5, 2.8, false);
		soldier.setHealth(10.0f);
		soldier.attack();
		ctx.runAfterDelay(10, () -> {
			ctx.assertTrue(hurt(player) && soldier.getHealth() > 14.0f, "mended by its blow: " + soldier.getHealth());
			place(ctx, player, 3.5, 4.0);
			player.setHealth(player.getMaxHealth());
			player.invulnerableTime = 0;
			soldier.hurtServer(ctx.getLevel(), ctx.getLevel().damageSources().genericKill(), 1000.0f);
		});
		ctx.runAfterDelay(26, () -> ctx.assertTrue(!hurt(player), "only the circle so far"));
		ctx.runAfterDelay(34, () -> {
			ctx.assertTrue(hurt(player) && !hurt(away), "whoever stayed near it");
			ctx.succeed();
		});
	}

	@GameTest(maxTicks = 110)
	public void theArchersSpikesCanBeSteppedOutOf(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer target = player(ctx, 3.5, 6.0);
		Archer archer = monster(ctx, ModEnemies.BLOOD_ARCHER, 3.5, 1.0, false);
		archer.setTarget(target);
		archer.draw();
		ctx.runAfterDelay(16, () -> {
			ctx.assertTrue(!hurt(target), "only the circle so far");
			place(ctx, target, 6.0, 6.0);
		});
		ctx.runAfterDelay(34, () -> {
			ctx.assertTrue(!hurt(target), "out of the circle in time");
			archer.draw();
		});
		ctx.runAfterDelay(57, () -> {
			ctx.assertTrue(hurt(target), "who stands still is hit");
			ctx.assertTrue(spikes(ctx, archer) > 0, "spikes to be seen");
			archer.discard();
		});
		ctx.runAfterDelay(85, () -> {
			ctx.assertTrue(spikes(ctx, archer) == 0, "gone again");
			ctx.succeed();
		});
	}

	private static int spikes(GameTestHelper ctx, Archer around) {
		return ctx.getLevel().getEntitiesOfClass(CrystalSpike.class, around.getBoundingBox().inflate(8.0)).size();
	}

	/** The row runs straight ahead, one step after the other, and hits nobody beside it. */
	@GameTest(maxTicks = 60)
	public void theGolemsRowRunsStraightAhead(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer far = player(ctx, 3.5, 7.0);
		ServerPlayer beside = player(ctx, 5.6, 5.0);
		BloodGolem golem = monster(ctx, ModEnemies.BLOOD_GOLEM, 3.5, 1.2, false);
		golem.attack();
		ctx.runAfterDelay(15, () -> ctx.assertTrue(!hurt(far), "not at once"));
		ctx.runAfterDelay(26, () -> {
			ctx.assertTrue(hurt(far) && !hurt(beside), "only on the line: " + far.getHealth() + ", " + beside.getHealth());
			golem.discard();
			ctx.succeed();
		});
	}

	@GameTest(maxTicks = 60)
	public void theAcolyteGivesTheOthersASkin(GameTestHelper ctx) {
		floor(ctx);
		Acolyte acolyte = monster(ctx, ModEnemies.BLOOD_ACOLYTE, 2.5, 2.5, false);
		BloodSoldier soldier = monster(ctx, ModEnemies.BLOOD_SOLDIER, 5.5, 4.5, false);
		acolyte.swing(InteractionHand.MAIN_HAND);
		ctx.runAfterDelay(12, () -> {
			ctx.assertTrue(soldier.getAbsorptionAmount() == 8.0f && acolyte.getAbsorptionAmount() == 0.0f, "eight points: " + soldier.getAbsorptionAmount());
			acolyte.discard();
			soldier.discard();
			ctx.succeed();
		});
	}

	/** Close to it one is safe; whoever is in the ring is drained. */
	@GameTest(maxTicks = 60)
	public void theSeraphHarvestsAllAround(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer near = player(ctx, 3.5, 3.0);
		ServerPlayer far = player(ctx, 3.5, 5.8);
		Seraph seraph = monster(ctx, ModEnemies.BLOOD_SERAPH, 3.5, 1.2, false);
		seraph.setHealth(40.0f);
		seraph.judge(far.position());
		ctx.runAfterDelay(20, () -> ctx.assertTrue(!hurt(far), "only marked so far"));
		ctx.runAfterDelay(26, () -> {
			ctx.assertTrue(hurt(far) && !hurt(near), "the ring, not its middle: " + far.getHealth() + ", " + near.getHealth());
			ctx.assertTrue(seraph.getHealth() > 45.0f, "mended: " + seraph.getHealth());
			seraph.discard();
			ctx.succeed();
		});
	}
}
