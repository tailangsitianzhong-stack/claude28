package com.chaos.test;

import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

/** Where a scene is. Places are told from the player: a to the right, b up from the floor, c ahead. */
record Place(double x, double y, double z, boolean east) {
	/** A road of the village, between the houses, to the east. */
	static final Place VILLAGE = new Place(603, 65, 821.45, true);
	static final Place CAVE = new Place(1000.5, 20, 1000.5, false);
	static final Place DOMAIN = new Place(1000.5, 200, 1000.5, false);
	static final Place MINE = new Place(1100.5, 20, 1000.5, false);

	Vec3 point(double a, double b, double c) {
		return east ? new Vec3(x + c, y + b, z + a) : new Vec3(x - a, y + b, z + c);
	}

	String at(double a, double b, double c) {
		Vec3 p = point(a, b, c);
		return p.x + " " + p.y + " " + p.z;
	}

	BlockPos block(double a, double b, double c) {
		return BlockPos.containing(point(a, b, c));
	}

	/** The way straight ahead. */
	float yaw() {
		return east ? -90 : 0;
	}
}
