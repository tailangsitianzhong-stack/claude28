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

	static final Boxes CEILING = flat(96, 31.6, 0x7c7f98);
	static final Boxes CARPET = flat(72, 0, 0x907c94);
	/** All of a painted wall, twelve blocks. */
	static final Boxes WALL = wall();
	/** From the top of a head up to the blade. */
	static final Boxes CORD = new Boxes().box(-0.25, -14.9, -0.25, 0.25, -8, 0.25, 0xd8d4cc);
	/** Points to the south, two blocks and a bit. */
	static final Boxes BLADE = new Boxes().leafy().box(-1.6, -0.3, 5, 1.6, 0.6, 12, 0xa8a4a0).box(-5, 0.5, 10, 5, 1.4, 34.5, 0xd9d1c4).box(-5.1, 0.45, 9.9, -4.4, 1.45, 34.6, 0xb9b1a5).box(-4, 0.5, 34.5, 4, 1.4, 35.8, 0xd9d1c4);
	static final Boxes FAN = fan();
	static final Boxes SHELF = new Boxes().box(-88, 17.2, -8, 88, 19.2, 8, 0xcfccc6).box(-88, 0, -7, 88, 17.2, 5, 0x5a5552);
	static final Boxes FRAME = new Boxes().box(-12, 0, -1, 12, 21, 1, 0x15151a).box(-9.5, 2.5, 0.6, 9.5, 18.5, 1.3, 0x4a4f56).box(-5, 2.5, 1, 1, 12, 1.5, 0x7a7f84);
	static final Boxes VASE = new Boxes().box(-15, 0, -3, 15, 20, 0, 0x26335f).box(-4, 0, 1, 4, 5, 8, 0xb9c0d8).box(-6, 5, 0, 6, 14, 9, 0xb9c0d8).box(-3.5, 14, 2, 3.5, 17, 7, 0xa5adc8);
	static final Boxes BOOKS = new Boxes().box(-17, 0, -5, 17, 3, 5, 0x6a3a2c).box(-15, 3, -5, 16, 6, 5, 0xa98f68).box(-17, 6, -5, 13, 9, 5, 0x7c4030).box(-12, 9, -4, 14, 11.5, 5, 0xb09a78);
	static final Boxes GLOW = new Boxes().shining(true).box(-7, 1, -3, 7, 7, 3, 0xfffbee).box(-4, 7, -2, 4, 9, 2, 0xfffbee).box(-9, 2.5, -2, 9, 5.5, 2, 0xfff3d8);
	static final Boxes SCREEN = new Boxes().box(-11, 0, -1, 11, 24, 1, 0x141018).box(-8.5, 2.5, 0.6, 8.5, 21.5, 1.3, 0x3a2c3c).box(4, 0, 2, 17, 11, 7, 0x3c0c34).shining(true).box(7, 5, 7, 13, 6.2, 7.4, 0xff2fb0).shining(false);
	static final Boxes PINK = new Boxes().shining(true).box(-9, 0, -4, 9, 11, 6, 0xd97a78).box(-3, 0, 6, 4, 11, 6.4, 0xffb0a4).shining(false).box(9, 0, -4, 20, 11, 5, 0x5a2622);
	static final Boxes VENT = new Boxes().box(-4, -4, -0.8, 4, 4, 0.8, 0x23302e);
	/** Light high on a wall. */
	static final Boxes STRIP = new Boxes().turned(new Matrix4f().rotateZ(-0.05f)).shining(true).box(-80, 0, -1, 80, 9, 1, 0x1414ff).box(-80, -1.5, -0.5, 80, 0, 0.6, 0x2416b0);
	static final Boxes CLOTHES = clothes();
	static final Boxes BAG = new Boxes().box(-3.5, 0, -2.5, 3.5, 5.5, 2.5, 0x3c2c31).box(-2.5, 5.5, -2, 2.5, 7, 2, 0x44343a).box(-1.5, 1, 2.5, 1.5, 4, 3, 0x5a484e);
	static final Boxes CABLE = new Boxes().box(-2.6, 0, -0.5, 0.4, 0.8, 0.5, 0xe8dcd8).box(0, 0, -0.5, 1, 0.8, 2, 0xe8dcd8).box(0.6, 0, 1.2, 4, 0.8, 2.2, 0xe8dcd8);
	static final Boxes TOY = new Boxes().box(-1.2, 0, -1.2, 1.2, 6, 1.2, 0xcfc4dc).box(-3.2, 6, -3.2, 3.2, 8, 3.2, 0x8478b8).box(-1.8, 8, -1.8, 1.8, 9.2, 1.8, 0xb8aede);
	static final Boxes POSTER = new Boxes().box(-6, 5, -0.5, 5, 18, 0.5, 0x3a1719).box(-9, 0, -0.6, 9, 6, 0.6, 0x331416);

	/** Two small lights in a skull. */
	static final Boxes EYES = new Boxes().shining(true).box(-2.4, 3.3, -4.15, -1.6, 4, -4.02, 0xffe08a).box(1.6, 3.3, -4.15, 2.4, 4, -4.02, 0xffe08a);
	/** The wall behind the dancer, seen from the south, and what is on it. */
	static final Boxes STUDIO = studio();
	static final Boxes TABLE = table();
	/** They go around the corners of its face. */
	static final Boxes BIRD_EYES = new Boxes().box(-2.03, -5, -2.03, -1, -4, -1, 0x101010).box(1, -5, -2.03, 2.03, -4, -1, 0x101010);
	static final Boxes PLATE = plate();
	/** All of it, with a first bite, with more, and with not much left on top. */
	static final Boxes[] DINNER = {dinner(0), dinner(1), dinner(2), dinner(3)};
	static final Boxes MORSEL = new Boxes().box(-1, -0.7, -2.2, 1, 0.5, 0.4, 0xd9a896).box(-0.6, -0.2, -3, 0.9, 0.9, -1.4, 0xe4b8a6);
	static final Boxes WALKER = walker();
	static final Boxes WHEEL = wheel();
	static final Boxes VAN = new Boxes().box(-18, 7, -52, 18, 44, 44, 0xe9ebec).box(-17, 7, 44, 17, 24, 54, 0xe0e2e3).box(-16, 25, 43.6, 16, 38, 44.6, 0x2a3036).box(-18.3, 22, -40, 18.3, 34, 30, 0x4c545c).box(-18.2, 14, -52, 18.2, 17, 44, 0xa9b2ba)
			.box(-17.5, 0, 26, 17.5, 9, 36, 0x141516).box(-17.5, 0, -38, 17.5, 9, -28, 0x141516);

	private Props() {}

	private static Boxes studio() {
		Boxes boxes = new Boxes().leafy();
		for (int x = -96; x < 96; x += 48) {
			boxes.box(x, 0, -1, x + 48, 50, 0, 0x9d9d92).box(x, 50, -1, x + 48, 52, 60, 0xaab2a6).box(x, 48.6, 0, x + 48, 50, 0.6, 0x7f8780);
		}
		boxes.box(-14.6, 6.4, 0, 4, 37.6, 0.7, 0xc3c2b9).box(-15.4, 6.4, 0, -14.6, 38.4, 1, 0x8b8b83).box(-15.4, 37.6, 0, 4.8, 38.4, 1, 0x8b8b83).box(4, 6.4, 0, 4.8, 38.4, 1, 0x8b8b83); // the door
		for (int i = 0; i < 6; i++) {
			boxes.box(-13.4 + 2.9 * i, 7, 0.7, -13 + 2.9 * i, 37, 0.8, 0xb1b0a8);
		}
		for (int i = 0; i < 24; i++) { // a black ring
			boxes.turned(new Matrix4f().translate(8.6f, 44, 0.4f).rotateZ(i * Mth.PI / 12)).box(-0.65, 1.7, 0, 0.65, 4.2, 0.9, 0x1b2024);
		}
		boxes.turned(new Matrix4f()).box(6.9, 42.3, 0, 10.3, 45.7, 0.7, 0xbcc4bf);
		boxes.box(-1.9, 38.3, 0, 3.8, 42.7, 0.7, 0x23292b).box(-1.2, 39, 0.5, 3.1, 42, 0.9, 0xb9beb6); // a frame
		boxes.box(-10.4, 43.2, 0, -8.2, 45.4, 0.9, 0x30363a); // a knob
		boxes.box(13.6, 24, 0, 20, 32.5, 1.2, 0x15181a).box(14.6, 34, 0, 19, 38, 1.6, 0xd6d3c4).box(14.2, 2, 6, 19, 12, 9, 0x33393b); // on the right side
		boxes.box(-60, 0, 0, 60, 5.4, 12, 0x8f9797).box(-60, 5.4, 0, 60, 6.4, 13, 0xa5adad).box(-20, 0, 12, -14.5, 9, 18, 0xd9dcda); // a bed
		return boxes;
	}

	/** Planks across, lighter toward the camera. */
	private static Boxes table() {
		Boxes boxes = new Boxes().leafy();
		for (int row = -9; row < 3; row++) {
			int color = row > -2 ? 0xb4c0c9 : row > -4 ? 0xa2adb5 : row > -6 ? 0x8b9496 : 0x767e7f;
			for (int x = -192; x < 192; x += 48) {
				boxes.box(x, -0.6, row * 15, x + 48, -0.1, row * 15 + 14.6, color).box(x, -0.7, row * 15 + 14.6, x + 48, -0.3, row * 15 + 15, color - 0x282828);
			}
		}
		return boxes;
	}

	private static Boxes plate() {
		Boxes boxes = new Boxes().leafy();
		for (int x = -22; x <= 22; x++) {
			for (int z = -17; z <= 17; z++) {
				double around = Math.atan2(z, x);
				double edge = 17.5 + 2.2 * Math.sin(around * 5 + 0.6) + 2.4 * Math.cos(around) * Math.cos(around);
				double in = edge - Math.hypot(x, z * 1.18);
				if (in >= 0) {
					boxes.box(x, 0, z, x + 1, in < 1 ? 3 : in < 2.2 ? 2.2 : in < 3.2 ? 1.6 : 1, z + 1, in < 1 ? 0xe9e2da : x > 9 && in > 3.2 ? 0xe8e2d4 : (int) in % 3 == 0 ? 0xaa9c93 : 0xbbaea5);
				}
			}
		}
		return boxes;
	}

	private static Boxes dinner(int eaten) {
		Boxes boxes = new Boxes();
		Random random = new Random(6);
		for (int x = -10; x < 10; x++) {
			for (int z = -10; z < 10; z++) {
				double away = Math.hypot(x + 0.5, z + 0.5);
				double lump = random.nextDouble();
				double corn = random.nextDouble();
				double high = 8.4 + 0.8 * lump;
				boolean open = eaten == 1 && Math.hypot(x + 4, z - 5) < 3.4 || eaten == 2 && Math.hypot(x + 2, (z - 2) * 0.9) < 6.2 || eaten == 3 && !(x > 1 && z < -3 && x < 9);
				if (away > 10) {
					continue;
				}
				if (open) {
					high -= (eaten == 3 ? 0.4 : 1.4) + 2.6 * random.nextDouble();
				}
				int shade = random.nextInt(18);
				boxes.box(x, 0, z, x + 1, high, z + 1, 0xd2a193 + shade * 0x010101);
				if (corn < (open ? 0.1 : 0.62) && away < 9.4) {
					boxes.box(x + 0.1, high, z + 0.1, x + 0.9, high + 0.7, z + 0.9, corn < 0.3 ? 0xf2c52c : 0xffdc4a);
				}
			}
		}
		return boxes;
	}

	/** A chair on four wheels: it goes toward z, and who sits in it has the hips over its middle. */
	private static Boxes walker() {
		int black = 0x17171c;
		int steel = 0x5a5c66;
		Boxes boxes = new Boxes();
		for (int side = -1; side <= 1; side += 2) {
			double x = side * 7.4;
			boxes.turned(new Matrix4f().translate((float) x, 3, 12.6f).rotateX(-0.2f)).box(-0.5, 0, -0.5, 0.5, 12, 0.5, black); // in front, up to the arms
			boxes.turned(new Matrix4f().translate((float) x, 3, -6.4f).rotateX(0.12f)).box(-0.5, 0, -0.5, 0.5, 12, 0.5, black);
			boxes.turned(new Matrix4f()).box(x - 0.5, 14.4, -5.4, x + 0.5, 15.3, 10.6, steel).box(x - 0.75, 14.2, 2.6, x + 0.75, 15.5, 9.6, 0x101014); // where the hands are
			boxes.box(x - 0.4, 5.2, -6, x + 0.4, 6, 12, black).box(x - 0.4, 7.9, -5.4, x + 0.4, 8.7, 11.4, black);
		}
		boxes.box(-7, 5.4, -4.6, 7, 6.6, 6.6, 0x24355c).box(-7.4, 10, -5.6, 7.4, 13.6, -4.8, black).box(-7, 3.6, -6.4, 7, 4.4, -5.6, steel);
		return boxes;
	}

	/** One of its wheels, around its middle. */
	private static Boxes wheel() {
		Boxes boxes = new Boxes();
		for (int k = 0; k < 8; k++) {
			boxes.turned(new Matrix4f().rotateX(k * Mth.PI / 4)).box(-0.7, 1.9, -1.1, 0.7, 2.7, 1.1, 0x101014).box(-0.3, 0, -0.2, 0.3, 2, 0.2, 0x63656e);
		}
		return boxes.turned(new Matrix4f()).box(-0.8, -0.6, -0.6, 0.8, 0.6, 0.6, 0x9a9ca6);
	}


	/** Paint or a carpet, on what is there already, a block wide each piece. */
	private static Boxes flat(int half, double y, int color) {
		Boxes boxes = new Boxes().leafy();
		for (int x = -half; x < half; x += 48) {
			for (int z = -half; z < half; z += 48) {
				boxes.box(x, y, z, x + 48, y + 0.3, z + 48, color);
			}
		}
		return boxes;
	}

	private static Boxes wall() {
		Boxes boxes = new Boxes().leafy();
		for (int i = 0; i < 8; i++) {
			int x = -96 + i % 4 * 48;
			boxes.box(x, i / 4 * 40, 0, x + 48, i / 4 * 40 + 40, 0.4, 0x6c8ea2);
		}
		return boxes;
	}

	private static Boxes clothes() {
		Boxes boxes = new Boxes();
		Random random = new Random(2);
		for (int i = 0; i < 26; i++) {
			float x = -13 + 26 * random.nextFloat();
			float w = 2.5f + 3 * random.nextFloat();
			float high = 1.5f + 3.5f * random.nextFloat() * (1 - Math.abs(x) / 16);
			boxes.turned(new Matrix4f().translate(x, 0, -5 + 11 * random.nextFloat()).rotateY(random.nextFloat() * 3)).box(-w, 0, -w * 0.7, w, high, w * 0.7, i % 3 == 0 ? 0x33222c : 0x271a22);
		}
		return boxes;
	}

	/** The part that stays: it hangs from the ceiling, blades are at 0. */
	private static Boxes fan() {
		Boxes boxes = new Boxes().leafy().box(-2, 5, -2, 2, 11.2, 2, 0xd8d4d0).box(-3.5, 9.5, -3.5, 3.5, 11.2, 3.5, 0xd8d4d0);
		for (int i = 0; i < 2; i++) {
			boxes.turned(new Matrix4f().rotateY(i * Mth.PI / 4)).box(-6, -1.5, -6, 6, 5, 6, 0xd9d5d2).box(-3.5, -4, -3.5, 3.5, -1.5, 3.5, 0xc4c0bd);
		}
		for (int i = 0; i < 4; i++) {
			Matrix4f arm = new Matrix4f().rotateY((20 + 90 * i) * Mth.DEG_TO_RAD).translate(0, -1.5f, 2).rotateX(-1.05f).scale(0.95f);
			boxes.turned(arm).box(-0.7, -5, -0.7, 0.7, 0, 0.7, 0xb8b4b2).box(-1.8, -6, -1.8, 1.8, -4, 1.8, 0xe8e4e4).shining(true);
			boxes.bell(-6, 2, -8, 2.9, 0xc4bdc4).bell(-8, 2.9, -11, 3.7, 0xcfc8cf).bell(-11, 3.7, -13.4, 5.2, 0xd8d1d8).bell(-13.4, 5.2, -14.6, 6.6, 0xe4dde3);
			boxes.bell(-14.6, 6.6, -14.2, 4.6, 0xf3ecf1).bell(-14.2, 4.6, -11, 0, 0xfaf4f8).box(-1.2, -13.6, -1.2, 1.2, -11, 1.2, 0xffe2dc).shining(false);
		}
		return boxes;
	}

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
