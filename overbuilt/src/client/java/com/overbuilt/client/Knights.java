package com.overbuilt.client;

import static com.overbuilt.client.Robots.*;

import com.overbuilt.client.Rig.Part;
import com.overbuilt.client.Rig.Skin;
import net.minecraft.core.Direction.Axis;

/** The two of the one with the white skin: white armour over brass, with blue light in it. */
final class Knights {
	private Knights() {}

	/** White, with a rim of brass on the outer one of its sides. */
	private static Skin plate(int rim) {
		return (x, y, z, dx, dy, dz) -> of((rim == 0 ? Math.min(dy, dz) : rim == 1 ? Math.min(dx, dz) : Math.min(dx, dy)) == 0 ? GOLD : WHITE);
	}

	/** Ten blocks high, of blocks that are half as big: a friendly one with a big head. */
	static Rig second() {
		Rig rig = new Rig().fine(0.5, 1);
		Part body = rig.part("body", null, 0.5, 10, 0.5);
		body.mass(-3, 9, -2, 3, 11, 2, 1, all(STEEL));
		body.mass(-3, 11, -3, 3, 11, 3, 1, all(GOLD));
		body.mass(-1, 8, 2, 1, 10, 3, 0, all(WHITE));
		body.box(0, 11, 3, 0, 11, 3, BLUE);
		body.box(-2, 12, -2, 2, 12, 2, STEEL);
		body.loft(13, new double[] {-3, -2, 3, 2}, 16, new double[] {-5, -3, 5, 3}, 1, all(WHITE));
		body.mass(-5, 17, -3, 5, 17, 3, 1, all(WHITE));
		body.mass(-4, 13, -1, 4, 13, 1, 0, all(BRASS));
		body.box(-2, 17, -2, 2, 17, 2, GOLD);
		// the light in its chest
		body.tube(Axis.Z, 0, 15, 0, 2, 3, 4, (x, y, z, dx, dy, dz) -> of(dx == 0 ? GOLD : z == 4 ? null : BLUE));
		body.pieces(STEEL, 4, 16.4, 3.6, 1.6, 0.35, 0.4);
		body.pieces(STEEL, 4, 15.7, 3.4, 1.6, 0.35, 0.4);
		body.wheel(BIG + "z]", 0, 15, 4.6, 2.1, Axis.Z, 0.8);
		body.piece("light_blue_concrete", 0, 15, 4.8, 1.7, 1.7, 0.7, 0, 0, 45);
		body.piece("pearlescent_froglight[axis=z]", 0, 15, 4.95, 1.2, 1.2, 0.6, 0, 0, 45);
		// what it has on its back
		body.mass(-3, 12, -5, 3, 17, -4, 1, all(BRASS));
		for (int side = -1; side <= 1; side += 2) {
			body.tube(Axis.Y, side * 3, 0, -6, 1, 10, 17, (x, y, z, dx, dy, dz) -> of(y == 10 || y == 16 ? GOLD : y == 11 ? STEEL : WHITE));
		}
		body.pieces(BLUE, 3, 9.3, -6, 1.3, 0.8, 1.3);
		body.pieces("create:steam_whistle[facing=north,powered=false,size=medium,wall=false]", 3, 18.4, -6, 1.8, 1.8, 1.8);
		body.wheel(BIG + "z]", 0, 14.5, -6.3, 2.2, Axis.Z, 1);
		body.wheel(COG + "z]", 0, 11.6, -6, 1.8, Axis.Z, -2);
		Part wing = rig.part("wingl", body, 5, 16, -5.5).tilt(0, 24, 22);
		wing.box(5, 15, -6, 9, 17, -6, WHITE);
		wing.box(9, 16, -6, 11, 17, -6, WHITE);
		wing.box(5, 18, -6, 12, 18, -6, GOLD);
		wing.box(5, 13, -6, 6, 14, -6, WHITE);
		rig.mirror(wing);

		Part head = rig.part("head", body, 0.5, 18, 0.5);
		head.piece(STEEL, 0, 17.9, 0, 4, 1.2, 4);
		head.mass(-3, 19, -3, 3, 23, 3, 1, all(WHITE));
		head.box(-2, 20, 3, 2, 22, 3, BLACK);
		head.mass(-1, 18, 1, 1, 19, 3, 0, all(WHITE));
		head.box(0, 23, -3, 0, 23, 3, GOLD);
		head.box(0, 24, -3, 0, 24, 1, GOLD);
		eyes(head, 1.15, 21, 3.45, 1.05, 1.55, 0.2, 0);
		head.pieces(GOLD, 3.7, 21, 0, 0.7, 3.4, 3.4);
		head.wheels(BIG + "x]", 4.2, 21, 0, 1.7, Axis.X, 1.3);
		head.pieces(STEEL, 3.9, 24, -1.6, 0.35, 4.6, 0.35, -24, 0, 0);
		head.pieces(BLUE, 3.9, 26.1, -2.5, 0.8, 0.8, 0.8, -24, 0, 0);

		Part arm = rig.part("arml", body, 8.5, 16, 0.5);
		arm.box(6, 15, -1, 6, 16, 1, STEEL);
		arm.mass(6, 14, -3, 10, 17, 3, 0, all(WHITE));
		arm.box(6, 14, -3, 10, 14, 3, GOLD);
		arm.box(7, 13, -2, 10, 13, 2, WHITE);
		arm.wheel(BIG + "x]", 11.1, 15.9, 0, 2, Axis.X, 1);
		arm.piece(GOLD, 11.2, 15.9, 0, 0.7, 1.2, 1.2, 45, 0, 0);
		arm.box(7, 11, -1, 9, 12, 1, STEEL);
		Part hand = rig.part("handl", arm, 8.5, 10, 0.5);
		hand.mass(7, 9, -1, 9, 11, 1, 1, all(STEEL));
		hand.wheel(COG + "x]", 9.9, 10, 0, 1.7, Axis.X, 2);
		hand.loft(5, new double[] {7, -2, 9, 2}, 8, new double[] {6, -2, 10, 2}, 0, all(WHITE));
		hand.box(6, 8, -2, 10, 8, 2, GOLD);
		hand.piece(BLUE, 9.55, 6, 0, 0.5, 1.6, 1.4);
		hand(hand, 8, 4, 0, 1);
		rig.mirror(arm);

		Part upper = rig.part("thighl", null, 3.5, 10, 0.5);
		upper.box(2, 6, -1, 4, 9, 1, STEEL);
		upper.box(2, 7, 2, 4, 9, 2, WHITE);
		upper.box(5, 7, -1, 5, 10, 1, WHITE);
		upper.box(5, 7, -1, 5, 7, 1, GOLD);
		upper.box(2, 7, -2, 4, 9, -2, BRASS);
		Part lower = rig.part("shinl", null, 3.5, 6, 0.5);
		lower.box(2, 2, -1, 4, 6, 1, STEEL);
		lower.mass(1, 2, -1, 5, 4, 2, 0, all(WHITE));
		lower.box(2, 5, 2, 4, 5, 2, WHITE);
		lower.box(3, 2, 3, 3, 5, 3, GOLD);
		lower.mass(2, 6, 3, 4, 7, 3, 0, all(GOLD));
		lower.piece(BLUE, 3, 6.6, 3.9, 1.1, 1.1, 0.6, 0, 0, 45);
		lower.box(2, 2, -3, 4, 4, -2, BRASS);
		lower.wheel(COG + "x]", 5.2, 6, 0, 1.8, Axis.X, 2);
		Part foot = rig.part("footl", null, 3.5, 2, 0.5);
		foot.box(1, 0, -3, 5, 0, 5, STEEL);
		foot.box(1, 1, -3, 5, 1, 4, WHITE);
		foot.box(2, 1, 5, 4, 1, 5, WHITE);
		foot.box(1, 1, 3, 5, 1, 3, GOLD);
		foot.box(2, 2, -2, 4, 2, 2, STEEL);
		rig.leg(upper, lower, foot, 0, 1);
		rig.leg(rig.mirror(upper), rig.mirror(lower), rig.mirror(foot), 0, 1);
		rig.piston("body", 4.2, 11, -2.4, "thighl", 4.2, 7.4, -1.8, 0.8, GOLD, SHINY);
		rig.hose("body", 2.5, 13.5, -2, "handl", 7.5, 8.6, -1.5, 0.45, 1.6, BLACK);
		return rig.soften();
	}

