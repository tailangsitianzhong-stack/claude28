package com.eyecontact.client;

import java.util.Locale;
import net.minecraft.world.phys.Vec3;

/** Two eyes, and what they look at; for whoever draws lines into the film later. */
record Gaze(char who, Vec3 at, Vec3 neck, double yaw, double pitch, Vec3 left, Vec3 right, Vec3 goal, boolean caught) {
	/** That high is the neck of a player, and that long one sixteenth of a player's block. */
	private static final double NECK = 1.40625;
	private static final double PIXEL = 0.9375 / 16;

	static Vec3 way(double yaw, double pitch) {
		double y = Math.toRadians(yaw);
		double p = Math.toRadians(pitch);
		return new Vec3(-Math.sin(y) * Math.cos(p), -Math.sin(p), Math.cos(y) * Math.cos(p));
	}

	private static Gaze of(char who, Vec3 at, double neck, double pixel, double yaw, double pitch, double up, double side) {
		double y = Math.toRadians(yaw);
		double p = Math.toRadians(pitch);
		Vec3 above = new Vec3(-Math.sin(y) * Math.sin(p), Math.cos(p), Math.cos(y) * Math.sin(p));
		Vec3 right = new Vec3(-Math.cos(y), 0, -Math.sin(y));
		Vec3 from = at.add(0, neck, 0);
		Vec3 middle = from.add(above.scale(up * pixel)).add(way(yaw, pitch).scale(4.3 * pixel));
		return new Gaze(who, at, from, yaw, pitch, middle.add(right.scale(-side * pixel)), middle.add(right.scale(side * pixel)), middle, false);
	}

	/** Somebody's; so many pixels above the chin and beside the nose are the eyes on their skin. */
	static Gaze of(Gamer.Now now, double up, double side) {
		return of('p', now.at().add(0, now.low() ? -0.3 : 0, 0), NECK, PIXEL, now.yaw(), now.pitch(), up, side);
	}

	static Gaze of(Ender ender, float t) {
		return of('e', ender.at, 2.3125, 1 / 16.0, ender.yaw(t), ender.pitch(t), 3.7, 2.5);
	}

	Vec3 middle() {
		return left.add(right).scale(0.5);
	}

	Gaze to(Vec3 goal, boolean caught) {
		return new Gaze(who, at, neck, yaw, pitch, left, right, goal, caught);
	}

	private static String numbers(Vec3 v) {
		return String.format(Locale.ROOT, "[%.4f,%.4f,%.4f]", v.x, v.y, v.z);
	}

	@Override
	public String toString() {
		return String.format(Locale.ROOT, "{\"who\":\"%c\",\"at\":%s,\"neck\":%s,\"yaw\":%.3f,\"pitch\":%.3f,\"left\":%s,\"right\":%s,\"goal\":%s,\"caught\":%b}", who, numbers(at), numbers(neck), yaw, pitch, numbers(left), numbers(right), numbers(goal), caught);
	}
}
