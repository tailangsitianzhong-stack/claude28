package com.delversrealm.test;

import static com.delversrealm.test.EquipmentTests.floor;
import static com.delversrealm.test.MonsterTests.hurt;
import static com.delversrealm.test.MonsterTests.monster;
import static com.delversrealm.test.MonsterTests.place;
import static com.delversrealm.test.MonsterTests.player;

import com.delversrealm.enemy.GaolerKing;
import com.delversrealm.enemy.ModEnemies;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** The master of the abyssal gaol while he fits in a room. What he does from outside is played in client/GaolerClientTest. */
public class GaolerKingTests {
	private static GaolerKing king(GameTestHelper ctx, double x, double z) {
		return (GaolerKing) monster(ctx, ModEnemies.GAOLER_KING, x, z, false);
	}

	@GameTest(maxTicks = 60, environment = "delversrealm-test:apart")
	public void hisHammerComesDownInFront(GameTestHelper ctx) {
		floor(ctx);
		GaolerKing king = king(ctx, 3.5, 2.7);
		ServerPlayer before = player(ctx, 3.5, 5.4);
		ServerPlayer behind = player(ctx, 3.5, 0.5); // not so close that it touches him
		king.sweep();
		ctx.runAfterDelay(12, () -> ctx.assertTrue(!hurt(before), "raised first"));
		ctx.runAfterDelay(17, () -> {
			ctx.assertTrue(hurt(before) && !hurt(behind), "who stands before him: " + before.getHealth() + ", behind: " + behind.getHealth());
			king.discard();
			ctx.succeed();
		});
	}

	/** The chains drag whoever is in the marked lane, and nobody beside it. */
	@GameTest(maxTicks = 80, environment = "delversrealm-test:apart")
	public void hisChainsDragToHim(GameTestHelper ctx) {
		floor(ctx);
		GaolerKing king = king(ctx, 3.5, 0.8);
		ServerPlayer far = player(ctx, 3.5, 7.2);
		ServerPlayer beside = player(ctx, 6.6, 7.0);
		king.chain();
		ctx.runAfterDelay(22, () -> ctx.assertTrue(!hurt(far) && king.chains() == null, "only the lane so far"));
		ctx.runAfterDelay(27, () -> {
			ctx.assertTrue(hurt(far) && king.chains() != null, "caught: " + far.getHealth());
			ctx.assertTrue(!hurt(beside), "not who stands beside the lane");
			Vec3 push = far.getDeltaMovement();
			ctx.assertTrue(push.z < -0.3, "dragged towards him: " + push);
		});
		ctx.runAfterDelay(42, () -> {
			ctx.assertTrue(king.chains() == null && !king.busy(), "back on his back");
			king.discard();
			ctx.succeed();
		});
	}

	/** Where there are no walls to break he does not grow, and he can be beaten as he is. */
	@GameTest(maxTicks = 60, environment = "delversrealm-test:apart")
	public void awayFromTheGaolHeStaysSmall(GameTestHelper ctx) {
		floor(ctx);
		GaolerKing king = king(ctx, 3.5, 3.5);
		king.setHealth(king.getMaxHealth() * 0.3f);
		king.onDungeonPhase(2);
		ctx.runAfterDelay(5, () -> {
			ctx.assertTrue(!king.isGrown() && !king.isChanging() && king.getHealth() < king.getMaxHealth() * 0.31f, "small: " + king.getHealth());
			king.setHealth(0.0f);
			ctx.assertTrue(!king.isAlive(), "and mortal");
			king.discard();
			ctx.succeed();
		});
	}

	/** The parts of him are never saved, summoned or left without him. */
	@GameTest(maxTicks = 40, environment = "delversrealm-test:apart")
	public void aHandWithoutAKingIsGone(GameTestHelper ctx) {
		floor(ctx);
		var hand = monster(ctx, ModEnemies.GAOLER_HAND_LEFT, 3.5, 3.5, true);
		var eye = monster(ctx, ModEnemies.GAOL_EYE, 3.5, 5.5, true);
		place(ctx, player(ctx, 1.0, 1.0), 1.0, 1.0);
		ctx.assertTrue(!ModEnemies.GAOL_EYE.canSummon() && !hand.shouldBeSaved(), "neither summoned nor saved");
		ctx.runAfterDelay(5, () -> {
			ctx.assertTrue(hand.isRemoved() && eye.isRemoved(), "gone");
			ctx.succeed();
		});
	}
}
