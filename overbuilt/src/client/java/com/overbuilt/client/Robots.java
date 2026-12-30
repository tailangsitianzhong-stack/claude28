package com.overbuilt.client;

import com.overbuilt.client.Rig.Part;
import com.overbuilt.client.Rig.Skin;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.Direction.Axis;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Vector3d;

/** The five of them. Those of the one are of iron and copper and look with red eyes, those of the other are white and of brass and look with blue ones. */
final class Robots {
	private static final String ANDESITE = "create:andesite_casing";
	private static final String BRASS = "create:brass_casing";
	private static final String COPPER = "create:copper_casing";
	private static final String GOLD = "create:brass_block";
	private static final String IRON = "create:industrial_iron_block";
	private static final String RUST = "create:weathered_iron_block";
	private static final String DARK = "create:shadow_steel_casing";
	private static final String TANK = "create:fluid_tank[bottom=false,shape=plain,top=false]";
	private static final String WHITE = "smooth_quartz";
	private static final String TILES = "quartz_bricks";
	private static final String BLUE = "sea_lantern";
	private static final String EYE = "redstone_block";
	private static final String FIRE = "shroomlight";
	private static final String COG = "create:cogwheel[axis=";
	private static final String BIG = "create:large_cogwheel[axis=";
	private static final String VENT = "create:encased_fan[facing=";
	private static final String VAULT = "create:item_vault[axis=";
	private static final String GIRDER = "create:metal_girder[x=false,z=false]";

	private Robots() {}

	private static BlockState of(String state) {
		return state == null ? null : Rig.state(state);
	}

	/** Its edges of one, its sides of another, with a row of a third now and then. */
	private static Skin plates(String edge, String side, String row, int every, int first) {
		return (x, y, z, dx, dy, dz) -> {
			int least = Math.min(dx, Math.min(dy, dz));
			int most = Math.max(dx, Math.max(dy, dz));
			int middle = dx + dy + dz - least - most;
			return of(middle == 0 ? edge : dy > 0 && Math.floorMod(y - first, every) == 0 ? row : side);
		};
	}

	/** The same for what has its edges cut off. */
	private static Skin plates(int cut, String edge, String side, String row, int every, int first) {
		return (x, y, z, dx, dy, dz) -> {
			int least = Math.min(dx, Math.min(dy, dz));
			int most = Math.max(dx, Math.max(dy, dz));
			int middle = dx + dy + dz - least - most;
			return of(least > 0 || middle < cut && least == 0 ? edge : Math.floorMod(y - first, every) == 0 && dy > 0 ? row : side);
		};
	}

	private static Skin all(String state) {
		return (x, y, z, dx, dy, dz) -> of(state);
	}

	private static Skin rim(String rim, String inside, String ends) {
		return (x, y, z, dx, dy, dz) -> of(dy == 0 ? dx == 0 ? rim : ends : inside);
	}

	/** Four blocks high, and proud of it. */
	static Rig first() {
		Rig rig = new Rig();
		Part body = rig.part("body", null, 0.5, 1, 0.5);
		body.box(-1, 1, 0, 1, 1, 0, ANDESITE);
		body.set(0, 1, 0, "create:gearbox[axis=z]");
		body.two(1, 2, 0, COPPER);
		body.set(0, 2, 0, "create:gearbox[axis=x]");
		body.wheel(BIG + "z]", 0, 1.55, 0.98, 1, Axis.Z, 1);
		body.wheel(COG + "z]", 0, 1.6, -0.95, 1, Axis.Z, -1.4);
		Part head = rig.part("head", body, 0.5, 3, 0.5);
		head.set(0, 3, 0, "observer[facing=south,powered=false]");
		head.wheels(COG + "x]", 0.72, 3, 0, 0.6, Axis.X, 1.6);
		head.wheel("lightning_rod[facing=up,powered=false]", 0, 3.95, 0, 1, Axis.Y, 0);
		for (int side = 1; side >= 0; side--) {
			Part arm = side == 1 ? rig.part("arml", body, 2.4, 2.5, 0.5) : null;
			if (arm != null) {
				arm.set(2, 1, 0, GIRDER);
				arm.wheel(COG + "x]", 2, 2, 0, 1, Axis.X, 1);
				arm.wheel("create:mechanical_drill[facing=down]", 2, 0.35, 0, 0.8, Axis.Y, 3);
				rig.mirror(arm);
				Part leg = rig.part("legl", body, 1.5, 1, 0.5);
				leg.set(1, 0, 0, COPPER);
				rig.mirror(leg);
			}
		}
		return rig;
	}

