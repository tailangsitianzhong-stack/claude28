package com.overbuilt.client;

import static com.overbuilt.client.Robots.*;

import com.overbuilt.client.Rig.Part;
import com.overbuilt.client.Rig.Skin;
import net.minecraft.core.Direction.Axis;

/** The three of Steve: copper and dark steel, with fire inside and red eyes. */
final class Beasts {
	private Beasts() {}

	/** Copper with edges that can be made soft. */
	private static Skin copper(int cut) {
		return (x, y, z, dx, dy, dz) -> of(dx + dy <= cut ? CUT : COPPER);
	}

	private static double[] box(double... box) {
		return box;
	}

	/** Four blocks high, and proud of it: put together of what was there. */
	static Rig first() {
		Rig rig = new Rig().fine(0.5, 0.5);
		Part body = rig.part("body", null, 0.5, 2, 0.5);
		body.mass(-2, 2, -1, 2, 5, 1, 0, all(COPPER));
		body.box(-1, 2, 2, 1, 4, 2, COPPER);
		body.box(-2, 5, -1, 2, 5, 1, CUT);
		body.box(-1, 5, 2, 1, 5, 2, CUT);
		body.piece(STEEL, 0, 1.6, 0, 4.4, 0.7, 2.6);
		body.piece(BLACK, 0, 3.4, 2.4, 2.4, 2.4, 0.3);
		body.wheel(BIG + "z]", 0, 3.4, 2.75, 1.25, Axis.Z, 1);
		body.wheel(COG + "z]", 1.75, 4.6, 1.7, 1, Axis.Z, -1.6);
		body.piece(GOLD, 0, 3.4, 3.2, 0.7, 0.7, 0.5, 0, 0, 45);
		body.pieces(SHINY, 1.9, 2.4, 1.6, 0.4, 0.4, 0.4);
		// a stove on its back, and what winds it up
		body.box(-1, 3, -3, 1, 5, -2, STEEL);
		body.piece(FIRE, 0, 3.1, -3.45, 1.7, 0.7, 0.2);
		body.piece(CUT, 1.1, 7, -2.5, 0.95, 3.4, 0.95, -7, 0, -9);
		body.piece(STEEL, 1.4, 8.8, -2.75, 1.35, 0.6, 1.35, -7, 0, -9);
		Part key = rig.part("key", body, 0.5, 4.9, -3.5);
		key.axis = Axis.Z;
		key.speed = 1.2f;
		key.piece(GOLD, 0, 4.4, -4.2, 0.55, 0.55, 1.6);
		key.pieces(GOLD, 1.05, 4.4, -5, 1.5, 0.45, 0.45);
		key.pieces(GOLD, 1.7, 4.4, -5, 0.5, 1.5, 0.45);

		Part head = rig.part("head", body, 0.5, 6, 0.5);
		head.piece(STEEL, 0, 5.8, 0, 2.2, 1, 2);
		head.shift(0, 0.2, 0);
		head.mass(-2, 6, -1, 2, 8, 2, 0, all(CUT));
		head.box(-2, 7, -1, 2, 7, 2, COPPER);
		head.piece(BLACK, 0, 7.25, 2.45, 4.3, 1.9, 0.3);
		head.pieces(GOLD, 1.05, 7.2, 2.65, 1.75, 1.75, 0.3);
		head.pieces(EYE, 1.05, 7.2, 2.8, 1.3, 1.3, 0.3);
		head.pieces(SHINY, 0.8, 7.5, 2.95, 0.32, 0.32, 0.12);
		head.pieces(CUT, 1.1, 8.15, 2.85, 2.2, 0.7, 0.8, 0, 0, 15);
		head.piece(STEEL, 0, 5.95, 2.5, 3.2, 0.7, 0.4);
		for (int i = -1; i <= 1; i++) {
			head.piece(SHINY, i, 5.95, 2.75, 0.55, 0.45, 0.15);
		}
		head.wheels(COG + "x]", 2.75, 7, 0.4, 1.3, Axis.X, 1.6);
		head.piece(STEEL, -1.2, 9.7, -0.2, 0.22, 2.4, 0.22, 0, 0, 12);
		head.piece(EYE, -1.45, 10.9, -0.2, 0.65, 0.65, 0.65, 0, 0, 12);

		// one arm drills, the other one grabs
		for (int side = 1; side >= -1; side -= 2) {
			Part arm = rig.part(side > 0 ? "arml" : "armr", body, 0.5 + side * 3.6, 5, 0.5);
			arm.piece(CUT, side * 3.6, 4.6, 0, 1.9, 1.8, 2.2);
			arm.piece(GOLD, side * 4.6, 4.6, 0, 0.3, 1.1, 1.1, 45, 0, 0);
			arm.piece(STEEL, side * 3.8, 3.1, 0, 0.8, 2, 0.8);
			arm.wheel(COG + "x]", side * 3.8, 2.6, 0, 1.3, Axis.X, 1);
			arm.piece(COPPER, side * 4, 1.4, 0, 2, 1.8, 2);
			arm.piece(GOLD, side * 4, 0.6, 0, 2.2, 0.45, 2.2);
			if (side > 0) {
				arm.wheel("create:mechanical_drill[facing=down]", 4, -0.2, 0, 1.7, Axis.Y, 3);
			} else {
				arm.piece(SHINY, -4.7, -0.2, 0, 0.45, 1.5, 0.7, 0, 0, -12);
				arm.piece(SHINY, -4.55, -1.1, 0, 0.4, 0.9, 0.65, 0, 0, 32);
				arm.piece(SHINY, -3.3, -0.2, 0.6, 0.45, 1.5, 0.6, 0, 0, 12);
				arm.piece(SHINY, -3.45, -1.1, 0.6, 0.4, 0.9, 0.55, 0, 0, -32);
				arm.piece(SHINY, -3.3, -0.2, -0.6, 0.45, 1.5, 0.6, 0, 0, 12);
				arm.piece(SHINY, -3.45, -1.1, -0.6, 0.4, 0.9, 0.55, 0, 0, -32);
			}
		}
		Part leg = rig.part("legl", body, 2, 2, 0.5);
		leg.piece(STEEL, 1.5, 1.2, 0, 1.1, 1.4, 1.1);
		leg.wheel(COG + "x]", 2.2, 1.3, 0, 0.9, Axis.X, 1.4);
		leg.piece(CUT, 1.5, 0.15, 0.4, 2, 0.8, 3.2);
		leg.piece(STEEL, 1.5, -0.35, 0.4, 2.2, 0.3, 3.5);
		leg.piece(GOLD, 1.5, 0.05, 1.9, 1.7, 0.6, 0.5);
		rig.mirror(leg);
		return rig.soften();
	}

