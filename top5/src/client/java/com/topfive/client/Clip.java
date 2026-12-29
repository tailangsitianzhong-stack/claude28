package com.topfive.client;

import com.topfive.Sets;
import java.util.List;
import net.minecraft.world.phys.Vec3;

/** One of the short films between the cards. */
abstract class Clip {
	/** Of which place in {@link Sets} it is. */
	final int set;
	/** Which pictures of the video, thirty to the second, it has. */
	final float from;
	final float to;
	/** How wide it is on a screen of 1280 by 720; the rest is black. */
	final int wide;

	Clip(int set, int first, int end, int wide) {
		this.set = set;
		this.wide = wide;
		from = first / Cards.FPS;
		to = end / Cards.FPS;
	}

	/** Somewhere in its place: from its middle, and from the floor. */
	final Vec3 here(double x, double y, double z) {
		return new Vec3(Sets.x(set) + x, Sets.FLOOR + y, z);
	}

	final Pose stands(double x, double y, double z, double yaw) {
		Vec3 at = here(x, y, z);
		return Pose.at(at.x, at.y, at.z, yaw);
	}

	abstract Shot shot(float t);

	abstract List<Role> cast();

	/** What goes on besides, a twentieth of a second at a time. */
	void tick(float t) {}
}