	/** Ten blocks high, and it has arms. */
	static Rig second() {
		Rig rig = new Rig();
		Part body = rig.part("body", null, 0.5, 5, 1);
		body.box(-2, 5, 0, 2, 5, 1, GOLD);
		body.box(-1, 5, 2, 1, 5, 2, WHITE);
		body.box(-2, 6, 0, 2, 8, 1, BRASS);
		body.two(3, 8, 0, GOLD);
		body.two(3, 8, 1, GOLD);
		body.box(-2, 7, 2, 2, 8, 2, WHITE);
		body.box(-1, 6, 2, 1, 6, 2, BRASS);
		body.set(0, 7, 2, BLUE);
		body.wheel(BIG + "z]", 0, 7, 3, 1, Axis.Z, 1);
		body.two(1, 8, -1, TANK);
		body.two(1, 7, -1, TANK);
		body.two(1, 6, -1, "create:fluid_tank[bottom=true,shape=plain,top=false]");
		body.two(1, 9, -1, "create:steam_whistle[facing=north,powered=false,size=large,wall=false]");
		body.set(0, 7, -1, "create:gearbox[axis=z]");
		body.wheel(COG + "z]", 0, 7, -1.95, 1, Axis.Z, 2);
		Part head = rig.part("head", body, 0.5, 9, 1);
		head.box(-1, 9, 0, 1, 10, 2, WHITE);
		head.box(-1, 9, 2, 1, 9, 2, BLUE);
		head.set(0, 9, 2, BLUE);
		head.box(0, 10, 0, 0, 10, 2, GOLD);
		head.wheels(COG + "x]", 1.98, 9.5, 1, 1, Axis.X, 1.5);
		head.two(1, 11, 1, "lightning_rod[facing=up,powered=false]");
		// arms: a shoulder like a box, a thin part, a fist
		Part arm = rig.part("arml", body, 4.5, 8, 1);
		arm.box(4, 7, 0, 5, 8, 1, WHITE);
		arm.box(4, 9, 0, 5, 9, 1, "smooth_quartz_slab[type=bottom]");
		arm.box(4, 5, 0, 4, 6, 1, BRASS);
		arm.wheel(BIG + "x]", 5.98, 7.5, 0.5, 1, Axis.X, 1);
		Part hand = rig.part("handl", arm, 4.5, 5, 1);
		hand.box(4, 2, 0, 5, 4, 1, WHITE);
		hand.box(4, 3, 0, 5, 3, 1, GOLD);
		hand.box(4, 1, 0, 5, 1, 1, IRON);
		hand.wheel(COG + "x]", 5.9, 3, 0.5, 1, Axis.X, 2);
		// before the other arm is made both have to be there
		rig.mirror(arm);
		mirrorOf(rig, hand, "armr");
		Part upper = rig.part("thighl", null, 2, 5, 1);
		upper.box(1, 3, 0, 2, 4, 1, BRASS);
		Part lower = rig.part("shinl", null, 2, 3, 1);
		lower.box(1, 1, 0, 2, 2, 1, WHITE);
		lower.box(1, 2, 2, 2, 2, 2, GOLD);
		lower.wheel(COG + "x]", 2.9, 2.5, 0.5, 1, Axis.X, 2);
		Part foot = rig.part("footl", null, 2, 1, 1);
		foot.box(1, 0, -1, 2, 0, 2, IRON);
		foot.box(1, 0, 3, 2, 0, 3, "smooth_quartz_stairs[facing=north,half=bottom,shape=straight]");
		rig.leg(upper, lower, foot, 0, 1);
		rig.leg(rig.mirror(upper), rig.mirror(lower), rig.mirror(foot), 0, 1);
		return rig;
	}

	/** Mirrors what hangs on a part whose other side is there already. */
	private static Part mirrorOf(Rig rig, Part part, String of) {
		Part other = rig.mirror(part);
		Part again = new Part(other.name, rig.parts.get(of), other.pivot.x, other.pivot.y, other.pivot.z);
		again.take(other);
		rig.parts.put(other.name, again);
		return again;
	}

	/** What stands behind while something is built: two towers, and planks between them so many times. */
	static Rig scaffold(int wide, int back, int thick, int high, int every) {
		Rig rig = new Rig();
		Part all = rig.part("body", null, 0.5, 0, 0.5);
		for (int y = 0; y < high; y++) {
			for (int x = wide; x < wide + thick; x++) {
				for (int z = back - thick + 1; z <= back; z++) {
					all.two(x, y, z, "scaffolding[bottom=false,distance=0]");
				}
			}
			if (y % every == every - 1) {
				all.box(-wide - thick, y, back - thick + 1, wide + thick, y, back, "spruce_planks");
				all.two(wide, y + 1, back, "lantern[hanging=false]");
			}
		}
		return rig;
	}