	/** Twenty blocks high, on four legs: a bull with a stove in it. */
	static Rig third() {
		Rig rig = new Rig();
		Part body = rig.part("body", null, 0.5, 18, 0.5);
		// one rib after another, and fire between them
		for (int z = -9; z <= 9; z++) {
			boolean gap = Math.floorMod(z, 4) == 1;
			double u = (z + 9) / 18.0;
			double wide = 3.6 + 1.9 * u * u + 0.5 * Math.cos(u * 9) - (z == 9 ? 1.2 : 0) - (z == -9 ? 0.6 : 0);
			double low = 14.6 - 1.8 * u + (z >= 8 ? 1 : 0);
			double high = 20.4 + 1.9 * Math.sin(u * 2.7) - (z == 9 ? 1 : 0);
			int in = gap ? 1 : 0;
			body.loftZ(z, box(-wide + in, low + in, wide - in, high - in), z, box(-wide + in, low + in, wide - in, high - in), gap ? 1 : 2, (x, y, k, dx, dy, dz) -> of(gap ? dx == 0 && y > 14 && y < 19 || dy == 0 && y < 16 ? FIRE : STEEL : y < 15 ? STEEL : dx + dy <= 2 ? CUT : COPPER));
		}
		body.mass(-2, 12, -5, 2, 13, 6, 1, all(STEEL));
		body.box(-1, 12, -3, 1, 12, 4, FIRE);
		// a comb along its back
		int[] combs = {7, 4, 1, -2};
		for (int i = 0; i < combs.length; i++) {
			Part comb = rig.part("comb" + i, body, 0.5, 22, combs[i]).tilt(-28, 0, 0);
			comb.box(0, 21, combs[i] - 1, 0, 24 - i / 2, combs[i], STEEL);
			comb.set(0, 25 - i / 2, combs[i] - 1, STEEL);
		}
		// where the smoke comes out
		Part stack = rig.part("stackl", body, 3, 21, -5.5).tilt(-14, 0, -15);
		stack.tube(Axis.Y, 2, 0, -6, 1.3, 20, 28, (x, y, z, dx, dy, dz) -> x == 2 && z == -6 && y > 26 ? null : of(y == 28 || y == 23 ? STEEL : x == 2 && z == -6 ? FIRE : CUT));
		rig.mirror(stack);
		gears(rig, body, 6, 17, 0, 2.8, 8, GOLD, STEEL, GOLD, 1);

		// over each leg a shield
		Part hump = rig.part("hump1l", body, 6, 21, 6.5).tilt(0, 0, -20);
		hump.mass(4, 20, 3, 10, 21, 9, 1, (x, y, z, dx, dy, dz) -> of(y == 20 ? STEEL : CUT));
		hump.mass(5, 22, 4, 8, 22, 8, 0, all(CUT));
		rig.behind(hump, body, 12);
		rig.mirror(rig.parts.get("hump2l"));
		rig.mirror(hump);

		// its tail: a club with teeth
		Part tail = rig.part("tail1", body, 0.5, 18, -9).tilt(12, 0, 0);
		tail.tube(Axis.Z, 0, 18, 0, 1.3, -13, -9, (x, y, z, dx, dy, dz) -> of(z % 2 == 0 ? CUT : STEEL));
		Part tail2 = rig.part("tail2", tail, 0.5, 18.5, -13).tilt(20, 0, 0);
		tail2.tube(Axis.Z, 0, 18, 0, 1, -17, -13, (x, y, z, dx, dy, dz) -> of(z % 2 == 0 ? CUT : STEEL));
		Part tail3 = rig.part("tail3", tail2, 0.5, 18.5, -17).tilt(24, 0, 0);
		tail3.box(0, 18, -20, 0, 18, -17, STEEL);
		rig.gear("tail4", tail3, Axis.X, 0, 18, -22, 2.2, 8, 1, GOLD, STEEL, STEEL, 2);

		Part head = rig.part("head", body, 0.5, 18, 9);
		head.tube(Axis.Z, 0, 18, 0, 2.3, 9, 11, (x, y, z, dx, dy, dz) -> of(z % 2 == 0 ? STEEL : IRON));
		head.loftZ(11, box(-4, 15, 4, 20), 15, box(-3, 15, 3, 20), 1, (x, y, z, dx, dy, dz) -> of(dx + dy <= 1 ? CUT : COPPER));
		head.loftZ(16, box(-3, 15, 3, 18), 19, box(-2, 15, 2, 17), 1, (x, y, z, dx, dy, dz) -> of(dx + dy <= 1 || dz == 0 ? CUT : COPPER));
		head.paint(-1, 15, 12, 1, 15, 17, FIRE);
		head.box(-3, 18, 16, 3, 18, 16, BLACK);
		head.box(-1, 18, 16, 1, 19, 17, CUT);
		head.pieces(EYE, 2.5, 18.1, 16.35, 1.7, 1, 0.8, 0, 0, 14);
		head.pieces(EYE, 3.3, 18.1, 15.2, 0.7, 1, 1.4);
		head.pieces(FIRE, 1.1, 16, 19.35, 0.9, 0.9, 0.5);
		Part brow = rig.part("browl", head, 1, 19, 16).tilt(-8, 0, 19);
		brow.box(1, 19, 14, 4, 19, 17, STEEL);
		rig.mirror(brow);
		Part horn = rig.part("horn1l", head, 4, 19.5, 13).tilt(0, 14, 16);
		horn.mass(3, 18, 12, 7, 20, 14, 1, all(STEEL));
		horn.box(6, 18, 12, 6, 20, 14, GOLD);
		Part horn2 = rig.part("horn2l", horn, 7.5, 19.5, 13.5).tilt(-24, -14, 0);
		horn2.box(7, 18, 13, 8, 19, 17, BONE);
		Part horn3 = rig.part("horn3l", horn2, 8, 19, 17.5).tilt(-26, -8, 0);
		horn3.box(7, 18, 17, 7, 18, 20, BONE);
		horn3.piece(SHINY, 7, 18, 21.3, 0.6, 0.6, 1.8);
		rig.mirror(horn);
		head.wheels(BIG + "x]", 4.5, 15.6, 12, 1.5, Axis.X, 2);
		for (int i = 0; i < 4; i++) {
			head.pieces(BONE, 2.45, 14.6, 18.8 - i * 1.5, 0.6, i == 0 ? 2 : 1.2, 0.6);
		}
		head.pieces(BONE, 0.8, 14.7, 19.2, 0.6, 1, 0.6);
		Part jaw = rig.part("jaw", head, 0.5, 15, 11);
		jaw.loftZ(10, box(-3, 12, 3, 13), 19, box(-2, 12, 2, 13), 0, (x, y, z, dx, dy, dz) -> of(z > 16 ? CUT : COPPER));
		jaw.box(-1, 13, 11, 1, 13, 17, FIRE);
		jaw.box(-1, 11, 12, 1, 11, 17, STEEL);
		for (int i = 0; i < 4; i++) {
			jaw.pieces(BONE, 1.75, 14.2, 18.9 - i * 1.6, 0.55, 1.1, 0.55);
		}

		Part upper = rig.part("thigh1l", null, 6.5, 17, 6.5);
		upper.ball(6, 17, 6, 2, all(STEEL));
		upper.loft(10, box(5, 5, 7, 7), 17, box(4, 4, 8, 8), 1, (x, y, z, dx, dy, dz) -> of(y == 10 ? STEEL : dx + dz <= 1 && y < 17 ? CUT : COPPER));
		upper.wheel(BIG + "x]", 9.1, 17, 6, 1.9, Axis.X, 1);
		upper.piece(GOLD, 9.2, 17, 6, 0.6, 1.2, 1.2, 45, 0, 0);
		Part lower = rig.part("shin1l", null, 6.5, 9, 6.5);
		lower.ball(6, 9, 6, 1.7, all(STEEL));
		lower.mass(5, 4, 5, 7, 7, 7, 0, (x, y, z, dx, dy, dz) -> of(y == 4 || y == 7 ? CUT : COPPER));
		lower.box(6, 2, 6, 6, 3, 6, STEEL);
		lower.piece(GOLD, 6, 3.3, 6, 2.2, 0.5, 2.2);
		lower.wheel(COG + "x]", 7.9, 9, 6, 1.8, Axis.X, -1.5);
		lower.piece(CUT, 6, 9.6, 7.9, 2.4, 3.2, 0.8, 14, 0, 0);
		lower.piece(BONE, 6, 9.8, 8.8, 0.8, 0.8, 1.8, -20, 0, 0);
		Part foot = rig.part("foot1l", null, 6.5, 1, 6.5);
		foot.mass(5, 0, 5, 7, 1, 7, 0, all(STEEL));
		for (int i = -1; i <= 1; i++) {
			foot.piece(CUT, 6 + i * 1.5, 0.1, 8.3, 1.3, 1.2, 2.6, 8, i * 20, 0);
			foot.piece(BONE, 6 + i * 2, -0.1, 10, 0.75, 0.8, 1.8, 14, i * 20, 0);
		}
		foot.piece(CUT, 6, 0, 4, 1.4, 1, 1.8);
		four(rig, upper, lower, foot, 0.8, 0.6, 12);
		for (int i = 1; i <= 2; i++) {
			int back = i == 1 ? 0 : -12;
			rig.piston("thigh" + i + "l", 6.5, 14, 4.2 + back, "shin" + i + "l", 6.5, 6, 4.6 + back, 1, GOLD, SHINY);
			rig.piston("body", 4, 15, 4 + back, "thigh" + i + "l", 6, 12, 4.6 + back, 1.1, GOLD, SHINY);
		}
		rig.hose("body", 3, 21, 8, "head", 2.6, 20, 12, 0.6, -0.7, BLACK);
		rig.hose("body", 4.6, 17, 8.6, "head", 4.2, 17, 11.5, 0.6, 0.9, BLACK);
		return rig.soften();
	}

