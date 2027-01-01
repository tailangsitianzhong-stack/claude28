package com.twist;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CrossCollisionBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * An old town between hills, in which nobody drives: one lane of cobbles along z between timbered houses with gables, a green with stone tables for
 * chess, a café of glass, a school of bricks, a church where the lane ends and a gate where it begins. x: across, the side with the café is above 0.
 */
final class Burg {
	private static final int QUIET = 2 | 16;
	/** Where the houses begin; above the ground floor they stand out by one. */
	static final int FRONT = 9;
	/** From z to z. */
	static final int[] CAFE = {2, 14}, LOUD = {25, 34}, SCHOOL = {16, 40};
	private final Stage stage;
	private final int x0, y0, z0;
	private ServerLevel level;
	private final Map<String, BlockState> known = new HashMap<>();
	private final List<BlockPos> joined = new ArrayList<>();
	private final List<String> things = new ArrayList<>();
	private final Random random = new Random(77);

	Burg(Stage stage, int x, int y, int z) {
		this.stage = stage;
		x0 = x;
		y0 = y;
		z0 = z;
	}

	void build() {
		stage.server(player -> {
			level = player.level();
			ground();
			hills();
			rows();
			cafe();
			school();
			green();
			ends();
			lane();
			for (BlockPos at : joined) { // panes and fences reach for each other
				BlockState is = level.getBlockState(at);
				level.setBlock(at, Block.updateFromNeighbourShapes(is, level, at), QUIET);
			}
			return null;
		});
		things.forEach(stage::say);
	}

	// ---- how one builds

	private BlockState of(String what) {
		return known.computeIfAbsent(what, k -> {
			try {
				return BlockStateParser.parseForBlock(BuiltInRegistries.BLOCK, k, false).blockState();
			} catch (CommandSyntaxException e) {
				throw new IllegalArgumentException(k, e);
			}
		});
	}

	private void set(int x, int y, int z, String what) {
		BlockPos at = new BlockPos(x0 + x, y0 + y, z0 + z);
		BlockState state = of(what);
		if (level.getBlockState(at) != state) {
			level.setBlock(at, state, QUIET);
		}
		if (state.getBlock() instanceof CrossCollisionBlock || state.getBlock() instanceof WallBlock || state.getBlock() instanceof StairBlock) {
			joined.add(at);
		}
	}

	private boolean empty(int x, int y, int z) {
		return level.getBlockState(new BlockPos(x0 + x, y0 + y, z0 + z)).isAir();
	}

	private void free(int x, int y, int z, String what) {
		if (empty(x, y, z)) {
			set(x, y, z, what);
		}
	}

	private void fill(int xa, int ya, int za, int xb, int yb, int zb, String what) {
		for (int x = Math.min(xa, xb); x <= Math.max(xa, xb); x++) {
			for (int z = Math.min(za, zb); z <= Math.max(za, zb); z++) {
				for (int y = ya; y <= yb; y++) {
					set(x, y, z, what);
				}
			}
		}
	}

	private String any(String... of) {
		return of[random.nextInt(of.length)];
	}

	/** A block of any size, with its lowest corner there. */
	private void piece(String block, double x, double y, double z, double wide, double high, double deep) {
		things.add(String.format(Locale.ROOT, "summon minecraft:block_display %.3f %.3f %.3f {block_state:\"minecraft:%s\",transformation:{translation:[0f,0f,0f],left_rotation:[0f,0f,0f,1f],scale:[%.4ff,%.4ff,%.4ff],right_rotation:[0f,0f,0f,1f]}}",
				x0 + 0.5 + x, y0 + y, z0 + 0.5 + z, block, wide, high, deep));
	}

	private void words(String what, double x, double y, double z, double yaw, double size, String colour) {
		things.add(String.format(Locale.ROOT, "summon minecraft:text_display %.3f %.3f %.3f {text:{text:\"%s\",color:\"%s\",bold:1b},background:0,Rotation:[%.1ff,0f],transformation:{translation:[0f,0f,0f],left_rotation:[0f,0f,0f,1f],scale:[%.2ff,%.2ff,%.2ff],right_rotation:[0f,0f,0f,1f]}}",
				x0 + 0.5 + x, y0 + y, z0 + 0.5 + z, what, colour, yaw, size, size, size));
	}

	// ---- the land

	private static final int SOUTH = 88, NORTH = -64;

	private void ground() {
		for (int z = NORTH; z <= SOUTH; z++) {
			for (int x = -FRONT - 14; x <= FRONT + 14; x++) {
				int a = Math.abs(x);
				String what;
				if (a <= 3) {
					int r = random.nextInt(20);
					what = r < 9 ? "cobblestone" : r < 14 ? "andesite" : r < 17 ? "stone" : r < 18 ? "mossy_cobblestone" : "gravel";
				} else if (a == 4) {
					what = "polished_deepslate";
				} else {
					what = Math.floorMod(x + 2 * z, 5) == 0 ? "polished_granite" : Math.floorMod(x + 2 * z, 5) == 3 ? "mud_bricks" : "packed_mud";
				}
				set(x, -1, z, what);
			}
		}
	}

