package com.chaos.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import java.util.function.Function;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.phys.Vec3;

/**
 * A skeleton as the game paints it, but with elbows, knees and fingers, so that it can put its hands together and cross its legs.
 * Everything is in the pixels of the game's own skeleton: 32 of them from feet to crown, x to its left, z the way it faces.
 */
public final class Bones implements Prop {
	private static final Identifier LOOKS = Identifier.withDefaultNamespace("textures/entity/skeleton/skeleton.png");
	private static final Identifier BOW = Identifier.withDefaultNamespace("textures/item/bow.png");

	/** One arm or leg: where it bends, where it ends. */
	public record Limb(Vec3 bend, Vec3 end) {
		Limb to(Limb other, double part) {
			return new Limb(bend.lerp(other.bend, part), end.lerp(other.end, part));
		}

		Limb mirrored() {
			return new Limb(new Vec3(-bend.x, bend.y, bend.z), new Vec3(-end.x, end.y, end.z));
		}
	}

	/**
	 * hips: the middle of them. lean, tilt: of the back, forward and to its left. look, nod, cock: of the head, against the back: to its left, down, on
	 * its left shoulder. sign: how far the hands make the sign; points: how far the left forefinger is stretched; eyes: how much they glow.
	 */
	public record Pose(Vec3 hips, float lean, float tilt, float look, float nod, float cock, Limb rightArm, Limb leftArm, Limb rightLeg, Limb leftLeg, float sign, float points, float eyes) {
		public Pose to(Pose o, double p) {
			float f = (float) p;
			return new Pose(hips.lerp(o.hips, p), lean + (o.lean - lean) * f, tilt + (o.tilt - tilt) * f, look + (o.look - look) * f, nod + (o.nod - nod) * f, cock + (o.cock - cock) * f,
					rightArm.to(o.rightArm, p), leftArm.to(o.leftArm, p), rightLeg.to(o.rightLeg, p), leftLeg.to(o.leftLeg, p), sign + (o.sign - sign) * f, points + (o.points - points) * f, eyes + (o.eyes - eyes) * f);
		}

		public Pose looking(float look, float nod) {
			return new Pose(hips, lean, tilt, look, nod, cock, rightArm, leftArm, rightLeg, leftLeg, sign, points, eyes);
		}
	}

	private static Vec3 v(double x, double y, double z) {
		return new Vec3(x, y, z);
	}

	private static final Limb STANDS = new Limb(v(2, 6, 0.3), v(2, 0, 0));
	private static final Limb HANGS = new Limb(v(5.6, 16.4, -0.6), v(5.4, 11, 0.8));
	public static final Pose STANDING = new Pose(v(0, 12, 0), 0, 0, 0, 0, 0, HANGS.mirrored(), HANGS, STANDS.mirrored(), STANDS, 0, 0, 0);
	/** Both hands thrown wide, just before they come together. */
	private static final Limb WIDE = new Limb(v(9.6, 19.0, 3.0), v(10.6, 23.6, 6.0));
	private static final Limb STEPS = new Limb(v(3.2, 6, 0.9), v(3.9, 0, 0.4));
	public static final Pose WINDS_UP = new Pose(v(0, 11.7, 0), -4, 0, 0, 4, 0, WIDE.mirrored(), WIDE, STEPS.mirrored(), STEPS, 0.4f, 0, 0.3f);
	/** Hands together before the chin, two fingers of each upright and tip to tip, the others through one another. */
	private static final Limb SIGN = new Limb(v(8.2, 15.6, 4.2), v(1.5, 18.2, 8.2));
	public static final Pose SIGNS = new Pose(v(0, 11.6, 0), 5, 0, 0, 7, 0, SIGN.mirrored(), SIGN, STEPS.mirrored(), STEPS, 1, 0, 1);
	/** On a seat whose top is at 0: one leg over the other, cheek on the fist, the other hand on the arm of the throne. */
	public static final Pose SITS = new Pose(v(0, 1.2, -0.6), -7, -9, 0, 9, -13, new Limb(v(-8.0, 6.2, 3.4), v(-5.6, 11.4, 5.0)), new Limb(v(7.7, 6.1, -0.4), v(7.8, 5.9, 5.8)),
			new Limb(v(1.4, 4.0, 7.0), v(5.6, -1.2, 10.8)), new Limb(v(2.5, 1.2, 6.9), v(1.7, -6.6, 7.9)), 0, 0, 1);
	/** The same, but that a finger goes up. */
	public static final Pose LIFTS = new Pose(SITS.hips, -7, -9, 0, 9, -13, SITS.rightArm, new Limb(v(8.0, 7.0, 3.0), v(6.9, 12.4, 5.8)), SITS.rightLeg, SITS.leftLeg, 0, 1, 1);
	/** And down at whoever is meant. */
	public static final Pose POINTS = new Pose(SITS.hips, -5, -8, 0, 7, -10, SITS.rightArm, new Limb(v(7.8, 7.6, 4.0), v(6.2, 9.4, 9.8)), SITS.rightLeg, SITS.leftLeg, 0, 1, 1);

