package com.delversrealm.test;

import static com.delversrealm.test.EquipmentTests.floor;
import static com.delversrealm.test.PerkTests.companion;
import static com.delversrealm.test.PerkTests.owner;

import com.delversrealm.companion.CompanionEntity;
import com.delversrealm.companion.CompanionJob;
import com.delversrealm.dungeon.DungeonFight;
import com.delversrealm.dungeon.DungeonTheme;
import com.delversrealm.dungeon.EnemyRole;
import com.delversrealm.enemy.ModEnemies;
import com.delversrealm.enemy.RuinKnightLord;
import com.delversrealm.enemy.RuinMonster;
import com.delversrealm.enemy.RuinMonster.Action;
import com.delversrealm.enemy.RuinSeraph;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.phys.Vec3;

/** The monsters of the mossy ruins: their blows come after a wind-up and can be stepped out of. */
public class MonsterTests {
	/** A monster looking towards +z. Without AI it only does what the test tells it to. */
	private static <T extends RuinMonster> T monster(GameTestHelper ctx, EntityType<T> type, double x, double z, boolean ai) {
		T mob = type.create(ctx.getLevel(), EntitySpawnReason.MOB_SUMMONED);
		Vec3 at = ctx.absoluteVec(new Vec3(x, 1.0, z));
		mob.snapTo(at.x, at.y, at.z, 0.0f, 0.0f);
		mob.setYBodyRot(0.0f);
		mob.setNoAi(!ai);
		mob.setPersistenceRequired();
		ctx.getLevel().addFreshEntity(mob);
		return mob;
	}

	private static ServerPlayer player(GameTestHelper ctx, double x, double z) {
		ServerPlayer player = owner(ctx);
		place(ctx, player, x, z);
		return player;
	}

	private static void place(GameTestHelper ctx, ServerPlayer player, double x, double z) {
		Vec3 at = ctx.absoluteVec(new Vec3(x, 1.0, z));
		player.snapTo(at.x, at.y, at.z, 0.0f, 0.0f);
		player.setOnGround(true);
	}

	private static boolean hurt(ServerPlayer player) {
		return player.getHealth() < player.getMaxHealth();
	}

	@GameTest
	public void theRuinsAreFilledByTheirOwnMonsters(GameTestHelper ctx) {
		EntityType<?>[] expected = {ModEnemies.RUIN_SOLDIER, ModEnemies.RUIN_ARCHER, ModEnemies.RUIN_GOLEM, ModEnemies.RUIN_ACOLYTE,
				ModEnemies.RUIN_SERAPH, ModEnemies.RUIN_KNIGHT_LORD};
		EnemyRole[] roles = {EnemyRole.FRONT, EnemyRole.RANGED, EnemyRole.HEAVY, EnemyRole.SUPPORT, EnemyRole.GUARDIAN, EnemyRole.BOSS};
		for (int i = 0; i < roles.length; i++) {
			for (int n = 0; n < 8; n++) {
				EntityType<?> picked = roles[i].pick(DungeonTheme.RUINS, ctx.getLevel().getRandom());
				ctx.assertTrue(picked == expected[i], roles[i] + " is " + picked);
			}
		}
		ctx.succeed();
	}

	@GameTest
	public void theSoldierCutsOnlyAfterRaisingTheSword(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer player = player(ctx, 3.5, 3.7);
		var soldier = monster(ctx, ModEnemies.RUIN_SOLDIER, 3.5, 2.5, false);
		soldier.startAction(Action.ATTACK, 14, 7);
		ctx.runAfterDelay(4, () -> ctx.assertTrue(!hurt(player) && soldier.busy(), "still winding up"));
		ctx.runAfterDelay(10, () -> {
			ctx.assertTrue(hurt(player), "the blow fell");
			soldier.discard();
			ctx.succeed();
		});
	}

	@GameTest
	public void steppingBehindTheSoldierAvoidsTheCut(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer player = player(ctx, 3.5, 3.7);
		var soldier = monster(ctx, ModEnemies.RUIN_SOLDIER, 3.5, 2.5, false);
		soldier.setTarget(player);
		soldier.startAction(Action.ATTACK, 14, 7);
		// it no longer turns shortly before the blow
		ctx.runAfterDelay(5, () -> place(ctx, player, 3.5, 1.3));
		ctx.runAfterDelay(12, () -> {
			ctx.assertTrue(!hurt(player), "missed: " + player.getHealth());
			soldier.discard();
			ctx.succeed();
		});
	}

	@GameTest(maxTicks = 200)
	public void theSoldierAttacksByItself(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer player = player(ctx, 3.5, 6.5);
		var soldier = monster(ctx, ModEnemies.RUIN_SOLDIER, 3.5, 1.5, true);
		soldier.setTarget(player);
		ctx.succeedWhen(() -> {
			ctx.assertTrue(hurt(player) && soldier.shownAction() == Action.ATTACK, "cut: " + player.getHealth());
			soldier.discard();
		});
	}

