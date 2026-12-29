package com.topfive.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.topfive.Sets;
import java.util.List;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** Number 1: a ride in a chair on wheels, and a skull that comes apart. Counted in pictures of the video. */
final class Stroll extends Clip {
	private static final int SKULL = 1482;
	private static final double EYE = 2.2;
	private static final double SOUTH = 2.74;
	/** How high the hips are when it sits. */
	private static final double SEAT = 0.54;
	/** Half of the picture is so high, a block from the eye. */
	private static final double HALF = Math.tan(Math.toRadians(25));
	/** Which way the camera looks. */
	private final Keys camera = new Keys(new double[] {1410, 120.3, 17}, new double[] {1422, 118.8, 16.6}, new double[] {1430, 117.4, 17}, new double[] {1438, 114.8, 17.2}, new double[] {1446, 112.3, 17.4}, new double[] {1454, 109.3, 17},
			new double[] {1458, 107.3, 16.8}, new double[] {1466, 102.8, 17}, new double[] {1470, 100.3, 17.2}, new double[] {1474, 99.3, 17}, new double[] {1482, 99.3, 17});
	/** Where the skeleton is in the picture, how far off, and which way its chair is turned. */
	private final Keys ride = new Keys(new double[] {1410, 0.52, 3.85, -78}, new double[] {1418, 0.52, 3.8, -75}, new double[] {1426, 0.56, 3.7, -70}, new double[] {1434, 0.63, 3.55, -64}, new double[] {1442, 0.69, 3.4, -56}, new double[] {1448, 0.7, 3.35, -46}, new double[] {1452, 0.69, 3.35, -36}, new double[] {1456, 0.7, 3.35, -22}, new double[] {1460, 0.73, 3.4, -10}, new double[] {1464, 0.77, 3.45, 2}, new double[] {1468, 0.82, 3.45, 10}, new double[] {1473, 0.84, 3.45, 15}, new double[] {1482, 0.84, 3.45, 16});

	Stroll() {
		super(5, 1410, 1506, 460);
	}

	/** At the end there is no edge that holds it. */
	@Override
	int wide(float t) {
		return t * Cards.FPS < SKULL ? wide : 1280;
	}

	@Override
	Shot shot(float t) {
		float f = t * Cards.FPS;
		return new Shot(here(0, EYE + 0.015 * Math.sin(f * 0.4), SOUTH), (float) camera.get(f, 1), (float) camera.get(f, 2), 2.5f, 50);
	}

	private Pose skeleton(float t) {
		float f = t * Cards.FPS;
		double aside = Math.atan((ride.get(f, 1) - 0.5) * 2 * HALF * wide / 720);
		double to = Math.toRadians(camera.get(f, 1)) + aside;
		double far = ride.get(f, 2);
		// it pushes itself along with its feet, one after the other
		double step = Math.sin(f * 0.24);
		return stands(-Math.sin(to) * far, SEAT - Pose.HIPS, SOUTH + Math.cos(to) * far, ride.get(f, 3)).chest(-2 + 2 * step, 3 * step, 0).head(-6, f < 1450 ? 14 + 6 * step : 14 * Math.max(0, 1 - (f - 1450) / 12), 2).jaw(3)
				.right(38, 9, 0, 42).left(38, 9, 0, 42).legs(86 + 5 * step, 4, 66 - 24 * step, 86 - 5 * step, 4, 66 + 24 * step);
	}

	private Role standing(Boxes boxes, double x, double z, double yaw, double size) {
		Vec3 at = here(x, 0, z);
		return new Thing(boxes, t -> at, (float) yaw, (float) size);
	}

