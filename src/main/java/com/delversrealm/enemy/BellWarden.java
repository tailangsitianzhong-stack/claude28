package com.delversrealm.enemy;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Carries the great bell of the clock tower. Now and then it sets the bell down and tolls it: from there a ring of sound
 * runs over the floor through the whole room, which passes under whoever jumps and makes the others heavy on their feet.
 */
public class BellWarden extends Brawler {
	private static final int EVERY = 150;
	private static final int LENGTH = 40;
	/** When the bell is on the floor, and when it is struck. */
	private static final int SET_DOWN = 16;
	private static final int TOLLS = 24;
	/** Under the bell itself, which crushes. */
	private static final double UNDER = 1.6;
	private static final double SPEED = 0.42;
	private static final double WIDEST = 10.0;
	private static final double HEARD = 9.0;
	private static final ParticleOptions BRASS = new DustParticleOptions(0xFFC04A, 1.3f);
	private static final ParticleOptions FLEETING = new DustParticleOptions(0xFFD27A, 0.6f);

	private int tollIn = 70;
	private Vec3 centre;
	private int since;
	private final Set<UUID> hit = new HashSet<>();

	public BellWarden(EntityType<? extends BellWarden> type, Level level, Look look, Swing swing) {
		super(type, level, look, swing);
		this.xpReward = 20;
	}

	public static AttributeSupplier.Builder attributes() {
		return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 80.0).add(Attributes.ATTACK_DAMAGE, 9.0)
				.add(Attributes.MOVEMENT_SPEED, 0.21).add(Attributes.ARMOR, 8.0).add(Attributes.KNOCKBACK_RESISTANCE, 0.9);
	}

	@Override
	public void attack() {
		startAction(Action.SWING, swing().length(), swing().blow());
	}

	public void toll() {
		tollIn = EVERY + this.random.nextInt(50);
		startAction(Action.TOLL, LENGTH, TOLLS);
	}

	@Override
	protected int committed(Action what) {
		return what == Action.TOLL ? TOLLS - 6 : super.committed(what);
	}

	@Override
	protected void windUp(ServerLevel level, Action what, int ticks) {
		if (what != Action.TOLL) {
			return;
		}
		Vec3 bell = before(1.3, 0.0);
		if (ticks < SET_DOWN && ticks % 3 == 1) {
			ring(level, BRASS, bell, UNDER);
		} else if (ticks == SET_DOWN) {
			for (LivingEntity e : foesAround(level, bell, UNDER)) {
				strike(level, e, 0.8f, 0.8);
			}
			level.sendParticles(ParticleTypes.POOF, bell.x, bell.y + 0.1, bell.z, 20, 0.7, 0.1, 0.7, 0.04);
			this.playSound(SoundEvents.ANVIL_LAND, 0.9f, 0.5f);
		}
	}

	@Override
	protected void blow(ServerLevel level, Action what) {
		if (what != Action.TOLL) {
			super.blow(level, what);
			return;
		}
		centre = before(1.3, 0.0);
		since = 0;
		hit.clear();
		this.playSound(SoundEvents.BELL_BLOCK, 3.0f, 0.5f);
		this.playSound(SoundEvents.BELL_RESONATE, 1.5f, 0.6f);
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
		if (--tollIn <= 0 && !busy() && target != null && target.isAlive() && this.distanceTo(target) < HEARD && this.hasLineOfSight(target)) {
			toll();
		}
	}

	private void spread(ServerLevel level) {
		double radius = 0.8 + ++since * SPEED;
		if (radius > WIDEST) {
			centre = null;
			return;
		}
		for (LivingEntity e : foesOnRing(level, centre, radius, SPEED)) {
			if (hit.add(e.getUUID()) && strike(level, e, 0.6f, 0.4)) {
				e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 40, 1), this);
			}
		}
		ring(level, FLEETING, centre, radius);
		ring(level, FLEETING, centre.add(0.0, 0.35, 0.0), radius);
	}
}
