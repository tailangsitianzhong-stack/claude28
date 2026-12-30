package com.housecat.client;

import static com.housecat.client.Limbs.v;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.EnumSet;
import java.util.Set;
import java.util.function.Function;
import net.minecraft.client.model.animal.feline.AdultCatModel;
import net.minecraft.client.model.animal.feline.AdultFelineModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.CatRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** A cat as the game has it. And then it stands up, and is longer than it should be. */
final class Cat implements Role {
	private static final Identifier SKIN = Identifier.withDefaultNamespace("textures/entity/cat/cat_red.png");
	/** One pixel of a cat, in blocks. */
	private static final double PIXEL = 0.05;
	private static AdultCatModel model;
	private static ModelPart head;
	private static ModelPart[] body;
	private static ModelPart[] arm;
	private static ModelPart[] leg;
	private static ModelPart[] tail;
	private static ModelPart paw;
	private static ModelPart foot;
	private static ModelPart claw;

	/** While it is still like any other: where, where to it looks, sits or goes. */
	record Small(Vec3 at, float yaw, boolean sits, float look, float nod, float legs, float brisk) {}

	/** A hand: where its wrist is and where to the palm goes, a direction along which one pair of fingers lies, how far they spread that way and the other, how long they are behind the knuckle. */
	record Hand(Vec3 wrist, Vec3 palm, Vec3 side, double wide, double deep, double curl) {}

	/** How it stands when it does so. All in pixels of a cat, from the ground between its feet; angles in degrees. */
	static final class Stance {
		/** How big it is, once is as ever. */
		double size = 1;
		/** The hips and the neck, up and ahead, and how far the neck is aside; how much the back leans ahead at the one and at the other. */
		double hipUp;
		double hipAhead;
		double neckUp;
		double neckAhead;
		double neckAside;
		double hipLeans;
		double neckLeans;
		/** From the hips to where the legs begin. */
		double legUp;
		double legAhead;
		/** Each foot, the left first: aside, up, ahead. */
		double[][] feet = {{1.1, 1, 2}, {-1.1, 1, 2}};
		double ankle = 1;
		double leg = 1.5;
		double thigh = 1;
		/** Each hand, if nothing else is said about it. */
		double[][] hands = {{1.2, 0, 7.4}, {-1.2, 0, 7.4}};
		double arm = 4;
		/** How long the fingers are, 0 to 1. */
		double fingers;
		/** How thin it is in the middle, 0 to 1. */
		double thin;
		double nod;
		double look;
		double tilt;
		double tail = 8;
		double tailUp;

		private static double mix(double a, double b, double u) {
			return a + (b - a) * u;
		}

		static Stance mix(Stance a, Stance b, double u) {
			Stance c = new Stance();
			c.size = mix(a.size, b.size, u);
			c.hipUp = mix(a.hipUp, b.hipUp, u);
			c.hipAhead = mix(a.hipAhead, b.hipAhead, u);
			c.neckUp = mix(a.neckUp, b.neckUp, u);
			c.neckAhead = mix(a.neckAhead, b.neckAhead, u);
			c.neckAside = mix(a.neckAside, b.neckAside, u);
			c.hipLeans = mix(a.hipLeans, b.hipLeans, u);
			c.neckLeans = mix(a.neckLeans, b.neckLeans, u);
			c.legUp = mix(a.legUp, b.legUp, u);
			c.legAhead = mix(a.legAhead, b.legAhead, u);
			c.ankle = mix(a.ankle, b.ankle, u);
			c.leg = mix(a.leg, b.leg, u);
			c.thigh = mix(a.thigh, b.thigh, u);
			c.arm = mix(a.arm, b.arm, u);
			c.fingers = mix(a.fingers, b.fingers, u);
			c.thin = mix(a.thin, b.thin, u);
			c.nod = mix(a.nod, b.nod, u);
			c.look = mix(a.look, b.look, u);
			c.tilt = mix(a.tilt, b.tilt, u);
			c.tail = mix(a.tail, b.tail, u);
			c.tailUp = mix(a.tailUp, b.tailUp, u);
			for (int i = 0; i < 2; i++) {
				for (int k = 0; k < 3; k++) {
					c.feet[i][k] = mix(a.feet[i][k], b.feet[i][k], u);
					c.hands[i][k] = mix(a.hands[i][k], b.hands[i][k], u);
				}
			}
			return c;
		}
	}

