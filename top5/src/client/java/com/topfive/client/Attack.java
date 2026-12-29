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
					.then(274, at(-6.05, -2.04, 100).lean(0, 0, 0).chest(-6, 0, 8).head(4, 10, -6).right(8, 112, 0, 6).left(24, 66, -60, 74).legs(14, 14, 26, 10, 14, 24))
					.then(278, at(-6.02, -2.28, 158).lean(2, 0, 0).chest(0, 0, 0).head(0, 10, 0).right(-10, 44, -20, 40).left(40, 24, -20, 70).legs(-14, 6, 20, 26, 6, 24))
					.then(282, at(-5.93, -2.62, 198).lean(4, 0, 0).chest(4, 0, 0).head(-4, 4, 0).right(-30, 16, 0, 62).left(44, 12, 0, 76).legs(20, 2, 14, -20, 2, 32))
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

	/** The one that comes running to the camera, and is hit later. */
	private final Pose.Moves near = new Pose.Moves()
			.then(286, at(20.74, 7.55, -118).chest(6, 0, 0).head(0, 14, 0).right(46, 10, 0, 52).left(38, 10, 0, 62).legs(-18, 3, 20, 26, 3, 18))
			.then(290, at(21.00, 7.14, -112).chest(6, 0, 0).head(0, 10, 0).right(52, 10, 0, 50).left(30, 10, 0, 62).legs(26, 3, 18, -18, 3, 22))
			.then(294, at(21.30, 7.17, -108).chest(8, 0, 0).head(0, 6, 0).right(46, 10, 0, 52).left(38, 10, 0, 62).legs(-16, 3, 20, 24, 3, 18))
			.then(299, at(21.53, 7.30, -104).chest(6, 0, 0).head(0, 0, 0).right(52, 10, 0, 50).left(34, 10, 0, 62).legs(12, 3, 14, -10, 3, 14))
			.then(307, at(21.56, 7.34, -100).chest(6, 0, 0).head(0, 0, 0).right(54, 10, 0, 48).left(34, 10, 0, 62).legs(6, 3, 10, -6, 3, 8));
	private final Pose.Moves far = new Pose.Moves()
			.then(286, at(17.25, 7, 150).chest(6, 0, 0).right(70, 0, 0, 20).left(60, -14, 0, 40).legs(20, 4, 14, -22, 4, 16))
			.then(291, at(17.28, 7.25, 160).chest(6, 0, 0).right(80, 0, 0, 10).left(70, -20, 0, 34).legs(-20, 4, 20, 20, 4, 14))
			.then(296, at(17.3, 7.52, 172).chest(4, 0, 0).right(88, -4, 0, 4).left(80, -26, 0, 26).legs(18, 6, 16, -16, 6, 14))
			.then(301, at(17.3, 7.62, 178).chest(4, 0, 0).right(90, -6, 0, 2).left(82, -28, 0, 24).legs(10, 8, 10, -12, 8, 10))
			.then(307, at(17.3, 7.64, 178).chest(4, 0, 0).right(90, -6, 0, 2).left(82, -28, 0, 24).legs(10, 8, 10, -12, 8, 10));
	private final Pose.Moves hit = new Pose.Moves()
			.then(329, at(19.15, 3.6, 146).chest(4, 0, 0).right(88, -6, 0, 4).left(80, -26, 0, 26).legs(12, 8, 12, -12, 8, 8))
			.then(335.5, at(19.15, 3.6, 146).chest(4, 0, 0).right(88, -6, 0, 4).left(80, -26, 0, 26).legs(12, 8, 12, -12, 8, 8))
			.then(338, at(19.2, 3.62, 144).lean(-8, 0, 0).chest(-10, 10, 0).head(-10, 0, 0).right(60, 30, 0, 30).left(50, 30, 0, 40).legs(20, 8, 26, 8, 8, 20))
			.then(342, Pose.at(Sets.x(0) + 19.28, Sets.FLOOR - 0.34, 3.68, 142).lean(-10, 0, 0).chest(16, 6, 0).head(-20, 0, 0).right(30, 26, 0, 40).left(24, 26, 0, 40).legs(62, 10, 62, 54, 10, 70))
			.then(347, Pose.at(Sets.x(0) + 19.34, Sets.FLOOR - 0.6, 3.72, 140).lean(-14, 0, 0).chest(24, 0, 6).head(-26, 0, 8).right(6, 24, 0, 24).left(2, 24, 0, 24).legs(74, 12, 14, 78, 14, 26))
			.then(354, Pose.at(Sets.x(0) + 19.34, Sets.FLOOR - 0.6, 3.72, 140).lean(-12, 0, 0).chest(28, 0, 8).head(-30, 0, 8).right(4, 24, 0, 22).left(0, 24, 0, 22).legs(72, 12, 12, 76, 14, 22));
	private final Pose.Moves ducks = new Pose.Moves()
			.then(329, at(15.6, 4, 178).chest(6, 0, 0).right(86, -6, 0, 6).left(80, -26, 0, 26).legs(16, 8, 20, -8, 8, 12))
			.then(336, at(15.6, 4, 178).chest(6, 0, 0).right(86, -6, 0, 6).left(80, -26, 0, 26).legs(16, 8, 20, -8, 8, 12))
			.then(343, at(15.65, 4.1, 172).lean(8, 0, 0).chest(24, 0, 0).head(8, 0, 0).right(100, 10, 0, 70).left(100, 0, 0, 80).legs(98, 10, 112, 60, 12, 116))
			.then(354, at(15.65, 4.1, 172).lean(8, 0, 0).chest(28, 0, 0).head(4, 0, 0).right(104, 10, 0, 74).left(104, 0, 0, 84).legs(100, 10, 114, 62, 12, 118));
	private final Pose.Moves behind = new Pose.Moves().then(329, at(18.7, 6.6, 150).right(90, 0, 0, 0).left(84, -24, 0, 24)).then(338, at(18.7, 6.6, 150).right(90, 0, 0, 0).left(84, -24, 0, 24))
			.then(342, at(18.7, 6.6, 150).chest(30, 0, 0).right(100, 0, 0, 60).left(94, -24, 0, 60).legs(96, 6, 110, 60, 6, 116));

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
		return moves == null ? null : moves == hit && f > 338 ? moves.get(f) : moves.get(f).onFloor(Sets.FLOOR);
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
		}, new Officer(t -> officer(t, near, hit)), new Officer(t -> officer(t, far, ducks)), new Officer(t -> officer(t, null, behind)),
				during(Props.POLICE_CAR, 18.9, 8.95, 106, 1, POLICE), during(Props.POLICE_CAR, 18.1, 5, 90, 1, SHOOTS),
				during(Props.WHITE_CAR, 15, 6, 100, 1, GARDEN), during(Props.WHITE_CAR, 21, 7.5, 80, 1, GARDEN),
				during(Props.AGAVE, 2.5, -2.2, 0, 1.12, GARDEN, KERB), during(Props.AGAVE, 5.2, -2.9, 70, 0.9, GARDEN, KERB), during(Props.LEANING, -11, -1.9, 0, 1, SPIN), during(Props.PALM_BUSH, -7.3, -2.5, 0, 1, SPIN, CLOSE),
				new Lines(here(0, 0, 0), lines.toArray(double[][]::new))));
		return cast;
	}
}
