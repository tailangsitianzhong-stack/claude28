package com.chaos.client;

import com.chaos.client.Bones.Limb;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.function.Function;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.phys.Vec3;

/** An enderman as the game paints it, but with elbows, knees and claws. In its own pixels: 50 from feet to crown, x to its left, z the way it faces. */
public final class Ender implements Prop {
	private static final Identifier LOOKS = Identifier.withDefaultNamespace("textures/entity/enderman/enderman.png");
	private static final Identifier EYES = Identifier.withDefaultNamespace("textures/entity/enderman/enderman_eyes.png");
	private static final Identifier GLOW = ChaosClient.id("textures/entity/glow.png");

	/**
	 * Hips, back and head as in Bones; jaw: how far the mouth is open; the palms: which way the hands close, and how far they are closed;
	 * eyes: how much light there is in them.
	 */
	public record Pose(Vec3 hips, float lean, float tilt, float look, float nod, float cock, float jaw, Limb rightArm, Limb leftArm, Limb rightLeg, Limb leftLeg, Vec3 rightPalm, Vec3 leftPalm, float rightGrip, float leftGrip, float eyes) {
		public Pose to(Pose o, double p) {
			float f = (float) p;
			return new Pose(hips.lerp(o.hips, p), lean + (o.lean - lean) * f, tilt + (o.tilt - tilt) * f, look + (o.look - look) * f, nod + (o.nod - nod) * f, cock + (o.cock - cock) * f, jaw + (o.jaw - jaw) * f,
					rightArm.to(o.rightArm, p), leftArm.to(o.leftArm, p), rightLeg.to(o.rightLeg, p), leftLeg.to(o.leftLeg, p), rightPalm.lerp(o.rightPalm, p), leftPalm.lerp(o.leftPalm, p),
					rightGrip + (o.rightGrip - rightGrip) * f, leftGrip + (o.leftGrip - leftGrip) * f, eyes + (o.eyes - eyes) * f);
		}

		public Pose head(float look, float nod, float cock) {
			return new Pose(hips, lean, tilt, look, nod, cock, jaw, rightArm, leftArm, rightLeg, leftLeg, rightPalm, leftPalm, rightGrip, leftGrip, eyes);
		}
	}

	/** Where it is at a moment, and how: wide and tall are what is left of it while it comes or goes; none of it if wide is 0. */
	public record Now(Vec3 feet, float yaw, Pose pose, float wide, float tall) {}

	private static Vec3 v(double x, double y, double z) {
		return new Vec3(x, y, z);
	}

	private static Limb limb(double ax, double ay, double az, double bx, double by, double bz) {
		return new Limb(v(ax, ay, az), v(bx, by, bz));
	}

	private static final Limb LEG = limb(2.3, 15, 0.8, 2.3, 0, 0);
	private static final Limb APART = limb(3.6, 15, 1.8, 4.4, 0, 0.6);
	private static final Vec3 IN_LEFT = v(-1, 0, 0.3);
	private static final Vec3 IN_RIGHT = v(1, 0, 0.3);

	private static Pose both(Vec3 hips, float lean, float nod, float cock, float jaw, Limb arm, Limb leg, Vec3 palm, float grip, float eyes) {
		return new Pose(hips, lean, 0, 0, nod, cock, jaw, arm.mirrored(), arm, leg.mirrored(), leg, v(-palm.x, palm.y, palm.z), palm, grip, grip, eyes);
	}