	/** Where it is then and where to it looks; how it stands; and what its hands do instead, or null, and how much of that. */
	record Tall(Vec3 at, float yaw, Stance stance, Hand[] grips, double[] grip) {}

	private final Function<Float, Small> small;
	private final Function<Float, Tall> tall;
	private final double when;

	Cat(Function<Float, Small> small, double when, Function<Float, Tall> tall) {
		this.small = small;
		this.when = when;
		this.tall = tall;
	}

	@Override
	public Vec3 at(float t) {
		return t < when ? small.apply(t).at : tall.apply(t).at;
	}

	@Override
	public float shadow() {
		return 0.4f;
	}

	private static ModelPart[] slices(int u, int v, int wide, int high, int deep, int many) {
		ModelPart[] slices = new ModelPart[many];
		for (int i = 0; i < many; i++) {
			slices[i] = slice(u, v + i * high, wide, high, deep, i == 0, i == many - 1);
		}
		return slices;
	}

	private static ModelPart slice(int u, int v, int wide, int high, int deep) {
		return slice(u, v, wide, high, deep, true, true);
	}

	/** The cut ends are only there where nothing goes on. */
	private static ModelPart slice(int u, int v, int wide, int high, int deep, boolean begins, boolean ends) {
		Set<Direction> sides = EnumSet.allOf(Direction.class);
		if (!begins) {
			sides.remove(Direction.DOWN);
		}
		if (!ends) {
			sides.remove(Direction.UP);
		}
		MeshDefinition mesh = new MeshDefinition();
		mesh.getRoot().addOrReplaceChild("it", CubeListBuilder.create().texOffs(u, v).addBox(-wide / 2f, 0, -deep / 2f, wide, high, deep, sides), PartPose.ZERO);
		return LayerDefinition.create(mesh, 64, 32).bakeRoot().getChild("it");
	}

	private static void bake() {
		LayerDefinition cat = LayerDefinition.create(AdultFelineModel.createBodyMesh(CubeDeformation.NONE), 64, 32);
		model = new AdultCatModel(cat.apply(AdultCatModel.CAT_TRANSFORMER).bakeRoot());
		head = cat.bakeRoot().getChild("head");
		head.setPos(0, 0, 0);
		body = slices(20, 0, 4, 2, 6, 8);
		arm = slices(40, 0, 2, 1, 2, 8);
		leg = slices(8, 13, 2, 1, 2, 5);
		tail = slices(0, 15, 1, 1, 1, 8);
		paw = slice(40, 8, 2, 2, 2);
		foot = slice(8, 17, 2, 2, 2);
		claw = slice(40, 9, 1, 1, 1);
	}

	@Override
	public void draw(float t, PoseStack poses, SubmitNodeCollector nodes, int light, CameraRenderState camera) {
		if (model == null) {
			bake();
		}
		poses.pushPose();
		if (t < when) {
			Small now = small.apply(t);
			CatRenderState state = new CatRenderState();
			state.isSitting = now.sits;
			state.yRot = now.look;
			state.xRot = now.nod;
			state.walkAnimationPos = now.legs;
			state.walkAnimationSpeed = now.brisk;
			poses.mulPose(Axis.YP.rotationDegrees(180 - now.yaw));
			poses.scale(-1, -1, 1);
			poses.translate(0, -1.501f, 0);
			nodes.submitModel(model, state, poses, SKIN, light, OverlayTexture.NO_OVERLAY, 0, null);
		} else {
			tall(tall.apply(t), poses, new Limbs(poses, nodes, RenderTypes.entityCutout(SKIN), light));
		}
		poses.popPose();
	}

