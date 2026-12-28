package com.fastest.client;

import com.fastest.Terrain;
import java.util.function.DoubleUnaryOperator;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** Who's the fastest? All of it, by the tick, from the beginning of the music to its end. */
final class Script {
	static final int END = 643;
	/** Steve is in the picture; beside them; with the boat; and gone. */
	static final float COMES = Field.HUSH;
	static final float BESIDE = Beat.at(18);
	static final float WITH = Beat.at(23);
	static final float OFF = Beat.at(27);
	static final float PAST = Beat.at(29);
	static final float WATER = Beat.at(31);
	static final float CLIFF = Beat.at(33);
	static final float LEAP = Beat.at(35);
	static final float SEA = Beat.at(37);
	static final float WIDE = Beat.at(41);
	static final float SKY = Beat.at(43);
	private static final Vec3 HIGH = new Vec3(170.5, 199, 0.5);

	/** Where the player has to be so that what is seen is loaded: from which tick on, and at which x. */
	static final float[][] STANDS = {{-9999, 150}, {330, 260}, {Field.AGAIN, 420}, {OFF, 560}, {PAST, 640}, {WATER, 800}, {CLIFF, 960}, {470, 1040}, {LEAP, 1180}, {497, 1250},
			{SEA, 1400}, {Field.LAP - 4, 170}};

	/** One run without a cut: where he is, how high, and how far his legs have gone. */
	private record Leg(float from, DoubleUnaryOperator x, DoubleUnaryOperator y, DoubleUnaryOperator z, double cadence) {}

	final Field field;
	private final Leg[] legs;
	private final double[] ground;
	private static final int GROUND_FROM = 320;
	private static final int GROUND_TO = 1700;
	private final double rabbit;
	private final double horse;
	private final double boat;

	Script(ClientLevel level) {
		field = new Field(level);
		float still = (COMES + BESIDE) / 2;
		rabbit = field.x(Field.Who.RABBIT, still);
		horse = field.x(Field.Who.HORSE, still);
		boat = field.x(Field.Who.BOAT, WITH + 10);
		ground = smoothGround();

		Curve through = new Curve(COMES, rabbit - 88, BESIDE - 3, rabbit + 1, BESIDE + 4, rabbit + 15, WITH - 12, boat - 38, WITH + 1, boat - 1.5,
				WITH + 6, boat - 0.4, Field.AGAIN - 5, boat + 0.7, Field.AGAIN, boat + 4, Field.AGAIN + 9, boat + 62);
		// in and out between them, always on the other side
		Curve weave = new Curve(rabbit - 88, 0, rabbit - 4, -0.7, side(Field.Who.WALKER), 1.2, side(Field.Who.JUMPER), -0.9, side(Field.Who.CAT), -0.7, horse, -0.2, horse + 14, 0.2,
				side(Field.Who.FLYER), 0.6, boat - 12, 1.6, boat, 1.7, boat + 60, 0);
		Curve plain = new Curve(OFF, 508, PAST, 580, WATER, 668);
		Curve river = new Curve(WATER, 668, CLIFF, 768);
		Curve cliff = new Curve(CLIFF, 886, CLIFF + 7, 930, CLIFF + 21, 966, LEAP, 1006);
		Curve leap = new Curve(LEAP, 1062, LEAP + 6, 1096, SEA, 1262);
		Curve air = new Curve(1062, 124.6, 1075, 125.6, 1092, 125.9, 1130, 128, 1165, 124.5, 1205, 107, 1240, 78, 1262, 63);
		Curve sea = new Curve(SEA, 1262, SEA + 12, 1352, Field.LAP, 1476);
		Curve lap = new Curve(Field.LAP, 70, Field.BANG, 201, Field.BANG + 4, 268, Field.BANG + 40, 1200);
		legs = new Leg[] {
			new Leg(COMES, through::get, t -> Field.GROUND + over(through.get(t)), t -> weave.get(through.get(t)), 1.8),
			new Leg(OFF, plain::get, t -> ground(plain.get(t)), t -> 0.5, 2.0),
			new Leg(WATER, river::get, t -> ground(river.get(t)), t -> 0.5, 2.0),
			new Leg(CLIFF, cliff::get, t -> ground(cliff.get(t)), t -> 0.5, 2.0),
			new Leg(LEAP, leap::get, t -> Math.max(62.95, air.get(leap.get(t))), t -> 0.5, 1.7),
			new Leg(SEA, sea::get, t -> 62.95, t -> 0.5, 2.2),
			new Leg(Field.LAP, lap::get, t -> Field.GROUND, t -> 0, 2.2),
		};
	}

	private double side(Field.Who who) {
		return field.x(who, (COMES + BESIDE) / 2);
	}

