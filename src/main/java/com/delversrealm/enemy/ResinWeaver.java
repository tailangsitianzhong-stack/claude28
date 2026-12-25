package com.delversrealm.enemy;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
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
import net.minecraft.world.phys.Vec3;

/** Mends the others, and throws resin at the floor under its target: who walks in it barely gets on. */
public class ResinWeaver extends Acolyte {
	private static final int LENGTH = 28;
	private static final int BLOW = 18;
	private static final int EVERY = 150;
	private static final double RADIUS = 1.8;
	private static final int STAYS = 90;
	private static final ParticleOptions RESIN = new DustParticleOptions(0xD9822B, 1.6f);

	private static final class Patch {
		final Vec3 at;
		int left = STAYS;

		Patch(Vec3 at) {
			this.at = at;
		}
	}

	private final List<Patch> patches = new ArrayList<>();
	private int weaveIn = 60;
	private Vec3 aim;

	public ResinWeaver(EntityType<? extends Acolyte> type, Level level, Look look) {
		super(type, level, look, Gift.NONE);
	}

	public void weave(Vec3 at) {
		weaveIn = EVERY + this.random.nextInt(50);
		aim = at;
		startAction(Action.WEAVE, LENGTH, BLOW);
		this.playSound(SoundEvents.SPIDER_AMBIENT, 0.8f, 1.4f);
	}

	@Override
	protected int committed(Action what) {
		return what == Action.WEAVE ? 6 : super.committed(what);
	}

	@Override
	public void aiStep() {
		super.aiStep();
		if (!(this.level() instanceof ServerLevel level) || !this.isAlive()) {
			return;
		}
		tickPatches(level);
		LivingEntity target = this.getTarget();
		if (!this.isNoAi() && !busy() && --weaveIn <= 0 && target != null && target.isAlive() && this.distanceTo(target) < 10.0f && this.hasLineOfSight(target)) {
			Vec3 way = target.position().subtract(this.position());
			this.setYRot((float) (Math.toDegrees(Math.atan2(way.z, way.x)) - 90.0));
			this.setYBodyRot(this.getYRot());
			weave(target.position());
		}
	}

	private void tickPatches(ServerLevel level) {
		for (Iterator<Patch> i = patches.iterator(); i.hasNext();) {
			Patch patch = i.next();
			if (--patch.left <= 0) {
				i.remove();
				continue;
			}
			if (patch.left % 5 == 0) {
				ring(level, RESIN, patch.at, RADIUS);
				level.sendParticles(RESIN, patch.at.x, patch.at.y + 0.1, patch.at.z, 12, RADIUS / 2.5, 0.0, RADIUS / 2.5, 0.0);
				for (LivingEntity e : foesAround(level, patch.at, RADIUS)) {
					if (Math.abs(e.getY() - patch.at.y) < 1.0) {
						e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 20, 3), this);
					}
				}
			}
		}
	}

	@Override
	protected void windUp(ServerLevel level, Action what, int ticks) {
		if (what == Action.WEAVE && ticks < BLOW) {
			LivingEntity target = this.getTarget();
			if (ticks <= BLOW - 6 && target != null) {
				aim = target.position();
			}
			if (ticks % 4 == 1) {
				ring(level, ParticleTypes.WAX_ON, aim, RADIUS);
			}
		}
	}

	@Override
	protected void blow(ServerLevel level, Action what) {
		if (what != Action.WEAVE) {
			super.blow(level, what);
			return;
		}
		patches.add(new Patch(aim));
		level.sendParticles(RESIN, aim.x, aim.y + 0.3, aim.z, 40, 0.7, 0.2, 0.7, 0.05);
		this.playSound(SoundEvents.HONEY_BLOCK_BREAK, 1.5f, 0.7f);
	}
}