	/** On which one can stand. */
	static Rig stand(int high) {
		Rig rig = new Rig();
		Part all = rig.part("body", null, 0.5, 0, 0.5);
		for (int y = 0; y < high - 1; y++) {
			all.two(1, y, -1, "scaffolding[bottom=false,distance=0]");
			all.two(1, y, 1, "scaffolding[bottom=false,distance=0]");
		}
		all.box(-1, high - 1, -1, 1, high - 1, 1, "spruce_planks");
		return rig;
	}

	/** What they build under their own feet to get up. */
	static Rig pillar(int high) {
		Rig rig = new Rig();
		rig.part("body", null, 0.5, 0, 0.5).box(0, 0, 0, 0, high - 1, 0, "scaffolding[bottom=false,distance=0]");
		return rig;
	}

	/** A chain with something at its lower end, from so high to so high. */
	static Rig chain(int from, int to) {
		Rig rig = new Rig();
		Part all = rig.part("body", null, 0.5, 0, 0.5);
		all.set(0, from, 0, "create:brass_block");
		all.box(0, from + 1, 0, 0, to, 0, "iron_chain[axis=y]");
		return rig;
	}

	/** Twenty blocks high, on four legs. */
	static Rig third() {
		Rig rig = new Rig();
		Part body = rig.part("body", null, 0.5, 18, 0.5);
		Skin hull = plates(2, IRON, COPPER, RUST, 3, 18);
		body.mass(-4, 14, -9, 4, 21, 8, 2, hull);
		body.mass(-3, 13, -6, 3, 13, 5, 1, all(DARK));
		// its belly glows between ribs
		for (int z = -5; z <= 4; z++) {
			body.two(4, 17, z, z % 3 == 0 ? IRON : FIRE);
		}
		// what it has on its back
		body.tube(Axis.Y, 0, 0, -6, 2, 22, 26, (x, y, z, dx, dy, dz) -> of(dx == 0 ? y == 26 ? IRON : y == 24 ? DARK : COPPER : y > 24 ? null : FIRE));
		for (int z = -2; z <= 4; z += 3) {
			body.two(2, 22, z, TANK);
			body.two(2, 23, z, "create:fluid_tank[bottom=false,shape=plain,top=true]");
			body.set(0, 22, z, VAULT + "x,large=false]");
		}
		body.box(-1, 14, -11, 1, 18, -10, IRON);
		body.box(0, 15, -11, 0, 17, -11, FIRE);
		gears(rig, body, 5, 17, 0, 3, 8, IRON, ANDESITE, GOLD, 1);
		Part head = rig.part("head", body, 0.5, 18, 9);
		head.mass(-1, 16, 9, 1, 19, 10, 0, all(DARK));
		head.mass(-3, 15, 11, 3, 20, 16, 1, plates(1, IRON, COPPER, RUST, 4, 15));
		for (int x = 1; x <= 2; x++) {
			head.two(x, 18, 16, EYE);
			head.two(x, 17, 16, EYE);
			head.two(x, 19, 17, "create:shadow_steel_casing");
		}
		head.two(3, 19, 17, DARK);
		head.set(0, 18, 16, DARK);
		head.set(0, 17, 16, DARK);
		head.wheels(COG + "x]", 4, 17, 13, 1.6, Axis.X, 2);
		Part jaw = rig.part("jaw", head, 0.5, 15, 11);
		jaw.mass(-3, 13, 10, 3, 14, 17, 1, plates(1, IRON, COPPER, RUST, 5, 0));
		jaw.box(-2, 15, 17, 2, 15, 17, "pointed_dripstone[thickness=tip,vertical_direction=up]");
		Part upper = rig.part("thigh1l", null, 7, 17, 7);
		thigh(upper, 6, 17, 6, 8);
		Part lower = rig.part("shin1l", null, 7, 9, 7);
		shin(lower, 6, 9, 6);
		Part foot = rig.part("foot1l", null, 7, 1, 7);
		foot.mass(4, 0, 4, 8, 0, 8, 1, all(IRON));
		foot.mass(5, 1, 5, 7, 1, 7, 1, all(DARK));
		// where they are fixed to it
		body.box(4, 16, 5, 5, 18, 7, DARK);
		body.box(-5, 16, 5, -4, 18, 7, DARK);
		body.box(4, 16, -7, 5, 18, -5, DARK);
		body.box(-5, 16, -7, -4, 18, -5, DARK);
		four(rig, upper, lower, foot, 0.8, 0.6, 12);
		return rig;
	}

	private static void thigh(Part part, int x, int hip, int z, int far) {
		part.mass(x - 1, hip - far + 2, z - 1, x + 1, hip - 1, z + 1, 0, plates(IRON, COPPER, RUST, 3, hip));
		part.ball(x, hip, z, 1.5, all(DARK));
		part.wheel(BIG + "x]", x + 2.4, hip, z, 1.6, Axis.X, 1);
	}

