package com.delversrealm.test;

import static com.delversrealm.test.EquipmentTests.floor;

import com.delversrealm.enemy.ModEnemies;
import com.delversrealm.item.HammerThrow;
import com.delversrealm.item.ModItems;
import com.delversrealm.item.SandDance;
import com.delversrealm.item.Technique;
import com.delversrealm.item.Techniques;
import com.delversrealm.item.WeaponSwings;
import com.delversrealm.network.WeaponMotionPayload;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** The sand king's twin blades: their cuts, what is behind an enemy, and their four techniques. */
public class TwinBladeTests {
	private static final int SECOND = WeaponSwings.SECOND;
	private static final int THIRD = WeaponSwings.THIRD;
	private static final int SKILL = WeaponSwings.SKILL;
	private static final float DAMAGE = 6.0f;

	/** A player with the blades in a walled room, who looks along +z from near one end of it, and whose waits pass. */
	private static ServerPlayer fighter(GameTestHelper ctx) {
		floor(ctx);
		for (int i = 0; i < 8; i++) {
			for (int y = 1; y < 6; y++) {
				for (int[] p : new int[][] {{0, i}, {7, i}, {i, 0}, {i, 7}}) {
					ctx.setBlock(p[0], y, p[1], Blocks.STONE);
				}
			}
		}
		ServerPlayer player = PerkTests.owner(ctx);
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.SAND_KING_TWINBLADES));
		BlockPos abs = ctx.absolutePos(new BlockPos(3, 1, 1));
		player.snapTo(abs.getX() + 0.5, abs.getY(), abs.getZ() + 0.5, 0.0f, 0.0f);
		for (int i = 0; i < 25; i++) {
			player.doTick();
		}
		ctx.onEachTick(player::doTick);
		return player;
	}

	/** One that stays where it is and looks that way: 180 is towards the player. */
	private static Mob husk(GameTestHelper ctx, int x, int z, float facing) {
		Mob husk = PerkTests.husk(ctx, x, z, 500);
		husk.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1.0);
		husk.getAttribute(Attributes.ARMOR).setBaseValue(0.0);
		husk.setYRot(facing);
		husk.setYBodyRot(facing);
		husk.setYHeadRot(facing);
		return husk;
	}

	private static float lost(Mob mob) {
		return mob.getMaxHealth() - mob.getHealth();
	}

	private static void about(GameTestHelper ctx, float value, float expected, String what) {
		ctx.assertTrue(Math.abs(value - expected) < 0.1f + expected * 0.02f, what + ": " + value + " instead of " + expected);
	}

	@GameTest(maxTicks = 100)
	public void fourQuickCutsFollowOneAnother(GameTestHelper ctx) {
		ServerPlayer player = fighter(ctx);
		Mob front = husk(ctx, 3, 3, 180.0f);
		ctx.assertTrue(WeaponSwings.Style.TWIN.stroke(0).motion() == WeaponMotionPayload.TWIN1 && WeaponSwings.Style.TWIN.stroke(7).motion() == WeaponMotionPayload.TWIN4, "four that take turns");
		ctx.assertTrue(player.getAttributeValue(Attributes.ATTACK_DAMAGE) == DAMAGE, "attack " + player.getAttributeValue(Attributes.ATTACK_DAMAGE));
		for (int i = 0; i < 4; i++) {
			int step = i;
			ctx.runAfterDelay(1 + i * WeaponSwings.Style.TWIN.pace, () -> ctx.assertTrue(WeaponSwings.swing(player, step, front.getId()), "cut " + step));
		}
		ctx.runAfterDelay(4 * WeaponSwings.Style.TWIN.pace + 2, () -> {
			about(ctx, lost(front), 4 * DAMAGE, "each at full strength from the front");
			ctx.succeed();
		});
	}

	@GameTest(maxTicks = 60)
	public void aCutFromBehindIsHarder(GameTestHelper ctx) {
		ServerPlayer player = fighter(ctx);
		Mob back = husk(ctx, 3, 3, 0.0f);
		ctx.assertTrue(SandDance.isBehind(player, back), "stands behind it");
		back.setYBodyRot(90.0f);
		ctx.assertTrue(!SandDance.isBehind(player, back), "but not when it turns its side");
		back.setYBodyRot(180.0f);
		ctx.assertTrue(!SandDance.isBehind(player, back), "or its face");
		back.setYBodyRot(0.0f);
		ctx.assertTrue(WeaponSwings.swing(player, 0, back.getId()), "swings");
		ctx.runAfterDelay(6, () -> {
			about(ctx, lost(back), DAMAGE * SandDance.BEHIND_FORCE, "half as much again");
			ctx.succeed();
		});
	}

	@GameTest(maxTicks = 200)
	public void vanishesAndStrikesFromBehind(GameTestHelper ctx) {
		ServerPlayer player = fighter(ctx);
		player.snapTo(player.getX(), player.getY(), player.getZ(), 0.0f, 5.0f);
		ctx.assertTrue(!Techniques.press(player, WeaponSwings.USE) && Technique.VANISH.ready(player), "nobody there: nothing happens, and there is nothing to wait for");
		Mob enemy = husk(ctx, 3, 3, 180.0f);
		ctx.runAfterDelay(2, () -> strikesFromBehind(ctx, player, enemy));
	}

	private static void strikesFromBehind(GameTestHelper ctx, ServerPlayer player, Mob enemy) {
		var used = player.gameMode.useItem(player, ctx.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND);
		ctx.assertTrue(used.consumesAction(), "off with the use key: " + used);
		ctx.assertTrue(!Technique.VANISH.ready(player), "there is a wait for the next one");
		ctx.runAfterDelay(2, () -> {
			ctx.assertTrue(SandDance.isAway(player), "sinks into the sand");
			player.hurtServer(ctx.getLevel(), ctx.getLevel().damageSources().mobAttack(enemy), 6.0f);
			ctx.assertTrue(player.getHealth() == player.getMaxHealth(), "where nobody can strike");
		});
		ctx.runAfterDelay(SandDance.BLOW + 2, () -> {
			ctx.assertTrue(player.getZ() > enemy.getZ() + 1.2 && SandDance.isBehind(player, enemy), "comes out behind: " + (player.getZ() - enemy.getZ()));
			ctx.assertTrue(Math.abs(Math.abs(Mth.wrapDegrees(player.getYRot())) - 180.0f) < 5.0f, "facing it: " + player.getYRot());
			about(ctx, lost(enemy), DAMAGE * SandDance.BACKSTAB_FORCE * SandDance.BEHIND_FORCE, "one great cut from behind");
			ctx.assertTrue(!SandDance.isAway(player), "and can be struck again");
		});
		ctx.runAfterDelay(40, () -> {
			ctx.assertTrue(player.getZ() > enemy.getZ() + 1.2, "stays there");
			ctx.assertTrue(player.gameMode.useItem(player, ctx.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND) == InteractionResult.PASS, "takes time to do it again");
		});
		ctx.runAfterDelay(Technique.VANISH.cooldown + 3, () -> {
			ctx.assertTrue(Techniques.press(player, WeaponSwings.USE), "five seconds");
			ctx.succeed();
		});
	}

	@GameTest(maxTicks = 60)
	public void withNoRoomBehindItLandsBeside(GameTestHelper ctx) {
		ServerPlayer player = fighter(ctx);
		Mob enemy = husk(ctx, 3, 6, 180.0f); // its back to the wall
		ctx.runAfterDelay(2, () -> ctx.assertTrue(Techniques.press(player, WeaponSwings.USE), "there is still a place"));
		ctx.runAfterDelay(SandDance.BLOW + 4, () -> {
			Vec3 at = ctx.relativeVec(player.position());
			ctx.assertTrue(at.x > 1.29 && at.x < 6.71 && at.z > 1.29 && at.z < 6.71, "not in the wall: " + at);
			about(ctx, lost(enemy), DAMAGE * SandDance.BACKSTAB_FORCE, "strikes, but not from behind");
			ctx.succeed();
		});
	}

	@GameTest(maxTicks = 80)
	public void aFlurryOfNineCuts(GameTestHelper ctx) {
		ServerPlayer player = fighter(ctx);
		Mob front = husk(ctx, 3, 3, 180.0f);
		ctx.assertTrue(Techniques.press(player, SKILL), "starts");
		ctx.assertTrue(!WeaponSwings.swing(player, 0, front.getId()) && !Techniques.press(player, SECOND), "one thing at a time");
		ctx.runAfterDelay(SandDance.FRENZY_TICKS + 2, () -> {
			about(ctx, lost(front), DAMAGE * (8 * SandDance.CUT_FORCE + SandDance.LAST_FORCE), "eight and a last one");
			ctx.assertTrue(!Techniques.press(player, SKILL), "not again right away");
			ctx.succeed();
		});
	}

	@GameTest(maxTicks = 200)
	public void enemiesLoseSightInTheSand(GameTestHelper ctx) {
		ServerPlayer player = fighter(ctx);
		Mob near = husk(ctx, 5, 5, 180.0f);
		near.setTarget(player);
		Mob king = ctx.spawn(ModEnemies.RUIN_KNIGHT_LORD, new BlockPos(2, 1, 5));
		king.setNoAi(true);
		king.setTarget(player);
		ctx.assertTrue(near.getTarget() == player && king.getTarget() == player, "both are after the player");
		ctx.assertTrue(Techniques.press(player, SECOND), "starts");
		ctx.runAfterDelay(SandDance.SPREADS + 2, () -> {
			ctx.assertTrue(SandDance.isLost(near) && near.getTarget() == null, "has lost the player");
			ctx.assertTrue(!SandDance.isLost(king) && king.getTarget() == player, "a boss has not");
			near.setTarget(player);
			ctx.assertTrue(near.getTarget() == null, "and finds nobody, even when struck");
		});
		ctx.runAfterDelay(SandDance.SPREADS + SandDance.LOST_TICKS - 3, () -> ctx.assertTrue(SandDance.isLost(near), "for four seconds"));
		ctx.runAfterDelay(SandDance.SPREADS + SandDance.LOST_TICKS + 4, () -> {
			near.setTarget(player);
			ctx.assertTrue(near.getTarget() == player, "then it is over");
			king.discard();
			ctx.succeed();
		});
	}

	@GameTest(maxTicks = 100)
	public void bothBladesFlyOutAndBack(GameTestHelper ctx) {
		ServerPlayer player = fighter(ctx);
		Mob front = husk(ctx, 3, 4, 180.0f);
		ctx.assertTrue(Techniques.press(player, THIRD), "throws");
		ctx.runAfterDelay(HammerThrow.Kind.BLADES.release() + 2, () -> {
			ctx.assertTrue(HammerThrow.isAway(player), "in the air");
			ctx.assertTrue(!WeaponSwings.swing(player, 0, front.getId()), "nothing to strike with");
		});
		ctx.runAfterDelay(60, () -> {
			ctx.assertTrue(!HammerThrow.isAway(player), "back in both hands");
			// each strikes on its way out, and from behind on its way back
			float once = DAMAGE * 0.8f;
			ctx.assertTrue(lost(front) >= 2 * once - 0.2f && lost(front) <= 2 * once * (1.0f + SandDance.BEHIND_FORCE) + 0.3f, "struck by both: " + lost(front));
			ctx.assertTrue(WeaponSwings.swing(player, 0, front.getId()), "ready to strike again");
			ctx.succeed();
		});
	}
}
