package com.fight;

import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/** Hangs in the air above a fight, sees both of them, and goes round slowly. */
final class Drone implements Film.Camera {
	private final Supplier<Entity> foe;
	/** Over his shoulder: so many degrees beside the line from him to the monster; and how fast it comes round when they move. */
	double side, follows = 1.6;
	private double yaw;
	/** How steeply it looks down. */
	double pitch = 42;
	/** How near, at least and at most. */
	double least = 8, most = 22;
	/** How far it goes away for each block between the two of them. */
	double gives = 0.9;
	/** 0: looks at him, 1: at the monster. */
	double weight = 0.45;
	double lens = 50;
	/** How fast it comes along. */
	double quick = 7;
	double up = 0.9;
	private Vec3 at;
	private double far;
	private double before = Double.NaN;

	Drone(double side, Supplier<Entity> foe) {
		this.side = side;
		this.foe = foe;
	}

	/** Begins anew. */
	void again() {
		at = null;
		far = 0;
		before = Double.NaN;
	}

	@Override
	public Eye at(double t, float part) {
		Entity me = Minecraft.getInstance().player;
		Entity other = foe.get();
		Vec3 a = me.getPosition(part);
		Vec3 b = other == null ? a : other.getPosition(part).add(0, other.getBbHeight() * 0.25, 0);
		Vec3 wants = a.lerp(b, weight).add(0, up, 0);
		double wantsFar = Math.clamp(least + a.distanceTo(b) * gives, least, most);
		double now = at == null ? 1 : 1 - Math.exp(-(t - before) * quick);
		at = at == null ? wants : at.lerp(wants, now);
		far = far == 0 ? wantsFar : far + (wantsFar - far) * (1 - Math.exp(-(t - before) * 3));
		if (other != null) {
			double line = Math.toDegrees(Math.atan2(-(b.x - a.x), b.z - a.z)) + side;
			double off = net.minecraft.util.Mth.wrapDegrees(line - yaw);
			yaw = Double.isNaN(before) ? line : yaw + off * (1 - Math.exp(-(t - before) * follows * Math.min(1, a.distanceTo(b) / 3)));
		}
		before = t;
		return round(at, yaw, pitch, far, lens);
	}

	/** Looks at a place from there. */
	static Eye round(Vec3 at, double yaw, double pitch, double far, double lens) {
		Vec3 way = Vec3.directionFromRotation((float) pitch, (float) yaw);
		return new Eye(at.subtract(way.scale(far)), (float) yaw, (float) pitch, 0, (float) lens);
	}
}
