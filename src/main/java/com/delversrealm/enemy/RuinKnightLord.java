package com.delversrealm.enemy;

import com.delversrealm.dungeon.DungeonBoss;
import com.delversrealm.dungeon.DungeonFight;
import com.delversrealm.dungeon.EnemyRole;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * The lord of the fortress, boss of the mossy ruins. Three attacks: a sweep of the great sword across his front, a
 * slam that cracks the floor all around (who is in the air when it does is not hurt), and from the second phase on a
 * call that raises two soldiers at his sides.
 */
public class RuinKnightLord extends RuinMonster implements DungeonBoss {
	public static final double SLASH_REACH = 4.0;
	public static final double SLAM_RADIUS = 6.0;
	private static final int CALL_EVERY = 20 * 22;
	private static final int SOLDIERS = 2;
	/** Where the soldiers of the summoning animation appear: blocks to his sides and ahead of him. */
	private static final double BESIDE = 2.5;
	private static final double AHEAD = 0.75;

	/** The helpers he called who may still be standing. */
	private final List<UUID> soldiers = new ArrayList<>();
	private final List<UUID> acolytes = new ArrayList<>();
	private int phase = 1;
	private int callIn;
	private int swings;

	public RuinKnightLord(EntityType<? extends RuinKnightLord> type, Level level) {
		super(type, level);
		this.xpReward = 100;
	}

	public static AttributeSupplier.Builder attributes() {
		return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 320.0).add(Attributes.ATTACK_DAMAGE, 11.0)
				.add(Attributes.MOVEMENT_SPEED, 0.24).add(Attributes.ARMOR, 6.0).add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
				.add(Attributes.FOLLOW_RANGE, 40.0).add(Attributes.STEP_HEIGHT, 1.0);
	}

	@Override
	protected void registerGoals() {
		super.registerGoals();
		this.goalSelector.addGoal(2, new SwingGoal(this, 1.0, 20, this::attack));
	}

	@Override
	public void onDungeonPhase(int newPhase) {
		phase = newPhase;
		if (newPhase > 1) {
			callIn = 0; // calls as soon as his hands are free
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
			startAction(Action.SLASH, phase >= 3 ? 34 : 40, 16);
		}
	}

	public void slam() {
		startAction(Action.SLAM, phase >= 3 ? 46 : 52, 20);
	}

	public void call() {
		callIn = CALL_EVERY;
		startAction(Action.SUMMON, 52, 45);
	}

	@Override
	public void aiStep() {
		super.aiStep();
		LivingEntity target = this.getTarget();
		if (this.level() instanceof ServerLevel level && phase > 1 && --callIn <= 0 && !busy() && target != null && this.isAlive()) {
			forgetTheFallen(level);
			if (soldiers.size() < SOLDIERS || phase >= 3 && acolytes.isEmpty()) {
				call();
			} else {
				callIn = 100;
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
		if (what == Action.SLAM && ticks < 20 && ticks % 4 == 1) {
			for (int i = 0; i < 36; i++) {
				double angle = Math.PI * 2.0 * i / 36;
				level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, this.getX() + Math.cos(angle) * SLAM_RADIUS, this.getY() + 0.1,
						this.getZ() + Math.sin(angle) * SLAM_RADIUS, 1, 0.0, 0.0, 0.0, 0.0);
			}
		}
	}

	@Override
	protected void blow(ServerLevel level, Action what) {
		switch (what) {
			case SLASH -> {
				foesInFront(level, SLASH_REACH, 100).forEach(e -> strike(level, e, 1.0f, 0.8));
				this.playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.5f, 0.5f);
			}
			case SLAM -> {
				for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().inflate(SLAM_RADIUS, 1.0, SLAM_RADIUS),
						e -> isFoe(e) && e.onGround() && e.position().subtract(this.position()).horizontalDistance() <= SLAM_RADIUS)) {
					if (strike(level, e, 1.25f, 1.0)) {
						e.push(0.0, 0.45, 0.0);
					}
				}
				level.sendParticles(ParticleTypes.EXPLOSION, this.getX(), this.getY() + 0.3, this.getZ(), 12, 3.0, 0.1, 3.0, 0.0);
				this.playSound(SoundEvents.GENERIC_EXPLODE.value(), 1.0f, 0.6f);
			}
			case SUMMON -> {
				forgetTheFallen(level);
				for (int i = soldiers.size(); i < SOLDIERS; i++) {
					raise(level, ModEnemies.RUIN_SOLDIER, EnemyRole.FRONT, i == 0 ? BESIDE : -BESIDE);
				}
				if (phase >= 3 && acolytes.isEmpty()) {
					raise(level, ModEnemies.RUIN_ACOLYTE, EnemyRole.SUPPORT, 0.0);
				}
				this.playSound(SoundEvents.EVOKER_CAST_SPELL, 1.5f, 0.7f);
			}
			default -> {}
		}
	}

	/** One helper {@code side} blocks to his side; it counts as part of the fight if he does. */
	private void raise(ServerLevel level, EntityType<? extends RuinMonster> type, EnemyRole role, double side) {
		RuinMonster helper = type.create(level, EntitySpawnReason.MOB_SUMMONED);
		if (helper == null) {
			return;
		}
		Vec3 ahead = Vec3.directionFromRotation(0.0f, this.yBodyRot);
		Vec3 right = new Vec3(-ahead.z, 0.0, ahead.x);
		Vec3 spot = this.position().add(right.scale(side)).add(ahead.scale(side == 0.0 ? -2.0 : AHEAD));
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
		level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, helper.getX(), helper.getY() + 0.6, helper.getZ(), 16, 0.3, 0.5, 0.3, 0.02);
		(role == EnemyRole.FRONT ? soldiers : acolytes).add(helper.getUUID());
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return SoundEvents.BEACON_AMBIENT;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return SoundEvents.IRON_GOLEM_HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return SoundEvents.WITHER_DEATH;
	}

	@Override
	public float getVoicePitch() {
		return 0.6f;
	}
}