	private static double noise(double x, double z) {
		return Math.sin(x * .043 + 1.3) * Math.cos(z * .037 + .4) + .55 * Math.sin(x * .091 + z * .067 + 2.2) + .3 * Math.cos(z * .143 - x * .121);
	}

	private void hills() {
		for (int x = -150; x <= 150; x++) {
			for (int z = -165; z <= 190; z++) {
				double dx = Math.max(0, Math.abs(x) - 52), dz = Math.max(0, z > 0 ? z - 112 : -z - 84), d = Math.hypot(dx, dz);
				int high = (int) Math.round(Math.min(1, d / 46) * (13 + 7 * noise(x, z)));
				for (int y = 0; y < high; y++) {
					set(x, y, z, y == high - 1 ? "grass_block" : "dirt");
				}
				if (d > 3 && random.nextInt(d > 30 ? 34 : 70) == 0) {
					bush(x, Math.max(0, high), z, any("oak", "birch", "oak", "spruce"));
				} else if (random.nextInt(9) == 0 && (Math.abs(x) > 24 || z > SOUTH || z < NORTH)) {
					free(x, Math.max(0, high), z, any("short_grass", "short_grass", "short_grass", "oxeye_daisy", "poppy", "cornflower"));
				}
			}
		}
	}

	private void bush(int x, int y, int z, String wood) {
		String leaves = wood + "_leaves[persistent=true]";
		if (wood.equals("spruce")) {
			fill(x, y, z, x, y + 7, z, "spruce_log");
			for (int k = 2; k <= 9; k++) {
				int r = k == 9 ? 0 : k % 2 == 0 ? 2 : 1;
				for (int a = -r; a <= r; a++) {
					for (int b = -r; b <= r; b++) {
						if (Math.abs(a) + Math.abs(b) <= r + (r > 1 ? 1 : 0)) {
							free(x + a, y + k, z + b, leaves);
						}
					}
				}
			}
			return;
		}
		int trunk = 4 + random.nextInt(2);
		fill(x, y, z, x, y + trunk, z, wood + "_log");
		crown(x, y + trunk, z, 2.6, leaves);
	}

	private void crown(int x, int y, int z, double wide, String leaves) {
		int r = (int) Math.ceil(wide);
		for (int a = -r; a <= r; a++) {
			for (int b = -r; b <= r; b++) {
				for (int k = -2; k <= r; k++) {
					double d = Math.sqrt(a * a + b * b + 1.9 * k * k) + random.nextDouble() * .7;
					if (d <= wide + .25) {
						free(x + a, y + k, z + b, leaves);
					}
				}
			}
		}
	}

	// ---- houses

	private record Dress(String wall, String beam, String base, String roof, String shutter) {
	}

	private static final Dress[] DRESSES = {
			new Dress("calcite", "stripped_dark_oak", "stone_bricks", "deepslate_tile", "dark_oak"),
			new Dress("yellow_terracotta", "stripped_spruce", "mud_bricks", "brick", "spruce"),
			new Dress("white_terracotta", "dark_oak", "cobblestone", "dark_oak", "warped"),
			new Dress("smooth_sandstone", "spruce", "bricks", "brick", "mangrove"),
			new Dress("light_blue_terracotta", "stripped_pale_oak", "tuff_bricks", "deepslate_tile", "pale_oak"),
			new Dress("pink_terracotta", "stripped_dark_oak", "stone_bricks", "mud_brick", "dark_oak"),
			new Dress("cyan_terracotta", "stripped_birch", "deepslate_bricks", "weathered_cut_copper", "birch"),
			new Dress("bone_block", "mangrove", "granite", "nether_brick", "mangrove"),
	};

	/** side: of the lane; a: how deep into the house, from its front. */
	private static int at(int side, int a) {
		return side * (FRONT + a);
	}

