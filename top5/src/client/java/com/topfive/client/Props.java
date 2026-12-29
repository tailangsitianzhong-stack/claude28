package com.topfive.client;

import java.util.Random;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;

/** What the skeletons have on, hold and meet. */
final class Props {
	/** On a head, as the model has it: up is less. */
	static final Boxes HAT = new Boxes().box(-7, -8.6, -7, 7, -7.6, 7, 0x17161f).box(-7.4, -9, -6, -6.4, -8, 6, 0x17161f).box(6.4, -9, -6, 7.4, -8, 6, 0x17161f)
			.box(-4.4, -10.4, -4.4, 4.4, -8.6, 4.4, 0x5a50cc).box(-4.3, -12.6, -4.3, 4.3, -10.4, 4.3, 0x1b1a24).box(-3.4, -13.2, -3.6, -0.7, -12.6, 3.6, 0x1b1a24).box(0.7, -13.2, -3.6, 3.4, -12.6, 3.6, 0x1b1a24);
	/** Of the officers: rounder, with a peak. */
	static final Boxes CAP = new Boxes().box(-4.4, -11.4, -4.4, 4.4, -8.4, 4.4, 0x86692e).box(-3.6, -12, -3.6, 3.6, -11.4, 3.6, 0x7a5f29).box(-4, -9.2, -7, 4, -8.5, -4.4, 0x6b5324).box(-0.8, -10.8, -4.7, 0.8, -9.4, -4.4, 0xd9b645);
	/** In a hand that points along y: the barrel goes on where the arm ends. */
	static final Boxes GUN = new Boxes().box(-0.8, -1.4, -2.9, 0.8, 7.6, -0.9, 0x3a3d45).box(-0.6, 7.6, -2.5, 0.6, 8.2, -1.3, 0x121316).box(-0.75, -1.2, -0.9, 0.75, 1.2, 3.4, 0x2b282a).box(-0.35, 1.2, -0.9, 0.35, 3, 0.4, 0x17181a)
			.box(-0.3, 6.6, -3.3, 0.3, 7.2, -2.9, 0x121316);
	static final Boxes FLASH = flash();
	static final Boxes AGAVE = agave(34, 25, 0xb4d3a0, 0xf2faea, 0x7ba26c, 3);
	/** The one on the other side, greener. */
	static final Boxes PALM_BUSH = agave(30, 21, 0x9bb04a, 0xc9cf74, 0x5f7c33, 8);
	/** A block of a flower bed. */
	static final Boxes FLOWERS = flowers();
	/** A trunk that leans, without its leaves. */
	static final Boxes LEANING = new Boxes().turned(new Matrix4f().rotateX(0.16f)).box(-2, -4, -2, 2, 60, 2, 0xb98a63).box(-1.7, 60, -1.7, 1.7, 130, 1.7, 0xc4946b);
	static final Boxes POLICE_CAR = car(0x1f8a3c, true);
	static final Boxes WHITE_CAR = car(0xe4e6e6, false);

	private Props() {}

	private static Boxes flash() {
		Boxes boxes = new Boxes().shining(true);
		for (int i = 0; i < 4; i++) {
			boxes.turned(new Matrix4f().translate(0, 13, -2).rotateY(i * Mth.PI / 4));
			boxes.box(-5 + i % 2, -4, -0.4, 5 - i % 2, 4, 0.4, 0xffec62).box(-9 + 3 * (i % 2), -1.2, -0.3, 9 - 3 * (i % 2), 1.2, 0.3, 0xffe14a).box(-2, -5, -0.5, 2, 9, 0.5, 0xfffbd8);
		}
		return boxes;
	}

	private static Boxes flowers() {
		Boxes boxes = new Boxes().leafy();
		Random random = new Random(4);
		for (int i = 0; i < 46; i++) {
			double x = -8 + 16 * random.nextDouble();
			double z = -5 + 10 * random.nextDouble();
			double high = 3 + 6 * random.nextDouble();
			boxes.turned(new Matrix4f()).box(x - 0.4, 0, z - 0.4, x + 0.4, high, z + 0.4, 0x4d7a35).box(x - 1.6, high * 0.4, z - 0.5, x + 1.6, high * 0.4 + 0.6, z + 0.5, 0x5d8f3f);
			boxes.turned(new Matrix4f().translate((float) x, (float) high, (float) z).rotateY(random.nextFloat() * 3)).box(-1.4, -0.6, -1.4, 1.4, 1.2, 1.4, i % 4 == 0 ? 0xff5a4a : 0xe02a22).box(-0.6, 1.2, -0.6, 0.6, 1.6, 0.6, 0xb81712);
		}
		return boxes;
	}

