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

	/** The camera at one moment: when (in pictures), where, which way, tipped to its right, and how wide it sees. */
	static double[] cam(double when, double x, double y, double z, double yaw, double pitch, double roll, double fov) {
		return new double[] {when, x, y, z, yaw, pitch, roll, fov};
	}

	final Shot shot(Keys camera, float f) {
		return new Shot(here(camera.get(f, 1), camera.get(f, 2), camera.get(f, 3)), (float) camera.get(f, 4), (float) camera.get(f, 5), (float) camera.get(f, 6), (float) camera.get(f, 7));
	}

	abstract Shot shot(float t);

	abstract List<Role> cast();

	/** How wide it is at a moment. */
	int wide(float t) {
		return wide;
	}

	/** What goes on besides, a twentieth of a second at a time. */
	void tick(float t) {}
}
