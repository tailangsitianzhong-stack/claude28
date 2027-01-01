package com.twist;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** A bottle as a block, and as a thin item. How it looks is made by tools/oil.py. */
public final class Oil extends HorizontalDirectionalBlock {
	private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks("twist");
	private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems("twist");
	public static final DeferredBlock<Oil> BLOCK = BLOCKS.registerBlock("baby_oil", Oil::new, p -> p.strength(0.3f).noOcclusion().sound(SoundType.GLASS));
	/** What a golem holds. */
	public static final DeferredBlock<Oil> THIN = BLOCKS.registerBlock("baby_oil_thin", Oil::new, p -> p.noOcclusion());
	public static final DeferredItem<BlockItem> ITEM = ITEMS.registerSimpleBlockItem(BLOCK);
	private static final VoxelShape SHAPE = box(4, 0, 4, 12, 16, 12);

	private Oil(BlockBehaviour.Properties how) {
		super(how);
		registerDefaultState(defaultBlockState().setValue(FACING, Direction.SOUTH));
	}

	static void register(IEventBus mod) {
		BLOCKS.register(mod);
		ITEMS.register(mod);
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return SHAPE;
	}
}
