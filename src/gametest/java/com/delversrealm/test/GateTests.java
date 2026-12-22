package com.delversrealm.test;

import com.delversrealm.block.CrystalGateBlock;
import com.delversrealm.block.ModBlocks;
import com.delversrealm.companion.CompanionEntity;
import com.delversrealm.companion.CompanionJob;
import com.delversrealm.companion.CompanionContracts;
import com.delversrealm.item.ModItems;
import com.delversrealm.world.RealmGate;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.fabricmc.fabric.api.tag.convention.v2.ConventionalBlockTags;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** Phase 3-1: the crystal gate frame and key. The journey itself is tested in client/CavernsClientTest (needs the real dimension). */
public class GateTests {
	/** Lower opening block with the smallest coordinate. */
	private static final BlockPos CORNER = new BlockPos(3, 2, 3);

	private static void frame(GameTestHelper ctx, Direction.Axis axis, boolean corners) {
		for (int w = -1; w <= 2; w++) {
			for (int h = -1; h <= 3; h++) {
				boolean side = w == -1 || w == 2;
				boolean cap = h == -1 || h == 3;
				if ((side || cap) && (corners || !(side && cap))) {
					ctx.setBlock(CORNER.relative(axis, w).above(h), Blocks.AMETHYST_BLOCK);
				}
			}
		}
	}

	private static int gateBlocks(GameTestHelper ctx) {
		int n = 0;
		for (BlockPos pos : BlockPos.betweenClosed(0, 0, 0, 7, 7, 7)) {
			n += ctx.getBlockState(pos).is(ModBlocks.CRYSTAL_GATE) ? 1 : 0;
		}
		return n;
	}

	private static InteractionResult useKey(GameTestHelper ctx, BlockPos frame, Direction face) {
		ServerPlayer player = ctx.makeMockServerPlayerInLevel();
		player.setGameMode(GameType.SURVIVAL);
		ItemStack key = new ItemStack(ModItems.CRYSTAL_KEY);
		player.setItemInHand(InteractionHand.MAIN_HAND, key);
		BlockPos abs = ctx.absolutePos(frame);
		InteractionResult result = key.useOn(new UseOnContext(ctx.getLevel(), player, InteractionHand.MAIN_HAND, key,
				new BlockHitResult(Vec3.atCenterOf(abs), face, abs, false)));
		ctx.assertTrue(player.getMainHandItem().is(ModItems.CRYSTAL_KEY), "the key is never used up");
		return result;
	}

	@GameTest
	public void keyOpensAFrameWithoutCorners(GameTestHelper ctx) {
		frame(ctx, Direction.Axis.X, false);
		ctx.assertTrue(useKey(ctx, CORNER.below(), Direction.UP) == InteractionResult.SUCCESS, "opens");
		ctx.assertTrue(gateBlocks(ctx) == 6, "six gate blocks, got " + gateBlocks(ctx));
		ctx.assertTrue(ctx.getBlockState(CORNER).getValue(CrystalGateBlock.AXIS) == Direction.Axis.X, "along the frame");
		ctx.succeed();
	}

	@GameTest
	public void keyWorksFromTheOutsideFaceAndOnBothAxes(GameTestHelper ctx) {
		frame(ctx, Direction.Axis.Z, true);
		// the outer front face of a side pillar
		ctx.assertTrue(useKey(ctx, CORNER.relative(Direction.Axis.Z, -1).above(), Direction.WEST) == InteractionResult.SUCCESS, "opens from the front");
		ctx.assertTrue(gateBlocks(ctx) == 6 && ctx.getBlockState(CORNER).getValue(CrystalGateBlock.AXIS) == Direction.Axis.Z, "z gate");
		ctx.succeed();
	}

	@GameTest
	public void incompleteOrBlockedFramesStayShut(GameTestHelper ctx) {
		frame(ctx, Direction.Axis.X, true);
		ctx.setBlock(CORNER.above(3), Blocks.STONE);
		ctx.assertTrue(useKey(ctx, CORNER.below(), Direction.UP) == InteractionResult.FAIL, "a missing frame block");
		ctx.setBlock(CORNER.above(3), Blocks.AMETHYST_BLOCK);
		ctx.setBlock(CORNER.above(1), Blocks.TORCH);
		ctx.assertTrue(useKey(ctx, CORNER.below(), Direction.UP) == InteractionResult.FAIL, "something in the opening");
		ctx.assertTrue(gateBlocks(ctx) == 0, "no gate blocks");
		ctx.succeed();
	}

	@GameTest
	public void breakingTheFrameClosesTheGate(GameTestHelper ctx) {
		frame(ctx, Direction.Axis.X, true);
		RealmGate.CRYSTAL.open(ctx.getLevel(), ctx.absolutePos(CORNER));
		ctx.assertTrue(gateBlocks(ctx) == 6, "open");
		ctx.setBlock(CORNER.relative(Direction.Axis.X, -1), Blocks.AIR);
		ctx.succeedWhen(() -> ctx.assertTrue(gateBlocks(ctx) == 0, "the whole gate closes, left " + gateBlocks(ctx)));
	}

	@GameTest
	public void openGatesAreFoundAgain(GameTestHelper ctx) {
		frame(ctx, Direction.Axis.X, true);
		BlockPos abs = ctx.absolutePos(CORNER);
		RealmGate.CRYSTAL.open(ctx.getLevel(), abs);
		var found = RealmGate.CRYSTAL.findGate(ctx.getLevel(), abs.offset(2, 10, 1));
		ctx.assertTrue(found.isPresent() && found.get().corner().equals(abs), "found " + found + " expected " + abs);
		ctx.succeed();
	}

	@GameTest
	public void companionsDoNotEnterPortalsAlone(GameTestHelper ctx) {
		ServerPlayer player = ctx.makeMockServerPlayerInLevel();
		CompanionEntity c = CompanionContracts.recruit(ctx.getLevel(), player, Vec3.atBottomCenterOf(ctx.absolutePos(CORNER)), CompanionJob.WARRIOR);
		ctx.assertTrue(!c.canUsePortal(false) && !c.canUsePortal(true), "only their owner takes them through");
		ctx.succeed();
	}

	@GameTest
	public void manaCrystalOreCountsAsOreAndDropsCrystals(GameTestHelper ctx) {
		var ore = ModBlocks.MANA_CRYSTAL_ORE.defaultBlockState();
		ctx.assertTrue(ore.is(ConventionalBlockTags.ORES), "radar, vein miner and miners see it");
		ctx.assertTrue(new ItemStack(Items.IRON_PICKAXE).isCorrectToolForDrops(ore) && !new ItemStack(Items.STONE_PICKAXE).isCorrectToolForDrops(ore), "needs iron");
		List<ItemStack> drops = Block.getDrops(ore, ctx.getLevel(), ctx.absolutePos(CORNER), null, null, new ItemStack(Items.IRON_PICKAXE));
		ctx.assertTrue(drops.size() == 1 && drops.get(0).is(ModItems.MANA_CRYSTAL), "drops a mana crystal: " + drops);
		drops = Block.getDrops(ModBlocks.AZURE_CLUSTER.defaultBlockState(), ctx.getLevel(), ctx.absolutePos(CORNER), null, null, new ItemStack(Items.IRON_PICKAXE));
		ctx.assertTrue(drops.size() == 1 && drops.get(0).is(ModBlocks.AZURE_CLUSTER.asItem()), "clusters drop themselves: " + drops);
		ctx.succeed();
	}
}
