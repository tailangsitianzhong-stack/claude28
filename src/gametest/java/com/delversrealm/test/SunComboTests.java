package com.delversrealm.test;

import static com.delversrealm.test.EquipmentTests.floor;

import com.delversrealm.companion.CompanionEntity;
import com.delversrealm.companion.CompanionJob;
import com.delversrealm.item.ModItems;
import com.delversrealm.item.SunCombo;
import com.delversrealm.item.WeaponSwings;
import com.delversrealm.storage.ModComponents;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;

/** The swings of the sun greatsword, its slam, its gauge and its flames. */
public class SunComboTests {
	private static final WeaponSwings.Style SUN = WeaponSwings.Style.SUN;

	/** A player with the greatsword who looks along +z from the middle of the floor's width. */
	private static ServerPlayer fighter(GameTestHelper ctx, int z) {
		floor(ctx);
		for (int i = 0; i < 8; i++) { // keeps the monsters of neighbouring tests out of sight
			for (int y = 1; y < 6; y++) {
				for (int[] p : new int[][] {{0, i}, {7, i}, {i, 0}, {i, 7}}) {
					ctx.setBlock(p[0], y, p[1], Blocks.STONE);
				}
			}
		}
		ServerPlayer player = PerkTests.owner(ctx);
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.SUN_GREATSWORD));
		BlockPos abs = ctx.absolutePos(new BlockPos(3, 1, z));
		player.snapTo(abs.getX() + 0.5, abs.getY(), abs.getZ() + 0.5, 0.0f, 0.0f);
		player.doTick(); // the weapon counts from the next tick on
		return player;
	}

	private static boolean hurt(Mob mob) {
		return mob.getHealth() < mob.getMaxHealth();
	}

	@GameTest(maxTicks = 100)
	public void swingCutsAndBurnsEverybodyInFrontButFriends(GameTestHelper ctx) {
		ServerPlayer player = fighter(ctx, 3);
		CompanionEntity friend = PerkTests.companion(ctx, player, CompanionJob.PRIEST, 1, 2, 5);
		Mob ahead = PerkTests.husk(ctx, 3, 5, 100);
		Mob beside = PerkTests.husk(ctx, 5, 4, 100);
		Mob behind = PerkTests.husk(ctx, 3, 1, 100);
		Mob cow = ctx.spawn(EntityType.COW, new BlockPos(4, 1, 5));
		Mob villager = ctx.spawn(EntityType.VILLAGER, new BlockPos(5, 1, 5));
		Mob calm = ctx.spawn(EntityType.ZOMBIFIED_PIGLIN, new BlockPos(2, 1, 4));
		LivingEntity stand = ctx.spawn(EntityType.ARMOR_STAND, new BlockPos(4, 1, 4));
		for (Mob mob : List.of(cow, villager, calm)) {
			mob.setNoAi(true);
		}
		ctx.assertTrue(WeaponSwings.swing(player, 0, -1), "starts");
		ctx.assertTrue(!hurt(ahead), "nothing before the blade gets there");
		ctx.runAfterDelay(SUN.blow + 2, () -> {
			ctx.assertTrue(hurt(ahead) && hurt(beside) && ahead.isOnFire() && beside.isOnFire(), "cut and burning: " + ahead.getHealth() + " " + beside.getHealth());
			ctx.assertTrue(!hurt(behind), "not what is behind");
			ctx.assertTrue(hurt(cow) && hurt(villager) && hurt(calm), "whoever it is: " + cow.getHealth() + " " + villager.getHealth() + " " + calm.getHealth());
			ctx.assertTrue(friend.getHealth() == friend.getMaxHealth() && !friend.isOnFire() && player.getHealth() == player.getMaxHealth(), "but no friends");
			ctx.assertTrue(stand.isAlive(), "and no furniture");
			ctx.assertTrue(SunCombo.charge(player.getMainHandItem()) == 1, "one blow that landed");
			ctx.succeed();
		});
	}

	@GameTest(maxTicks = 100)
	public void companionsOfOthersAndMountsAreSpared(GameTestHelper ctx) {
		ServerPlayer player = fighter(ctx, 3);
		ServerPlayer other = PerkTests.owner(ctx);
		CompanionEntity theirs = PerkTests.companion(ctx, other, CompanionJob.PRIEST, 1, 3, 5);
		Mob horse = ctx.spawn(EntityType.HORSE, new BlockPos(3, 1, 3));
		horse.setNoAi(true);
		player.startRiding(horse, true, false);
		Mob husk = PerkTests.husk(ctx, 4, 5, 100);
		ctx.assertTrue(WeaponSwings.swing(player, 0, -1), "swings from a horse");
		ctx.runAfterDelay(SUN.blow + 2, () -> {
			ctx.assertTrue(hurt(husk), "strikes from there");
			ctx.assertTrue(!hurt(horse) && theirs.getHealth() == theirs.getMaxHealth(), "neither the horse nor anybody's companion");
			ctx.succeed();
		});
	}

	@GameTest(maxTicks = 100)
	public void swingsKeepTheirPace(GameTestHelper ctx) {
		ServerPlayer player = fighter(ctx, 3);
		Mob target = PerkTests.husk(ctx, 3, 5, 500);
		float[] lost = new float[1];
		ctx.assertTrue(WeaponSwings.swing(player, 0, target.getId()), "first");
		for (int i = 1; i < 8; i++) { // clicking wildly: only one of them waits its turn
			ctx.runAfterDelay(i, () -> ctx.assertTrue(!WeaponSwings.swing(player, 1, target.getId()), "not before the first has ended"));
		}
		ctx.runAfterDelay(SUN.blow + 2, () -> lost[0] = 500 - target.getHealth());
		ctx.runAfterDelay(SUN.pace + SUN.blow + 4, () -> {
			float both = 500 - target.getHealth();
			ctx.assertTrue(lost[0] > 8, "a full blow: " + lost[0]);
			ctx.assertTrue(both > 2 * lost[0] - 1 && both < 2 * lost[0] + 4, "and one more of the same, burning aside: " + both + " after " + lost[0]);
			ctx.succeed();
		});
	}

	/** Holds the use key for so many ticks. */
	private static void slam(GameTestHelper ctx, ServerPlayer player, int held) {
		ItemStack sword = player.getMainHandItem();
		sword.use(ctx.getLevel(), player, InteractionHand.MAIN_HAND);
		ctx.assertTrue(player.isUsingItem(), "raised");
		for (int i = 0; i < held; i++) {
			player.doTick();
		}
		player.releaseUsingItem();
	}

	@GameTest(maxTicks = 100)
	public void slamStrikesAheadWhenLetGo(GameTestHelper ctx) {
		ServerPlayer player = fighter(ctx, 2);
		Mob there = PerkTests.husk(ctx, 3, 5, 100);
		Mob further = PerkTests.husk(ctx, 5, 6, 100);
		Mob aside = PerkTests.husk(ctx, 6, 2, 100);
		CompanionEntity friend = PerkTests.companion(ctx, player, CompanionJob.PRIEST, 1, 2, 5);
		slam(ctx, player, 1);
		ctx.assertTrue(player.getCooldowns().isOnCooldown(player.getMainHandItem()) && !WeaponSwings.swing(player, 0, -1), "busy");
		ctx.runAfterDelay(SunCombo.SLAM_BLOW - 4, () -> ctx.assertTrue(!hurt(there), "it has to come up first"));
		ctx.runAfterDelay(SunCombo.SLAM_BLOW + 2, () -> {
			ctx.assertTrue(hurt(there) && hurt(further), "where the blade comes down: " + there.getHealth() + " " + further.getHealth());
			ctx.assertTrue(!hurt(aside) && friend.getHealth() == friend.getMaxHealth(), "not beside the player, and no friends");
			ctx.assertTrue(100 - further.getHealth() > 8, "with full force: " + (100 - further.getHealth()));
			ctx.succeed();
		});
	}

	@GameTest(maxTicks = 100)
	public void holdingMakesTheSlamStronger(GameTestHelper ctx) {
		ServerPlayer player = fighter(ctx, 2);
		Mob target = PerkTests.husk(ctx, 3, 5, 200);
		target.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
		slam(ctx, player, 1);
		float[] weak = new float[1];
		ctx.runAfterDelay(SunCombo.SLAM_TICKS + 2, () -> {
			weak[0] = 200 - target.getHealth();
			target.clearFire();
			target.setHealth(200);
			player.getCooldowns().removeCooldown(player.getCooldowns().getCooldownGroup(player.getMainHandItem()));
			slam(ctx, player, SunCombo.SLAM_FULL);
		});
		ctx.runAfterDelay(SunCombo.SLAM_TICKS + 2 + SunCombo.SLAM_BLOW - SunCombo.SLAM_RAISED + 2, () -> {
			float strong = 200 - target.getHealth();
			ctx.assertTrue(strong > weak[0] * 1.45f, "much stronger, and at once: " + weak[0] + " then " + strong);
			ctx.succeed();
		});
	}

	@GameTest(maxTicks = 200)
	public void fullGaugeSetsTheSwordAlight(GameTestHelper ctx) {
		ServerPlayer player = fighter(ctx, 1);
		ItemStack sword = player.getMainHandItem();
		Mob near = PerkTests.husk(ctx, 3, 3, 200);
		Mob far = PerkTests.husk(ctx, 3, 5, 100);
		SunCombo.ignite(player);
		ctx.assertTrue(!sword.has(ModComponents.SUN_IGNITED), "not with an empty gauge");
		sword.set(ModComponents.SUN_CHARGE, SunCombo.CHARGE_FULL - 1);
		WeaponSwings.swing(player, 0, -1);
		ctx.runAfterDelay(SUN.pace, () -> {
			ctx.assertTrue(!hurt(far), "out of the bare blade's reach");
			ctx.assertTrue(SunCombo.charge(sword) == SunCombo.CHARGE_FULL, "full: " + SunCombo.charge(sword));
			SunCombo.ignite(player);
			ctx.assertTrue(sword.has(ModComponents.SUN_IGNITED) && SunCombo.charge(sword) == 0, "alight");
			ctx.assertTrue(!WeaponSwings.swing(player, 0, -1), "not while raising the sword");
		});
		int ready = SUN.pace + SunCombo.IGNITE_TICKS;
		ctx.runAfterDelay(ready, () -> {
			ctx.assertTrue(SunCombo.flaming(sword, ctx.getLevel().getGameTime()), "flames");
			ctx.assertTrue(WeaponSwings.swing(player, 0, -1), "swings again");
		});
		ctx.runAfterDelay(ready + SUN.blow + 2, () -> {
			ctx.assertTrue(hurt(far) && far.isOnFire(), "the flames reach farther: " + far.getHealth());
			ctx.assertTrue(SunCombo.charge(sword) == 0, "nothing fills the gauge while it burns");
		});
		ctx.runAfterDelay(SUN.pace + SunCombo.FLAME_AT + SunCombo.FLAME_TICKS + 2, () -> {
			ctx.assertTrue(!SunCombo.flaming(sword, ctx.getLevel().getGameTime()), "and go out");
			ctx.succeed();
		});
	}
}
