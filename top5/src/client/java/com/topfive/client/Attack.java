package com.topfive.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.topfive.Sets;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.world.phys.Vec3;

/** Number 5: it comes out of the garden, dances on the kerb, and then the police are there. Counted in pictures of the video. */
final class Attack extends Clip {
	/** Where one shot ends and the next begins. */
	private static final int[] CUTS = {196, 224, 266, 286, 307, 329, 354};
	private static final int[][] BURSTS = {{331, 332}, {333, 334}, {336, 337}, {338, 340}, {341, 345}, {347, 348}};
	private static final int GARDEN = 0;
	private static final int KERB = 1;
	private static final int SPIN = 2;
	private static final int POLICE = 3;
	private static final int CLOSE = 4;
	private static final int SHOOTS = 5;

	private final Keys[] cameras = {
			new Keys(cam(196, -0.6, 0.5, -1.65, -90, 14, 0, 55), cam(224, -0.6, 0.5, -1.62, -90, 14, 0, 55)),
			new Keys(cam(224, -0.75, 1.5, 1.93, 199.5, 10.5, 8, 53), cam(245, -0.75, 1.5, 1.93, 199.5, 11, 8, 53), cam(266, -0.75, 1.52, 1.93, 200, 10.5, 8, 53)),
			new Keys(cam(266, -3.7, 1, -0.58, 111, -3, 0, 51), cam(286, -3.7, 1, -0.58, 111.5, -3, 0, 51)),
			new Keys(cam(286, 22.55, 1.7, 6.2, 83.3, 15, 0, 55), cam(307, 22.55, 1.7, 6.2, 83.6, 15, 0, 55)),
			new Keys(cam(307, -4.77, 1.35, -0.92, 154.3, -4, 0, 55), cam(329, -4.79, 1.35, -0.95, 154.3, -4.4, 0, 55)),
			new Keys(cam(329, 18.8, 1.5, -3, 26, 6, 0, 55), cam(354, 18.8, 1.5, -3, 26.6, 6, 0, 55))};