	private static void shin(Part part, int x, int knee, int z) {
		part.ball(x, knee, z, 1.5, all(IRON));
		part.wheel(COG + "x]", x + 2.3, knee, z, 1.7, Axis.X, -1.5);
		part.mass(x - 1, knee - 5, z - 1, x + 1, knee - 2, z + 1, 1, all(COPPER));
		part.box(x, 1, z, x, knee - 2, z, DARK);
		part.box(x, 2, z, x, 3, z, IRON);
	}

	/** One leg four times: behind it is as before, only moved. */
	private static void four(Rig rig, Part upper, Part lower, Part foot, double bendX, double bendZ, int back) {
		Part[] front = {upper, lower, foot};
		Part[] rear = new Part[3];
		for (int i = 0; i < 3; i++) {
			rear[i] = rig.part(front[i].name.replace('1', '2'), null, front[i].pivot.x, front[i].pivot.y, front[i].pivot.z - back);
			rear[i].take(front[i], 0, 0, -back);
		}
		rig.leg(upper, lower, foot, bendX, bendZ);
		rig.leg(rig.mirror(upper), rig.mirror(lower), rig.mirror(foot), -bendX, bendZ);
		rig.leg(rear[0], rear[1], rear[2], bendX, -bendZ);
		rig.leg(rig.mirror(rear[0]), rig.mirror(rear[1]), rig.mirror(rear[2]), -bendX, -bendZ);
	}

	/** Wheels of blocks on both of its sides. */
	private static void gears(Rig rig, Part of, int x, int y, int z, double wide, int teeth, String rim, String inside, String hub, double speed) {
		int thick = wide > 8 ? 3 : wide > 4 ? 2 : 1;
		String name = "gear" + rig.parts.size();
		rig.gear(name + "l", of, Axis.X, x, y, z, wide, teeth, thick, rim, inside, hub, speed);
		rig.gear(name + "r", of, Axis.X, -x - thick + 1, y, z, wide, teeth, thick, rim, inside, hub, speed);
	}

