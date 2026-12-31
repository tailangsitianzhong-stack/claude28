package com.twist;

import java.util.List;
import java.util.Locale;
import java.util.Random;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;

/**
 * A town of today: a road along z with walks on both sides, two crossings, shops, houses and towers, and a square without cars where the road ends;
 * above it, out of sight, a classroom and a hall. All blocks of the game; cars and words are displays of the game.
 */
final class City {
	/** How far above the town the two rooms are. */
	static final int UP = 170;
	private static final int QUIET = 2 | 16;
	private final Stage stage;
	private final int x0, y0, z0;
	private ServerLevel level;
	private final java.util.List<String> things = new java.util.ArrayList<>();

	City(Stage stage, int x, int y, int z) {
		this.stage = stage;
		x0 = x;
		y0 = y;
		z0 = z;
	}

	void build() {
		stage.server(player -> {
			level = player.level();
			ground();
			houses();
			street();
			classroom();
			press();
			return null;
		});
		things.forEach(stage::say);
	}

	private static Block of(String name) {
		return BuiltInRegistries.BLOCK.getValue(Identifier.withDefaultNamespace(name));
	}

	private void set(int x, int y, int z, BlockState what) {
		BlockPos at = new BlockPos(x0 + x, y0 + y, z0 + z);
		if (level.getBlockState(at) != what) {
			level.setBlock(at, what, QUIET);
		}
	}

	private void set(int x, int y, int z, Block what) {
		set(x, y, z, what.defaultBlockState());
	}

	private void fill(int xa, int ya, int za, int xb, int yb, int zb, Block what) {
		for (int x = xa; x <= xb; x++) {
			for (int z = za; z <= zb; z++) {
				for (int y = ya; y <= yb; y++) {
					set(x, y, z, what);
				}
			}
		}
	}

	/** A block of any size, with its lowest corner there. */
	private String tag = "";

	private void piece(String block, double x, double y, double z, double wide, double high, double deep) {
		things.add(String.format(Locale.ROOT, "summon minecraft:block_display %.3f %.3f %.3f {%sblock_state:\"minecraft:%s\",transformation:{translation:[0f,0f,0f],left_rotation:[0f,0f,0f,1f],scale:[%.3ff,%.3ff,%.3ff],right_rotation:[0f,0f,0f,1f]}}",
				x0 + 0.5 + x, y0 + y, z0 + 0.5 + z, tag, block, wide, high, deep));
	}

	/** Words in the air; yaw: whom they face. */
	private void words(String what, double x, double y, double z, double yaw, double size, String colour) {
		things.add(String.format(Locale.ROOT, "summon minecraft:text_display %.3f %.3f %.3f {text:{text:\"%s\",color:\"%s\",bold:1b},background:0,brightness:{sky:15,block:15},Rotation:[%.1ff,0f],transformation:{translation:[0f,0f,0f],left_rotation:[0f,0f,0f,1f],scale:[%.2ff,%.2ff,%.2ff],right_rotation:[0f,0f,0f,1f]}}",
				x0 + 0.5 + x, y0 + y, z0 + 0.5 + z, what, colour, yaw, size, size, size));
	}

	/** The square: no road, no kerb. */
	private static boolean square(int x, int z) {
		return z >= 19 && z <= 47 && Math.abs(x) <= 23;
	}

	private static boolean road(int x, int z) {
		return Math.abs(x) <= 4 && z < 19 || z >= -34 && z <= -26 || z >= 8 && z <= 16;
	}