	/** A star of long pointed leaves. */
	private static Boxes agave(int many, float length, int color, int edge, int deep, int seed) {
		Boxes boxes = new Boxes().leafy();
		Random random = new Random(seed);
		for (int i = 0; i < many; i++) {
			float up = i / (float) many; // the inner ones stand
			float around = i * 2.39996f;
			float lean = Mth.lerp(up, 82, 8) * Mth.DEG_TO_RAD;
			float long_ = length * (0.75f + 0.35f * random.nextFloat()) * (0.8f + 0.3f * up);
			int mine = random.nextInt(3) == 0 ? edge : color;
			Matrix4f at = new Matrix4f().translate(0, 1, 0).rotateY(around).rotateX(lean);
			boxes.turned(at).box(-1.5, 0, -0.35, 1.5, long_ * 0.55, 0.35, deep).box(-1.1, 0.5, -0.5, 1.1, long_ * 0.6, 0.5, mine);
			at = new Matrix4f(at).translate(0, long_ * 0.55f, 0).rotateX(0.16f + 0.1f * random.nextFloat());
			boxes.turned(at).box(-0.95, 0, -0.35, 0.95, long_ * 0.3, 0.35, mine).box(-0.5, long_ * 0.3, -0.25, 0.5, long_ * 0.48, 0.25, edge);
		}
		return boxes;
	}

	/** Four meters and a half, drives toward z, the wheels stand on 0. */
	private static Boxes car(int paint, boolean police) {
		int dark = 0x15181a;
		int glass = 0x1b2126;
		int trim = police ? 0xdfe3dd : 0xb9bcbc;
		Boxes car = new Boxes();
		car.box(-15, 4, -36, 15, 11, 36, paint).box(-14.5, 11, 13, 14.5, 12.6, 35, paint).box(-14.5, 11, -35, 14.5, 13, -20, paint);
		car.box(-14, 2.6, -34, 14, 4, 34, dark).box(-15.3, 4, 35.5, 15.3, 7, 37, dark).box(-15.3, 4, -37, 15.3, 7, -35.5, dark);
		// the cabin gets shorter toward the roof
		int[][] steps = {{-22, 15}, {-20, 12}, {-18, 9}, {-16, 6}};
		for (int i = 0; i < steps.length; i++) {
			double w = 14 - 0.6 * i;
			double y = 11 + 2.6 * i;
			car.box(-w, y, steps[i][0], w, y + 2.6, steps[i][1], glass);
			for (int side = -1; side <= 1; side += 2) { // the posts
				for (double z : new double[] {steps[i][0], -5, steps[i][1] - 1.6}) {
					car.box(side * w - 0.2, y, z, side * w + 0.2, y + 2.6, z + 1.6, trim);
				}
			}
		}
		car.box(-12.4, 21.4, -16.5, 12.4, 22.8, 5.5, police ? trim : paint);
		for (int side = -1; side <= 1; side += 2) {
			for (int z : new int[] {-22, 23}) {
				car.box(side * 15 - 0.4, 4, z - 6.5, side * 15 + 0.4, 11, z + 6.5, dark); // the arches
				for (int i = 0; i < 2; i++) {
					car.turned(new Matrix4f().translate(side * 13.6f, 5, z).rotateX(i * Mth.PI / 4)).box(-2, -4.9, -4.9, 2, 4.9, 4.9, 0x111213);
				}
				car.turned(new Matrix4f()).box(side * 14 - 1.9, 3, z - 2, side * 14 + 1.9, 7, z + 2, 0x9aa0a3);
			}
			car.box(side * 11 - 2.5, 8, 35.6, side * 11 + 2.5, 10.4, 36.5, 0xf4efcf).box(side * 11.5 - 2.5, 8.4, -36.4, side * 11.5 + 2.5, 10.4, -35.6, 0xb0221f);
			car.box(side * 15.6 - 1, 12, 10, side * 15.6 + 1, 14, 12.4, dark); // mirrors
			car.box(side * 15.1 - 0.15, 9.6, -7.5, side * 15.1 + 0.15, 10.3, -5, dark); // handles
		}
		car.box(-7, 5.5, 36.8, 7, 8.5, 37.2, dark);
		if (police) {
			car.box(-15.3, 4.6, -4, 15.3, 10.9, 14.5, 0xeceeea);
			for (int side = -1; side <= 1; side += 2) {
				words(car, "POLICE", side);
			}
			car.box(-9, 22.8, -7, 9, 24, -3.5, 0x2a2d30).shining(true).box(-8.6, 23, -7.2, -1, 25, -3.3, 0xd42a2a).box(1, 23, -7.2, 8.6, 25, -3.3, 0x2f55e0).shining(false);
		}
		return car;
	}

	/** Small letters of three by five on the doors, to be read from outside. */
	private static void words(Boxes car, String words, int side) {
		int[] letters = {0b111_101_111_100_100, 0b111_101_101_101_111, 0b100_100_100_100_111, 0b111_010_010_010_111, 0b111_100_100_100_111, 0b111_100_110_100_111};
		double each = 0.68;
		double from = 5.25 + side * each * (words.length() * 4 - 1) / 2;
		for (int i = 0; i < letters.length; i++) {
			for (int k = 0; k < 15; k++) {
				if ((letters[i] >> 14 - k & 1) != 0) {
					double z = from - side * (i * 4 + k % 3) * each;
					double y = 9.6 - k / 3 * each;
					car.box(side * 15.35 - 0.1, y - each, Math.min(z, z - side * each), side * 15.35 + 0.1, y, Math.max(z, z - side * each), 0x1c4d2b);
				}
			}
		}
		car.box(side * 15.35 - 0.1, 5.2, 0, side * 15.35 + 0.1, 5.6, 10.5, 0x1c4d2b);
	}
}