	private void rows() {
		int k = 0;
		for (int z = NORTH + 2; z < SOUTH - 14;) { // the side with the café
			int wide = 7 + new int[] {2, 0, 3, 1, 0, 2, 4, 1}[k % 8];
			if (z > -26 && z < 0) { // the green
				z = 15;
				continue;
			}
			if (z + wide > -26 && z < -26) {
				wide = -26 - z;
			}
			if (z < LOUD[0] && z + wide > LOUD[0] - 6) {
				wide = LOUD[0] - z;
			}
			if (z == LOUD[0]) {
				wide = LOUD[1] - LOUD[0] + 1;
			}
			house(1, z, z + wide - 1, 12, z == LOUD[0] ? 1 : 1 + (k * 5 + 1) % 3, DRESSES[z == LOUD[0] ? 0 : k % 8 == 0 ? 5 : k % 8], z == LOUD[0] || k % 3 != 1, z == LOUD[0]);
			z += wide;
			k++;
		}
		for (int z = NORTH + 2; z < SOUTH - 14;) { // the side with the school
			int wide = 7 + new int[] {1, 3, 0, 2, 2, 0, 1, 4}[k % 8];
			if (z >= SCHOOL[0] && z <= SCHOOL[1]) {
				z = SCHOOL[1] + 1;
				continue;
			}
			if (z < SCHOOL[0] && z + wide > SCHOOL[0] - 6) {
				wide = SCHOOL[0] - z;
			}
			house(-1, z, z + wide - 1, 12, 1 + (k * 7 + 2) % 3, DRESSES[(k * 3 + 1) % 8], k % 3 != 0, false);
			z += wide;
			k++;
		}
		for (int side = -1; side <= 1; side += 2) { // roofs behind the roofs
			for (int z = NORTH; z < SOUTH - 10;) {
				int wide = 8 + random.nextInt(5);
				simple(side, z, z + wide - 1, 27, 9, 2 + random.nextInt(3), DRESSES[random.nextInt(8)], random.nextBoolean());
				z += wide + random.nextInt(4);
			}
		}
	}

	private void house(int side, int za, int zb, int deep, int floors, Dress d, boolean gable, boolean loud) {
		String in = side > 0 ? "west" : "east", back = side > 0 ? "east" : "west";
		int top = 4 + 4 * floors, n = zb - za;
		for (int z = za; z <= zb; z++) {
			int w = z - za;
			boolean end = w == 0 || w == n;
			for (int a = 0; a <= deep; a++) {
				boolean rim = end || a == deep;
				for (int y = 0; y < 4; y++) { // of stone
					int x = at(side, a);
					if (a == 0) {
						boolean door = Math.abs(w - n / 2) < 1, pane = !end && !door && w % 4 != 0 && y > 0 && y < 3;
						set(x, y, z, y == 3 ? d.beam + "_log[axis=z]" : door && y < 2 ? d.shutter + "_door[facing=" + back + ",half=" + (y == 0 ? "lower" : "upper") + "]" : pane ? "glass_pane" : d.base);
					} else {
						set(x, y, z, rim ? d.base : y == 3 ? "spruce_planks" : a == 3 && y < 3 ? any("bookshelf", "spruce_planks", "barrel", "spruce_planks") : "air");
					}
				}
				for (int y = 4; y < top; y++) {
					int s = (y - 4) % 4;
					set(at(side, a), y, z, rim ? s == 3 ? d.beam + "_log[axis=" + (a == deep ? "z" : "x") + "]" : a % 4 == 0 && w % n == 0 || a == deep && w % 4 == 0 ? d.beam + "_log" : d.wall : s == 3 ? "spruce_planks" : a == 2 && !loud ? "brown_wool" : "air");
				}
			}
			for (int y = 4; y < top; y++) { // the front that stands out
				int s = (y - 4) % 4, x = at(side, -1);
				boolean post = end || w % 3 == 0;
				boolean pane = !post && (s == 1 || s == 2) && (w / 3 + (y - 4) / 4 + za) % 4 != 3;
				if (loud && y < 8 && w >= 3 && w <= 6 && s < 3) { // it stands open
					set(x, y, z, "air");
				} else {
					set(x, y, z, s == 3 ? d.beam + "_log[axis=z]" : post ? d.beam + "_log" : pane ? "glass_pane" : d.wall);
				}
				if (end) {
					set(at(side, 0), y, z, s == 3 ? d.beam + "_log[axis=x]" : d.wall);
				}
				if (pane && s == 1 && !loud && (w / 3 + za) % 2 == 0) { // flowers before it
					free(at(side, -2), y - 1, z, d.shutter + "_trapdoor[half=top,facing=" + in + "]");
					free(at(side, -2), y, z, any("potted_red_tulip", "potted_azalea_bush", "potted_allium", "potted_pink_tulip", "potted_fern", "potted_oxeye_daisy"));
				}
			}
			if (w % 3 == 0 || end) { // what carries it
				set(at(side, -1), 3, z, d.beam + "_log[axis=x]");
			}
		}
		for (int z = za; z <= zb; z++) {
			if (empty(at(side, -1), 3, z)) {
				set(at(side, -1), 3, z, (d.beam.contains("oak") ? "dark_oak" : "spruce") + "_slab[type=top]");
			}
		}
		if (loud) {
			room(side, za, zb);
			for (int z = za + 2; z < zb; z += 2) {
				set(at(side, 1), 6, z, "light[level=15]");
			}
		}
		roof(side, za, zb, -1, deep, top, d, gable);
		if (!loud) { // what stands before the house, close to the wall
			for (int z = za + 1; z < zb; z++) {
				if (Math.abs(z - za - n / 2) > 1 && random.nextInt(4) == 0) {
					String what = any("barrel", "potted_fern", "composter", "flowering_azalea", "azalea", "hay_block", "potted_poppy", "spruce_stairs[facing=" + back + "]");
					set(at(side, -1), 0, z, what);
				}
			}
			if (za % 2 == 0) {
				set(at(side, -1), 2, za + n / 2 + 1, "lantern[hanging=true]");
			}
		}
	}

