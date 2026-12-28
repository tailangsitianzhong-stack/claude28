package com.budgetelytra.client;

import com.budgetelytra.BudgetElytra;
import com.budgetelytra.Terrain;
import com.budgetelytra.Thing;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Steve flies into the church, is flat from then on, comes over, turns himself into an elytra, and flies off with Alex: into the mountain. */
final class Script {
	/** He passes overhead, and is on the wall. */
	private static final int OVER = 50;
	private static final int SPLAT = 72;
	private static final int SLIPS = 84;
	private static final int DOWN = 122;
	private static final int PEELS = 126;
	private static final int LIES = 158;
	private static final int UP = 168;
	private static final int COMES = 188;
	private static final int THERE = 232;
	private static final int STRAINS = 238;
	private static final int POP = 250;
	private static final int DARTS = 268;
	private static final int ON = 276;
	/** The camera is outside from then on; they leave the ground; it is behind them. */
	private static final int OUT = 280;
	private static final int LIFTS = 304;
	private static final int BEHIND = 326;
	private static final int SEES = 522;
	private static final int CRASH = 552;
	static final int END = 640;

	private static final Vec3 WALL = new Vec3(-33.04, 70.2, -60.5);
	private static final Vec3 FOOT = new Vec3(-36.9, 63.02, -58.5);
	private static final double LOW = 66.4;
	private static final Vec3 CLIFF = new Vec3(73.9, 102, 50.9);

	/** Through all those places at those times, without a corner. */
	private record Curve(double[]... keys) {
		private Vec3 at(double t) {
			int i = 0;
			while (i < keys.length - 2 && t >= keys[i + 1][0]) {
				i++;
			}
			double from = keys[i][0];
			double long_ = keys[i + 1][0] - from;
			double p = Mth.clamp((t - from) / long_, 0, 1);
			double[] at = new double[3];
			for (int k = 1; k <= 3; k++) {
				double a = keys[i][k];
				double b = keys[i + 1][k];
				double va = way(i, k) * long_;
				double vb = way(i + 1, k) * long_;
				at[k - 1] = (2 * p * p * p - 3 * p * p + 1) * a + (p * p * p - 2 * p * p + p) * va + (3 * p * p - 2 * p * p * p) * b + (p * p * p - p * p) * vb;
			}
			return new Vec3(at[0], at[1], at[2]);
		}

		private double way(int i, int k) {
			int a = Math.max(0, i - 1);
			int b = Math.min(keys.length - 1, i + 1);
			return (keys[b][k] - keys[a][k]) / (keys[b][0] - keys[a][0]);
		}
	}

	private static final Curve COMING = new Curve(new double[] {10, -110, 92, -40}, new double[] {34, -72, 79, -47}, new double[] {OVER, -50, 71.4, -53}, new double[] {62, -41, 70.3, -57},
			new double[] {SPLAT, -33.6, 70.2, -60.5});
	private static final Curve FLIGHT = new Curve(new double[] {LIFTS, -42.5, 64.0, -55.8}, new double[] {312, -42.6, 66.2, -55.6}, new double[] {328, -42.0, 71.5, -52.5},
			new double[] {350, -37, 79, -40}, new double[] {374, -30, 82, -20}, new double[] {402, -25, 72.5, 6}, new double[] {426, -23.5, 65.6, 29}, new double[] {452, -19, 70, 51},
			new double[] {477, -5, 81, 65}, new double[] {502, 18, 92, 64}, new double[] {527, 46, 100, 56}, new double[] {CRASH, 73.4, 102, 50.9});

	private record Gaze(int from, float in, Function<Float, float[]> at) {}

	final List<Thing> things = new ArrayList<>();
	/** What happens once, at that moment. */
	final Map<Integer, List<Runnable>> events = new HashMap<>();
	final Map<Integer, Float> shakes = new HashMap<>();
	private final ClientLevel level;
	private final List<Gaze> gazes = new ArrayList<>();
	private final Vec3[] walk = new Vec3[OUT + 60];
	private final double[] gone = new double[walk.length];