	/** A leap over the horse. */
	private double over(double x) {
		double part = (x - horse + 9) / 18;
		return part <= 0 || part >= 1 ? 0 : 2.5 * Mth.square(Mth.sin((float) (part * Math.PI)));
	}

	/** What he runs on, without every single block of it; water is as good as any ground. */
	private static double[] smoothGround() {
		double[] raw = new double[GROUND_TO - GROUND_FROM];
		double near = 67;
		for (int i = 0; i < raw.length; i++) {
			near = Math.max(62.95, Terrain.floor(GROUND_FROM + i + 0.5, 0.5, near));
			raw[i] = near;
		}
		double[] smooth = new double[raw.length];
		for (int i = 0; i < raw.length; i++) {
			double sum = 0;
			double weights = 0;
			for (int k = -6; k <= 6; k++) {
				double weight = Math.exp(-k * k / 10.0);
				// rather a little above it than in it
				sum += weight * Math.max(raw[Mth.clamp(i + k, 0, raw.length - 1)], raw[i] - 0.5);
				weights += weight;
			}
			smooth[i] = sum / weights;
		}
		return smooth;
	}

	private double ground(double x) {
		double at = Mth.clamp(x - 0.5 - GROUND_FROM, 0, ground.length - 1.001);
		int i = (int) at;
		return Mth.lerp(at - i, ground[i], ground[i + 1]);
	}

	private Leg leg(float t) {
		Leg found = null;
		for (Leg leg : legs) {
			found = t >= leg.from ? leg : found;
		}
		return found;
	}

	/** Null while he is not there. */
	Pose steve(float t) {
		if (t >= SKY) {
			return sky(t);
		}
		Leg leg = leg(t);
		return leg == null ? null : steve(leg, t);
	}

	/** Where he was before, as if there had never been a cut. */
	Pose steve(float now, float then) {
		if (now >= SKY) {
			return sky(then);
		}
		Leg leg = leg(now);
		return leg == null ? null : steve(leg, then);
	}

	private Pose steve(Leg leg, float t) {
		Vec3 at = new Vec3(leg.x.applyAsDouble(t), leg.y.applyAsDouble(t), leg.z.applyAsDouble(t));
		double before = leg.x.applyAsDouble(t - 0.5);
		double after = leg.x.applyAsDouble(t + 0.5);
		double speed = after - before;
		double climb = leg.y.applyAsDouble(t + 0.5) - leg.y.applyAsDouble(t - 0.5);
		float yaw = -90 + (float) Math.toDegrees(Math.atan2(leg.z.applyAsDouble(t + 0.5) - leg.z.applyAsDouble(t - 0.5), Math.max(0.3, speed)));
		boolean waits = leg == legs[0] && t > WITH - 2 && t < Field.AGAIN + 2;
		Pose pose = Pose.runs(at, yaw, leg == legs[0] ? stepsBeside(t) : t * leg.cadence);
		if (leg == legs[0]) {
			pose.windStays = 11;
			float looks = Shot.smooth(WITH - 2, WITH + 5, t) * (1 - Shot.smooth(Field.AGAIN - 6, Field.AGAIN - 2, t));
			pose.headY += 72 * looks;
			pose.headX += 8 * looks;
			pose.lean -= 13 * looks;
			pose.waves(Shot.smooth(WITH + 5, WITH + 10, t) * (1 - Shot.smooth(Field.AGAIN - 7, Field.AGAIN - 2, t)), t);
			if (waits) {
				pose.wind = 1 - 0.6f * looks;
				pose.windStays = 14;
			}
			double up = over(at.x) / 2.5;
			pose.hip[0] += 20 * up;
		} else if (leg == legs[1]) {
			pose.spray = 0.5f;
			pose.sprayColor = 0xb8a888;
		} else if (leg == legs[2] || leg == legs[5]) {
			pose.spray = 1;
		} else if (leg == legs[3]) {
			pose.lean -= (float) Math.toDegrees(Math.atan2(climb, Math.max(0.1, speed))) * 0.95f;
			pose.windWide = 4;
			pose.windStays = 16;
			pose.spray = 0.6f;
			pose.sprayColor = 0xb8a888;
		} else if (leg == legs[4]) {
			pose.lean += (float) Mth.clamp(-Math.toDegrees(Math.atan2(climb, speed)), 0, 50) * 0.5f;
			pose.windWide = 2.4f;
			pose.windStays = 12;
		} else if (leg == legs[6]) {
			pose.windWide = 1.6f;
			pose.windStays = 14;
			pose.spray = 0.8f;
		}
		return pose;
	}

	/** How far his feet have gone. */
	double steps(float t) {
		Leg leg = leg(t);
		return leg == legs[0] ? stepsBeside(t) : t * leg.cadence;
	}

