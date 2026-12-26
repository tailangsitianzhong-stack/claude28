package com.delversrealm.block;

import com.delversrealm.item.Infusion;
import com.delversrealm.item.InfusionMenu;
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

/** The table of a realm on which its shards or souls are poured into arms and armour ({@link InfusionMenu}). */
public class InfusionAltarBlock extends Block implements EntityBlock {
	public static final MapCodec<InfusionAltarBlock> CODEC = simpleCodec(properties -> new InfusionAltarBlock(Infusion.SUN, properties));
	/** Whether light is being poured: its mirrors turn to the bowl in the middle. */
	public static final BooleanProperty LIT = BlockStateProperties.LIT;
	/** The table and the bowl on it. */
	private static final VoxelShape SHAPE = Shapes.or(Block.box(0.0, 0.0, 0.0, 16.0, 9.25, 16.0), Block.box(5.3, 9.25, 5.3, 10.7, 12.5, 10.7));

	private final Infusion infusion;

	public InfusionAltarBlock(Infusion infusion, Properties properties) {
		super(properties);
		this.infusion = infusion;
		registerDefaultState(stateDefinition.any().setValue(LIT, false));
	}

	/** Makes the altar there shine for that many ticks from now. */
	public static void shine(ServerLevel level, BlockPos pos, int ticks) {
		if (level.getBlockEntity(pos) instanceof InfusionAltarBlockEntity altar) {
			altar.left = ticks;
			level.setBlockAndUpdate(pos, level.getBlockState(pos).setValue(LIT, true));
		}
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(LIT);
	}

	@Override
	protected RenderShape getRenderShape(BlockState state) {
		return infusion == Infusion.SUN ? RenderShape.INVISIBLE : RenderShape.MODEL; // the first is drawn by its block entity, the other waits for its model
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new InfusionAltarBlockEntity(pos, state);
	}

	@Override
	public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
		return type == ModBlocks.INFUSION_ALTAR_ENTITY ? (l, pos, s, altar) -> ((InfusionAltarBlockEntity) altar).tick(l, pos, s) : null;
	}

	@Override
	protected MapCodec<InfusionAltarBlock> codec() {
		return CODEC;
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return SHAPE;
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (!level.isClientSide()) {
			player.openMenu(new SimpleMenuProvider((id, inventory, p) -> new InfusionMenu(id, inventory, ContainerLevelAccess.create(level, pos), infusion),
					this.getName()));
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
		if (random.nextInt(state.getValue(LIT) ? 1 : 6) == 0) {
			level.addParticle(infusion == Infusion.SUN ? ParticleTypes.WAX_ON : ParticleTypes.SOUL_FIRE_FLAME, pos.getX() + 0.2 + random.nextDouble() * 0.6, pos.getY() + 0.9,
					pos.getZ() + 0.2 + random.nextDouble() * 0.6, 0.0, infusion == Infusion.SUN ? 0.3 : 0.02, 0.0);
		}
	}
}
