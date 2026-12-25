package com.delversrealm.enemy;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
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
 * The strongest guard of the great ruins. Now and then it brings its hammer down inside a marked circle before it, and
 * from there a shock runs over the floor that passes under whoever jumps.
 */
public class RuinColossus extends Brawler {
	private static final int EVERY = 130;
	private static final int LENGTH = 38;
	private static final int FALLS = 22;
	/** Where the head of the hammer comes down, and how far around it crushes. */
	private static final double AHEAD = 1.9;
	private static final double RADIUS = 2.4;
	private static final double SPEED = 0.35;
	private static final double WIDEST = 5.6;
	private static final ParticleOptions AMBER = new DustParticleOptions(0xFFB040, 1.3f);
	/** Gone almost at once, so that one sees where the shock is, not where it was. */
	private static final ParticleOptions FLEETING = new DustParticleOptions(0xFFB040, 0.55f);

	private int slamIn = 50;
	private Vec3 centre;
	private int since;
	private final Set<UUID> hit = new HashSet<>();

	public RuinColossus(EntityType<? extends RuinColossus> type, Level level, Look look, Swing swing) {
		super(type, level, look, swing);
		this.xpReward = 20;
	}

	public static AttributeSupplier.Builder attributes() {
		return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 80.0).add(Attributes.ATTACK_DAMAGE, 10.0)
				.add(Attributes.MOVEMENT_SPEED, 0.21).add(Attributes.ARMOR, 8.0).add(Attributes.KNOCKBACK_RESISTANCE, 0.9);
	}

	public void slam() {
		slamIn = EVERY + this.random.nextInt(40);
		startAction(Action.SLAM, LENGTH, FALLS);
	}

	/** The circle has to stay where it is for long enough to get out of it. */
	@Override
	protected int committed(Action what) {
		return what == Action.SLAM ? 10 : super.committed(what);
	}

	@Override
	protected void windUp(ServerLevel level, Action what, int ticks) {
		if (what == Action.SLAM && ticks < FALLS && ticks % 3 == 1) {
			ring(level, AMBER, before(AHEAD, 0.0), RADIUS);
		}
	}

	@Override
	protected void blow(ServerLevel level, Action what) {
		if (what != Action.SLAM) {
			super.blow(level, what);
			return;
		}
		centre = before(AHEAD, 0.0);
		since = 0;
		hit.clear();
		for (LivingEntity e : foesAround(level, centre, RADIUS)) {
			hit.add(e.getUUID());
			if (this.hasLineOfSight(e) && strike(level, e, 1.3f, 0.5)) {
				e.push(0.0, 0.4, 0.0);
				e.hurtMarked = true;
			}
		}
		level.sendParticles(ParticleTypes.POOF, centre.x, centre.y + 0.1, centre.z, 30, RADIUS * 0.4, 0.1, RADIUS * 0.4, 0.05);
		soundsLike(what, SoundEvents.MACE_SMASH_GROUND_HEAVY, 1.4f, 0.7f);
	}

	@Override
	public void aiStep() {
		super.aiStep();
		if (!(this.level() instanceof ServerLevel level) || !this.isAlive()) {
			return;
		}
		if (centre != null) {
			spread(level);
		}
		LivingEntity target = this.getTarget();
		if (--slamIn <= 0 && !busy() && target != null && target.isAlive() && this.distanceTo(target) < AHEAD + RADIUS
				&& Math.abs(target.getY() - this.getY()) < 1.5 && this.hasLineOfSight(target)) {
			slam();
		}
	}

	private void spread(ServerLevel level) {
		double radius = RADIUS + ++since * SPEED;
		if (radius > WIDEST) {
			centre = null;
			return;
		}
		for (LivingEntity e : foesOnRing(level, centre, radius, SPEED)) {
			if (hit.add(e.getUUID())) {
				strike(level, e, 0.6f, 0.4);
			}
		}
		ring(level, FLEETING, centre, radius);
		ring(level, ParticleTypes.CRIT, centre, radius);
	}
}