	Script(ClientLevel level) {
		this.level = level;
		walks();
		looks();
		sounds();
		Thing broken = new Thing(BudgetElytra.THING, level);
		broken.stack = new ItemStack(Items.ELYTRA);
		broken.stack.setDamageValue(broken.stack.getMaxDamage() - 1);
		broken.pose = t -> {
			if (t < SPLAT || t > OUT) {
				return null;
			}
			float part = Math.min(1, (t - SPLAT) / 27);
			Vec3 lands = new Vec3(-36.6, Terrain.floor(-36.6, -63.4, 64) + 0.05, -63.4);
			Vec3 at = new Vec3(-33.4, 70.5, -61).lerp(lands, part).add(0, 5 * part * (1 - part), 0);
			return new Thing.Pose(at, 40 + 300 * part, 90 * part + 500 * part * (1 - part), 0, 0.9f);
		};
		things.add(broken);
	}

	// ---------------------------------------------------------------- Alex

	/** Along the path towards the church, and still where there is something to see. */
	private void walks() {
		double[][] way = {{0, -55.5, -50.5}, {40, -47.8, -52.2}, {74, -41.6, -56.4}, {92, -40.4, -57.3}, {196, -40.3, -57.4}, {226, -42.4, -55.9}, {400, -42.4, -55.9}};
		for (int t = 0; t < walk.length; t++) {
			double x = 0;
			double z = 0;
			for (int off = -3; off <= 3; off++) {
				double at = Mth.clamp(t + off, 0, 399);
				int i = 0;
				while (way[i + 1][0] <= at) {
					i++;
				}
				double part = (at - way[i][0]) / (way[i + 1][0] - way[i][0]);
				x += Mth.lerp(part, way[i][1], way[i + 1][1]) / 7;
				z += Mth.lerp(part, way[i][2], way[i + 1][2]) / 7;
			}
			double y = 0;
			for (int off = -2; off <= 2; off++) {
				y += Terrain.floor(x + off * 0.25, z, 64) / 5;
			}
			walk[t] = new Vec3(x, y, z);
			gone[t] = t == 0 ? 0 : gone[t - 1] + walk[t].subtract(walk[t - 1]).horizontalDistance();
		}
	}

	private Vec3 stands(float t) {
		int i = Mth.clamp(Mth.floor(t), 0, walk.length - 2);
		return walk[i].lerp(walk[i + 1], Mth.clamp(t - i, 0, 1));
	}

	private double gone(float t) {
		int i = Mth.clamp(Mth.floor(t), 0, walk.length - 2);
		return Mth.lerp(Mth.clamp(t - i, 0, 1), gone[i], gone[i + 1]);
	}

	/** Where they fly; it begins where she stands. */
	private Vec3 flies(float t) {
		Vec3 off = stands(OUT).subtract(FLIGHT.at(LIFTS)).scale(1 - Shot.smooth(LIFTS, 374, t));
		return FLIGHT.at(t).add(off);
	}