	private final Vec3 feet;
	private final double pixel;
	private final int light;
	private final Function<Float, Float> turned;
	private final Function<Float, Pose> pose;
	/** When it lets go of its bow; never had one if that is before 0. */
	private final float drops;

	public Bones(Vec3 feet, double pixel, int light, Function<Float, Float> turned, Function<Float, Pose> pose, float drops) {
		this.feet = feet;
		this.pixel = pixel;
		this.light = light;
		this.turned = turned;
		this.pose = pose;
		this.drops = drops;
	}

	@Override
	public void submit(PoseStack poses, SubmitNodeCollector nodes, Vec3 eye, float seconds) {
		poses.translate(feet.x - eye.x, feet.y - eye.y, feet.z - eye.z);
		poses.mulPose(Axis.YP.rotationDegrees(-turned.apply(seconds)));
		poses.scale((float) pixel, (float) pixel, (float) pixel);
		Pose now = pose.apply(seconds);
		nodes.submitCustomGeometry(poses, RenderTypes.entityCutout(LOOKS), (at, buffer) -> new Painter(at, buffer, light).body(now, seconds));
		if (now.eyes > 0.02f) {
			nodes.submitCustomGeometry(poses, RenderTypes.entityCutout(Box.pattern("redstone_block")), (at, buffer) -> new Painter(at, buffer, LightCoordsUtil.FULL_BRIGHT).eyes(now, seconds));
		}
		if (drops >= 0) {
			nodes.submitCustomGeometry(poses, RenderTypes.entityCutout(BOW), (at, buffer) -> new Painter(at, buffer, light).bow(now, seconds - drops));
		}
	}

	/** Three directions at right angles, turned with whatever they belong to. */
	private record Axes(Vec3 x, Vec3 y, Vec3 z) {
		static final Axes PLAIN = new Axes(v(1, 0, 0), v(0, 1, 0), v(0, 0, 1));

		Vec3 of(double a, double b, double c) {
			return x.scale(a).add(y.scale(b)).add(z.scale(c));
		}

		/** Turned to its left, then nodding forward, then over to its left. */
		Axes then(float left, float forward, float over) {
			double l = Math.toRadians(left);
			double f = Math.toRadians(forward);
			double o = Math.toRadians(over);
			Vec3 z1 = z.scale(Math.cos(l)).add(x.scale(Math.sin(l)));
			Vec3 x1 = x.scale(Math.cos(l)).subtract(z.scale(Math.sin(l)));
			Vec3 y2 = y.scale(Math.cos(f)).add(z1.scale(Math.sin(f)));
			Vec3 z2 = z1.scale(Math.cos(f)).subtract(y.scale(Math.sin(f)));
			Vec3 y3 = y2.scale(Math.cos(o)).add(x1.scale(Math.sin(o)));
			Vec3 x3 = x1.scale(Math.cos(o)).subtract(y2.scale(Math.sin(o)));
			return new Axes(x3, y3, z2);
		}
	}

