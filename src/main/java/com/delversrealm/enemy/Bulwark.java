package com.delversrealm.enemy;

import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * The heavy ones of the dungeons under the Forgotten Ruins and the Abyssal Kingdom: the slow blow of a golem for whoever stands
 * in front, and now and then one that they brace for long, so that it can be got out of the way of (docs/FORGOTTEN_HEAVY_MODELS.md,
 * docs/ABYSS_DUNGEON_MODELS.md and the two after it).
 */
public class Bulwark extends Brawler {
	/** Blocks ahead of its middle that the chandelier comes down. */
	private static final double FALLS = 0.9;

	/** What each of them braces for. */
	public enum Art {
		/** The piston of its right arm shoots out, far and narrow. */
		RAM(Action.RAM, 36, 24, 6, 4.0),
		/** The lid of the coffin comes down and the floor jumps: whoever is in the air is spared. */
		SLAM(Action.SLAM, 34, 22, 6, 3.0),
		/** Resin flies all about and holds whoever it hits. */
		SPLASH(Action.SPLASH, 36, 24, 6, 3.5),
		/** The iron ball comes down from over its head: as the lid of the coffin, further out. */
		QUAKE(Action.SLAM, 36, 24, 6, 3.5),
		/** Both arms strike the floor and the rose window flares: the floor throws up shards of glass. */
		ROSE(Action.SLAM, 36, 24, 6, 3.5),
		/** It leaps and falls on its face, a little ahead of where it stood; what is left of its flames sets fire. */
		CRASH(Action.SLAM, 36, 24, 6, 3.5);

		final Action action;
		final int length;
		final int blow;
		/** Ticks before the blow from which on it no longer turns. */
		final int committed;
		/** Blocks from its middle that it reaches. */
		final double reach;

		Art(Action action, int length, int blow, int committed, double reach) {
			this.action = action;
			this.length = length;
			this.blow = blow;
			this.committed = committed;
			this.reach = reach;
		}
	}

	/** Half the width of the lane of the piston. */
	private static final double LANE = 0.7;
	private static final int EVERY = 140;

	private final Art art;
	private int artIn = 50;

	public Bulwark(EntityType<? extends Bulwark> type, Level level, Look look, Swing swing, Art art) {
		super(type, level, look, swing);
		this.art = art;
	}

	/** What it braces for now and then. */
	public void brace() {
		artIn = EVERY + this.random.nextInt(60);
		startAction(art.action, art.length, art.blow);
	}

	@Override
	protected int committed(Action what) {
		return what == art.action ? art.committed : super.committed(what);
	}

	@Override
	public void aiStep() {
		super.aiStep();
		if (!(this.level() instanceof ServerLevel) || !this.isAlive() || this.isNoAi() || busy()) {
			return;
		}
		LivingEntity target = this.getTarget();
		// the piston is for who keeps their distance, the others for who stands near
		if (--artIn <= 0 && target != null && target.isAlive() && this.distanceTo(target) < art.reach
				&& (art != Art.RAM || this.distanceTo(target) > 2.4) && Math.abs(target.getY() - this.getY()) < 1.3 && this.hasLineOfSight(target)) {
			brace();
		}
	}

	@Override
	protected void windUp(ServerLevel level, Action what, int ticks) {
		if (what != art.action || ticks >= art.blow || ticks % 4 != 1) {
			return;
		}
		if (art == Art.RAM) {
			double half = this.getBbWidth() / 2.0 + LANE - 0.4;
			for (double away = 1.0; away <= art.reach; away += 0.6) {
				for (int side = -1; side <= 1; side += 2) {
					Vec3 at = before(away, side * half);
					level.sendParticles(ParticleTypes.CRIT, at.x, at.y + 0.15, at.z, 1, 0.0, 0.0, 0.0, 0.0);
				}
			}
		} else {
			ring(level, art == Art.SPLASH ? ParticleTypes.WAX_ON : ParticleTypes.CRIT, middle(), art.reach);
		}
	}

	/** The middle of the circle it strikes. */
	private Vec3 middle() {
		return art == Art.CRASH ? before(FALLS, 0.0) : this.position();
	}

