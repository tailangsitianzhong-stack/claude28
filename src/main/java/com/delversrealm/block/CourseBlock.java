package com.delversrealm.block;

import com.delversrealm.dungeon.CourseWork;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InsideBlockEffectApplier;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Blocks of the ways over the chasms under the Forgotten Ruins (see {@link com.delversrealm.dungeon.Course}). None has an item. */
public abstract class CourseBlock extends Block {
	protected CourseBlock(BlockBehaviour.Properties properties) {
		super(properties);
	}

	@Override
	protected ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state, boolean includeData) {
		return ItemStack.EMPTY;
	}

	/** Part of a stone that does not stay. When it comes and goes is seen to by {@link com.delversrealm.dungeon.CourseWorks}. */
	public static class Stone extends CourseBlock {
		public static final MapCodec<Stone> CODEC = simpleCodec(Stone::new);
		/** {@link CourseWork#SOLID}, {@link CourseWork#FADING} or {@link CourseWork#GONE}. */
		public static final IntegerProperty PHASE = IntegerProperty.create("phase", 0, 2);
		/** A plate of the clock tower, a cracked slab of the gallery of the trial, a plank of the gallery of mirages. */
		public static final IntegerProperty LOOK = IntegerProperty.create("look", 0, 2);
		private static final VoxelShape PLATE = Block.box(0.0, 8.0, 0.0, 16.0, 16.0, 16.0);

		public Stone(BlockBehaviour.Properties properties) {
			super(properties);
			this.registerDefaultState(this.stateDefinition.any().setValue(PHASE, 0).setValue(LOOK, 0));
		}

		@Override
		public MapCodec<Stone> codec() {
			return CODEC;
		}

		@Override
		protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
			builder.add(PHASE, LOOK);
		}

		@Override
		protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
			return state.getValue(PHASE) == CourseWork.GONE ? Shapes.empty() : state.getValue(LOOK) == 1 ? Shapes.block() : PLATE;
		}
	}

	/** Throws up whoever steps on it, unless they sneak. */
	public static class Pad extends CourseBlock {
		public static final MapCodec<Pad> CODEC = simpleCodec(Pad::new);

		public Pad(BlockBehaviour.Properties properties) {
			super(properties);
		}

		@Override
		public MapCodec<Pad> codec() {
			return CODEC;
		}

		/** Also called by the client for its own player, whose movement it decides. */
		@Override
		public void stepOn(Level level, BlockPos pos, BlockState state, Entity entity) {
			if (!(entity instanceof LivingEntity) || entity.isSteppingCarefully() || entity instanceof Player player && player.getAbilities().flying) {
				return;
			}
			Vec3 speed = entity.getDeltaMovement();
			entity.setDeltaMovement(speed.x, CourseWork.PAD_SPEED, speed.z);
			level.playSound(entity, pos, SoundEvents.SLIME_BLOCK_FALL, SoundSource.BLOCKS, 1.0f, 1.5f);
		}

		@Override
		public void fallOn(Level level, BlockState state, BlockPos pos, Entity entity, double distance) {}
	}

	/** Air that rises. The blocks themselves cannot be seen; what one sees are the works' particles. */
	public static class Draft extends CourseBlock {
		public static final MapCodec<Draft> CODEC = simpleCodec(Draft::new);

		public Draft(BlockBehaviour.Properties properties) {
			super(properties);
		}

		@Override
		public MapCodec<Draft> codec() {
			return CODEC;
		}

		@Override
		protected RenderShape getRenderShape(BlockState state) {
			return RenderShape.INVISIBLE;
		}

		@Override
		protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
			return Shapes.empty();
		}

		/** Also called by the client for its own player. Called for every block somebody is in, but may lift only once a tick. */
		@Override
		protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity, InsideBlockEffectApplier effects, boolean inside) {
			if (!(entity instanceof Player player) || player.isSpectator() || player.getAbilities().flying || !pos.equals(first(level, entity))) {
				return;
			}
			Vec3 speed = entity.getDeltaMovement();
			entity.setDeltaMovement(speed.x, Math.max(speed.y, Math.min(speed.y + CourseWork.DRAFT_LIFTS, CourseWork.DRAFT_FASTEST)), speed.z);
			entity.resetFallDistance();
		}

		private BlockPos first(Level level, Entity entity) {
			for (BlockPos at : BlockPos.betweenClosed(entity.getBoundingBox().deflate(1.0E-5))) {
				if (level.getBlockState(at).is(this)) {
					return at;
				}
			}
			return null;
		}
	}

	/** The body and the light of a stele at a checkpoint, whose model is drawn by {@link com.delversrealm.dungeon.WaypointStele}. */
	public static class Stele extends CourseBlock {
		public static final MapCodec<Stele> CODEC = simpleCodec(Stele::new);
		private static final VoxelShape BODY = Block.box(2.0, 0.0, 2.0, 14.0, 22.0, 14.0);

		public Stele(BlockBehaviour.Properties properties) {
			super(properties);
		}

		@Override
		public MapCodec<Stele> codec() {
			return CODEC;
		}

		@Override
		protected RenderShape getRenderShape(BlockState state) {
			return RenderShape.INVISIBLE;
		}

		@Override
		protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
			return BODY;
		}
	}
}
