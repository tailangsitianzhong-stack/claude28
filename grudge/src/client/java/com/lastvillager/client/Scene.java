package com.lastvillager.client;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Random;
import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.phys.Vec3;

/** A clip that is cut from several shots and in which things happen at their times. */
abstract class Scene extends Clip {
	private record Cue(double when, Runnable does) {}

	private record Cut(float from, double[] numbers, double[] upright) {}

	protected final Random random = new Random(8);
	private final List<Cut> cuts = new ArrayList<>();
	private final List<Cue> cues = new ArrayList<>();
	private final List<double[]> shakes = new ArrayList<>();
	private int next;

	Scene(int stand, float from, float to) {
		super(stand, from, to);
	}

	protected static double[] at(double... numbers) {
		return numbers;
	}

	protected static Vec3 v(double x, double y, double z) {
		return new Vec3(x, y, z);
	}

	/** From when; where from and to, looking where from and to, how wide; and how wide on an upright screen. */
	protected void cut(double from, double[] numbers, double tall) {
		double[] upright = numbers.clone();
		upright[12] = tall;
		cut(from, numbers, upright);
	}

	/** The same, but on an upright screen it is seen from elsewhere. */
	protected void cut(double from, double[] numbers, double[] upright) {
		cuts.add(new Cut((float) from, numbers, upright));
	}

	protected void cue(double when, Runnable does) {
		cues.add(new Cue(when, does));
	}

	protected void shake(double when, double much) {
		shakes.add(new double[] {when, much});
	}

	@Override
	Shot shot(float t, boolean upright) {
		int i = cuts.size() - 1;
		while (i > 0 && t < cuts.get(i).from) {
			i--;
		}
		Cut cut = cuts.get(i);
		float until = i == cuts.size() - 1 ? to : cuts.get(i + 1).from;
		double[] now = upright ? cut.upright : cut.numbers;
		double part = (t - cut.from) / (until - cut.from);
		Vec3 eye = new Vec3(now[0], now[1], now[2]).lerp(new Vec3(now[3], now[4], now[5]), part);
		Vec3 at = new Vec3(now[6], now[7], now[8]).lerp(new Vec3(now[9], now[10], now[11]), part);
		// the ground shakes; and a hand holds the camera
		double shake = 0;
		for (double[] one : shakes) {
			double ago = t - one[0];
			shake += ago < 0 || ago > 0.9 ? 0 : one[1] * Math.exp(-ago * 6);
		}
		double sway = 0.012 * eye.distanceTo(at);
		at = at.add(Math.sin(t * 1.7) * sway + Math.sin(t * 71) * shake, Math.sin(t * 2.3 + 1) * sway + Math.sin(t * 83) * shake, Math.cos(t * 1.9) * sway + Math.sin(t * 77 + 1) * shake);
		return Shot.of(eye, at, (float) (Math.sin(t * 65) * shake * 12), (float) now[12]);
	}

	/** Who plays, and what happens when. */
	abstract void play(List<Role> cast);

	@Override
	final List<Role> cast() {
		cues.clear();
		shakes.clear();
		next = 0;
		List<Role> cast = new ArrayList<>();
		play(cast);
		cues.sort(Comparator.comparingDouble(Cue::when));
		return cast;
	}

	@Override
	void tick(float t) {
		for (; next < cues.size() && cues.get(next).when <= t; next++) {
			cues.get(next).does.run();
		}
	}

	protected static void add(ParticleOptions what, Vec3 at, double x, double y, double z) {
		Minecraft.getInstance().level.addParticle(what, true, true, at.x, at.y, at.z, x, y, z);
	}

	protected void burst(ParticleOptions what, int many, Vec3 at, double wide, double fast) {
		for (int i = 0; i < many; i++) {
			add(what, at.add(random.nextGaussian() * wide, random.nextGaussian() * wide, random.nextGaussian() * wide), random.nextGaussian() * fast, random.nextGaussian() * fast, random.nextGaussian() * fast);
		}
	}

	protected void hit(Vec3 at) {
		for (int i = 0; i < 9; i++) {
			add(ParticleTypes.CRIT, at.add(random.nextGaussian() * 0.25, 1.2 + random.nextGaussian() * 0.35, random.nextGaussian() * 0.25), random.nextGaussian() * 0.35, random.nextDouble() * 0.4, random.nextGaussian() * 0.35);
		}
	}

	protected void poof(Vec3 at, double wide, double high) {
		for (int i = 0; i < 20; i++) {
			add(ParticleTypes.POOF, at.add((random.nextDouble() * 2 - 1) * wide, random.nextDouble() * high * 0.6, (random.nextDouble() * 2 - 1) * wide), random.nextGaussian() * 0.02, random.nextGaussian() * 0.02, random.nextGaussian() * 0.02);
		}
	}

	/** Ashes in the air around the camera. */
	protected void ashes(float t, int many) {
		Vec3 eye = shot(t, false).eye();
		for (int i = 0; i < many; i++) {
			add(ParticleTypes.WHITE_ASH, eye.add(random.nextGaussian() * 5, random.nextDouble() * 3 - 1, random.nextGaussian() * 5), 0.02 + random.nextGaussian() * 0.02, 0.03, random.nextGaussian() * 0.02);
		}
	}
}