	private record Painter(PoseStack.Pose at, VertexConsumer buffer, int light) {
		void body(Pose p, float seconds) {
			Axes back = Axes.PLAIN.then(0, p.lean, p.tilt);
			double breath = 0.12 * Math.sin(seconds * 2.4);
			box(p.hips, back, -4, 0, -2, 4, 12 + breath, 2, 16, 16, 8, 12, 4);
			Vec3 neck = p.hips.add(back.of(0, 12 + breath, 0));
			Axes head = back.then(p.look, p.nod, p.cock);
			box(neck, head, -4, 0, -4, 4, 8, 4, 0, 0, 8, 8, 8);
			for (int side : new int[] {-1, 1}) {
				Limb arm = side < 0 ? p.rightArm : p.leftArm;
				Limb leg = side < 0 ? p.rightLeg : p.leftLeg;
				Vec3 shoulder = p.hips.add(back.of(side * 5, 10.6 + breath, 0));
				limb(shoulder, arm, 40);
				limb(p.hips.add(back.of(side * 2, 0, 0)), leg, 0);
				hand(arm, side, p.sign, side > 0 ? p.points : 0);
			}
		}

		void eyes(Pose p, float seconds) {
			Axes back = Axes.PLAIN.then(0, p.lean, p.tilt);
			Vec3 neck = p.hips.add(back.of(0, 12 + 0.12 * Math.sin(seconds * 2.4), 0));
			Axes head = back.then(p.look, p.nod, p.cock);
			for (double x : new double[] {-3, 1}) {
				box(neck, head, x + 1 - p.eyes, 3, 3.6, x + 1 + p.eyes, 4, 4.06, 0, 0, 8, 8, 8);
			}
		}

		private void limb(Vec3 from, Limb limb, int u) {
			bone(from, limb.bend, 1, u, 18, 6);
			bone(limb.bend, limb.end, 0.96, u, 24, 6);
		}

		private void hand(Limb arm, int side, float sign, float points) {
			Vec3 along = arm.end.subtract(arm.bend).normalize();
			Vec3 up = along.lerp(v(-side * 0.20, 1, 0.12), sign).normalize();
			Vec3 palm = v(-side, 0.1, 0); // towards the other hand
			palm = palm.subtract(up.scale(palm.dot(up))).normalize();
			Vec3 row = up.cross(palm).scale(-side).normalize(); // forefinger foremost
			Vec3 wrist = arm.end;
			double k = 1 + 0.45 * sign; // it is about the hands then
			Vec3 knuckles = wrist.add(up.scale(1.7 * k));
			for (int i = 0; i < 4; i++) {
				Vec3 beside = row.scale((1.5 - i) * 0.62 * k);
				Vec3 root = knuckles.add(beside);
				bone(wrist.add(beside.scale(0.7)), root, 0.36 * k, 8, 10, 3);
				boolean straight = i < 2;
				Vec3 loose = root.add(up.scale(1.0)).add(palm.scale(0.35));
				Vec3 looseTip = loose.add(up.scale(0.6)).add(palm.scale(0.8));
				Vec3 bent = straight ? root.add(up.scale(2.0 * k)) : root.add(up.scale(0.45 * k)).add(palm.scale(0.7));
				Vec3 bentTip = straight ? bent.add(up.scale(1.7 * k)).add(palm.scale(0.25)) : bent.add(palm.scale(1.9 * k)).subtract(up.scale(0.35 * k));
				Vec3 out = i == 0 ? root.add(along.scale(1.6)) : root.add(along.scale(0.4)).add(palm.scale(0.7));
				Vec3 outTip = i == 0 ? out.add(along.scale(1.6)) : out.add(palm.scale(0.2)).subtract(along.scale(0.9));
				Vec3 middle = loose.lerp(bent, sign).lerp(out, points);
				Vec3 tip = looseTip.lerp(bentTip, sign).lerp(outTip, points);
				bone(root, middle, 0.31 * k, 8, 10, 2);
				bone(middle, tip, 0.27 * k, 8, 10, 2);
			}
			Vec3 thumb = wrist.add(up.scale(0.8)).add(row.scale(1.1));
			bone(thumb, thumb.add(up.scale(1.0)).add(palm.scale(0.9)).add(row.scale(0.5)), 0.32 * k, 8, 10, 2);
		}

