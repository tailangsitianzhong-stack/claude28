package com.delversrealm.enemy;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** A golem whose blow sends a ring of sparks over the floor; it passes under whoever jumps. */
public class StormGolem extends Brawler {
	private static final double SPEED = 0.35;
	private static final double START = 0.8;
	private static final double WIDEST = 4.3;

	private Vec3 centre;
	private int since;
	private final Set<UUID> shocked = new HashSet<>();

	public StormGolem(EntityType<? extends StormGolem> type, Level level, Look look, Swing swing) {
		super(type, level, look, swing);
	}

	@Override
	protected void blow(ServerLevel level, Action what) {
		super.blow(level, what);
		centre = before(1.2, 0.0);
		since = 0;
		shocked.clear();
		foesAround(level, centre, START + 0.5).forEach(e -> shocked.add(e.getUUID())); // they felt the blow itself
		this.playSound(SoundEvents.LIGHTNING_BOLT_IMPACT, 0.4f, 1.6f);
	}

	@Override
	public void aiStep() {
		super.aiStep();
		if (centre == null || !(this.level() instanceof ServerLevel level) || !this.isAlive()) {
			return;
		}
		double radius = START + ++since * SPEED;
		if (radius > WIDEST) {
			centre = null;
			return;
		}
		for (LivingEntity e : foesOnRing(level, centre, radius, SPEED)) {
			if (shocked.add(e.getUUID())) {
				strike(level, e, 0.6f, 0.3);
			}
		}
		int points = (int) Math.round(radius * 5.0);
		for (int i = 0; i < points; i++) {
			double angle = Math.PI * 2.0 * i / points;
			level.sendParticles(i % 2 == 0 ? ParticleTypes.ELECTRIC_SPARK : Sparks.VIOLET, centre.x + Math.cos(angle) * radius, centre.y + 0.2,
					centre.z + Math.sin(angle) * radius, 1, 0.05, 0.05, 0.05, 0.0);
		}
	}
}
