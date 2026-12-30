package com.overbuilt.client;

import com.overbuilt.client.Rig.Part;
import com.overbuilt.client.Rig.Skin;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.Direction.Axis;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Vector3d;

/** What all robots are made of, and all that is no robot but made of blocks as well. */
final class Robots {
	static final String ANDESITE = "create:andesite_casing";
	static final String BRASS = "create:brass_casing";
	static final String COPPER = "create:copper_casing";
	static final String GOLD = "create:brass_block";
	static final String IRON = "create:industrial_iron_block";
	static final String RUST = "create:weathered_iron_block";
	static final String DARK = "create:shadow_steel_casing";
	static final String STEEL = "polished_deepslate";
	static final String CUT = "cut_copper";
	static final String BONE = "quartz_block";
	static final String SHINY = "iron_block";
	static final String BLACK = "black_concrete";
	static final String TANK = "create:fluid_tank[bottom=false,shape=plain,top=false]";
	static final String WHITE = "smooth_quartz";
	static final String TILES = "quartz_bricks";
	static final String BLUE = "sea_lantern";
	static final String EYE = "redstone_block";
	static final String FIRE = "shroomlight";
	static final String COG = "create:cogwheel[axis=";
	static final String BIG = "create:large_cogwheel[axis=";
	static final String VENT = "create:encased_fan[facing=";
	static final String VAULT = "create:item_vault[axis=";
	static final String GIRDER = "create:metal_girder[x=false,z=false]";

	private Robots() {}

	static BlockState of(String state) {
		return state == null ? null : Rig.state(state);
	}

	static Skin all(String state) {
		return (x, y, z, dx, dy, dz) -> of(state);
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
}
