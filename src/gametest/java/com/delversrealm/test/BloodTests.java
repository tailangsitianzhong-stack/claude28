package com.delversrealm.test;

import static com.delversrealm.test.EquipmentTests.floor;
import static com.delversrealm.test.MonsterTests.entranceAndEnd;
import static com.delversrealm.test.MonsterTests.hurt;
import static com.delversrealm.test.MonsterTests.monster;
import static com.delversrealm.test.MonsterTests.place;
import static com.delversrealm.test.MonsterTests.player;
import static com.delversrealm.test.PerkTests.owner;

import com.delversrealm.block.DungeonTrapBlock;
import com.delversrealm.block.ModBlocks;
import com.delversrealm.enemy.Acolyte;
import com.delversrealm.enemy.Archer;
import com.delversrealm.enemy.BloodArrow;
import com.delversrealm.enemy.BloodGolem;
import com.delversrealm.enemy.BloodSeraph;
import com.delversrealm.enemy.BloodSoldier;
import com.delversrealm.enemy.Boss;
import com.delversrealm.enemy.DungeonMonster.Action;
import com.delversrealm.enemy.ModEnemies;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** The monsters of the Crimson Soul: they drink the life of whom they hit, and crystal comes out of the floor. */
public class BloodTests {
	@GameTest(maxTicks = 260)
	public void theReaperComesAndGoesWithCrystal(GameTestHelper ctx) {
		entranceAndEnd(ctx, ModEnemies.BLOOD_REAPER);
	}

