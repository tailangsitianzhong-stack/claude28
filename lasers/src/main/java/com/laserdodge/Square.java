package com.laserdodge;

import net.minecraft.core.Direction;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Where the game takes place: the middle of its floor, and the way the player looks, which is where the lasers come from. */
public record Square(Vec3 middle, Direction facing) {
	/** From the middle to each side. */
	public static final double HALF = 4.5;

	public static final StreamCodec<RegistryFriendlyByteBuf, Square> CODEC = StreamCodec.composite(Vec3.STREAM_CODEC, Square::middle, Direction.STREAM_CODEC, Square::facing, Square::new);

	public Vec3 right() {
		return facing.getClockWise().getUnitVec3();
	}

	/** From the right, up and ahead to the world. */
	public Vec3 at(double x, double y, double ahead) {
		return middle.add(right().scale(x)).add(0.0, y, 0.0).add(facing.getUnitVec3().scale(ahead));
	}

	/** And back: x is to the right, z is ahead. */
	public Vec3 inside(Vec3 at) {
		Vec3 to = at.subtract(middle);
		return new Vec3(to.dot(right()), to.y, to.dot(facing.getUnitVec3()));
	}

	public AABB inside(AABB box) {
		return new AABB(inside(box.getMinPosition()), inside(box.getMaxPosition()));
	}

	public boolean holds(Vec3 at) {
		Vec3 to = inside(at);
		return Math.abs(to.x) <= HALF && Math.abs(to.z) <= HALF;
	}
}
