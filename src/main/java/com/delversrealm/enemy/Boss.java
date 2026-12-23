package com.delversrealm.enemy;

import com.delversrealm.dungeon.DungeonBoss;
import com.delversrealm.dungeon.DungeonFight;
import com.delversrealm.dungeon.EnemyRole;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityEvent;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.phys.Vec3;

/**
 * The boss of a dungeon. Three attacks: a sweep of its weapon across its front, a slam that breaks up the floor (who is
 * in the air when it does is not hurt), and from the second phase on a call that raises two soldiers of its theme at
 * its sides. How it appears and dies is its {@link BossScene}.
 */
public class Boss extends DungeonMonster implements DungeonBoss {
	private static final int CALL_EVERY = 20 * 22;
	private static final int SOLDIERS = 2;
	/** Between two slams thrown at somebody who keeps their distance. */
	private static final int FAR_SLAM_EVERY = 180;

	/** The sweep: {@code reach} blocks beyond its body, within {@code arc} degrees. */
	public record Sweep(int length, int blow, double reach, double arc) {}

	/**
	 * The slam: it hits who stands within {@code radius} of the point {@code ahead} blocks in front (0: all around the
	 * boss), and, if that is in front, also under the weapon on the way there.
	 */
	public record Slam(int length, int blow, double ahead, double radius, boolean burns, ParticleOptions mark, ParticleOptions burst) {}

	/** The call: the helpers appear {@code side} blocks to its sides and {@code ahead} of it. */
	public record Call(int length, int blow, double side, double ahead, Supplier<EntityType<? extends DungeonMonster>> soldier,
			Supplier<EntityType<? extends DungeonMonster>> acolyte, ParticleOptions sparks) {}

	/** @param voice heard now and then, at {@code pitch} */
	public record Style(Sweep sweep, Slam slam, Call call, BossScene scene, SoundEvent voice, float pitch) {}

	private final Style style;
	/** The helpers it called who may still be standing. */
	private final List<UUID> soldiers = new ArrayList<>();
	private final List<UUID> acolytes = new ArrayList<>();
	private int phase = 1;
	private int callIn;
	private int farSlamIn = 100;
	private int swings;

	public Boss(EntityType<? extends Boss> type, Level level, Look look, Style style) {
		super(type, level, look);
		this.style = style;
		this.xpReward = 100;
		if (level instanceof ServerLevel) {
			this.goalSelector.addGoal(2, new SwingGoal(this, 1.0, 20, this::attack));
		}
	}