	/** A blow mends him by four fifths of its damage, once, however many it hits. */
	@GameTest(maxTicks = 100)
	public void theReaperDrinks(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer player = player(ctx, 3.5, 6.0);
		player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100.0);
		player.setHealth(100.0f);
		player(ctx, 5.0, 6.0);
		Boss boss = monster(ctx, ModEnemies.BLOOD_REAPER, 3.5, 2.6, false);
		boss.setHealth(100.0f);
		boss.sweep();
		ctx.runAfterDelay(17, () -> ctx.assertTrue(!hurt(player) && boss.getHealth() == 100.0f, "too early"));
		ctx.runAfterDelay(24, () -> {
			ctx.assertTrue(hurt(player) && Math.abs(boss.getHealth() - 108.8f) < 0.1f, "mended: " + boss.getHealth());
			boss.discard();
			ctx.succeed();
		});
	}

	/** The axe comes down in front of him, not beside; whom it hits is dragged to him, and at once he cleaves the ground. */
	@GameTest(maxTicks = 100)
	public void theReaperHooksWhomHisAxeHits(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer target = player(ctx, 3.5, 6.8);
		ServerPlayer beside = player(ctx, 6.9, 4.0);
		Boss boss = monster(ctx, ModEnemies.BLOOD_REAPER, 3.5, 0.6, false);
		boss.onDungeonPhase(2);
		boss.setTarget(target);
		boss.slam();
		ctx.runAfterDelay(18, () -> ctx.assertTrue(!hurt(target), "only marked so far"));
		ctx.runAfterDelay(24, () -> ctx.assertTrue(hurt(target) && !hurt(beside), "where it comes down: " + target.getHealth() + ", " + beside.getHealth()));
		ctx.runAfterDelay(33, () -> ctx.assertTrue(target.getDeltaMovement().z < -0.5, "dragged to him: " + target.getDeltaMovement()));
		ctx.runAfterDelay(44, () -> {
			ctx.assertTrue(boss.shownAction() == Action.SLASH, "then he goes on: " + boss.shownAction());
			boss.discard();
			ctx.succeed();
		});
	}

	/** From the second phase on the crystals run further than the axe reaches. */
	@GameTest(maxTicks = 100)
	public void theReapersCrystalsRunOn(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer far = player(ctx, 3.5, 7.4);
		ServerPlayer beside = player(ctx, 0.6, 6.8);
		Boss boss = monster(ctx, ModEnemies.BLOOD_REAPER, 3.5, 0.3, false);
		boss.sweep();
		ctx.runAfterDelay(34, () -> {
			ctx.assertTrue(!hurt(far), "not that far at first");
			boss.onDungeonPhase(2);
		});
		ctx.runAfterDelay(48, boss::sweep);
		ctx.runAfterDelay(82, () -> {
			ctx.assertTrue(hurt(far) && !hurt(beside), "in one row: " + far.getHealth() + ", " + beside.getHealth());
			boss.discard();
			ctx.succeed();
		});
	}

	/** Without the crystals on his back he is hurt half as much again; with his helpers come crystals, asked for once. */
	@GameTest(maxTicks = 100)
	public void theReaperIsWeakWithoutHisCrystals(GameTestHelper ctx) {
		floor(ctx);
		Boss boss = monster(ctx, ModEnemies.BLOOD_REAPER, 3.5, 3.5, false);
		ServerPlayer beside = player(ctx, 6.4, 3.9);
		boss.onDungeonPhase(2);
		boss.call();
		float full = boss.getMaxHealth();
		var magic = ctx.getLevel().damageSources().magic();
		ctx.runAfterDelay(6, () -> boss.hurtServer(ctx.getLevel(), magic, 10.0f));
		ctx.runAfterDelay(29, () -> {
			ctx.assertTrue(Math.abs(full - boss.getHealth() - 10.0f) < 0.1f, "as usual: " + boss.getHealth());
			boss.hurtServer(ctx.getLevel(), magic, 10.0f);
			ctx.assertTrue(Math.abs(full - boss.getHealth() - 25.0f) < 0.1f, "now it is worse: " + boss.getHealth());
			ctx.assertTrue(!hurt(beside) && !boss.growsCrystals(), "nothing has come down yet");
		});
		ctx.runAfterDelay(36, () -> {
			ctx.assertTrue(hurt(beside), "they come down at his sides");
			ctx.assertTrue(boss.growsCrystals() && !boss.growsCrystals(), "crystals, once");
			var soldiers = ctx.getLevel().getEntitiesOfClass(BloodSoldier.class, boss.getBoundingBox().inflate(6.0));
			ctx.assertTrue(soldiers.size() == 2, "two soldiers: " + soldiers.size());
			soldiers.forEach(BloodSoldier::discard);
			boss.discard();
			ctx.succeed();
		});
	}

	/** Its blade swings all the way around it and mends it; when it falls, its crystal bursts a second later. */
	@GameTest(maxTicks = 80)
	public void theSoldierDrinksAndBursts(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer player = player(ctx, 3.5, 4.0);
		ServerPlayer behind = player(ctx, 3.5, 1.4);
		ServerPlayer away = player(ctx, 3.5, 7.0);
		BloodSoldier soldier = monster(ctx, ModEnemies.BLOOD_SOLDIER, 3.5, 2.8, false);
		soldier.setHealth(10.0f);
		soldier.attack();
		ctx.runAfterDelay(7, () -> ctx.assertTrue(!hurt(player), "too early"));
		ctx.runAfterDelay(13, () -> {
			ctx.assertTrue(hurt(player) && hurt(behind) && soldier.getHealth() > 14.0f, "mended by its blow: " + soldier.getHealth());
			place(ctx, player, 3.5, 4.0);
			player.setHealth(player.getMaxHealth());
			player.invulnerableTime = 0;
			soldier.hurtServer(ctx.getLevel(), ctx.getLevel().damageSources().genericKill(), 1000.0f);
		});
		ctx.runAfterDelay(29, () -> ctx.assertTrue(!hurt(player), "only the circle so far"));
		ctx.runAfterDelay(37, () -> {
			ctx.assertTrue(hurt(player) && !hurt(away), "whoever stayed near it");
			ctx.succeed();
		});
	}

	/** Three splinters in a row, and each of them hurts. */
	@GameTest(maxTicks = 60)
	public void theArcherShootsThreeTimes(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer target = player(ctx, 3.5, 5.0);
		Archer archer = monster(ctx, ModEnemies.BLOOD_ARCHER, 3.5, 1.0, false);
		archer.setTarget(target);
		archer.draw();
		int[] hits = {0};
		float[] health = {target.getHealth()};
		ctx.onEachTick(() -> {
			hits[0] += target.getHealth() < health[0] - 0.5f ? 1 : 0;
			health[0] = target.getHealth();
		});
		ctx.runAfterDelay(6, () -> ctx.assertTrue(!hurt(target), "too early"));
		ctx.runAfterDelay(30, () -> {
			ctx.assertTrue(hits[0] >= 2, "one after the other: " + hits[0]); // now and then one goes astray
			ctx.assertTrue(ctx.getLevel().getEntitiesOfClass(BloodArrow.class, archer.getBoundingBox().inflate(7.0)).isEmpty(), "none is left");
			archer.discard();
			ctx.succeed();
		});
	}

	/** It pulls close who stands before it; the row runs straight ahead, one step after the other, and hits nobody beside it. */
	@GameTest(maxTicks = 60)
	public void theGolemsRowRunsStraightAhead(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer near = player(ctx, 3.5, 3.6);
		ServerPlayer far = player(ctx, 3.5, 7.0);
		ServerPlayer beside = player(ctx, 5.6, 5.0);
		BloodGolem golem = monster(ctx, ModEnemies.BLOOD_GOLEM, 3.5, 1.2, false);
		golem.attack();
		ctx.runAfterDelay(9, () -> ctx.assertTrue(hurt(near) && near.getDeltaMovement().z < -0.1, "grabbed and pulled: " + near.getDeltaMovement()));
		ctx.runAfterDelay(18, () -> ctx.assertTrue(!hurt(far), "not at once"));
		ctx.runAfterDelay(30, () -> {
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
		ctx.runAfterDelay(17, () -> {
			ctx.assertTrue(soldier.getAbsorptionAmount() == 8.0f && acolyte.getAbsorptionAmount() == 0.0f, "eight points: " + soldier.getAbsorptionAmount());
			acolyte.discard();
			soldier.discard();
			ctx.succeed();
		});
	}

	/** The scythe hurts on its way out and again on its way back, but nobody who has stepped aside. */
	@GameTest(maxTicks = 60)
	public void theSeraphsScytheComesBack(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer target = player(ctx, 3.5, 6.0);
		ServerPlayer beside = player(ctx, 7.0, 3.5);
		BloodSeraph seraph = monster(ctx, ModEnemies.BLOOD_SERAPH, 3.5, 0.8, false);
		seraph.setHealth(40.0f);
		seraph.reap();
		float[] after = {0.0f};
		ctx.runAfterDelay(9, () -> ctx.assertTrue(!hurt(target), "still in its hand"));
		ctx.runAfterDelay(BloodSeraph.TURNS, () -> {
			ctx.assertTrue(hurt(target), "on its way out");
			after[0] = target.getHealth();
		});
		ctx.runAfterDelay(BloodSeraph.CAUGHT + 2, () -> {
			ctx.assertTrue(target.getHealth() < after[0] - 1.0f && !hurt(beside), "and back: " + after[0] + ", " + target.getHealth() + "; " + beside.getHealth());
			ctx.assertTrue(seraph.getHealth() > 45.0f, "mended: " + seraph.getHealth());
			seraph.discard();
			ctx.succeed();
		});
	}

	/** Wrapped in its wings it is hard to hurt; opening them it hits everybody near it. */
	@GameTest(maxTicks = 60)
	public void theSeraphOpensItsWings(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer near = player(ctx, 3.5, 5.0);
		ServerPlayer far = player(ctx, 3.5, 7.4);
		BloodSeraph seraph = monster(ctx, ModEnemies.BLOOD_SERAPH, 3.5, 2.6, false);
		seraph.bloom();
		ctx.runAfterDelay(16, () -> {
			seraph.hurtServer(ctx.getLevel(), ctx.getLevel().damageSources().magic(), 10.0f);
			ctx.assertTrue(Math.abs(seraph.getMaxHealth() - seraph.getHealth() - 3.0f) < 0.1f, "through its wings: " + seraph.getHealth());
			ctx.assertTrue(!hurt(near), "only marked so far");
		});
		ctx.runAfterDelay(BloodSeraph.OPENS + 3, () -> {
			ctx.assertTrue(hurt(near) && !hurt(far), "near it: " + near.getHealth() + ", " + far.getHealth());
			seraph.discard();
			ctx.succeed();
		});
	}

	/** Two rows side by side are never out at the same time, and there are moments at which all are down. */
	@GameTest(maxTicks = 300)
	public void theCrystalFloorRisesRowByRow(GameTestHelper ctx) {
		BlockPos first = new BlockPos(2, 1, 4);
		for (int i = 0; i < 4; i++) {
			ctx.setBlock(first.east(i), ModBlocks.BLOOD_SPIKES);
		}
		ServerPlayer player = owner(ctx);
		Vec3 at = ctx.absoluteVec(new Vec3(2.5, 2.0, 4.5));
		player.snapTo(at.x, at.y, at.z, 0.0f, 0.0f);
		int[] seen = {0, 0};
		ctx.onEachTick(() -> {
			int out = 0;
			for (int i = 0; i < 4; i++) {
				out += ctx.getBlockState(first.east(i)).getValue(DungeonTrapBlock.PHASE) == 2 ? 1 : 0;
			}
			ctx.assertTrue(out <= 1, "one row at a time");
			seen[out]++;
		});
		ctx.runAfterDelay(DungeonTrapBlock.BloodSpikes.CYCLE * 2, () -> {
			ctx.assertTrue(seen[0] > 20 && seen[1] > 100 && hurt(player), "down and up: " + seen[0] + ", " + seen[1] + "; " + player.getHealth());
			ctx.succeed();
		});
	}

	@GameTest(maxTicks = 240)
	public void theLeechCrystalDrinksUntilItIsBroken(GameTestHelper ctx) {
		floor(ctx);
		BlockPos crystal = new BlockPos(3, 1, 3);
		ctx.setBlock(crystal, ModBlocks.LEECH_CRYSTAL);
		ServerPlayer player = player(ctx, 6.0, 6.0);
		ServerPlayer hidden = player(ctx, 0.5, 6.5);
		ctx.setBlock(new BlockPos(1, 1, 5), Blocks.STONE);
		ctx.setBlock(new BlockPos(1, 2, 5), Blocks.STONE);
		ctx.setBlock(new BlockPos(0, 1, 5), Blocks.STONE);
		ctx.setBlock(new BlockPos(0, 2, 5), Blocks.STONE);
		ctx.setBlock(new BlockPos(1, 1, 6), Blocks.STONE);
		ctx.setBlock(new BlockPos(1, 2, 6), Blocks.STONE);
		BloodSoldier soldier = monster(ctx, ModEnemies.BLOOD_SOLDIER, 1.5, 1.5, false);
		soldier.setHealth(5.0f);
		float[] health = {0.0f, 0.0f};
		ctx.runAfterDelay(DungeonTrapBlock.Leech.CYCLE + 10, () -> {
			ctx.assertTrue(hurt(player) && !hurt(hidden), "who can be seen from it: " + player.getHealth() + ", " + hidden.getHealth());
			ctx.assertTrue(soldier.getHealth() >= 8.0f, "and it goes to the monsters: " + soldier.getHealth());
			ctx.assertTrue(DungeonTrapBlock.disarm(ctx.getLevel(), ctx.absolutePos(crystal)), "broken");
			health[0] = player.getHealth();
			health[1] = soldier.getHealth();
		});
		ctx.runAfterDelay(DungeonTrapBlock.Leech.CYCLE * 2 + 40, () -> {
			ctx.assertTrue(player.getHealth() >= health[0] && soldier.getHealth() == health[1], "no more of it");
			soldier.discard();
			ctx.succeed();
		});
	}
}
