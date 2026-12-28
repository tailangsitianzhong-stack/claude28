package com.fastest.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** What such speed does to the air: rings when he goes through it, and streaks when nothing else is to be seen any more. */
final class Blast {
	private static final int AROUND = 40;
	private static final int STREAKS = 150;

	private final float now;
	private final Vec3 steve;
	private final Vec3 origin;

	Blast(float now, Vec3 steve, Vec3 origin) {
		this.now = now;
		this.steve = steve.subtract(origin);
		this.origin = origin;
	}

	private static boolean rings(float now) {
		return now > Field.BANG && now < Field.BANG + 34;
	}

	/** 0 until he runs so fast that the world becomes lines. */
	private static float streaks(float now) {
		return now >= Field.LAP ? 0 : Shot.smooth(Beat.at(37.2f), Beat.at(38.6f), now);
	}

	boolean any() {
		return rings(now) || streaks(now) > 0;
	}

	void draw(PoseStack.Pose pose, VertexConsumer buffer, Vec3 eye) {
		if (rings(now)) {
			for (int i = 0; i < 5; i++) {
				float age = now - Field.BANG - i * 0.9f;
				if (age > 0) {
					float left = 1 - Mth.clamp(age / (20 + 2 * i), 0, 1);
					double wide = 1.0 + (7.5 - i * 0.9) * (1 - Math.pow(0.86, age));
					ring(pose, buffer, new Vec3(203 + i * 4.2, Field.GROUND + 1, 0).subtract(origin), wide, 0.16 + 0.05 * age, left * left * 0.8f);
				}
			}
			float age = now - Field.BANG;
			float left = 1 - Mth.clamp(age / 26, 0, 1);
			flat(pose, buffer, new Vec3(209, Field.GROUND + 0.06, 0).subtract(origin), 2 + 24 * (1 - Math.pow(0.9, age)), 1.6, left * 0.6f);
		}
		float streaks = streaks(now);
		for (int i = 0; i < STREAKS * streaks; i++) {
			double around = i * 2.39996;
			double far = 1.6 + 5.5 * part(i * 0.61803f);
			double along = 34 - part(i * 0.37f + now * (0.11f + 0.05f * part(i * 0.77f))) * 60;
			double lengthy = 5 + 9 * part(i * 0.91f);
			double y = steve.y + 1 + far * Math.sin(around);
			double z = steve.z + far * Math.cos(around);
			Vec3 from = new Vec3(steve.x + along, y, z);
			Vec3 to = new Vec3(steve.x + along - lengthy, y, z);
			Vec3 across = to.subtract(from).cross(from.subtract(eye)).normalize().scale(0.02 + 0.03 * part(i * 0.29f));
			int color = i % 4 == 0 ? 0x9df0f4 : 0xffffff;
			int strong = (int) (210 * streaks) << 24 | color;
			Wind.dot(pose, buffer, from.subtract(across), color);
			Wind.dot(pose, buffer, from.add(across), color);
			Wind.dot(pose, buffer, to.add(across), strong);
			Wind.dot(pose, buffer, to.subtract(across), strong);
		}
	}

	private static float part(float of) {
		return of - Mth.floor(of);
	}

	/** Square to the track. */
	private static void ring(PoseStack.Pose pose, VertexConsumer buffer, Vec3 middle, double wide, double thick, float strong) {
		for (int i = 0; i < AROUND; i++) {
			double a = i * Math.PI * 2 / AROUND;
			double b = (i + 1) * Math.PI * 2 / AROUND;
			piece(pose, buffer, middle, new Vec3(0, Math.sin(a), Math.cos(a)), new Vec3(0, Math.sin(b), Math.cos(b)), wide, thick, strong);
		}
	}

	/** Along the ground. */
	private static void flat(PoseStack.Pose pose, VertexConsumer buffer, Vec3 middle, double wide, double thick, float strong) {
		for (int i = 0; i < AROUND; i++) {
			double a = i * Math.PI * 2 / AROUND;
			double b = (i + 1) * Math.PI * 2 / AROUND;
			piece(pose, buffer, middle, new Vec3(Math.sin(a), 0, Math.cos(a)), new Vec3(Math.sin(b), 0, Math.cos(b)), wide, thick, strong);
		}
	}

	private static void piece(PoseStack.Pose pose, VertexConsumer buffer, Vec3 middle, Vec3 a, Vec3 b, double wide, double thick, float strong) {
		int full = (int) (255 * Mth.clamp(strong, 0, 1)) << 24 | 0xf2ffff;
		int none = 0xffffff;
		Wind.dot(pose, buffer, middle.add(a.scale(wide)), full);
		Wind.dot(pose, buffer, middle.add(b.scale(wide)), full);
		Wind.dot(pose, buffer, middle.add(b.scale(Math.max(0, wide - thick * 2.4))), none);
		Wind.dot(pose, buffer, middle.add(a.scale(Math.max(0, wide - thick * 2.4))), none);
	}
}