	private void roof(int side, int za, int zb, int front, int deep, int top, Dress d, boolean gable) {
		String slab = d.roof + "_slab", stairs = d.roof + "_stairs";
		if (gable) { // the ridge goes away from the lane
			int wide = zb - za + 3;
			for (int i = 0; i < (wide + 1) / 2; i++) {
				int z1 = za - 1 + i, z2 = zb + 1 - i, y = top - 1 + i;
				for (int a = front - 1; a <= deep + 1; a++) {
					int x = at(side, a);
					if (z1 == z2) {
						free(x, y, z1, slab);
						break_(x, y - 1, z1, d, a, front, deep);
						continue;
					}
					over(x, y, z1, stairs + "[facing=south]");
					over(x, y, z2, stairs + "[facing=north]");
				}
				for (int z = z1 + 1; z < z2; z++) { // the gable itself
					boolean post = z == (za + zb) / 2 || z == (za + zb + 1) / 2, window = i == 2 && Math.abs(2 * z - za - zb) <= 1;
					for (int a : new int[] {front, deep}) {
						free(at(side, a), y, z, window ? "glass" : post || (z - z1) == 1 || z2 - z == 1 ? d.beam + "_log" : d.wall);
					}
				}
			}
			for (int a = front - 1; a <= deep + 1; a++) {
				if (wide % 2 == 1) {
					free(at(side, a), top - 1 + wide / 2, (za + zb) / 2, slab);
				}
			}
		} else { // the eaves go along the lane
			int wide = deep - front + 3;
			String up = side > 0 ? "east" : "west", down = side > 0 ? "west" : "east";
			for (int i = 0; i < (wide + 1) / 2; i++) {
				int a1 = front - 1 + i, a2 = deep + 1 - i, y = top - 1 + i;
				for (int z = za; z <= zb; z++) {
					if (a1 == a2) {
						free(at(side, a1), y, z, slab);
						continue;
					}
					over(at(side, a1), y, z, stairs + "[facing=" + up + "]");
					over(at(side, a2), y, z, stairs + "[facing=" + down + "]");
				}
				for (int a = a1 + 1; a < a2; a++) {
					free(at(side, a), y, za, d.wall);
					free(at(side, a), y, zb, d.wall);
				}
			}
			for (int z = za + 2; z < zb - 1; z += 4) { // windows in the roof
				int y = top + 1;
				fill(at(side, front + 1), y, z - 1, at(side, front + 3), y + 1, z + 1, d.wall);
				set(at(side, front + 1), y, z, "glass");
				set(at(side, front + 1), y + 1, z, "glass");
				for (int a = front; a <= front + 4; a++) {
					set(at(side, a), y + 2, z - 1, stairs + "[facing=south]");
					set(at(side, a), y + 2, z + 1, stairs + "[facing=north]");
					set(at(side, a), y + 3, z, slab);
					free(at(side, a), y + 2, z, d.wall);
				}
				z += 1;
			}
		}
		int a = 4 + random.nextInt(4), z = za + 2, y = top + 1;
		fill(at(side, a), y, z, at(side, a), y + 5, z, "bricks");
		set(at(side, a), y + 6, z, "campfire");
	}

	private void break_(int x, int y, int z, Dress d, int a, int front, int deep) {
		if (a == front || a == deep) {
			free(x, y, z, d.beam + "_log");
		}
	}

	/** A roof lies over the wall of its neighbour, not in it. */
	private void over(int x, int y, int z, String what) {
		free(x, y, z, what);
	}

	/** Far off: only what one sees of it above the others. */
	private void simple(int side, int za, int zb, int near, int deep, int floors, Dress d, boolean gable) {
		int top = 4 * floors;
		for (int z = za; z <= zb; z++) {
			for (int a = 0; a <= deep; a++) {
				if (a == 0 || a == deep || z == za || z == zb) {
					for (int y = 0; y < top; y++) {
						boolean pane = y % 4 % 3 != 0 && Math.floorMod(a + z, 3) == 1;
						free(side * (near + a), y, z, y % 4 == 3 ? d.beam + "_log[axis=" + (a == 0 || a == deep ? "z" : "x") + "]" : pane ? "gray_stained_glass" : d.wall);
					}
				}
			}
		}
		roof(side, za, zb, near - FRONT, near - FRONT + deep, top, d, gable);
	}

