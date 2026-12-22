package com.delversrealm.test;

import com.delversrealm.block.ModBlocks;
import com.delversrealm.item.ModItems;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.fabricmc.fabric.api.tag.convention.v2.ConventionalBlockTags;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;

/** The ores of the new weapons. Whether they generate is checked by the client tests of their dimensions. */
public class OreTests {
	@GameTest
	public void thunderCrystal(GameTestHelper ctx) {
		ore(ctx, ModBlocks.THUNDER_CRYSTAL_ORE, ModItems.THUNDER_CRYSTAL, Items.IRON_PICKAXE, Items.STONE_PICKAXE);
	}

	@GameTest
	public void sunIron(GameTestHelper ctx) {
		ore(ctx, ModBlocks.SUN_IRON_ORE, ModItems.SUN_IRON, Items.DIAMOND_PICKAXE, Items.IRON_PICKAXE);
	}

	@GameTest
	public void umbralCrystal(GameTestHelper ctx) {
		ore(ctx, ModBlocks.UMBRAL_CRYSTAL_ORE, ModItems.UMBRAL_CRYSTAL, Items.DIAMOND_PICKAXE, Items.IRON_PICKAXE);
	}

	private static void ore(GameTestHelper ctx, Block block, Item material, Item enough, Item tooWeak) {
		var state = block.defaultBlockState();
		ctx.assertTrue(state.is(ConventionalBlockTags.ORES), "radar, vein miner and miners see it");
		ctx.assertTrue(new ItemStack(enough).isCorrectToolForDrops(state) && !new ItemStack(tooWeak).isCorrectToolForDrops(state), "needs the right pickaxe");
		ctx.assertTrue(new ItemStack(ModItems.DRILL_PICK_MK1).isCorrectToolForDrops(state), "the first drill is enough");
		var drops = Block.getDrops(state, ctx.getLevel(), ctx.absolutePos(BlockPos.ZERO), null, null, new ItemStack(enough));
		ctx.assertTrue(drops.size() == 1 && drops.get(0).is(material), "drops its material: " + drops);
		ctx.succeed();
	}
}
