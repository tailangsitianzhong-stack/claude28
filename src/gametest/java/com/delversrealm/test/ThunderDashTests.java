package com.delversrealm.test;

import static com.delversrealm.test.EquipmentTests.floor;

import com.delversrealm.companion.CompanionJob;
import net.minecraft.world.InteractionResult;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import com.delversrealm.item.ModItems;
import com.delversrealm.item.ThunderDash;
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
import net.minecraft.world.phys.Vec3;

/** The dash of the thunder sword at enemies out of reach. */
public class ThunderDashTests {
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
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.THUNDER_SWORD));
		player.doTick(); // the weapon counts from the next tick on
		return player;
	}

	private static Vec3 stand(GameTestHelper ctx, ServerPlayer player, int x, int z) {
		BlockPos abs = ctx.absolutePos(new BlockPos(x, 1, z));
		player.snapTo(abs.getX() + 0.5, abs.getY(), abs.getZ() + 0.5, 0.0f, 0.0f);
		return player.position();
	}

	private static boolean at(ServerPlayer player, Vec3 spot) {
		return player.position().distanceTo(spot) < 0.01;
	}

	@GameTest
	public void strikesAndComesBack(GameTestHelper ctx) {
		ServerPlayer player = fighter(ctx);
		Vec3 home = stand(ctx, player, 1, 1);
		Mob husk = PerkTests.husk(ctx, 5, 5, 100);
		ctx.assertTrue(ThunderDash.start(player, husk), "starts");
		ctx.assertTrue(!ThunderDash.start(player, husk), "not twice at once");
		ctx.assertTrue(husk.getHealth() == 100, "no damage before arriving");
		ctx.runAfterDelay(ThunderDash.BLINK + 2, () -> {
			ctx.assertTrue(!at(player, home) && player.distanceTo(husk) < 3.0, "beside the enemy, " + player.distanceTo(husk));
			ctx.assertTrue(ctx.getLevel().noCollision(player), "not inside a wall");
		});
		ctx.runAfterDelay(ThunderDash.END + 3, () -> {
			ctx.assertTrue(at(player, home), "back home");
			float dealt = 100 - husk.getHealth();
			ctx.assertTrue(dealt > 6, "a full blow, dealt " + dealt);
			ctx.assertTrue(!ThunderDash.isDashing(player), "over");
			ctx.assertTrue(player.getCooldowns().isOnCooldown(player.getMainHandItem()), "has to wait");
			ctx.assertTrue(!ThunderDash.start(player, husk), "not again so soon");
			for (int i = 0; i < ThunderDash.COOLDOWN; i++) {
				player.getCooldowns().tick();
			}
			ctx.assertTrue(ThunderDash.start(player, husk), "again after the wait");
			ctx.succeed();
		});
	}

	@GameTest
	public void onlyAtThoseInSight(GameTestHelper ctx) {
		ServerPlayer player = fighter(ctx);
		stand(ctx, player, 1, 1);
		LivingEntity cow = ctx.spawn(EntityType.COW, new BlockPos(5, 1, 5));
		ctx.assertTrue(ThunderDash.canDash(player, cow, ThunderDash.RANGE), "at animals as well");
		ctx.assertTrue(!ThunderDash.start(player, PerkTests.companion(ctx, player, CompanionJob.MINER, 1, 5, 4)), "not at companions");
		Mob husk = PerkTests.husk(ctx, 5, 1, 100);
		for (int y = 1; y < 6; y++) {
			for (int z = 1; z < 7; z++) {
				ctx.setBlock(3, y, z, Blocks.STONE);
			}
		}
		ctx.assertTrue(!ThunderDash.start(player, husk), "not through walls");
		for (int y = 1; y < 6; y++) {
			ctx.setBlock(3, y, 1, Blocks.AIR);
		}
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.UMBRAL_SCYTHE));
		ctx.assertTrue(!ThunderDash.start(player, husk), "not with other weapons");
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.THUNDER_SWORD));
		Vec3 here = player.position();
		player.snapTo(here.add(0.0, 20.0, 0.0));
		ctx.assertTrue(!ThunderDash.start(player, husk), "not that far");
		player.snapTo(here);
		ctx.assertTrue(ThunderDash.start(player, husk), "in sight and near enough");
		ctx.succeed();
	}

	@GameTest
	public void theUseKeyDashesAtWhomeverIsAimedAt(GameTestHelper ctx) {
		ServerPlayer player = fighter(ctx);
		stand(ctx, player, 1, 1);
		ItemStack sword = player.getMainHandItem();
		ctx.assertTrue(sword.use(ctx.getLevel(), player, InteractionHand.MAIN_HAND) == InteractionResult.PASS && !ThunderDash.isDashing(player), "nobody there");
		Mob husk = PerkTests.husk(ctx, 5, 5, 100);
		player.lookAt(EntityAnchorArgument.Anchor.EYES, husk.getBoundingBox().getCenter());
		ctx.assertTrue(sword.use(ctx.getLevel(), player, InteractionHand.MAIN_HAND).consumesAction() && ThunderDash.isDashing(player), "off to the one aimed at");
		ctx.succeed();
	}

	@GameTest
	public void notWithoutRoomToStand(GameTestHelper ctx) {
		ServerPlayer player = fighter(ctx);
		stand(ctx, player, 1, 1);
		Mob husk = PerkTests.husk(ctx, 5, 5, 100);
		for (int x = 1; x < 7; x++) { // windows to see through, too small to stand in
			for (int z = 1; z < 7; z++) {
				if ((x != 5 || z != 5) && (x > 2 || z > 2)) {
					ctx.setBlock(x, 1, z, Blocks.STONE);
					ctx.setBlock(x, 3, z, Blocks.STONE);
				}
			}
		}
		ctx.assertTrue(player.hasLineOfSight(husk), "in sight");
		ctx.assertTrue(!ThunderDash.start(player, husk), "nowhere to land");
		ctx.assertTrue(!player.getCooldowns().isOnCooldown(player.getMainHandItem()), "and so no wait");
		ctx.succeed();
	}

	@GameTest
	public void nothingHurtsOnTheWay(GameTestHelper ctx) {
		ServerPlayer player = fighter(ctx);
		stand(ctx, player, 1, 1);
		Mob husk = PerkTests.husk(ctx, 5, 5, 100);
		ctx.assertTrue(ThunderDash.start(player, husk), "starts");
		ctx.runAfterDelay(ThunderDash.BLOW, () -> {
			player.invulnerableTime = 0;
			player.hurtServer(ctx.getLevel(), ctx.getLevel().damageSources().mobAttack(husk), 5);
			ctx.assertTrue(player.getHealth() == player.getMaxHealth(), "safe while dashing");
		});
		ctx.runAfterDelay(ThunderDash.END + 3, () -> {
			player.invulnerableTime = 0;
			player.hurtServer(ctx.getLevel(), ctx.getLevel().damageSources().mobAttack(husk), 5);
			ctx.assertTrue(player.getHealth() < player.getMaxHealth(), "and not any longer");
			ctx.succeed();
		});
	}

	@GameTest(maxTicks = 100)
	public void countsTowardsTheLightning(GameTestHelper ctx) {
		ServerPlayer player = fighter(ctx);
		stand(ctx, player, 1, 1);
		Mob husk = PerkTests.husk(ctx, 5, 5, 200);
		Mob beside = PerkTests.husk(ctx, 6, 2, 50);
		dashes(ctx, player, husk, beside, 1);
	}

	private static void dashes(GameTestHelper ctx, ServerPlayer player, Mob target, Mob beside, int count) {
		ctx.assertTrue(ThunderDash.start(player, target), "dash " + count);
		ctx.runAfterDelay(ThunderDash.END + 2, () -> {
			player.getCooldowns().removeCooldown(player.getCooldowns().getCooldownGroup(player.getMainHandItem()));
			ctx.assertTrue(beside.getHealth() < 50 == count >= 4, "lightning with the fourth blow, " + count + ": " + beside.getHealth());
			if (count < 4) {
				dashes(ctx, player, target, beside, count + 1);
			} else {
				ctx.succeed();
			}
		});
	}

	@GameTest
	public void comesBackWhenTheEnemyIsGone(GameTestHelper ctx) {
		ServerPlayer player = fighter(ctx);
		Vec3 home = stand(ctx, player, 1, 1);
		Mob husk = PerkTests.husk(ctx, 5, 5, 100);
		ctx.assertTrue(ThunderDash.start(player, husk), "starts");
		ctx.runAfterDelay(ThunderDash.BLINK + 1, husk::discard);
		ctx.runAfterDelay(ThunderDash.END + 3, () -> {
			ctx.assertTrue(at(player, home) && !ThunderDash.isDashing(player), "back home");
			ctx.succeed();
		});
	}
}