	/** Upstairs, where somebody is far too loud: it is lit, and there are the boards of his games. */
	private void room(int side, int za, int zb) {
		fill(at(side, 0), 4, za + 1, at(side, 9), 6, zb - 1, "air");
		fill(at(side, -1), 3, za + 1, at(side, 9), 3, zb - 1, "stripped_spruce_log[axis=x]");
		fill(at(side, 6), 4, za + 1, at(side, 6), 6, zb - 1, "red_terracotta");
		for (int z = za + 1; z < zb; z++) {
			if (z % 3 == 0) {
				set(at(side, 5), 4, z, "bookshelf");
			}
		}
		for (int i = 0; i < 64; i++) { // on the wall
			piece((i / 8 + i) % 2 == 0 ? "white_concrete" : "green_terracotta", side * (FRONT + 5.44), 4.75 + .2 * (i / 8), (za + zb) / 2.0 - .8 + .2 * (i % 8), .03, .2, .2);
		}
		set(at(side, 1), 6, za + 1, "lantern[hanging=true]");
		set(at(side, 1), 6, zb - 1, "lantern[hanging=true]");
		set(at(side, 4), 6, za + 4, "sea_lantern");
		for (int z = za + 3; z <= za + 6; z++) { // a rail, and nothing behind which he could hide
			set(at(side, -2), 3, z, "spruce_slab[type=top]");
			set(at(side, -2), 4, z, "dark_oak_slab");
		}
	}

	// ---- the café

	private void cafe() {
		int za = CAFE[0], zb = CAFE[1], deep = 13;
		for (int z = za; z <= zb; z++) {
			for (int a = 0; a <= deep; a++) {
				int x = at(1, a);
				boolean rim = a == 0 || a == deep || z == za || z == zb;
				set(x, -1, z, (a + z & 1) == 0 ? "white_concrete" : "lime_terracotta");
				for (int y = 0; y < 5; y++) {
					boolean post = a == 0 ? (z - za) % 4 == 0 : (z == za || z == zb) && a % 4 == 1;
					String what = "air";
					if (a == deep) {
						what = (y + z & 1) == 0 ? "white_concrete" : "lime_concrete_powder";
					} else if (rim) {
						what = post ? "black_concrete" : a == 0 && z - za > 8 && z - za < 12 && z - za != 9 && y < 3 ? "air" : "glass";
					}
					set(x, y, z, what);
				}
				set(x, 5, z, rim ? "black_concrete" : "smooth_quartz");
				if (rim) {
					set(x, 6, z, a == 0 || a == deep ? "flowering_azalea_leaves[persistent=true]" : "azalea_leaves[persistent=true]");
				}
			}
		}
		for (int z = za + 1; z < zb; z++) { // a roof before the door
			set(at(1, -1), 4, z, "dark_oak_slab[type=top]");
		}
		words("CAFE", FRONT - 1.53, 4.55, (za + zb) / 2.0, 90, 2.3, "#f4f1e6");
		for (int a = 3; a < deep - 1; a += 3) {
			for (int z = za + 2; z < zb; z += 4) {
				set(at(1, a), 4, z, "iron_chain");
				set(at(1, a), 3, z, "lantern[hanging=true]");
			}
		}
		for (int[] l : new int[][] {{2, 3}, {5, 6}, {8, 6}, {3, 9}, {9, 3}, {9, 9}}) {
			set(at(1, l[0]), 3, za + l[1], "light[level=15]");
		}
		// where the coffee is made
		fill(at(1, 4), 0, zb - 1, at(1, 11), 0, zb - 1, "air");
		for (int a = 6; a <= 11; a++) {
			set(at(1, a), 0, zb - 2, "dark_oak_planks");
			set(at(1, a), 1, zb - 2, a == 8 ? "potted_azalea_bush" : a == 10 ? "cake" : "smooth_stone_slab");
			set(at(1, a), 2, zb - 1 + 0, a % 2 == 0 ? "flower_pot" : "air");
		}
		piece("iron_block", at(1, 6) - .4, 1.5, zb - 2.35, 1.1, .62, .6);
		piece("black_concrete", at(1, 6) - .3, 1.62, zb - 2.42, .9, .2, .1);
		for (int[] t : new int[][] {{2, za + 2}, {10, za + 2}, {2, zb - 3}}) { // for the others
			table(at(1, t[0]), t[1], "spruce");
		}
		table(at(1, 5), za + 6, "dark_oak"); // his
		set(at(1, 11), 0, za + 1, "flowering_azalea");
		set(at(1, 1), 0, zb - 1, "azalea");
	}

	private void table(int x, int z, String wood) {
		set(x, 0, z, wood + "_fence");
		set(x, 1, z, wood + "_pressure_plate");
		set(x + 1, 0, z, wood + "_stairs[facing=east]");
		set(x - 1, 0, z, wood + "_stairs[facing=west]");
	}

	// ---- the school

