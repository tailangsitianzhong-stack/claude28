package com.delversrealm.dungeon;

import com.delversrealm.enemy.DungeonMonster;
import com.delversrealm.enemy.ModEnemies;
import com.delversrealm.enemy.WardedBoss;
import java.util.Optional;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** What a {@link ClockCannon} fires: it breaks the cores of time, and the barrier of the regent stops it. Its place is its middle. */
public class CannonBall extends Projectile {
	static final double SPEED = 2.2;
	private static final double DROP = 0.008;
	private static final int LASTS = 40;
	private static final float DAMAGE = 14.0f;

	public CannonBall(EntityType<? extends CannonBall> type, Level level) {
		super(type, level);
		this.noPhysics = true;
	}

	public static CannonBall fire(ServerLevel level, Player gunner, Vec3 from, Vec3 way) {
		CannonBall ball = new CannonBall(ModEnemies.CANNON_BALL, level);
		ball.setOwner(gunner);
		ball.snapTo(from);
		ball.setDeltaMovement(way.normalize().scale(SPEED));
		level.addFreshEntity(ball);
		return ball;
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {}

	@Override
	public void tick() {
		super.tick();
		Vec3 from = this.position();
		Vec3 to = from.add(this.getDeltaMovement());
		if (this.level() instanceof ServerLevel level) {
			if (this.tickCount >= LASTS || hits(level, from, to)) {
				this.discard();
				return;
			}
		} else if (this.tickCount > 2) { // not right before the eyes of the gunner
			this.level().addParticle(ParticleTypes.SMOKE, from.x, from.y, from.z, 0.0, 0.0, 0.0);
		}
		this.setPos(to);
		this.setDeltaMovement(this.getDeltaMovement().add(0.0, -DROP, 0.0));
	}

	/** Whether something on this stretch stops it. */
	private boolean hits(ServerLevel level, Vec3 from, Vec3 to) {
		HitResult wall = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
		Vec3 end = wall.getType() == HitResult.Type.MISS ? to : wall.getLocation();
		AABB swept = new AABB(from, end).inflate(2.0);
		TimeCore nearest = null;
		double off = TimeCore.HIT;
		for (TimeCore core : level.getEntitiesOfClass(TimeCore.class, swept, core -> !core.isShot())) {
			double distance = apart(core.middle(), from, end);
			if (distance < off) {
				off = distance;
				nearest = core;
			}
		}
		if (nearest != null) {
			nearest.shoot(level);
			return true;
		}
		for (WardedBoss boss : level.getEntitiesOfClass(WardedBoss.class, swept.inflate(WardedBoss.WARD), WardedBoss::isWarded)) {
			Vec3 middle = boss.position().add(0.0, WardedBoss.WARD_UP, 0.0);
			if (apart(middle, from, end) < WardedBoss.WARD) {
				Vec3 at = middle.add(from.subtract(middle).normalize().scale(WardedBoss.WARD));
				burst(level, at, SoundEvents.AMETHYST_BLOCK_HIT);
				return true;
			}
		}
		for (DungeonMonster monster : level.getEntitiesOfClass(DungeonMonster.class, swept)) {
			Optional<Vec3> at = monster.getBoundingBox().inflate(0.3).clip(from, end);
			if (at.isPresent()) {
				monster.hurtServer(level, this.damageSources().thrown(this, this.getOwner()), DAMAGE);
				burst(level, at.get(), SoundEvents.IRON_GOLEM_DAMAGE);
				return true;
			}
		}
		if (wall.getType() != HitResult.Type.MISS) {
			burst(level, end, SoundEvents.DEEPSLATE_BRICKS_BREAK);
			return true;
		}
		return false;
	}

	private static double apart(Vec3 point, Vec3 from, Vec3 to) {
		Vec3 way = to.subtract(from);
		double along = way.lengthSqr() < 1.0E-6 ? 0.0 : Math.clamp(point.subtract(from).dot(way) / way.lengthSqr(), 0.0, 1.0);
		return point.distanceTo(from.add(way.scale(along)));
	}

	private void burst(ServerLevel level, Vec3 at, SoundEvent sound) {
		level.sendParticles(ParticleTypes.POOF, at.x, at.y, at.z, 14, 0.2, 0.2, 0.2, 0.05);
		level.sendParticles(ParticleTypes.CRIT, at.x, at.y, at.z, 14, 0.2, 0.2, 0.2, 0.3);
		level.playSound(null, at.x, at.y, at.z, sound, SoundSource.PLAYERS, 2.0f, 0.7f);
	}
}