	Look alex(float t) {
		Look look = new Look();
		if (t < OUT) {
			float goes = Mth.clamp((float) (gone(t + 1) - gone(t - 1)) / 0.4f, 0, 1);
			look.at(stands(t), 0).turn(gaze(t)[0], 0, 0).walks(gone(t), goes);
			look.headless = true;
			// keep off
			float off = Shot.smooth(206, 214, t) * (1 - Shot.smooth(DARTS - 2, DARTS + 6, t));
			look.armsX = Mth.lerp(off, look.armsX, -82 + 5 * Mth.sin(t * 0.5f));
			look.armsX2 = Mth.lerp(off, look.armsX2, -78 + 5 * Mth.sin(t * 0.55f + 1));
			look.armsOut = -4 * off;
			return look;
		}
		if (t < CRASH) {
			float yaw = gaze(OUT - 1)[0];
			float up = Shot.smooth(LIFTS + 8, 346, t);
			Vec3 at = t < LIFTS ? stands(t) : flies(t);
			float lean = 0;
			float twist = 0;
			if (t > LIFTS) {
				Vec3 way = flies(Math.min(t + 1.5f, CRASH)).subtract(flies(t - 1.5f));
				float to = Shot.yaw(Vec3.ZERO, way);
				float turns = Mth.wrapDegrees(yawAt(t + 4) - yawAt(t - 4));
				yaw = Mth.rotLerp(Shot.smooth(LIFTS + 2, LIFTS + 24, t), yaw, to);
				lean = up * (84 + Shot.pitch(Vec3.ZERO, way) * 0.9f);
				twist = up * (Mth.clamp(turns * 1.5f, -48, 48) + 360 * Shot.smooth(378, 398, t));
			}
			float panics = Shot.smooth(SEES + 6, SEES + 10, t);
			float startled = Shot.smooth(LIFTS - 4, LIFTS + 2, t) * (1 - Shot.smooth(336, 352, t));
			look.at(at.add(0, 0.9 * up, 0), 0.9f * up).turn(yaw, lean, twist);
			look.headX = -72 * up + 14 * startled;
			look.headY = 62 * (Shot.smooth(OUT + 3, OUT + 7, t) - 2 * Shot.smooth(OUT + 11, OUT + 16, t) + Shot.smooth(LIFTS - 5, LIFTS, t));
			float wild = Math.max(startled, panics);
			look.armsX = -20 * startled + wild * 40 * Mth.sin(t * 1.3f);
			look.armsX2 = -20 * startled + wild * 40 * Mth.sin(t * 1.3f + 2.4f);
			look.armsOut = Mth.lerp(wild, up * (22 + 45 * Shot.smooth(404, 414, t) * (1 - Shot.smooth(440, 452, t))), 75 + 35 * Mth.sin(t * 1.1f));
			look.legsX = up * 6 * Mth.sin(t * 0.3f) + wild * 38 * Mth.sin(t * 1.0f);
			look.legsX2 = -look.legsX;
			look.legsOut = 4;
			look.shocked = t > LIFTS - 5 && t < 352 || t > SEES + 6;
			look.wings = Look.Wings.STEVE;
			look.open = Shot.smooth(OUT + 14, OUT + 20, t) * (1 - 0.2f * Shot.smooth(376, 384, t) * (1 - Shot.smooth(420, 428, t)));
			float beats = Shot.smooth(OUT + 16, OUT + 22, t) * (1 - Shot.smooth(346, 362, t)) + Shot.smooth(446, 452, t) * (1 - Shot.smooth(486, 496, t)) + 1.5f * panics;
			look.beat = beats * 34 * Mth.sin(t * (panics > 0 ? 1.9f : 0.62f)) + 3 * Mth.sin(t * 0.9f);
			look.sits = up;
			look.peeks = Shot.smooth(OUT + 5, OUT + 9, t) * (1 - Shot.smooth(LIFTS + 8, LIFTS + 16, t));
			look.neck = -62 * up + 4 * Mth.sin(t * 0.21f);
			// he hears something, looks where they are going, and back
			look.neckY = 14 * Mth.sin(t * 0.06f) * (1 - Shot.smooth(SEES - 14, SEES - 12, t)) + 180 * Shot.smooth(SEES - 12, SEES - 5, t) * (1 - Shot.smooth(SEES + 2, SEES + 6, t));
			return look;
		}
		return onCliff(look, t, 0, 0);
	}

	private float yawAt(float t) {
		t = Math.min(t, CRASH - 2);
		return Shot.yaw(flies(t - 1), flies(t + 1));
	}

	/** Flat, and slowly down. */
	private Look onCliff(Look look, float t, double higher, double aside) {
		boolean steve = higher != 0;
		float slips = Math.max(0, t - CRASH - (steve ? 26 : 17));
		double down = slips * 0.045 + 0.10 * Mth.sin(slips * 0.35f) * Math.min(1, slips / 10);
		double y = CLIFF.y + higher - (steve ? 1.15 : 1) * Math.max(0, down);
		double z = CLIFF.z + aside;
		float hits = Shot.smooth(CRASH, CRASH + 2.5f, t);
		look.at(new Vec3(cliff(y, z) - (steve ? 0.10 : 0.05), y, z), 0.9f).turn(steve ? 90 : -90, 0, 0);
		look.lean = steve ? -70 * (1 - hits) : 84 * (1 - hits);
		float wobbles = 1 + 0.32f * (float) Math.exp(-(t - CRASH) * 0.16f) * Mth.cos((t - CRASH) * 0.9f);
		look.flat(Mth.lerp(hits, 0.6f, 0.05f), 1.12f * wobbles, 1.02f * (2 - wobbles));
		float drags = Math.min(1, slips / 30); // what is wet sticks, and the arms stay behind
		look.spreads((steve ? 104 : 84) + 26 * drags, 28 - 10 * drags);
		look.roll = steve ? 17 + 5 * drags : -7 - 3 * drags;
		look.headZ = steve ? -14 : 9;
		look.shocked = t < CRASH + 60 || t % 16 > 2 && steve;
		return look;
	}