	/** Lost in thought. */
	public static final Pose IDLE = both(v(0, 30, 0), 7, 20, 0, 0, limb(6.4, 26.4, -1.2, 5.8, 12, 1.4), LEG, IN_LEFT, 0.35f, 0.5f);
	/** It has seen them, and waits. */
	public static final Pose WAITS = both(v(0, 30, 0), -5, 14, 15, 0, limb(9.4, 27.4, -2.4, 11.4, 13.6, 2.6), APART, IN_LEFT, 0.15f, 1);
	/** On one knee, a hand on the ground, the head down. */
	public static final Pose KNEELS = new Pose(v(0, 13.5, -5), 46, 0, 0, 26, 0, 0, limb(-9.5, 13.5, 5, -9, 2.4, 9), limb(9.8, 17, 0, 11.6, 5, -5), limb(-5, 17, 6.4, -4.6, 0, 3), limb(4.4, 1.6, 5.4, 3.8, 1, -9),
			v(0.2, -1, 0), v(0, -0.2, 1), 0.1f, 0.3f, 0);
	/** All of its height, claws wide. */
	public static final Pose TOWERS = both(v(0, 30, 0), -7, 24, 0, 0.25f, limb(14.5, 37, 0, 20.5, 25.5, 7.5), APART, v(-0.8, 0.1, 0.8), 0.25f, 1.3f);
	/** One arm round a neck that is at 22 and a hand on that head. */
	public static final Pose SEIZES = new Pose(v(0, 24, -1.6), 12, -3, 6, 22, 12, 0.2f, limb(-9.6, 23.6, 11.0, 5.6, 22.7, 13.4), limb(12.6, 27, 6.6, 2.6, 33, 9), limb(-4.4, 13, 3.4, -4.4, 0, -1.4), limb(4.4, 13, 3.4, 4.6, 0, -2),
			v(0.5, 0, -1), v(-0.5, -1, 0.1), 0.9f, 0.75f, 1.4f);
	/** The same, but that it stands and they do not any more: the neck is at 31. */
	public static final Pose LIFTS = new Pose(v(0, 30, -1.6), 9, -5, 8, 24, 16, 0.15f, limb(-9.6, 31.6, 11.0, 5.6, 30.7, 13.4), limb(12.8, 35.6, 6.4, 2.4, 41.6, 8.6), limb(-3.8, 15, 1.4, -4.4, 0, -1), limb(3.8, 15, 1.4, 4.6, 0, -2.6),
			v(0.5, 0, -1), v(-0.5, -1, 0.1), 0.95f, 0.8f, 1.5f);
	/** Down beside an ear, with its mouth open. */
	public static final Pose SCREAMS = new Pose(v(0, 30, -1.8), 17, -9, 10, 20, 24, 1, LIFTS.rightArm, LIFTS.leftArm, LIFTS.rightLeg, LIFTS.leftLeg, LIFTS.rightPalm, LIFTS.leftPalm, 1, 0.9f, 2.2f);
	/** With one jerk to the side. */
	public static final Pose SNAPS = new Pose(v(0, 30, -1.8), 10, 12, -12, 14, -16, 0, limb(-10.8, 33.0, 9.4, 4.0, 31.6, 13.4), limb(13.8, 36.4, 7.4, 8.4, 37.0, 13.2), LIFTS.rightLeg, LIFTS.leftLeg, LIFTS.rightPalm, LIFTS.leftPalm, 1, 1, 2.2f);
	/** Done; and who are you? */
	public static final Pose STARES = both(v(0, 30, 0), -3, 5, -20, 0, limb(8.4, 27, -1.6, 9.0, 12.8, 2.0), APART, IN_LEFT, 0.3f, 1.5f);

	private final Function<Float, Now> now;
	private final int light;

	public Ender(int light, Function<Float, Now> now) {
		this.light = light;
		this.now = now;
	}

	@Override
	public void submit(PoseStack poses, SubmitNodeCollector nodes, Vec3 eye, float seconds) {
		Now n = now.apply(seconds);
		if (n == null || n.wide <= 0.01f) {
			return;
		}
		Pose p = n.pose;
		poses.translate(n.feet.x - eye.x, n.feet.y - eye.y, n.feet.z - eye.z);
		poses.mulPose(Axis.YP.rotationDegrees(-n.yaw));
		poses.scale(n.wide / 16, n.tall / 16, n.wide / 16);
		nodes.submitCustomGeometry(poses, RenderTypes.entityCutout(LOOKS), (at, buffer) -> body(new Bones.Painter(at, buffer, light), p, seconds));
		if (p.eyes > 0.02f) {
			nodes.submitCustomGeometry(poses, RenderTypes.eyes(EYES), (at, buffer) -> {
				Bones.Axes head = head(p);
				Vec3 neck = neck(p, seconds).add(head.of(0, 5 * p.jaw, 0));
				new Bones.Painter(at, buffer, LightCoordsUtil.FULL_BRIGHT).box(neck, head, -4.03, -0.03, -4.03, 4.03, 8.03, 4.03, 0, 0, 8, 8, 8);
			});
			nodes.submitCustomGeometry(poses, RenderTypes.eyes(GLOW), (at, buffer) -> {
				Bones.Axes head = head(p);
				Vec3 neck = neck(p, seconds).add(head.of(0, 5 * p.jaw, 0));
				float strong = Math.min(1, p.eyes * 0.6f);
				for (int side : new int[] {-1, 1}) {
					Vec3 middle = neck.add(head.of(side * 2.5, 3.5, 4.4));
					glow(at, buffer, middle, head.x().scale(3.4 + 1.6 * p.eyes), head.y().scale(1.5 + 0.9 * p.eyes), strong);
				}
			});
		}
	}

	private static Bones.Axes back(Pose p) {
		return Bones.Axes.PLAIN.then(0, p.lean, p.tilt);
	}

	private static Bones.Axes head(Pose p) {
		return back(p).then(p.look, p.nod, p.cock);
	}

