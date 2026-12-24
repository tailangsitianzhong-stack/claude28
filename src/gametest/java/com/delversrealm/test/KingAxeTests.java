package com.delversrealm.test;

import static com.delversrealm.test.EquipmentTests.floor;

import com.delversrealm.enemy.ModEnemies;
import com.delversrealm.item.HammerThrow;
import com.delversrealm.item.KingAxe;
import com.delversrealm.item.ModItems;
import com.delversrealm.item.Technique;
import com.delversrealm.item.Techniques;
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

/** The axe of the withered king: its swings, the spin and its three techniques. */
public class KingAxeTests {
	private static final int ROOT = WeaponSwings.SKILL;
	private static final int GUARD = WeaponSwings.SECOND;
	private static final int THROW = WeaponSwings.THIRD;
	private static final float DAMAGE = 18.0f;

	/** A player with the axe in a walled room, who looks along +z, and whose waits pass. */
	private static ServerPlayer king(GameTestHelper ctx, int z) {
		floor(ctx);
		for (int i = 0; i < 8; i++) {
			for (int y = 1; y < 6; y++) {
				for (int[] p : new int[][] {{0, i}, {7, i}, {i, 0}, {i, 7}}) {
					ctx.setBlock(p[0], y, p[1], Blocks.STONE);
				}
			}
		}
		ServerPlayer player = PerkTests.owner(ctx);
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.WITHERED_KING_AXE));
		BlockPos abs = ctx.absolutePos(new BlockPos(3, 1, z));
		player.snapTo(abs.getX() + 0.5, abs.getY(), abs.getZ() + 0.5, 0.0f, 0.0f);
		for (int i = 0; i < 30; i++) {
			player.doTick();
		}
		ctx.onEachTick(player::doTick);
		return player;
	}

	private static Mob husk(GameTestHelper ctx, int x, int z) {
		Mob husk = PerkTests.husk(ctx, x, z, 900);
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

	private static void spin(GameTestHelper ctx, ServerPlayer player) {
		var used = player.gameMode.useItem(player, ctx.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND);
		ctx.assertTrue(used.consumesAction() && Techniques.isBusy(player), "it goes round: " + used);
	}

	@GameTest(maxTicks = 80)
	public void eachSwingHitsAllInFrontWithEverything(GameTestHelper ctx) {
		ServerPlayer player = king(ctx, 2);
		Mob[] front = {husk(ctx, 3, 4), husk(ctx, 5, 3), husk(ctx, 1, 3)};
		Mob behind = husk(ctx, 3, 1);
		behind.snapTo(behind.getX(), behind.getY(), behind.getZ() - 0.4);
		ctx.assertTrue(WeaponSwings.swing(player, 0, front[0].getId()), "one way");
		ctx.runAfterDelay(9, () -> ctx.assertTrue(lost(front[0]) == 0.0f, "it is slow"));
		ctx.runAfterDelay(14, () -> {
			for (Mob mob : front) {
				about(ctx, lost(mob), DAMAGE, "all of it");
			}
			ctx.assertTrue(!WeaponSwings.swing(player, 1, -1), "not before the first is over");
		});
		ctx.runAfterDelay(44, () -> {
			for (Mob mob : front) {
				about(ctx, lost(mob), 2 * DAMAGE, "and back");
			}
			ctx.succeed();
		});
	}

	@GameTest(maxTicks = 200)
	public void itGoesRoundUntilTheKeyIsLetGo(GameTestHelper ctx) {
		ServerPlayer player = king(ctx, 3);
		Mob ahead = husk(ctx, 3, 5);
		Mob behind = husk(ctx, 3, 1);
		Mob cow = husk(ctx, 5, 3);
		spin(ctx, player);
		// let go in the middle of the second turn
		ctx.runAfterDelay(KingAxe.SPIN_START + 18, () -> Techniques.letGo(player));
		ctx.runAfterDelay(KingAxe.SPIN_START + 2 * 13 + KingAxe.SPIN_END - 4, () -> ctx.assertTrue(Techniques.isBusy(player), "it takes a while to stop"));
		ctx.runAfterDelay(KingAxe.SPIN_START + 2 * 13 + KingAxe.SPIN_END + 2, () -> {
			for (Mob mob : new Mob[] {ahead, behind, cow}) {
				about(ctx, lost(mob), 3 * KingAxe.SPIN_FORCE * DAMAGE, "two turns and the last one, all around");
			}
			ctx.assertTrue(player.getMainHandItem().getDamageValue() == 1, "wears by one: " + player.getMainHandItem().getDamageValue());
			ctx.assertTrue(!Techniques.isBusy(player) && !Technique.SPIN.ready(player), "over, and it takes a rest");
		});
		ctx.runAfterDelay(KingAxe.SPIN_START + 26 + Technique.SPIN.cooldown + 4, () -> {
			ctx.assertTrue(Technique.SPIN.ready(player), "four seconds after it was let go");
			spin(ctx, player);
			Techniques.letGo(player); // at once: one turn
		});
		ctx.runAfterDelay(KingAxe.SPIN_START + 26 + Technique.SPIN.cooldown + 4 + 50, () -> {
			about(ctx, lost(ahead), 5 * KingAxe.SPIN_FORCE * DAMAGE, "one turn and the last one");
			ctx.succeed();
		});
	}

	@GameTest(maxTicks = 190)
	public void itDoesNotGoRoundForEver(GameTestHelper ctx) {
		ServerPlayer player = king(ctx, 3);
		spin(ctx, player);
		int most = KingAxe.SPIN_START + Math.round(KingAxe.TURN * KingAxe.TURNS) + KingAxe.SPIN_END;
		ctx.runAfterDelay(most - 4, () -> ctx.assertTrue(Techniques.isBusy(player), "still"));
		ctx.runAfterDelay(most + 3, () -> {
			ctx.assertTrue(!Techniques.isBusy(player), "over");
			ctx.succeed();
		});
	}

	@GameTest(maxTicks = 120)
	public void theRootHoldsThoseInItsWay(GameTestHelper ctx) {
		ServerPlayer player = king(ctx, 1);
		Mob near = husk(ctx, 3, 3);
		near.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(0.0);
		Mob far = husk(ctx, 3, 5);
		far.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(0.0);
		Mob beside = husk(ctx, 6, 3);
		Mob heavy = husk(ctx, 2, 4); // cannot be moved
		ctx.assertTrue(Techniques.press(player, ROOT), "it starts");
		double[] places = {near.getZ(), heavy.getZ()};
		ctx.runAfterDelay(KingAxe.ROOT_BLOW + 2, () -> ctx.assertTrue(lost(near) > 0.0f && lost(far) == 0.0f, "it runs on: " + lost(near) + ", " + lost(far)));
		ctx.runAfterDelay(KingAxe.ROOT_BLOW + 10, () -> {
			about(ctx, lost(near), KingAxe.ROOT_FORCE * DAMAGE, "the near one");
			about(ctx, lost(far), KingAxe.ROOT_FORCE * DAMAGE, "the far one");
			ctx.assertTrue(lost(beside) == 0.0f, "not beside it");
			near.setPos(near.getX(), near.getY(), near.getZ() + 0.6); // tries to get away
			heavy.setPos(heavy.getX(), heavy.getY(), heavy.getZ() + 0.3);
		});
		ctx.runAfterDelay(KingAxe.ROOT_BLOW + 40, () -> {
			ctx.assertTrue(Math.abs(near.getZ() - places[0]) < 0.05, "held: " + (near.getZ() - places[0]));
			ctx.assertTrue(heavy.getZ() > places[1] + 0.2, "but not the heavy one: " + (heavy.getZ() - places[1]));
			ctx.assertTrue(near.hasEffect(net.minecraft.world.effect.MobEffects.SLOWNESS) && heavy.hasEffect(net.minecraft.world.effect.MobEffects.SLOWNESS), "and slow");
		});
		ctx.runAfterDelay(KingAxe.ROOT_BLOW + KingAxe.ROOTS_HOLD + 6, () -> near.setPos(near.getX(), near.getY(), near.getZ() - 0.4));
		ctx.runAfterDelay(KingAxe.ROOT_BLOW + KingAxe.ROOTS_HOLD + 16, () -> {
			ctx.assertTrue(near.getZ() < places[0] - 0.2, "free again: " + (near.getZ() - places[0]));
			ctx.assertTrue(player.getMainHandItem().getDamageValue() == 1, "wears by one");
			ctx.succeed();
		});
	}

	@GameTest(maxTicks = 40)
	public void theRootDoesNotRunThroughWalls(GameTestHelper ctx) {
		ServerPlayer player = king(ctx, 1);
		Mob hidden = husk(ctx, 3, 5);
		for (int x = 1; x < 7; x++) {
			ctx.setBlock(x, 1, 3, Blocks.STONE);
			ctx.setBlock(x, 2, 3, Blocks.STONE);
			ctx.setBlock(x, 3, 3, Blocks.STONE);
		}
		Techniques.press(player, ROOT);
		ctx.runAfterDelay(KingAxe.ROOT_BLOW + 10, () -> {
			ctx.assertTrue(lost(hidden) == 0.0f, "behind a wall: " + lost(hidden));
			ctx.succeed();
		});
	}

	@GameTest(maxTicks = 40)
	public void theThornedOnesOfTheRuinsAreNotHeld(GameTestHelper ctx) {
		ServerPlayer player = king(ctx, 1);
		Mob soldier = ctx.spawn(ModEnemies.RUIN_SOLDIER, new BlockPos(3, 1, 4));
		soldier.setNoAi(true);
		Techniques.press(player, ROOT);
		ctx.runAfterDelay(KingAxe.ROOT_BLOW + 10, () -> {
			ctx.assertTrue(lost(soldier) > 0.0f && !soldier.hasEffect(net.minecraft.world.effect.MobEffects.SLOWNESS), "hurt, but not held");
			ctx.succeed();
		});
	}

	@GameTest(maxTicks = 230)
	public void theGuardIsBrokenForAWhile(GameTestHelper ctx) {
		ServerPlayer player = king(ctx, 2);
		Mob enemy = husk(ctx, 3, 4);
		enemy.getAttribute(Attributes.ARMOR).setBaseValue(20.0);
		Mob boss = ctx.spawn(ModEnemies.ABYSS_KING, new BlockPos(4, 1, 4));
		boss.setNoAi(true);
		double guard = boss.getAttributeValue(Attributes.ARMOR);
		ctx.assertTrue(Techniques.press(player, GUARD), "it starts");
		ctx.runAfterDelay(KingAxe.BITE - 1, () -> ctx.assertTrue(enemy.getAttributeValue(Attributes.ARMOR) == 20.0, "not yet"));
		ctx.runAfterDelay(KingAxe.THROUGH + 2, () -> {
			ctx.assertTrue(enemy.getAttributeValue(Attributes.ARMOR) == 0.0, "no armour: " + enemy.getAttributeValue(Attributes.ARMOR));
			about(ctx, (float) boss.getAttributeValue(Attributes.ARMOR), (float) guard / 2.0f, "half of it from a boss");
			about(ctx, lost(enemy), KingAxe.GUARD_FORCE * DAMAGE, "with that blow already");
		});
		ctx.runAfterDelay(KingAxe.BITE + KingAxe.BARED + 4, () -> {
			ctx.assertTrue(enemy.getAttributeValue(Attributes.ARMOR) == 20.0 && boss.getAttributeValue(Attributes.ARMOR) == guard, "and back again");
			boss.discard();
			ctx.succeed();
		});
	}

	@GameTest(maxTicks = 60)
	public void aShieldDoesNotHelp(GameTestHelper ctx) {
		ServerPlayer player = king(ctx, 2);
		Mob enemy = husk(ctx, 3, 4);
		enemy.snapTo(enemy.getX(), enemy.getY(), enemy.getZ(), 180.0f, 0.0f);
		enemy.setYHeadRot(180.0f);
		enemy.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.SHIELD));
		enemy.startUsingItem(InteractionHand.OFF_HAND);
		ctx.runAfterDelay(8, () -> {
			ctx.assertTrue(enemy.isBlocking(), "behind the shield");
			enemy.hurtServer(ctx.getLevel(), ctx.getLevel().damageSources().playerAttack(player), 5.0f);
			ctx.assertTrue(lost(enemy) == 0.0f, "which keeps blows off");
			Techniques.press(player, GUARD);
		});
		ctx.runAfterDelay(8 + KingAxe.THROUGH + 2, () -> {
			ctx.assertTrue(!enemy.isBlocking(), "the shield is down");
			about(ctx, lost(enemy), KingAxe.GUARD_FORCE * DAMAGE, "and the blow goes through");
			ctx.succeed();
		});
	}

	@GameTest(maxTicks = 100)
	public void theThrownAxeStrikesTwiceAndComesBack(GameTestHelper ctx) {
		ServerPlayer player = king(ctx, 1);
		Mob enemy = husk(ctx, 3, 4);
		ctx.assertTrue(Techniques.press(player, THROW) && HammerThrow.isAway(player), "it is thrown");
		ctx.assertTrue(!WeaponSwings.swing(player, 0, -1) && !Techniques.press(player, GUARD), "nothing else meanwhile");
		ctx.assertTrue(!player.gameMode.useItem(player, ctx.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND).consumesAction(), "nor the use key");
		ctx.runAfterDelay(80, () -> {
			about(ctx, lost(enemy), 2 * 0.8f * DAMAGE, "out and back");
			ctx.assertTrue(!HammerThrow.isAway(player) && player.getMainHandItem().getDamageValue() == 1, "it is back");
			ctx.assertTrue(!Technique.AXE_THROW.ready(player), "again after eight seconds");
			ctx.succeed();
		});
	}

	@GameTest
	public void itFliesLowInTheMiddle(GameTestHelper ctx) {
		Vec3 from = new Vec3(0.0, 1.75, 1.93);
		Vec3 hand = new Vec3(0.0, 2.23, 1.45);
		Vec3 way = new Vec3(0.0, 0.0, 7.5);
		Vec3 middle = HammerThrow.at(HammerThrow.Kind.AXE, from, way, 1.6f, hand, 0.5f);
		ctx.assertTrue(middle.y > 0.7 && middle.y < 1.2 && middle.z > 9.0 && middle.z < 9.6, "at the height of a chest, about nine blocks away: " + middle);
		ctx.assertTrue(HammerThrow.at(HammerThrow.Kind.AXE, from, way, 1.6f, hand, 0.0f).distanceTo(from) < 1.0E-6
				&& HammerThrow.at(HammerThrow.Kind.AXE, from, way, 1.6f, hand, 1.0f).distanceTo(hand) < 1.0E-6, "from hand to hand");
		ctx.succeed();
	}
}