	@GameTest(maxTicks = 300)
	public void theArcherShootsFromAfar(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer player = player(ctx, 3.5, 7.5);
		var archer = monster(ctx, ModEnemies.RUIN_ARCHER, 3.5, 0.5, true);
		archer.setTarget(player);
		ctx.succeedWhen(() -> {
			ctx.assertTrue(archer.shownAction() == Action.SHOOT, "draws the bow");
			ctx.assertTrue(hurt(player) || !ctx.getLevel().getEntitiesOfClass(AbstractArrow.class, archer.getBoundingBox().inflate(12.0),
					a -> a.getOwner() == archer).isEmpty(), "an arrow flies");
			archer.discard();
		});
	}

	@GameTest
	public void theGolemsSlamThrowsBack(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer player = player(ctx, 3.5, 4.0);
		var golem = monster(ctx, ModEnemies.RUIN_GOLEM, 3.5, 2.0, false);
		golem.startAction(Action.ATTACK, 19, 11);
		ctx.runAfterDelay(8, () -> ctx.assertTrue(!hurt(player), "the arms are still up"));
		ctx.runAfterDelay(13, () -> {
			ctx.assertTrue(hurt(player), "slammed");
			ctx.assertTrue(player.getDeltaMovement().z > 0.1, "pushed away: " + player.getDeltaMovement());
			golem.discard();
			ctx.succeed();
		});
	}

	@GameTest
	public void theAcolyteRaisesTheStaffWhenItHeals(GameTestHelper ctx) {
		floor(ctx);
		var acolyte = monster(ctx, ModEnemies.RUIN_ACOLYTE, 3.5, 3.5, false);
		acolyte.swing(InteractionHand.MAIN_HAND); // what the dungeon does when it heals
		ctx.assertTrue(acolyte.shownAction() == Action.HEAL, "heal: " + acolyte.shownAction());
		acolyte.discard();
		ctx.succeed();
	}

	@GameTest(maxTicks = 60)
	public void theJudgmentFallsOnlyWhereItWasMarked(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer stays = player(ctx, 1.5, 6.0);
		ServerPlayer runs = player(ctx, 2.0, 6.5);
		RuinSeraph seraph = monster(ctx, ModEnemies.RUIN_SERAPH, 3.5, 1.5, false);
		seraph.judge(stays.position());
		ctx.runAfterDelay(8, () -> place(ctx, runs, 7.0, 6.5));
		ctx.runAfterDelay(12, () -> ctx.assertTrue(!hurt(stays), "only marked so far"));
		ctx.runAfterDelay(20, () -> {
			ctx.assertTrue(hurt(stays), "judged");
			ctx.assertTrue(!hurt(runs), "got out of the circle: " + runs.getHealth());
			seraph.discard();
			ctx.succeed();
		});
	}

	@GameTest(maxTicks = 60)
	public void theKingsSlamMissesThoseInTheAir(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer standing = player(ctx, 2.0, 6.5);
		ServerPlayer jumping = player(ctx, 5.0, 6.5);
		RuinKnightLord king = monster(ctx, ModEnemies.RUIN_KNIGHT_LORD, 3.5, 2.5, false);
		king.slam();
		ctx.runAfterDelay(18, () -> {
			ctx.assertTrue(!hurt(standing), "not yet");
			jumping.setOnGround(false);
		});
		ctx.runAfterDelay(22, () -> {
			ctx.assertTrue(hurt(standing), "the floor cracks under whoever stands");
			ctx.assertTrue(!hurt(jumping), "jumped over it: " + jumping.getHealth());
			king.discard();
			ctx.succeed();
		});
	}

	@GameTest(maxTicks = 200)
	public void theKingCallsSoldiersOfTheSameFight(GameTestHelper ctx) {
		floor(ctx);
		RuinKnightLord king = monster(ctx, ModEnemies.RUIN_KNIGHT_LORD, 3.5, 3.5, false);
		king.addTag(DungeonFight.TAG);
		king.call();
		var around = king.getBoundingBox().inflate(6.0);
		ctx.runAfterDelay(40, () -> ctx.assertTrue(ctx.getLevel().getEntitiesOfClass(RuinMonster.class, around, m -> m != king).isEmpty(),
				"not before the call is done"));
		ctx.runAfterDelay(50, () -> {
			var called = ctx.getLevel().getEntitiesOfClass(RuinMonster.class, around, m -> m != king);
			ctx.assertTrue(called.size() == 2 && called.stream().allMatch(m -> m.getType() == ModEnemies.RUIN_SOLDIER
					&& m.entityTags().contains(DungeonFight.TAG) && EnemyRole.FRONT.isRoleOf(m)), "two soldiers of the fight: " + called);
			called.forEach(RuinMonster::discard);
			king.discard();
			ctx.succeed();
		});
	}

	@GameTest
	public void companionsAreFoesToo(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer player = player(ctx, 0.5, 0.5);
		CompanionEntity warrior = companion(ctx, player, CompanionJob.WARRIOR, 1, 3, 4);
		var soldier = monster(ctx, ModEnemies.RUIN_SOLDIER, 3.5, 3.0, false);
		var friend = monster(ctx, ModEnemies.RUIN_SOLDIER, 4.0, 4.3, false);
		soldier.startAction(Action.ATTACK, 14, 7);
		ctx.runAfterDelay(10, () -> {
			ctx.assertTrue(warrior.getHealth() < warrior.getMaxHealth(), "the companion is hit");
			ctx.assertTrue(friend.getHealth() == friend.getMaxHealth(), "its own side is not");
			soldier.discard();
			friend.discard();
			ctx.succeed();
		});
	}
}