	/** One leg four times: behind it is as before, only moved. */
	private static void four(Rig rig, Part upper, Part lower, Part foot, double bendX, double bendZ, int back) {
		Part upper2 = rig.behind(upper, null, back);
		Part lower2 = rig.behind(lower, null, back);
		Part foot2 = rig.behind(foot, null, back);
		rig.leg(upper, lower, foot, bendX, bendZ);
		rig.leg(rig.mirror(upper), rig.mirror(lower), rig.mirror(foot), -bendX, bendZ);
		rig.leg(upper2, lower2, foot2, bendX, -bendZ);
		rig.leg(rig.mirror(upper2), rig.mirror(lower2), rig.mirror(foot2), -bendX, -bendZ);
	}

	/** Wheels of blocks on both of its sides. */
	private static void gears(Rig rig, Part of, int x, int y, int z, double wide, int teeth, String rim, String inside, String hub, double speed) {
		int thick = wide > 8 ? 3 : wide > 4 ? 2 : 1;
		String name = "gear" + rig.parts.size();
		rig.mirror(rig.gear(name + "l", of, Axis.X, x, y, z, wide, teeth, thick, rim, inside, hub, speed));
	}

	/** So big that there is no end to it: a fortress that walks, with one eye. */
	static Rig fifth() {
		Rig rig = new Rig();
		Part body = rig.part("body", null, 0.5, 86, 0.5);
		double[][] shape = {{-35, 10, 82, 95}, {-26, 17, 74, 101}, {22, 18, 73, 101}, {33, 12, 79, 98}};
		for (int z = -35; z <= 33; z++) {
			int i = z < -26 ? 0 : z < 22 ? 1 : 2;
			double u = (z - shape[i][0]) / (shape[i + 1][0] - shape[i][0]);
			double wide = shape[i][1] + (shape[i + 1][1] - shape[i][1]) * u;
			double low = shape[i][2] + (shape[i + 1][2] - shape[i][2]) * u;
			double high = shape[i][3] + (shape[i + 1][3] - shape[i][3]) * u;
			int from = Math.floorMod(z + 1, 11);
			int out = from < 2 ? 1 : 0; // a rib
			double[] at = box(-wide - out, low - out, wide + out, high);
			body.loftZ(z, at, z, at, 5, (x, y, k, dx, dy, dz) -> {
				boolean side = dx <= 1;
				if (out > 0) {
					return of(from == 1 && side && y % 5 == 0 ? GOLD : STEEL);
				}
				if (y == 87 || y == 86) {
					return of(y == 87 ? STEEL : side && from % 2 == 0 ? FIRE : BLACK);
				}
				if (y < 80) {
					return of(dy == 0 && Math.abs(x) < 9 && from > 4 && from < 9 ? FIRE : side && y > 76 && from > 3 && from < 10 && from % 2 == 0 ? FIRE : dx + dy <= 6 && dx > 0 && dy > 0 ? STEEL : DARK);
				}
				return of(dx + dy <= 6 && dx > 0 ? CUT : COPPER);
			});
		}
		// a deck with a rail
		body.box(-13, 101, -27, 13, 101, 27, STEEL);
		body.box(-11, 101, -25, 11, 101, 25, "spruce_planks");
		for (int z = -27; z <= 27; z++) {
			body.two(13, 102, z, z % 4 == 0 ? "polished_deepslate_wall[east=none,north=none,south=none,up=true,waterlogged=false,west=none]" : "iron_bars[east=false,north=true,south=true,west=false]");
		}
		// from where it is steered
		body.loft(102, box(-8, 6, 8, 22), 107, box(-7, 7, 7, 21), 1, (x, y, z, dx, dy, dz) -> of((y == 104 || y == 105) && Math.min(dx, dz) == 0 && dx + dz > 2 && (dx + dz) % 3 != 0 ? FIRE : dx + dz <= 2 ? CUT : COPPER));
		body.mass(-9, 108, 5, 9, 108, 23, 1, all(CUT));
		body.loft(109, box(-5, 9, 5, 19), 113, box(-4, 10, 4, 18), 1, (x, y, z, dx, dy, dz) -> of(y == 111 && Math.min(dx, dz) == 0 && dx + dz > 1 ? FIRE : dx + dz <= 1 ? STEEL : COPPER));
		body.mass(-6, 114, 8, 6, 114, 20, 1, all(CUT));
		body.mass(-3, 115, 11, 3, 116, 17, 1, all(CUT));
		body.box(0, 117, 14, 0, 125, 14, STEEL);
		body.box(-3, 122, 14, 3, 122, 14, STEEL);
		body.set(0, 126, 14, EYE);
		// guns on both of its sides
		Part gun = rig.part("gunl", body, 10.5, 104, 1).tilt(-14, 9, 0);
		gun.mass(8, 102, -3, 13, 106, 4, 1, all(COPPER));
		gun.box(8, 106, -3, 13, 106, 4, CUT);
		for (int x = 9; x <= 12; x += 3) {
			gun.tube(Axis.Z, x, 104, 0, 0.9, 5, 17, (a, b, z, dx, dy, dz) -> of(z == 17 || z == 10 ? GOLD : STEEL));
		}
		rig.mirror(gun);
		// chimneys
		int[][] chimneys = {{8, -9, 4, 122}, {8, -21, 3, 115}, {0, -25, 4, 126}};
		for (int[] one : chimneys) {
			for (int side = one[0] == 0 ? 1 : -1; side <= 1; side += 2) {
				for (int y = 101; y <= one[3]; y++) {
					int below = one[3] - y;
					double wide = one[2] + (below <= 1 ? 0.8 : below < 5 ? -0.6 : Math.max(0, 5 - (y - 101)) * 0.35);
					body.tube(Axis.Y, side * one[0], 0, one[1], wide, y, y, (x, h, z, dx, dy, dz) -> of(dx > 0 ? below < 2 ? null : below == 2 ? FIRE : STEEL : below <= 1 ? GOLD : below == 5 || below == 6 || below % 8 == 4 ? STEEL : CUT));
				}
			}
		}
		gears(rig, body, 20, 88, 6, 11, 18, GOLD, STEEL, GOLD, 0.6);
		gears(rig, body, 20, 82, -14, 7, 12, STEEL, GOLD, STEEL, -0.95);
		gears(rig, body, 20, 95, -23, 5, 9, GOLD, STEEL, GOLD, 1.35);
		rig.gear("tail", body, Axis.Z, 0, 88, -39, 10, 16, 3, GOLD, STEEL, GOLD, 0.7);
		body.tube(Axis.Z, 0, 88, 0, 3, -36, -35, all(STEEL));

		// the head: one eye
		Part head = rig.part("head", body, 0.5, 88, 33);
		head.tube(Axis.Z, 0, 88, 0, 7, 31, 41, (x, y, z, dx, dy, dz) -> of(z % 3 == 0 ? GOLD : STEEL));
		head.loftZ(41, box(-14, 77, 14, 97), 45, box(-15, 77, 15, 99), 4, (x, y, z, dx, dy, dz) -> of(dx + dy <= 5 ? CUT : COPPER));
		head.loftZ(46, box(-15, 77, 15, 99), 58, box(-12, 79, 12, 98), 5, (x, y, z, dx, dy, dz) -> of(z == 47 || z == 48 ? STEEL : dx + dy <= 6 || dz == 0 ? CUT : COPPER));
		// its eye
		head.tube(Axis.Z, 0, 90, 0, 8, 57, 60, (x, y, z, dx, dy, dz) -> of(dx <= 1 ? (x + y) % 4 == 0 && dx == 0 ? GOLD : STEEL : z > 58 ? null : Math.abs(x) <= (Math.abs(y - 90) < 4 ? 1 : 0) && Math.abs(y - 90) < 6 ? BLACK : Math.hypot(x, y - 90) < 3.6 ? FIRE : EYE));
		// it is angry
		Part brow = rig.part("browl", head, 0.5, 96, 59).tilt(-6, 0, 17);
		brow.mass(0, 95, 57, 15, 98, 64, 1, (x, y, z, dx, dy, dz) -> of(y == 95 ? STEEL : CUT));
		brow.mass(1, 99, 57, 11, 99, 61, 0, all(CUT));
		rig.mirror(brow);
		Part lid = rig.part("lidl", head, 0.5, 82, 60).tilt(0, 0, 13);
		lid.mass(0, 80, 58, 11, 82, 62, 1, all(CUT));
		rig.mirror(lid);
		head.mass(-3, 95, 56, 3, 99, 65, 1, all(STEEL));
		head.box(-2, 99, 57, 2, 99, 64, GOLD);
		gears(rig, head, 15, 87, 51, 5, 10, GOLD, STEEL, GOLD, 1.4);
		// horns
		Part horn = rig.part("horn1l", head, 13, 95.5, 49.5).tilt(0, 0, 17);
		horn.tube(Axis.X, 0, 95, 49, 3, 12, 25, (x, y, z, dx, dy, dz) -> of(x % 5 == 0 ? GOLD : STEEL));
		horn.ball(26, 95, 49, 3, all(STEEL));
		Part horn2 = rig.part("horn2l", horn, 26.5, 95.5, 49.5).tilt(28, 0, -14);
		horn2.tube(Axis.Y, 26, 0, 49, 2.2, 96, 107, (x, y, z, dx, dy, dz) -> of(y == 98 ? GOLD : BONE));
		Part horn3 = rig.part("horn3l", horn2, 26.5, 107.5, 49.5).tilt(24, 0, 10);
		horn3.tube(Axis.Y, 26, 0, 49, 1.3, 107, 114, all(BONE));
		horn3.box(26, 115, 49, 26, 118, 49, BONE);
		rig.mirror(horn);
		// between its teeth it burns
		head.box(-9, 76, 46, 9, 76, 57, FIRE);
		teeth(head, 78, -1, 57, 10);
		Part jaw = rig.part("jaw", head, 0.5, 80, 44);
		jaw.loftZ(43, box(-13, 67, 13, 73), 62, box(-10, 69, 10, 73), 2, (x, y, z, dx, dy, dz) -> of(y == 73 && dx > 1 ? FIRE : dz < 3 || dx + dy <= 2 ? CUT : z % 7 == 0 ? STEEL : COPPER));
		jaw.loftZ(63, box(-9, 69, 9, 73), 65, box(-7, 70, 7, 72), 2, all(CUT));
		jaw.box(-14, 71, 43, -13, 81, 47, STEEL);
		jaw.box(13, 71, 43, 14, 81, 47, STEEL);
		teeth(jaw, 74, 1, 62, 9);

		// legs like towers
		Part upper = rig.part("thigh1l", null, 27, 86, 24);
		upper.ball(26, 86, 23, 9, (x, y, z, dx, dy, dz) -> of(y % 4 == 0 ? GOLD : STEEL));
		upper.loft(52, box(21, 18, 31, 28), 80, box(18, 15, 34, 31), 3, tower(52, 10));
		Part shield = rig.part("shield1l", upper, 36, 84, 23.5).tilt(0, 0, -5);
		shield.mass(36, 58, 14, 37, 92, 32, 0, (x, y, z, dx, dy, dz) -> dy + dz < 5 ? null : of(dy + dz <= 6 || dz <= 1 ? CUT : COPPER));
		shield.mass(38, 66, 18, 38, 84, 28, 0, (x, y, z, dx, dy, dz) -> dy + dz < 3 ? null : of(dy + dz == 3 || dz == 0 || dy == 0 ? GOLD : DARK));
		Part lower = rig.part("shin1l", null, 27, 46, 24);
		lower.ball(26, 46, 23, 8, (x, y, z, dx, dy, dz) -> of(y % 4 == 0 ? GOLD : STEEL));
		lower.loft(10, box(22, 19, 30, 27), 39, box(20, 16, 32, 30), 3, tower(10, 10));
		lower.tube(Axis.Y, 26, 0, 23, 3, 5, 10, all(STEEL));
		Part cap = rig.part("cap1l", lower, 26.5, 44, 32).tilt(10, 0, 0);
		cap.mass(20, 34, 32, 32, 55, 33, 0, (x, y, z, dx, dy, dz) -> dx + dy < 4 ? null : of(dx + dy <= 5 || dx <= 1 ? CUT : COPPER));
		cap.loftZ(34, box(23, 42, 29, 48), 43, box(26, 45, 26, 45), 1, all(BONE));
		rig.gear("wheel1l", lower, Axis.X, 35, 46, 23, 6, 11, 2, GOLD, STEEL, GOLD, 1.2);
		Part foot = rig.part("foot1l", null, 27, 6, 24);
		foot.mass(18, 0, 15, 34, 4, 31, 3, all(STEEL));
		foot.mass(21, 5, 18, 31, 7, 28, 2, (x, y, z, dx, dy, dz) -> of(y == 7 ? CUT : STEEL));
		for (int i = -1; i <= 1; i++) {
			Part toe = rig.part("toe" + "abc".charAt(i + 1) + "1l", foot, 26.5 + i * 5, 3, 29).tilt(0, i * 17, 0);
			int x = 26 + i * 5;
			toe.loftZ(28, box(x - 3, 0, x + 3, 6), 39, box(x - 2, 0, x + 2, 3), 1, (a, y, z, dx, dy, dz) -> of(y == 0 ? STEEL : dx + dy <= 2 || z == 39 ? CUT : COPPER));
			toe.loftZ(40, box(x - 1, 0, x + 1, 2), 46, box(x, 0, x, 0), 0, all(BONE));
		}
		foot.loftZ(6, box(26, 0, 26, 1), 14, box(24, 0, 28, 4), 0, all(CUT));
		body.box(17, 82, 19, 21, 90, 27, STEEL);
		body.box(-21, 82, 19, -17, 90, 27, STEEL);
		body.box(17, 82, -27, 21, 90, -19, STEEL);
		body.box(-21, 82, -27, -17, 90, -19, STEEL);
		four(rig, upper, lower, foot, 0.85, 0.5, 46);
		for (int i = 1; i <= 2; i++) {
			int back = i == 1 ? 0 : -46;
			rig.piston("thigh" + i + "l", 26.5, 68, 14 + back, "shin" + i + "l", 26.5, 26, 16 + back, 4, GOLD, SHINY);
			rig.piston("body", 14, 77, 23.5 + back, "thigh" + i + "l", 20, 62, 23.5 + back, 4, GOLD, SHINY);
		}
		rig.hose("body", 9, 80, 32, "head", 9, 80, 43, 2, 3, BLACK);
		rig.hose("body", 9, 96, 31, "head", 9, 96, 43, 2, -2, BLACK);
		return rig.soften();
	}