	public static AttributeSupplier.Builder attributes() {
		return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 320.0).add(Attributes.ATTACK_DAMAGE, 11.0)
				.add(Attributes.MOVEMENT_SPEED, 0.24).add(Attributes.ARMOR, 6.0).add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
				.add(Attributes.FOLLOW_RANGE, 40.0).add(Attributes.STEP_HEIGHT, 1.0);
	}

	public Style style() {
		return style;
	}

	@Override
	public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason, SpawnGroupData group) {
		SpawnGroupData result = super.finalizeSpawn(level, difficulty, reason, group);
		appear();
		return result;
	}

	/** Makes its entrance, facing whoever is nearest. Until that is over it does not move and nothing hurts it. */
	public void appear() {
		Player nearest = this.level().getNearestPlayer(this, 40.0);
		if (nearest != null) {
			Vec3 way = nearest.position().subtract(this.position());
			this.setYRot((float) (Math.toDegrees(Math.atan2(way.z, way.x)) - 90.0));
		}
		this.yRotO = this.getYRot();
		this.setYBodyRot(this.getYRot());
		this.setYHeadRot(this.getYRot());
		startAction(Action.SPAWN, style.scene().spawnTicks(), 0);
	}

	/** Whether it is still making its entrance. */
	public boolean isAppearing() {
		return isDoing(Action.SPAWN);
	}

	/** How much of its entrance is over, from 0 to 1. */
	public float appeared() {
		return isAppearing() ? (float) actionTicks() / style.scene().spawnTicks() : 1.0f;
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
		return (!isAppearing() || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) && super.hurtServer(level, source, damage);
	}

	@Override
	protected boolean isImmobile() {
		return isAppearing() || super.isImmobile();
	}

	@Override
	public boolean canBeSeenAsEnemy() {
		return !isAppearing() && super.canBeSeenAsEnemy(); // companions wait for it
	}

	@Override
	protected void tickDeath() {
		this.deathTime++;
		if (!(this.level() instanceof ServerLevel level) || this.isRemoved()) {
			return;
		}
		style.scene().death().at(new BossScene.Stage(level, this), this.deathTime);
		if (this.deathTime >= style.scene().deathTicks()) {
			level.broadcastEntityEvent(this, EntityEvent.POOF);
			this.remove(RemovalReason.KILLED);
		}
	}

	@Override
	public void onDungeonPhase(int newPhase) {
		phase = newPhase;
		if (newPhase > 1) {
			callIn = 0; // calls as soon as its hands are free
		}
	}

	@Override
	public boolean usesRoomHelpers() {
		return false;
	}

	/** The next swing when somebody is in reach: two sweeps, then a slam; the last phase has no pause between them. */
	private void attack() {
		if (++swings % 3 == 0) {
			slam();
		} else {
			sweep();
		}
	}

	public void sweep() {
		startAction(Action.SLASH, style.sweep().length() - (phase >= 3 ? 4 : 0), style.sweep().blow());
	}

	public void slam() {
		farSlamIn = FAR_SLAM_EVERY;
		startAction(Action.SLAM, style.slam().length() - (phase >= 3 ? 4 : 0), style.slam().blow());
	}

	public void call() {
		callIn = CALL_EVERY;
		startAction(Action.SUMMON, style.call().length(), style.call().blow());
	}

	@Override
	public void aiStep() {
		super.aiStep();
		LivingEntity target = this.getTarget();
		if (!(this.level() instanceof ServerLevel level) || busy() || target == null || !this.isAlive()) {
			return;
		}
		if (phase > 1 && --callIn <= 0) {
			forgetTheFallen(level);
			if (soldiers.size() < SOLDIERS || phase >= 3 && acolytes.isEmpty()) {
				call();
				return;
			}
			callIn = 100;
		}
		// A slam that reaches far in front is also thrown at somebody who stays away.
		double ahead = style.slam().ahead();
		if (ahead > 0 && --farSlamIn <= 0) {
			double distance = this.distanceTo(target);
			if (distance > ahead - 1.0 && distance < ahead + style.slam().radius() && this.hasLineOfSight(target)) {
				slam();
			}
		}
	}

	private void forgetTheFallen(ServerLevel level) {
		for (List<UUID> called : List.of(soldiers, acolytes)) {
			called.removeIf(id -> {
				Entity e = level.getEntity(id);
				return e == null || !e.isAlive();
			});
		}
	}

	@Override
	protected void windUp(ServerLevel level, Action what, int ticks) {
		if (what == Action.SPAWN) {
			style.scene().spawn().at(new BossScene.Stage(level, this), ticks);
		}
		Slam slam = style.slam();
		if (what == Action.SLAM && ticks < slam.blow() && ticks % 4 == 1) {
			ring(level, slam.mark(), before(slam.ahead(), 0.0), slam.radius());
		}
	}

	@Override
	protected void blow(ServerLevel level, Action what) {
		switch (what) {
			case SLASH -> {
				foesInFront(level, style.sweep().reach(), style.sweep().arc()).forEach(e -> strike(level, e, 1.0f, 0.8));
				this.playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.5f, 0.5f);
			}
			case SLAM -> slamBlow(level);
			case SUMMON -> callBlow(level);
			default -> {}
		}
	}

	private void slamBlow(ServerLevel level) {
		Slam slam = style.slam();
		Vec3 centre = before(slam.ahead(), 0.0);
		Set<LivingEntity> hit = new HashSet<>(foesAround(level, centre, slam.radius()));
		if (slam.ahead() > 0) {
			hit.addAll(foesInFront(level, slam.ahead() - this.getBbWidth() / 2.0, 20)); // under the weapon
		}
		for (LivingEntity e : hit) {
			if (e.onGround() && strike(level, e, 1.25f, 1.0)) {
				e.push(0.0, 0.45, 0.0);
				if (slam.burns()) {
					e.igniteForSeconds(3);
				}
			}
		}
		level.sendParticles(ParticleTypes.EXPLOSION, centre.x, centre.y + 0.3, centre.z, 12, slam.radius() / 2.0, 0.1, slam.radius() / 2.0, 0.0);
		level.sendParticles(slam.burst(), centre.x, centre.y + 0.3, centre.z, 40, slam.radius() / 2.0, 0.5, slam.radius() / 2.0, 0.02);
		this.playSound(SoundEvents.GENERIC_EXPLODE.value(), 1.0f, 0.6f);
	}

	private void callBlow(ServerLevel level) {
		Call call = style.call();
		forgetTheFallen(level);
		for (int i = soldiers.size(); i < SOLDIERS; i++) {
			raise(level, call.soldier().get(), EnemyRole.FRONT, i == 0 ? call.side() : -call.side(), call.ahead());
		}
		if (phase >= 3 && acolytes.isEmpty()) {
			raise(level, call.acolyte().get(), EnemyRole.SUPPORT, 0.0, -2.0);
		}
		this.playSound(SoundEvents.EVOKER_CAST_SPELL, 1.5f, 0.7f);
	}

	/** One helper; it counts as part of the fight if the boss does. */
	private void raise(ServerLevel level, EntityType<? extends DungeonMonster> type, EnemyRole role, double side, double ahead) {
		DungeonMonster helper = type.create(level, EntitySpawnReason.MOB_SUMMONED);
		if (helper == null) {
			return;
		}
		Vec3 spot = before(ahead, side);
		helper.snapTo(spot.x, spot.y, spot.z, this.yBodyRot, 0.0f);
		if (!level.noCollision(helper)) {
			helper.snapTo(this.getX(), this.getY(), this.getZ(), this.yBodyRot, 0.0f);
		}
		if (this.entityTags().contains(DungeonFight.TAG)) {
			helper.addTag(DungeonFight.TAG);
			helper.addTag(role.entityTag());
			helper.setPersistenceRequired();
		}
		helper.setTarget(this.getTarget());
		level.addFreshEntity(helper);
		level.sendParticles(style.call().sparks(), helper.getX(), helper.getY() + 0.6, helper.getZ(), 16, 0.3, 0.5, 0.3, 0.02);
		(role == EnemyRole.FRONT ? soldiers : acolytes).add(helper.getUUID());
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return style.voice();
	}

	@Override
	public float getVoicePitch() {
		return style.pitch();
	}
}
