package com.delversrealm.test;

import static com.delversrealm.test.EquipmentTests.floor;

import com.delversrealm.companion.CompanionEntity;
import com.delversrealm.companion.CompanionJob;
import com.delversrealm.item.ModItems;
import com.delversrealm.item.SunCombo;
import com.delversrealm.storage.ModComponents;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;

/** The three blows of the sun greatsword, its gauge and its flames. */
public class SunComboTests {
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
	public void swingCutsAndBurnsWhatIsInFront(GameTestHelper ctx) {
		ServerPlayer player = fighter(ctx, 3);
		CompanionEntity friend = PerkTests.companion(ctx, player, CompanionJob.PRIEST, 1, 2, 5);
		Mob ahead = PerkTests.husk(ctx, 3, 5, 100);
		Mob beside = PerkTests.husk(ctx, 5, 4, 100);
		Mob behind = PerkTests.husk(ctx, 3, 1, 100);
		Mob cow = ctx.spawn(EntityType.COW, new BlockPos(4, 1, 5));
		cow.setNoAi(true);
		ctx.assertTrue(SunCombo.swing(player, 0, -1), "starts");
		ctx.assertTrue(!hurt(ahead), "nothing before the blade gets there");
		ctx.runAfterDelay(SunCombo.BLOWS[0] + 2, () -> {
			ctx.assertTrue(hurt(ahead) && hurt(beside) && ahead.isOnFire() && beside.isOnFire(), "cut and burning: " + ahead.getHealth() + " " + beside.getHealth());
			ctx.assertTrue(!hurt(behind), "not what is behind");
			ctx.assertTrue(cow.getHealth() == cow.getMaxHealth() && friend.getHealth() == friend.getMaxHealth(), "friends and cattle are spared");
			ctx.assertTrue(SunCombo.charge(player.getMainHandItem()) == 1, "one blow that landed");
			ctx.succeed();
		});
	}

	@GameTest(maxTicks = 100)
	public void blowsComeInOrder(GameTestHelper ctx) {
		ServerPlayer player = fighter(ctx, 3);
		ctx.assertTrue(!SunCombo.swing(player, 1, -1), "the combo starts with the first");
		ctx.assertTrue(SunCombo.swing(player, 0, -1), "first");
		ctx.assertTrue(!SunCombo.swing(player, 1, -1), "not before the first has ended");
		ctx.runAfterDelay(SunCombo.LENGTHS[0], () -> {
			ctx.assertTrue(!SunCombo.swing(player, 2, -1), "no leaping ahead");
			ctx.assertTrue(SunCombo.swing(player, 1, -1), "second");
		});
		ctx.runAfterDelay(SunCombo.LENGTHS[0] + SunCombo.LENGTHS[1], () -> ctx.assertTrue(SunCombo.swing(player, 2, -1), "third"));
		ctx.runAfterDelay(SunCombo.LENGTHS[0] + SunCombo.LENGTHS[1] + SunCombo.LENGTHS[2] + SunCombo.CHAIN + 3, () -> {
			ctx.assertTrue(!SunCombo.swing(player, 1, -1), "too long after to follow on");
			ctx.assertTrue(SunCombo.charge(player.getMainHandItem()) == 0, "blows into the air fill nothing");
			ctx.succeed();
		});
	}