	/** A row of them, each a cone, up or down, along the front and back along both sides. */
	private static void teeth(Part part, int y, int up, int front, int side) {
		for (int x = -side + 2; x <= side - 2; x += 4) {
			tooth(part, x, y, front, up, 5 - Math.abs(x) % 3);
		}
		for (int z = front - 4; z > front - 12; z -= 4) {
			tooth(part, side, y, z, up, 4);
			tooth(part, -side, y, z, up, 4);
		}
	}

	private static void tooth(Part part, int x, int y, int z, int up, int high) {
		for (int i = 0; i < high; i++) {
			int wide = i < high - 2 ? 1 : 0;
			part.box(x - wide, y + i * up, z - wide, x + wide, y + i * up, z + wide, BONE);
		}
	}

	/** Copper plates one over another, with steel between them and lights in some. */
	private static Skin tower(int from, int every) {
		return (x, y, z, dx, dy, dz) -> {
			int at = Math.floorMod(y - from, every);
			if (at < 2) {
				return of(at == 0 && dx + dz == 5 ? GOLD : STEEL);
			}
			int least = Math.min(dx, dz);
			int most = Math.max(dx, dz);
			return of(dx + dz <= 4 ? CUT : least == 0 && at == 5 && most > 4 && most % 2 == 1 ? FIRE : COPPER);
		};
	}
}