	/** Where the rock begins there, for somebody as large as that. */
	private static double cliff(double y, double z) {
		double all = 0;
		for (int off = -2; off <= 2; off++) {
			double first = 90;
			for (double dy = -0.9; dy <= 0.91; dy += 0.6) {
				for (double dz = -0.9; dz <= 0.91; dz += 0.6) {
					double x = 70;
					while (x < first && !Terrain.rock(new Vec3(x + 0.5, y + dy + off * 0.3, z + dz))) {
						x++;
					}
					first = Math.min(first, x);
				}
			}
			all += first / 5;
		}
		return all;
	}

	// ---------------------------------------------------------------- Steve

	Look steve(float t) {
		Look look = new Look();
		if (t < 10) {
			return null;
		}
		if (t < SPLAT) {
			Vec3 way = COMING.at(t + 1).subtract(COMING.at(t - 1));
			float wild = Shot.smooth(38, 56, t);
			look.at(COMING.at(t).add(0, 0.35 * Mth.sin(t * 0.33f), 0), 0.9f)
					.turn(Shot.yaw(Vec3.ZERO, way), 82 + 0.8f * Shot.pitch(Vec3.ZERO, way), 26 * Mth.sin(t * 0.31f) + 12 * wild * Mth.sin(t * 0.9f));
			look.headX = -66;
			look.armsX = wild * 30 * Mth.sin(t * 1.2f);
			look.armsX2 = -look.armsX;
			look.armsOut = 14 + 60 * wild + 25 * wild * Mth.sin(t);
			look.legsX = (10 + 25 * wild) * Mth.sin(t * 0.8f);
			look.legsX2 = -look.legsX;
			look.shocked = t > 58;
			look.wings = Look.Wings.ELYTRA;
			look.open = 0.95f + 0.05f * Mth.sin(t * 0.7f);
			return look;
		}
		float toHer = Shot.yaw(FOOT, stands(THERE));
		if (t < PEELS) {
			float hits = Shot.smooth(SPLAT, SPLAT + 2.5f, t);
			float part = Mth.clamp((t - SLIPS) / (DOWN - SLIPS), 0, 1);
			float slips = part + 0.045f * Mth.sin(part * Mth.TWO_PI * 3); // it sticks, and gives way again
			double y = Mth.lerp(slips, WALL.y, LOW);
			float wobbles = 1 + 0.35f * (float) Math.exp(-(t - SPLAT) * 0.2f) * Mth.cos((t - SPLAT) * 0.95f);
			look.at(new Vec3(WALL.x, y, WALL.z), 0.9f).turn(-90, 82 * (1 - hits), 0).flat(Mth.lerp(hits, 0.6f, 0.05f), 1.12f * wobbles, 1.02f * (2 - wobbles));
			look.spreads(96 + 40 * part, 26 - 14 * part);
			look.roll = 6 - 6 * part + 3 * Mth.sin(part * 14);
			look.headZ = 10 * (1 - part);
			return look;
		}
		look.flat(0.05f, 1.1f, 1.02f);
		if (t < UP) { // off the wall, and down like a leaf
			float part = Mth.clamp((t - PEELS) / (LIES - PEELS), 0, 1);
			float loose = Shot.smooth(0, 0.28f, part);
			float swing = Mth.sin(part * Mth.TWO_PI * 1.6f) * Shot.smooth(0.05f, 0.25f, part) * (1 - Shot.smooth(0.8f, 1, part));
			float tilt = Mth.cos(part * Mth.TWO_PI * 1.6f) * Shot.smooth(0.1f, 0.3f, part) * (1 - Shot.smooth(0.85f, 1, part));
			Vec3 at = new Vec3(WALL.x, LOW, WALL.z).lerp(FOOT.add(-0.9, 0.03, 0), part);
			float after = Math.max(0, t - LIES);
			float bounce = after > 3 ? 5 * Mth.sin((after - 3) * 1.7f) * (UP - t) / 6 : 0; // is anything broken?
			look.at(at.add(-0.8 * Mth.sin(part * Mth.PI), 0.5 * tilt * tilt * (1 - part), 1.3 * swing), 0.9f);
			look.turn(-90, -89.5f * loose + 22 * swing, 0).spreads(136 - 60 * part, 12 + 8 * part);
			look.roll = 34 * tilt;
			look.headX = -30 * loose * (1 - part) + bounce;
			look.armsX = -26 * swing + bounce;
			look.armsX2 = 26 * swing - bounce;
			return look;
		}
		Vec3 from = FOOT;
		Vec3 stop = stands(THERE).add(Vec3.directionFromRotation(0, toHer + 180).scale(2.7));
		if (t < COMES) {
			float rises = springs((t - UP) / 9);
			float round = Shot.smooth(UP + 11, COMES, t);
			look.at(from, 0).turn(-90 + Mth.wrapDegrees(toHer + 90) * round, -89.5f * (1 - rises), 0).spreads(76 - 66 * Math.min(1, rises), 20 - 17 * Math.min(1, rises));
			look.headX = 16 * Mth.sin((t - UP) * 0.8f) * Math.max(0, 1 - (t - UP) / 22);
			look.armsX = 25 * Mth.sin((t - UP) * 0.7f) * Math.max(0, 1 - (t - UP) / 24);
			look.armsX2 = -look.armsX;
			return look;
		}
		if (t < POP) {
			float part = Mth.clamp((t - COMES) / (THERE - COMES), 0, 1);
			float goes = Shot.smooth(COMES, COMES + 5, t) * (1 - Shot.smooth(THERE - 4, THERE + 2, t));
			Vec3 at = from.lerp(stop, part);
			double far = part * from.distanceTo(stop);
			float gust = Mth.clamp((t - 206) / 13, 0, 1); // there is some wind
			float strains = Shot.smooth(STRAINS, STRAINS + 7, t);
			float shivers = strains * Mth.sin(t * 2.6f);
			look.at(new Vec3(at.x, floor(at) + 0.02 + goes * 0.12 * Math.abs(Mth.sin((float) far * 2.66f)) + 0.5 * Mth.sin(gust * Mth.PI), at.z), 0);
			look.turn(toHer + goes * 20 * Mth.sin(t * 0.23f) + 360 * gust * gust * (3 - 2 * gust) + 5 * shivers, goes * 9 * Mth.sin(t * 0.41f) + 3 * goes, 0);
			look.walks(far, 1.1f * goes);
			look.armsX += goes * 26 * Mth.sin(t * 0.62f);
			look.armsX2 += goes * 26 * Mth.sin(t * 0.55f + 1.4f);
			look.spreads(6 + 40 * Mth.sin(gust * Mth.PI) + 78 * strains, 3 + 22 * strains);
			look.headX = goes * 15 * Mth.sin(t * 0.7f);
			look.headZ = goes * 9 * Mth.sin(t * 0.37f) + 6 * shivers;
			look.roll = goes * 5 * Mth.sin(t * 0.34f);
			look.flat(0.05f, 1.1f + 0.35f * strains + 0.05f * shivers, 1.02f - 0.36f * strains);
			look.shocked = strains > 0.4f;
			return look;
		}
		if (t < ON) {
			Vec3 her = stands(t).add(0, 1.45, 0);
			Vec3 hangs = new Vec3(stop.x, floor(stop) + 1.65 + 0.12 * Mth.sin((t - POP) * 0.62f), stop.z);
			float darts = Shot.smooth(DARTS, ON, t);
			Vec3 side = Vec3.directionFromRotation(0, toHer + 90);
			Vec3 behind = her.add(Vec3.directionFromRotation(0, toHer).scale(0.6));
			look.at(hangs.lerp(behind, darts).add(side.scale(1.5 * Mth.sin(darts * Mth.PI))), 1.4f);
			look.turn(toHer + 180 + 25 * Mth.sin(darts * Mth.PI), 0, 0);
			look.body = false;
			look.wings = Look.Wings.STEVE;
			look.open = 1.15f * springs((t - POP) / 7);
			look.beat = 30 * Mth.sin((t - POP) * (0.62f + 0.5f * darts));
			look.neckY = 10 * Mth.sin((t - POP) * 0.4f);
			look.shocked = t < POP + 5;
			return look;
		}
		if (t < CRASH) {
			return null;
		}
		look.turn(0, 0, 0);
		return onCliff(look, t, 0.55, -0.55);
	}

