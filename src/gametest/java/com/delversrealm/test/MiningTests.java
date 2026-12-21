package com.delversrealm.test;

import com.delversrealm.item.ModItems;
import com.delversrealm.mining.VeinMiner;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

public class MiningTests {
	private static final int WALL_Z = 4;
	private static final BlockPos CENTER = new BlockPos(4, 4, WALL_Z);

	/** Fills a 7x7 wall of the given block around CENTER (relative coords). */
	private static void buildWall(GameTestHelper ctx, Block block) {
		for (int x = 1; x <= 7; x++) {
			for (int y = 1; y <= 7; y++) {
				ctx.setBlock(x, y, WALL_Z, block);
			}
		}
	}

	/** The mock player starts in creative mode, which bulk-break features deliberately skip. */
	private static ServerPlayer survivalPlayer(GameTestHelper ctx) {
		ServerPlayer player = ctx.makeMockServerPlayerInLevel();
		player.setGameMode(GameType.SURVIVAL);
		return player;
	}

	/** A survival mock player standing south of the wall, looking at CENTER. */
	private static ServerPlayer playerFacingWall(GameTestHelper ctx, Item held) {
		ServerPlayer player = survivalPlayer(ctx);
		BlockPos abs = ctx.absolutePos(CENTER);
		double eyeHeight = player.getEyeHeight();
		player.snapTo(abs.getX() + 0.5, abs.getY() + 0.5 - eyeHeight, abs.getZ() - 2.5, 0.0f, 0.0f); // yRot 0 looks toward +Z
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(held));
		return player;
	}

	/** Counts remaining blocks of the given type inside the square of half-width r around CENTER. */
	private static int remaining(GameTestHelper ctx, Block block, int r) {
		int n = 0;
		for (int dx = -r; dx <= r; dx++) {
			for (int dy = -r; dy <= r; dy++) {
				if (ctx.getBlockState(CENTER.offset(dx, dy, 0)).is(block)) {
					n++;
				}
			}
		}
		return n;
	}

	private static void breakCenter(GameTestHelper ctx, ServerPlayer player) {
		boolean ok = player.gameMode.destroyBlock(ctx.absolutePos(CENTER));
		ctx.assertTrue(ok, "destroyBlock returned false for the centre block");
	}

	@GameTest
	public void drillMk1Mines3x3(GameTestHelper ctx) {
		buildWall(ctx, Blocks.STONE);
		ServerPlayer player = playerFacingWall(ctx, ModItems.DRILL_PICK_MK1);
		breakCenter(ctx, player);
		ctx.assertTrue(remaining(ctx, Blocks.STONE, 1) == 0, "3x3 area should be cleared, left: " + remaining(ctx, Blocks.STONE, 1));
		ctx.assertTrue(remaining(ctx, Blocks.STONE, 3) == 49 - 9, "blocks outside 3x3 must be untouched, left: " + remaining(ctx, Blocks.STONE, 3));
		ctx.succeed();
	}

	@GameTest
	public void drillMk2Mines5x5(GameTestHelper ctx) {
		buildWall(ctx, Blocks.STONE);
		ServerPlayer player = playerFacingWall(ctx, ModItems.DRILL_PICK_MK2);
		breakCenter(ctx, player);
		ctx.assertTrue(remaining(ctx, Blocks.STONE, 2) == 0, "5x5 area should be cleared, left: " + remaining(ctx, Blocks.STONE, 2));
		ctx.assertTrue(remaining(ctx, Blocks.STONE, 3) == 49 - 25, "blocks outside 5x5 must be untouched, left: " + remaining(ctx, Blocks.STONE, 3));
		ctx.succeed();
	}

	@GameTest
	public void drillMk3Mines7x7(GameTestHelper ctx) {
		buildWall(ctx, Blocks.STONE);
		ServerPlayer player = playerFacingWall(ctx, ModItems.DRILL_PICK_MK3);
		breakCenter(ctx, player);
		ctx.assertTrue(remaining(ctx, Blocks.STONE, 3) == 0, "7x7 area should be cleared, left: " + remaining(ctx, Blocks.STONE, 3));
		ctx.succeed();
	}

	@GameTest
	public void drillMinesDirtAndLogsToo(GameTestHelper ctx) {
		// Drill is pickaxe + shovel + axe: mixed materials in one sweep.
		buildWall(ctx, Blocks.STONE);
		ctx.setBlock(CENTER.offset(1, 0, 0), Blocks.DIRT);
		ctx.setBlock(CENTER.offset(-1, 0, 0), Blocks.OAK_LOG);
		ServerPlayer player = playerFacingWall(ctx, ModItems.DRILL_PICK_MK1);
		breakCenter(ctx, player);
		ctx.assertBlockNotPresent(Blocks.DIRT, CENTER.offset(1, 0, 0));
		ctx.assertBlockNotPresent(Blocks.OAK_LOG, CENTER.offset(-1, 0, 0));
		ctx.succeed();
	}

	@GameTest
	public void drillLeavesBedrockAndChestsAlone(GameTestHelper ctx) {
		buildWall(ctx, Blocks.STONE);
		ctx.setBlock(CENTER.offset(1, 0, 0), Blocks.BEDROCK);
		ctx.setBlock(CENTER.offset(-1, 0, 0), Blocks.CHEST);
		ServerPlayer player = playerFacingWall(ctx, ModItems.DRILL_PICK_MK1);
		breakCenter(ctx, player);
		ctx.assertBlockPresent(Blocks.BEDROCK, CENTER.offset(1, 0, 0));
		ctx.assertBlockPresent(Blocks.CHEST, CENTER.offset(-1, 0, 0));
		ctx.succeed();
	}

	@GameTest
	public void normalPickaxeBreaksOnlyOneBlock(GameTestHelper ctx) {
		buildWall(ctx, Blocks.STONE);
		ServerPlayer player = playerFacingWall(ctx, Items.DIAMOND_PICKAXE);
		breakCenter(ctx, player);
		ctx.assertTrue(remaining(ctx, Blocks.STONE, 1) == 8, "only the centre block should break, left: " + remaining(ctx, Blocks.STONE, 1));
		ctx.succeed();
	}

	@GameTest
	public void drillDoesNotBreakOnLastDurability(GameTestHelper ctx) {
		buildWall(ctx, Blocks.STONE);
		ServerPlayer player = playerFacingWall(ctx, ModItems.DRILL_PICK_MK3);
		ItemStack drill = player.getMainHandItem();
		drill.setDamageValue(drill.getMaxDamage() - 5);
		breakCenter(ctx, player);
		ctx.assertTrue(!player.getMainHandItem().isEmpty(), "drill must survive a sweep that exceeds its durability; stoneLeft=" + remaining(ctx, Blocks.STONE, 3) + " damage=" + drill.getDamageValue() + "/" + drill.getMaxDamage());
		ctx.assertTrue(remaining(ctx, Blocks.STONE, 3) > 0, "sweep should stop early when durability runs low");
		ctx.succeed();
	}

	@GameTest
	public void veinMinerBreaksConnectedCoalOre(GameTestHelper ctx) {
		for (int i = 0; i < 6; i++) {
			ctx.setBlock(2 + i, 2, 4, Blocks.COAL_ORE);
		}
		ctx.setBlock(2, 2, 6, Blocks.COAL_ORE); // disconnected, must survive
		ServerPlayer player = survivalPlayer(ctx);
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_PICKAXE));
		VeinMiner.setEnabled(player, true);
		boolean ok = player.gameMode.destroyBlock(ctx.absolutePos(new BlockPos(2, 2, 4)));
		ctx.assertTrue(ok, "destroyBlock returned false");
		for (int i = 0; i < 6; i++) {
			ctx.assertBlockNotPresent(Blocks.COAL_ORE, 2 + i, 2, 4);
		}
		ctx.assertBlockPresent(Blocks.COAL_ORE, 2, 2, 6);
		ctx.succeed();
	}

	@GameTest
	public void veinMinerOffBreaksSingleBlock(GameTestHelper ctx) {
		for (int i = 0; i < 3; i++) {
			ctx.setBlock(2 + i, 2, 4, Blocks.COAL_ORE);
		}
		ServerPlayer player = survivalPlayer(ctx);
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_PICKAXE));
		player.gameMode.destroyBlock(ctx.absolutePos(new BlockPos(2, 2, 4)));
		ctx.assertBlockPresent(Blocks.COAL_ORE, 3, 2, 4);
		ctx.assertBlockPresent(Blocks.COAL_ORE, 4, 2, 4);
		ctx.succeed();
	}

	@GameTest
	public void veinMinerNeedsCorrectTool(GameTestHelper ctx) {
		for (int i = 0; i < 3; i++) {
			ctx.setBlock(2 + i, 2, 4, Blocks.DIAMOND_ORE);
		}
		ServerPlayer player = survivalPlayer(ctx);
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STONE_PICKAXE)); // too weak for diamond
		VeinMiner.setEnabled(player, true);
		player.gameMode.destroyBlock(ctx.absolutePos(new BlockPos(2, 2, 4)));
		ctx.assertBlockPresent(Blocks.DIAMOND_ORE, 3, 2, 4);
		ctx.succeed();
	}
}
