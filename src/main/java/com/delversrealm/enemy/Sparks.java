package com.delversrealm.enemy;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

/** What the violet lightning of the storm temple looks like. */
public final class Sparks {
	public static final ParticleOptions VIOLET = new DustParticleOptions(0xB07CFF, 1.1f);
	private static final ParticleOptions THICK = new DustParticleOptions(0xD9C2FF, 1.8f);

	private Sparks() {}

	/** A flash of lightning from one point to the other. */
	public static void bolt(ServerLevel level, Vec3 from, Vec3 to) {
		RandomSource random = level.getRandom();
		int bends = Math.max(1, (int) Math.round(from.distanceTo(to) / 1.3));
		Vec3 at = from;
		for (int i = 1; i <= bends; i++) {
			Vec3 next = from.lerp(to, (double) i / bends);
			if (i < bends) {
				next = next.add((random.nextDouble() - 0.5) * 0.7, (random.nextDouble() - 0.5) * 0.4, (random.nextDouble() - 0.5) * 0.7);
			}
			int dots = Math.max(1, (int) Math.ceil(at.distanceTo(next) / 0.22));
			for (int k = 0; k < dots; k++) {
				Vec3 p = at.lerp(next, (double) k / dots);
				level.sendParticles(k % 3 == 0 ? ParticleTypes.ELECTRIC_SPARK : THICK, p.x, p.y, p.z, 1, 0.0, 0.0, 0.0, 0.0);
			}
			at = next;
		}
		level.sendParticles(ParticleTypes.ELECTRIC_SPARK, to.x, to.y + 0.1, to.z, 14, 0.3, 0.1, 0.3, 0.4);
	}

	/** A short flash that comes down onto the floor; there may be many at once, so it is made of few dots. */
	public static void strike(ServerLevel level, Vec3 floor) {
		RandomSource random = level.getRandom();
		double x = floor.x;
		double z = floor.z;
		for (int i = 0; i < 12; i++) {
			level.sendParticles(THICK, x, floor.y + 0.1 + i * 0.33, z, 1, 0.0, 0.0, 0.0, 0.0);
			x += (random.nextDouble() - 0.5) * 0.35;
			z += (random.nextDouble() - 0.5) * 0.35;
		}
		level.sendParticles(ParticleTypes.ELECTRIC_SPARK, floor.x, floor.y + 0.1, floor.z, 6, 0.3, 0.1, 0.3, 0.3);
	}

	/** A thin dotted line: lightning is about to run along here. */
	public static void line(ServerLevel level, Vec3 from, Vec3 to) {
		int dots = Math.max(1, (int) Math.ceil(from.distanceTo(to) / 0.45));
		for (int i = 0; i <= dots; i++) {
			Vec3 p = from.lerp(to, (double) i / dots);
			level.sendParticles(VIOLET, p.x, p.y, p.z, 1, 0.0, 0.0, 0.0, 0.0);
		}
	}
}
