package com.delversrealm.test;

import static com.delversrealm.test.EquipmentTests.floor;

import com.delversrealm.companion.CompanionEntity;
import com.delversrealm.companion.CompanionJob;
import com.delversrealm.item.HammerThrow;
import com.delversrealm.item.ModItems;
import com.delversrealm.item.ScytheReap;
import com.delversrealm.item.SunBreak;
import com.delversrealm.item.Technique;
import com.delversrealm.item.Techniques;
import com.delversrealm.item.ThunderStorm;
import com.delversrealm.item.UmbralStorm;
import com.delversrealm.item.WeaponSwings;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;

/** The techniques of the first three weapons. */
public class TechniqueTests {
	private static final int SECOND = WeaponSwings.SECOND;
	private static final int THIRD = WeaponSwings.THIRD;

	/** A player with that weapon in a walled room, who looks along +z from near one end of it, and whose waits pass. */
	private static ServerPlayer fighter(GameTestHelper ctx, Item weapon) {
		floor(ctx);
		for (int i = 0; i < 8; i++) {
			for (int y = 1; y < 6; y++) {
				for (int[] p : new int[][] {{0, i}, {7, i}, {i, 0}, {i, 7}}) {
					ctx.setBlock(p[0], y, p[1], Blocks.STONE);
				}
			}
		}
		ServerPlayer player = PerkTests.owner(ctx);
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(weapon));
		BlockPos abs = ctx.absolutePos(new BlockPos(2, 1, 1));
		player.snapTo(abs.getX() + 0.5, abs.getY(), abs.getZ() + 0.5, 0.0f, 0.0f);
		for (int i = 0; i < 25; i++) {
			player.doTick();
		}
		ctx.onEachTick(player::doTick);
		return player;
	}

	private static Mob husk(GameTestHelper ctx, int x, int z) {
		Mob husk = PerkTests.husk(ctx, x, z, 500);
		husk.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1.0);
		husk.getAttribute(Attributes.ARMOR).setBaseValue(0.0);
		return husk;
	}

	private static float lost(Mob mob) {
		return mob.getMaxHealth() - mob.getHealth();
	}

	private static void about(GameTestHelper ctx, float value, float expected, String what) {
		ctx.assertTrue(Math.abs(value - expected) < 0.1f + expected * 0.02f, what + ": " + value + " instead of " + expected);
	}

	@GameTest
	public void onlyTheFirstThreeHaveTechniques(GameTestHelper ctx) {
		ServerPlayer player = fighter(ctx, ModItems.VERDANT_WHIP);
		ctx.assertTrue(!Techniques.press(player, SECOND) && !Techniques.press(player, THIRD), "the whip has strokes there");
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND_SWORD));
		ctx.assertTrue(!Techniques.press(player, SECOND), "nor does a plain sword");
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.THUNDER_SWORD));
		ctx.assertTrue(!Techniques.press(player, 0) && !Techniques.press(player, 17), "whatever a client asks for");
		for (WeaponSwings.Style style : WeaponSwings.Style.values()) {
			for (int key : new int[] {SECOND, THIRD}) {
				ctx.assertTrue(Technique.of(style, key) == null || style.stroke(key) == null, "one thing for each key: " + style);
			}
		}
		ctx.succeed();
	}

	@GameTest(maxTicks = 300)
	public void theStormStrikesSixTimesWhileThePlayerIsAway(GameTestHelper ctx) {
		ServerPlayer player = fighter(ctx, ModItems.THUNDER_SWORD);
		Mob ahead = husk(ctx, 2, 4);
		Mob far = husk(ctx, 5, 1);
		CompanionEntity friend = PerkTests.companion(ctx, player, CompanionJob.PRIEST, 1, 3, 4);
		var stood = player.position();
		ctx.assertTrue(Techniques.press(player, SECOND), "starts");
		ctx.assertTrue(!Techniques.press(player, THIRD) && !WeaponSwings.swing(player, 0, ahead.getId()), "one thing at a time");
		ctx.runAfterDelay(ThunderStorm.GONE + 4, () -> {
			player.hurtServer(ctx.getLevel(), ctx.getLevel().damageSources().mobAttack(far), 6.0f);
			ctx.assertTrue(player.getHealth() == player.getMaxHealth(), "nobody there to be hurt");
		});
		ctx.runAfterDelay(ThunderStorm.FINISH - 2, () -> about(ctx, lost(ahead), 7 * 5 * ThunderStorm.CUT_FORCE, "five cuts"));
		ctx.runAfterDelay(ThunderStorm.STORM_TICKS + 2, () -> {
			ctx.assertTrue(lost(ahead) > 7 * (5 * ThunderStorm.CUT_FORCE + ThunderStorm.FINISH_FORCE) - 0.5f, "and the last blow: " + lost(ahead));
			ctx.assertTrue(lost(far) == 0 && friend.getHealth() == friend.getMaxHealth(), "nobody else, and no friends");
			ctx.assertTrue(player.position().distanceTo(stood) < 0.01, "the player has never left");
			ctx.assertTrue(!Techniques.press(player, SECOND), "not again right away");
			player.hurtServer(ctx.getLevel(), ctx.getLevel().damageSources().mobAttack(far), 6.0f);
			ctx.assertTrue(player.getHealth() < player.getMaxHealth(), "and can be hurt again");
		});
		ctx.runAfterDelay(Technique.STORM.cooldown + 3, () -> {
			ctx.assertTrue(Techniques.press(player, SECOND), "but after ten seconds");
			ctx.succeed();
		});
	}

	@GameTest(maxTicks = 420)
	public void theSurgeBlinksThroughFoesAndNotThroughWalls(GameTestHelper ctx) {
		ServerPlayer player = fighter(ctx, ModItems.THUNDER_SWORD);
		Mob between = husk(ctx, 2, 3);
		ctx.assertTrue(Techniques.press(player, THIRD), "starts");
		double z = player.getZ();
		double wall = ctx.absolutePos(new BlockPos(2, 1, 7)).getZ();
		ctx.runAfterDelay(ThunderStorm.SURGE_TICKS + 1, () -> {
			ctx.assertTrue(player.getZ() == z && lost(between) == 0 && Techniques.surging(player, 0.0f) > 0.9f, "surrounded by lightning, that is all");
			ctx.assertTrue(Techniques.press(player, THIRD), "blinks");
		});
		ctx.runAfterDelay(ThunderStorm.SURGE_TICKS + 6, () -> {
			ctx.assertTrue(player.getZ() - z > 4.5 && player.getZ() - z < 5.01 && player.getZ() < wall - 0.29, "five blocks on: " + (player.getZ() - z));
			about(ctx, lost(between), 7 * ThunderStorm.BLINK_FORCE, "cut in passing");
		});
		ctx.runAfterDelay(ThunderStorm.SURGE_TICKS + 9, () -> ctx.assertTrue(Techniques.press(player, THIRD), "again at once"));
		ctx.runAfterDelay(ThunderStorm.SURGE_TICKS + 16, () -> ctx.assertTrue(player.getZ() < wall - 0.29, "but not into the wall: " + (wall - player.getZ())));
		ctx.runAfterDelay(ThunderStorm.SURGE_LASTS + 12, () -> {
			ctx.assertTrue(Techniques.surging(player, 0.0f) == 0.0f && !Techniques.press(player, THIRD), "over after fifteen seconds, and it takes time to come again");
			ctx.succeed();
		});
	}

	@GameTest(maxTicks = 200)
	public void theCrackBurnsAheadUpToTheWall(GameTestHelper ctx) {
		ServerPlayer player = fighter(ctx, ModItems.SUN_GREATSWORD);
		Mob near = husk(ctx, 2, 4);
		Mob beside = husk(ctx, 6, 5);
		CompanionEntity friend = PerkTests.companion(ctx, player, CompanionJob.PRIEST, 1, 2, 5);
		ctx.assertTrue(Techniques.press(player, SECOND), "starts");
		ctx.runAfterDelay(SunBreak.FISSURE_BLOW - 2, () -> ctx.assertTrue(lost(near) == 0, "in the air"));
		ctx.runAfterDelay(SunBreak.FISSURE_BLOW + 8, () -> {
			ctx.assertTrue(lost(near) > 10 * (1.0f + SunBreak.ERUPT_FORCE) - 0.5f && lost(near) < 24, "the blow and the eruption: " + lost(near));
			ctx.assertTrue(near.isOnFire(), "burns");
		});
		float[] then = new float[1];
		ctx.runAfterDelay(40, () -> then[0] = lost(near));
		ctx.runAfterDelay(85, () -> {
			ctx.assertTrue(lost(near) > then[0] + 4, "goes on burning: " + (lost(near) - then[0]));
			ctx.assertTrue(lost(beside) == 0 && friend.getHealth() == friend.getMaxHealth(), "only those on it, and no friends");
		});
		ctx.runAfterDelay(SunBreak.FISSURE_BLOW + SunBreak.CRACK_LASTS + 10, () -> {
			near.clearFire();
			then[0] = lost(near);
		});
		ctx.runAfterDelay(SunBreak.FISSURE_BLOW + SunBreak.CRACK_LASTS + 40, () -> {
			ctx.assertTrue(lost(near) == then[0], "until it closes");
			ctx.succeed();
		});
	}

	@GameTest(maxTicks = 200)
	public void theBreakingSunIsStrongerTheLongerItIsHeld(GameTestHelper ctx) {
		ServerPlayer player = fighter(ctx, ModItems.SUN_GREATSWORD);
		Mob ahead = husk(ctx, 2, 5);
		ctx.assertTrue(Techniques.press(player, THIRD), "starts");
		ctx.runAfterDelay(SunBreak.FULL + 10, () -> {
			ctx.assertTrue(lost(ahead) == 0 && Techniques.isBusy(player) && !WeaponSwings.swing(player, 0, ahead.getId()), "for as long as the key is held");
			Techniques.letGo(player);
		});
		ctx.runAfterDelay(SunBreak.FULL + 10 + SunBreak.BREAK_BLOW + 6, () -> {
			ctx.assertTrue(lost(ahead) > 10 * SunBreak.FULL_FORCE - 0.5f && lost(ahead) < 10 * SunBreak.FULL_FORCE + 2.5f, "all of its force: " + lost(ahead));
			ctx.assertTrue(player.getMainHandItem().getDamageValue() == 1 && !Techniques.press(player, THIRD), "then it has to wait");
			ctx.succeed();
		});
	}

	@GameTest(maxTicks = 100)
	public void aShortPressSendsASmallerCut(GameTestHelper ctx) {
		ServerPlayer player = fighter(ctx, ModItems.SUN_GREATSWORD);
		Mob ahead = husk(ctx, 2, 5);
		Techniques.press(player, THIRD);
		ctx.runAfterDelay(2, () -> Techniques.letGo(player));
		ctx.runAfterDelay(SunBreak.RAISE + SunBreak.BREAK_BLOW + 8, () -> {
			ctx.assertTrue(lost(ahead) > 9.5f && lost(ahead) < 13, "after the sword has been raised all the same: " + lost(ahead));
			ctx.succeed();
		});
	}

	@GameTest(maxTicks = 300)
	public void theScytheIsWhirledThenThrownAndReturns(GameTestHelper ctx) {
		ServerPlayer player = fighter(ctx, ModItems.UMBRAL_SCYTHE);
		Mob behind = husk(ctx, 4, 1);
		Mob far = husk(ctx, 2, 6);
		CompanionEntity friend = PerkTests.companion(ctx, player, CompanionJob.PRIEST, 1, 3, 2);
		ctx.assertTrue(Techniques.press(player, SECOND), "starts");
		int turns = UmbralStorm.WHIRL_START + 2 * UmbralStorm.TURN;
		ctx.runAfterDelay(turns - 2, () -> {
			about(ctx, lost(behind), 9 * 2 * UmbralStorm.WHIRL_FORCE, "two turns");
			ctx.assertTrue(lost(far) == 0, "out of reach");
			Techniques.letGo(player);
		});
		ctx.runAfterDelay(turns + 3, () -> {
			ctx.assertTrue(HammerThrow.isAway(player) && !ScytheReap.reap(player), "being thrown");
			ctx.assertTrue(!WeaponSwings.swing(player, 0, behind.getId()) && !Techniques.press(player, THIRD), "nothing else meanwhile");
		});
		ctx.runAfterDelay(turns + 70, () -> {
			ctx.assertTrue(lost(far) > 7, "struck in flight: " + lost(far));
			ctx.assertTrue(friend.getHealth() == friend.getMaxHealth(), "but no friends");
			ctx.assertTrue(!HammerThrow.isAway(player) && WeaponSwings.swing(player, 0, behind.getId()), "in the hand again");
			ctx.assertTrue(!Techniques.press(player, SECOND), "but has to wait");
			ctx.succeed();
		});
	}

	@GameTest(maxTicks = 200)
	public void theWhirlEndsByItself(GameTestHelper ctx) {
		ServerPlayer player = fighter(ctx, ModItems.UMBRAL_SCYTHE);
		Techniques.press(player, SECOND);
		int all = UmbralStorm.WHIRL_START + UmbralStorm.TURNS * UmbralStorm.TURN;
		ctx.runAfterDelay(all - 3, () -> ctx.assertTrue(!HammerThrow.isAway(player), "still going round"));
		ctx.runAfterDelay(all + 3, () -> {
			ctx.assertTrue(HammerThrow.isAway(player), "thrown after five turns");
			ctx.succeed();
		});
	}

	@GameTest(maxTicks = 200)
	public void onlyTheFullReapBreaksIntoFive(GameTestHelper ctx) {
		ServerPlayer player = fighter(ctx, ModItems.UMBRAL_SCYTHE);
		Mob atWall = husk(ctx, 2, 6); // where the great cut ends
		Techniques.press(player, THIRD);
		ctx.runAfterDelay(UmbralStorm.FULL + 4, () -> Techniques.letGo(player));
		ctx.runAfterDelay(UmbralStorm.FULL + 25, () -> {
			about(ctx, lost(atWall), 9 * (UmbralStorm.FULL_FORCE + UmbralStorm.SHARD_FORCE), "the great cut and one of the five");
			ctx.succeed();
		});
	}

	@GameTest(maxTicks = 100)
	public void aWeakReapStaysInOnePiece(GameTestHelper ctx) {
		ServerPlayer player = fighter(ctx, ModItems.UMBRAL_SCYTHE);
		Mob atWall = husk(ctx, 2, 6);
		Techniques.press(player, THIRD);
		ctx.runAfterDelay(3, () -> Techniques.letGo(player));
		ctx.runAfterDelay(UmbralStorm.RAISE + 25, () -> {
			about(ctx, lost(atWall), 9 * UmbralStorm.FORCE, "once");
			ctx.succeed();
		});
	}

	@GameTest(maxTicks = 100)
	public void puttingTheWeaponAwayCallsTheTechniqueOff(GameTestHelper ctx) {
		ServerPlayer player = fighter(ctx, ModItems.SUN_GREATSWORD);
		Mob ahead = husk(ctx, 2, 4);
		Techniques.press(player, SECOND);
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.THUNDER_SWORD));
		ctx.runAfterDelay(3, () -> ctx.assertTrue(!Techniques.isBusy(player) && WeaponSwings.swing(player, 0, ahead.getId()), "the next one can be used at once"));
		ctx.runAfterDelay(SunBreak.FISSURE_BLOW + 8, () -> {
			about(ctx, lost(ahead), 7, "one slash of the other sword");
			ctx.succeed();
		});
	}
}