	private static double floor(Vec3 at) {
		double y = 0;
		for (int i = -1; i <= 1; i++) {
			for (int j = -1; j <= 1; j++) {
				y += Terrain.floor(at.x + i * 0.3, at.z + j * 0.3, 64) / 9;
			}
		}
		return y;
	}

	private static float springs(float x) {
		return x <= 0 ? 0 : 1 - (float) Math.exp(-3.2f * x) * Mth.cos(x * 5.5f);
	}

	// ---------------------------------------------------------------- the camera

	private void looks() {
		gaze(0, 1, at(new Vec3(-33, 67.5, -57)));
		gaze(27, 11, at(new Vec3(-38, 74.5, -55))); // where does that come from
		gaze(OVER + 3, 7, t -> to(t, t < SPLAT ? COMING.at(Math.min(t + 0.5f, SPLAT)) : WALL));
		gaze(SLIPS + 4, 10, t -> to(t, steve(Math.min(t, UP)).at));
		gaze(UP - 1, 9, t -> to(t, steve(Math.max(UP, Math.min(t - 2, POP - 1))).at.add(0, 1.35, 0)));
		gaze(POP + 1, 6, t -> to(t, steve(Mth.clamp(t - 1, POP, ON - 1)).at.add(0, 0.05, 0)));
	}