	private void ground() {
		for (int x = -58; x <= 58; x++) {
			for (int z = -124; z <= 60; z++) {
				boolean town = Math.abs(x) <= 44 && z >= -112 && z <= 50;
				for (int y = -3; y < 60; y++) {
					Block what;
					if (y >= 0) {
						what = Blocks.AIR;
					} else if (y < -1) {
						what = Blocks.STONE;
					} else if (!town) {
						what = Blocks.GRASS_BLOCK;
					} else if (square(x, z)) {
						what = Math.floorMod(x, 6) == 0 || Math.floorMod(z - 33, 6) == 0 ? Blocks.SMOOTH_STONE : Math.floorMod(Math.floorDiv(x, 6) + Math.floorDiv(z - 33, 6), 2) == 0 ? Blocks.POLISHED_DIORITE : Blocks.POLISHED_ANDESITE;
					} else if (road(x, z)) {
						boolean across = Math.abs(x) <= 4 && (z == -36 || z == -24 || z == -37 || z == -23 || z == 6 || z == 5);
						boolean middle = Math.abs(x) <= 4 && (z >= -34 && z <= -26 || z >= 8 && z <= 16);
						boolean line = !middle && !across && (Math.abs(x) <= 4 ? x == 0 && Math.floorMod(z, 6) < 3 && z != 7 && z != 17 : (z == -30 || z == 12) && Math.floorMod(x, 6) < 3 && Math.abs(x) > 9);
						what = across && Math.floorMod(x, 2) == 0 || line ? of("white_concrete") : of("gray_concrete");
					} else {
						boolean edge = Math.abs(x) == 5 || Math.abs(x) > 4 && (z == -35 || z == -25 || z == 7 || z == 17);
						what = edge ? Blocks.SMOOTH_STONE : Math.floorMod(x + z, 2) == 0 ? Blocks.POLISHED_ANDESITE : Blocks.ANDESITE;
					}
					set(x, y, z, what);
				}
			}
		}
		for (int side = -1; side <= 1; side += 2) { // stripes over the crossing street
			for (int z = 8; z <= 16; z += 2) {
				set(side * 6, -1, z, of("white_concrete"));
				set(side * 7, -1, z, of("white_concrete"));
			}
			for (int z = -34; z <= -26; z += 2) {
				set(side * 6, -1, z, of("white_concrete"));
				set(side * 7, -1, z, of("white_concrete"));
			}
		}
	}

	private record Look(Block wall, Block trim, Block glass, Block behind, int bay, boolean tower) {
	}

	private static final Look[] LOOKS = {
			new Look(of("white_concrete"), of("light_gray_concrete"), of("light_blue_stained_glass"), of("light_blue_concrete"), 5, true),
			new Look(Blocks.BRICKS, Blocks.SMOOTH_STONE, Blocks.GLASS, of("light_gray_concrete"), 3, false),
			new Look(of("light_gray_concrete"), of("white_concrete"), of("gray_stained_glass"), of("cyan_terracotta"), 4, false),
			new Look(of("yellow_terracotta"), of("white_concrete"), Blocks.GLASS, of("light_blue_terracotta"), 3, false),
			new Look(of("gray_concrete"), of("black_concrete"), of("cyan_stained_glass"), of("cyan_concrete"), 5, true),
			new Look(of("white_terracotta"), of("brown_concrete"), Blocks.GLASS, of("light_gray_concrete"), 3, false),
			new Look(Blocks.TERRACOTTA, Blocks.SMOOTH_SANDSTONE, of("light_gray_stained_glass"), of("gray_concrete"), 4, false),
			new Look(Blocks.QUARTZ_BLOCK, of("gray_concrete"), of("blue_stained_glass"), of("blue_concrete"), 6, true),
	};
	private static final String[] SHOPS = {"COFFEE", "PIZZA", "BOOKS", "GAMES", "BURGER", "SHOES", "FLOWERS", "PHONES", "SUSHI", "MUSIC", "BAKERY", "TOYS", "GYM", "CINEMA", "SALON", "MARKET"};
	private static final String[] GLOWS = {"#ffffff", "#ffe066", "#7be0ff", "#ff8fb8", "#a6ff8f"};
	private static final Block[] CLOTHS = {of("red_wool"), of("blue_wool"), of("green_wool"), of("orange_wool"), of("purple_wool"), of("cyan_wool")};
	private static final Block[] SIGNS = {of("black_concrete"), of("red_concrete"), of("blue_concrete"), of("green_concrete"), of("purple_concrete"), of("brown_concrete")};

