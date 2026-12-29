package com.topfive.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.List;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** Number 4: it hangs from a blade of the fan under the ceiling, and somebody turns that on. Counted in pictures of the video. */
final class Fly extends Clip {
	private static final double EYE = 2.9;
	private static final double BLADES = 4.3;
	private static final double REACH = 2.05;
	private static final double STRING = 0.42;
	/** From the hips to the top of the head. */
	private static final double UP = 2 - Pose.HIPS;
	/** It has gone past the camera, and is not seen again. */
	private static final float GONE = 582.5f;

	/** Where the blade with the skeleton points: 0 is south, 90 is west. */
	private final Keys turn = Keys.line(433, 30, 474, 32, 480, 34, 486, 38, 492, 44, 498, 52, 504, 62, 510, 74, 516, 87, 522, 102, 528, 119, 534, 137, 540, 156, 545, 173, 552, 212, 560, 260, 568, 292, 572, 308, 575, 321, 578, 339, 579, 353, 580, 363, 583, 384, 614, 570);
	/** How far it swings out. */
	private final Keys swing = Keys.line(433, 0, 474, 0, 480, -3, 490, 2, 504, 3, 516, 8, 528, 6, 545, 7, 560, 12, 568, 16, 575, 25, 583, 26);
	private final Keys faces = Keys.line(433, -62, 486, -62, 492, -54, 495, -44, 498, -28, 504, -2, 507, 9, 513, 20, 519, 52, 528, 74, 545, 90, 575, 74, 583, 84);
	private final Keys camera = new Keys(at(433, 0, 2.27, 113, -25), at(441, 0, 2.27, 112.5, -26), at(456, 0, 2.28, 112.8, -25.4), at(474, 0, 2.27, 112, -25), at(480, 0, 2.29, 112, -13), at(483, 0.02, 2.3, 111, -19),
			at(486, 0.05, 2.32, 110, -26), at(492, 0.12, 2.3, 106, -27), at(498, 0.25, 2.2, 108, -24), at(504, 0.4, 2.02, 111, -19), at(510, 0.5, 1.98, 113.5, -18), at(516, 0.56, 2.04, 117.5, -17), at(522, 0.57, 2.2, 127, -16),
			at(528, 0.55, 2.22, 132.5, -14), at(534, 0.24, 2.25, 144.5, -14), at(540, 0.1, 2.2, 156, -14), at(545, 0.05, 2, 165, -15), at(547, 0, 1.9, 170, -15), at(551, -0.1, 1.65, 192, -16), at(554, -0.13, 1.55, 196, -17),
			at(556, -0.15, 1.45, 205, -18), at(560, -0.2, 1.35, 214, -20), at(564, -0.26, 1.38, 226, -21), at(568, -0.3, 1.45, 235, -23), at(572, -0.25, 1.6, 244.5, -27), at(575, -0.17, 1.78, 249, -33), at(577, -0.2, 2.1, 248, -34),
			at(578, -0.2, 2.3, 247, -34), at(579, 0, 2.7, 211, -40), at(580, 0, 2.7, 204, -43), at(582, 0, 2.7, 201, -45), at(584, 0, 2.7, 199, -47), at(586, 0, 2.7, 190, -48), at(587, 0, 2.7, 181, -47), at(589, 0, 2.7, 168, -46),
			at(592, 0, 2.7, 158, -45), at(594, 0, 3.5, 153, -30), at(597, 0, 4, 151, -24), at(603, 0, 4.6, 151, -16), at(608, 0, 4.6, 154, -14), at(611, 0, 4.6, 163, -12), at(614, 0, 4.6, 166, -12));
	/** What is behind it is black at first; later it is all rather dark. */
	private final Keys behind = Keys.line(433, 252, 483, 250, 489, 225, 492, 190, 495, 130, 498, 75, 504, 25, 510, 0);
	private final Keys dark = Keys.line(433, 70, 484, 80, 495, 40, 501, 0, 583, 0, 590, 20, 597, 90, 614, 110);

	Fly() {
		super(1, 433, 615, 738);
	}

	private static double[] at(double when, double x, double z, double yaw, double pitch) {
		return cam(when, x, EYE, z, yaw, pitch, 0, 52);
	}

	@Override
	Shot shot(float t) {
		return shot(camera, t * Cards.FPS);
	}

