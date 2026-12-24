package com.delversrealm.block;

import com.delversrealm.DelversRealm;
import com.delversrealm.companion.CompanionEntity;
import com.delversrealm.dungeon.DungeonFight;
import com.delversrealm.dungeon.DungeonTheme;
import com.delversrealm.enemy.Blood;
import com.delversrealm.enemy.DungeonMonster;
import com.delversrealm.enemy.Sparks;
import com.delversrealm.item.ArmorEffects;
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
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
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
	public static final IntegerProperty THEME = IntegerProperty.create("theme", 0, DungeonTheme.values().length - 1);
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

	/** Whether the traps of a dungeon, and what its boss does with the floor, leave it alone: its own monsters. */
	public static boolean spares(Entity entity) {
		return entity instanceof DungeonMonster || entity.entityTags().contains(DungeonFight.TAG);
	}

	/** Companions suffer only a little from traps, some armour helps, and the monsters of the dungeon not at all. */
	protected static void hurt(ServerLevel level, Entity entity, DamageSource source, float amount) {
		if (!spares(entity)) {
			strike(level, entity, source, amount * ArmorEffects.trapShare(entity));
		}
	}

	/** The same for what a boss does with the floor, against which that armour is of no use. */
	public static void strike(ServerLevel level, Entity entity, DamageSource source, float amount) {
		entity.hurtServer(level, source, entity instanceof CompanionEntity ? amount * 0.25f : amount);
	}

	public static DamageSource trapDamage(ServerLevel level) {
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
			Arrow arrow = new Arrow(level, from.x, from.y, from.z, new ItemStack(Items.ARROW), null) {
				@Override
				protected boolean canHitEntity(Entity entity) {
					return !spares(entity) && super.canHitEntity(entity); // flies on past the monsters
				}
			};
			arrow.pickup = AbstractArrow.Pickup.DISALLOWED;
			arrow.setBaseDamage(3.0);
			arrow.addTag(ArmorEffects.TRAP_ARROW);
			arrow.shoot(facing.getStepX(), 0.02, facing.getStepZ(), 1.6f, 3.0f);
			level.addFreshEntity(arrow);
			sound(level, pos, SoundEvents.DISPENSER_LAUNCH, 1.2f);
		}
	}

	// ---------------------------------------------------------------- flames and water

	/** Works by itself in a steady rhythm: pause, a warning, then it is active. All of a kind keep the same time. */
	private abstract static class Rhythmic extends DungeonTrapBlock {
		private static final int STEP = 5;
		private final int cycle;
		private final int warnFrom;
		private final int activeFrom;

		Rhythmic(BlockBehaviour.Properties properties, int cycle, int warnFrom, int activeFrom) {
			super(properties);
			this.cycle = cycle;
			this.warnFrom = warnFrom;
			this.activeFrom = activeFrom;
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
			long time = Math.floorMod(level.getGameTime() + offset(pos), cycle);
			int phase = time < warnFrom ? 0 : time < activeFrom ? 1 : 2;
			boolean changed = phase != state.getValue(PHASE);
			if (changed) {
				level.setBlock(pos, state.setValue(PHASE, phase), Block.UPDATE_CLIENTS);
			}
			Vec3 top = Vec3.upFromBottomCenterOf(pos, 1.0);
			if (phase == 1) {
				warn(level, pos, state, top);
			} else if (phase == 2) {
				act(level, pos, state, top, changed);
			}
			level.scheduleTick(pos, this, STEP);
		}

		/** By how many ticks this one is ahead of the others. */
		protected int offset(BlockPos pos) {
			return 0;
		}

		protected abstract void warn(ServerLevel level, BlockPos pos, BlockState state, Vec3 top);

		/** Every {@link #STEP} ticks while it is active; {@code begins} the first time. */
		protected abstract void act(ServerLevel level, BlockPos pos, BlockState state, Vec3 top, boolean begins);

		/** Whoever is in the two blocks above it. */
		static java.util.List<LivingEntity> above(ServerLevel level, BlockPos pos) {
			return level.getEntitiesOfClass(LivingEntity.class, new AABB(pos.above()).expandTowards(0.0, 1.0, 0.0).deflate(0.1, 0.0, 0.1),
					e -> e.isAlive() && !spares(e));
		}
	}

	/** Breathes fire after a puff of smoke. */
	public static class Vent extends Rhythmic {
		public static final MapCodec<Vent> CODEC = simpleCodec(Vent::new);
		public static final int CYCLE = 90;
		private static final float DAMAGE_AMOUNT = 3.0f;

		public Vent(BlockBehaviour.Properties properties) {
			super(properties, CYCLE, 45, 60);
		}

		@Override
		public MapCodec<Vent> codec() {
			return CODEC;
		}

		@Override
		protected void warn(ServerLevel level, BlockPos pos, BlockState state, Vec3 top) {
			level.sendParticles(ParticleTypes.SMOKE, top.x, top.y + 0.1, top.z, 4, 0.2, 0.1, 0.2, 0.01);
		}

		@Override
		protected void act(ServerLevel level, BlockPos pos, BlockState state, Vec3 top, boolean begins) {
			if (begins) {
				sound(level, pos, SoundEvents.BLAZE_SHOOT, 0.7f);
			}
			level.sendParticles(ParticleTypes.FLAME, top.x, top.y + 0.8, top.z, 14, 0.22, 0.6, 0.22, 0.02);
			for (LivingEntity e : above(level, pos)) {
				hurt(level, e, level.damageSources().inFire(), DAMAGE_AMOUNT);
				if (!(e instanceof CompanionEntity) && !e.fireImmune()) {
					e.igniteForSeconds(2.0f);
				}
			}
		}
	}

	/** Throws up a column of water, and whoever stands there with it. */
	public static class Geyser extends Rhythmic {
		public static final MapCodec<Geyser> CODEC = simpleCodec(Geyser::new);
		public static final int CYCLE = 90;
		private static final float DAMAGE_AMOUNT = 3.0f;
		private static final double LIFT = 0.72;

		public Geyser(BlockBehaviour.Properties properties) {
			super(properties, CYCLE, 50, 70);
		}

		@Override
		public MapCodec<Geyser> codec() {
			return CODEC;
		}

		@Override
		protected void warn(ServerLevel level, BlockPos pos, BlockState state, Vec3 top) {
			level.sendParticles(ParticleTypes.SPLASH, top.x, top.y + 0.05, top.z, 6, 0.2, 0.0, 0.2, 0.0);
			level.sendParticles(ParticleTypes.BUBBLE_POP, top.x, top.y + 0.1, top.z, 2, 0.2, 0.05, 0.2, 0.0);
		}

		@Override
		protected void act(ServerLevel level, BlockPos pos, BlockState state, Vec3 top, boolean begins) {
			if (begins) {
				sound(level, pos, SoundEvents.PLAYER_SPLASH_HIGH_SPEED, 0.8f);
			}
			column(level, top);
			for (LivingEntity e : above(level, pos)) {
				hurt(level, e, trapDamage(level), DAMAGE_AMOUNT);
				if (e.getY() < pos.getY() + 2.0) { // not again whoever is still coming down from the last time
					lift(e, LIFT);
				}
			}
		}

		/** What a column of water looks like above the block itself. */
		public static void column(ServerLevel level, Vec3 top) {
			level.sendParticles(ParticleTypes.SPLASH, top.x, top.y + 1.0, top.z, 12, 0.2, 0.6, 0.2, 0.3);
			level.sendParticles(ParticleTypes.CLOUD, top.x, top.y + 1.3, top.z, 1, 0.15, 0.4, 0.15, 0.02);
		}

		/** Up with it, the less the heavier it is; and out goes any fire. */
		public static void lift(LivingEntity e, double speed) {
			double up = speed * (1.0 - e.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE));
			Vec3 now = e.getDeltaMovement();
			e.setDeltaMovement(now.x, Math.max(now.y, up), now.z);
			e.hurtMarked = true;
			e.extinguishFire();
		}
	}

	/** Water shoots across the floor and carries along whoever stands on it. Sneaking, one can stand one's ground. */
	public static class Current extends Rhythmic {
		public static final MapCodec<Current> CODEC = simpleCodec(Current::new);
		public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
		public static final int CYCLE = 120;
		/** Added every tick; together with the friction of the floor a little faster than walking. */
		private static final double PUSH = 0.13;

		public Current(BlockBehaviour.Properties properties) {
			super(properties, CYCLE, 50, 70);
			this.registerDefaultState(this.defaultBlockState().setValue(FACING, Direction.NORTH));
		}

		@Override
		public MapCodec<Current> codec() {
			return CODEC;
		}

		@Override
		protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
			super.createBlockStateDefinition(builder);
			builder.add(FACING);
		}

		/** Also called by the client for its own player, whose movement it decides. */
		@Override
		public void stepOn(Level level, BlockPos pos, BlockState state, Entity entity) {
			if (!state.getValue(ARMED) || state.getValue(PHASE) != 2 || !(entity instanceof LivingEntity e) || spares(entity)
					|| entity instanceof Player player && player.getAbilities().flying) {
				return;
			}
			double push = PUSH * (1.0 - e.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE)) * ArmorEffects.drift(e);
			if (e.isSteppingCarefully()) {
				push *= 0.3;
			}
			if (e.isInWater()) { // which slows less than a floor
				push *= 0.4;
			}
			Direction to = state.getValue(FACING);
			e.setDeltaMovement(e.getDeltaMovement().add(to.getStepX() * push, 0.0, to.getStepZ() * push));
		}

		@Override
		protected void warn(ServerLevel level, BlockPos pos, BlockState state, Vec3 top) {
			level.sendParticles(ParticleTypes.SPLASH, top.x, top.y + 0.05, top.z, 4, 0.3, 0.0, 0.3, 0.0);
		}

		@Override
		protected void act(ServerLevel level, BlockPos pos, BlockState state, Vec3 top, boolean begins) {
			if (begins) {
				sound(level, pos, SoundEvents.TRIDENT_RIPTIDE_1.value(), 0.7f);
			}
			Direction to = state.getValue(FACING);
			level.sendParticles(ParticleTypes.SPLASH, top.x, top.y + 0.2, top.z, 4, 0.3, 0.05, 0.3, 0.1);
			level.sendParticles(ParticleTypes.CLOUD, top.x, top.y + 0.15, top.z, 0, to.getStepX(), 0.0, to.getStepZ(), 0.25);
		}
	}

	// ---------------------------------------------------------------- lightning

	/** Lightning falls on it. Squares of two by two take turns, so that there is always a safe one beside. */
	public static class Bolt extends Rhythmic {
		public static final MapCodec<Bolt> CODEC = simpleCodec(Bolt::new);
		public static final int CYCLE = 100;
		private static final float DAMAGE_AMOUNT = 6.0f;

		public Bolt(BlockBehaviour.Properties properties) {
			super(properties, CYCLE, 55, 80);
		}

		@Override
		public MapCodec<Bolt> codec() {
			return CODEC;
		}

		@Override
		protected int offset(BlockPos pos) {
			return (Math.floorDiv(pos.getX(), 2) + Math.floorDiv(pos.getZ(), 2)) % 2 == 0 ? 0 : CYCLE / 2;
		}

		@Override
		protected void warn(ServerLevel level, BlockPos pos, BlockState state, Vec3 top) {
			level.sendParticles(ParticleTypes.ELECTRIC_SPARK, top.x, top.y + 0.1, top.z, 2, 0.3, 0.05, 0.3, 0.05);
		}

		@Override
		protected void act(ServerLevel level, BlockPos pos, BlockState state, Vec3 top, boolean begins) {
			if (!begins) {
				return;
			}
			if (level.getRandom().nextInt(3) == 0) {
				Sparks.strike(level, top);
				sound(level, pos, SoundEvents.LIGHTNING_BOLT_IMPACT, 1.5f);
			}
			for (LivingEntity e : above(level, pos)) {
				hurt(level, e, trapDamage(level), DAMAGE_AMOUNT);
			}
		}
	}

	/**
	 * Now and then a current runs from this coil to the one that looks at it, knee-high: it can be jumped over. Breaking
	 * either of the two ends it.
	 */
	public static class Coil extends Rhythmic {
		public static final MapCodec<Coil> CODEC = simpleCodec(Coil::new);
		public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
		public static final int CYCLE = 110;
		public static final int RANGE = 12;
		private static final float DAMAGE_AMOUNT = 4.0f;

		public Coil(BlockBehaviour.Properties properties) {
			super(properties, CYCLE, 45, 65);
			this.registerDefaultState(this.defaultBlockState().setValue(FACING, Direction.NORTH));
		}

		@Override
		public MapCodec<Coil> codec() {
			return CODEC;
		}

		@Override
		protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
			super.createBlockStateDefinition(builder);
			builder.add(FACING);
		}

		/** The other end, or null. */
		private static BlockPos partner(Level level, BlockPos pos, Direction facing) {
			for (int i = 1; i <= RANGE; i++) {
				BlockPos at = pos.relative(facing, i);
				BlockState state = level.getBlockState(at);
				if (state.getBlock() instanceof Coil) {
					return state.getValue(ARMED) && state.getValue(FACING) == facing.getOpposite() ? at : null;
				}
				if (!state.getCollisionShape(level, at).isEmpty()) {
					return null;
				}
			}
			return null;
		}

		@Override
		protected void warn(ServerLevel level, BlockPos pos, BlockState state, Vec3 top) {
			Direction facing = state.getValue(FACING);
			level.sendParticles(ParticleTypes.ELECTRIC_SPARK, pos.getX() + 0.5 + facing.getStepX() * 0.6, pos.getY() + 0.5, pos.getZ() + 0.5 + facing.getStepZ() * 0.6,
					4, 0.1, 0.1, 0.1, 0.1);
		}

		@Override
		protected void act(ServerLevel level, BlockPos pos, BlockState state, Vec3 top, boolean begins) {
			Direction facing = state.getValue(FACING);
			if (facing.getAxisDirection() != Direction.AxisDirection.POSITIVE) {
				return; // the other end does it
			}
			BlockPos other = partner(level, pos, facing);
			if (other == null) {
				return;
			}
			Vec3 half = new Vec3(facing.getStepX(), 0.0, facing.getStepZ()).scale(0.55);
			Vec3 from = Vec3.atCenterOf(pos).add(half);
			Vec3 to = Vec3.atCenterOf(other).subtract(half);
			if (begins) {
				sound(level, pos, SoundEvents.LIGHTNING_BOLT_IMPACT, 1.8f);
			}
			Sparks.bolt(level, from, to);
			for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(from, to).inflate(0.12), Entity::isAlive)) {
				hurt(level, e, trapDamage(level), DAMAGE_AMOUNT);
			}
		}
	}

	// ---------------------------------------------------------------- red crystal

	/**
	 * Crystal that rises and sinks in rows, one after the other, so that a wave runs over the floor. Between two rows all of
	 * it is down for a moment; it can also be jumped over.
	 */
	public static class BloodSpikes extends Rhythmic {
		public static final MapCodec<BloodSpikes> CODEC = simpleCodec(BloodSpikes::new);
		public static final int CYCLE = 120;
		private static final int ROWS = 4;
		private static final float DAMAGE_AMOUNT = 6.0f;

		public BloodSpikes(BlockBehaviour.Properties properties) {
			super(properties, CYCLE, 75, 100);
		}

		@Override
		public MapCodec<BloodSpikes> codec() {
			return CODEC;
		}

		@Override
		protected int offset(BlockPos pos) {
			return Math.floorMod(pos.getX() + pos.getZ(), ROWS) * (CYCLE / ROWS);
		}

		@Override
		public void stepOn(Level level, BlockPos pos, BlockState state, Entity entity) {
			if (level instanceof ServerLevel serverLevel && state.getValue(ARMED) && state.getValue(PHASE) == 2) {
				hurt(serverLevel, entity, trapDamage(serverLevel), DAMAGE_AMOUNT / 2);
			}
		}

		@Override
		protected void warn(ServerLevel level, BlockPos pos, BlockState state, Vec3 top) {
			level.sendParticles(Blood.RED, top.x, top.y + 0.1, top.z, 1, 0.25, 0.02, 0.25, 0.0);
		}

		@Override
		protected void act(ServerLevel level, BlockPos pos, BlockState state, Vec3 top, boolean begins) {
			if (!begins) {
				return;
			}
			if (level.getRandom().nextInt(3) == 0) {
				sound(level, pos, SoundEvents.AMETHYST_CLUSTER_BREAK, 0.7f);
			}
			for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(pos.above()).setMaxY(pos.getY() + 1.8).deflate(0.1, 0.0, 0.1), Entity::isAlive)) {
				hurt(level, e, trapDamage(level), DAMAGE_AMOUNT);
			}
		}
	}

	/** A crystal that drinks the life of the people who see it and gives it to the monsters around, until it is broken. */
	public static class Leech extends Rhythmic {
		public static final MapCodec<Leech> CODEC = simpleCodec(Leech::new);
		public static final int CYCLE = 60;
		public static final double RANGE = 7.0;
		private static final float DAMAGE_AMOUNT = 2.0f;
		/** What a monster gets: that much, or this part of its full health if that is more. */
		private static final float MENDS = 3.0f;
		private static final float MENDS_PART = 0.01f;

		public Leech(BlockBehaviour.Properties properties) {
			super(properties, CYCLE, 30, 45);
		}

		@Override
		public MapCodec<Leech> codec() {
			return CODEC;
		}

		@Override
		protected void warn(ServerLevel level, BlockPos pos, BlockState state, Vec3 top) {
			level.sendParticles(Blood.RED, top.x, top.y - 0.4, top.z, 5, 0.45, 0.45, 0.45, 0.0);
		}

		@Override
		protected void act(ServerLevel level, BlockPos pos, BlockState state, Vec3 top, boolean begins) {
			if (!begins) {
				return;
			}
			Vec3 heart = Vec3.atCenterOf(pos);
			boolean drank = false;
			for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(pos).inflate(RANGE), Leech::isPrey)) {
				Vec3 body = e.getBoundingBox().getCenter();
				if (body.distanceTo(heart) > RANGE || !sees(level, pos, heart, e)) {
					continue;
				}
				hurt(level, e, trapDamage(level), DAMAGE_AMOUNT * ArmorEffects.leechShare(e));
				Blood.drain(level, body, heart);
				drank = true;
			}
			if (!drank) {
				return;
			}
			sound(level, pos, SoundEvents.WARDEN_HEARTBEAT, 1.4f);
			for (DungeonMonster m : level.getEntitiesOfClass(DungeonMonster.class, new AABB(pos).inflate(RANGE + 3.0), m -> m.isAlive() && m.getHealth() < m.getMaxHealth())) {
				m.heal(Math.max(MENDS, m.getMaxHealth() * MENDS_PART));
				Blood.drain(level, heart, m.getBoundingBox().getCenter());
			}
		}

		private static boolean isPrey(LivingEntity e) {
			return e.isAlive() && (e instanceof Player player && !player.isCreative() && !player.isSpectator() || e instanceof CompanionEntity companion && !companion.isDowned());
		}

		private static boolean sees(ServerLevel level, BlockPos pos, Vec3 heart, LivingEntity e) {
			var hit = level.clip(new ClipContext(e.getEyePosition(), heart, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, e));
			return hit.getBlockPos().equals(pos);
		}
	}
}
