package com.delversrealm.enemy;

import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Mends the others, and throws its wrappings along a straight lane at whoever stands there: they hold the feet. */
public class WrapPriest extends Acolyte {
	private static final int LENGTH = 28;
	private static final int BLOW = 18;
	private static final int EVERY = 130;
	private static final double REACH = 9.0;
	private static final double LANE = 0.8;

	private int bindIn = 60;

	public WrapPriest(EntityType<? extends Acolyte> type, Level level, Look look) {
		super(type, level, look, Gift.NONE);
	}

	public void bind() {
		bindIn = EVERY + this.random.nextInt(40);
		startAction(Action.BIND, LENGTH, BLOW);
		this.playSound(SoundEvents.ILLUSIONER_PREPARE_BLINDNESS, 0.8f, 1.3f);
	}

	@Override
	protected int committed(Action what) {
		return what == Action.BIND ? 6 : super.committed(what);
	}

	@Override
	public void aiStep() {
		super.aiStep();
		if (!(this.level() instanceof ServerLevel) || !this.isAlive() || this.isNoAi() || busy()) {
			return;
		}
		LivingEntity target = this.getTarget();
		if (--bindIn <= 0 && target != null && target.isAlive() && this.distanceTo(target) < REACH && this.hasLineOfSight(target)) {
			Vec3 way = target.position().subtract(this.position());
			this.setYRot((float) (Math.toDegrees(Math.atan2(way.z, way.x)) - 90.0));
			this.setYBodyRot(this.getYRot());
			bind();
		}
	}

	/** How far the wrappings get before a wall stops them. */
	private double length(ServerLevel level) {
		Vec3 from = this.position().add(0.0, 1.0, 0.0);
		Vec3 to = from.add(Vec3.directionFromRotation(0.0f, this.yBodyRot).scale(REACH));
		return level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getLocation().distanceTo(from);
	}

	@Override
	protected void windUp(ServerLevel level, Action what, int ticks) {
		if (what == Action.BIND && ticks < BLOW && ticks % 3 == 1) {
			for (double away = 1.0; away <= length(level); away += 0.6) {
				for (double side : new double[] {-LANE, LANE}) {
					Vec3 at = before(away, side);
					level.sendParticles(ParticleTypes.WHITE_ASH, at.x, at.y + 0.15, at.z, 1, 0.0, 0.0, 0.0, 0.0);
				}
			}
		}
	}

	@Override
	protected void blow(ServerLevel level, Action what) {
		if (what != Action.BIND) {
			super.blow(level, what);
			return;
		}
		double reach = length(level);
		Vec3 facing = Vec3.directionFromRotation(0.0f, this.yBodyRot);
		var wrapping = new ItemParticleOption(ParticleTypes.ITEM, Items.STRING);
		for (double away = 0.8; away <= reach; away += 0.25) {
			Vec3 at = before(away, Math.sin(away * 2.5) * 0.3).add(0.0, 1.0, 0.0);
			level.sendParticles(wrapping, at.x, at.y, at.z, 2, 0.05, 0.05, 0.05, 0.0);
		}
		for (LivingEntity e : foesAround(level, this.position().add(facing.scale(reach / 2.0)), reach / 2.0 + 1.0)) {
			Vec3 way = e.position().subtract(this.position()).multiply(1.0, 0.0, 1.0);
			double along = way.dot(facing);
			if (along > 0.0 && along <= reach && way.subtract(facing.scale(along)).length() <= LANE + e.getBbWidth() / 2.0 && strike(level, e, 1.0f, 0.0)) {
				e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 60, 3), this);
			}
		}
		this.playSound(SoundEvents.FISHING_BOBBER_THROW, 1.5f, 0.6f);
	}
}
