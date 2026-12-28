package com.laserdodge;

import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.AABB;

/** Beams that come across the square together. Where they are follows from their age alone, for the eye and for the hit alike. */
public record Wave(int id, Kind kind, float speed, List<Beam> beams) {
	public static final double STARTS = 26.0;
	public static final double ENDS = -9.0;
	/** Steps of one tick in which it is looked whether something is hit. */
	private static final int STEPS = 8;

	public enum Kind {
		/** Over the floor: jump. */
		LOW(0xFF2A2A),
		/** As high as the head: duck. */
		HIGH(0x20B4FF),
		/** Upright: step aside. */
		SIDE(0xFFC020);

		public static final StreamCodec<RegistryFriendlyByteBuf, Kind> CODEC = ByteBufCodecs.idMapper(i -> values()[Mth.clamp(i, 0, values().length - 1)], Kind::ordinal).cast();
		public final int colour;

		Kind(int colour) {
			this.colour = colour;
		}
	}

	public static final StreamCodec<RegistryFriendlyByteBuf, Wave> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Wave::id, Kind.CODEC, Wave::kind, ByteBufCodecs.FLOAT, Wave::speed,
			Beam.CODEC.apply(ByteBufCodecs.list(64)), Wave::beams, Wave::new);

	/** How high the low one is: any jump clears it. */
	private static final float KNEE = 0.4f;
	/** Under the top of one who stands (1.8), over that of one who ducks (1.5). */
	private static final float BROW = 1.66f;
	private static final float TALL = 3.4f;
	/** An upright one leaves so much room to the side of the square. */
	private static final float MOST = 3.2f;

	/** One of that kind; those that stand upright are aimed at {@code x}, where the player is. */
	public static Wave of(int id, Kind kind, float speed, double x, RandomSource random) {
		float half = (float) Square.HALF;
		return new Wave(id, kind, speed, switch (kind) {
			case LOW -> List.of(new Beam(-half, KNEE, half, KNEE));
			case HIGH -> List.of(new Beam(-half, BROW, half, BROW));
			case SIDE -> {
				float at = (float) Mth.clamp(x, -MOST, MOST);
				// the second closes one of the two ways out, never both
				float other = at > 0.8f ? at + 1.1f : at < -0.8f ? at - 1.1f : at + (random.nextBoolean() ? 1.1f : -1.1f);
				yield List.of(new Beam(at, 0.0f, at, TALL), new Beam(other, 0.0f, other, TALL));
			}
		});
	}

	/** How far ahead of the middle of the square it is. */
	public double ahead(double age) {
		return STARTS - speed * age;
	}

	/** Ticks from its start to its end. */
	public int lasts() {
		return Mth.ceil((STARTS - ENDS) / speed);
	}

	/** Ticks after which nobody in the square can be hit any more. */
	public int passes() {
		return Mth.ceil((STARTS + Square.HALF + 1.0) / speed);
	}

	/** Whether it hits somebody who moves from one box to the other, both as the square sees them, while it grows one tick older. */
	public boolean hits(AABB before, AABB after, double age) {
		for (int i = 1; i <= STEPS; i++) {
			double part = (double) i / STEPS;
			double ahead = ahead(age + part);
			if (ahead + Beam.RADIUS < Mth.lerp(part, before.minZ, after.minZ) || ahead - Beam.RADIUS > Mth.lerp(part, before.maxZ, after.maxZ)) {
				continue;
			}
			for (Beam beam : beams) {
				if (beam.touches(Mth.lerp(part, before.minX, after.minX), Mth.lerp(part, before.minY, after.minY), Mth.lerp(part, before.maxX, after.maxX), Mth.lerp(part, before.maxY, after.maxY))) {
					return true;
				}
			}
		}
		return false;
	}
}