	private void school() {
		int za = SCHOOL[0], zb = SCHOOL[1], deep = 15;
		for (int z = za; z <= zb; z++) {
			for (int a = 0; a <= deep; a++) {
				int x = at(-1, a), w = z - za;
				boolean face = a == 0 || a == deep, end = z == za || z == zb;
				for (int y = 0; y < 10; y++) {
					int s = y % 5;
					boolean pane = s >= 1 && s <= 3 && (face ? w % 5 != 0 : a % 5 != 0);
					if (face || end) {
						set(x, y, z, s == 4 ? "smooth_sandstone" : pane ? (w % 5 == 3 && face ? "glass" : "glass") : s == 0 || y > 4 ? "bricks" : "bricks");
					} else {
						set(x, y, z, s == 4 ? "smooth_quartz" : y > 4 && a == 2 ? "light_gray_concrete" : "air");
					}
				}
				set(x, 10, z, face || end ? "smooth_sandstone" : "deepslate_tiles");
				if (face || end) {
					set(x, 11, z, "sandstone_wall");
				}
				if (!face && !end) {
					set(x, -1, z, "gray_wool");
				}
			}
		}
		// the room with the board: from z 21 to 35
		int near = at(-1, 1), far = at(-1, deep - 2);
		for (int z = 20; z <= 36; z++) {
			for (int y = 0; y < 4; y++) {
				set(far, y, z, "white_concrete");
				if (z == 20 || z == 36) {
					fill(near, y, z, far, y, z, "white_concrete");
				}
			}
		}
		for (int a = 3; a < deep - 3; a += 4) {
			for (int z = 23; z <= 34; z += 5) {
				set(at(-1, a), 4, z, "sea_lantern");
				set(at(-1, a), 3, z, "light[level=13]");
			}
		}
		double wall = far + .5; // the board hangs on it, as in the photograph
		piece("gray_concrete", wall + .02, 1.34, BOARD - 1.3, .05, 1.95, 4.0);
		piece("smooth_quartz", wall + .01, 1.22, BOARD - 1.4, .2, .1, 4.2);
		piece("smooth_quartz", wall + .01, 3.29, BOARD - 1.4, .09, .09, 4.2);
		piece("smooth_quartz", wall + .01, 1.3, BOARD - 1.4, .09, 2.0, .09);
		piece("smooth_quartz", wall + .01, 1.3, BOARD + 2.72, .09, 2.0, .09);
		for (int i = 0; i <= 11; i++) { // squared, where he stood
			piece("light_gray_concrete", wall + .071, 1.34 + .177 * i, BOARD - 1.25, .004, .008, 1.95);
			piece("light_gray_concrete", wall + .071, 1.34, BOARD - 1.25 + .177 * i, .004, 1.95, .008);
		}
		for (double z : new double[] {-1.2, .3, 2.0}) {
			piece("gray_concrete", wall + .01, 1.05, BOARD + z, .1, .18, .06);
		}
		piece("light_gray_concrete", wall + .01, 0, BOARD - 8, .04, .13, 15); // along the floor
		piece("gray_concrete", wall + .01, .5, BOARD - 2.2, .03, .34, .36);
		piece("white_concrete", wall + .01, .5, BOARD - 1.7, .04, .14, .12);
		for (int a : new int[] {3, 6}) { // desks at the sides; the middle is where he comes in
			for (int z : new int[] {22, 24, 32, 34}) {
				int x = at(-1, a);
				piece("birch_planks", x - .3, .72, z - .6, .7, .07, 1.2);
				for (int i = 0; i < 4; i++) {
					piece("iron_block", x - .26 + .58 * (i % 2), 0, z - .55 + 1.05 * (i / 2), .05, .72, .05);
				}
				set(x + 1, 0, z, "birch_stairs[facing=east]");
			}
		}
		// above the door
		set(at(-1, 0), 0, za + 2, "spruce_door[facing=west,half=lower]");
		set(at(-1, 0), 1, za + 2, "spruce_door[facing=west,half=upper]");
	}

	/** The middle of the blackboard along z, and where its wall is. */
	static final double BOARD = 28;
	static final double WALL = -(FRONT + 13) + .5;

	// ---- the green

	/** The stone tables: x, z. The first is that of the man in the suit. */
	static final int[][] TABLES = {{12, -13}, {17, -19}, {18, -6}};