	/** Forty blocks high: a knight of brass. */
	static Rig fourth() {
		Rig rig = new Rig();
		Part body = rig.part("body", null, 0.5, 20, 0.5);
		Skin white = plates(1, GOLD, WHITE, TILES, 3, 1);
		// hips and waist
		body.mass(-6, 18, -3, 6, 21, 3, 1, plates(1, GOLD, BRASS, GOLD, 9, 5));
		body.mass(-2, 15, 3, 2, 21, 5, 1, white);
		body.mass(-2, 16, -5, 2, 21, -3, 1, white);
		Part chest = rig.part("chest", body, 0.5, 22, 0.5);
		chest.tube(Axis.Y, 0, 0, 0, 3, 21, 24, (x, y, z, dx, dy, dz) -> of(y % 2 == 0 ? DARK : GOLD));
		chest.mass(-8, 25, -4, 8, 33, 4, 2, plates(2, GOLD, WHITE, TILES, 4, 1));
		chest.mass(-7, 26, 4, 7, 32, 6, 1, white);
		chest.mass(-5, 24, -3, 5, 25, 3, 0, all(BRASS));
		// the light in its chest
		chest.tube(Axis.Z, 0, 29, 0, 3, 5, 7, (x, y, z, dx, dy, dz) -> of(dx == 0 ? GOLD : z == 7 ? null : BLUE));
		rig.gear("ring", chest, Axis.Z, 0, 29, 8, 4.4, 10, 1, GOLD, null, null, 1);
		for (int y = 27; y <= 28; y++) {
			for (int x = 5; x <= 6; x++) {
				chest.two(x, y, 6, VENT + "south]");
			}
		}
		// what makes it fly, if it does
		chest.mass(-6, 25, -8, -2, 34, -5, 1, plates(1, IRON, COPPER, IRON, 4, 25));
		chest.mass(2, 25, -8, 6, 34, -5, 1, plates(1, IRON, COPPER, IRON, 4, 25));
		for (int x = 3; x <= 5; x++) {
			for (int z = -7; z <= -6; z++) {
				chest.two(x, 24, z, x == 4 ? BLUE : DARK);
			}
		}
		rig.gear("back", chest, Axis.Z, 0, 29, -9, 3, 8, 1, GOLD, BRASS, DARK, -1.3);
		// the neck and the head
		chest.tube(Axis.Y, 0, 0, 0, 2, 34, 34, all(DARK));
		Part head = rig.part("head", chest, 0.5, 35, 0.5);
		head.mass(-3, 35, -3, 3, 40, 3, 1, plates(1, GOLD, WHITE, WHITE, 9, 0));
		head.mass(-2, 35, 3, 2, 36, 4, 0, all(WHITE));
		head.box(-3, 38, 3, 3, 38, 3, DARK);
		head.box(-2, 38, 3, 2, 38, 3, BLUE);
		head.box(-3, 39, 3, 3, 39, 4, WHITE);
		head.box(0, 39, 4, 0, 42, 4, GOLD);
		head.box(0, 41, -2, 0, 42, 3, GOLD);
		for (int i = 1; i <= 4; i++) {
			head.two(i, 40 + i, 4, GOLD);
		}
		head.wheels(BIG + "x]", 4, 37, 0, 1.8, Axis.X, 1.3);
		// arms
		Part arm = rig.part("arml", chest, 11, 31, 0.5);
		arm.mass(9, 28, -3, 14, 34, 3, 2, plates(2, GOLD, WHITE, TILES, 4, 1));
		arm.mass(10, 23, -2, 13, 27, 2, 1, plates(1, BRASS, BRASS, GOLD, 3, 25));
		arm.box(8, 30, -1, 8, 32, 1, DARK);
		Part cogs = rig.gear("shoulderl", arm, Axis.X, 15, 31, 0, 2.6, 8, 1, GOLD, BRASS, DARK, 1);
		Part hand = rig.part("handl", arm, 12, 23, 0.5);
		hand.ball(11, 22, 0, 2, all(DARK));
		hand.ball(12, 22, 0, 2, all(DARK));
		hand.mass(9, 14, -3, 14, 20, 3, 1, white);
		hand.box(9, 17, -3, 14, 17, 3, GOLD);
		hand.wheel(BIG + "x]", 15, 18, 0, 2, Axis.X, 2);
		hand.mass(10, 13, -2, 13, 13, 2, 0, all(DARK));
		hand.mass(9, 10, -2, 13, 12, 2, 0, all(IRON));
		for (int z = -2; z <= 2; z += 2) {
			hand.box(13, 9, z, 14, 12, z, BRASS);
		}
		hand.box(9, 9, 1, 10, 11, 3, BRASS);
		rig.mirror(arm);
		mirrorOf(rig, hand, "armr");
		mirrorOf(rig, cogs, "armr");
		// legs
		Part upper = rig.part("thighl", null, 5, 19, 0.5);
		upper.mass(2, 12, -2, 7, 18, 2, 1, plates(1, BRASS, BRASS, GOLD, 3, 12));
		upper.mass(2, 14, 2, 7, 19, 3, 1, white);
		upper.box(8, 15, -2, 8, 19, 2, WHITE);
		upper.box(8, 14, -2, 8, 14, 2, GOLD);
		Part lower = rig.part("shinl", null, 5, 11, 0.5);
		lower.ball(4, 11, 0, 2.4, all(DARK));
		lower.ball(5, 11, 0, 2.4, all(DARK));
		lower.mass(3, 10, 3, 6, 13, 4, 1, all(GOLD));
		lower.mass(2, 3, -3, 7, 9, 3, 1, white);
		lower.mass(3, 4, -4, 6, 8, -4, 0, all(COPPER));
		rig.gear("kneel", lower, Axis.X, 8, 11, 0, 2, 6, 1, GOLD, BRASS, DARK, 1.5);
		Part foot = rig.part("footl", null, 5, 3, 0.5);
		foot.mass(1, 0, -4, 8, 1, 6, 1, plates(1, GOLD, WHITE, WHITE, 9, 5));
		foot.mass(2, 2, -3, 7, 2, 3, 0, all(DARK));
		foot.box(3, 2, 4, 6, 2, 4, WHITE);
		rig.leg(upper, lower, foot, 0, 1);
		Part other = rig.mirror(lower);
		rig.leg(rig.mirror(upper), other, rig.mirror(foot), 0, 1);
		mirrorOf(rig, rig.parts.get("kneel"), "shinr");
		return rig;
	}

