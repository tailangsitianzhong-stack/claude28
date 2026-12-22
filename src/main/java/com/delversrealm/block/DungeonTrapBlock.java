package com.delversrealm.block;

import com.delversrealm.DelversRealm;
import com.delversrealm.companion.CompanionEntity;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Traps built into the floors and walls of dungeons. Only players set them off, and never while sneaking, but they hurt
 * whoever is there, monsters included. Breaking one disarms it (see DungeonProtection); the block itself stays.
 */
public abstract class DungeonTrapBlock extends Block {
	public static final BooleanProperty ARMED = BooleanProperty.create("armed");
	/** 0 = quiet, 1 = about to go off, 2 = active. */
	public static final IntegerProperty PHASE = IntegerProperty.create("phase", 0, 2);
	/** Ordinal of the DungeonTheme whose floor or wall it is hidden in. */
	public static final IntegerProperty THEME = IntegerProperty.create("theme", 0, 2);
	public static final ResourceKey<DamageType> DAMAGE = ResourceKey.create(Registries.DAMAGE_TYPE, DelversRealm.id("trap"));

	protected DungeonTrapBlock(BlockBehaviour.Properties properties) {
		super(properties);
		this.registerDefaultState(this.stateDefinition.any().setValue(ARMED, true).setValue(PHASE, 0).setValue(THEME, 0));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(ARMED, PHASE, THEME);
	}

	public static boolean isArmed(BlockState state) {
		return state.getBlock() instanceof DungeonTrapBlock && state.getValue(ARMED);
	}

	/** Makes the trap harmless for good. False if it already was. */
	public static boolean disarm(Level level, BlockPos pos) {
		BlockState state = level.getBlockState(pos);
		if (!isArmed(state)) {
			return false;
		}
		level.setBlock(pos, state.setValue(ARMED, false).setValue(PHASE, 0), Block.UPDATE_CLIENTS);
		sound(level, pos, SoundEvents.TRIPWIRE_DETACH, 0.8f);
		return true;
	}

	protected static boolean setsOff(Entity entity) {
		return entity instanceof Player player && !player.isSpectator() && !player.isSteppingCarefully();
	}

	/** Monsters suffer fully from traps, so they can be lured into them; companions only a little. */
	protected static void hurt(ServerLevel level, Entity entity, DamageSource source, float amount) {
		entity.hurtServer(level, source, entity instanceof CompanionEntity ? amount * 0.25f : amount);
	}

	protected static DamageSource trapDamage(ServerLevel level) {
		return new DamageSource(level.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(DAMAGE));
	}

	protected static void sound(Level level, BlockPos pos, SoundEvent sound, float pitch) {
		level.playSound(null, pos, sound, SoundSource.BLOCKS, 0.8f, pitch);
	}

	private static void warn(Entity entity) {
		if (entity instanceof ServerPlayer player) {
			player.sendSystemMessage(Component.translatable("dungeon.delversrealm.trap"), true);
		}
	}