	/** Two that shine, one on each side; the more they lean the more they mean it. */
	private static void eyes(Part head, double x, double y, double z, double wide, double high, double deep, double leans) {
		head.pieces("light_blue_concrete", x, y, z, wide * 1.18, high * 1.12, deep, 0, 0, leans);
		head.pieces("pearlescent_froglight[axis=y]", x, y, z + 0.06, wide * 0.8, high * 0.8, deep, 0, 0, leans);
	}

	/** Below a wrist: a palm, four fingers that are bent a little, and a thumb; so big. */
	private static void hand(Part part, double x, double y, double z, double size) {
		part.piece(STEEL, x, y - 0.6 * size, z, 2.4 * size, 2 * size, 3.6 * size);
		part.piece(GOLD, x + 0.9 * size, y - 1 * size, z, 1 * size, 0.7 * size, 3.7 * size);
		for (int i = 0; i < 4; i++) {
			double at = z + (i - 1.5) * 0.92 * size;
			part.piece(STEEL, x + 0.95 * size, y - 2.1 * size, at, 0.8 * size, 1.5 * size, 0.78 * size, 0, 0, 4);
			part.piece(GOLD, x + 1.0 * size, y - 2.8 * size, at, 0.7 * size, 0.4 * size, 0.7 * size);
			part.piece(STEEL, x + 0.55 * size, y - 3.45 * size, at, 0.75 * size, 1.4 * size, 0.74 * size, 0, 0, -34);
		}
		part.piece(STEEL, x - 0.9 * size, y - 1.5 * size, z + 1.9 * size, 0.85 * size, 1.9 * size, 0.85 * size, -16, 0, 14);
	}

