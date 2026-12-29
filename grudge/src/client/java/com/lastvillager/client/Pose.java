package com.lastvillager.client;

import net.minecraft.world.phys.Vec3;

/**
 * How somebody holds themselves. All angles in degrees. Forward and outward are positive, and so is a head that looks up or
 * to its left; right comes before left.
 */
final class Pose {
	/** How high the hips are, around which all of it turns. */
	static final float HIPS = 0.7f;
	/** Half a leg. */
	private static final double LIMB = 0.35;
	private static final int X = 0;
	private static final int YAW = 3;
	private static final int CHEST = 7;
	private static final int HEAD = 10;
	private static final int WRIST = 13;
	private static final int ARM = 14;
	private static final int LEG = 22;
	private static final int MANY = 28;

	private final double[] all;
	/** Arms folded, as villagers have them. */
	boolean folded;
	/** Which armour is on: 1 helmet, 2 chestplate, 4 leggings, 8 boots. */
	int wears;
	/** How far above the head the helmet still is. */
	float lift;

	private Pose(double[] all) {
		this.all = all;
	}

	/** Standing there, arms down. */
	static Pose at(double x, double y, double z, double yaw) {
		Pose pose = new Pose(new double[MANY]);
		return pose.put(X, x, y, z, yaw);
	}

	private Pose put(int from, double... what) {
		System.arraycopy(what, 0, all, from, what.length);
		return this;
	}

	/** The whole of it: bows, tips over to its right, turns. */
	Pose lean(double forward, double right, double twist) {
		return put(YAW + 1, forward, right, twist);
	}

	/** What is above the hips: bows, turns to its left, tips over to its right. */
	Pose chest(double forward, double left, double right) {
		return put(CHEST, forward, left, right);
	}

	/** Looks up, to its left, tips over to its right. */
	Pose head(double up, double left, double right) {
		return put(HEAD, up, left, right);
	}

	/** What is in the hand: 0 as the game holds it, 90 as far along the arm as it goes. */
	Pose wrist(double along) {
		return put(WRIST, along);
	}

	/** The upper arm forward (180 is straight up), away from the body, turned outward, and the elbow bent. */
	Pose right(double forward, double out, double turn, double elbow) {
		return put(ARM, forward, out, turn, elbow);
	}

	Pose left(double forward, double out, double turn, double elbow) {
		return put(ARM + 4, forward, out, turn, elbow);
	}

	Pose legs(double rightForward, double rightOut, double rightKnee, double leftForward, double leftOut, double leftKnee) {
		return put(LEG, rightForward, rightOut, rightKnee, leftForward, leftOut, leftKnee);
	}

	Vec3 where() {
		return new Vec3(all[X], all[X + 1], all[X + 2]);
	}

	Pose folded() {
		folded = true;
		return this;
	}

	/** On the way from one to another. */
	static Pose between(Pose from, Pose to, double part) {
		double[] now = new double[MANY];
		for (int i = 0; i < MANY; i++) {
			double way = to.all[i] - from.all[i];
			if (i == YAW) {
				way = net.minecraft.util.Mth.wrapDegrees(way);
			}
			now[i] = from.all[i] + way * part;
		}
		Pose pose = new Pose(now);
		pose.folded = part < 0.5 ? from.folded : to.folded;
		pose.wears = to.wears;
		pose.lift = to.lift;
		return pose;
	}

	Pose moved(Vec3 to) {
		return keep(new Pose(all.clone()).put(X, to.x, to.y, to.z));
	}

	private Pose keep(Pose other) {
		other.folded = folded;
		other.wears = wears;
		other.lift = lift;
		return other;
	}

	/** Lower or higher, so that the foot that is lowest just touches the floor below it. */
	Pose onFloor(double floor) {
		double lowest = 99;
		for (int side = 0; side < 2; side++) {
			double thigh = Math.toRadians(leg(side, 0) - lean(0));
			double shin = thigh - Math.toRadians(leg(side, 2));
			double aside = Math.cos(Math.toRadians(leg(side, 1) + (side == 0 ? -1 : 1) * lean(1)));
			lowest = Math.min(lowest, HIPS - LIMB * aside * (Math.cos(thigh) + Math.cos(shin)));
		}
		return keep(new Pose(all.clone()).put(X + 1, floor - lowest));
	}

	float yaw() {
		return (float) all[YAW];
	}

	float lean(int axis) {
		return (float) all[YAW + 1 + axis];
	}

	float chest(int axis) {
		return (float) all[CHEST + axis];
	}

	float head(int axis) {
		return (float) all[HEAD + axis];
	}

	float wrist() {
		return (float) all[WRIST];
	}

	float arm(int side, int what) {
		return (float) all[ARM + 4 * side + what];
	}

	float leg(int side, int what) {
		return (float) all[LEG + 3 * side + what];
	}

	/** One pose after another, each at its time, and softly between them. */
	static final class Moves {
		private final java.util.List<double[]> rows = new java.util.ArrayList<>();
		private Keys keys;
		private boolean folded;

		Moves folded() {
			folded = true;
			return this;
		}

		Moves then(double when, Pose pose) {
			double[] row = new double[MANY + 1];
			row[0] = when;
			System.arraycopy(pose.all, 0, row, 1, MANY);
			rows.add(row);
			keys = null;
			return this;
		}

		Pose get(double t) {
			if (keys == null) {
				keys = new Keys(rows.toArray(double[][]::new));
			}
			double[] now = new double[MANY];
			for (int i = 0; i < MANY; i++) {
				now[i] = keys.get(t, i + 1);
			}
			Pose pose = new Pose(now);
			pose.folded = folded;
			return pose;
		}
	}
}