	private void gaze(int from, float in, Function<Float, float[]> at) {
		gazes.add(new Gaze(from, in, at));
	}

	private Function<Float, float[]> at(Vec3 to) {
		return t -> to(t, to);
	}

	private float[] to(float t, Vec3 to) {
		Vec3 eye = stands(t).add(0, 1.62, 0);
		return new float[] {Shot.yaw(eye, to), Mth.clamp(Shot.pitch(eye, to), -72, 72)};
	}

	/** Where she looks: from one thing to the next as a hand moves a mouse, a little too far, and never quite still. */
	private float[] gaze(float t) {
		float yaw = 0;
		float pitch = 0;
		boolean first = true;
		for (Gaze gaze : gazes) {
			if (t < gaze.from && !first) {
				break;
			}
			float[] to = gaze.at.apply(t);
			float part = first ? 1 : swings((t - gaze.from) / gaze.in);
			yaw += Mth.wrapDegrees(to[0] - yaw) * part;
			pitch += (to[1] - pitch) * part;
			first = false;
		}
		return new float[] {yaw + 0.9f * Mth.sin(t * 0.053f) + 0.45f * Mth.sin(t * 0.139f + 1), pitch + 0.6f * Mth.sin(t * 0.047f + 2) + 0.3f * Mth.sin(t * 0.121f)};
	}

	private static float swings(float x) {
		if (x >= 2.2f) {
			return 1;
		}
		float there = x >= 1 ? 1 : x * x * x * (10 - 15 * x + 6 * x * x);
		return there + (x > 0.6f ? 0.045f * Mth.sin((x - 0.6f) * Mth.PI / 0.8f) * (float) Math.exp(-(x - 0.6f) * 1.6f) * (1 - Shot.smooth(1.6f, 2.2f, x)) : 0);
	}

	Shot shot(float t) {
		if (t < OUT) {
			float[] way = gaze(t);
			float goes = Mth.clamp((float) (gone(t + 1) - gone(t - 1)) / 0.4f, 0, 1);
			float far = (float) gone(t);
			Vec3 ahead = Vec3.directionFromRotation(0, way[0]);
			double sway = 0.035 * goes * Mth.sin(far * 2.66f);
			Vec3 eye = stands(t).add(ahead.scale(0.12)).add(-ahead.z * sway, 1.62 + 0.05 * goes * Math.abs(Mth.sin(far * 2.66f)), ahead.x * sway);
			float knock = t > ON - 1 ? 5 * (float) Math.exp(-(t - ON + 1) * 0.5f) * Mth.sin((t - ON + 1) * 1.6f) : 0;
			float near = Shot.smooth(58, 80, t) * (1 - Shot.smooth(COMES, COMES + 30, t));
			return new Shot(eye, way[0], way[1] + knock, 74 - 20 * near);
		}
		if (t < BEHIND) {
			Vec3 her = stands(OUT);
			Vec3 ahead = Vec3.directionFromRotation(0, gaze(OUT - 1)[0]);
			Vec3 eye = her.add(ahead.scale(2.9)).add(-ahead.z * 1.0, 1.35, ahead.x * 1.0);
			Vec3 up = t < LIFTS ? her : flies(Math.max(LIFTS, t - 1.5f));
			return Shot.of(eye, up.add(0, 1.25, 0), 68);
		}
		float now = Math.min(t, CRASH);
		Vec3 eye = Vec3.ZERO;
		Vec3 to = Vec3.ZERO;
		for (int off = -4; off <= 4; off++) {
			float at = Mth.clamp(now + off, LIFTS + 2, CRASH);
			Vec3 her = flies(at).add(0, 0.9, 0);
			Vec3 way = flies(Math.min(at + 4, CRASH)).subtract(flies(at - 8)).normalize();
			eye = eye.add(her.subtract(way.scale(3.5)).add(0, 1.35, 0).scale(1 / 9.0));
			to = to.add(her.add(way.scale(3)).add(0, 0.35, 0).scale(1 / 9.0));
		}
		float after = Math.max(0, t - CRASH);
		if (after > 0) { // it comes to rest a little nearer, and goes down with them
			Look both = alex(t);
			float rests = Shot.smooth(0, 26, after);
			Vec3 middle = both.at.add(0, 0.25, -0.25);
			eye = eye.lerp(new Vec3(CLIFF.x - 3.5, middle.y + 0.35, CLIFF.z - 0.7), rests);
			to = to.lerp(middle, Shot.smooth(0, 9, after));
		}
		float swift = Shot.smooth(BEHIND, 372, t);
		return Shot.of(eye, to, 70 + 8 * swift - 20 * Shot.smooth(0, 30, after));
	}