	/** Beside the boat he has all the time in the world. */
	private static double stepsBeside(float t) {
		double slow = Mth.clamp(t, WITH - 2, Field.AGAIN - 3) - (WITH - 2);
		return 1.8 * t - 1.45 * slow;
	}

	private Pose sky(float t) {
		float in = t - SKY;
		double up = 9 * Math.pow(1 - Mth.clamp(in / 26, 0, 1), 3);
		Pose still = Pose.drifts(HIGH.subtract(0, up, 0), -58, t);
		still.rests = in > 13;
		return still;
	}

	/** How fast that is, for the picture; it gets out of hand. */
	static double steveSpeed(float t) {
		if (t < WITH) {
			return -1;
		}
		if (t < OFF) {
			return 72.3;
		}
		double part = Mth.clamp((t - OFF) / (Field.LAP - 6 - OFF), 0, 1);
		return Math.exp(Mth.lerp(part, Math.log(340), Math.log(299_792_458)));
	}

	/** How much of the picture is white. */
	static float white(float t) {
		float into = Shot.smooth(Field.LAP - 11, Field.LAP - 4, t) * (1 - Shot.smooth(Field.LAP, Field.LAP + 7, t));
		float bang = t < Field.BANG ? 0 : 0.55f * (1 - Shot.smooth(Field.BANG, Field.BANG + 5, t));
		float sky = Shot.smooth(SKY - 5, SKY, t) * (1 - Shot.smooth(SKY, SKY + 9, t));
		return Math.max(into, Math.max(bang, sky));
	}

	static float shakes(float t) {
		float bang = t < Field.BANG ? 0 : 5 * (float) Math.pow(0.86, t - Field.BANG);
		float leaves = t < Field.AGAIN || t > OFF ? 0 : 1.8f * (float) Math.pow(0.85, t - Field.AGAIN);
		float passes = t < Beat.at(17.8f) || t > BESIDE ? 0 : 1.6f;
		return bang + leaves + passes;
	}

	/** Around whom the camera is, how far and how high, from which side (90 is square to the track, 0 is in front) and how wide. */
	private static final double[][] VIEWS = {
		{3.9, 0.95, 62, 50, 0.35}, {5.0, 1.5, 78, 52, 0.95}, {5.6, 1.5, 58, 55, 1.2}, {6.6, 1.9, 80, 52, 0.6}, {5.0, 1.0, 60, 56, 0.45}, {7.0, 1.9, 76, 56, 1.2}, {7.6, 1.6, 52, 66, 2.1}, {6.6, 2.3, 34, 66, 0.8},
	};

	Shot shot(float t) {
		if (t < COMES) {
			return ranking(t);
		}
		if (t < BESIDE) {
			// the hare in mid-leap, and somebody far behind it
			float part = Shot.smooth(COMES, BESIDE, t);
			Vec3 eye = new Vec3(rabbit + 2.7 - 0.5 * part, Field.GROUND + 0.42 + 0.1 * part, 1.75);
			return Shot.of(eye, new Vec3(rabbit - 6, Field.GROUND + 0.95, -0.35), 50);
		}
		if (t < OFF) {
			return beside(t);
		}
		Pose steve = steve(t);
		Vec3 at = steve.at;
		if (t < PAST) {
			float part = (t - OFF) / (PAST - OFF);
			return Shot.of(at.add(-4.6 + 1.0 * part, 2.2, 0.9 - 1.4 * part), at.add(5, 1.0, 0), 78);
		}
		if (t < WATER) {
			float part = (t - PAST) / (WATER - PAST);
			double around = Mth.lerp(Shot.smooth(0, 1, part), 0.25, 0.75);
			return Shot.of(at.add(5.4 * Math.cos(around), 1.5, 5.4 * Math.sin(around) - 0.6), at.add(-0.6, 1.0, 0), 66);
		}
		if (t < CLIFF) {
			float part = (t - WATER) / (CLIFF - WATER);
			double around = Mth.lerp(Shot.smooth(0, 1, part), 0.6, 1.9);
			return Shot.of(at.add(6.2 * Math.cos(around), 0.9 + 0.8 * part, 6.2 * Math.sin(around)), at.add(-0.7, 0.9, 0), 66);
		}
		if (t < LEAP) {
			Vec3 eye = new Vec3(884, 101, 46);
			Vec3 watched = new Vec3(Mth.lerp(0.9, 945, at.x), Mth.lerp(0.9, 98, at.y + 1), 0.5);
			return Shot.of(eye, watched, 40);
		}
		if (t < SEA) {
			float part = (t - LEAP) / (SEA - LEAP);
			double around = Mth.lerp(Shot.smooth(0, 1, part), -0.3, 2.35);
			return Shot.of(at.add(6.6 * Math.cos(around), 1.3 - 2.3 * Math.sin(Math.PI * part) + 2.4 * part * part, 6.6 * Math.sin(around)), at.add(0, 0.9, 0), 70);
		}
		if (t < Field.LAP) {
			float part = (t - SEA) / (Field.LAP - SEA);
			return Shot.of(at.add(Mth.lerp(part, -6.4, -4.2), Mth.lerp(part, 2.2, 1.5), 0.6), at.add(6, 1.0, 0), Mth.lerp(part * part, 74, 118));
		}
		if (t < WIDE) {
			float gone = Shot.smooth(Field.BANG, WIDE, t);
			Vec3 eye = new Vec3(222.5 + 2.5 * gone, Field.GROUND + 1.5 + 0.7 * gone, 2.5);
			return Shot.of(eye, new Vec3(208, Field.GROUND + 1.25 + 2.2 * gone, 0.2), 58);
		}
		if (t < SKY) {
			float part = (t - WIDE) / (SKY - WIDE);
			return Shot.of(new Vec3(213.5 + 3 * part, Field.GROUND + 2.0, 14.5), new Vec3(213.5 + 3 * part, Field.GROUND + 5.0 - 0.8 * part, 0), 64);
		}
		float part = Shot.smooth(SKY - 30, END + 30, t);
		double around = Mth.lerp(part, -0.1, 0.75);
		double far = Mth.lerp(part, 2.6, 4.3);
		return Shot.of(HIGH.add(far * Math.cos(around), Mth.lerp(part, 0.9, 1.75), far * Math.sin(around)), HIGH.add(0, 0.85, 0), 56);
	}

