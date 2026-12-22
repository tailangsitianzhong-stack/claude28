package com.delversrealm.ruins;

import com.delversrealm.block.ModBlocks;
import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/** Tried once in every chunk; builds the castle or seal tower whose middle is in it, if any (see {@link AbyssSites}). */
public class AbyssSiteFeature extends Feature<NoneFeatureConfiguration> {
	private static final Direction BACK = Direction.NORTH;
	private static final Direction FRONT = Direction.SOUTH;
	/** Features may only build in the chunks next to their own: 23 blocks from the middle of a chunk. */
	private static final int LIMIT = 23;

	public AbyssSiteFeature(Codec<NoneFeatureConfiguration> codec) {
		super(codec);
	}

	@Override
	public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
		BlockPos origin = context.origin();
		boolean built = false;
		for (AbyssSites.Site site : AbyssSites.around(context.level().getLevel(), origin.getX(), origin.getZ())) {
			if (site.centre().getX() >> 4 == origin.getX() >> 4 && site.centre().getZ() >> 4 == origin.getZ() >> 4) {
				build(context.level(), site, context.random());
				built = true;
			}
		}
		return built;
	}

	public static void build(WorldGenLevel level, AbyssSites.Site site, RandomSource random) {
		RuinBuilder b = new RuinBuilder(level, site.centre(), site.facing(), RuinStyle.ABYSS, random);
		if (site.castle()) {
			castle(b);
		} else {
			sealTower(b);
		}
		b.finish();
	}

	// ---------------------------------------------------------------- parts

	private static boolean disc(int x, int z, double r) {
		return x * x + z * z <= (r + 0.4) * (r + 0.4);
	}

	/** A round tower from the ground up: hollow, with bands, lamps and a pointed roof. {@code from} is its lowest wall block. */
	private static void roundTower(RuinBuilder b, int cx, int cz, int r, int from, int top, int roof, boolean grounded) {
		for (int x = -r; x <= r; x++) {
			for (int z = -r; z <= r; z++) {
				if (!disc(x, z, r)) {
					continue;
				}
				boolean outline = !disc(x, z, r - 1);
				if (grounded) {
					b.foundation(cx + x, cz + z, -1);
					b.tile(cx + x, 0, cz + z);
				}
				for (int y = from; y <= top; y++) {
					if (!outline) {
						if (y == top) {
							b.tile(cx + x, y, cz + z);
						} else {
							b.air(cx + x, y, cz + z);
						}
					} else if (y == top || (y - from) % 7 == 6) {
						b.set(cx + x, y, cz + z, (x == 0 || z == 0) && y != top ? b.style.light().getBlock() : b.style.accent);
					} else {
						b.brick(cx + x, y, cz + z);
					}
				}
				// The rim under the roof.
				if (outline && Math.floorMod(x + z, 2) == 0) {
					b.set(cx + x, top + 1, cz + z, b.style.wall);
				}
			}
		}
		spire(b, cx, cz, r, top + 1, roof);
	}

	/** A pointed roof with a light on its tip. */
	private static void spire(RuinBuilder b, int cx, int cz, int r, int y0, int height) {
		for (int i = 0; i < height; i++) {
			double radius = (r - 0.4) * (1.0 - (double) i / height);
			for (int x = -r; x <= r; x++) {
				for (int z = -r; z <= r; z++) {
					if (x * x + z * z <= (radius + 0.3) * (radius + 0.3)) {
						b.tile(cx + x, y0 + i, cz + z);
					}
				}
			}
		}
		b.set(cx, y0 + height, cz, b.style.wall);
		b.light(cx, y0 + height + 1, cz);
	}

	/** Steps from the floor's edge at {@code z} down to the ground, or a cutting if the ground is higher. */
	private static void approach(RuinBuilder b, int halfWidth, int z0, int reach) {
		int y = 0;
		for (int z = z0; z <= reach; z++) {
			boolean ground = b.get(0, y, z).isSolidRender();
			for (int x = -halfWidth; x <= halfWidth; x++) {
				b.clear(x, z, y + 1, y + 7);
				b.foundation(x, z, y - 1);
				if (ground) {
					b.tile(x, y, z);
				} else {
					b.stairs(x, y, z, BACK);
				}
			}
			for (int side = -1; side <= 1; side += 2) {
				b.foundation(side * (halfWidth + 1), z, y);
				b.set(side * (halfWidth + 1), y + 1, z, b.style.wall);
			}
			if (!ground) {
				y--;
			}
		}
	}

	private static void banner(RuinBuilder b, int x, int z, int bottom, int top) {
		for (int y = bottom; y <= top; y++) {
			b.set(x, y, z, y == top ? Blocks.GOLD_BLOCK : Blocks.PURPLE_WOOL);
		}
	}

	// ---------------------------------------------------------------- seal tower

	/** One round hall with its guards in the middle, under a spire that can be seen from afar. */
	private static void sealTower(RuinBuilder b) {
		int r = 8;
		int ceiling = 9;
		for (int x = -r - 1; x <= r + 1; x++) {
			for (int z = -r - 1; z <= r + 1; z++) {
				if (!disc(x, z, r + 1)) {
					continue;
				}
				b.clear(x, z, 1, 34);
				b.foundation(x, z, -1);
				boolean inside = disc(x, z, r - 1);
				if (!disc(x, z, r)) {
					b.set(x, 0, z, b.style.accent);
					continue;
				}
				if (Math.round(Math.hypot(x, z)) == 5) {
					b.set(x, 0, z, b.style.accent);
				} else {
					b.tile(x, 0, z);
				}
				for (int y = 1; y <= ceiling; y++) {
					if (y == ceiling) {
						b.brick(x, y, z);
					} else if (!inside) {
						boolean window = y >= 4 && y <= 6 && Math.abs(Math.abs(x) - Math.abs(z)) <= 1;
						if (window) {
							b.set(x, y, z, Blocks.PURPLE_STAINED_GLASS);
						} else {
							b.brick(x, y, z);
						}
					}
				}
				if (!disc(x, z, r - 1) && Math.floorMod(x + z, 2) == 0) {
					b.set(x, ceiling + 1, z, b.style.wall);
				}
			}
		}
		roundTower(b, 0, 0, 5, ceiling + 1, ceiling + 10, 13, false);
		for (int sx = -1; sx <= 1; sx += 2) {
			for (int sz = -1; sz <= 1; sz += 2) {
				b.pillar(4 * sx, 1, ceiling - 1, 4 * sz);
				b.light(4 * sx, 4, 4 * sz);
			}
		}
		for (int side = -1; side <= 1; side += 2) { // a door in front and one at the back
			for (int x = -1; x <= 1; x++) {
				for (int y = 1; y <= 4; y++) {
					b.air(x, y, side * r);
				}
			}
			for (int s = -1; s <= 1; s += 2) {
				for (int y = 1; y <= 4; y++) {
					b.set(s * 2, y, side * r, b.style.accent);
				}
				banner(b, s * 4, side * (r + 1), 3, 7);
			}
			b.light(0, 5, side * r);
		}
		b.guards(0, 1, 0, "normal");
		b.chest(-6, 1, 0, Direction.EAST, b.style.chest());
		b.pot(6, 1, 1);
		b.pot(6, 1, -1);
		approach(b, 1, r + 2, 14);
	}

	// ---------------------------------------------------------------- castle

	/** Walls with four corner towers and a gatehouse around a courtyard; at its back the keep, with the altar in its hall. */
	private static void castle(RuinBuilder b) {
		int r = 18;
		for (int x = -r - 2; x <= r + 2; x++) {
			for (int z = -r - 2; z <= r + 2; z++) {
				int ring = Math.max(Math.abs(x), Math.abs(z));
				b.clear(x, z, 1, 54);
				if (ring > r) {
					continue;
				}
				b.foundation(x, z, -1);
				boolean path = Math.abs(x) <= 2 && z > 0;
				if (path ? Math.abs(x) == 2 : ring == 14) {
					b.set(x, 0, z, b.style.accent);
				} else if (path || b.random.nextInt(7) > 0) {
					b.tile(x, 0, z);
				} else {
					b.set(x, 0, z, b.style.soil);
				}
				if (ring >= r - 1) {
					curtain(b, x, z, ring == r);
				}
			}
		}
		for (int sx = -1; sx <= 1; sx += 2) {
			for (int sz = -1; sz <= 1; sz += 2) {
				roundTower(b, 16 * sx, 16 * sz, 4, 1, 18, 11, true);
				for (int y = 1; y <= 3; y++) {
					b.air(12 * sx, y, 16 * sz);
				}
				b.light(12 * sx, 4, 16 * sz);
				if (sz > 0) {
					b.chest(18 * sx, 1, 16, sx > 0 ? Direction.WEST : Direction.EAST, b.style.chest());
				} else {
					b.pot(17 * sx, 1, -16);
				}
			}
			roundTower(b, 6 * sx, r, 2, 1, 15, 8, true);
			banner(b, 6 * sx, r + 3, 5, 12);
			// Up to the walk on the wall.
			for (int i = 0; i < 8; i++) {
				for (int y = 1; y <= i; y++) {
					b.brick(16 * sx, y, 7 - i);
				}
				b.stairs(16 * sx, i + 1, 7 - i, BACK);
			}
			for (int y = 1; y <= 8; y++) {
				b.brick(16 * sx, y, -1);
			}
		}
		gateway(b, r);
		courtyard(b);
		keep(b);
		approach(b, 2, r + 1, LIMIT);
	}

	private static void curtain(RuinBuilder b, int x, int z, boolean outer) {
		int along = Math.abs(x) >= 17 ? z : x;
		for (int y = 1; y <= 8; y++) {
			if (y == 5 && Math.floorMod(along, 6) == 0) {
				b.light(x, y, z);
			} else if (y == 8) {
				b.set(x, y, z, outer ? b.style.accent : b.style.brick(b.random).getBlock());
			} else {
				b.brick(x, y, z);
			}
		}
		if (outer) {
			b.brick(x, 9, z);
			if (Math.floorMod(along, 4) < 2) {
				b.brick(x, 10, z);
				b.slab(x, 11, z, SlabType.BOTTOM);
			}
		}
	}

	private static void gateway(RuinBuilder b, int r) {
		for (int z = r - 1; z <= r; z++) {
			for (int x = -3; x <= 3; x++) {
				for (int y = 1; y <= 7; y++) {
					boolean open = Math.abs(x) <= 2 && y <= 6 && !(Math.abs(x) == 2 && y == 6);
					if (open) {
						b.air(x, y, z);
					} else {
						b.set(x, y, z, b.style.accent);
					}
				}
			}
		}
		for (int x = -1; x <= 1; x++) { // the raised portcullis
			b.set(x, 6, r, Blocks.IRON_BARS);
		}
		// A crown of crystal over the gate.
		for (int x = -3; x <= 3; x++) {
			int top = 11 + (Math.abs(x) == 3 ? 1 : x == 0 ? 3 : Math.abs(x) == 1 ? 1 : 0);
			for (int y = 10; y <= top; y++) {
				b.set(x, y, r, y == 10 ? Blocks.GOLD_BLOCK : ModBlocks.ABYSS_CRYSTAL);
			}
		}
	}

	private static void courtyard(RuinBuilder b) {
		for (int side = -1; side <= 1; side += 2) {
			for (int z = 6; z <= 14; z += 4) {
				b.set(4 * side, 1, z, b.style.accent);
				b.set(4 * side, 2, z, b.style.wall);
				b.set(4 * side, 3, z, b.style.wall);
				b.light(4 * side, 4, z);
			}
			// Braziers beside the keep's door.
			for (int x = -1; x <= 1; x++) {
				for (int z = -1; z <= 1; z++) {
					b.slab(11 * side + x, 1, 5 + z, SlabType.BOTTOM);
				}
			}
			b.set(11 * side, 1, 5, Blocks.SOUL_SOIL);
			b.set(11 * side, 2, 5, Blocks.SOUL_FIRE);
			b.guards(9 * side, 1, 11, "patrol");
		}
	}

	private static void keep(RuinBuilder b) {
		int hw = 9;
		int front = 2;
		int back = -15;
		int height = 15;
		for (int x = -hw - 1; x <= hw + 1; x++) {
			for (int z = back; z <= front; z++) {
				int ax = Math.abs(x);
				boolean end = z == front || z == back;
				if (ax == hw + 1) { // buttresses
					if (Math.floorMod(z, 4) == 2) {
						for (int y = 1; y <= height - 3; y++) {
							b.set(x, y, z, y == height - 3 ? b.style.accent : b.style.brick(b.random).getBlock());
						}
					}
				} else {
					b.set(x, 0, z, ax == 2 || end || ax == hw ? b.style.accent : b.style.tile(b.random).getBlock());
					for (int y = 1; y <= height; y++) {
						if (y == height) {
							b.brick(x, y, z);
						} else if (ax == hw && !end && Math.floorMod(z, 4) != 2 && Math.floorMod(z, 4) != 1 && y >= 4 && y <= 10) {
							b.set(x, y, z, Blocks.LIGHT_BLUE_STAINED_GLASS);
						} else if (ax == hw || end) {
							b.brick(x, y, z);
						}
					}
				}
				// A steep roof along the hall, closed at both ends.
				int slope = height + 1 + (hw + 1 - ax);
				if (ax == 0) {
					b.set(x, slope, z, b.style.accent);
				} else {
					b.stairs(x, slope, z, x < 0 ? Direction.EAST : Direction.WEST);
				}
				if (end || ax == hw + 1) {
					for (int y = height + (ax == hw + 1 ? 0 : 1); y < slope; y++) {
						b.brick(x, y, z);
					}
				}
			}
		}
		// The door, and a round window above it.
		for (int x = -2; x <= 2; x++) {
			for (int y = 1; y <= 6; y++) {
				if (Math.abs(x) <= 1 && y <= 5) {
					b.air(x, y, front);
				} else {
					b.set(x, y, front, b.style.accent);
				}
			}
		}
		for (int x = -4; x <= 4; x++) {
			for (int y = -4; y <= 4; y++) {
				double d = Math.hypot(x, y);
				if (d < 4.4) {
					Block glass = d >= 3.4 ? b.style.accent : x == 0 || y == 0 || Math.abs(x) == Math.abs(y) ? Blocks.WHITE_STAINED_GLASS : Blocks.PURPLE_STAINED_GLASS;
					b.set(x, 11 + y, front, d < 0.5 ? b.style.light().getBlock() : glass);
				}
			}
		}
		for (int side = -1; side <= 1; side += 2) {
			roundTower(b, hw * side, front, 2, 1, 24, 9, true);
			banner(b, 5 * side, front + 1, 5, 12);
			for (int z = -13; z <= -1; z += 4) {
				b.pillar(6 * side, 1, height - 1, z);
				b.light(6 * side, 4, z);
			}
			b.pot(8 * side, 1, -14);
		}
		// The great spire over the hall.
		roundTower(b, 0, -7, 4, height + 1, 37, 15, false);
		for (int z : new int[] {-12, -8, -2}) {
			for (int y = 11; y < height; y++) {
				b.set(0, y, z, y == 11 ? b.style.light().getBlock() : Blocks.IRON_CHAIN);
			}
		}
		// Carpet up to the gate, whose frame stays empty until the altar is paid.
		int altar = -AbyssSites.ALTAR;
		for (int z = front; z > altar - 2; z--) {
			for (int x = -1; x <= 1; x++) {
				b.set(x, 1, z, x == 0 ? Blocks.PURPLE_CARPET : Blocks.BLACK_CARPET);
			}
		}
		for (int x = -2; x <= 1; x++) {
			for (int y = 1; y <= 4; y++) {
				if (x == -2 || x == 1 || y == 4) {
					b.set(x, y, altar - 2, b.style.accent);
				}
			}
		}
		b.set(3, 1, altar, ModBlocks.DUNGEON_ALTAR);
		b.chest(-8, 1, altar, Direction.EAST, b.style.chest());
		b.chest(0, 1, -14, FRONT, b.style.chest());
	}
}