	private static Vec3 neck(Pose p, float seconds) {
		return p.hips.add(back(p).of(0, 12 + 0.15 * Math.sin(seconds * 2.1), 0));
	}

	private static void body(Bones.Painter paint, Pose p, float seconds) {
		Bones.Axes back = back(p);
		Bones.Axes head = head(p);
		Vec3 neck = neck(p, seconds);
		paint.box(p.hips, back, -4, 0, -2, 4, 12, 2, 32, 16, 8, 12, 4);
		paint.box(neck.add(head.of(0, 5 * p.jaw, 0)), head, -4, 0, -4, 4, 8, 4, 0, 0, 8, 8, 8);
		paint.box(neck, head, -3.5, 0.5, -3.5, 3.5, 7.5, 3.5, 0, 16, 8, 8, 8);
		for (int side : new int[] {-1, 1}) {
			Limb arm = side < 0 ? p.rightArm : p.leftArm;
			Limb leg = side < 0 ? p.rightLeg : p.leftLeg;
			Vec3 shoulder = p.hips.add(back.of(side * 5, 10.8, 0));
			paint.bone(shoulder, arm.bend(), 1.08, 56, 2, 14);
			paint.bone(arm.bend(), arm.end(), 1.16, 56, 16, 14);
			paint.bone(p.hips.add(back.of(side * 2, 0, 0)), leg.bend(), 1.08, 56, 2, 14);
			paint.bone(leg.bend(), leg.end(), 1.04, 56, 16, 14);
			hand(paint, arm, side < 0 ? p.rightPalm : p.leftPalm, side < 0 ? p.rightGrip : p.leftGrip);
		}
	}

	private static void hand(Bones.Painter paint, Limb arm, Vec3 palm, float grip) {
		Vec3 along = arm.end().subtract(arm.bend()).normalize();
		Vec3 in = palm.subtract(along.scale(palm.dot(along))).normalize();
		Vec3 row = along.cross(in).normalize();
		for (int i = 0; i < 5; i++) {
			boolean thumb = i == 4;
			Vec3 root = arm.end().add(thumb ? row.scale(-1.2).subtract(along.scale(1.2)) : row.scale((i - 1.5) * 0.72).subtract(along.scale(0.3)));
			Vec3 way = thumb ? along.scale(0.5).subtract(row.scale(0.8)).add(in.scale(0.3)).normalize() : along.add(row.scale((i - 1.5) * 0.22 * (1 - grip))).normalize();
			double lasts = thumb ? 0.7 : i == 1 || i == 2 ? 1.08 : 0.92;
			Vec3 middle = root.add(way.scale((2.9 - 1.0 * grip) * lasts)).add(in.scale((0.5 + 1.5 * grip) * lasts));
			Vec3 tip = middle.add(way.scale((2.6 - 3.0 * grip) * lasts)).add(in.scale((0.9 + 1.9 * grip) * lasts));
			paint.bone(root, middle, 0.40, 56, 6, 3);
			paint.bone(middle, tip, 0.28, 56, 6, 3);
		}
	}

	private static void glow(PoseStack.Pose at, com.mojang.blaze3d.vertex.VertexConsumer buffer, Vec3 m, Vec3 x, Vec3 y, float strong) {
		int color = 0xff000000 | (int) (235 * strong) << 16 | (int) (70 * strong) << 8 | (int) (255 * strong);
		Vec3[] c = {m.subtract(x).add(y), m.subtract(x).subtract(y), m.add(x).subtract(y), m.add(x).add(y)};
		float[][] uv = {{0, 0}, {0, 1}, {1, 1}, {1, 0}};
		for (int i = 0; i < 4; i++) {
			Box.dot(at, buffer, (float) c[i].x, (float) c[i].y, (float) c[i].z, uv[i][0], uv[i][1], color, LightCoordsUtil.FULL_BRIGHT, 0, 1, 0);
		}
	}

	/** Light with nothing in it, always turned to whoever looks: how wide, how tall and how bright it is at each moment. */
	public static Prop light(Vec3 middle, Function<Float, float[]> how) {
		return (poses, nodes, eye, seconds) -> {
			float[] h = how.apply(seconds);
			if (h[2] <= 0.01f) {
				return;
			}
			poses.translate(middle.x - eye.x, middle.y - eye.y, middle.z - eye.z);
			poses.mulPose(Minecraft.getInstance().gameRenderer.getMainCamera().rotation());
			nodes.submitCustomGeometry(poses, RenderTypes.eyes(GLOW), (at, buffer) -> glow(at, buffer, Vec3.ZERO, v(h[0], 0, 0), v(0, h[1], 0), Math.min(1, h[2])));
		};
	}
}