	private void green() {
		for (int x = 5; x <= 34; x++) {
			for (int z = -25; z <= 1; z++) {
				boolean path = Math.abs(z + 13) <= 2 || x == 5 || z == -25 || Math.hypot(x - 24, z + 13) < 6 || z >= 0 || Math.abs(x - 17.5) < 2 && z > -22 && z < -4;
				set(x, -1, z, path ? any("packed_mud", "packed_mud", "coarse_dirt", "gravel") : "grass_block");
				if (!path && random.nextInt(4) == 0) {
					free(x, 0, z, any("short_grass", "short_grass", "pink_petals[flower_amount=3]", "pink_petals[flower_amount=4]", "dandelion", "wildflowers[flower_amount=3]"));
				}
			}
		}
		for (int[] t : TABLES) {
			set(t[0], 0, t[1], "polished_tuff_wall");
			piece("smooth_stone", t[0] - .62, .86, t[1] - .62, 1.24, .1, 1.24);
			piece("dark_oak_planks", t[0] - .47, .955, t[1] - .47, .94, .025, .94);
			for (int i = 0; i < 64; i++) {
				piece((i / 8 + i) % 2 == 0 ? "smooth_sandstone" : "brown_terracotta", t[0] - .44 + .11 * (i / 8), .97, t[1] - .44 + .11 * (i % 8), .11, .02, .11);
			}
			for (int s = -1; s <= 1; s += 2) {
				set(t[0] + 2 * s, 0, t[1], "stone_slab"); // where they sit: one thing for each
				set(t[0] + 2 * s, 0, t[1], "air");
				piece("smooth_stone", t[0] + s * 1.15 - .28, 0, t[1] - .28, .56, .5, .56);
			}
		}
		for (int[] t : new int[][] {{9, -22}, {10, -3}, {22, -23}, {14, -24}, {30, -20}, {31, -5}, {23, -2}, {15, -1}}) {
			cherry(t[0], t[1]);
		}
		// a fountain
		for (int a = -3; a <= 3; a++) {
			for (int b = -3; b <= 3; b++) {
				double d = Math.hypot(a, b);
				if (d < 3.4) {
					set(24 + a, 0, -13 + b, d > 2.4 ? "stone_bricks" : "water");
					set(24 + a, -1, -13 + b, "stone_bricks");
				}
			}
		}
		fill(24, 0, -13, 24, 2, -13, "stone_brick_wall");
		set(24, 3, -13, "stone_brick_slab");
		for (int z = -24; z <= 1; z++) {
			if (Math.abs(z + 13) > 2) {
				set(34, 0, z, "azalea_leaves[persistent=true]");
				set(34, 1, z, random.nextInt(3) == 0 ? "flowering_azalea_leaves[persistent=true]" : "azalea_leaves[persistent=true]");
			}
		}
		for (int z : new int[] {-20, -17, -9, -6}) {
			set(7, 0, z, "spruce_stairs[facing=" + (z % 2 == 0 ? "east" : "east") + "]");
		}
	}

	private void cherry(int x, int z) {
		int high = 4 + random.nextInt(2);
		fill(x, 0, z, x, high, z, "cherry_log");
		int s = random.nextBoolean() ? 1 : -1;
		set(x + s, high - 1, z, "cherry_log[axis=x]");
		set(x + 2 * s, high, z, "cherry_log");
		crown(x + 2 * s, high + 2, z, 2.7, "cherry_leaves[persistent=true]");
		crown(x - s, high + 2, z + 1, 2.9, "cherry_leaves[persistent=true]");
	}

	// ---- where the lane begins and ends

	private void ends() {
		// the church
		int z = SOUTH - 8;
		for (int x = -7; x <= 7; x++) {
			for (int b = 0; b <= 24; b++) {
				boolean rim = Math.abs(x) == 7 || b == 0 || b == 24;
				for (int y = 0; y < 13; y++) {
					if (rim) {
						boolean pane = b > 0 && b % 5 > 2 && y > 3 && y < 10;
						set(x, y, z + b, pane ? "blue_stained_glass" : any("stone_bricks", "stone_bricks", "andesite", "polished_andesite"));
					}
				}
			}
		}
		for (int i = 0; i <= 8; i++) {
			for (int b = -1; b <= 25; b++) {
				set(-8 + i, 12 + i, z + b, i == 8 ? "deepslate_tile_slab" : "deepslate_tile_stairs[facing=east]");
				set(8 - i, 12 + i, z + b, i == 8 ? "deepslate_tile_slab" : "deepslate_tile_stairs[facing=west]");
			}
			for (int x = -7 + i; x <= 7 - i; x++) {
				free(x, 12 + i, z + 1, "stone_bricks");
			}
		}
		for (int x = -4; x <= 4; x++) { // the tower before it
			for (int b = -6; b <= 2; b++) {
				boolean rim = Math.abs(x) == 4 || b == -6 || b == 2, corner = Math.abs(x) == 4 && (b == -6 || b == 2);
				for (int y = 0; y < 30; y++) {
					if (rim) {
						boolean arch = b == -6 && Math.abs(x) <= 1 && y < 4, bell = y > 24 && y < 29 && !corner && (Math.abs(x) <= 2 || b > -5 && b < 1) && (Math.abs(x) == 4 || Math.abs(x) <= 2);
						set(x, y, z + b, arch ? "dark_oak_planks" : bell ? "air" : corner || y % 10 == 9 ? "chiseled_tuff_bricks" : any("stone_bricks", "stone_bricks", "andesite", "tuff_bricks"));
					}
				}
			}
		}
		for (int i = 0; i < 16; i++) { // it points at the sky
			double r = 5.4 * (1 - i / 16.0);
			for (int x = -5; x <= 5; x++) {
				for (int b = -5; b <= 5; b++) {
					if (Math.max(Math.abs(x), Math.abs(b)) <= r) {
						set(x, 30 + i, z - 2 + b, "oxidized_cut_copper");
					}
				}
			}
		}
		set(0, 46, z - 2, "lightning_rod");
		for (int x = -2; x <= 2; x++) { // the clock
			for (int y = -2; y <= 2; y++) {
				if (Math.abs(x) + Math.abs(y) < 4) {
					set(x, 19 + y, z - 7, "calcite");
				}
			}
		}
		piece("black_concrete", -.12, 19.4, z - 7.56, .24, 1.9, .05);
		piece("black_concrete", -.1, 19.4, z - 7.56, 1.4, .24, .05);
		// the gate
		for (int x = -8; x <= 8; x++) {
			for (int b = 0; b < 4; b++) {
				for (int y = 0; y < 13; y++) {
					boolean through = Math.abs(x) <= 3 && y < 7 - Math.max(0, Math.abs(x) - 1);
					if (!through) {
						set(x, y, NORTH - 3 + b, any("stone_bricks", "cobblestone", "stone_bricks", "mossy_stone_bricks"));
					}
				}
				if (x % 2 == 0) {
					set(x, 13, NORTH - 3 + b, "stone_bricks");
				}
			}
		}
		for (int side = -1; side <= 1; side += 2) {
			for (int a = -2; a <= 2; a++) {
				for (int b = -2; b <= 2; b++) {
					if (Math.hypot(a, b) < 2.6) {
						for (int y = 0; y < 17; y++) {
							set(side * 9 + a, y, NORTH - 2 + b, any("stone_bricks", "cobblestone", "stone_bricks", "andesite"));
						}
						for (int i = 0; i < 4; i++) {
							if (Math.hypot(a, b) < 2.9 - .8 * i) {
								set(side * 9 + a, 17 + i, NORTH - 2 + b, "bricks");
							}
						}
					}
				}
			}
		}
	}

