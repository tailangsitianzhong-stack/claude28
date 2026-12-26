package com.delversrealm.enemy;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/** A hand of shadow that reaches up through the floor where somebody stood a moment ago. It cannot come where a stand of the {@link LightEater}'s hall gives light. */
public class ShadowHand extends Entity {
	public static final float RADIUS = 1.2f;
	/** When it comes out of the floor, and when it closes. */
	public static final int COMES = 14;
	public static final int CLOSES = COMES + 6;
	/** How long it is seen once it has come. */
	public static final int STAYS = 24;
	private LightEater master;

	public ShadowHand(EntityType<? extends ShadowHand> type, Level level) {
		super(type, level);
		this.noPhysics = true;
		this.setNoGravity(true);
	}

	static ShadowHand reach(ServerLevel level, LightEater master, Vec3 at) {
		ShadowHand hand = ModEnemies.SHADOW_HAND.create(level, EntitySpawnReason.TRIGGERED);
		hand.master = master;
		hand.snapTo(at.x, at.y, at.z, level.getRandom().nextFloat() * 360.0f, 0.0f);
		level.addFreshEntity(hand);
		return hand;
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {}

	@Override
	public void tick() {
		super.tick();
		if (!(this.level() instanceof ServerLevel level)) {
			return;
		}
		if (master == null || master.isRemoved() || !master.isAlive() || this.tickCount > COMES + STAYS) {
			this.discard();
		} else if (master.fires() != null && master.fires().lights(this.position())) {
			level.sendParticles(ParticleTypes.FLAME, this.getX(), this.getY() + 0.4, this.getZ(), 12, 0.4, 0.4, 0.4, 0.04);
			level.sendParticles(ParticleTypes.LARGE_SMOKE, this.getX(), this.getY() + 0.4, this.getZ(), 8, 0.4, 0.3, 0.4, 0.02);
			this.discard();
		} else if (this.tickCount == COMES) {
			level.sendParticles(ParticleTypes.SQUID_INK, this.getX(), this.getY() + 0.3, this.getZ(), 14, 0.4, 0.3, 0.4, 0.05);
		} else if (this.tickCount == CLOSES) {
			for (LivingEntity e : master.foesAround(level, this.position(), RADIUS)) {
				master.strike(level, e, 0.8f, 0.0);
			}
			master.soundsAt("grasp.close", this.position(), 0.9f + this.random.nextFloat() * 0.2f);
		}
	}

	@Override
	public boolean shouldRenderAtSqrDistance(double distance) {
		return distance < 48.0 * 48.0;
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