	private Shot ranking(float t) {
		double x = field.x(Field.Who.RABBIT, t);
		double z = Field.Who.RABBIT.lane;
		double[] view = VIEWS[0].clone();
		for (int i = 1; i < VIEWS.length; i++) {
			Field.Who who = Field.ALL[i];
			float then = Field.passes(i);
			float quick = i >= 6 ? 5 : 9;
			if (t <= then - 6) {
				break;
			}
			float part = Shot.smooth(then - 3, then + quick, t);
			x = Mth.lerp(part, x, field.x(who, t));
			z = Mth.lerp(part, z, who.lane);
			float slowly = Shot.smooth(then - 6, then + 12, t);
			for (int k = 0; k < view.length; k++) {
				view[k] = Mth.lerp(slowly, view[k], VIEWS[i][k]);
			}
		}
		// never quite still
		double around = Math.toRadians(view[2] + 4 * Mth.sin(t * 0.05f));
		Vec3 at = new Vec3(x - 0.5, Field.GROUND + view[4], z);
		Vec3 eye = new Vec3(at.x + view[0] * Math.cos(around), Field.GROUND + view[1], z + view[0] * Math.sin(around));
		return Shot.of(eye, at, (float) view[3]);
	}

	private Shot beside(float t) {
		if (t < WITH) {
			Vec3 at = steve(t).at;
			float part = Shot.smooth(BESIDE - 10, WITH, t);
			double around = Math.toRadians(Mth.lerp(part, 25, 112));
			double far = Mth.lerp(part, 5.2, 6.4);
			Vec3 eye = new Vec3(at.x + far * Math.cos(around), Field.GROUND + Mth.lerp(part, 1.2, 2.3), 0.4 + far * Math.sin(around));
			return Shot.of(eye, new Vec3(at.x + 0.2, Field.GROUND + 1.1 + 0.5 * over(at.x), Mth.lerp(0.6, 0.3, at.z)), 64);
		}
		// in front of the two of them; and it stays there when the boat goes on
		float near = Shot.smooth(WITH, Field.AGAIN, t);
		float goes = Shot.smooth(Field.AGAIN - 5, Field.AGAIN, t);
		double middle = field.x(Field.Who.BOAT, Field.AGAIN);
		Vec3 eye = new Vec3(middle + 5.6 - 0.8 * near, Field.GROUND + 1.75 + 0.3 * goes, 3.1 - 3.0 * goes);
		return Shot.of(eye, new Vec3(field.x(Field.Who.BOAT, t), Field.GROUND + 1.05, 2.95 + goes), 50);
	}

	/** For the tests: whether the camera or somebody is in something solid. */
	String wrong(float t) {
		StringBuilder wrong = new StringBuilder();
		if (Terrain.solid(shot(t).eye().x, shot(t).eye().y, shot(t).eye().z)) {
			wrong.append("camera ").append(shot(t).eye());
		}
		Pose steve = steve(t);
		if (steve != null && t < Field.BANG && Terrain.solid(steve.at.x, steve.at.y + 1.0, steve.at.z)) {
			wrong.append(" steve ").append(steve.at);
		}
		return wrong.toString();
	}
}
