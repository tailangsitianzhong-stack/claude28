package com.delversrealm.block;

import com.delversrealm.item.SunAltarMenu;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.network.chat.Component;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** The table on which sun shards are poured into arms and armour ({@link SunAltarMenu}). */
public class SunAltarBlock extends Block implements EntityBlock {
	public static final MapCodec<SunAltarBlock> CODEC = simpleCodec(SunAltarBlock::new);
	/** Whether light is being poured: its mirrors turn to the bowl in the middle. */
	public static final BooleanProperty LIT = BlockStateProperties.LIT;
	/** The table and the bowl on it. */
	private static final VoxelShape SHAPE = Shapes.or(Block.box(0.0, 0.0, 0.0, 16.0, 9.25, 16.0), Block.box(5.3, 9.25, 5.3, 10.7, 12.5, 10.7));

	public SunAltarBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(LIT, false));
	}

	/** Makes the altar there shine for that many ticks from now. */
	public static void shine(ServerLevel level, BlockPos pos, int ticks) {
		if (level.getBlockEntity(pos) instanceof SunAltarBlockEntity altar) {
			altar.left = ticks;
			level.setBlockAndUpdate(pos, level.getBlockState(pos).setValue(LIT, true));
		}
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(LIT);
	}

	/** Its block entity draws all of it. */
	@Override
	protected RenderShape getRenderShape(BlockState state) {
		return RenderShape.INVISIBLE;
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new SunAltarBlockEntity(pos, state);
	}

	@Override
	public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
		return type == ModBlocks.SUN_ALTAR_ENTITY ? (l, pos, s, altar) -> ((SunAltarBlockEntity) altar).tick(l, pos, s) : null;
	}

	@Override
	protected MapCodec<SunAltarBlock> codec() {
		return CODEC;
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return SHAPE;
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (!level.isClientSide()) {
			player.openMenu(new SimpleMenuProvider((id, inventory, p) -> new SunAltarMenu(id, inventory, ContainerLevelAccess.create(level, pos)),
					Component.translatable("block.delversrealm.sun_altar")));
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
		if (random.nextInt(state.getValue(LIT) ? 1 : 6) == 0) {
			level.addParticle(ParticleTypes.WAX_ON, pos.getX() + 0.2 + random.nextDouble() * 0.6, pos.getY() + 0.9,
					pos.getZ() + 0.2 + random.nextDouble() * 0.6, 0.0, 0.3, 0.0);
		}
	}
}