	@GameTest(maxTicks = 100)
	public void slamStrikesAhead(GameTestHelper ctx) {
		ServerPlayer player = fighter(ctx, 2);
		Mob there = PerkTests.husk(ctx, 3, 5, 100);
		Mob further = PerkTests.husk(ctx, 5, 6, 100);
		Mob aside = PerkTests.husk(ctx, 6, 2, 100);
		SunCombo.swing(player, 0, -1);
		ctx.runAfterDelay(SunCombo.LENGTHS[0], () -> SunCombo.swing(player, 1, -1));
		ctx.runAfterDelay(SunCombo.LENGTHS[0] + SunCombo.LENGTHS[1], () -> {
			List.of(there, further, aside).forEach(m -> m.setHealth(100));
			ctx.assertTrue(SunCombo.swing(player, 2, -1), "slam");
		});
		ctx.runAfterDelay(SunCombo.LENGTHS[0] + SunCombo.LENGTHS[1] + SunCombo.BLOWS[2] + 2, () -> {
			ctx.assertTrue(hurt(there) && hurt(further), "where the blade comes down: " + there.getHealth() + " " + further.getHealth());
			ctx.assertTrue(!hurt(aside), "not beside the player");
			ctx.assertTrue(100 - further.getHealth() > 8, "with full force: " + (100 - further.getHealth()));
			ctx.succeed();
		});
	}

	@GameTest(maxTicks = 200)
	public void fullGaugeSetsTheSwordAlight(GameTestHelper ctx) {
		ServerPlayer player = fighter(ctx, 1);
		ItemStack sword = player.getMainHandItem();
		Mob near = PerkTests.husk(ctx, 3, 3, 200);
		Mob far = PerkTests.husk(ctx, 3, 5, 100);
		sword.use(ctx.getLevel(), player, InteractionHand.MAIN_HAND);
		ctx.assertTrue(!sword.has(ModComponents.SUN_IGNITED), "not with an empty gauge");
		sword.set(ModComponents.SUN_CHARGE, SunCombo.CHARGE_FULL - 1);
		SunCombo.swing(player, 0, -1);
		ctx.runAfterDelay(SunCombo.LENGTHS[0], () -> {
			ctx.assertTrue(!hurt(far), "out of the bare blade's reach");
			ctx.assertTrue(SunCombo.charge(sword) == SunCombo.CHARGE_FULL, "full: " + SunCombo.charge(sword));
			sword.use(ctx.getLevel(), player, InteractionHand.MAIN_HAND);
			ctx.assertTrue(sword.has(ModComponents.SUN_IGNITED) && SunCombo.charge(sword) == 0, "alight");
			ctx.assertTrue(!SunCombo.swing(player, 0, -1), "not while raising the sword");
		});
		int ready = SunCombo.LENGTHS[0] + SunCombo.IGNITE_TICKS;
		ctx.runAfterDelay(ready, () -> {
			ctx.assertTrue(SunCombo.flaming(sword, ctx.getLevel().getGameTime()), "flames");
			ctx.assertTrue(SunCombo.swing(player, 0, -1), "swings again");
		});
		ctx.runAfterDelay(ready + SunCombo.BLOWS[0] + 2, () -> {
			ctx.assertTrue(hurt(far) && far.isOnFire(), "the flames reach farther: " + far.getHealth());
			ctx.assertTrue(SunCombo.charge(sword) == 0, "nothing fills the gauge while it burns");
		});
		ctx.runAfterDelay(SunCombo.LENGTHS[0] + SunCombo.FLAME_AT + SunCombo.FLAME_TICKS + 2, () -> {
			ctx.assertTrue(!SunCombo.flaming(sword, ctx.getLevel().getGameTime()), "and go out");
			ctx.succeed();
		});
	}

	@GameTest(maxTicks = 100)
	public void calmNeutralsAreStruckOnlyOnPurpose(GameTestHelper ctx) {
		ServerPlayer player = fighter(ctx, 3);
		Mob calm = ctx.spawn(EntityType.ZOMBIFIED_PIGLIN, new BlockPos(3, 1, 5));
		calm.setNoAi(true);
		SunCombo.swing(player, 0, -1);
		ctx.runAfterDelay(SunCombo.LENGTHS[0], () -> {
			ctx.assertTrue(!hurt(calm), "left in peace");
			SunCombo.swing(player, 1, calm.getId());
		});
		ctx.runAfterDelay(SunCombo.LENGTHS[0] + SunCombo.BLOWS[1] + 2, () -> {
			ctx.assertTrue(hurt(calm), "struck when aimed at");
			ctx.succeed();
		});
	}
}
