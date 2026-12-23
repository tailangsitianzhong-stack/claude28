package com.delversrealm.test;

import static com.delversrealm.test.EquipmentTests.floor;

import com.delversrealm.companion.CompanionEntity;
import com.delversrealm.companion.CompanionJob;
import com.delversrealm.item.ModItems;
import com.delversrealm.item.TridentRush;
import com.delversrealm.item.TridentThrow;
import com.delversrealm.item.WeaponSwings;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Poseidon's trident: the thrust, the throw and the rush. */
public class TridentTests {
	/** A player with the trident who looks along +z from near one end of a walled floor. */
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
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.POSEIDON_TRIDENT));
		BlockPos abs = ctx.absolutePos(new BlockPos(2, 1, 1));
		player.snapTo(abs.getX() + 0.5, abs.getY(), abs.getZ() + 0.5, 0.0f, 0.0f);
		for (int i = 0; i < 25; i++) {
			player.doTick();
		}
		return player;
	}

	private static float lost(Mob mob) {
		return mob.getMaxHealth() - mob.getHealth();
	}

	@GameTest
	public void theThrustGoesThroughAllInLine(GameTestHelper ctx) {
		ServerPlayer player = fighter(ctx);
		Mob first = PerkTests.husk(ctx, 2, 3, 100);
		Mob second = PerkTests.husk(ctx, 2, 5, 100);
		Mob aside = PerkTests.husk(ctx, 5, 3, 100);
		Mob far = PerkTests.husk(ctx, 2, 6, 100);
		ctx.assertTrue(WeaponSwings.swing(player, 0, first.getId()), "thrusts");
		ctx.runAfterDelay(WeaponSwings.Style.TRIDENT.blow + 2, () -> {
			ctx.assertTrue(lost(first) > 7 && lost(first) < 9, "attack 8: " + lost(first));
			ctx.assertTrue(lost(second) > 4 && lost(second) < 6, "six tenths of it behind: " + lost(second));
			ctx.assertTrue(lost(aside) == 0 && lost(far) == 0, "nobody aside or too far: " + lost(aside) + " " + lost(far));
			ctx.succeed();
		});
	}

	@GameTest(maxTicks = 120)
	public void theThrownTridentBurstsAtTheFirstAndReturns(GameTestHelper ctx) {
		ServerPlayer player = fighter(ctx);
		Mob first = PerkTests.husk(ctx, 2, 5, 100);
		Mob beside = PerkTests.husk(ctx, 4, 5, 100);
		Mob outside = PerkTests.husk(ctx, 6, 1, 100);
		CompanionEntity friend = PerkTests.companion(ctx, player, CompanionJob.PRIEST, 1, 2, 3);
		ctx.assertTrue(TridentThrow.start(player), "throws");
		ctx.assertTrue(!TridentThrow.start(player) && !TridentRush.start(player), "only one thing at a time");
		ctx.runAfterDelay(TridentThrow.RELEASE - 2, () -> ctx.assertTrue(lost(first) == 0, "still in the hand"));
		ctx.runAfterDelay(TridentThrow.RELEASE + 6, () -> {
			ctx.assertTrue(lost(first) > 10 && lost(first) < 12, "harder than a thrust: " + lost(first));
			ctx.assertTrue(lost(beside) > 6 && lost(beside) < 7.5, "the burst takes those beside: " + lost(beside));
			ctx.assertTrue(lost(outside) == 0 && friend.getHealth() == friend.getMaxHealth(), "none further off, and past friends");
			ctx.assertTrue(player.getMainHandItem().is(ModItems.POSEIDON_TRIDENT) && player.getMainHandItem().getDamageValue() == 1, "never leaves the inventory");
			ctx.assertTrue(TridentThrow.isAway(player) && !WeaponSwings.swing(player, 0, first.getId()), "nothing to thrust with meanwhile");
		});
		ctx.runAfterDelay(TridentThrow.THROW_TICKS + TridentThrow.CATCH_TICKS + 6, () -> {
			ctx.assertTrue(!TridentThrow.isAway(player), "back in the hand");
			ctx.assertTrue(WeaponSwings.swing(player, 0, first.getId()), "thrusts again");
			ctx.assertTrue(!TridentThrow.start(player), "but has to wait for the next throw");
			ctx.succeed();
		});
	}

	@GameTest(maxTicks = 120)
	public void theThrownTridentBurstsAtWallsToo(GameTestHelper ctx) {
		ServerPlayer player = fighter(ctx);
		Mob besideTheSpot = PerkTests.husk(ctx, 4, 6, 100);
		TridentThrow.start(player);
		ctx.runAfterDelay(TridentThrow.RELEASE + 7, () -> {
			ctx.assertTrue(lost(besideTheSpot) > 5, "the wall sets it off: " + lost(besideTheSpot));
			ctx.succeed();
		});
	}

	@GameTest(maxTicks = 120)
	public void puttingItAwayInTimeCallsTheThrowOff(GameTestHelper ctx) {
		ServerPlayer player = fighter(ctx);
		Mob husk = PerkTests.husk(ctx, 2, 5, 100);
		TridentThrow.start(player);
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STICK));
		ctx.runAfterDelay(TridentThrow.RELEASE + 8, () -> {
			ctx.assertTrue(lost(husk) == 0 && !TridentThrow.isAway(player), "no throw with something else in the hand");
			ctx.succeed();
		});
	}

	@GameTest(maxTicks = 120)
	public void theRushStrikesOnTheWayAndBurstsAtTheEnd(GameTestHelper ctx) {
		ServerPlayer player = fighter(ctx);
		Mob passed = PerkTests.husk(ctx, 2, 3, 100);
		Mob aside = PerkTests.husk(ctx, 5, 2, 100);
		Mob end = PerkTests.husk(ctx, 4, 6, 100);
		Vec3 home = player.position();
		ctx.assertTrue(TridentRush.start(player), "rushes");
		ctx.assertTrue(!TridentRush.start(player) && !TridentThrow.start(player), "only one thing at a time");
		// there is no client to do the moving
		for (int i = 0; i < 4; i++) {
			int step = i + 1;
			ctx.runAfterDelay(TridentRush.LEAP + 1 + i, () -> player.setPos(home.add(0.0, 0.0, step * 0.8)));
		}
		ctx.runAfterDelay(TridentRush.BLOW - 2, () -> {
			ctx.assertTrue(lost(passed) > 7 && lost(passed) < 9, "once each on the way: " + lost(passed));
			ctx.assertTrue(lost(end) == 0, "the burst is still to come");
		});
		ctx.runAfterDelay(TridentRush.END + 3, () -> {
			ctx.assertTrue(lost(end) > 9, "the burst at the end: " + lost(end));
			ctx.assertTrue(lost(aside) == 0, "nobody far beside the way: " + lost(aside));
			ctx.assertTrue(!TridentRush.isRushing(player) && TridentRush.waiting(player, 0.0f) > 0.5f && !TridentRush.start(player), "has to wait");
			ctx.assertTrue(TridentThrow.start(player), "the throw has a wait of its own");
			ctx.succeed();
		});
	}

	@GameTest
	public void waterDoesNotSlowItsHolder(GameTestHelper ctx) {
		ServerPlayer player = fighter(ctx);
		ctx.assertTrue(player.getAttributeValue(Attributes.WATER_MOVEMENT_EFFICIENCY) >= 1.0, "with the trident");
		player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
		player.doTick();
		ctx.assertTrue(player.getAttributeValue(Attributes.WATER_MOVEMENT_EFFICIENCY) == 0.0, "but not without");
		ctx.succeed();
	}
}