		void bow(Pose p, float since) {
			Vec3 hand = p.rightArm.end;
			Axes axes = Axes.PLAIN;
			if (since > 0) { // let go: down it goes, and lies there
				double falls = Math.min(1, since / 0.24);
				double low = 0.5 + (11.0 - 0.5) * (1 - falls * falls);
				hand = v(-6.2 - 2.5 * falls, low, 1.5);
				axes = axes.then(0, 0, (float) (-86 * falls * falls));
			}
			double s = 0.7071 * 0.95;
			for (int layer = -2; layer <= 2; layer++) { // the picture stands on its corner
				Vec3 middle = hand.add(axes.of(layer * 0.2, 0, 1.2));
				Vec3 u = axes.of(0, s, s).scale(8);
				Vec3 w = axes.of(0, -s, s).scale(8);
				quad(middle.subtract(u).subtract(w), middle.subtract(u).add(w), middle.add(u).add(w), middle.add(u).subtract(w), 0, 0, 0, 1, 1, 1, 1, 0, axes.x);
			}
		}

		/** From here to there, square, with that part of the strip u of the picture. */
		void bone(Vec3 from, Vec3 to, double thick, int u, int v, int tall) {
			Vec3 along = to.subtract(from);
			double lasts = along.length();
			if (lasts < 1e-3) {
				return;
			}
			Vec3 y = along.scale(-1 / lasts);
			Vec3 x = y.cross(v(0, 0.02, 1));
			x = x.lengthSqr() < 1e-3 ? v(1, 0, 0) : x.normalize();
			Vec3 z = x.cross(y).normalize();
			Vec3 a = x.scale(thick);
			Vec3 b = z.scale(thick);
			Vec3 low = to.add(y.scale(-thick * 0.35));
			Vec3 high = from.add(y.scale(thick * 0.35));
			Vec3[] round = {a.scale(-1).subtract(b), a.scale(-1).add(b), a.add(b), a.subtract(b)};
			Vec3[] out = {x.scale(-1), z, x, z.scale(-1)};
			for (int i = 0; i < 4; i++) {
				Vec3 l = round[i];
				Vec3 r = round[(i + 1) % 4];
				double u0 = (u + i * 2 % 8) / 64.0;
				double u1 = u0 + 2 / 64.0;
				quad(high.add(l), low.add(l), low.add(r), high.add(r), u0, v / 32.0, u0, (v + tall) / 32.0, u1, (v + tall) / 32.0, u1, v / 32.0, out[i]);
			}
			double u0 = (u + 2) / 64.0;
			double v0 = v / 32.0;
			quad(high.add(round[0]), high.add(round[1]), high.add(round[2]), high.add(round[3]), u0, v0, u0, v0 + 2 / 32.0, u0 + 2 / 64.0, v0 + 2 / 32.0, u0 + 2 / 64.0, v0, y);
			quad(low.add(round[0]), low.add(round[1]), low.add(round[2]), low.add(round[3]), u0, v0, u0, v0 + 2 / 32.0, u0 + 2 / 64.0, v0 + 2 / 32.0, u0 + 2 / 64.0, v0, y.scale(-1));
		}