	@Override
	List<Role> cast() {
		Vec3 middle = here(0, 0, 0);
		double[][] ground = new double[21][];
		ground[0] = new double[] {-40, 0, 14, 14, 0x22a05848}; // a little red in the stone
		ground[1] = new double[] {-40, 0, 14, 0.3, 0x60e0d4d0}; // the kerb
		ground[2] = new double[] {-40, -0.1, 14, 0, 0x80282028};
		ground[3] = new double[] {-40, 1.7, 14, 1.725, 0x70403438};
		for (int i = 4; i < 20; i++) {
			ground[i] = new double[] {(i - 16) * 2.5 + 0.4, 0.3, (i - 16) * 2.5 + 0.425, 14, 0x70403438};
		}
		ground[20] = new double[] {-90, -9, 14, -0.1, 0x5c4a4058}; // the road is darker
		return List.of(new Skeleton(Bones.BLACK, this::skeleton), new Lines(middle, ground), new Role() {
			@Override
			public Vec3 at(float t) {
				Vec3 hips = skeleton(t).where();
				return new Vec3(hips.x, middle.y, hips.z);
			}

			@Override
			public void draw(float t, PoseStack poses, SubmitNodeCollector nodes, int light, CameraRenderState camera) {
				poses.pushPose();
				poses.mulPose(Axis.YP.rotationDegrees(-skeleton(t).yaw()));
				Props.WALKER.draw(poses, nodes, light);
				for (int i = 0; i < 4; i++) {
					poses.pushPose();
					poses.translate((i % 2 * 2 - 1) * 7.4 / 16, 2.7 / 16, (i < 2 ? 12.8 : -6.6) / 16);
					poses.mulPose(Axis.XP.rotationDegrees(t * Cards.FPS * 7));
					Props.WHEEL.draw(poses, nodes, light);
					poses.popPose();
				}
				poses.popPose();
			}

			@Override
			public float shadow() {
				return 0.5f;
			}
		}, standing(Props.WHITE_CAR, -34, -7.6, 90, 1), standing(Props.WHITE_CAR, -43, -7.6, 90, 1), standing(Props.WHITE_CAR, -26.5, 0.9, 82, 1.1), standing(Props.VAN, -37, 1.5, 90, 1), new Skull(this), new Veil(this, t -> 46f, t -> 0x4a767a98), new Veil(this, t -> 0.3f, t -> t * Cards.FPS < SKULL ? 0x2a5a3c50 : 0),
				new Bars());
	}

	/** Where in front of the camera something is: across and up in heights of the picture. */
	static Vec3 before(Shot shot, double x, double y, double far) {
		double yaw = Math.toRadians(shot.yaw());
		double roll = Math.toRadians(shot.roll());
		Vec3 right = new Vec3(-Math.cos(yaw), 0, -Math.sin(yaw));
		Vec3 up = Vec3.directionFromRotation(shot.pitch() - 90, shot.yaw());
		double high = 2 * HALF * far;
		Vec3 across = right.scale(Math.cos(roll)).add(up.scale(-Math.sin(roll)));
		Vec3 over = up.scale(Math.cos(roll)).add(right.scale(Math.sin(roll)));
		return Vec3.directionFromRotation(shot.pitch(), shot.yaw()).scale(far).add(across.scale(x * high)).add(over.scale(y * high));
	}

	/** The black on both sides, but behind the skull. */
	private final class Bars implements Role {
		@Override
		public Vec3 at(float t) {
			return t * Cards.FPS < SKULL ? null : shot(t).eye();
		}

		@Override
		public void draw(float t, PoseStack poses, SubmitNodeCollector nodes, int light, CameraRenderState camera) {
			Shot shot = shot(t);
			// solid, or clouds and window panes are seen through it
			nodes.submitCustomGeometry(poses, RenderTypes.entityCutout(Bones.WHITE.skin), (last, buffer) -> {
				for (int side = -1; side <= 1; side += 2) {
					for (int i = 0; i < 4; i++) {
						double x = side * (i == 0 || i == 3 ? wide / 1440.0 : 3);
						Vec3 corner = before(shot, x, i < 2 ? -1 : 1, 2.2);
						buffer.addVertex(last, (float) corner.x, (float) corner.y, (float) corner.z).setColor(0xff000000).setUv(10 / 64f, 2 / 64f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xf000f0).setNormal(last, 0, 1, 0);
					}
				}
			});
		}
	}

	static float opens(float f) {
		return Mth.clamp((f - SKULL - 1) / 23, 0, 1);
	}
}
