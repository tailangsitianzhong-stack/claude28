package com.delversrealm.ruins;

import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/** Tried once in every chunk; builds the great ruin whose centre is in it, if any (see {@link GreatRuins}). */
public class GreatRuinFeature extends Feature<NoneFeatureConfiguration> {
	private static final Direction BACK = Direction.NORTH;
	private static final Direction FRONT = Direction.SOUTH;

	public GreatRuinFeature(Codec<NoneFeatureConfiguration> codec) {
		super(codec);
	}

	@Override
	public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
		BlockPos origin = context.origin();
		GreatRuins.Site site = GreatRuins.at(context.level().getLevel(), origin.getX(), origin.getZ());
		if (site.centre().getX() >> 4 != origin.getX() >> 4 || site.centre().getZ() >> 4 != origin.getZ() >> 4) {
			return false;
		}
		build(context.level(), site.centre(), site.type(), site.facing(), RuinStyle.of(context.level(), site.centre()), context.random());
		return true;
	}

	public static void build(WorldGenLevel level, BlockPos ground, RuinType type, Direction facing, RuinStyle style, RandomSource random) {
		RuinBuilder b = new RuinBuilder(level, ground, facing, style, random);
		switch (type) {
			case TOWER -> tower(b);
			case TEMPLE -> temple(b);
			case ARENA -> arena(b);
			case TOMB -> tomb(b);
		}
		b.finish();
	}

	// ---------------------------------------------------------------- tower

	/** Three storeys around a winding stair: a patrol below, the guards of the sigil above, the vault under the broken top. */
	private static void tower(RuinBuilder b) {
		int r = 7;
		int storey = 8;
		int top = storey * 3;
		for (int x = -r - 2; x <= r + 2; x++) {
			for (int z = -r - 2; z <= r + 2; z++) {
				int ax = Math.abs(x);
				int az = Math.abs(z);
				if (ax + az > 2 * r) {
					continue;
				}
				b.clear(x, z, 1, top + 6);
				b.tile(x, 0, z);
				b.foundation(x, z, -1);
				boolean outline = Math.max(ax, az) == r || Math.max(ax, az) < r && ax + az >= 2 * r - 2;
				if (Math.max(ax, az) > r) {
					continue;
				}
				for (int y = 1; y <= top + 3; y++) {
					if (outline) {
						boolean band = y % storey == 0;
						boolean window = !band && y % storey >= 3 && y % storey <= 5 && (ax == 3 || az == 3);
						boolean battlement = y > top + 1 && (ax + az) % 2 == 0;
						if (band) {
							b.set(x, y, z, b.style.accent);
						} else if (!window && !battlement && (y <= top || !b.get(x, y - 1, z).isAir())) {
							// The higher, the more has fallen; one side more than the other.
							b.worn(x, y, z, y <= storey ? 0.02f : y <= storey * 2 ? 0.06f : 0.12f + Math.max(0, x + 4) * 0.02f + Math.max(0, y - top) * 0.15f);
						}
					} else if (y % storey == 0 && y <= top) {
						boolean stairwell = switch (y / storey) {
							case 1 -> z == -5 && x >= -1 && x <= 3;
							case 2 -> z == 5 && x >= -3 && x <= 1;
							default -> false;
						};
						boolean broken = y == top && (x > 0 && b.random.nextInt(3) > 0 || b.random.nextInt(5) == 0);
						if (!stairwell && !broken) {
							b.tile(x, y, z);
						}
					}
				}
				if (Math.max(ax, az) == r && (ax == r && az == 5 || az == r && ax == 5)) {
					for (int y = 1; y <= top + 1; y++) {
						b.set(x, y, z, b.style.pillar);
					}
				}
			}
		}
		for (int i = 0; i < storey; i++) {
			// Up along the back wall, then back along the front wall.
			flight(b, -4 + i, i + 1, -5, Direction.EAST, 1);
			flight(b, 4 - i, storey + i + 1, 5, Direction.WEST, storey + 1);
		}
		doorway(b, r, 1);
		for (int side = -1; side <= 1; side += 2) {
			for (int y = 0; y < 3; y++) {
				b.light(side * r, y * storey + 4, 0);
			}
			b.pot(side * 5, 1, 3);
		}
		b.guards(0, 1, 0, "patrol");
		b.chest(-5, 1, 2, Direction.EAST, "chests/ruin_common");
		b.guards(0, storey + 1, 0, "normal");
		b.chest(5, storey + 1, -2, Direction.WEST, "chests/ruin_common");
		b.pot(-5, storey + 1, -3);
		b.set(0, storey * 2 + 1, -4, b.style.accent);
		b.vault(0, storey * 2 + 2, -4, FRONT);
		b.chest(4, storey * 2 + 1, -4, Direction.WEST, "chests/ruin_hidden");
	}

	/** One step of a stair with masonry below it down to {@code from}. */
	private static void flight(RuinBuilder b, int x, int y, int z, Direction up, int from) {
		for (int below = from; below < y; below++) {
			b.brick(x, below, z);
		}
		b.stairs(x, y, z, up);
	}

	private static void doorway(RuinBuilder b, int z, int y) {
		for (int x = -1; x <= 1; x++) {
			for (int h = 0; h < 4; h++) {
				b.air(x, y + h, z);
			}
		}
		b.stairsUpsideDown(-1, y + 3, z, Direction.WEST);
		b.stairsUpsideDown(1, y + 3, z, Direction.EAST);
		for (int side = -1; side <= 1; side += 2) {
			for (int h = 0; h < 4; h++) {
				b.set(side * 2, y + h, z, h == 3 ? b.style.accent : b.style.pillar);
			}
		}
	}

	// ---------------------------------------------------------------- temple

	/** A colonnade on a stepped base around a hall; the vault is in the room behind the altar. */
	private static void temple(RuinBuilder b) {
		int hw = 10;
		int hl = 14;
		int base = 2;
		int columns = 8;
		int roof = base + columns + 1;
		for (int x = -hw; x <= hw; x++) {
			for (int z = -hl; z <= hl; z++) {
				int ax = Math.abs(x);
				int az = Math.abs(z);
				b.clear(x, z, 1, roof + 6);
				b.foundation(x, z, -1);
				int inset = Math.min(hw - ax, hl - az);
				for (int y = 0; y <= Math.min(base, inset); y++) {
					b.brick(x, y, z);
				}
				if (inset >= base) {
					b.tile(x, base, z);
				} else if (z == hl - inset && ax <= 4) { // steps in front
					b.stairs(x, inset + 1, z, BACK);
				} else if (inset < base && b.random.nextInt(3) > 0) {
					b.slab(x, inset + 1, z, SlabType.BOTTOM);
				}
				int cw = hw - base;
				int cl = hl - base;
				boolean edge = ax == cw && az <= cl || az == cl && ax <= cw;
				boolean ruined = x > 2 && z > 1; // this corner has come down
				if (edge) {
					boolean column = ax == cw && (z + cl) % 4 == 0 || az == cl && ax % 4 == 0 && !(x == 0 && z == cl);
					if (column) {
						int h = ruined ? 1 + b.random.nextInt(4) : columns;
						for (int y = 1; y <= h; y++) {
							b.set(x, base + y, z, y == 1 || y == columns ? b.style.accent : b.style.pillar);
						}
					}
				}
				if (ax <= cw && az <= cl && !ruined) { // entablature and roof
					if (edge) {
						b.worn(x, roof, z, 0.05f);
						b.worn(x, roof + 1, z, 0.25f);
					} else if (b.random.nextInt(z > 0 ? 3 : 8) > 0) {
						b.brick(x, roof + 1, z);
						int ridge = (cw - ax) / 2;
						if (ridge > 1) {
							b.worn(x, roof + 2, z, 0.15f);
						}
						if (ridge > 2) {
							b.worn(x, roof + 3, z, 0.3f);
						}
					}
				}
				// The hall: solid walls behind the columns, open towards the front.
				boolean hall = ax == 5 && z >= -9 && z <= 5 || z == -9 && ax <= 5 || z == -5 && ax <= 5;
				if (hall) {
					for (int y = 1; y <= columns + 1; y++) {
						b.worn(x, base + y, z, ruined ? 0.2f + y * 0.09f : z > 0 ? y * 0.03f : 0.0f);
					}
				}
			}
		}
		// The way into the treasury, beside the altar.
		for (int y = 1; y <= 3; y++) {
			b.air(-3, base + y, -5);
			b.air(-4, base + y, -5);
		}
		for (int x = -2; x <= 2; x++) {
			b.tile(x, base + 1, -3);
			b.tile(x, base + 1, -4);
			b.stairs(x, base + 1, -2, BACK);
		}
		b.set(0, base + 2, -4, b.style.accent);
		b.light(0, base + 3, -4);
		for (int side = -1; side <= 1; side += 2) {
			b.pillar(side * 3, base + 1, base + 4, 1);
			b.light(side * 3, base + 5, 1);
			b.pillar(side * 3, base + 1, base + 3, 5);
			b.pot(side * 4, base + 1, -2);
		}
		b.guards(0, base + 1, 9, "patrol");
		b.guards(0, base + 1, 2, "normal");
		b.chest(4, base + 1, 0, Direction.WEST, "chests/ruin_common");
		b.chest(-7, base + 1, -10, FRONT, "chests/ruin_common");
		b.set(0, base + 1, -7, b.style.accent);
		b.vault(0, base + 2, -7, Direction.WEST);
		b.chest(3, base + 1, -7, Direction.WEST, "chests/ruin_hidden");
		b.light(0, base + 5, -8);
		for (int i = 0; i < 5; i++) {
			b.buried(3 + b.random.nextInt(5), base, 7 + b.random.nextInt(4));
		}
	}

	// ---------------------------------------------------------------- arena

	/** A sunken ring between rows of seats; two patrols come first, the vault is behind the bars at the far end. */
	private static void arena(RuinBuilder b) {
		int r = GreatRuins.RADIUS;
		int field = 8;
		int bottom = -4;
		for (int x = -r; x <= r; x++) {
			for (int z = -r; z <= r; z++) {
				double d = Math.sqrt(x * x + z * z);
				if (d > r + 0.4) {
					continue;
				}
				int ring = (int) Math.round(d);
				boolean ruined = x > 5 && z < 4;
				if (ring <= field) {
					b.clear(x, z, bottom + 1, 9);
					b.set(x, bottom, z, b.random.nextInt(4) == 0 ? b.style.tile(b.random) : b.style.soil.defaultBlockState());
					b.foundation(x, z, bottom - 1);
					continue;
				}
				// Seats rise from the edge of the field to the outer wall.
				int seat = Math.min(ring - field - 1, 5) + bottom + 3;
				b.clear(x, z, seat + 1, 9);
				b.foundation(x, z, bottom - 1);
				for (int y = bottom; y < seat; y++) {
					b.brick(x, y, z);
				}
				if (ring >= r - 1) {
					boolean arch = Math.floorMod((int) Math.round(Math.atan2(z, x) * r / Math.PI * 1.5), 4) < 2;
					int height = ruined ? seat + b.random.nextInt(2) : seat + 6 - b.random.nextInt(3);
					for (int y = seat; y <= height; y++) {
						if (!(arch && y > seat && y < seat + 4)) {
							b.brick(x, y, z);
						}
					}
				} else if (b.random.nextInt(ruined ? 3 : 12) == 0) {
					b.slab(x, seat, z, SlabType.BOTTOM);
				} else {
					b.brick(x, seat, z);
				}
			}
		}
		// The way in from the front.
		for (int z = r; z > field - 1; z--) {
			int floor = Math.max(bottom, z - r);
			for (int x = -2; x <= 2; x++) {
				if (Math.abs(x) == 2) {
					for (int y = bottom; y <= 3; y++) {
						if (z > field) {
							b.brick(x, y, z);
						}
					}
					continue;
				}
				b.clear(x, z, floor + 1, 7);
				b.tile(x, floor, z);
				if (z < r && z - r > bottom - 1) {
					b.stairs(x, floor + 1, z, FRONT);
				}
			}
			if (z == r || z == field + 1) {
				for (int x = -2; x <= 2; x++) {
					b.set(x, 4, z, b.style.accent);
				}
			}
		}
		// The treasury opposite to it, under the seats.
		for (int x = -3; x <= 3; x++) {
			for (int z = -r + 1; z <= -field; z++) {
				boolean shell = Math.abs(x) == 3 || z == -r + 1;
				for (int y = bottom; y <= bottom + 5; y++) {
					if (y == bottom) {
						b.tile(x, y, z);
					} else if (shell || y == bottom + 5) {
						b.brick(x, y, z);
					} else if (z == -field) {
						if (Math.abs(x) == 2) {
							b.set(x, y, z, b.style.pillar);
						} else if (y == bottom + 4) {
							b.set(x, y, z, b.style.accent);
						} else {
							b.air(x, y, z);
						}
					} else {
						b.air(x, y, z);
					}
				}
			}
		}
		b.set(0, bottom + 1, -12, b.style.accent);
		b.vault(0, bottom + 2, -12, FRONT);
		b.light(0, bottom + 5, -10);
		b.chest(-2, bottom + 1, -12, Direction.EAST, "chests/ruin_hidden");
		b.chest(2, bottom + 1, -10, Direction.WEST, "chests/ruin_common");
		for (int side = -1; side <= 1; side += 2) {
			b.pillar(side * 5, bottom + 1, bottom + 4, 4);
			b.pillar(side * 5, bottom + 1, bottom + (side < 0 ? 5 : 2), -4);
			b.light(side * 5, bottom + 5, 4);
			b.guards(side * 4, bottom + 1, 0, "patrol");
		}
		b.guards(0, bottom + 1, -3, "normal");
		for (int i = 0; i < 4; i++) {
			b.buried(b.random.nextInt(7) - 3, bottom, 2 + b.random.nextInt(4));
		}
	}

	// ---------------------------------------------------------------- tomb

	/** A stepped pyramid; a stair in its front leads down to the antechamber and the burial hall. */
	private static void tomb(RuinBuilder b) {
		int r = 13;
		int tiers = 5;
		for (int x = -r; x <= r; x++) {
			for (int z = -r; z <= r; z++) {
				int inset = r - Math.max(Math.abs(x), Math.abs(z));
				int height = Math.min(inset / 2 + 1, tiers) * 2;
				b.clear(x, z, 1, tiers * 2 + 5);
				b.foundation(x, z, 0);
				for (int y = 1; y <= height; y++) {
					boolean rim = inset % 2 == 0 && y == height;
					if (rim) {
						b.worn(x, y, z, x > 4 ? 0.25f : 0.08f);
					} else {
						b.brick(x, y, z);
					}
				}
			}
		}
		// A small shrine on top.
		int top = tiers * 2;
		for (int x = -2; x <= 2; x += 4) {
			for (int z = -2; z <= 2; z += 4) {
				b.pillar(x, top + 1, top + 3, z);
			}
		}
		b.light(0, top + 1, 0);
		for (int x = -2; x <= 2; x++) {
			for (int z = -2; z <= 2; z++) {
				b.worn(x, top + 4, z, 0.3f);
			}
		}

		// Burial hall, then the antechamber, then the stair, each in its own shell so that no water comes in.
		int hall = -7;
		room(b, -7, 7, hall, hall + 5, -13, 0);
		room(b, -4, 4, hall, hall + 4, 1, 6);
		for (int z = GreatRuins.RADIUS; z >= 6; z--) {
			int step = Math.min(0, z - r + 1); // one down for every block forward
			for (int x = -2; x <= 2; x++) {
				boolean side = Math.abs(x) == 2;
				b.brick(x, step - 1, z);
				for (int y = step + 1; y <= step + 4; y++) {
					if (!side) {
						b.air(x, y, z);
					} else if (z <= r) {
						b.brick(x, y, z);
					}
				}
				if (side) {
					b.brick(x, step, z);
				} else if (z < r) {
					b.stairs(x, step, z, FRONT);
				} else {
					b.tile(x, step, z);
				}
				if (z <= r) {
					b.set(x, step + 5, z, z == r ? b.style.accent.defaultBlockState() : b.style.brick(b.random));
				} else {
					b.foundation(x, z, -2);
				}
			}
		}
		for (int x = -1; x <= 1; x++) {
			for (int y = hall + 1; y <= hall + 3; y++) {
				b.air(x, y, 1);
				b.air(x, y, 0);
			}
		}
		for (int side = -1; side <= 1; side += 2) {
			for (int z = -11; z <= -3; z += 4) {
				b.pillar(side * 4, hall + 1, hall + 5, z);
			}
			b.light(side * 4, hall + 3, -7);
			b.light(side * 3, hall + 3, 1);
			b.pot(side * 6, hall + 1, -2);
			b.pot(side * 6, hall + 1, -3);
			b.pot(side * 3, hall + 1, 5);
		}
		b.guards(0, hall + 1, 3, "patrol");
		b.guards(0, hall + 1, -5, "normal");
		for (int x = -2; x <= 2; x++) {
			b.tile(x, hall + 1, -11);
			b.tile(x, hall + 1, -12);
			b.stairs(x, hall + 1, -10, BACK);
		}
		b.vault(0, hall + 2, -12, FRONT);
		b.light(0, hall + 6, -10);
		b.chest(-2, hall + 2, -12, FRONT, "chests/ruin_hidden");
		b.chest(6, hall + 1, -8, Direction.WEST, "chests/ruin_common");
		b.chest(-3, hall + 1, 3, Direction.EAST, "chests/ruin_common");
		for (int i = 0; i < 4; i++) {
			b.buried(b.random.nextInt(9) - 4, hall, -9 + b.random.nextInt(6));
		}
	}

	private static void room(RuinBuilder b, int x0, int x1, int y0, int y1, int z0, int z1) {
		for (int x = x0 - 1; x <= x1 + 1; x++) {
			for (int z = z0; z <= z1; z++) {
				for (int y = y0; y <= y1 + 1; y++) {
					boolean shell = x < x0 || x > x1 || z == z0 || z == z1 || y > y1;
					if (y == y0) {
						b.tile(x, y, z);
						b.brick(x, y - 1, z);
					} else if (shell) {
						b.brick(x, y, z);
					} else {
						b.air(x, y, z);
					}
				}
			}
		}
	}
}