	private void houses() {
		int[][] lots = {{-108, -96}, {-95, -82}, {-81, -68}, {-67, -54}, {-53, -39}, {-21, -9}, {-8, 3}, {21, 33}, {34, 46}};
		Random random = new Random(5);
		int k = 0;
		for (int side = -1; side <= 1; side += 2) {
			for (int i = 0; i < lots.length; i++, k++) {
				Look look = LOOKS[(k * 3 + (side > 0 ? 2 : 0)) % LOOKS.length];
				int high = (look.tower ? 22 : 12) + random.nextInt(4) * 4;
				if (lots[i][0] > 20) { // around the square
					house(side, 24, 40, lots[i][0], lots[i][1], 20 + random.nextInt(4) * 4, look, k, true);
					continue;
				}
				house(side, 9, 22, lots[i][0], lots[i][1], high, look, k, true);
				house(side, 25, 40, lots[i][0], lots[i][1], 28 + random.nextInt(6) * 4, LOOKS[new int[] {0, 4, 7, 2}[(k + i) % 4]], k, false); // towers behind them
			}
		}
		for (int i = 0; i < 3; i++) { // and where the road ends
			end(-13 + i * 9, -5 + i * 9, -122, -113, true, new int[] {38, 52, 32}[i], LOOKS[new int[] {4, 0, 7}[i]]);
		}
		for (int i = 0; i < 5; i++) { // and behind the square
			end(-22 + i * 9, -14 + i * 9, 48, 57, false, new int[] {24, 36, 20, 44, 28}[i], LOOKS[new int[] {1, 7, 3, 4, 6}[i]]);
		}
	}

	private void end(int xa, int xb, int za, int zb, boolean ahead, int high, Look look) {
		int face = ahead ? zb : za, in = ahead ? -1 : 1;
		for (int x = xa; x <= xb; x++) {
			for (int z = za; z <= zb; z++) {
				boolean front = z == face || x == xa || x == xb;
				for (int y = 0; y <= high; y++) {
					if (front || y == high) {
						set(x, y, z, y % 4 == 0 || y == high ? look.trim : (z == face ? x - xa : z - za) % 4 == 0 ? look.wall : look.glass);
					} else if (z == face + in || x == xa + 1 || x == xb - 1) {
						set(x, y, z, look.behind);
					}
				}
			}
		}
	}