		/** As the game folds a box out of its picture; the front is where z grows. */
		void box(Vec3 from, Axes t, double x0, double y0, double z0, double x1, double y1, double z1, int u, int v, int w, int h, int d) {
			Vec3[] c = new Vec3[8];
			for (int i = 0; i < 8; i++) {
				c[i] = from.add(t.of((i & 1) == 0 ? x0 : x1, (i & 2) == 0 ? y0 : y1, (i & 4) == 0 ? z0 : z1));
			}
			side(c[2], c[0], c[4], c[6], u, v + d, d, h, t.x.scale(-1));
			side(c[6], c[4], c[5], c[7], u + d, v + d, w, h, t.z);
			side(c[7], c[5], c[1], c[3], u + d + w, v + d, d, h, t.x);
			side(c[3], c[1], c[0], c[2], u + d + w + d, v + d, w, h, t.z.scale(-1));
			side(c[2], c[6], c[7], c[3], u + d, v, w, d, t.y);
			side(c[0], c[4], c[5], c[1], u + d + w, v, w, d, t.y.scale(-1));
		}

		private void side(Vec3 a, Vec3 b, Vec3 c, Vec3 d, int u, int v, int w, int h, Vec3 out) {
			double u0 = u / 64.0;
			double v0 = v / 32.0;
			double u1 = (u + w) / 64.0;
			double v1 = (v + h) / 32.0;
			quad(a, b, c, d, u0, v0, u0, v1, u1, v1, u1, v0, out);
		}

		private void quad(Vec3 a, Vec3 b, Vec3 c, Vec3 d, double au, double av, double bu, double bv, double cu, double cv, double du, double dv, Vec3 out) {
			dot(a, au, av, out);
			dot(b, bu, bv, out);
			dot(c, cu, cv, out);
			dot(d, du, dv, out);
		}

		private void dot(Vec3 p, double u, double v, Vec3 out) {
			Box.dot(at, buffer, (float) p.x, (float) p.y, (float) p.z, (float) u, (float) v, 0xffffffff, light, (float) out.x, (float) out.y, (float) out.z);
		}
	}

	/** What it sits on: black stone, red cushions, long bones like rays behind it, and skulls wherever there is room. Its seat is at 0, the floor at -8. */
	public static Prop throne(Vec3 seat, double pixel, float yaw) {
		return (poses, nodes, eye, seconds) -> {
			poses.translate(seat.x - eye.x, seat.y - eye.y, seat.z - eye.z);
			poses.mulPose(Axis.YP.rotationDegrees(-yaw));
			poses.scale((float) pixel, (float) pixel, (float) pixel);
			int lit = LightCoordsUtil.pack(13, 13);
			String[] stuff = {"polished_blackstone_bricks", "red_wool", "gilded_blackstone"};
			double[][][] boxes = {
					{{-6, -8, -5, 6, -1, 6}, {-9.6, -8, -6, -6, 4.2, 7.4}, {6, -8, -6, 9.6, 4.2, 7.4}, {-9, -8, -9, 9, 20, -5}, {-7, 20, -9, 7, 24, -5}, {-4.5, 24, -9, 4.5, 27, -5}},
					{{-5.8, -1, -5, 5.8, 0, 6.2}, {-5.6, 0, -5, 5.6, 19, -4.4}},
					{{-9.9, 4.2, -6.2, -5.8, 5.0, 7.8}, {5.8, 4.2, -6.2, 9.9, 5.0, 7.8}, {-9.4, 19.6, -5.2, 9.4, 20.6, -4.6}, {-6.2, -2.2, 5.8, 6.2, -1.2, 6.5}}};
			for (int i = 0; i < stuff.length; i++) {
				double[][] these = boxes[i];
				nodes.submitCustomGeometry(poses, RenderTypes.entityCutout(Box.pattern(stuff[i])), (at, buffer) -> {
					for (double[] b : these) {
						large(at, buffer, b, lit);
					}
				});
			}
			nodes.submitCustomGeometry(poses, RenderTypes.entityCutout(LOOKS), (at, buffer) -> {
				Painter painter = new Painter(at, buffer, lit);
				for (int i = 0; i < 9; i++) { // the rays
					double turned = Math.toRadians(-68 + 17 * i);
					double far = i % 2 == 0 ? 19 : 14;
					Vec3 out = v(Math.sin(turned), Math.cos(turned), 0);
					Vec3 root = v(0, 17, -8).add(out.scale(7));
					Vec3 middle = root.add(out.scale(far * 0.6)).add(0, 0, 0.8);
					painter.bone(root, middle, 1.25, 0, 18, 12);
					painter.bone(middle, root.add(out.scale(far)).add(0, 0, 3.2), 0.8, 0, 18, 12);
				}
				double[][] skulls = {{0, 25.5, -4.5, 7, 0, 8}, {-7.8, 2.0, 8.4, 4.4, -6, 5}, {7.8, 2.0, 8.4, 4.4, 6, 5}, {-8.6, -8, 11, 5.5, -25, -4}, {-3.2, -8, 9.6, 4.6, 12, 6}, {4.6, -8, 9.8, 4.8, -14, 3},
						{9.8, -8, 10.6, 5.6, 28, 0}, {-13.2, -8, 6, 6, -40, 5}, {13.4, -8, 5.4, 6, 38, 4}, {-12.2, -2.4, 4.6, 4.8, -22, 9}, {12.4, -2.4, 4, 4.8, 24, 8}, {-14, -8, -1, 6, -65, 0}, {14.2, -8, -1.4, 6, 62, 0}};
				for (double[] s : skulls) {
					double k = s[3] / 8;
					painter.box(v(s[0], s[1], s[2]), Axes.PLAIN.then((float) s[4], (float) s[5], (float) (s[4] * 0.2)), -4 * k, 0, -4 * k, 4 * k, 8 * k, 4 * k, 0, 0, 8, 8, 8);
				}
			});
		};
	}

