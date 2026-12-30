package com.eyecontact.client;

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
	private final List<double[]> kicks = new ArrayList<>();
	private Keys[] flies;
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

	/** A camera that flies: when after the beginning, where, looking where, tilted how much, how wide; and the same for an upright screen. */
	protected void fly(double[][] wide, double[][] tall) {
		flies = new Keys[] {new Keys(wide), new Keys(tall)};
	}

	/** Then the picture jumps at one, and back. */
	protected void kick(double when, double much) {
		kicks.add(new double[] {when, much});
	}

	/** How much wider or narrower it is seen by that. */
	protected float kicked(float t) {
		double lens = 1;
		for (double[] one : kicks) {
			double ago = t - one[0];
			lens -= ago < 0 || ago > 1 ? 0 : one[1] * Math.exp(-ago * 9);
		}
		return (float) lens;
	}

	/** What a pair of eyes meets, no farther away than that; his eyes hold every look that comes near. */
	protected static Gaze meet(Gaze gaze, Gaze his, double far, boolean walls) {
		Vec3 from = gaze.middle();
		Vec3 way = Gaze.way(gaze.yaw(), gaze.pitch());
		Vec3 at = from;
		for (double s = 0; s < far; s += 0.04) {
			at = from.add(way.scale(s));
			if (at.distanceTo(his.middle()) < 0.33) {
				return gaze.to(his.middle(), true);
			}
			if (walls && com.eyecontact.Terrain.solid(at.x, at.y, at.z)) {
				break;
			}
		}
		return gaze.to(at, false);
	}

	protected void cue(double when, Runnable does) {
		cues.add(new Cue(when, does));
	}

	protected void shake(double when, double much) {
		shakes.add(new double[] {when, much});
	}

	@Override
	Shot shot(float t, boolean upright) {
		if (flies != null) {
			Keys keys = flies[upright ? 1 : 0];
			double u = t - from;
			double hit = 0;
			for (double[] one : shakes) {
				double ago = t - one[0];
				hit += ago < 0 || ago > 0.9 ? 0 : one[1] * Math.exp(-ago * 7);
			}
			Vec3 at = v(keys.get(u, 4), keys.get(u, 5), keys.get(u, 6)).add(Math.sin(t * 71) * hit, Math.sin(t * 83) * hit, Math.sin(t * 77 + 1) * hit);
			return Shot.of(v(keys.get(u, 1), keys.get(u, 2), keys.get(u, 3)), at, (float) (keys.get(u, 7) + Math.sin(t * 65) * hit * 12), (float) keys.get(u, 8) * kicked(t));
		}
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
		kicks.clear();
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

	/** What is always in the air around an enderman. */
	protected void portal(Vec3 at) {
		for (int i = 0; i < 2; i++) {
			add(ParticleTypes.PORTAL, at.add((random.nextDouble() - 0.5) * 0.6, random.nextDouble() * 2.9 - 0.25, (random.nextDouble() - 0.5) * 0.6), (random.nextDouble() - 0.5) * 2, -random.nextDouble(), (random.nextDouble() - 0.5) * 2);
		}
	}
}