	/** So big that there is no end to it. */
	static Rig fifth() {
		Rig rig = new Rig();
		Part body = rig.part("body", null, 0.5, 86, 0.5);
		Skin hull = (x, y, z, dx, dy, dz) -> {
			int least = Math.min(dx, Math.min(dy, dz));
			int most = Math.max(dx, Math.max(dy, dz));
			int middle = dx + dy + dz - least - most;
			if (middle <= 6 && middle + least <= 7 && least < 3 && middle <= 7 && least + middle >= 6 && least + middle <= 7) {
				return of(IRON);
			}
			boolean rib = Math.floorMod(z, 10) == 0 && dx <= dy;
			boolean window = dx <= 1 && Math.floorMod(z, 10) >= 4 && Math.floorMod(z, 10) <= 6 && (y == 88 || y == 89 || y == 82);
			return of(rib ? IRON : window ? FIRE : y % 6 == 0 ? RUST : (y / 6 + Math.floorDiv(z, 10)) % 3 == 0 ? DARK : COPPER);
		};
		body.mass(-18, 74, -32, 18, 100, 32, 6, hull);
		body.mass(-12, 70, -24, 12, 74, 24, 3, all(DARK));
		// the furnace in its belly
		for (int z = -18; z <= 18; z += 6) {
			body.box(-8, 70, z, 8, 70, z + 3, FIRE);
		}
		// a deck with a rail, and a bridge on it
		body.box(-14, 101, -28, 14, 101, 28, IRON);
		for (int z = -28; z <= 28; z++) {
			body.two(14, 102, z, z % 4 == 0 ? IRON : "iron_bars[east=false,north=true,south=true,west=false]");
		}
		body.mass(-7, 102, 8, 7, 109, 20, 1, (x, y, z, dx, dy, dz) -> of((y == 105 || y == 106) && dy > 0 && (Math.floorMod(x, 3) != 0 && dz == 0 || Math.floorMod(z, 3) != 0 && dx == 0) ? FIRE : dx + dz <= 1 ? IRON : COPPER));
		body.box(-9, 110, 6, 9, 110, 22, GOLD);
		// chimneys
		int[][] chimneys = {{8, -8, 4, 122}, {8, -20, 3, 117}, {0, -25, 3, 126}};
		for (int[] one : chimneys) {
			for (int side = one[0] == 0 ? 1 : -1; side <= 1; side += 2) {
				body.tube(Axis.Y, side * one[0], 0, one[1], one[2], 101, one[3], (x, y, z, dx, dy, dz) -> of(dx > 0 ? y >= one[3] - 1 ? null : y == one[3] - 2 ? FIRE : DARK : y >= one[3] - 1 ? GOLD : y % 7 == 0 ? IRON : y % 7 == 1 ? DARK : COPPER));
			}
		}
		gears(rig, body, 19, 88, 6, 11, 18, IRON, "spruce_planks", GOLD, 0.6);
		gears(rig, body, 19, 80, -14, 7, 12, GOLD, "spruce_planks", IRON, -0.95);
		gears(rig, body, 19, 93, -24, 5, 9, ANDESITE, "spruce_planks", GOLD, 1.35);
		rig.gear("tail", body, Axis.Z, 0, 86, -35, 9, 16, 3, IRON, "spruce_planks", GOLD, 0.7);
		for (int i = 0; i < 5; i++) { // little ones all along the edge
			body.wheels(BIG + "x]", 19, 99.5, 28 - i * 5, 2.6, Axis.X, 2);
		}
		// the head: one eye
		Part head = rig.part("head", body, 0.5, 88, 33);
		head.tube(Axis.Z, 0, 88, 0, 6, 31, 40, (x, y, z, dx, dy, dz) -> of(z % 2 == 0 ? DARK : IRON));
		head.mass(-12, 76, 41, 12, 99, 58, 4, (x, y, z, dx, dy, dz) -> {
			int least = Math.min(dx, Math.min(dy, dz));
			int most = Math.max(dx, Math.max(dy, dz));
			int middle = dx + dy + dz - least - most;
			return of(least + middle <= 5 ? IRON : y % 5 == 0 ? RUST : COPPER);
		});
		head.tube(Axis.Z, 0, 90, 0, 7, 58, 61, (x, y, z, dx, dy, dz) -> dx == 0 ? of(GOLD) : z == 61 ? null : of(z < 60 ? DARK : dx > 3 ? FIRE : EYE));
		head.box(-13, 98, 57, 13, 99, 63, DARK);
		head.box(-13, 97, 62, 13, 98, 64, IRON);
		gears(rig, head, 13, 88, 50, 5, 10, GOLD, "spruce_planks", IRON, 1.4);
		Part jaw = rig.part("jaw", head, 0.5, 80, 44);
		jaw.mass(-10, 70, 44, 10, 75, 64, 2, plates(2, IRON, RUST, DARK, 3, 70));
		for (int x = -9; x <= 9; x += 3) {
			for (int y = 76; y <= 79 - Math.abs(x) % 2; y++) {
				jaw.set(x, y, 64, GOLD);
				if (y < 78) {
					jaw.set(x + (x < 0 ? 1 : -1), y, 64, GOLD);
				}
			}
		}
		// legs like towers
		Part upper = rig.part("thigh1l", null, 27, 86, 24);
		upper.ball(26, 86, 23, 8, (x, y, z, dx, dy, dz) -> of(y % 4 == 0 ? IRON : DARK));
		upper.mass(20, 52, 17, 32, 80, 29, 3, tower(52));
		Part lower = rig.part("shin1l", null, 27, 46, 24);
		lower.ball(26, 46, 23, 8, (x, y, z, dx, dy, dz) -> of(y % 4 == 0 ? GOLD : IRON));
		lower.mass(21, 10, 18, 31, 39, 28, 3, tower(10));
		lower.tube(Axis.Y, 26, 0, 23, 3, 5, 10, all(DARK));
		Part foot = rig.part("foot1l", null, 27, 6, 24);
		foot.mass(16, 0, 13, 36, 4, 33, 3, plates(3, IRON, COPPER, RUST, 3, 1));
		foot.mass(20, 5, 17, 32, 7, 29, 2, all(DARK));
		body.box(18, 82, 19, 22, 90, 27, IRON);
		body.box(-22, 82, 19, -18, 90, 27, IRON);
		body.box(18, 82, -27, 22, 90, -19, IRON);
		body.box(-22, 82, -27, -18, 90, -19, IRON);
		four(rig, upper, lower, foot, 0.85, 0.5, 46);
		// a wheel on each knee
		for (String name : new String[] {"shin1l", "shin2l"}) {
			Part of = rig.parts.get(name);
			int z = (int) Math.floor(of.pivot.z);
			Part wheel = rig.gear("wheel" + name, of, Axis.X, 35, 46, z, 6, 11, 2, GOLD, "spruce_planks", IRON, 1.2);
			mirrorOf(rig, wheel, name.replace('l', 'r'));
		}
		return rig;
	}

