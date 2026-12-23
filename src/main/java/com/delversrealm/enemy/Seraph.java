package com.delversrealm.enemy;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Guards the way to the boss: a wide cut with the great sword, and now and then a judgment, marked on the floor while
 * the sword is raised. It falls either where the target stands or a fixed way in front of the seraph, whichever the
 * model's animation shows.
 */
public class Seraph extends DungeonMonster {
	private static final int JUDGMENT_EVERY = 140;

	/**
	 * The judgment is one circle; or lightning, which also falls to both sides of there, so that only a way towards the
	 * seraph or back is safe; or a harvest all around the seraph, out of which one gets by coming closer.
	 */
	public enum Shape { CIRCLE, BOLTS, HARVEST }

	/** Whoever is nearer than this is safe from a harvest. */
	private static final double HARVEST_FROM = 2.8;

	/**
	 * @param cut    the action of the ordinary attack, and {@code judge} that of the judgment
	 * @param crash  the sound of the judgment
	 * @param ahead  0: the judgment falls on the target. Otherwise it breaks out this many blocks in front.
	 * @param radius of the marked circle
	 * @param shape  what is hit there
	 */
	public record Blade(Action cut, Action judge, SoundEvent crash, int slashLength, int slashBlow, double reach, double arc, int judgmentLength, int judgmentBlow,
			double ahead, double radius, ParticleOptions mark, ParticleOptions burst, Shape shape) {
		/** A seraph with a great sword. */
		public Blade(int slashLength, int slashBlow, double reach, double arc, int judgmentLength, int judgmentBlow, double ahead, double radius,
				ParticleOptions mark, ParticleOptions burst) {
			this(Action.SLASH, Action.JUDGMENT, SoundEvents.LIGHTNING_BOLT_IMPACT, slashLength, slashBlow, reach, arc, judgmentLength, judgmentBlow, ahead,
					radius, mark, burst, Shape.CIRCLE);
		}
	}

	private final Blade blade;
	private int judgmentIn = 60;
	private List<Vec3> judged = List.of();

	public Seraph(EntityType<? extends Seraph> type, Level level, Look look, Blade blade) {
		super(type, level, look);
		this.blade = blade;
		this.xpReward = 20;
		if (level instanceof ServerLevel) {
			this.goalSelector.addGoal(2, new SwingGoal(this, 1.0, 30, this::slash));
		}
	}

	public static AttributeSupplier.Builder attributes() {
		return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 80.0).add(Attributes.ATTACK_DAMAGE, 6.0)
				.add(Attributes.MOVEMENT_SPEED, 0.25).add(Attributes.ARMOR, 6.0).add(Attributes.KNOCKBACK_RESISTANCE, 0.7);
	}

	public void slash() {
		startAction(blade.cut(), blade.slashLength(), blade.slashBlow());
	}

	@Override
	public void aiStep() {
		super.aiStep();
		LivingEntity target = this.getTarget();
		if (this.level().isClientSide() || busy() || --judgmentIn > 0 || target == null || !target.isAlive()) {
			return;
		}
		double range = blade.shape() == Shape.HARVEST ? blade.radius() - 0.5 : blade.ahead() > 0 ? blade.ahead() + blade.radius() : 14.0;
		if (this.distanceTo(target) <= range && this.hasLineOfSight(target)) {
			judge(target.position());
		}
	}

	/** Raises the sword to judge {@code target}. */
	public void judge(Vec3 target) {
		judgmentIn = JUDGMENT_EVERY;
		if (blade.ahead() > 0) {
			// it breaks out in front of the seraph, so it turns that way first
			Vec3 way = target.subtract(this.position());
			float yaw = (float) (Math.toDegrees(Math.atan2(way.z, way.x)) - 90.0);
			this.setYRot(yaw);
			this.setYBodyRot(yaw);
			judged = ahead();
		} else {
			judged = List.of(blade.shape() == Shape.HARVEST ? this.position() : target);
		}
		startAction(blade.judge(), blade.judgmentLength(), blade.judgmentBlow());
	}

	private List<Vec3> ahead() {
		Vec3 middle = before(blade.ahead(), 0.0);
		double side = blade.radius() * 2.0;
		return blade.shape() == Shape.BOLTS ? List.of(middle, before(blade.ahead(), side), before(blade.ahead(), -side)) : List.of(middle);
	}

	@Override
	protected void windUp(ServerLevel level, Action what, int ticks) {
		if (what == blade.judge()) {
			if (blade.ahead() > 0) {
				judged = ahead(); // it still turns a little at first
			}
			if (ticks % 3 == 1) {
				judged.forEach(at -> ring(level, blade.mark(), at, blade.radius()));
				if (blade.shape() == Shape.HARVEST) {
					ring(level, blade.mark(), this.position(), HARVEST_FROM);
					// closing in, from the outer ring to the inner one
					ring(level, blade.burst(), this.position(), blade.radius() - (blade.radius() - HARVEST_FROM) * ticks / blade.judgmentBlow());
				}
			}
		}
	}

	@Override
	protected void blow(ServerLevel level, Action what) {
		if (what == blade.cut()) {
			foesInFront(level, blade.reach(), blade.arc()).forEach(e -> strike(level, e, 1.0f, 0.5));
			this.playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.0f, 0.7f);
			return;
		}
		if (blade.shape() == Shape.HARVEST) {
			harvest(level);
			return;
		}
		for (Vec3 at : judged) {
			foesAround(level, at, blade.radius()).forEach(e -> strike(level, e, 1.3f, 0.4));
			for (int i = 0; i < 8; i++) {
				level.sendParticles(blade.burst(), at.x, at.y + i * 0.6, at.z, 6, blade.radius() / 2.5, 0.2, blade.radius() / 2.5, 0.01);
			}
			if (blade.shape() == Shape.BOLTS) {
				Sparks.bolt(level, at.add(0.0, 6.0, 0.0), at);
			}
		}
		level.playSound(null, BlockPos.containing(judged.get(0)), blade.crash(), this.getSoundSource(), 0.8f, 0.8f);
	}

	private void harvest(ServerLevel level) {
		for (LivingEntity e : foesAround(level, this.position(), blade.radius())) {
			Vec3 way = e.position().subtract(this.position());
			if (way.horizontalDistance() >= HARVEST_FROM && this.hasLineOfSight(e) && strike(level, e, 1.3f, 0.0)) {
				Vec3 pull = way.multiply(-0.12, 0.0, -0.12); // the scythe drags them in
				e.push(pull.x, 0.2, pull.z);
				e.hurtMarked = true;
			}
		}
		double middle = (HARVEST_FROM + blade.radius()) / 2.0;
		for (int i = 0; i < 14; i++) {
			double angle = Math.PI * 2.0 * i / 14.0;
			level.sendParticles(ParticleTypes.SWEEP_ATTACK, this.getX() + Math.cos(angle) * middle, this.getY() + 0.9, this.getZ() + Math.sin(angle) * middle, 1, 0.0, 0.0, 0.0, 0.0);
		}
		for (double radius = HARVEST_FROM + 0.4; radius < blade.radius(); radius += 0.9) {
			ring(level, blade.burst(), this.position().add(0.0, 0.7, 0.0), radius);
		}
		level.playSound(null, this.blockPosition(), blade.crash(), this.getSoundSource(), 1.2f, 0.5f);
	}
}
