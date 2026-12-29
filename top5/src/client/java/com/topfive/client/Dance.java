package com.topfive.client;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.List;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.world.phys.Vec3;

/** Number 2: out of the smoke, and what a dance. Counted in pictures of the video; left and right are those of the picture. */
final class Dance extends Clip {
	private static final double EYE = 1.65;
	private static final double FAR = 3.45;
	/** How high and wide the picture is where it dances. */
	private static final double HIGH = 2.5;
	private static final double WIDE = HIGH * 406 / 720;
	/**
	 * When; where the hips are across the picture, and how far down it goes; to which side it tips; which way it and its head
	 * look; both arms, the left one first: how far the upper one and the lower one are from hanging down.
	 */
	private static final double[][] STEPS = {{918, 0.62, 0.3, 0, 0, 0, 20, 10, 30, 0}, {924, 0.6, 0.25, 4, 0, 0, 30, 20, 40, 20}, {930, 0.6, 0.12, -2, 0, 0, 25, 15, 30, 0}, {936, 0.52, 0.12, 16, 10, 10, 85, 60, 60, 60},
			{942, 0.62, 0.1, 0, 0, 0, 40, 20, 28, 4}, {948, 0.55, 0.14, 4, 0, 0, 50, 105, 38, 8}, {954, 0.57, 0.02, 3, 0, 0, 22, 60, 50, 150}, {960, 0.63, 0.12, -3, 0, 0, 10, 0, 38, 46}, {963, 0.6, 0, 3, 0, 0, 18, 6, 22, 0},
			{966, 0.58, 0.05, 6, 0, 0, 55, 50, 22, -5}, {969, 0.6, 0.1, 3, 0, 0, 60, 25, 28, 30}, {972, 0.6, 0, 0, 0, 0, 22, 40, 42, 160}, {975, 0.6, 0, 2, 0, 5, 22, 40, 42, 165}, {978, 0.58, 0.14, 4, 0, 5, 42, 85, 24, 8},
			{981, 0.58, 0.14, 4, 0, 0, 42, 80, 24, 8}, {984, 0.6, 0.06, 8, 0, 0, 30, 10, 42, 58}, {987, 0.6, 0.26, 10, 0, 0, 42, 30, 34, 44}, {990, 0.55, 0.6, 8, 0, 0, 60, 14, 42, 22}, {993, 0.55, 0.36, 8, 0, 5, 60, 22, 46, 30},
			{996, 0.5, 0.26, 6, 0, 5, 50, 30, 36, -4}, {999, 0.5, 0.18, 2, 0, 0, 24, 4, 32, 24}, {1002, 0.48, 0, 0, -8, 5, 14, 24, 76, 94}, {1005, 0.48, 0, 2, -8, 5, 16, 20, 76, 82}, {1008, 0.49, 0.08, -2, 0, 0, 58, 20, 76, 160},
			{1011, 0.48, 0.06, 0, 0, 0, 40, 14, 88, 200}, {1014, 0.47, 0, 2, 0, 0, 156, 184, 154, 186}, {1017, 0.45, 0.06, 2, 0, 0, 158, 182, 154, 180}, {1020, 0.52, 0.09, -7, 0, 0, 34, 165, 66, 163}, {1023, 0.5, 0, -4, 0, 5, 40, -10, 50, 118},
			{1026, 0.42, 0.09, 5, 0, 8, 32, -20, 32, 32}, {1029, 0.45, 0.07, 2, 0, 10, 36, 32, 38, 32}, {1032, 0.48, -0.04, -1, 0, 22, 28, -5, 28, 0}, {1035, 0.48, -0.03, 0, 0, 24, 28, 0, 32, -6}, {1038, 0.5, 0.08, -4, 0, 26, 48, -58, 56, 10},
			{1041, 0.48, 0.05, -2, 0, 20, 40, 0, 48, 165}, {1044, 0.43, -0.04, 5, 0, 18, 70, 146, 76, 172}, {1047, 0.44, 0.06, 2, 0, 48, 80, 70, 86, 92}, {1050, 0.54, 0.07, -8, 0, 58, 28, 16, 32, 22}, {1053, 0.5, -0.04, 0, 0, 55, 22, 0, 18, 0},
			{1056, 0.4, 0.2, 19, 0, 20, 86, 2, 62, -24}, {1059, 0.47, 0.25, 10, 0, 12, 46, 6, 46, 26}, {1062, 0.45, 0.07, 8, 0, 0, 48, -56, 38, 32}, {1065, 0.44, 0.16, 9, 0, 0, 50, -58, 52, 58}, {1068, 0.48, 0.2, 1, 0, 5, 38, 32, 46, 44},
			{1071, 0.47, 0.07, 1, 0, 18, 32, 22, 32, 22}, {1074, 0.38, 0.07, 14, 0, 24, 94, 4, 42, -6}, {1077, 0.42, 0.06, 6, -16, 40, 52, -64, 22, 2}, {1086, 0.46, 0.13, 8, 0, 5, 52, -6, 56, -66}, {1089, 0.47, 0.09, 13, 24, 0, 34, -8, 30, 30},
			{1092, 0.52, 0.13, 7, 36, -10, 100, 165, 26, 10}, {1095, 0.54, 0.02, 1, 0, 0, 22, 2, 24, 14}, {1098, 0.55, -0.02, 1, 0, 6, 28, 2, 28, 22}, {1111, 0.5, 0, 0, -30, 0, 28, 2, 28, 22}};
	private final Pose.Moves moves = new Pose.Moves();