	private final Pose.Moves[] skeleton = {
			new Pose.Moves().then(195, at(0.85, -2.85, 0).legs(26, 0, 8, -34, 0, 20).right(-20, 8, 0, 20).left(24, 8, 0, 20))
					.then(204, at(0.85, -2.42, 0).legs(2, 0, 4, -16, 0, 62).right(2, 8, 0, 20).left(0, 8, 0, 20))
					.then(211, at(0.85, -2, 0).legs(-28, 0, 10, 36, 0, 8).right(22, 8, 0, 20).left(-22, 8, 0, 20))
					.then(218, at(0.85, -1.58, 0).legs(-14, 0, 58, 5, 0, 5).right(4, 8, 0, 20).left(0, 8, 0, 20))
					.then(223, at(0.85, -1.5, 0).legs(2, 0, 10, 5, 0, 4).right(0, 8, 0, 20).left(0, 8, 0, 20)),
			new Pose.Moves().then(223, at(-0.15, -0.8, -20).chest(8, 0, 0).head(-4, 25, 0).right(62, 20, -10, 115).left(70, 16, -10, 112).legs(12, 12, 26, 30, 10, 46))
					.then(231, at(-0.2, -0.75, -24).chest(4, -8, 4).head(0, 20, 4).right(20, 48, -70, 90).left(60, 14, -20, 118).legs(8, 14, 28, 24, 10, 44))
					.then(238, at(-0.22, -0.75, -16).chest(-4, -6, 6).head(6, 30, 0).right(0, 82, -90, 122).left(48, 12, -20, 124).legs(14, 14, 34, 24, 12, 46))
					.then(246, at(-0.16, -0.78, -26).chest(12, 8, -10).head(-14, 34, 16).right(4, 76, -90, 122).left(56, 8, -30, 110).legs(20, 10, 40, 14, 14, 38))
					.then(250, at(-0.1, -0.8, -10).chest(2, 0, 4).head(4, 10, -6).right(20, 78, -50, 70).left(20, 74, -50, 64).legs(4, 10, 16, 22, 8, 34))
					.then(255, at(0.03, -0.84, 4).chest(-6, 4, 0).head(8, -8, 0).right(6, 84, -60, 62).left(6, 82, -50, 36).legs(-6, 6, 10, 26, 4, 30))
					.then(261, at(0.24, -0.9, 16).chest(0, -6, 0).head(0, 0, 0).right(-16, 36, -30, 48).left(20, 50, -10, 34).legs(4, -3, 6, -6, -4, 14))
					.then(266, at(0.36, -0.94, 24).chest(4, -10, 0).head(-4, -10, 0).right(10, 40, -30, 60).left(-10, 40, -10, 40).legs(14, 2, 24, -8, -2, 12)),
			new Pose.Moves().then(265, at(-5.76, -2.07, -30).lean(66, 0, 0).chest(22, 0, -10).head(34, 0, 8).right(118, 14, 0, 14).left(-30, 40, -40, 66).legs(88, 10, 50, 58, 12, 34))
					.then(269, at(-5.90, -2.07, 20).lean(44, 0, 0).chest(12, 10, 0).head(20, 14, 0).right(90, 40, 0, 12).left(0, 54, -40, 60).legs(62, 10, 44, 40, 12, 34))
					.then(271.5, at(-5.98, -2.05, 58).lean(28, 0, 0).chest(10, 4, 8).head(12, 12, 0).right(58, 86, 0, 6).left(6, 62, -50, 66).legs(52, 18, 60, 40, 18, 52))
					.then(274.5, at(-6.05, -2.04, 104).lean(10, 0, 0).chest(8, 6, 16).head(4, 10, -10).right(10, 106, 0, 4).left(24, 70, -60, 76).legs(38, 24, 70, 32, 24, 66))
					.then(278, at(-6.02, -2.28, 158).lean(4, 0, 0).chest(4, 0, -8).head(0, 10, 4).right(14, 72, -20, 16).left(44, 30, -20, 84).legs(36, 22, 74, 30, 22, 64))
					.then(282, at(-5.93, -2.62, 198).lean(4, 0, 0).chest(4, 0, 8).head(-4, 4, 0).right(-34, 34, 0, 40).left(50, 16, 0, 80).legs(44, 12, 66, 2, 8, 34))
					.then(286, at(-5.82, -2.97, 202).lean(4, 0, 0).chest(4, 0, 0).head(-4, 0, 0).right(20, 16, 0, 60).left(-10, 12, 0, 60).legs(-20, 2, 24, 24, 2, 12)),
			null,
			new Pose.Moves().then(306, at(-5.06, -2.57, 0).chest(4, 0, 0).head(-4, -16, 8).right(-4, 8, 40, 12).left(-6, 16, 0, 14))
					.then(309, at(-5.03, -2.55, 4).chest(2, 0, 0).head(-2, -22, 10).right(10, 24, 88, 24).left(-6, 20, 0, 14))
					.then(313, at(-5.00, -2.53, 8).chest(-4, 0, -3).head(4, -34, 12).right(12, 78, 88, 62).left(-5, 26, 0, 16))
					.then(317, at(-5.00, -2.53, 10).chest(-2, 0, -3).head(2, -32, 11).right(11, 74, 88, 60).left(-5, 24, 0, 16))
					.then(323, at(-4.99, -2.52, 10).chest(-4, 0, -4).head(5, -34, 13).right(12, 76, 88, 62).left(-6, 25, 0, 18))
					.then(329, at(-4.98, -2.51, 11).chest(-2, 0, -3).head(2, -32, 11).right(11, 74, 88, 60).left(-5, 24, 0, 16)),
			new Pose.Moves().then(329, at(15.84, -1.05, -16).chest(0, -4, 0).head(0, 4, 0).right(90, -4, 0, 2).left(-4, 10, 0, 10).legs(8, 6, 6, -10, 6, 6))
					.then(354, at(15.84, -1.02, -15).chest(0, -3, 0).head(0, 2, 0).right(89, -4, 0, 3).left(-4, 11, 0, 12).legs(8, 6, 6, -10, 6, 6))};

