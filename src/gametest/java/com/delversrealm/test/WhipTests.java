package com.delversrealm.test;

import static com.delversrealm.test.EquipmentTests.floor;

import com.delversrealm.companion.CompanionEntity;
import com.delversrealm.companion.CompanionJob;
import com.delversrealm.item.ModItems;
import com.delversrealm.item.WeaponSwings;
import com.delversrealm.item.WhipPull;
import com.delversrealm.item.WhipThorns;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;

/** The whip of the verdant king: the lash, the vine and the thorns. */
public class WhipTests {
	/** A player with the whip who looks along +z from near one end of a walled floor. */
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
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.VERDANT_WHIP));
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
	public void theTipOfTheWhipStrikesHardest(GameTestHelper ctx) {
		ServerPlayer player = fighter(ctx);
		Mob near = PerkTests.husk(ctx, 2, 3, 100);
		Mob far = PerkTests.husk(ctx, 3, 6, 100);
		Mob aside = PerkTests.husk(ctx, 5, 3, 100);
		ctx.assertTrue(WeaponSwings.swing(player, 0, far.getId()), "lashes");
		ctx.runAfterDelay(WeaponSwings.Style.WHIP.blow - 2, () -> ctx.assertTrue(lost(far) == 0, "on its way"));
		ctx.runAfterDelay(WeaponSwings.Style.WHIP.blow + 2, () -> {
			ctx.assertTrue(lost(far) > 9 && lost(far) < 10.5, "attack 7, and 1.4 times that at the tip: " + lost(far));
			ctx.assertTrue(lost(near) > 4.5 && lost(near) < 5.5, "seven tenths for those it passes: " + lost(near));
			ctx.assertTrue(lost(aside) == 0, "nobody aside: " + lost(aside));
			ctx.succeed();
		});
	}

	@GameTest(maxTicks = 120)
	public void theWhipSweepsAndEndsInAFlurry(GameTestHelper ctx) {
		ServerPlayer player = fighter(ctx);
		Mob ahead = PerkTests.husk(ctx, 2, 3, 100);
		Mob aside = PerkTests.husk(ctx, 5, 3, 100);
		WeaponSwings.Stroke sweep = WeaponSwings.Style.WHIP.stroke(WeaponSwings.SECOND);
		WeaponSwings.Stroke flurry = WeaponSwings.Style.WHIP.stroke(WeaponSwings.THIRD);
		ctx.assertTrue(WeaponSwings.swing(player, WeaponSwings.SECOND, ahead.getId()), "sweeps");
		float[] swept = new float[1];
		ctx.runAfterDelay(sweep.length(), () -> {
			swept[0] = lost(ahead);
			ctx.assertTrue(swept[0] > 6.5 && swept[0] < 7.5 && lost(aside) > 4.5 && lost(aside) < 5.5, "all across: " + swept[0] + ", " + lost(aside));
			ctx.assertTrue(WeaponSwings.swing(player, WeaponSwings.THIRD, ahead.getId()), "goes on");
		});
		ctx.runAfterDelay(sweep.length() + flurry.blows()[1].at() + 2, () -> {
			float two = lost(ahead) - swept[0];
			ctx.assertTrue(two > 6.5 && two < 7.5, "two light blows are worth a full one: " + two);
			ctx.assertTrue(!WeaponSwings.swing(player, 0, ahead.getId()), "still at it");
		});
		ctx.runAfterDelay(sweep.length() + flurry.length() + 1, () -> {
			float all = lost(ahead) - swept[0];
			ctx.assertTrue(all > 20 && all < 22, "four light blows and a full one: " + all);
			ctx.succeed();
		});
	}

	@GameTest(maxTicks = 160)
	public void theFlurryTakesTimeToComeAgain(GameTestHelper ctx) {
		ServerPlayer player = fighter(ctx);
		Mob husk = PerkTests.husk(ctx, 2, 3, 200);
		ctx.assertTrue(WeaponSwings.swing(player, WeaponSwings.THIRD, husk.getId()), "at first at once");
		for (int i = 1; i <= WeaponSwings.FLURRY_COOLDOWN + 2; i++) {
			ctx.runAfterDelay(i, player::doTick); // its waits pass
		}
		int after = WeaponSwings.Style.WHIP.stroke(WeaponSwings.THIRD).length() + 5;
		ctx.runAfterDelay(after, () -> {
			ctx.assertTrue(!WeaponSwings.swing(player, WeaponSwings.THIRD, husk.getId()) && WeaponSwings.waiting(player, 0.0f) > 0.3f, "not a second one right away");
			ctx.assertTrue(WeaponSwings.swing(player, WeaponSwings.SECOND, husk.getId()), "but a sweep");
		});
		ctx.runAfterDelay(WeaponSwings.FLURRY_COOLDOWN + 4, () -> {
			ctx.assertTrue(WeaponSwings.swing(player, WeaponSwings.THIRD, husk.getId()), "after five seconds again: " + WeaponSwings.waiting(player, 0.0f));
			player.discard();
			ctx.succeed();
		});
	}

	@GameTest
	public void everyKeyHasItsOwnStroke(GameTestHelper ctx) {
		var whip = WeaponSwings.Style.WHIP;
		var hammer = WeaponSwings.Style.HAMMER;
		for (int step = 0; step < 5; step++) {
			ctx.assertTrue(whip.stroke(step) == whip.stroke(0) && hammer.stroke(step) == hammer.stroke(0), "the left click always does the same");
		}
		ctx.assertTrue(whip.stroke(WeaponSwings.SECOND) != whip.stroke(0) && whip.stroke(WeaponSwings.THIRD).blows().length == 5, "sweep and flurry");
		ctx.assertTrue(hammer.stroke(WeaponSwings.SECOND) != hammer.stroke(0) && hammer.stroke(WeaponSwings.THIRD) == null, "the hammer has two");
		var sun = WeaponSwings.Style.SUN;
		ctx.assertTrue(sun.stroke(0) != sun.stroke(1) && sun.stroke(0) == sun.stroke(2) && sun.stroke(WeaponSwings.SECOND) == null, "those of the greatsword still take turns");
		ctx.assertTrue(whip.stroke(Integer.MIN_VALUE) == null && whip.stroke(Integer.MAX_VALUE) != null, "whatever a client asks for");
		ServerPlayer player = fighter(ctx);
		player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(com.delversrealm.item.ModItems.SUN_GREATSWORD));
		ctx.assertTrue(!WeaponSwings.swing(player, WeaponSwings.SECOND, -1), "nothing for a weapon without one");
		player.discard();
		ctx.succeed();
	}

	@GameTest(maxTicks = 80)
	public void theVineEndsAFlurry(GameTestHelper ctx) {
		ServerPlayer player = fighter(ctx);
		Mob husk = PerkTests.husk(ctx, 2, 3, 100);
		WeaponSwings.swing(player, WeaponSwings.THIRD, husk.getId());
		ctx.runAfterDelay(WeaponSwings.Style.WHIP.stroke(WeaponSwings.THIRD).blows()[0].at() + 1, () -> ctx.assertTrue(WhipThorns.start(player), "strikes the ground instead"));
		ctx.runAfterDelay(WeaponSwings.Style.WHIP.stroke(WeaponSwings.THIRD).blows()[0].at() + WhipThorns.BLOW - 1, () -> {
			ctx.assertTrue(lost(husk) > 3 && lost(husk) < 4, "only the first blow: " + lost(husk));
			ctx.succeed();
		});
	}

	@GameTest(maxTicks = 120)
	public void theVinePullsSmallOnesClose(GameTestHelper ctx) {
		ServerPlayer player = fighter(ctx);
		Mob husk = PerkTests.husk(ctx, 2, 6, 100);
		ctx.setBlock(2, 1, 4, Blocks.STONE_SLAB); // no obstacle
		double before = husk.distanceTo(player);
		ctx.assertTrue(WhipPull.start(player, husk), "pulls");
		ctx.assertTrue(!WhipPull.start(player, husk) && !WhipThorns.start(player), "only one thing at a time");
		ctx.runAfterDelay(WhipPull.TUG - 1, () -> ctx.assertTrue(lost(husk) == 0 && husk.distanceTo(player) == before, "only wound round so far"));
		ctx.runAfterDelay(WhipPull.LENGTH + 2, () -> {
			ctx.assertTrue(husk.distanceTo(player) < 2.4 && husk.distanceTo(player) > 1.0, "right in front: from " + before + " to " + husk.distanceTo(player));
			ctx.assertTrue(Math.abs(husk.getY() - player.getY()) < 0.6, "and on the ground: " + (husk.getY() - player.getY()));
			ctx.assertTrue(lost(husk) > 3.5 && lost(husk) < 5, "hurts a little: " + lost(husk));
			ctx.assertTrue(!WhipPull.start(player, husk), "has to wait for the next");
			ctx.assertTrue(WeaponSwings.swing(player, 0, husk.getId()), "but not with a lash");
			ctx.succeed();
		});
	}

	@GameTest(maxTicks = 60)
	public void heavyOnesStayWhereTheyAre(GameTestHelper ctx) {
		ServerPlayer player = fighter(ctx);
		Mob golem = ctx.spawn(EntityType.IRON_GOLEM, new BlockPos(3, 1, 5));
		golem.setNoAi(true);
		var at = golem.position();
		ctx.assertTrue(WhipPull.start(player, golem), "pulls");
		ctx.runAfterDelay(WhipPull.LENGTH + 2, () -> {
			ctx.assertTrue(lost(golem) > 3.5 && golem.position().distanceTo(at) < 0.01, "hurt but not moved: " + lost(golem));
			ctx.succeed();
		});
	}

	@GameTest(maxTicks = 60)
	public void puttingTheWhipAwayLetsGo(GameTestHelper ctx) {
		ServerPlayer player = fighter(ctx);
		Mob husk = PerkTests.husk(ctx, 2, 6, 100);
		WhipPull.start(player, husk);
		double before = husk.distanceTo(player);
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STICK));
		ctx.runAfterDelay(WhipPull.LENGTH + 2, () -> {
			ctx.assertTrue(lost(husk) == 0 && husk.distanceTo(player) == before, "nothing happens");
			ctx.succeed();
		});
	}

	@GameTest(maxTicks = 140)
	public void thornsHoldAllAhead(GameTestHelper ctx) {
		ServerPlayer player = fighter(ctx);
		Mob held = PerkTests.husk(ctx, 2, 3, 100);
		held.setNoAi(false);
		held.removeFreeWill();
		Mob outside = PerkTests.husk(ctx, 6, 2, 100);
		Mob far = PerkTests.husk(ctx, 3, 6, 100);
		CompanionEntity friend = PerkTests.companion(ctx, player, CompanionJob.PRIEST, 1, 3, 2);
		double z = held.getZ();
		ctx.assertTrue(WhipThorns.start(player), "strikes the ground");
		ctx.assertTrue(!WhipThorns.start(player) && !WhipPull.start(player, held), "only one thing at a time");
		ctx.runAfterDelay(WhipThorns.BLOW - 2, () -> ctx.assertTrue(lost(held) == 0, "not yet"));
		ctx.runAfterDelay(WhipThorns.BLOW + 2, () -> ctx.assertTrue(lost(held) > 4.5 && lost(held) < 6.5 && lost(far) > 4.5, "caught: " + lost(held) + ", " + lost(far)));
		ctx.onEachTick(() -> {
			if (ctx.getTick() > WhipThorns.BLOW + 2) {
				held.setDeltaMovement(0.0, held.getDeltaMovement().y, 0.25); // wants to get away
			}
		});
		ctx.runAfterDelay(WhipThorns.BLOW + WhipThorns.LASTS - 5, () -> {
			ctx.assertTrue(Math.abs(held.getZ() - z) < 0.3, "held: " + (held.getZ() - z));
			ctx.assertTrue(lost(held) > 9, "pricked again and again: " + lost(held));
			ctx.assertTrue(lost(outside) == 0 && friend.getHealth() == friend.getMaxHealth(), "nobody outside, and no friends");
			outside.setPos(player.getX() + 1.0, player.getY(), player.getZ() + 1.0);
		});
		ctx.runAfterDelay(WhipThorns.BLOW + WhipThorns.LASTS - 2, () -> ctx.assertTrue(lost(outside) > 0, "also who comes later"));
		ctx.runAfterDelay(WhipThorns.BLOW + WhipThorns.LASTS + 20, () -> {
			ctx.assertTrue(held.getZ() - z > 1.0, "free once they wither: " + (held.getZ() - z));
			ctx.assertTrue(WhipThorns.waiting(player, 0.0f) > 0.0f && !WhipThorns.start(player), "has to wait");
			ctx.succeed();
		});
	}
}
