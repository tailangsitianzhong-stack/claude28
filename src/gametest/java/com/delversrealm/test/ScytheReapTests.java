package com.delversrealm.test;

import static com.delversrealm.test.EquipmentTests.floor;

import com.delversrealm.companion.CompanionEntity;
import com.delversrealm.companion.CompanionJob;
import com.delversrealm.item.ModItems;
import com.delversrealm.item.RealmWeapons;
import com.delversrealm.item.ScytheReap;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;

/** The cut that a full blow of the umbral scythe sends flying. */
public class ScytheReapTests {
	/** How long after the start the cut has certainly passed the whole floor. */
	private static final int PASSED = ScytheReap.RELEASE + (int) ScytheReap.RANGE + 2;

	/** A player with the scythe, wound up for a full blow, who looks along +z from near one end of the floor. */
	private static ServerPlayer fighter(GameTestHelper ctx) {
		floor(ctx);
		for (int i = 0; i < 8; i++) { // keeps the monsters of neighbouring tests out of sight
			for (int y = 1; y < 6; y++) {
				for (int[] p : new int[][] {{0, i}, {7, i}, {i, 0}, {i, 7}}) {
					ctx.setBlock(p[0], y, p[1], Blocks.STONE);
				}
			}
		}
		ServerPlayer player = PerkTests.owner(ctx);
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.UMBRAL_SCYTHE));
		BlockPos abs = ctx.absolutePos(new BlockPos(2, 1, 1));
		player.snapTo(abs.getX() + 0.5, abs.getY(), abs.getZ() + 0.5, 0.0f, 0.0f);
		windUp(player);
		return player;
	}

	private static void windUp(ServerPlayer player) {
		for (int i = 0; i < 25; i++) {
			player.doTick();
		}
	}

	private static float lost(Mob mob) {
		return mob.getMaxHealth() - mob.getHealth();
	}

	@GameTest(maxTicks = 100)
	public void cutFliesThroughEnemiesAndSparesTheRest(GameTestHelper ctx) {
		ServerPlayer player = fighter(ctx);
		Mob first = PerkTests.husk(ctx, 2, 3, 100);
		Mob second = PerkTests.husk(ctx, 2, 6, 100);
		Mob aside = PerkTests.husk(ctx, 6, 4, 100);
		Mob cow = ctx.spawn(EntityType.COW, new BlockPos(2, 1, 4));
		cow.setNoAi(true);
		CompanionEntity friend = PerkTests.companion(ctx, player, CompanionJob.PRIEST, 1, 2, 5);
		ctx.assertTrue(ScytheReap.reap(player, 0, -1), "reaps");
		ctx.assertTrue(!ScytheReap.reap(player, 1, -1), "not again at once");
		ctx.runAfterDelay(2, () -> ctx.assertTrue(lost(first) == 0, "nothing before the blade sweeps past"));
		ctx.runAfterDelay(PASSED, () -> {
			ctx.assertTrue(lost(first) > 4 && lost(second) > 4 && lost(first) < 8, "both in the way, with a share of the blow: " + lost(first) + " " + lost(second));
			ctx.assertTrue(lost(aside) == 0, "not beside the way");
			ctx.assertTrue(cow.getHealth() == cow.getMaxHealth() && friend.getHealth() == friend.getMaxHealth(), "friends and cattle are spared");
			ctx.assertTrue(player.getMainHandItem().getDamageValue() == 1, "wears by one: " + player.getMainHandItem().getDamageValue());
			ctx.succeed();
		});
	}

	@GameTest(maxTicks = 100)
	public void wallsStopTheCut(GameTestHelper ctx) {
		ServerPlayer player = fighter(ctx);
		Mob before = PerkTests.husk(ctx, 2, 3, 100);
		Mob behind = PerkTests.husk(ctx, 2, 6, 100);
		for (int x = 1; x < 7; x++) {
			for (int y = 1; y < 6; y++) {
				ctx.setBlock(x, y, 5, Blocks.STONE);
			}
		}
		ScytheReap.reap(player, 0, -1);
		ctx.runAfterDelay(PASSED, () -> {
			ctx.assertTrue(lost(before) > 0 && lost(behind) == 0, "up to the wall: " + lost(before) + " " + lost(behind));
			ctx.succeed();
		});
	}

	@GameTest(maxTicks = 100)
	public void theOneStruckIsNotCutAgain(GameTestHelper ctx) {
		ServerPlayer player = fighter(ctx);
		Mob near = PerkTests.husk(ctx, 2, 3, 100);
		Mob far = PerkTests.husk(ctx, 2, 6, 100);
		ScytheReap.reap(player, 0, near.getId());
		player.attack(near); // the blow itself, as the client sends it right after
		float struck = lost(near);
		ctx.runAfterDelay(PASSED, () -> {
			ctx.assertTrue(struck > 7 && lost(near) == struck, "only the blow: " + struck + " then " + lost(near));
			ctx.assertTrue(lost(far) > 4, "the cut goes on: " + lost(far));
			ctx.succeed();
		});
	}

	@GameTest(maxTicks = 100)
	public void onlyWithFullStrength(GameTestHelper ctx) {
		ServerPlayer player = fighter(ctx);
		player.resetAttackStrengthTicker();
		ctx.assertTrue(!ScytheReap.reap(player, 0, -1), "not without winding up");
		windUp(player);
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.THUNDER_SWORD));
		ctx.assertTrue(!ScytheReap.reap(player, 0, -1), "not with another weapon");
		ctx.succeed();
	}

	@GameTest(maxTicks = 100)
	public void killsByTheCutHeal(GameTestHelper ctx) {
		ServerPlayer player = fighter(ctx);
		player.getFoodData().setFoodLevel(10); // no natural healing
		player.setHealth(10.0f);
		Mob weak = PerkTests.husk(ctx, 2, 5, 3);
		ScytheReap.reap(player, 0, -1);
		ctx.runAfterDelay(PASSED, () -> {
			ctx.assertTrue(!weak.isAlive() && player.getHealth() == 10.0f + RealmWeapons.REAP_HEALING, "healed: " + player.getHealth());
			ctx.succeed();
		});
	}
}