	/** What both of the police dance, at the same moment and the same way around: down into the knees, half a turn with the arms out, down again. */
	private static Pose.Moves dance(double x, double z) {
		return new Pose.Moves()
				.then(285, at(x, z, -118).lean(0, -5, 0).chest(4, 6, 8).head(0, 0, -4).right(34, 16, 0, 72).left(12, 34, -30, 44).legs(26, 12, 50, 10, 16, 34))
				.then(288, at(x, z, -112).lean(0, 9, 0).chest(2, -8, -18).head(2, 6, 8).right(44, 24, 0, 84).left(16, 74, -40, 60).legs(8, 20, 26, 44, 18, 78))
				.then(291, at(x, z, -88).lean(4, -9, 0).chest(12, 16, 16).head(-4, -10, -8).right(24, 70, -40, 66).left(58, 26, 0, 84).legs(48, 22, 88, 26, 20, 58))
				.then(294, at(x, z, -38).lean(0, 0, 0).chest(-6, 10, 0).head(6, 14, 0).right(12, 84, 0, 12).left(12, 86, 0, 10).legs(4, 8, 14, 40, 6, 76))
				.then(297, at(x, z, 22).lean(0, 4, 0).chest(-4, 8, -6).head(4, 16, 0).right(14, 88, 0, 14).left(16, 80, 0, 20).legs(36, 8, 70, 2, 10, 10))
				.then(300, at(x, z, 64).lean(4, -10, 0).chest(12, -6, 16).head(-4, 10, -8).right(56, 30, 0, 84).left(20, 72, -40, 70).legs(50, 22, 90, 22, 22, 54))
				.then(303, at(x, z, 78).lean(0, 10, 0).chest(2, 8, -18).head(2, -8, 8).right(18, 72, -40, 70).left(50, 26, 0, 84).legs(8, 22, 26, 48, 20, 84))
				.then(307, at(x, z, 84).lean(0, -8, 0).chest(4, -4, 14).head(0, 4, -6).right(44, 24, 0, 80).left(16, 60, -40, 60).legs(46, 20, 82, 14, 20, 40));
	}

	private final Pose.Moves near = dance(20.33, 7.84);
	private final Pose.Moves far = dance(17.28, 7.3);

	/** When a bullet hits each of them. */
	private static final double HIT = 333.4;
	private static final double HIT_TOO = 336.6;

