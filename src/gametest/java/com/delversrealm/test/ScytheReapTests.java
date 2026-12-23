package com.delversrealm.test;

import static com.delversrealm.test.EquipmentTests.floor;

import com.delversrealm.companion.CompanionEntity;
import com.delversrealm.companion.CompanionJob;
import com.delversrealm.item.WeaponSwings;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.world.phys.Vec3;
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

/** The cut that the umbral scythe sends flying. */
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
	public void cutFliesThroughEverybodyButFriends(GameTestHelper ctx) {
		ServerPlayer player = fighter(ctx);
		Mob first = PerkTests.husk(ctx, 2, 3, 100);
		Mob second = PerkTests.husk(ctx, 2, 6, 100);
		Mob aside = PerkTests.husk(ctx, 4, 4, 100);
		Mob outside = PerkTests.husk(ctx, 6, 4, 100);
		Mob cow = ctx.spawn(EntityType.COW, new BlockPos(2, 1, 4));
		cow.setNoAi(true);
		CompanionEntity friend = PerkTests.companion(ctx, player, CompanionJob.PRIEST, 1, 2, 5);
		ctx.assertTrue(ScytheReap.reap(player), "reaps");
		ctx.assertTrue(!ScytheReap.reap(player), "not again at once");
		ctx.runAfterDelay(2, () -> ctx.assertTrue(lost(first) == 0, "nothing before the blade sweeps past"));
		ctx.runAfterDelay(PASSED, () -> {
			ctx.assertTrue(lost(first) > 4 && lost(second) > 4 && lost(first) < 8, "both in the way, with a share of the blow: " + lost(first) + " " + lost(second));
			ctx.assertTrue(lost(aside) > 4 && lost(outside) == 0, "five blocks wide, no more: " + lost(aside) + " " + lost(outside));
			ctx.assertTrue(cow.getHealth() < cow.getMaxHealth() && friend.getHealth() == friend.getMaxHealth(), "cattle too, but no friends");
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
		ScytheReap.reap(player);
		ctx.runAfterDelay(PASSED, () -> {
			ctx.assertTrue(lost(before) > 0 && lost(behind) == 0, "up to the wall: " + lost(before) + " " + lost(behind));
			ctx.succeed();
		});
	}

	@GameTest(maxTicks = 100)
	public void cutGoesWhereThePlayerAims(GameTestHelper ctx) {
		ServerPlayer player = fighter(ctx);
		Mob low = PerkTests.husk(ctx, 2, 6, 100);
		Mob high = PerkTests.husk(ctx, 2, 6, 100);
		Vec3 up = ctx.absoluteVec(new Vec3(2.5, 4.5, 6.5));
		high.snapTo(up.x, up.y, up.z);
		high.setNoGravity(true);
		player.lookAt(EntityAnchorArgument.Anchor.EYES, high.getBoundingBox().getCenter());
		ctx.assertTrue(ScytheReap.reap(player), "reaps");
		ctx.runAfterDelay(PASSED, () -> {
			ctx.assertTrue(lost(high) > 4 && lost(low) == 0, "up there and not below: " + lost(high) + " " + lost(low));
			for (int i = 0; i < ScytheReap.COOLDOWN; i++) {
				player.getCooldowns().tick();
			}
			high.discard();
			Vec3 above = ctx.absoluteVec(new Vec3(2.5, 4.5, 1.5));
			player.snapTo(above.x, above.y, above.z);
			player.lookAt(EntityAnchorArgument.Anchor.EYES, low.getBoundingBox().getCenter());
			ctx.assertTrue(ScytheReap.reap(player), "again");
		});
		ctx.runAfterDelay(2 * PASSED, () -> {
			ctx.assertTrue(lost(low) > 4, "down from above: " + lost(low));
			ctx.succeed();
		});
	}

	@GameTest(maxTicks = 100)
	public void oneCutASecondWithTheUseKey(GameTestHelper ctx) {
		ServerPlayer player = fighter(ctx);
		Mob target = PerkTests.husk(ctx, 2, 6, 100);
		ctx.assertTrue(player.getMainHandItem().use(ctx.getLevel(), player, InteractionHand.MAIN_HAND).consumesAction(), "used");
		ctx.assertTrue(player.getCooldowns().isOnCooldown(player.getMainHandItem()) && !ScytheReap.reap(player), "has to wait");
		for (int i = 0; i < ScytheReap.COOLDOWN; i++) {
			player.getCooldowns().tick();
		}
		ctx.assertTrue(!player.getCooldowns().isOnCooldown(player.getMainHandItem()), "for a second");
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.THUNDER_SWORD));
		ctx.assertTrue(!ScytheReap.reap(player), "not with another weapon");
		ctx.runAfterDelay(PASSED, () -> {
			ctx.assertTrue(lost(target) == 0, "nor when it is changed before the blade sweeps past");
			ctx.succeed();
		});
	}

	@GameTest(maxTicks = 100)
	public void sweepStrikesThoseInReach(GameTestHelper ctx) {
		ServerPlayer player = fighter(ctx);
		Mob near = PerkTests.husk(ctx, 2, 4, 100);
		Mob beside = PerkTests.husk(ctx, 4, 3, 100);
		Mob far = PerkTests.husk(ctx, 2, 6, 100);
		ctx.assertTrue(WeaponSwings.swing(player, 0, -1), "sweeps");
		ctx.runAfterDelay(PASSED, () -> {
			ctx.assertTrue(lost(near) > 7 && lost(beside) > 3, "both: " + lost(near) + " " + lost(beside));
			ctx.assertTrue(lost(far) == 0, "nothing flies on: " + lost(far));
			ctx.succeed();
		});
	}

	@GameTest(maxTicks = 100)
	public void killsByTheCutHeal(GameTestHelper ctx) {
		ServerPlayer player = fighter(ctx);
		player.getFoodData().setFoodLevel(10); // no natural healing
		player.setHealth(10.0f);
		Mob weak = PerkTests.husk(ctx, 2, 5, 3);
		ScytheReap.reap(player);
		ctx.runAfterDelay(PASSED, () -> {
			ctx.assertTrue(!weak.isAlive() && player.getHealth() == 10.0f + RealmWeapons.REAP_HEALING, "healed: " + player.getHealth());
			ctx.succeed();
		});
	}
}
