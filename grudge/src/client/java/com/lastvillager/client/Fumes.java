package com.lastvillager.client;

import java.util.Random;
import net.minecraft.client.Minecraft;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.phys.Vec3;

/** Smoke that rises from what has burnt down, as from a campfire that is to be seen from afar. */
final class Fumes {
	/** The middle of each house of the village. */
	static final int[][] HOUSES = {{-1302, 81, 2371}, {-1301, 80, 2381}, {-1301, 80, 2387}, {-1325, 80, 2361}, {-1302, 84, 2347}, {-1322, 81, 2347}, {-1337, 79, 2350}, {-1333, 82, 2337}, {-1316, 84, 2326}, {-1302, 84, 2322},
			{-1302, 83, 2310}, {-1347, 80, 2307}, {-1355, 80, 2297}, {-1338, 80, 2322}, {-1322, 87, 2292}, {-1343, 96, 2276}, {-1332, 96, 2274}, {-1302, 95, 2280}};
	private final Random random = new Random(5);
	private boolean begun;

	/** All of the smoke that would be over a house by now. */
	void stand(double x, double y, double z) {
		for (int k = 0; k < 130; k++) {
			puff(new Vec3(x + random.nextGaussian() * 0.012 * k, y + k * 0.2, z + random.nextGaussian() * 0.012 * k));
		}
	}

	/** One house, from that moment on. */
	void rise(double x, double y, double z, int often) {
		if (random.nextInt(often) == 0) {
			puff(new Vec3(x, y, z));
		}
	}

	/** Goes on for a twentieth of a second, so many blocks to the east of the village, from the first few of the houses. */
	void tick(int east, int many) {
		for (int i = 0; i < many; i++) {
			int[] house = HOUSES[i];
			Vec3 at = new Vec3(house[0] + east + 0.5, house[1], house[2] + 0.5);
			if (!begun) { // it has burnt for a while already
				for (int k = 0; k < 60; k++) {
					puff(at.add(random.nextGaussian() * 0.022 * k, k * 0.42, random.nextGaussian() * 0.022 * k));
				}
			}
			if (random.nextInt(3) == 0) {
				puff(at);
			}
		}
		begun = true;
	}

	private void puff(Vec3 at) {
		Particle puff = Minecraft.getInstance().particleEngine.createParticle(ParticleTypes.CAMPFIRE_SIGNAL_SMOKE, at.x + random.nextGaussian() * 0.7, at.y, at.z + random.nextGaussian() * 0.7, 0, 0.075, 0);
		if (puff instanceof SingleQuadParticle quad) {
			float grey = 0.26f + 0.16f * random.nextFloat();
			quad.setColor(grey, grey, grey * 1.04f);
			quad.scale(1.7f + 1.4f * random.nextFloat());
		}
	}
}