	/** Only a wheel, around its middle. */
	static Rig cog() {
		Rig rig = new Rig();
		rig.gear("cog", rig.part("body", null, 0.5, 0.5, 0.5), Axis.Z, 0, 0, 0, 5, 10, 2, GOLD, BRASS, DARK, 1);
		return rig;
	}

	private static double hills(double x, double y, double z) {
		return Math.sin(x * 0.3 + 0.7) * Math.cos(y * 0.22 - 0.5) + Math.sin(y * 0.27 + z * 0.24 + x * 0.12 + 2.4) * 0.7 + Math.sin((x - y) * 0.55 + z * 0.4) * 0.22;
	}

	/** From one place on in all directions, on the sides of a cube. */
	private static LongOpenHashSet cracks(int broken, int r) {
		LongOpenHashSet cracks = new LongOpenHashSet();
		java.util.Random random = new java.util.Random(11);
		Vector3d middle = new Vector3d(-0.12, 0.1, 1).normalize();
		Vector3d side = new Vector3d(0, 1, 0).cross(middle).normalize();
		Vector3d up = new Vector3d(middle).cross(side);
		for (int i = 0; i < 9 && broken > 0; i++) {
			double way = (i + 0.6 * random.nextDouble()) * Math.PI * 2 / 9;
			double far = (0.55 + 0.45 * random.nextDouble()) * new double[] {0, 0.45, 1.1, 2.4}[broken];
			java.util.Random bends = new java.util.Random(i);
			double off = 0;
			for (double u = 0; u < far; u += 0.03) {
				off = off * 0.97 + bends.nextGaussian() * 0.012;
				Vector3d out = new Vector3d(middle).mul(Math.cos(u)).add(new Vector3d(side).mul(Math.sin(u) * Math.cos(way))).add(new Vector3d(up).mul(Math.sin(u) * Math.sin(way)));
				out.add(new Vector3d(side).mul(-Math.sin(way) * off)).add(new Vector3d(up).mul(Math.cos(way) * off));
				double most = Math.max(Math.abs(out.x), Math.max(Math.abs(out.y), Math.abs(out.z)));
				out.mul(r / most);
				cracks.add(net.minecraft.core.BlockPos.asLong((int) Math.round(out.x), (int) Math.round(out.y), (int) Math.round(out.z)));
			}
		}
		return cracks;
	}

	/** The whole world, and it is as one would expect it in this game; the more broken, 0 to 3, the more one sees of what is inside. */
	static Rig earth(int broken) {
		Rig rig = new Rig();
		Part all = rig.part("body", null, 0.5, 0.5, 0.5);
		int r = 10;
		LongOpenHashSet cracks = cracks(broken, r);
		for (int x = -r; x <= r; x++) {
			for (int y = -r; y <= r; y++) {
				for (int z = -r; z <= r; z++) {
					int out = Math.max(Math.abs(x), Math.max(Math.abs(y), Math.abs(z)));
					String what = null;
					if (out == r) {
						double land = hills(x, y, z);
						double cold = Math.abs(y) + Math.sin(x * 0.8 + z * 0.5) * 0.9;
						if (cracks.contains(net.minecraft.core.BlockPos.asLong(x, y, z))) {
							what = "shroomlight";
						} else if (cold > 8.6) {
							what = "snow_block";
						} else {
							what = land > 0.75 ? "moss_block" : land > 0.35 ? cold < 3 ? "sand" : "green_concrete_powder" : land > 0.22 ? "sand" : land > -0.1 ? "light_blue_concrete_powder" : "blue_concrete_powder";
						}
					} else if (out == r - 1) {
						what = "stone";
					} else if (out == r - 2) {
						what = "deepslate";
					} else if (x * x + y * y + z * z <= 30) {
						what = "shroomlight";
					}
					all.set(x, y, z, what);
				}
			}
		}
		// clouds
		for (int[] one : new int[][] {{-6, 5, 5, 2}, {2, 3, 6, 1}, {-3, -4, 4, 2}, {4, -6, 3, 1}, {-9, 0, 3, 1}, {5, 7, 4, 1}}) {
			all.box(one[0], one[1], r + 1, one[0] + one[2], one[1], r + 1, "white_concrete");
			all.box(one[0], one[1], -r - 1, one[0] + one[2] + 1, one[1], -r - 1, "white_concrete");
			all.box(r + 1, one[1], one[0], r + 1, one[1], one[0] + one[2], "white_concrete");
			all.box(-r - 1, one[1], one[0], -r - 1, one[1], one[0] + one[2] + 1, "white_concrete");
			all.box(one[0], r + 1, one[1], one[0] + one[2], r + 1, one[1], "white_concrete");
		}
		return rig.bright();
	}

