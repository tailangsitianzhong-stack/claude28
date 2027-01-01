package com.babyoil;

import com.mojang.serialization.MapCodec;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InsideBlockEffectApplier;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Oil on the floor, no higher than a picture on it. Whoever stands in it slides: EntityMixin makes its friction count, not that of the floor. */
public final class PuddleBlock extends Block {
	public static final MapCodec<PuddleBlock> CODEC = simpleCodec(PuddleBlock::new);
	private static final VoxelShape SHAPE = Block.column(16, 0, 1);
	private static final Map<Direction, BooleanProperty> SIDES = Map.of(Direction.NORTH, BlockStateProperties.NORTH, Direction.EAST, BlockStateProperties.EAST, Direction.SOUTH, BlockStateProperties.SOUTH, Direction.WEST, BlockStateProperties.WEST);

	public PuddleBlock(BlockBehaviour.Properties properties) {
		super(properties);
		BlockState state = stateDefinition.any();
		for (BooleanProperty side : SIDES.values()) {
			state = state.setValue(side, false);
		}
		registerDefaultState(state);
	}

	@Override
	protected MapCodec<? extends Block> codec() {
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		SIDES.values().forEach(builder::add);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return SHAPE;
	}

	@Override
	protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
		return level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP);
	}

	@Override
	protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction direction, BlockPos neighbourPos, BlockState neighbour, RandomSource random) {
		if (!canSurvive(state, level, pos)) {
			return Blocks.AIR.defaultBlockState();
		}
		return SIDES.containsKey(direction) ? state.setValue(SIDES.get(direction), neighbour.is(this)) : state;
	}

	/** Where there is room for it. Grass and snow go under. */
	public static boolean pour(Level level, BlockPos pos) {
		BlockState there = level.getBlockState(pos), state = BabyOil.PUDDLE.defaultBlockState();
		if (there.is(BabyOil.PUDDLE) || !there.getFluidState().isEmpty() || !(there.isAir() || there.canBeReplaced()) || !state.canSurvive(level, pos)) {
			return false;
		}
		for (Map.Entry<Direction, BooleanProperty> side : SIDES.entrySet()) {
			state = state.setValue(side.getValue(), level.getBlockState(pos.relative(side.getKey())).is(BabyOil.PUDDLE));
		}
		return level.setBlock(pos, state, UPDATE_ALL);
	}

	@Override
	protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity, InsideBlockEffectApplier effects, boolean precise) {
		if (!level.isClientSide() && entity.tickCount % 12 == 0 && entity.onGround() && entity.getKnownMovement().horizontalDistanceSqr() > 0.02) {
			level.playSound(null, entity.getX(), entity.getY(), entity.getZ(), SoundEvents.HONEY_BLOCK_SLIDE, SoundSource.BLOCKS, 0.5F, 1.3F);
		}
	}
}