	/** Between |x| near and far and between two z; its face to the road. */
	private void house(int side, int near, int far, int za, int zb, int high, Look look, int k, boolean shop) {
		Random random = new Random(k * 31L + near);
		Block cloth = CLOTHS[k % CLOTHS.length], sign = SIGNS[(k * 5 + 1) % SIGNS.length];
		for (int a = near; a <= far; a++) {
			for (int z = za; z <= zb; z++) {
				boolean front = a == near, back = a == far, end = z == za || z == zb;
				int along = front || back ? z - za : a - near, length = front || back ? zb - za : far - near;
				boolean corner = (front || back) && end;
				for (int y = 0; y <= high; y++) {
					int x = side * a;
					if (y == high) {
						set(x, y, z, front || back || end ? look.trim : of("light_gray_concrete"));
					} else if (front || back || end) {
						Block what;
						if (corner) {
							what = look.wall;
						} else if (shop && front && y < 4) {
							what = y == 3 ? sign : along == length / 2 || along == length / 2 + 1 ? Blocks.AIR : y == 0 ? look.trim : Blocks.GLASS;
						} else if (y % 4 == 3) {
							what = look.tower ? look.trim : look.wall;
						} else if (look.tower) {
							what = along % look.bay == 0 ? look.wall : look.glass;
						} else {
							what = y % 4 == 0 || along % look.bay == 0 || length - along < 1 ? look.wall : look.glass;
						}
						set(x, y, z, what);
					} else if (shop && a < near + 6 && y < 4) { // inside the shop
						set(x, y, z, y == 3 ? (a + z) % 3 == 0 ? Blocks.SEA_LANTERN : of("white_concrete") : a == near + 5 ? (z % 3 == 0 ? Blocks.BOOKSHELF : cloth) : a == near + 3 && y == 0 && Math.abs(along - 0) >= 0 && z % 4 == 0 ? Blocks.BARREL : Blocks.AIR);
					} else if (a == near + 1 || a == far - 1 || z == za + 1 || z == zb - 1) { // what one sees through the panes
						set(x, y, z, !look.tower && random.nextInt(5) == 0 ? Blocks.SMOOTH_SANDSTONE : look.behind);
					}
				}
			}
		}
		for (int i = 0; i < 4; i++) { // on the roof
			int a = near + 3 + random.nextInt(far - near - 5), z = za + 2 + random.nextInt(zb - za - 4);
			fill(Math.min(side * a, side * (a + 1)), high + 1, z, Math.max(side * a, side * (a + 1)), high + 1 + random.nextInt(2), z + 1, i % 2 == 0 ? Blocks.IRON_BLOCK : of("light_gray_concrete"));
		}
		if (shop) {
			for (int z = za + 1; z < zb; z++) { // the awning
				set(side * (near - 1), 3, z, (z - za) % 2 == 0 ? half(Blocks.SMOOTH_QUARTZ_SLAB) : half(new Block[] {Blocks.BRICK_SLAB, Blocks.PRISMARINE_SLAB, Blocks.RED_SANDSTONE_SLAB, Blocks.DARK_PRISMARINE_SLAB}[k % 4]));
			}
			String name = SHOPS[k % SHOPS.length];
			words(name, side * (near - 0.53), 4.25, (za + zb) / 2.0, side > 0 ? 90 : -90, 5.5, GLOWS[k % GLOWS.length]);
			for (int z = za + 1; z < zb; z++) {
				set(side * near, 4, z, sign);
				set(side * near, 5, z, sign);
			}
		}
	}