	/** Lamps at the gutter: side, z; tools/chess.py knows them too. */
	static final int[][] LAMPS = {{-1, -50}, {1, -42}, {-1, -32}, {1, -27}, {-1, -14}, {-1, 2}, {1, 16}, {-1, 13}, {1, 42}, {-1, 44}, {1, 56}, {-1, 60}, {1, 70}};
	/** Stalls of the market, all on the side of the school: z from, z to. */
	static final int[][] STALLS = {{-28, -24}, {-20, -16}, {-11, -7}, {5, 9}, {48, 52}};

	private void lane() {
		for (int[] l : LAMPS) {
			set(l[0] * 4, 0, l[1], "stone_brick_wall");
			set(l[0] * 4, 1, l[1], "dark_oak_fence");
			set(l[0] * 4, 2, l[1], "dark_oak_fence");
			set(l[0] * 4, 3, l[1], "lantern");
		}
		for (int z : new int[] {-46, -30, 17, 38, 54, 66}) { // from house to house
			for (int x = -7; x <= 7; x++) {
				int low = Math.abs(x) > 5 ? 8 : 8;
				free(x, low, z, "iron_chain[axis=x]");
				if (x % 3 == 0) {
					free(x, low - 1, z, "lantern[hanging=true]");
				}
			}
		}
		String[] cloths = {"red", "green", "orange", "light_blue", "yellow"};
		for (int k = 0; k < STALLS.length; k++) {
			int za = STALLS[k][0], zb = STALLS[k][1];
			for (int z = za; z <= zb; z++) {
				if (z == za || z == zb) {
					fill(-5, 0, z, -5, 2, z, "spruce_fence");
					fill(-7, 0, z, -7, 2, z, "spruce_fence");
				} else {
					set(-5, 0, z, "spruce_slab[type=top]");
					set(-5, 1, z, switch (k) {
						case 0 -> any("potted_red_tulip", "potted_blue_orchid", "potted_allium", "potted_azalea_bush");
						case 1 -> any("melon", "pumpkin", "hay_block");
						case 2 -> any("cake", "flower_pot", "candle[candles=3]");
						case 3 -> any("potted_poppy", "potted_cornflower", "potted_pink_tulip");
						default -> any("melon", "pumpkin", "barrel");
					});
				}
				for (int x = -7; x <= -5; x++) {
					set(x, 3, z, (z - za) % 2 == 0 ? cloths[k] + "_wool" : "white_wool");
				}
			}
		}
		for (int z : new int[] {-40, 46, 62}) { // green along the lane
			for (int side = -1; side <= 1; side += 2) {
				set(side * 5, -1, z, "grass_block");
				fill(side * 5, 0, z, side * 5, 4, z, "cherry_log");
				crown(side * 5, 6, z, 2.5, "cherry_leaves[persistent=true]");
			}
		}
	}
}