	// ---------------------------------------------------------------- what is heard

	/** How loud and how high the air is; tools/film_sound.py knows the same. */
	float[] wind(float t) {
		if (t < SPLAT) {
			return new float[] {0.75f * Shot.smooth(14, OVER + 2, t) - 0.3f * Shot.smooth(OVER + 4, SPLAT, t), 1.35f - 0.3f * Shot.smooth(OVER - 4, SPLAT, t)};
		}
		if (t < LIFTS || t >= CRASH) {
			return new float[] {0, 1};
		}
		float dives = Shot.smooth(380, 415, t) * (1 - Shot.smooth(440, 465, t));
		float ends = Shot.smooth(SEES, CRASH, t);
		return new float[] {0.4f * Shot.smooth(LIFTS, 345, t) + 0.15f * dives + 0.35f * ends, 0.95f + 0.15f * dives + 0.25f * ends};
	}

	private void sounds() {
		for (int t = 4; t < 160; t += 1) {
			if (Math.floor(gone[t] / 1.5) > Math.floor(gone[t - 1] / 1.5)) {
				Vec3 at = walk[t];
				sound(t, SoundEvents.GRASS_STEP, at, 0.3f, 1);
			}
		}
		at(1, () -> net.minecraft.client.Minecraft.getInstance().getSoundManager().play(new Wind(this)));
		at(OVER - 3, () -> Scene.near(SoundEvents.ENDER_DRAGON_FLAP, 0.30f, 0.98f));
		sound(60, SoundEvents.PLAYER_HURT, COMING.at(60), 0.8f, 1.35f);
		at(SPLAT, () -> {
			slap(WALL, Blocks.COBBLESTONE.defaultBlockState());
			Scene.sound(SoundEvents.ITEM_BREAK.value(), WALL, 0.7f, 0.8f);
		});
		shakes.put(SPLAT, 1.3f);
		slides(SLIPS, DOWN, 11);
		sound(PEELS, SoundEvents.BOOK_PAGE_TURN, WALL, 1, 0.7f);
		sound(PEELS + 11, SoundEvents.BOOK_PAGE_TURN, FOOT, 0.7f, 0.9f);
		sound(PEELS + 21, SoundEvents.BOOK_PAGE_TURN, FOOT, 0.7f, 1);
		at(LIES, () -> {
			Scene.sound(SoundEvents.WOOL_FALL, FOOT, 1, 1.3f);
			Scene.sound(SoundEvents.BOOK_PAGE_TURN, FOOT, 1, 1.1f);
		});
		sound(LIES + 5, SoundEvents.BOOK_PAGE_TURN, FOOT, 0.6f, 1.7f);
		sound(UP, SoundEvents.BOOK_PAGE_TURN, FOOT, 1, 1.2f);
		sound(UP + 5, SoundEvents.CHICKEN_EGG, FOOT, 0.6f, 0.6f);
		sound(UP + 13, SoundEvents.BOOK_PAGE_TURN, FOOT, 0.8f, 1.4f);
		for (int t = COMES + 3; t < THERE; t += 9) {
			int now = t;
			at(t, () -> Scene.sound(SoundEvents.BOOK_PAGE_TURN, steve(now).at, 0.75f, 1.35f + now % 4 * 0.08f));
		}
		at(205, () -> Scene.near(SoundEvents.ENDER_DRAGON_FLAP, 0.18f, 0.84f));
		for (int t = STRAINS; t < POP; t += 3) {
			int now = t;
			at(t, () -> Scene.near(SoundEvents.SPONGE_ABSORB, 0.5f, 0.9f + (now - STRAINS) * 0.06f));
		}
		at(POP, () -> {
			Vec3 at = steve(POP).at;
			Scene.sound(SoundEvents.CHICKEN_EGG, at, 1, 0.5f);
			Scene.sound(SoundEvents.ARMOR_EQUIP_ELYTRA.value(), at, 1, 1.2f);
			Scene.particles(ParticleTypes.POOF, at.add(0, -0.4, 0), 9, 0.9);
		});
		for (int t = POP + 5; t < ON; t += 10) {
			int now = t;
			at(t, () -> Scene.sound(SoundEvents.ENDER_DRAGON_FLAP, steve(Math.min(now, ON - 1)).at, 0.45f, 1.8f));
		}
		at(ON, () -> {
			Scene.near(SoundEvents.ARMOR_EQUIP_ELYTRA.value(), 0.9f, 0.9f);
			Scene.near(SoundEvents.WOOL_PLACE, 0.7f, 1);
		});
		shakes.put(ON, 1.6f);
		at(OUT + 15, () -> Scene.near(SoundEvents.ENDER_DRAGON_FLAP, 0.36f, 1.26f));
		for (int t = LIFTS - 2; t < 356; t += 10) {
			at(t, () -> Scene.near(SoundEvents.ENDER_DRAGON_FLAP, 0.36f, 1.33f));
		}
		sound(LIFTS + 3, SoundEvents.PLAYER_HURT, stands(OUT), 0.7f, 1.6f);
		at(380, () -> Scene.near(SoundEvents.ENDER_DRAGON_FLAP, 0.24f, 0.84f));
		for (int t = 418; t < 436; t++) {
			int now = t;
			at(t, () -> {
				Vec3 at = flies(now);
				if (now == 420 || now == 429) {
					Scene.sound(SoundEvents.PLAYER_SPLASH, at, 0.5f, 1.3f);
				}
				Scene.particles(ParticleTypes.SPLASH, new Vec3(at.x, 63.1, at.z), 10, 0.8);
			});
		}
		for (int t = 450; t < 490; t += 10) {
			at(t, () -> Scene.near(SoundEvents.ENDER_DRAGON_FLAP, 0.27f, 1.33f));
		}
		at(SEES + 6, () -> Scene.near(SoundEvents.PLAYER_HURT, 0.6f, 1.5f));
		for (int t = SEES + 8; t < CRASH - 1; t += 3) {
			at(t, () -> Scene.near(SoundEvents.ENDER_DRAGON_FLAP, 0.33f, 1.89f));
		}
		at(CRASH, () -> slap(CLIFF, Blocks.STONE.defaultBlockState()));
		at(CRASH + 1, () -> Scene.near(SoundEvents.SLIME_BLOCK_PLACE, 0.9f, 0.6f));
		shakes.put(CRASH, 4.5f);
		slides(CRASH + 17, END - 8, 13);
	}

