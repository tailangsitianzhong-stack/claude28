package com.chaos.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.Random;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.phys.Vec3;

/** Very many arrows that stand in the air all round, every one of them meant for the same head. */
public final class Arrows implements Prop {
	public static final int ALL = 9999;
	private static final Identifier LOOKS = Identifier.withDefaultNamespace("textures/entity/projectiles/arrow.png");

	private final Vec3 head;
	/** When there are 1, 10, 100, 1,000 and all of them. */
	private final float[] when;
	private final float turn;
	private final float shot;
	private final Vec3[] first = new Vec3[ALL];
	private final Vec3[] at = new Vec3[ALL];
	private final float[] trembles = new float[ALL];

	/** The first ones are seen in the direction of ahead; at turn they all point at the head. */
	public Arrows(Vec3 head, Vec3 ahead, float[] when, float turn, float shot) {
		this.head = head;
		this.when = when;
		this.turn = turn;
		this.shot = shot;
		Random random = new Random(3);
		for (int i = 0; i < ALL; i++) {
			Vec3 way;
			double least = i < 10 ? 0.86 : i < 100 ? 0.55 : i < 400 ? 0 : -1;
			do {
				way = new Vec3(random.nextGaussian(), random.nextGaussian(), random.nextGaussian()).normalize();
			} while (way.y < -0.03 || way.dot(ahead) < least || i < 10 && way.dot(ahead) > 0.97);
			double far = i < 10 ? 4.5 + random.nextDouble() * 1.5 : i < 100 ? 5 + random.nextDouble() * 6 : 6 + 24 * Math.pow(random.nextDouble(), 0.7);
			at[i] = way.scale(far);
			first[i] = new Vec3(random.nextGaussian() * 0.45, -1, random.nextGaussian() * 0.45).normalize(); // they hang there, head down
			trembles[i] = random.nextFloat() * 6.28f;
		}
	}

	/** How many there are then. */
	public int many(float seconds) {
		if (seconds < when[0]) {
			return 0;
		}
		for (int i = 1; i < when.length; i++) {
			if (seconds < when[i]) {
				double part = (seconds - when[i - 1]) / (when[i] - when[i - 1]);
				return (int) Math.min(ALL, Math.pow(10, i - 1 + part));
			}
		}
		return ALL;
	}

	private float born(int i) {
		double tens = Math.log10(i + 1);
		int k = Math.min(when.length - 2, (int) tens);
		return (float) (when[k] + (when[k + 1] - when[k]) * (tens - k));
	}

	@Override
	public void submit(PoseStack poses, SubmitNodeCollector nodes, Vec3 eye, float seconds) {
		int many = many(seconds);
		if (many == 0) {
			return;
		}
		nodes.submitCustomGeometry(poses, RenderTypes.entityCutout(LOOKS), (pose, buffer) -> {
			for (int i = 0; i < many; i++) {
				float age = seconds - born(i);
				float size = 1.45f / 16 * (age < 0.12f ? Math.max(0.05f, age / 0.12f * 1.25f) : age < 0.2f ? 1.25f - (age - 0.12f) / 0.08f * 0.25f : 1);
				double far = at[i].length();
				Vec3 to = at[i].scale(-1 / far);
				double back = 0.35 * Shot.smooth(shot - 0.45, shot - 0.05, seconds);
				double gone = seconds < shot ? -back : 30 * (seconds - shot) + 55 * (seconds - shot) * (seconds - shot) - back;
				double left = far - gone;
				if (left < 0.45) {
					continue;
				}
				Vec3 place = head.add(to.scale(-left)).add(0, 0.05 * Math.sin(seconds * 2.2 + trembles[i]), 0).subtract(eye);
				float turned = Shot.smooth(turn + far * 0.008, turn + far * 0.008 + 0.28, seconds);
				arrow(pose, buffer, place, turned >= 1 ? to : turned <= 0 ? first[i] : first[i].scale(1 - turned).add(to.scale(turned)).normalize(), size);
			}
		});
	}

	private static void arrow(PoseStack.Pose pose, VertexConsumer buffer, Vec3 at, Vec3 to, float size) {
		Vec3 side = to.cross(new Vec3(0, 1, 0));
		side = side.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : side.normalize();
		Vec3 up = side.cross(to);
		Vec3 a = side.add(up).scale(0.7071 * 2 * size);
		Vec3 b = side.subtract(up).scale(0.7071 * 2 * size);
		Vec3 tail = at.add(to.scale(-12 * size));
		Vec3 tip = at.add(to.scale(4 * size));
		for (Vec3 across : new Vec3[] {a, b}) {
			dot(pose, buffer, tail.add(across), 0, 0);
			dot(pose, buffer, tail.subtract(across), 0, 5);
			dot(pose, buffer, tip.subtract(across), 16, 5);
			dot(pose, buffer, tip.add(across), 16, 0);
		}
		Vec3 end = at.add(to.scale(-11 * size));
		dot(pose, buffer, end.add(a), 0, 5);
		dot(pose, buffer, end.add(b), 5, 5);
		dot(pose, buffer, end.subtract(a), 5, 10);
		dot(pose, buffer, end.subtract(b), 0, 10);
	}

	private static void dot(PoseStack.Pose pose, VertexConsumer buffer, Vec3 at, int u, int v) {
		Box.dot(pose, buffer, (float) at.x, (float) at.y, (float) at.z, u / 32f, v / 32f, 0xffffffff, LightCoordsUtil.FULL_BRIGHT, 0, 1, 0);
	}
}