	@Override
	protected ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state, boolean includeData) {
		return ItemStack.EMPTY;
	}

	// ---------------------------------------------------------------- spikes

	/** Clicks when stepped on; half a second later spikes shoot up. */
	public static class Spikes extends DungeonTrapBlock {
		public static final MapCodec<Spikes> CODEC = simpleCodec(Spikes::new);
		public static final int WARNING = 10;
		private static final int OUT = 30;
		private static final float DAMAGE_AMOUNT = 6.0f;

		public Spikes(BlockBehaviour.Properties properties) {
			super(properties);
		}

		@Override
		public MapCodec<Spikes> codec() {
			return CODEC;
		}

		@Override
		public void stepOn(Level level, BlockPos pos, BlockState state, Entity entity) {
			if (!(level instanceof ServerLevel serverLevel) || !state.getValue(ARMED)) {
				return;
			}
			if (state.getValue(PHASE) == 2) {
				hurt(serverLevel, entity, trapDamage(serverLevel), DAMAGE_AMOUNT / 2);
			} else if (state.getValue(PHASE) == 0 && setsOff(entity)) {
				level.setBlock(pos, state.setValue(PHASE, 1), Block.UPDATE_CLIENTS);
				level.scheduleTick(pos, this, WARNING);
				sound(level, pos, SoundEvents.STONE_BUTTON_CLICK_ON, 0.7f);
				warn(entity);
			}
		}

		@Override
		protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
			if (!state.getValue(ARMED) || state.getValue(PHASE) == 0) {
				return;
			}
			boolean out = state.getValue(PHASE) == 1;
			level.setBlock(pos, state.setValue(PHASE, out ? 2 : 0), Block.UPDATE_CLIENTS);
			sound(level, pos, out ? SoundEvents.TRIDENT_HIT_GROUND : SoundEvents.PISTON_CONTRACT, out ? 1.2f : 1.6f);
			if (out) {
				for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(pos.above()), Entity::isAlive)) {
					hurt(level, e, trapDamage(level), DAMAGE_AMOUNT);
				}
				level.scheduleTick(pos, this, OUT);
			}
		}
	}

	// ---------------------------------------------------------------- darts

	/** Stepped on, it fires every armed {@link Darts} hole that looks at the column above it. */
	public static class Plate extends DungeonTrapBlock {
		public static final MapCodec<Plate> CODEC = simpleCodec(Plate::new);
		private static final int RANGE = 14;
		private static final int COOLDOWN = 40;

		public Plate(BlockBehaviour.Properties properties) {
			super(properties);
		}

		@Override
		public MapCodec<Plate> codec() {
			return CODEC;
		}

		@Override
		public void stepOn(Level level, BlockPos pos, BlockState state, Entity entity) {
			if (level instanceof ServerLevel serverLevel && state.getValue(ARMED) && state.getValue(PHASE) == 0 && setsOff(entity)) {
				level.setBlock(pos, state.setValue(PHASE, 2), Block.UPDATE_CLIENTS);
				level.scheduleTick(pos, this, COOLDOWN);
				sound(level, pos, SoundEvents.STONE_PRESSURE_PLATE_CLICK_ON, 0.6f);
				warn(entity);
				fire(serverLevel, pos);
			}
		}

		private static void fire(ServerLevel level, BlockPos plate) {
			for (int height = 1; height <= 3; height++) {
				for (Direction d : Direction.Plane.HORIZONTAL) {
					for (int i = 1; i <= RANGE; i++) {
						BlockPos at = plate.above(height).relative(d, i);
						BlockState state = level.getBlockState(at);
						if (state.getBlock() instanceof Darts && state.getValue(ARMED) && state.getValue(Darts.FACING) == d.getOpposite()) {
							Darts.shoot(level, at, d.getOpposite());
						}
						if (state.isSolidRender()) {
							break;
						}
					}
				}
			}
		}

		@Override
		protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
			if (state.getValue(PHASE) != 0) {
				level.setBlock(pos, state.setValue(PHASE, 0), Block.UPDATE_CLIENTS);
			}
		}
	}

	/** A hole in the wall that shoots when a {@link Plate} in front of it is stepped on. */
	public static class Darts extends DungeonTrapBlock {
		public static final MapCodec<Darts> CODEC = simpleCodec(Darts::new);
		public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;

		public Darts(BlockBehaviour.Properties properties) {
			super(properties);
			this.registerDefaultState(this.defaultBlockState().setValue(FACING, Direction.NORTH));
		}

		@Override
		public MapCodec<Darts> codec() {
			return CODEC;
		}

		@Override
		protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
			super.createBlockStateDefinition(builder);
			builder.add(FACING);
		}

		static void shoot(ServerLevel level, BlockPos pos, Direction facing) {
			Vec3 from = Vec3.atCenterOf(pos).add(facing.getStepX() * 0.7, 0.0, facing.getStepZ() * 0.7);
			Arrow arrow = new Arrow(level, from.x, from.y, from.z, new ItemStack(Items.ARROW), null);
			arrow.pickup = AbstractArrow.Pickup.DISALLOWED;
			arrow.setBaseDamage(3.0);
			arrow.shoot(facing.getStepX(), 0.02, facing.getStepZ(), 1.6f, 3.0f);
			level.addFreshEntity(arrow);
			sound(level, pos, SoundEvents.DISPENSER_LAUNCH, 1.2f);
		}
	}

	// ---------------------------------------------------------------- flames

	/** Breathes fire in a steady rhythm: pause, a puff of smoke, flames. All vents keep the same time. */
	public static class Vent extends DungeonTrapBlock {
		public static final MapCodec<Vent> CODEC = simpleCodec(Vent::new);
		public static final int CYCLE = 90;
		public static final int SMOKE_FROM = 45;
		public static final int FIRE_FROM = 60;
		private static final int STEP = 5;
		private static final float DAMAGE_AMOUNT = 3.0f;

		public Vent(BlockBehaviour.Properties properties) {
			super(properties);
		}

		@Override
		public MapCodec<Vent> codec() {
			return CODEC;
		}

		@Override
		protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
			if (!oldState.is(this)) {
				level.scheduleTick(pos, this, STEP);
			}
		}

		@Override
		protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
			if (!state.getValue(ARMED)) {
				return;
			}
			long time = level.getGameTime() % CYCLE;
			int phase = time < SMOKE_FROM ? 0 : time < FIRE_FROM ? 1 : 2;
			if (phase != state.getValue(PHASE)) {
				level.setBlock(pos, state.setValue(PHASE, phase), Block.UPDATE_CLIENTS);
				if (phase == 2) {
					sound(level, pos, SoundEvents.BLAZE_SHOOT, 0.7f);
				}
			}
			double x = pos.getX() + 0.5;
			double y = pos.getY() + 1.0;
			double z = pos.getZ() + 0.5;
			if (phase == 1) {
				level.sendParticles(ParticleTypes.SMOKE, x, y + 0.1, z, 4, 0.2, 0.1, 0.2, 0.01);
			} else if (phase == 2) {
				level.sendParticles(ParticleTypes.FLAME, x, y + 0.8, z, 14, 0.22, 0.6, 0.22, 0.02);
				for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(pos.above()).expandTowards(0.0, 1.0, 0.0).deflate(0.1, 0.0, 0.1), Entity::isAlive)) {
					hurt(level, e, level.damageSources().inFire(), DAMAGE_AMOUNT);
					if (!(e instanceof CompanionEntity) && !e.fireImmune()) {
						e.igniteForSeconds(2.0f);
					}
				}
			}
			level.scheduleTick(pos, this, STEP);
		}
	}
}