	Dance() {
		super(3, 918, 1112, 406);
		for (double[] step : STEPS) {
			if (step[0] == 1086) { // it bends over backwards, seen from its side
				moves.then(1080, pose(0.6, 0.06, 0, -84, 0).lean(-14, 0, 0).chest(-22, 0, 0).head(-34, 0, 0).jaw(12).right(6, 6, 0, 40).left(70, 4, 0, 8).legs(30, 4, 40, 6, 4, 50));
				moves.then(1083, pose(0.59, 0.05, 0, -80, 0).lean(-12, 0, 0).chest(-19, 0, 0).head(-30, 0, 0).jaw(8).right(10, 6, 0, 36).left(72, 4, 0, 8).legs(28, 4, 36, 6, 4, 46));
			}
			if (step[0] == 1111) { // and at last it turns, hands over its head
				moves.then(1101, pose(0.53, 0, 0, -48, 14).chest(-8, 0, 0).right(76, 26, 0, 128).left(66, 18, 0, 96).legs(14, 6, 24, -6, 6, 20));
				moves.then(1104, pose(0.53, 0, 0, -58, 16).chest(-10, 0, 0).right(174, 6, 0, 40).left(160, 8, 0, 30).legs(14, 6, 24, -6, 6, 20));
				moves.then(1107, pose(0.47, 0, 3, -46, 12).chest(-10, 0, 0).right(170, 14, 0, 30).left(168, 14, 0, 34).legs(10, 6, 20, -4, 6, 20));
				moves.then(1111, pose(0.46, 0.02, 3, -56, 14).chest(-12, 0, 0).right(172, 8, 0, 46).left(158, 8, 0, 34).legs(14, 6, 24, -6, 6, 20));
				break;
			}
			double knee = 16 + Math.max(0, step[2]) * 90;
			double beat = step[0] % 6 == 0 ? 1 : -1;
			Pose pose = pose(step[1], step[2], step[3], step[4], step[5]).legs(knee / 2 + 6 * beat, 12, knee, knee / 2 - 6 * beat, 12, knee);
			arm(pose, true, step[6], step[7]);
			arm(pose, false, step[8], step[9]);
			moves.then(step[0], pose);
		}
	}

	private Pose pose(double across, double down, double tip, double yaw, double head) {
		return stands((across - 0.5) * WIDE, -down, 0, yaw).lean(0, -tip * 0.5, 0).chest(2, 0, -tip * 0.7).head(-2, head, tip * 0.4).jaw(4);
	}

	/** An arm in the plane of the picture: the elbow bends out and up, or in. */
	private static void arm(Pose pose, boolean right, double upper, double lower) {
		double turn = lower > upper ? 88 : -88;
		double bent = Math.abs(lower - upper);
		if (right) {
			pose.right(4, upper, turn, bent);
		} else {
			pose.left(4, upper, turn, bent);
		}
	}

	@Override
	Shot shot(float t) {
		return new Shot(here(0, EYE, FAR), 180, 0, 0, 39.9f);
	}

	private Role standing(Boxes boxes, double x, double y, double z) {
		Vec3 at = here(x, y, z);
		return new Thing(boxes, t -> at, 0, 1);
	}

	@Override
	List<Role> cast() {
		return List.of(new Skeleton(Bones.OLD, t -> moves.get(t * Cards.FPS)) {
			@Override
			void wears(float t, Pose pose, PoseStack poses, SubmitNodeCollector nodes, int light) {
				poses.pushPose();
				model.toHead(pose, poses);
				poses.scale(-1, -1, 1); // up is up again
				Props.EYES.draw(poses, nodes, light);
				poses.popPose();
			}
		}, standing(Props.STUDIO, 0, 0, -1.6), new Smoke(here(0, EYE, 1), (float) (HIGH * (FAR - 1) / FAR), (float) (WIDE * (FAR - 1) / FAR)));
	}
}