	/** Takes aim, is hit, staggers, topples over to its left, and stays on the ground. */
	private final Pose.Moves hit = new Pose.Moves()
			.then(329, lies(19.15, 0, 3.45, 146).chest(4, 0, 0).right(88, -6, 0, 4).left(80, -26, 0, 26).legs(12, 8, 12, -12, 8, 8))
			.then(HIT, lies(19.15, 0, 3.45, 146).chest(4, 0, 0).right(88, -6, 0, 4).left(80, -26, 0, 26).legs(12, 8, 12, -12, 8, 8))
			.then(HIT + 1.4, lies(19.13, -0.02, 3.42, 150).lean(-10, -8, 0).chest(-16, -16, -6).head(16, 10, -8).right(110, 50, 0, 30).left(40, 74, 0, 34).legs(18, 6, 18, -14, 10, 8))
			.then(HIT + 3.4, lies(18.98, -0.09, 3.36, 154).lean(-12, -30, 0).chest(-6, -10, -12).head(-10, 0, -16).right(80, 70, 0, 26).left(30, 80, 0, 26).legs(30, 4, 52, 10, 16, 40))
			.then(HIT + 5.6, lies(18.78, -0.28, 3.3, 156).lean(-8, -66, 0).chest(0, 0, -8).head(-6, 0, -20).right(60, 50, 0, 20).left(80, 40, 0, 20).legs(26, 2, 50, 20, 10, 46))
			.then(HIT + 7.4, lies(18.66, -0.44, 3.26, 158).lean(-10, -92, 0).chest(4, 0, 6).head(0, 0, 10).right(50, 10, 0, 30).left(120, 6, 0, 16).legs(22, 0, 40, 34, 0, 60))
			.then(HIT + 8.8, lies(18.64, -0.42, 3.26, 158).lean(-14, -87, 0).chest(4, 0, 2).head(-4, 0, -4).right(54, 16, 0, 36).left(126, 4, 0, 18).legs(20, 4, 38, 34, 0, 58))
			.then(HIT + 10.4, lies(18.63, -0.45, 3.26, 158).lean(-16, -90, 0).chest(4, 0, 4).head(-4, 0, 4).right(48, 4, 0, 40).left(126, 4, 0, 18).legs(18, 0, 36, 34, 0, 58))
			.then(354, lies(18.63, -0.45, 3.26, 158).lean(-16, -90, 0).chest(4, 0, 4).head(-4, 0, 4).right(46, 3, 0, 40).left(126, 4, 0, 18).legs(18, 0, 36, 34, 0, 58));
	/** The other one is thrown back, turns around itself and stays on its side, arms out. */
	private final Pose.Moves too = new Pose.Moves()
			.then(329, lies(15.5, 0, 3.7, 178).chest(6, 0, 0).right(86, -6, 0, 6).left(80, -26, 0, 26).legs(16, 8, 20, -8, 8, 12))
			.then(HIT_TOO, lies(15.5, 0, 3.7, 178).chest(6, 0, 0).right(86, -6, 0, 6).left(80, -26, 0, 26).legs(16, 8, 20, -8, 8, 12))
			.then(HIT_TOO + 1.4, lies(15.46, -0.02, 3.78, 186).lean(-14, -4, 0).chest(-22, 18, 4).head(-16, 0, 6).right(130, 44, 0, 26).left(96, 56, 0, 40).legs(26, 6, 26, -12, 8, 10))
			.then(HIT_TOO + 3.4, lies(15.28, -0.1, 3.86, 200).lean(-30, -26, 0).chest(-10, 10, -6).head(-10, 0, -10).right(146, 50, 0, 16).left(110, 70, 0, 22).legs(42, 8, 50, 8, 14, 30))
			.then(HIT_TOO + 5.6, lies(15.06, -0.32, 3.9, 208).lean(-34, -64, 0).chest(-4, 4, -6).head(-14, 0, -14).right(130, 60, 0, 12).left(140, 40, 0, 16).legs(46, 8, 60, 24, 10, 40))
			.then(HIT_TOO + 7.4, lies(14.94, -0.5, 3.92, 212).lean(-36, -92, 0).chest(0, 0, 4).head(2, 0, 8).right(96, 36, 0, 18).left(150, 14, 0, 12).legs(34, 6, 44, 10, 6, 16))
			.then(HIT_TOO + 8.8, lies(14.92, -0.47, 3.92, 212).lean(-38, -87, 0).chest(2, 0, 0).head(-4, 0, -4).right(90, 44, 0, 24).left(154, 12, 0, 14).legs(30, 10, 40, 6, 6, 12))
			.then(HIT_TOO + 10.4, lies(14.91, -0.51, 3.92, 212).lean(-40, -90, 0).chest(0, 0, 2).head(0, 0, 4).right(84, 34, 0, 26).left(156, 10, 0, 14).legs(28, 4, 38, 4, 4, 10))
			.then(354, lies(14.91, -0.51, 3.92, 212).lean(-40, -90, 0).chest(0, 0, 2).head(0, 0, 4).right(82, 33, 0, 26).left(156, 10, 0, 14).legs(28, 4, 38, 4, 4, 10));
	/** And one behind the car falls onto its back. */
	private final Pose.Moves behind = falls(18.7, 6.7, 150, 150);