	/** Nothing, on all sides. */
	static Rig nothing() {
		Rig rig = new Rig();
		Part all = rig.part("body", null, 0.5, 0.5, 0.5);
		for (int side = -1; side <= 1; side += 2) {
			all.wheel("black_concrete", 200 * side, 0, 0, 200, Axis.X, 0);
			all.wheel("black_concrete", 0, 200 * side, 0, 200, Axis.Y, 0);
			all.wheel("black_concrete", 0, 0, 200 * side, 200, Axis.Z, 0);
		}
		return rig;
	}

	/** So many of them on a ball, so far away. */
	static Rig stars(int many, double far) {
		Rig rig = new Rig();
		Part all = rig.part("body", null, 0.5, 0.5, 0.5);
		java.util.Random random = new java.util.Random(4);
		for (int i = 0; i < many; i++) {
			double y = random.nextDouble() * 2 - 1;
			double turn = random.nextDouble() * Math.PI * 2;
			double wide = Math.sqrt(1 - y * y);
			int sx = (int) (Math.cos(turn) * wide * far);
			int sy = (int) (y * far);
			int sz = (int) (Math.sin(turn) * wide * far);
			all.set(sx, sy, sz, i % 7 == 0 ? BLUE : "white_concrete");
			if (i % 9 == 0) {
				all.set(sx + 1, sy, sz, "white_concrete");
			}
		}
		return rig.bright();
	}

	/** A ball of fire. */
	static Rig fire() {
		Rig rig = new Rig();
		Part all = rig.part("body", null, 0.5, 0.5, 0.5);
		all.ball(0, 0, 0, 5, (x, y, z, dx, dy, dz) -> of((x * 7 + y * 13 + z * 5 & 3) == 0 ? "white_concrete" : (x * 3 + y * 5 + z * 11 & 3) == 0 ? "orange_concrete" : FIRE));
		return rig.bright();
	}

	/** What a blow sends out, flat. */
	static Rig wave() {
		Rig rig = new Rig();
		Part all = rig.part("body", null, 0.5, 0.5, 0.5);
		for (int x = -17; x <= 17; x++) {
			for (int z = -17; z <= 17; z++) {
				double far = Math.hypot(x, z);
				if (far > 15.2 && far < 17.2) {
					all.set(x, 0, z, far > 16.2 ? "white_concrete" : FIRE);
				}
			}
		}
		return rig.bright();
	}

	/** What is left of all of them. */
	static Rig litter(int many, int wide, int seed) {
		Rig rig = new Rig();
		Part all = rig.part("body", null, 0.5, 0.5, 0.5);
		java.util.Random random = new java.util.Random(seed);
		String[] what = {COG + "x]", COG + "z]", BIG + "y]", BIG + "z]", BRASS, COPPER, ANDESITE, WHITE, "grass_block", "oak_log", "create:shaft[axis=x]", IRON, TANK, "birch_leaves", VENT + "south]", "dirt"};
		for (int i = 0; i < many; i++) {
			all.set(random.nextInt(2 * wide) - wide, random.nextInt(wide) - wide / 2, random.nextInt(2 * wide) - wide, what[random.nextInt(what.length)]);
		}
		return rig.bright();
	}

	private static Skin tower(int from) {
		return (x, y, z, dx, dy, dz) -> {
			int least = Math.min(dx, dz);
			boolean edge = dx + dz <= 4;
			boolean window = least == 0 && (y - from) % 9 == 5 && (dx == 0 ? dz : dx) > 4 && (dx == 0 ? dz : dx) % 2 == 1;
			return of(edge ? IRON : window ? FIRE : (y - from) % 9 == 0 ? RUST : (y - from) / 9 % 2 == 0 ? COPPER : DARK);
		};
	}
}