	/** Which of so many slices there are is on there, if the ends have to be those of a cat and there may be more in between. */
	private static int which(int i, int many, int there, int ends) {
		if (i < ends) {
			return i;
		}
		if (i >= many - ends) {
			return there - many + i;
		}
		int free = there - 2 * ends;
		int k = (i - ends) % (2 * free);
		return ends + (k < free ? k : 2 * free - 1 - k);
	}

	/** One moment of a dance: all of it in blocks around where the camera is, x to the right, y up, z towards whoever looks. */
	static void dances(Moves.Moment m, double pixel, PoseStack poses, SubmitNodeCollector nodes, int light) {
		if (model == null) {
			bake();
		}
		poses.pushPose();
		poses.scale((float) (pixel * 16), (float) (pixel * 16), (float) (pixel * 16));
		Limbs limbs = new Limbs(poses, nodes, RenderTypes.entityCutout(SKIN), light);
		Vector3f[] back = Limbs.bow(m.neck(), m.neckDown(), m.hip(), m.hipDown(), 40);
		double long_ = 0;
		for (int i = 1; i < back.length; i++) {
			long_ += back[i].distance(back[i - 1]);
		}
		int many = Math.max(8, (int) Math.round(long_ / 2));
		limbs.tube(back, m.chest(), m.belly(), many, 2, i -> body[which(i, many, 8, 3)], u -> 0.9 + 0.1 * Math.exp(-Math.pow((u - 0.2) / 0.2, 2)) - 0.16 * Math.exp(-Math.pow((u - 0.62) / 0.2, 2)) - 0.18 * Math.exp(-Math.pow(u / 0.09, 2)));
		limbs.part(head, m.head(), new Vector3f(m.headUp()).negate(), m.face(), 1, 1, 1);
		Vector3f throat = new Vector3f(m.neck()).add(new Vector3f(m.neckDown()).mul(0.8f));
		limbs.tube(new Vector3f[] {new Vector3f(m.head()).add(new Vector3f(m.headUp()).mul(-0.6f)), throat}, m.face(), m.chest(), 2, 2, i -> body[1], u -> 0.58);
		for (int i = 0; i < 2; i++) {
			Vector3f[] l = m.legs()[i];
			int bones = Math.max(5, (int) Math.round((l[0].distance(l[1]) + l[1].distance(l[2])) / 1.3));
			limbs.tube(new Vector3f[] {l[0], l[1], l[2]}, l[4], l[4], bones, 1, k -> leg[which(k, bones, 5, 1)], u -> 1 + 0.4 * Math.max(0, 1 - u * 1.8));
			Vector3f toe = new Vector3f(l[2]).add(new Vector3f(l[3]).mul(1.5f));
			limbs.tube(new Vector3f[] {new Vector3f(l[2]).add(new Vector3f(l[3]).mul(-0.7f)), toe}, l[5], l[5], 1, 2, k -> foot, u -> 1.06);
			limbs.part(foot, new Vector3f(toe).add(new Vector3f(l[3]).mul(-0.1f)), l[3], l[5], 1.12, 0.7, 1);

			Vector3f[] a = m.arms()[i];
			int parts = Math.max(8, (int) Math.round((a[0].distance(a[1]) + a[1].distance(a[2])) / 1.2));
			limbs.tube(new Vector3f[] {a[0], a[1], a[2]}, m.chest(), m.chest(), parts, 1, k -> arm[which(k, parts, 8, 2)], u -> 0.98);
			Vector3f palm = a[3];
			Vector3f across = a[4];
			Vector3f flat = new Vector3f(palm).cross(across);
			limbs.part(paw, new Vector3f(a[2]).add(new Vector3f(palm).mul(-0.3f)), palm, flat, 1.2, 1, 0.9);
			for (int k = 0; k < 4; k++) {
				double aside = k - 1.5;
				Vector3f root = new Vector3f(a[2]).add(new Vector3f(palm).mul(1.5f)).add(new Vector3f(across).mul((float) (0.62 * aside)));
				Vector3f tip = new Vector3f(root).add(new Vector3f(palm).mul((float) (2.3 - 0.25 * aside * aside))).add(new Vector3f(across).mul((float) (0.45 * aside)));
				limbs.tube(new Vector3f[] {root, tip}, flat, flat, 2, 1, n -> claw, u -> 0.72 - 0.18 * u);
			}
		}
		limbs.tube(m.tail(), m.belly(), m.belly(), 16, 1, k -> tail[k / 2], u -> 1);
		poses.popPose();
	}

