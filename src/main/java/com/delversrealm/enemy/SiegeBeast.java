package com.delversrealm.enemy;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Guards the way to the boss of the ember fortress: a siege engine on four legs. Up close it gores with its horns and
 * stamps lava out of the floor in front of it; from afar it lobs shells from the cannon on its back.
 */
public class SiegeBeast extends DungeonMonster {
	private static final int CANNON_EVERY = 110;
	/** Beyond this the cannon is used. */
	private static final double CANNON_FROM = 5.0;
	private static final double CANNON_TO = 18.0;
	/** Where the lava of the stamp breaks out, ahead of its middle (see the model's fx_burst). */
	private static final double STOMP_AHEAD = 3.3;
	private static final double STOMP_RADIUS = 1.8;
	/** The mouth of the cannon at the moment it fires. */
	private static final double MUZZLE_AHEAD = 1.7;
	private static final double MUZZLE_HEIGHT = 3.8;

	private int cannonIn = 40;
	private int swings;
	private Vec3 aim;

	public SiegeBeast(EntityType<? extends SiegeBeast> type, Level level, Look look) {
		super(type, level, look);
		this.xpReward = 20;
		if (level instanceof ServerLevel) {
			this.goalSelector.addGoal(2, new SwingGoal(this, 1.0, 34, this::attack));
		}
	}

	public static AttributeSupplier.Builder attributes() {
		return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 80.0).add(Attributes.ATTACK_DAMAGE, 6.0)
				.add(Attributes.MOVEMENT_SPEED, 0.22).add(Attributes.ARMOR, 6.0).add(Attributes.KNOCKBACK_RESISTANCE, 0.7)
				.add(Attributes.STEP_HEIGHT, 1.0);
	}

	private void attack() {
		if (++swings % 3 == 0) {
			stomp();
		} else {
			gore();
		}
	}

	public void gore() {
		startAction(Action.GORE, 26, 12);
	}

	public void stomp() {
		startAction(Action.STOMP, 38, 18);
	}

	public void fire(Vec3 at) {
		cannonIn = CANNON_EVERY;
		aim = at;
		startAction(Action.CANNON, 38, 20);
	}

	@Override
	public void aiStep() {
		super.aiStep();
		LivingEntity target = this.getTarget();
		if (this.level().isClientSide() || busy() || --cannonIn > 0 || target == null || !target.isAlive()) {
			return;
		}
		double distance = this.distanceTo(target);
		if (distance > CANNON_FROM && distance <= CANNON_TO && this.hasLineOfSight(target)) {
			fire(target.position());
		}
	}

	@Override
	protected void windUp(ServerLevel level, Action what, int ticks) {
		if (what == Action.CANNON) {
			LivingEntity target = this.getTarget();
			if (ticks < 14 && target != null) {
				aim = target.position(); // the aim is fixed a moment before the shot
			}
			if (ticks % 3 == 1) {
				ring(level, ParticleTypes.FLAME, aim, EmberShell.RADIUS);
			}
		} else if (what == Action.STOMP && ticks % 4 == 1 && ticks < 18) {
			ring(level, ParticleTypes.FLAME, before(STOMP_AHEAD, 0.0), STOMP_RADIUS);
		}
	}

	@Override
	protected void blow(ServerLevel level, Action what) {
		switch (what) {
			case GORE -> {
				foesInFront(level, 2.7, 50).forEach(e -> strike(level, e, 1.0f, 1.2));
				this.playSound(SoundEvents.RAVAGER_ATTACK, 1.0f, 0.8f);
			}
			case STOMP -> {
				Vec3 lava = before(STOMP_AHEAD, 0.0);
				java.util.Set<LivingEntity> hit = new java.util.HashSet<>(foesAround(level, lava, STOMP_RADIUS));
				hit.addAll(foesInFront(level, 1.0, 45)); // under the foot itself
				hit.forEach(e -> {
					if (strike(level, e, 1.0f, 0.6)) {
						e.igniteForSeconds(3);
					}
				});
				level.sendParticles(ParticleTypes.LAVA, lava.x, lava.y + 0.2, lava.z, 30, 1.0, 0.1, 1.0, 0.0);
				this.playSound(SoundEvents.GENERIC_EXPLODE.value(), 0.7f, 0.8f);
			}
			case CANNON -> {
				Vec3 muzzle = before(MUZZLE_AHEAD, 0.0).add(0.0, MUZZLE_HEIGHT, 0.0);
				level.addFreshEntity(EmberShell.lob(level, this, muzzle, aim));
				level.sendParticles(ParticleTypes.LARGE_SMOKE, muzzle.x, muzzle.y, muzzle.z, 12, 0.2, 0.2, 0.2, 0.05);
				this.playSound(SoundEvents.GENERIC_EXPLODE.value(), 1.0f, 1.3f);
			}
			default -> {}
		}
	}
}