	private static Pose.Moves falls(double x, double z, double yaw, double last) {
		double back = Math.toRadians(last);
		double dx = Math.sin(back);
		double dz = -Math.cos(back);
		double half = (yaw + last) / 2;
		return new Pose.Moves()
				.then(329, lies(x, 0, z, yaw).chest(6, 0, 0).right(86, -6, 0, 6).left(80, -26, 0, 26).legs(16, 8, 20, -8, 8, 12))
				.then(HIT_TOO, lies(x, 0, z, yaw).chest(6, 0, 0).right(86, -6, 0, 6).left(80, -26, 0, 26).legs(16, 8, 20, -8, 8, 12))
				.then(HIT_TOO + 1.4, lies(x + 0.05 * dx, -0.02, z + 0.05 * dz, half).lean(-12, 6, 0).chest(-20, 14, 6).head(-14, 0, 6).right(120, 40, 0, 30).left(100, 50, 0, 40).legs(24, 6, 24, -10, 8, 10))
				.then(HIT_TOO + 3.4, lies(x + 0.22 * dx, -0.08, z + 0.22 * dz, last).lean(-36, 4, 0).chest(-10, 0, 0).head(-6, 0, 0).right(130, 50, 0, 20).left(124, 54, 0, 24).legs(40, 8, 40, 14, 10, 26))
				.then(HIT_TOO + 5.6, lies(x + 0.42 * dx, -0.32, z + 0.42 * dz, last).lean(-68, 0, 0).chest(-2, 0, 0).head(-20, 0, 0).right(140, 60, 0, 14).left(130, 60, 0, 18).legs(44, 8, 44, 34, 12, 30))
				.then(HIT_TOO + 7.4, lies(x + 0.5 * dx, -0.58, z + 0.5 * dz, last).lean(-90, 0, 0).chest(0, 0, 0).head(4, 0, 0).right(110, 74, 0, 10).left(100, 76, 0, 16).legs(16, 12, 26, 26, 14, 20))
				.then(HIT_TOO + 8.8, lies(x + 0.52 * dx, -0.55, z + 0.52 * dz, last).lean(-86, 0, 0).chest(3, 0, 0).head(-6, 6, 0).right(96, 74, 0, 14).left(92, 76, 0, 18).legs(8, 12, 12, 18, 14, 24))
				.then(HIT_TOO + 10.4, lies(x + 0.52 * dx, -0.59, z + 0.52 * dz, last).lean(-90, 0, 0).chest(0, 0, 0).head(0, 14, 0).right(90, 78, 0, 12).left(90, 78, 0, 18).legs(0, 12, 0, 22, 14, 44))
				.then(354, lies(x + 0.52 * dx, -0.59, z + 0.52 * dz, last).lean(-90, 0, 0).chest(0, 0, 0).head(0, 16, 0).right(90, 78, 0, 12).left(90, 78, 0, 18).legs(0, 12, 0, 22, 14, 44));
	}

	/** At, but so much lower than where it stands. */
	private static Pose lies(double x, double y, double z, double yaw) {
		return Pose.at(Sets.x(0) + x, Sets.FLOOR + y, z, yaw);
	}

	Attack() {
		super(0, CUTS[0], CUTS[6], 1200);
	}

	private static Pose at(double x, double z, double yaw) {
		return Pose.at(Sets.x(0) + x, Sets.FLOOR, z, yaw);
	}

	private static float picture(float t) {
		return t * Cards.FPS;
	}

	private static int shotAt(float f) {
		int shot = 0;
		while (shot < 5 && f >= CUTS[shot + 1] - 0.01f) {
			shot++;
		}
		return shot;
	}

	/** In which pictures there is fire at the end of the gun. */
	private static boolean fires(float f) {
		for (int[] burst : BURSTS) {
			if (f >= burst[0] && f < burst[1]) {
				return true;
			}
		}
		return false;
	}

	@Override
	Shot shot(float t) {
		float f = picture(t);
		return shot(cameras[shotAt(f)], f);
	}

	private Pose skeleton(float t) {
		float f = picture(t);
		Pose.Moves moves = skeleton[shotAt(f)];
		if (moves != null && shotAt(f) == SHOOTS && fires(f)) {
			return moves.get(f).chest(-3, -6, 0).right(94, -4, 0, 6).onFloor(Sets.FLOOR).jaw(4);
		}
		return moves == null ? null : moves.get(f).onFloor(Sets.FLOOR).jaw(shotAt(f) == CLOSE ? 7 + 6 * Math.sin(f * 0.9) : 2);
	}