	/** A box larger than one block: the pattern again every sixteen pixels. */
	private static void large(PoseStack.Pose at, VertexConsumer buffer, double[] b, int light) {
		for (double x = b[0]; x < b[3]; x += 16) {
			for (double y = b[1]; y < b[4]; y += 16) {
				for (double z = b[2]; z < b[5]; z += 16) {
					float x0 = (float) x, y0 = (float) y, z0 = (float) z;
					float x1 = (float) Math.min(x + 16, b[3]), y1 = (float) Math.min(y + 16, b[4]), z1 = (float) Math.min(z + 16, b[5]);
					float[][] faces = {{0, 0, 1, x0, y1, z1, x0, y0, z1, x1, y0, z1, x1, y1, z1, x1 - x0, y1 - y0}, {0, 0, -1, x1, y1, z0, x1, y0, z0, x0, y0, z0, x0, y1, z0, x1 - x0, y1 - y0},
							{1, 0, 0, x1, y1, z1, x1, y0, z1, x1, y0, z0, x1, y1, z0, z1 - z0, y1 - y0}, {-1, 0, 0, x0, y1, z0, x0, y0, z0, x0, y0, z1, x0, y1, z1, z1 - z0, y1 - y0},
							{0, 1, 0, x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0, x1 - x0, z1 - z0}, {0, -1, 0, x0, y0, z1, x0, y0, z0, x1, y0, z0, x1, y0, z1, x1 - x0, z1 - z0}};
					for (float[] f : faces) {
						float u = f[15] / 16;
						float w = f[16] / 16;
						Box.dot(at, buffer, f[3], f[4], f[5], 0, 0, 0xffffffff, light, f[0], f[1], f[2]);
						Box.dot(at, buffer, f[6], f[7], f[8], 0, w, 0xffffffff, light, f[0], f[1], f[2]);
						Box.dot(at, buffer, f[9], f[10], f[11], u, w, 0xffffffff, light, f[0], f[1], f[2]);
						Box.dot(at, buffer, f[12], f[13], f[14], u, 0, 0xffffffff, light, f[0], f[1], f[2]);
					}
				}
			}
		}
	}
}