	private static Vector3f lean(double degrees) {
		return v(0, Math.cos(Math.toRadians(degrees)), Math.sin(Math.toRadians(degrees)));
	}

	private static void tall(Tall now, PoseStack poses, Limbs limbs) {
		Stance s = now.stance;
		double pixel = PIXEL * s.size;
		poses.mulPose(Axis.YP.rotationDegrees(-now.yaw));
		poses.scale((float) (pixel * 16), (float) (pixel * 16), (float) (pixel * 16));

		Vector3f hip = v(0, s.hipUp, s.hipAhead);
		Vector3f neck = v(s.neckAside, s.neckUp, s.neckAhead);
		Vector3f down = lean(s.neckLeans).negate();
		Vector3f[] back = Limbs.bow(neck, down, hip, lean(s.hipLeans).negate(), 40);
		double long_ = 0;
		for (int i = 1; i < back.length; i++) {
			long_ += back[i].distance(back[i - 1]);
		}
		int many = Math.max(8, (int) Math.ceil(long_ / 2 - 0.05));
		// the belly is ahead of the back
		Vector3f belly = v(0, down.z, -down.y);
		Vector3f belly1 = v(0, -Math.sin(Math.toRadians(s.hipLeans)), Math.cos(Math.toRadians(s.hipLeans)));
		limbs.tube(back, belly, belly1, many, 2, i -> body[which(i, many, 8, 3)], u -> 1 + s.thin * (0.12 * Math.exp(-Math.pow((u - 0.22) / 0.14, 2)) - 0.3 * Math.exp(-Math.pow((u - 0.64) / 0.2, 2)) - 0.25 * Math.exp(-Math.pow(u / 0.09, 2))));

		// the head
		Vector3f up = lean(s.neckLeans);
		Vector3f face = new Vector3f(neck).add(new Vector3f(up).mul(1.6f)).add(0, 1, 0.6f);
		Quaternionf turn = new Quaternionf().rotateY((float) Math.toRadians(-s.look)).rotateX((float) Math.toRadians(s.nod)).rotateZ((float) Math.toRadians(s.tilt));
		limbs.part(head, face, turn.transform(v(0, -1, 0)), turn.transform(v(0, 0, 1)), 1, 1, 1);

		// the legs
		for (int i = 0; i < 2; i++) {
			int side = i == 0 ? 1 : -1;
			Vector3f from = v(1.1 * side + 0.4 * side * s.thin, s.hipUp + s.legUp, s.hipAhead + s.legAhead);
			Vector3f ankle = v(s.feet[i][0], s.feet[i][1] + s.ankle - 1, s.feet[i][2]);
			Vector3f toe = v(s.feet[i][0], s.feet[i][1], s.feet[i][2] + 1.6);
			Vector3f knee = Limbs.joint(from, ankle, s.leg, v(0.25 * side, 0, 1));
			Vector3f[] way = {from, knee, ankle};
			int bones = Math.max(4, (int) Math.round((from.distance(knee) + knee.distance(ankle)) / 1.3));
			limbs.tube(way, v(0, 0, 1), v(0, 0, 1), bones, 1, k -> leg[which(k, bones, 4, 1)], u -> 1 + (s.thigh - 1) * Math.max(0, 1 - u * 1.8));
			Vector3f[] sole = {ankle, toe};
			limbs.tube(sole, v(0, 1, 0), v(0, 1, 0), 1, 2, k -> foot, u -> 1.05);
			limbs.part(foot, new Vector3f(toe).add(0, 0, -0.1f), v(0, 0, 1), v(0, 1, 0), 1.1, 0.8, 1);
		}

		// the arms, and what they hold
		Quaternionf home = new Quaternionf().rotateY((float) Math.toRadians(now.yaw));
		for (int i = 0; i < 2; i++) {
			int side = i == 0 ? 1 : -1;
			Vector3f from = new Vector3f(neck).add(new Vector3f(down).mul((float) (1.5 + 2.2 * s.thin))).add(new Vector3f(belly).mul((float) (0.8 * s.thin - 1))).add((float) ((1.2 + 0.9 * s.thin) * side), 0, 0);
			Vector3f wrist = v(s.hands[i][0], s.hands[i][1] + 2, s.hands[i][2]);
			Vector3f palm = v(0, -1, 0.15);
			Vector3f across = v(1, 0, 0);
			double wide = 0.7;
			double deep = 0.6;
			double curl = 3;
			Hand grip = now.grips[i];
			double much = grip == null ? 0 : now.grip[i];
			if (much > 0) {
				Vec3 at = grip.wrist.subtract(now.at);
				Vector3f there = home.transform(v(at.x, at.y, at.z)).div((float) pixel);
				wrist.lerp(there, (float) much);
				palm.lerp(home.transform(v(grip.palm.x, grip.palm.y, grip.palm.z)), (float) much);
				across.lerp(home.transform(v(grip.side.x, grip.side.y, grip.side.z)), (float) much);
				wide += (grip.wide / pixel - wide) * much;
				deep += (grip.deep / pixel - deep) * much;
				curl += (grip.curl - curl) * much;
			}
			palm.normalize();
			across.sub(new Vector3f(palm).mul(across.dot(palm))).normalize();
			Vector3f elbow = Limbs.joint(from, wrist, s.arm, v(0.9 * side, 0.1, -1));
			Vector3f[] way = {from, elbow, wrist};
			int bones = Math.max(8, (int) Math.round((from.distance(elbow) + elbow.distance(wrist)) / 1.2));
			limbs.tube(way, v(0, 0, 1), v(0, 0, 1), bones, 1, k -> arm[which(k, bones, 8, 2)], u -> 1 + 0.12 * s.thin * Math.exp(-Math.pow((u - 0.5) / 0.05, 2)));
			limbs.part(paw, new Vector3f(wrist).add(new Vector3f(palm).mul(-0.3f)), palm, across, 1.1, 1, 1.1);
			if (s.fingers > 0.02) {
				Vector3f other = new Vector3f(palm).cross(across);
				Vector3f root = new Vector3f(wrist).add(new Vector3f(palm).mul(1.4f));
				for (int k = 0; k < 4; k++) {
					// along the edges of what it holds
					Vector3f out = new Vector3f(across).mul((float) (k % 2 == 0 ? wide : -wide)).add(new Vector3f(other).mul((float) (k < 2 ? deep : -deep)));
					double reach = out.length() * s.fingers;
					out.normalize();
					Vector3f knuckle = new Vector3f(root).add(new Vector3f(out).mul((float) reach)).add(new Vector3f(palm).mul((float) (0.3 * s.fingers)));
					Vector3f tip = new Vector3f(knuckle).add(new Vector3f(palm).mul((float) (curl * s.fingers))).add(new Vector3f(out).mul((float) (-0.12 * curl * s.fingers)));
					limbs.tube(new Vector3f[] {root, knuckle}, palm, palm, 1, 1, n -> claw, u -> 1.15);
					limbs.tube(new Vector3f[] {knuckle, tip}, out, out, 2, 1, n -> claw, u -> 1.15 - 0.45 * u);
				}
			}
		}

		// the tail
		double bend = Math.toRadians(s.tailUp);
		Vector3f from = new Vector3f(hip).add(new Vector3f(belly1).mul(-2.2f)).add(0, 0.6f, 0);
		Vector3f end = new Vector3f(from).add(v(0, Math.sin(bend), -Math.cos(bend)).mul((float) (s.tail * 1.5)));
		limbs.tube(Limbs.bow(from, v(0, -0.8, -1), end, v(0, 1, 0.2), 16), v(0, 0, 1), v(0, 0, 1), 16, 1, k -> tail[k / 2], u -> 1);
	}
}
