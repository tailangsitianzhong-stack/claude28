package com.laserdodge;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.AABB;

/**
 * One attack. Where it is follows from its age alone, for the eye and for the hit alike.
 *
 * <p>Those that come across the square are {@code beams} in an upright plane that moves {@code speed} blocks a tick. The turning one has
 * {@code speed} in degrees a tick and {@code from} as the side it starts on (1 or -1). The big one burns the lane around x = {@code from}.
 * Both of these show for {@code warn} ticks what they are going to do.
 */
public record Wave(int id, Kind kind, float speed, float from, int warn, List<Beam> beams) {
	public static final double STARTS = 26.0;
	public static final double ENDS = -9.0;
	/** Steps of one tick in which it is looked whether something is hit. */
	private static final int STEPS = 8;

	public enum Kind {
		/** Over the floor: jump. */
		LOW(0xFF2A2A, 1),
		/** As high as the head: duck. */
		HIGH(0x20B4FF, 1),
		/** Upright: step aside. */
		SIDE(0xFFC020, 2),
		/** A wall with one hole in it: go through there. */
		NET(0xB040FF, 3),
		/** An arm over the floor that goes round and back: jump when it is there. */
		SPIN(0xFF8010, 4),
		/** A lane that lights up and then burns: get out of it. */
		BIG(0xFF2060, 5),
		/** The very last one: a wall with next to no hole in it. It never comes among the others. */
		LAST(0xFF1030, Integer.MAX_VALUE);

		public static final StreamCodec<RegistryFriendlyByteBuf, Kind> CODEC = ByteBufCodecs.idMapper(i -> values()[Mth.clamp(i, 0, values().length - 1)], Kind::ordinal).cast();
		public final int colour;
		/** The level at which it first comes. */
		public final int level;

		Kind(int colour, int level) {
			this.colour = colour;
			this.level = level;
		}

		/** Whether nothing else comes while this is there. */
		public boolean alone() {
			return this == SPIN || this == BIG;
		}
	}

