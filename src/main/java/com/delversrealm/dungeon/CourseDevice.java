package com.delversrealm.dungeon;

import com.delversrealm.enemy.ModEnemies;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import org.joml.Vector3fc;

/**
 * What one sees of a {@link CourseWork} that moves. It stays where it is and knows the work, so that the client draws it
 * where the time says; what it does to people is seen to by {@link CourseWorks}, which also puts it there and takes it away.
 */
public class CourseDevice extends Entity {
	private static final EntityDataAccessor<Integer> KIND = SynchedEntityData.defineId(CourseDevice.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Vector3fc> PLACE = SynchedEntityData.defineId(CourseDevice.class, EntityDataSerializers.VECTOR3);
	private static final EntityDataAccessor<Direction> FACING = SynchedEntityData.defineId(CourseDevice.class, EntityDataSerializers.DIRECTION);
	/** Yaw, length and width. */
	private static final EntityDataAccessor<Vector3fc> SHAPE = SynchedEntityData.defineId(CourseDevice.class, EntityDataSerializers.VECTOR3);
	private static final EntityDataAccessor<Integer> CYCLE = SynchedEntityData.defineId(CourseDevice.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> AHEAD = SynchedEntityData.defineId(CourseDevice.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<BlockState> STONE = SynchedEntityData.defineId(CourseDevice.class, EntityDataSerializers.BLOCK_STATE);

	private CourseWork work;

	public CourseDevice(EntityType<? extends CourseDevice> type, Level level) {
		super(type, level);
		this.noPhysics = true;
		this.setNoGravity(true);
	}

	static CourseDevice put(ServerLevel level, BlockPos centre, CourseWork work, BlockState stone) {
		CourseDevice device = new CourseDevice(ModEnemies.COURSE_DEVICE, level);
		device.snapTo(work.place().add(centre.getX(), centre.getY(), centre.getZ()));
		device.entityData.set(KIND, work.kind().ordinal());
		device.entityData.set(PLACE, work.place().toVector3f());
		device.entityData.set(FACING, work.facing());
		device.entityData.set(SHAPE, new Vector3f((float) work.yaw(), (float) work.length(), (float) work.width()));
		device.entityData.set(CYCLE, work.cycle());
		device.entityData.set(AHEAD, work.ahead());
		device.entityData.set(STONE, stone);
		level.addFreshEntity(device);
		return device;
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		builder.define(KIND, 0);
		builder.define(PLACE, new Vector3f());
		builder.define(FACING, Direction.NORTH);
		builder.define(SHAPE, new Vector3f(0.0f, 1.0f, 1.0f));
		builder.define(CYCLE, CourseWork.ALL_CYCLES);
		builder.define(AHEAD, 0);
		builder.define(STONE, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
	}

	@Override
	public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
		super.onSyncedDataUpdated(accessor);
		work = null;
	}

	/** Its work, with places as seen from the centre of the room; this entity stands at {@link CourseWork#place()}. */
	public CourseWork work() {
		if (work == null) {
			Vector3fc shape = this.entityData.get(SHAPE);
			work = new CourseWork(CourseWork.Kind.values()[this.entityData.get(KIND)], 0, new Vec3(this.entityData.get(PLACE)), this.entityData.get(FACING), shape.x(),
					shape.y(), shape.z(), this.entityData.get(CYCLE), this.entityData.get(AHEAD));
		}
		return work;
	}

	/** What the walls of its room are decorated with. */
	public BlockState stone() {
		return this.entityData.get(STONE);
	}

	@Override
	public void tick() {
		super.tick();
		if (this.level().isClientSide() && work().kind() == CourseWork.Kind.DRAFT) {
			for (int i = 0; i < 3; i++) {
				this.level().addParticle(i == 0 ? ParticleTypes.CLOUD : ParticleTypes.WHITE_ASH, this.getX() + (this.random.nextDouble() - 0.5) * 2.8,
						this.getY() + this.random.nextDouble() * work().length() * 0.8, this.getZ() + (this.random.nextDouble() - 0.5) * 2.8, 0.0, 0.3, 0.0);
			}
		}
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
		return false;
	}

	@Override
	public boolean isAttackable() {
		return false;
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {}
}
