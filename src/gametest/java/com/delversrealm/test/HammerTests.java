package com.delversrealm.test;

import static com.delversrealm.test.EquipmentTests.floor;

import com.delversrealm.companion.CompanionEntity;
import com.delversrealm.companion.CompanionJob;
import com.delversrealm.enemy.CrystalSpike;
import com.delversrealm.item.HammerThrow;
import com.delversrealm.item.HammerWave;
import com.delversrealm.item.ModItems;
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

/** The great prism hammer: its two blows, the wave and the throw. */
public class HammerTests {
	/** A player with the hammer who looks along +z from near one end of a walled floor. */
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
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.PRISM_HAMMER));
		BlockPos abs = ctx.absolutePos(new BlockPos(3, 1, 1));
		player.snapTo(abs.getX() + 0.5, abs.getY(), abs.getZ() + 0.5, 0.0f, 0.0f);
		for (int i = 0; i < 25; i++) {
			player.doTick();
		}
		return player;
	}

	private static float lost(Mob mob) {
		return mob.getMaxHealth() - mob.getHealth();
	}

	private static Mob firm(Mob mob) {
		mob.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1.0);
		return mob;
	}

	/** One that does nothing but can be pushed about. */
	private static Mob loose(Mob mob) {
		mob.removeFreeWill();
		mob.setNoAi(false);
		mob.setPersistenceRequired();
		return mob;
	}

	/** Holds the use key for so many ticks, then lets go. */
	private static void gather(GameTestHelper ctx, ServerPlayer player, int ticks) {
		player.gameMode.useItem(player, ctx.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND);
		ctx.assertTrue(player.isUsingItem(), "gathers");
		for (int i = 0; i < ticks; i++) {
			player.doTick();
		}
		player.releaseUsingItem();
	}

	private static long crystals(GameTestHelper ctx, ServerPlayer player) {
		return ctx.getLevel().getEntitiesOfClass(CrystalSpike.class, player.getBoundingBox().inflate(7.0, 3.0, 7.0)).size();
	}

	@GameTest(maxTicks = 120)
	public void theHammerKnocksAwayAndThrowsUp(GameTestHelper ctx) {
		ServerPlayer player = fighter(ctx);
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.PRISM_HAMMER));
		ctx.assertTrue(player.getAttributeValue(Attributes.ATTACK_DAMAGE) == 11.0, "attack: " + player.getAttributeValue(Attributes.ATTACK_DAMAGE));
		Mob ahead = loose(PerkTests.husk(ctx, 3, 3, 100));
		Mob aside = firm(PerkTests.husk(ctx, 5, 2, 100));
		double z = ahead.getZ();
		ctx.assertTrue(WeaponSwings.swing(player, 0, ahead.getId()), "swings");
		ctx.runAfterDelay(WeaponSwings.Style.HAMMER.blow - 2, () -> ctx.assertTrue(lost(ahead) == 0, "on its way"));
		ctx.runAfterDelay(WeaponSwings.Style.HAMMER.stroke(0).length(), () -> {
			ctx.assertTrue(lost(ahead) > 10 && lost(ahead) < 12, "the first: " + lost(ahead));
			ctx.assertTrue(lost(aside) > 6.5 && lost(aside) < 8.5, "seven tenths for others: " + lost(aside));
			ctx.assertTrue(ahead.getZ() - z > 1.0, "sent flying: " + (ahead.getZ() - z));
			BlockPos back = ctx.absolutePos(new BlockPos(3, 1, 3));
			ahead.snapTo(back.getX() + 0.5, back.getY(), back.getZ() + 0.5);
			ahead.setDeltaMovement(0, 0, 0);
			ahead.setHealth(100);
			ctx.assertTrue(WeaponSwings.swing(player, WeaponSwings.SECOND, ahead.getId()), "and down");
		});
		// planned from the start: the game loses its place in its list if a step adds more of them
		int second = WeaponSwings.Style.HAMMER.stroke(0).length();
		double floor = ahead.getY();
		double[] highest = {0.0};
		for (int i = 1; i < 25; i++) {
			ctx.runAfterDelay(second + i, () -> highest[0] = Math.max(highest[0], ahead.getY() - floor));
		}
		ctx.runAfterDelay(second + 25, () -> {
			ctx.assertTrue(lost(ahead) > 15 && lost(ahead) < 18, "half as much again: " + lost(ahead));
			ctx.assertTrue(highest[0] > 0.5, "thrown up: " + highest[0]);
			ctx.succeed();
		});
	}

	@GameTest(maxTicks = 120)
	public void allTheForceSendsCrystalsAhead(GameTestHelper ctx) {
		ServerPlayer player = fighter(ctx);
		Mob near = loose(PerkTests.husk(ctx, 3, 4, 100));
		Mob far = firm(PerkTests.husk(ctx, 4, 6, 100));
		CompanionEntity friend = PerkTests.companion(ctx, player, CompanionJob.PRIEST, 1, 3, 5);
		double y = near.getY();
		gather(ctx, player, HammerWave.FULL + 1);
		ctx.assertTrue(player.getCooldowns().isOnCooldown(player.getMainHandItem()), "has to wait for the next");
		ctx.assertTrue(!WeaponSwings.swing(player, 0, near.getId()), "one thing at a time");
		ctx.assertTrue(!HammerThrow.start(player), "nor is it thrown");
		double[] highest = {0.0};
		long[] most = {0};
		for (int i = 1; i < 25; i++) {
			ctx.runAfterDelay(i, () -> {
				highest[0] = Math.max(highest[0], near.getY() - y);
				most[0] = Math.max(most[0], crystals(ctx, player));
			});
		}
		ctx.runAfterDelay(HammerWave.RELEASE - 2, () -> ctx.assertTrue(lost(near) == 0, "still on its way"));
		ctx.runAfterDelay(26, () -> {
			ctx.assertTrue(lost(near) > 17 && lost(near) < 21 && lost(far) > 17 && lost(far) < 21, "both once: " + lost(near) + ", " + lost(far));
			ctx.assertTrue(highest[0] > 1.0, "thrown up: " + highest[0]);
			ctx.assertTrue(most[0] >= 6, "rows of crystal: " + most[0]);
			ctx.assertTrue(friend.getHealth() == friend.getMaxHealth(), "friends are spared");
			ctx.succeed();
		});
	}

	@GameTest(maxTicks = 120)
	public void aTapSendsASmallWaveOnceTheHammerIsUp(GameTestHelper ctx) {
		ServerPlayer player = fighter(ctx);
		Mob near = firm(PerkTests.husk(ctx, 3, 4, 100));
		gather(ctx, player, 2);
		ctx.runAfterDelay(HammerWave.RAISE - 2, () -> ctx.assertTrue(lost(near) == 0, "raised first"));
		ctx.runAfterDelay(HammerWave.RAISE + HammerWave.RELEASE + 6, () -> {
			ctx.assertTrue(lost(near) > 7.5 && lost(near) < 9.5, "less than a blow: " + lost(near));
			ctx.assertTrue(crystals(ctx, player) == 0, "and no crystals");
			ctx.succeed();
		});
	}

	/** Aims from where the player stands at that spot. */
	private static void lookAt(ServerPlayer player, net.minecraft.world.phys.Vec3 spot) {
		player.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, spot);
	}

	@GameTest(maxTicks = 120)
	public void aimedUpTheWaveStrikesThoseInTheAirOnly(GameTestHelper ctx) {
		ServerPlayer player = fighter(ctx);
		Mob below = firm(PerkTests.husk(ctx, 3, 6, 100));
		Mob above = firm(PerkTests.husk(ctx, 3, 5, 100));
		above.setNoGravity(true);
		above.snapTo(above.getX(), above.getY() + 4.5, above.getZ());
		lookAt(player, above.getBoundingBox().getCenter());
		gather(ctx, player, HammerWave.FULL + 1);
		ctx.runAfterDelay(26, () -> {
			ctx.assertTrue(lost(above) > 17 && lost(above) < 21, "up there: " + lost(above));
			ctx.assertTrue(lost(below) == 0, "it passes over those on the floor: " + lost(below));
			ctx.succeed();
		});
	}

	@GameTest(maxTicks = 120)
	public void lookingAtTheOwnFloorItRunsAlongIt(GameTestHelper ctx) {
		ServerPlayer player = fighter(ctx);
		Mob far = firm(PerkTests.husk(ctx, 3, 6, 100));
		player.setXRot(50.0f); // at the floor two steps ahead
		gather(ctx, player, HammerWave.FULL + 1);
		ctx.runAfterDelay(26, () -> {
			ctx.assertTrue(lost(far) > 17 && lost(far) < 21, "it does not end where the player looks: " + lost(far));
			ctx.succeed();
		});
	}

	@GameTest(maxTicks = 120)
	public void fromALedgeItComesDownAndRunsOn(GameTestHelper ctx) {
		ServerPlayer player = fighter(ctx);
		for (int y = 1; y <= 3; y++) {
			for (int x = 1; x <= 6; x++) {
				ctx.setBlock(x, y, 1, Blocks.STONE);
			}
		}
		BlockPos abs = ctx.absolutePos(new BlockPos(3, 4, 1));
		player.snapTo(abs.getX() + 0.5, abs.getY(), abs.getZ() + 0.3, 0.0f, 0.0f); // the edge hides the near floor from the hammer, not from the eye
		Mob there = firm(PerkTests.husk(ctx, 3, 3, 100));
		Mob beyond = firm(PerkTests.husk(ctx, 4, 6, 100));
		lookAt(player, there.position());
		gather(ctx, player, HammerWave.FULL + 1);
		ctx.runAfterDelay(32, () -> {
			ctx.assertTrue(lost(there) > 17 && lost(there) < 21, "where it comes down, once: " + lost(there));
			ctx.assertTrue(lost(beyond) > 17 && lost(beyond) < 21, "and on along the floor: " + lost(beyond));
			ctx.succeed();
		});
	}

	@GameTest
	public void gatheringHalvesTheDamage(GameTestHelper ctx) {
		ServerPlayer player = fighter(ctx);
		var source = ctx.getLevel().damageSources().magic();
		player.hurtServer(ctx.getLevel(), source, 8.0f);
		float plain = player.getMaxHealth() - player.getHealth();
		player.setHealth(player.getMaxHealth());
		player.invulnerableTime = 0;
		player.gameMode.useItem(player, ctx.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND);
		player.hurtServer(ctx.getLevel(), source, 8.0f);
		float guarded = player.getMaxHealth() - player.getHealth();
		ctx.assertTrue(plain > 7.0f && Math.abs(guarded - plain / 2.0f) < 0.1f, "half: " + guarded + " of " + plain);
		player.stopUsingItem();
		ctx.succeed();
	}

	@GameTest(maxTicks = 160)
	public void theThrownHammerStrikesOnTheWayOutAndBack(GameTestHelper ctx) {
		ServerPlayer player = fighter(ctx);
		Mob ahead = firm(PerkTests.husk(ctx, 3, 4, 200));
		CompanionEntity friend = PerkTests.companion(ctx, player, CompanionJob.PRIEST, 1, 4, 3);
		ctx.assertTrue(HammerThrow.start(player), "throws");
		ctx.assertTrue(!HammerThrow.start(player) && !WeaponSwings.swing(player, 0, ahead.getId()), "one thing at a time");
		ctx.runAfterDelay(HammerThrow.RELEASE - 2, () -> ctx.assertTrue(lost(ahead) == 0, "still in the hand"));
		ctx.runAfterDelay(HammerThrow.RELEASE + 6, () -> {
			ctx.assertTrue(lost(ahead) > 9 && lost(ahead) < 11, "on the way out: " + lost(ahead));
			player.gameMode.useItem(player, ctx.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND);
			ctx.assertTrue(!player.isUsingItem(), "nothing to raise meanwhile");
		});
		ctx.runAfterDelay(HammerThrow.RELEASE + HammerThrow.FLIGHT + HammerThrow.CATCH_TICKS + 3, () -> {
			ctx.assertTrue(lost(ahead) > 18 && lost(ahead) < 22, "and back: " + lost(ahead));
			ctx.assertTrue(friend.getHealth() == friend.getMaxHealth(), "past friends");
			ctx.assertTrue(player.getMainHandItem().is(ModItems.PRISM_HAMMER) && player.getMainHandItem().getDamageValue() == 1, "never leaves the inventory");
			ctx.assertTrue(!HammerThrow.isAway(player) && WeaponSwings.swing(player, 0, ahead.getId()), "in the hand again");
			ctx.assertTrue(!HammerThrow.start(player), "but has to wait for the next throw");
			ctx.succeed();
		});
	}

	@GameTest(maxTicks = 100)
	public void puttingTheHammerAwayInTimeCallsTheThrowOff(GameTestHelper ctx) {
		ServerPlayer player = fighter(ctx);
		Mob husk = PerkTests.husk(ctx, 3, 4, 100);
		HammerThrow.start(player);
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STICK));
		ctx.runAfterDelay(HammerThrow.RELEASE + 10, () -> {
			ctx.assertTrue(lost(husk) == 0 && !HammerThrow.isAway(player), "no throw with something else in the hand");
			ctx.succeed();
		});
	}
}
