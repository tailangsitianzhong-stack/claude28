package com.laserdodge;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/** One straight line of light in the plane of a wave: x to the right of whoever faces it, y up from the floor, in blocks. */
public record Beam(float x0, float y0, float x1, float y1) {
	/** What burns; the glow around it is only for the eye. */
	public static final float RADIUS = 0.06f;

	public static final StreamCodec<ByteBuf, Beam> CODEC = StreamCodec.composite(ByteBufCodecs.FLOAT, Beam::x0, ByteBufCodecs.FLOAT, Beam::y0, ByteBufCodecs.FLOAT, Beam::x1, ByteBufCodecs.FLOAT, Beam::y1, Beam::new);

	/** Whether it goes through that rectangle, its thickness included. */
	public boolean touches(double left, double bottom, double right, double top) {
		// the part of the line, from 0 to 1, that lies between both pairs of sides
		double[] part = {0.0, 1.0};
		return between(x0, x1, left - RADIUS, right + RADIUS, part) && between(y0, y1, bottom - RADIUS, top + RADIUS, part);
	}

	private static boolean between(double from, double to, double low, double high, double[] part) {
		double way = to - from;
		if (Math.abs(way) < 1.0e-6) {
			return from > low && from < high;
		}
		double a = (low - from) / way;
		double b = (high - from) / way;
		part[0] = Math.max(part[0], Math.min(a, b));
		part[1] = Math.min(part[1], Math.max(a, b));
		return part[0] < part[1];
	}
}