	private void slap(Vec3 at, net.minecraft.world.level.block.state.BlockState wall) {
		Scene.near(SoundEvents.SLIME_ATTACK, 0.9f, 0.8f);
		Scene.near(SoundEvents.MUD_BREAK, 0.8f, 0.7f);
		Scene.near(SoundEvents.PLAYER_BIG_FALL, 0.9f, 0.8f);
		Scene.near(SoundEvents.PLAYER_HURT, 0.6f, 0.9f);
		Scene.particles(new BlockParticleOption(ParticleTypes.BLOCK, wall), at.add(-0.3, 0, 0), 45, 1.0);
		Scene.particles(ParticleTypes.POOF, at.add(-0.4, 0, 0), 6, 1.3);
	}

	/** The squeak of somebody flat on something hard. */
	private void slides(int from, int to, int every) {
		for (int t = from; t < to; t += every) {
			float pitch = 1.7f - 0.6f * (t - from) / (to - from);
			at(t, () -> {
				Scene.near(SoundEvents.SPONGE_ABSORB, 0.75f, pitch);
				Scene.near(SoundEvents.HONEY_BLOCK_SLIDE, 1, pitch);
			});
		}
	}

	private void at(int t, Runnable does) {
		events.computeIfAbsent(t, x -> new ArrayList<>()).add(does);
	}

	private void sound(int t, SoundEvent sound, Vec3 where, float volume, float pitch) {
		at(t, () -> Scene.sound(sound, where, volume, pitch));
	}
}