	/** Forty blocks high: a knight, and behind it a wheel like the sun. */
	static Rig fourth() {
		Rig rig = new Rig();
		Part body = rig.part("body", null, 0.5, 20, 0.5);
		body.mass(-5, 17, -3, 5, 20, 3, 1, all(STEEL));
		body.mass(-3, 15, -2, 3, 17, 2, 1, all(STEEL));
		body.mass(-6, 20, -4, 6, 21, 4, 1, (x, y, z, dx, dy, dz) -> of(y == 21 ? GOLD : BRASS));
		body.tube(Axis.Z, 0, 20, 0, 2, 5, 5, (x, y, z, dx, dy, dz) -> of(dx > 1 ? BLUE : GOLD));
		Part tabard = rig.part("tabard", body, 0.5, 20, 4.5).tilt(-11, 0, 0);
		tabard.mass(-2, 11, 4, 2, 19, 4, 0, (x, y, z, dx, dy, dz) -> y == 11 && dx < 2 || y == 12 && dx < 1 ? null : of(dx == 0 || y == 11 || y == 12 && dx == 1 ? GOLD : WHITE));
		tabard.piece(BLUE, 0, 15.5, 4.45, 0.7, 5, 0.3);
		Part tail = rig.part("tail", body, 0.5, 20, -4).tilt(13, 0, 0);
		tail.mass(-4, 13, -5, 4, 20, -5, 0, plate(2));
		Part skirt = rig.part("skirtl", body, 7, 21, 0.5).tilt(0, 0, 13);
		skirt.mass(6, 13, -4, 6, 20, 4, 0, plate(0));
		skirt.mass(7, 16, -3, 7, 21, 3, 0, plate(0));
		rig.mirror(skirt);

		Part chest = rig.part("chest", body, 0.5, 22, 0.5);
		chest.tube(Axis.Y, 0, 0, 0, 3, 22, 25, (x, y, z, dx, dy, dz) -> of(y % 2 == 0 ? dx == 0 ? null : STEEL : dx == 0 ? GOLD : STEEL));
		chest.loft(25, new double[] {-5, -3, 5, 3}, 30, new double[] {-8, -4, 8, 4}, 1, all(WHITE));
		chest.mass(-8, 31, -4, 8, 33, 4, 1, all(WHITE));
		chest.mass(-4, 24, -3, 4, 25, 3, 1, all(BRASS));
		chest.mass(-5, 34, -3, 5, 34, 3, 1, all(GOLD));
		chest.tube(Axis.Y, 0, 0, 0, 2, 35, 35, all(STEEL));
		// the light in its chest
		chest.tube(Axis.Z, 0, 29, 0, 3, 4, 5, (x, y, z, dx, dy, dz) -> of(dx == 0 ? BRASS : BLUE));
		Part ring = rig.part("ring", chest, 0.5, 29.5, 6.5);
		ring.axis = Axis.Z;
		ring.speed = 0.8f;
		ring.tube(Axis.Z, 0, 29, 0, 3, 6, 6, (x, y, z, dx, dy, dz) -> dx == 0 ? of(GOLD) : null);
		for (int[] tooth : new int[][] {{4, 0}, {0, 4}, {3, 3}, {3, -3}}) {
			ring.set(tooth[0], 29 + tooth[1], 6, GOLD);
			ring.set(-tooth[0], 29 - tooth[1], 6, GOLD);
		}
		Part pec = rig.part("pecl", chest, 6.5, 30, 5.5).tilt(9, 7, 0);
		pec.mass(4, 27, 5, 8, 33, 5, 0, (x, y, z, dx, dy, dz) -> x == 4 && y < 31 ? null : of(y == 27 || y == 33 ? GOLD : WHITE));
		for (int i = 0; i < 3; i++) {
			pec.piece(STEEL, 6.6, 28.6 + i, 5.4, 3, 0.45, 0.5);
		}
		rig.mirror(pec);
		Part collar = rig.part("collar", chest, 0.5, 34, -3.5).tilt(-20, 0, 0);
		collar.mass(-6, 34, -4, 6, 38, -4, 0, (x, y, z, dx, dy, dz) -> y == 38 && dx < 2 ? null : of(y == 38 || dx == 0 || y == 37 && dx < 2 ? GOLD : WHITE));
		// what makes it fly, if it does
		Part pack = rig.part("packl", chest, 4.5, 30, -6).tilt(0, 0, 7);
		pack.mass(2, 25, -8, 6, 34, -5, 1, all(WHITE));
		pack.box(3, 27, -9, 5, 32, -9, BRASS);
		pack.mass(2, 24, -8, 6, 24, -5, 0, all(GOLD));
		pack.loft(20, new double[] {2, -9, 6, -5}, 23, new double[] {3, -8, 5, -6}, 0, (x, y, z, dx, dy, dz) -> dx > 0 && dz > 0 && y < 22 ? y == 21 ? of(BLUE) : null : of(y == 20 ? GOLD : STEEL));
		rig.mirror(pack);
		sun(rig, chest);

		Part head = rig.part("head", chest, 0.5, 35, 0.5);
		head.mass(-3, 36, -3, 3, 41, 3, 1, all(WHITE));
		head.box(-2, 38, 3, 2, 39, 3, BLACK);
		head.box(-3, 40, 3, 3, 40, 4, WHITE);
		head.box(0, 40, 4, 0, 40, 5, GOLD);
		head.mass(-2, 36, 3, 2, 37, 4, 0, all(WHITE));
		head.box(-1, 35, 2, 1, 35, 4, WHITE);
		head.box(0, 36, 5, 0, 37, 5, GOLD);
		eyes(head, 1.35, 38.55, 3.5, 1.9, 0.62, 0.25, 13);
		// a crest, higher at its back
		int[] crest = {42, 42, 43, 43, 44, 44, 45, 45, 44, 42};
		for (int i = 0; i < crest.length; i++) {
			head.box(0, i < 8 ? 41 : 39, 4 - i, 0, crest[i], 4 - i, i % 2 == 0 ? GOLD : BRASS);
		}
		head.box(4, 36, -1, 4, 39, 2, WHITE);
		head.box(-4, 36, -1, -4, 39, 2, WHITE);
		head.wheels(BIG + "x]", 5, 38, 0, 1.6, Axis.X, 1.3);
		Part fin = rig.part("finl", head, 5, 39, -1).tilt(-32, 0, -10);
		fin.box(4, 39, -2, 4, 43, -1, GOLD);
		fin.box(4, 44, -2, 4, 45, -2, WHITE);
		rig.mirror(fin);

		Part arm = rig.part("arml", chest, 11, 31, 0.5);
		arm.box(8, 30, -1, 9, 32, 1, STEEL);
		arm.mass(9, 30, -4, 15, 34, 4, 0, all(WHITE));
		arm.box(9, 29, -4, 15, 29, 4, GOLD);
		arm.box(10, 28, -3, 15, 28, 3, WHITE);
		arm.box(10, 27, -3, 14, 27, 3, GOLD);
		arm.piece(BLUE, 12, 31.6, 4.4, 4.4, 0.6, 0.35);
		arm.piece(BLUE, 12, 31.6, -4.4, 4.4, 0.6, 0.35);
		rig.gear("shoulderl", arm, Axis.X, 16, 31, 0, 2.6, 8, 1, GOLD, BRASS, BLUE, 1);
		arm.mass(10, 23, -2, 13, 26, 2, 1, all(STEEL));
		Part hand = rig.part("handl", arm, 12, 23, 0.5);
		hand.ball(11, 22, 0, 2, all(STEEL));
		hand.ball(12, 22, 0, 2, all(STEEL));
		hand.piece(GOLD, 14.6, 22, 0, 0.8, 2.2, 2.2, 45, 0, 0);
		hand.loft(13, new double[] {10, -2, 13, 2}, 19, new double[] {9, -3, 14, 3}, 0, all(WHITE));
		hand.box(9, 19, -3, 14, 19, 3, GOLD);
		hand.box(10, 20, -2, 13, 20, 2, BRASS);
		hand.box(10, 13, -2, 13, 13, 2, GOLD);
		Part shield = rig.part("shieldl", hand, 15, 21, 0.5).tilt(0, 0, 5);
		shield.mass(15, 12, -3, 15, 23, 3, 0, (x, y, z, dx, dy, dz) -> dy + dz < 2 ? null : of(dy + dz == 2 || dz == 0 ? GOLD : WHITE));
		shield.piece(BLUE, 15.45, 17.5, 0, 0.3, 7, 0.8);
		hand(hand, 11.5, 12, 0, 1.55);
		rig.mirror(arm);

		Part upper = rig.part("thighl", null, 5, 19, 0.5);
		upper.mass(3, 12, -2, 6, 18, 2, 1, all(STEEL));
		upper.mass(2, 13, 2, 7, 18, 3, 0, all(WHITE));
		upper.box(2, 13, 2, 7, 13, 3, GOLD);
		upper.mass(7, 14, -2, 8, 18, 2, 0, all(WHITE));
		upper.mass(2, 13, -3, 7, 18, -2, 0, all(BRASS));
		Part lower = rig.part("shinl", null, 5, 11, 0.5);
		lower.ball(4, 11, 0, 2.4, all(STEEL));
		lower.ball(5, 11, 0, 2.4, all(STEEL));
		lower.loft(3, new double[] {3, -2, 6, 2}, 9, new double[] {2, -3, 7, 4}, 0, all(WHITE));
		lower.loft(4, new double[] {4, 3, 5, 3}, 9, new double[] {4, 5, 5, 5}, 0, all(GOLD));
		lower.mass(3, 5, -5, 6, 9, -4, 0, all(BRASS));
		lower.piece(BLUE, 4.5, 7, -5.3, 2.6, 0.5, 0.5);
		lower.piece(BLUE, 4.5, 8, -5.3, 2.6, 0.5, 0.5);
		Part cap = rig.part("capl", lower, 5, 11, 4).tilt(9, 0, 0);
		cap.mass(2, 10, 4, 7, 14, 4, 0, (x, y, z, dx, dy, dz) -> dx + dy < 1 ? null : of(dx == 0 || dy == 0 ? GOLD : WHITE));
		cap.piece(BLUE, 4.5, 12, 4.6, 1.4, 1.4, 0.5, 0, 0, 45);
		rig.gear("kneel", lower, Axis.X, 8, 11, 0, 2, 6, 1, GOLD, BRASS, STEEL, 1.5);
		Part foot = rig.part("footl", null, 5, 3, 0.5);
		foot.mass(1, 0, -5, 8, 0, 7, 1, all(STEEL));
		foot.mass(1, 1, -5, 8, 1, 6, 0, all(WHITE));
		foot.mass(2, 1, 7, 7, 1, 7, 0, all(WHITE));
		foot.mass(1, 2, -4, 8, 2, 3, 0, all(WHITE));
		foot.box(1, 1, 5, 8, 1, 5, GOLD);
		foot.box(1, 2, 2, 8, 2, 2, GOLD);
		foot.mass(3, 3, -2, 6, 3, 2, 0, all(STEEL));
		foot.box(1, 3, -2, 1, 4, 1, WHITE);
		foot.box(8, 3, -2, 8, 4, 1, WHITE);
		rig.leg(upper, lower, foot, 0, 1);
		rig.leg(rig.mirror(upper), rig.mirror(lower), rig.mirror(foot), 0, 1);
		rig.piston("body", 4.6, 21, 2.6, "chest", 6, 26.5, 2, 1.1, GOLD, SHINY);
		rig.piston("body", 4.6, 21, -2, "chest", 6, 27, -2, 1.1, GOLD, SHINY);
		rig.piston("thighl", 5, 15, -3, "shinl", 5, 9, -4, 1.3, GOLD, SHINY);
		rig.piston("arml", 12, 27, -2.6, "handl", 12, 19.5, -3, 1.1, GOLD, SHINY);
		rig.hose("chest", 6.5, 27, -4, "arml", 11, 26, -2, 0.6, 1.4, BLACK);
		return rig.soften();
	}

	/** Two rings, rays between them, and lamps that go round with it. */
	private static void sun(Rig rig, Part of) {
		Part sun = rig.part("back", of, 0.5, 33.5, -9.5);
		sun.axis = Axis.Z;
		sun.speed = 0.35f;
		for (int x = -13; x <= 13; x++) {
			for (int y = -13; y <= 13; y++) {
				double far = Math.hypot(x, y);
				double turn = Math.atan2(y, x) * 16 / Math.PI / 2;
				double off = Math.abs(turn - Math.round(turn)) * Math.PI * 2 / 16 * far;
				boolean ray = Math.floorMod(Math.round(turn), 2) == 0;
				String what = far > 8.6 && far < 10.4 ? GOLD : far >= 10.4 && far < (ray ? 13.2 : 12) && off < 1 ? ray && far > 12 ? BLUE : GOLD : far > 4.4 && far < 5.6 ? GOLD : far <= 1.5 ? BRASS : far < 8.7 && ray && off < 0.55 ? BRASS : null;
				if (what != null) {
					sun.set(x, 33 + y, -10, what);
				}
			}
		}
	}
}