	private static BlockState half(Block slab) {
		return slab.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP);
	}

	private void street() {
		for (int side = -1; side <= 1; side += 2) {
			for (int z = -104; z <= 2; z += 12) {
				if (z > -40 && z < -20) {
					continue;
				}
				if (side > 0 && z >= -20) { // here some of them are filmed
					continue;
				}
				tree(side * 5, z);
				lamp(side, z + 6 > -40 && z + 6 < -20 || z + 6 > 2 && z + 6 < 22 ? z - 5 : z + 6);
			}
			for (int z : new int[] {-46, -70}) { // benches
				for (int i = 0; i < 2; i++) {
					set(side * 6, 0, z + 1 + i, Blocks.SPRUCE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, side > 0 ? Direction.WEST : Direction.EAST));
				}
			}
			for (int z : new int[] {6, 18, -24, -36}) { // lights of the crossings
				light(side * 5, z, z == 6 || z == -36);
			}
		}
		String[] paints = {"red_concrete", "white_concrete", "blue_concrete", "yellow_concrete", "black_concrete", "light_blue_concrete", "lime_concrete", "orange_concrete"};
		int k = 0;
		for (int x : new int[] {-38, -31, -24, -17, 12, 19, 26, 33}) { // on the streets that cross
			car(x, k % 2 == 0 ? 9.4 : 13.6, true, paints[k % 8], k % 2 == 0);
			car(x + 2, k % 2 == 0 ? -28.6 : -32.6, true, paints[(k + 3) % 8], k % 2 != 0);
			k++;
		}
		for (int lane = -1; lane <= 1; lane += 2) { // and those that drive along the road
			tag = String.format("Tags:[\"lane%s\"],teleport_duration:1,", lane > 0 ? "_up" : "_down");
			for (int i = 0; i < 5; i++) {
				car(lane * 2.1, lane > 0 ? new double[] {3, -13, -31, -52, -70}[i] : new double[] {-100, -84, -66, -51, -37}[i], false, paints[(i * 3 + lane + 1) % 8], lane < 0);
			}
		}
		tag = "";
		for (int[] at : GREEN) {
			tree(at[0], at[1]);
			for (int a = -1; a <= 1; a++) {
				for (int b = -1; b <= 1; b++) {
					if (a != 0 || b != 0) {
						set(at[0] + a, 0, at[1] + b, half(Blocks.SMOOTH_QUARTZ_SLAB).setValue(SlabBlock.TYPE, SlabType.BOTTOM));
					}
				}
			}
		}
	}

	/** The trees of the square; tools/town.py knows them too. */
	private static final int[][] GREEN = {{-13, 23}, {13, 23}, {-18, 33}, {18, 33}, {-13, 43}, {13, 43}, {-4, 45}, {5, 45}};

	private void tree(int x, int z) {
		set(x, -1, z, Blocks.GRASS_BLOCK);
		fill(x, 0, z, x, 4, z, Blocks.OAK_LOG);
		var leaves = Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
		for (int a = -2; a <= 2; a++) {
			for (int b = -2; b <= 2; b++) {
				for (int y = 4; y <= 7; y++) {
					int d = Math.abs(a) + Math.abs(b) + (y == 7 ? 2 : y == 4 ? 1 : 0);
					if (d <= 3 && (a != 0 || b != 0 || y > 4)) {
						set(x + a, y, z + b, leaves);
					}
				}
			}
		}
	}

	private void lamp(int side, int z) {
		double x = side * 5;
		piece("gray_concrete", x - .1, 0, z - .1, .2, 5.4, .2);
		piece("gray_concrete", side > 0 ? x - 1.7 : x, 5.3, z - .1, 1.7, .14, .2);
		piece("sea_lantern", side > 0 ? x - 1.7 : x + .9, 5.17, z - .17, .8, .13, .34);
	}

	private void light(int x, int z, boolean north) {
		piece("gray_concrete", x - .08, 0, z - .08, .16, 3.4, .16);
		piece("black_concrete", x - .22, 3.2, z - .2, .44, 1.2, .4);
		double face = north ? z - .23 : z + .2;
		piece("red_concrete", x - .13, 4.02, face, .26, .28, .03);
		piece("yellow_concrete", x - .13, 3.66, face, .26, .28, .03);
		piece("lime_concrete", x - .13, 3.3, face, .26, .28, .03);
	}

	/** Its middle at x, z; along: it stands along x. */
	private void car(double x, double z, boolean along, String paint, boolean ahead) {
		double[][] parts = {{-.95, .32, -2.1, 1.9, .55, 4.2}, {-.82, .87, -1.15, 1.64, .5, 2.3}, {-.86, 1.37, -1.0, 1.72, .1, 2.0}, // body, panes, roof
				{-.99, 0, -1.65, .28, .66, .66}, {.71, 0, -1.65, .28, .66, .66}, {-.99, 0, .95, .28, .66, .66}, {.71, 0, .95, .28, .66, .66},
				{-.8, .55, 2.09, .4, .18, .04}, {.4, .55, 2.09, .4, .18, .04}, {-.8, .55, -2.13, .4, .16, .04}, {.4, .55, -2.13, .4, .16, .04}, {-.4, .4, 2.09, .8, .14, .05}};
		String[] of = {paint, "black_stained_glass", paint, "black_concrete", "black_concrete", "black_concrete", "black_concrete", ahead ? "sea_lantern" : "redstone_block", ahead ? "sea_lantern" : "redstone_block",
				ahead ? "redstone_block" : "sea_lantern", ahead ? "redstone_block" : "sea_lantern", "light_gray_concrete"};
		for (int i = 0; i < parts.length; i++) {
			double[] p = parts[i];
			if (along) {
				piece(of[i], x + p[2], p[1], z + p[0], p[5], p[4], p[3]);
			} else {
				piece(of[i], x + p[0], p[1], z + p[2], p[3], p[4], p[5]);
			}
		}
		piece("gray_concrete", along ? x - .9 : x - .75, .88, along ? z - .75 : z - .9, along ? 1.8 : 1.5, .45, along ? 1.5 : 1.8);
	}

	/** Desks in rows, they look towards +z; the wall behind them has windows. */
	private void classroom() {
		int y = UP;
		fill(-7, y - 1, -8, 7, y + 5, 8, Blocks.AIR);
		fill(-7, y - 1, -8, 7, y - 1, 8, Blocks.BIRCH_PLANKS);
		fill(-7, y + 4, -8, 7, y + 4, 8, Blocks.GLASS);
		for (int x = -7; x <= 7; x++) {
			for (int h = 0; h < 4; h++) {
				boolean pane = h > 0 && h < 3;
				set(x, y + h, -8, pane && Math.floorMod(x, 4) != 0 ? of("light_blue_stained_glass") : of("white_concrete"));
				set(x, y + h, 8, of("white_concrete"));
			}
		}
		for (int z = -8; z <= 8; z++) {
			for (int h = 0; h < 4; h++) {
				set(-7, y + h, z, h == 0 ? of("lime_terracotta") : of("white_concrete"));
				set(7, y + h, z, h == 0 ? of("lime_terracotta") : of("white_concrete"));
			}
			if (z % 4 == 0) {
				fill(-7, y + 4, z, 7, y + 4, z, of("white_concrete"));
			}
		}
		for (int x = -5; x <= 5; x++) {
			if (x % 4 != 0) {
				set(x, y, -7, Blocks.BOOKSHELF);
			}
		}
		for (int x = -4; x <= 4; x += 2) {
			for (int z = -5; z <= 0; z += 5) {
				set(x, y, z, Blocks.OAK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.NORTH));
				piece("birch_planks", x - .72, y + .86, z + .52, 1.44, .09, .86);
				for (int i = 0; i < 4; i++) {
					piece("iron_block", x - .68 + (i % 2) * 1.29, y, z + .56 + (i / 2) * .72, .07, .86, .07);
				}
				piece("white_concrete", x - .24, y + .951, z + .68, .48, .012, .56);
				for (int i = 0; i < 4; i++) { // lines of writing
					piece("black_concrete", x - .18, y + .964, z + .76 + i * .11, i == 3 ? .2 : .36, .003, .025);
				}
			}
		}
	}

	private void seat(double x, double y, double z) {
		piece("red_wool", x - .47, y + .28, z - .3, .94, .22, .78);
		piece("red_wool", x - .47, y + .28, z - .5, .94, .95, .2);
		piece("gray_concrete", x - .57, y, z - .45, .1, .78, .85);
		piece("gray_concrete", x + .47, y, z - .45, .1, .78, .85);
	}

	/** A dark hall: rows of red seats, each higher than the one before it; light only in front. */
	private void press() {
		int y = UP, z = -40;
		fill(-9, y - 1, z - 10, 9, y + 8, z + 9, of("black_concrete"));
		fill(-8, y, z - 9, 8, y + 7, z + 8, Blocks.AIR);
		for (int i = 0; i < 9; i++) {
			seat(-4.65 + 1.15 * i, y, z);
		}
		for (int row = 1; row <= 5; row++) {
			double up = .5 * row, at = z - .1 - 1.4 * row;
			piece("black_concrete", -8, y, at - .7, 16, up, 1.4);
			for (int i = 0; i < 12; i++) {
				seat(-6.4 + 1.15 * i + (row % 2) * .55, y + up, at);
			}
		}
		for (int x = -2; x <= 2; x += 2) {
			set(x, y + 3, z + 2, Blocks.LIGHT);
		}
		double x = -.93, h = y + .66, d = z + 1.04; // the ball of gold in her lap
		piece("black_concrete", x - .1, h, d - .1, .2, .08, .2);
		h += .06;
		piece("gold_block", x - .2, h + .07, d - .14, .4, .26, .28);
		piece("gold_block", x - .14, h, d - .14, .28, .4, .28);
		piece("gold_block", x - .14, h + .07, d - .2, .28, .26, .4);
	}
}