	@Override
	protected void blow(ServerLevel level, Action what) {
		if (what != art.action) {
			super.blow(level, what);
			return;
		}
		switch (art) {
			case RAM -> ram(level);
			case SLAM -> slam(level);
			case SPLASH -> splash(level);
			case QUAKE -> quake(level, Blocks.DEEPSLATE, ParticleTypes.SOUL_FIRE_FLAME);
			case ROSE -> quake(level, Blocks.RED_STAINED_GLASS, ParticleTypes.END_ROD);
			case CRASH -> quake(level, Blocks.GILDED_BLACKSTONE, ParticleTypes.FLAME);
		}
	}

	private void ram(ServerLevel level) {
		Vec3 facing = Vec3.directionFromRotation(0.0f, this.yBodyRot);
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().inflate(art.reach, 1.0, art.reach), this::isFoe)) {
			Vec3 way = e.position().subtract(this.position()).multiply(1.0, 0.0, 1.0);
			double ahead = way.dot(facing);
			double side = Math.abs(way.x * facing.z - way.z * facing.x);
			if (ahead > 0.0 && ahead <= art.reach + e.getBbWidth() / 2.0 && side <= LANE + e.getBbWidth() / 2.0 && this.hasLineOfSight(e)
					&& strike(level, e, 1.3f, 1.8)) {
				e.push(0.0, 0.25, 0.0);
			}
		}
		for (double away = 1.2; away <= art.reach; away += 0.7) {
			Vec3 at = before(away, 0.0);
			level.sendParticles(ParticleTypes.CLOUD, at.x, at.y + 1.1, at.z, 3, 0.15, 0.15, 0.15, 0.03);
		}
	}

	private void slam(ServerLevel level) {
		foesAround(level, this.position(), art.reach).stream().filter(e -> e.onGround() && this.hasLineOfSight(e)).forEach(e -> {
			if (strike(level, e, 1.1f, 0.6)) {
				e.push(0.0, 0.45, 0.0);
			}
		});
		burst(level, new BlockParticleOption(ParticleTypes.BLOCK, Blocks.SANDSTONE.defaultBlockState()), 0.1);
		ring(level, ParticleTypes.POOF, this.position(), art.reach - 0.4);
	}

	private void splash(ServerLevel level) {
		foesAround(level, this.position(), art.reach).stream().filter(this::hasLineOfSight).forEach(e -> {
			if (strike(level, e, 0.8f, 0.3)) {
				e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 60, 1), this);
			}
		});
		burst(level, new BlockParticleOption(ParticleTypes.BLOCK, Blocks.RESIN_BLOCK.defaultBlockState()), 1.3);
	}

	/** A blow to the floor that is felt all around: whoever is in the air is spared. */
	private void quake(ServerLevel level, Block bits, ParticleOptions sparks) {
		Vec3 centre = middle();
		foesAround(level, centre, art.reach).stream().filter(e -> e.onGround() && this.hasLineOfSight(e)).forEach(e -> {
			if (strike(level, e, 1.1f, 0.7)) {
				e.push(0.0, 0.45, 0.0);
				if (art == Art.CRASH) {
					e.igniteForSeconds(3);
				}
			}
		});
		for (double radius = 1.0; radius <= art.reach; radius += 0.9) {
			ring(level, new BlockParticleOption(ParticleTypes.BLOCK, bits.defaultBlockState()), centre, radius);
		}
		ring(level, sparks, centre, art.reach);
	}

	/** Bits of this all over the circle it reaches, so high above the floor. */
	private void burst(ServerLevel level, ParticleOptions bits, double up) {
		for (double radius = 1.0; radius <= art.reach; radius += 0.8) {
			int points = (int) Math.round(radius * 5.0);
			for (int i = 0; i < points; i++) {
				double angle = Math.PI * 2.0 * i / points;
				level.sendParticles(bits, this.getX() + Math.cos(angle) * radius, this.getY() + up, this.getZ() + Math.sin(angle) * radius, 3, 0.1, 0.1, 0.1, 0.05);
			}
		}
	}
}