	public static final StreamCodec<RegistryFriendlyByteBuf, Wave> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Wave::id, Kind.CODEC, Wave::kind, ByteBufCodecs.FLOAT, Wave::speed,
			ByteBufCodecs.FLOAT, Wave::from, ByteBufCodecs.VAR_INT, Wave::warn, Beam.CODEC.apply(ByteBufCodecs.list(64)), Wave::beams, Wave::new);

	/** How high the low ones are: any jump clears them. */
	public static final float KNEE = 0.4f;
	/** Under the top of one who stands (1.8), over that of one who ducks (1.5). */
	static final float BROW = 1.66f;
	static final float TALL = 3.4f;
	/** An upright one leaves so much room to the side of the square. */
	private static final float MOST = 3.2f;
	/** Half the hole of the net, how tall it is for those who may walk through, and where its wall ends. */
	public static final float HOLE = 0.85f;
	/** The same of the very last one, which leaves a hand's breadth on each side of a player. */
	public static final float LAST_HOLE = 0.55f;
	private static final float LAST_SPEED = 0.95f;
	private static final float OPEN = 2.3f;
	private static final float WALL = 5.2f;
	/** From this level on the hole is so low that one has to duck. */
	private static final int DUCKS = 5;
	/** The turning arm is fixed behind the far edge of the square, and no longer than the stage. */
	public static final double PIVOT = Square.HALF + 0.6;
	private static final double REACH = 5.3;
	/** Half the lane of the big one, and how long it burns. */
	public static final float LANE = 1.5f;
	public static final int FIRES = 10;

	/** One of that kind for that level; {@code x} is where the player is. */
	public static Wave of(int id, Kind kind, int level, double x, RandomSource random) {
		float speed = LaserGame.speed(level);
		float half = (float) Square.HALF;
		return switch (kind) {
			case LOW -> new Wave(id, kind, speed, 0, 0, List.of(new Beam(-half, KNEE, half, KNEE)));
			case HIGH -> new Wave(id, kind, speed, 0, 0, List.of(new Beam(-half, BROW, half, BROW)));
			case SIDE -> {
				float at = (float) Mth.clamp(x, -MOST, MOST);
				// the second closes one of the two ways out, never both
				float other = at > 0.8f ? at + 1.1f : at < -0.8f ? at - 1.1f : at + (random.nextBoolean() ? 1.1f : -1.1f);
				yield new Wave(id, kind, speed, 0, 0, List.of(new Beam(at, 0.0f, at, TALL), new Beam(other, 0.0f, other, TALL)));
			}
			case NET -> {
				// the hole is never where one stands, and never further than one can walk
				float away = 1.3f + random.nextFloat() * 0.9f;
				float way = random.nextBoolean() ? 1.0f : -1.0f;
				float hole = (float) x + way * away;
				if (Math.abs(hole) > 3.4f) {
					hole = (float) x - way * away;
				}
				yield net(id, kind, speed * 0.9f, Mth.clamp(hole, -3.4f, 3.4f), HOLE, level >= DUCKS ? BROW : OPEN);
			}
			case LAST -> net(id, kind, LAST_SPEED, (float) x + (x > 0.0 ? -1.0f : 1.0f) * (1.6f + random.nextFloat() * 0.4f), LAST_HOLE, BROW);
			case SPIN -> new Wave(id, kind, Math.min(6.5f, 4.0f + 0.3f * Math.max(0, level - Kind.SPIN.level)), random.nextBoolean() ? 1 : -1, 20, List.of());
			case BIG -> new Wave(id, kind, 0, (float) Mth.clamp(x, -half, half), Math.max(22, 34 - 2 * Math.max(0, level - Kind.BIG.level)), List.of());
		};
	}

	/** The first three beams are the frame of the hole. */
	private static Wave net(int id, Kind kind, float speed, float hole, float half, float top) {
		List<Beam> beams = new ArrayList<>();
		beams.add(new Beam(hole - half, 0.0f, hole - half, top));
		beams.add(new Beam(hole + half, 0.0f, hole + half, top));
		beams.add(new Beam(hole - half, top, hole + half, top));
		for (int way : new int[] {-1, 1}) {
			float edge = hole + way * half;
			if (way * edge >= WALL) {
				continue;
			}
			// so close that nobody gets between two of them
			for (float x = edge + way * 0.7f; way * x < WALL + 0.7f; x += way * 0.7f) {
				beams.add(new Beam(x, 0.0f, x, 3.0f));
			}
			beams.add(new Beam(edge, 1.1f, way * WALL, 1.1f));
			beams.add(new Beam(edge, 2.4f, way * WALL, 2.4f));
		}
		return new Wave(id, kind, speed, hole, 0, beams);
	}

	/** How far ahead of the middle of the square one that comes across it is. */
	public double ahead(double age) {
		return STARTS - speed * age;
	}

	/** The turning arm at that age: from and to, x to the right and y ahead, as seen from above. */
	public Beam arm(double age) {
		double turned = Mth.clamp((age - warn) * speed, 0.0, 360.0);
		double angle = Math.toRadians(turned <= 180.0 ? turned : 360.0 - turned);
		double x = from * Math.cos(angle);
		double ahead = -Math.sin(angle);
		double length = Math.min(REACH / Math.max(1.0e-6, Math.abs(x)), (PIVOT + REACH) / Math.max(1.0e-6, -ahead));
		return new Beam(0.0f, (float) PIVOT, (float) (x * length), (float) (PIVOT + ahead * length));
	}

	/** Whether the big one burns at that age. */
	public boolean burns(double age) {
		return age >= warn && age <= warn + FIRES;
	}

	/** Ticks from its start until it is gone. */
	public int lasts() {
		return switch (kind) {
			case SPIN -> warn + Mth.ceil(360.0f / speed) + 4;
			case BIG -> warn + FIRES + 8;
			default -> Mth.ceil((STARTS - ENDS) / speed);
		};
	}

	/** Ticks after which nobody in the square can be hit any more. */
	public int passes() {
		return switch (kind) {
			case SPIN -> warn + Mth.ceil(360.0f / speed);
			case BIG -> warn + FIRES + 1;
			default -> Mth.ceil((STARTS + Square.HALF + 1.0) / speed);
		};
	}

	/** Whether it hits somebody who moves from one box to the other, both as the square sees them, while it grows one tick older. */
	public boolean hits(AABB before, AABB after, double age) {
		for (int i = 1; i <= STEPS; i++) {
			double part = (double) i / STEPS;
			double minX = Mth.lerp(part, before.minX, after.minX);
			double minY = Mth.lerp(part, before.minY, after.minY);
			double minZ = Mth.lerp(part, before.minZ, after.minZ);
			double maxX = Mth.lerp(part, before.maxX, after.maxX);
			double maxY = Mth.lerp(part, before.maxY, after.maxY);
			double maxZ = Mth.lerp(part, before.maxZ, after.maxZ);
			switch (kind) {
				case SPIN -> {
					if (age + part > warn && age + part <= warn + 360.0f / speed && minY - Beam.RADIUS < KNEE && maxY + Beam.RADIUS > KNEE && arm(age + part).touches(minX, minZ, maxX, maxZ)) {
						return true;
					}
				}
				case BIG -> {
					if (burns(age + part) && maxX > from - LANE && minX < from + LANE) {
						return true;
					}
				}
				default -> {
					double ahead = ahead(age + part);
					if (ahead + Beam.RADIUS >= minZ && ahead - Beam.RADIUS <= maxZ) {
						for (Beam beam : beams) {
							if (beam.touches(minX, minY, maxX, maxY)) {
								return true;
							}
						}
					}
				}
			}
		}
		return false;
	}
}