	private Pose officer(float t, Pose.Moves police, Pose.Moves shoots) {
		float f = picture(t);
		int shot = shotAt(f);
		Pose.Moves moves = shot == POLICE ? police : shot == SHOOTS ? shoots : null;
		if (moves == null) {
			return null;
		}
		return f > (moves == hit ? HIT : HIT_TOO) && shot == SHOOTS ? moves.get(f) : moves.get(f).onFloor(Sets.FLOOR);
	}

	/** Red for a moment, as whoever is hit in the game. */
	private static boolean hurts(float t, double hit) {
		float f = picture(t);
		return f >= hit && f < hit + 7;
	}

	private Role during(Boxes boxes, double x, double z, double yaw, double size, int... shots) {
		Vec3 at = here(x, 0, z);
		return new Thing(boxes, t -> {
			for (int shot : shots) {
				if (shot == shotAt(picture(t))) {
					return at;
				}
			}
			return null;
		}, (float) yaw, (float) size);
	}

	@Override
	List<Role> cast() {
		List<double[]> lines = new ArrayList<>();
		lines.add(new double[] {-60, -1.07, 70, -0.97, 0xff2a2a2dL});
		lines.add(new double[] {-60, 1.48, 70, 1.52, 0xff767b83L});
		lines.add(new double[] {-60, 3.96, 70, 4.1, 0xffe9e7e2L});
		for (int x = -60; x < 70; x += 3) {
			lines.add(new double[] {x - 0.02, -0.97, x + 0.02, 3.96, 0xff767b83L});
		}
		List<Role> cast = new ArrayList<>();
		for (int x = 0; x < 18; x++) {
			cast.add(during(Props.FLOWERS, 1.4 + x * 0.8, -1.62 - (x % 3) * 0.12, x * 180, 0.72, GARDEN, KERB, POLICE));
		}
		cast.addAll(List.of(new Skeleton(Bones.BROWN, this::skeleton) {
			@Override
			void wears(float t, Pose pose, PoseStack poses, SubmitNodeCollector nodes, int light) {
				poses.pushPose();
				model.toHead(pose, poses);
				Props.HAT.draw(poses, nodes, light);
				poses.popPose();
				float f = picture(t);
				if (shotAt(f) >= CLOSE && f > 309.4f) {
					poses.pushPose();
					model.toHand(pose, 0, poses);
					Props.GUN.draw(poses, nodes, light);
					if (shotAt(f) == SHOOTS && fires(f)) {
						float size = 1.15f + 0.28f * ((int) f * 7 % 3);
						poses.translate(0, 0.45f - 0.45f * size, 0);
						poses.scale(size, size, size);
						Props.FLASH.draw(poses, nodes, light);
					}
					poses.popPose();
				}
			}
		}, new Officer(t -> officer(t, near, hit), t -> hurts(t, HIT)), new Officer(t -> officer(t, far, too), t -> hurts(t, HIT_TOO)), new Officer(t -> officer(t, null, behind), t -> hurts(t, HIT_TOO)),
				during(Props.POLICE_CAR, 18.9, 8.95, 106, 1, POLICE), during(Props.POLICE_CAR, 18.1, 5, 90, 1, SHOOTS),
				during(Props.WHITE_CAR, 15, 6, 100, 1, GARDEN), during(Props.WHITE_CAR, 21, 7.5, 80, 1, GARDEN),
				during(Props.AGAVE, 2.5, -2.2, 0, 1.12, GARDEN, KERB), during(Props.AGAVE, 5.2, -2.9, 70, 0.9, GARDEN, KERB), during(Props.LEANING, -11, -1.9, 0, 1, SPIN), during(Props.PALM_BUSH, -7.3, -2.5, 0, 1, SPIN, CLOSE),
				new Lines(here(0, 0, 0), lines.toArray(double[][]::new))));
		return cast;
	}
}