	private Pose skeleton(float t) {
		float f = t * Cards.FPS;
		if (f > GONE) {
			return null;
		}
		double at = Math.toRadians(turn.get(f, 1));
		double out = Math.toRadians(swing.get(f, 1));
		double x = -Math.sin(at);
		double z = Math.cos(at);
		double far = REACH + (STRING + UP) * Math.sin(out);
		double yaw = faces.get(f, 1) + 4 * Math.sin(f * 0.11);
		double turned = Math.toRadians(yaw);
		// its head leans in while its feet fly out
		double forward = -(x * -Math.sin(turned) + z * Math.cos(turned)) * Math.toDegrees(out);
		double right = -(x * -Math.cos(turned) + z * -Math.sin(turned)) * Math.toDegrees(out);
		double sway = Math.sin(f * 0.23) * Math.min(1, Math.max(0, (f - 476) / 30));
		return stands(x * far, BLADES - (STRING + UP) * Math.cos(out) - Pose.HIPS, z * far, yaw).lean(forward, right, 0).head(4 + 2 * sway, 3 * sway, 3).chest(2 * sway, 0, 0).jaw(f < 495 ? 34 : f < 550 ? 26 : 12)
				.right(-3 + 5 * sway, 7, 0, 6).left(3 - 5 * sway, 7, 0, 6).legs(4 + 6 * sway, 2, 8, -2 - 6 * sway, 2, 8);
	}

	/** The same darkness, but for the ceiling, which is closer than that. */
	private final class Above implements Role {
		@Override
		public Vec3 at(float t) {
			return behind.get(t * Cards.FPS, 1) < 1 ? null : here(0, 4.95, 0);
		}

		@Override
		public void draw(float t, PoseStack poses, SubmitNodeCollector nodes, int light, CameraRenderState camera) {
			int color = (int) behind.get(t * Cards.FPS, 1) << 24 | 0x020403;
			nodes.submitCustomGeometry(poses, RenderTypes.debugQuads(), (last, buffer) -> {
				buffer.addVertex(last, -6, 0, -6).setColor(color);
				buffer.addVertex(last, 6, 0, -6).setColor(color);
				buffer.addVertex(last, 6, 0, 6).setColor(color);
				buffer.addVertex(last, -6, 0, 6).setColor(color);
			});
		}
	}

	private Role standing(Boxes boxes, double x, double y, double z, double yaw) {
		Vec3 at = here(x, y, z);
		return new Thing(boxes, t -> at, (float) yaw, 1);
	}

	@Override
	List<Role> cast() {
		return List.of(new Skeleton(Bones.CREAM, this::skeleton) {
			@Override
			public void draw(float t, PoseStack poses, SubmitNodeCollector nodes, int light, CameraRenderState camera) {
				super.draw(t, poses, nodes, 0xf000f0, camera);
			}

			@Override
			void wears(float t, Pose pose, PoseStack poses, SubmitNodeCollector nodes, int light) {
				poses.pushPose();
				model.toHead(pose, poses);
				Props.CORD.draw(poses, nodes, light);
				poses.popPose();
			}
		}, new Fan(), new Above(), new Veil(this, t -> {
			Pose pose = skeleton(t);
			return pose == null ? 1f : (float) pose.where().add(0, 1.6, 0).distanceTo(shot(t).eye()) + 0.75f;
		}, t -> (int) behind.get(t * Cards.FPS, 1) << 24 | 0x020403), new Veil(this, t -> 0.2f, t -> (int) dark.get(t * Cards.FPS, 1) << 24 | 0x050505),
				standing(Props.CEILING, 0, 3, 0, 0), standing(Props.WALL, 0, 0, -5.99, 0), standing(Props.WALL, -5.99, 0, 0, 270), standing(Props.WALL, 5.99, 0, 0, 90),
				standing(Props.SHELF, 0, 0.3, -5.4, 0), standing(Props.SHELF, -5.4, 0.3, 0, 90), standing(Props.SHELF, 5.4, 0.3, 0, 90), standing(Props.FRAME, -5.5, 1.5, -2.4, 270), standing(Props.VASE, -4.9, 1.5, -5.2, 320),
				standing(Props.BOOKS, -2.6, 1.5, -5.5, 0), standing(Props.GLOW, 0.2, 1.5, -5.4, 0), standing(Props.FRAME, 1.4, 1.5, -5.5, 0), standing(Props.SCREEN, 3, 1.5, -5.5, 0), standing(Props.PINK, 5.2, 1.5, -4.4, 90),
				standing(Props.VENT, 5.95, 4.05, -4, 90));
	}

	/** Five blades, four lamps, and no hurry at first. */
	private final class Fan implements Role {
		@Override
		public Vec3 at(float t) {
			return here(0, BLADES, 0);
		}

		@Override
		public void draw(float t, PoseStack poses, SubmitNodeCollector nodes, int light, CameraRenderState camera) {
			int bright = Math.round(Mth.clamp((t * Cards.FPS - 484) / 2, 2, 13)); // where it is there is a ceiling, and no light in that
			light = bright << 20 | bright << 4;
			Props.FAN.draw(poses, nodes, light);
			for (int i = 0; i < 5; i++) {
				poses.pushPose();
				poses.mulPose(Axis.YP.rotationDegrees(-(float) turn.get(t * Cards.FPS, 1) - 72 * i));
				Props.BLADE.draw(poses, nodes, light);
				poses.popPose();
			}
		}
	}
}
