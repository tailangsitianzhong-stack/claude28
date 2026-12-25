package com.delversrealm.enemy;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The master of the trial corridor. Its khopesh sweeps, its sceptre strikes a ring of sand out of the floor, it calls
 * soldiers from the second phase on, and at whoever keeps away it sends a sandstorm that widens as it goes.
 */
public class TrialPharaoh extends WardedBoss {
	private static final int STORM = 40;
	private static final int STORM_FROM = 22;
	private static final int STORM_TO = 34;
	private static final double NEAR = 2.0;
	private static final double FAR = 10.0;
	private static final double HALF_ANGLE = 32.0;
	private static final ParticleOptions SAND = new BlockParticleOption(ParticleTypes.FALLING_DUST, Blocks.SAND.defaultBlockState());

	/** The sunfall: pillars of light come down twice, each time where the marks have been for a while. */
	private static final int SUNFALL = 56;
	private static final int FALLS = 32;
	private static final int FALLS_AGAIN = 48;
	private static final double PILLAR = 1.8;
	/** By phase: how many pillars besides the one at each of its foes. */
	private static final int[] PILLARS = {0, 4, 6, 9};
	private static final double SCATTERS = 9.0;
	private static final ParticleOptions SUN = new DustParticleOptions(0xFFE07A, 1.8f);

	private int stormIn = 120;
	private final List<Vec3> marks = new ArrayList<>();
	private final Set<UUID> swept = new HashSet<>();

	public TrialPharaoh(EntityType<? extends Boss> type, Level level, Look look, Style style) {
		super(type, level, look, style);
	}

	@Override
	public int wardColour() {
		return 0x4FD8C0;
	}

	public void sandstorm() {
		stormIn = (phase() >= 3 ? 110 : 150) + this.random.nextInt(40);
		swept.clear();
		startAction(Action.SANDSTORM, STORM, STORM_FROM);
		this.playSound(SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), 2.0f, 0.5f);
	}

	/** Calls the sun down on everybody, and on places all around. */
	@Override
	public void sunAttack() {
		marks.clear();
		startAction(Action.SUNFALL, SUNFALL, FALLS);
		this.playSound(SoundEvents.BEACON_POWER_SELECT, 3.0f, 1.4f);
	}

	private void aim(ServerLevel level) {
		marks.clear();
		for (LivingEntity e : foesAround(level, this.position(), 20.0)) {
			marks.add(new Vec3(e.getX(), this.getY(), e.getZ()));
		}
		for (int tries = 0, more = PILLARS[phase()]; tries < 40 && more > 0; tries++) {
			Vec3 at = this.position().add((this.random.nextDouble() * 2.0 - 1.0) * SCATTERS, 0.0, (this.random.nextDouble() * 2.0 - 1.0) * SCATTERS);
			BlockPos feet = BlockPos.containing(at);
			if (level.getBlockState(feet).isAir() && level.getBlockState(feet.below()).isFaceSturdy(level, feet.below(), Direction.UP)
					&& marks.stream().allMatch(other -> other.distanceTo(at) > PILLAR * 1.6)) {
				marks.add(at);
				more--;
			}
		}
	}

	private void sunfall(ServerLevel level, int ticks) {
		if (ticks == 6 || ticks == FALLS + 1) { // whoever keeps moving after that is out of it
			aim(level);
		}
		if (ticks == FALLS || ticks == FALLS_AGAIN) {
			for (Vec3 at : marks) {
				for (double up = 0.2; up < 9.0; up += 0.5) {
					level.sendParticles(ParticleTypes.END_ROD, at.x, at.y + up, at.z, 4, PILLAR * 0.3, 0.2, PILLAR * 0.3, 0.01);
					level.sendParticles(SUN, at.x, at.y + up, at.z, 7, PILLAR * 0.35, 0.2, PILLAR * 0.35, 0.0);
				}
				level.sendParticles(ColorParticleOption.create(ParticleTypes.FLASH, 0xFFFFF0C0), at.x, at.y + 1.0, at.z, 1, 0.0, 0.0, 0.0, 0.0);
				level.sendParticles(ParticleTypes.WAX_ON, at.x, at.y + 0.4, at.z, 20, PILLAR * 0.5, 0.3, PILLAR * 0.5, 2.0);
				foesAround(level, at, PILLAR).forEach(e -> strike(level, e, 0.9f, 0.3));
			}
			marks.clear();
			this.playSound(SoundEvents.TRIDENT_THUNDER.value(), 1.5f, 1.5f);
		} else if (ticks % 3 == 1) {
			marks.forEach(at -> {
				ring(level, SUN, at, PILLAR);
				ring(level, ParticleTypes.WAX_ON, at, PILLAR * 0.5);
			});
		}
	}

	@Override
	protected int committed(Action what) {
		return what == Action.SANDSTORM ? 8 : super.committed(what);
	}

	@Override
	protected boolean startsOther(ServerLevel level, LivingEntity target) {
		double distance = this.distanceTo(target);
		if (--stormIn <= 0 && distance > 3.5 && distance < FAR && this.hasLineOfSight(target)) {
			sandstorm();
			return true;
		}
		return false;
	}

	@Override
	public void withdraw(Vec3 middle, AABB inside) {
		swept.clear();
		marks.clear();
		super.withdraw(middle, inside);
	}

	@Override
	protected void windUp(ServerLevel level, Action what, int ticks) {
		super.windUp(level, what, ticks);
		if (what == Action.SUNFALL) {
			sunfall(level, ticks);
		}
		if (what != Action.SANDSTORM) {
			return;
		}
		if (ticks < STORM_FROM) {
			if (ticks % 4 == 1) { // where it will go
				for (double away = NEAR; away <= FAR; away += 0.8) {
					for (double yaw : new double[] {-HALF_ANGLE, HALF_ANGLE}) {
						Vec3 at = inDirection(yaw, away, 0.0);
						level.sendParticles(ParticleTypes.WAX_ON, at.x, at.y + 0.15, at.z, 1, 0.0, 0.0, 0.0, 0.0);
					}
				}
			}
			return;
		}
		if (ticks > STORM_TO) {
			return;
		}
		double front = NEAR + (FAR - NEAR) * (ticks - STORM_FROM) / (STORM_TO - STORM_FROM);
		for (double yaw = -HALF_ANGLE; yaw <= HALF_ANGLE; yaw += 5.0) {
			Vec3 at = inDirection(yaw, front, 0.0);
			level.sendParticles(SAND, at.x, at.y + 0.4, at.z, 4, 0.2, 0.6, 0.2, 0.0);
			level.sendParticles(ParticleTypes.POOF, at.x, at.y + 0.4, at.z, 1, 0.2, 0.4, 0.2, 0.0);
		}
		Vec3 facing = Vec3.directionFromRotation(0.0f, this.yBodyRot);
		for (LivingEntity e : foesAround(level, this.position(), front + 0.5)) {
			Vec3 way = e.position().subtract(this.position()).multiply(1.0, 0.0, 1.0);
			double distance = way.length();
			if (distance >= NEAR - 1.0 && distance >= front - 1.5 && way.normalize().dot(facing) >= Math.cos(Math.toRadians(HALF_ANGLE)) && swept.add(e.getUUID())
					&& this.hasLineOfSight(e) && strike(level, e, 0.6f, 0.0)) {
				e.push(way.x / distance * 0.9, 0.2, way.z / distance * 0.9);
				e.hurtMarked = true;
				e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 40, 1), this);
			}
		}
	}
}
