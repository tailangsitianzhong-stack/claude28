package com.highjump.test;

import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.world.phys.Vec3;

/**
 * A platform in a meadow, with a village behind it and a post that says how high it is.
 *
 * Places are told from the camera: a to its right, b up from the floor, c towards it, all from the middle of where the player stands.
 */
final class Stage {
	static final String SEED = "1";
	private static final int X = 710;
	private static final int Z = 816;
	static final int FLOOR = 74;
	private static final int TOP = 319 - FLOOR;

	private Stage() {}

	static Vec3 point(double a, double b, double c) {
		return new Vec3(X + 0.5 + c, FLOOR + b, Z + 0.5 - a);
	}

	static String at(double a, double b, double c) {
		Vec3 p = point(a, b, c);
		return p.x + " " + p.y + " " + p.z;
	}

	static String block(int a, int b, int c) {
		return (X + c) + " " + (FLOOR + b) + " " + (Z - a);
	}

	static void fill(TestServerContext server, int a, int b, int c, int a2, int b2, int c2, String what) {
		server.runCommand("fill " + block(a, b, c) + " " + block(a2, b2, c2) + " " + what);
	}

	/** Once: the post and its numbers. */
	static void post(TestServerContext server) {
		for (int b = 0; b < TOP; b++) {
			server.runCommand("setblock " + block(-2, b, -1) + (b % 2 == 0 ? " yellow_concrete" : " black_concrete"));
			server.runCommand("summon text_display " + at(-2, b + 0.18, -0.48) + " {Tags:[\"post\"],Rotation:[-90f,0f],text:{text:\"" + (b + 1) + "\",bold:true,color:\"" + (b % 2 == 0 ? "black" : "yellow")
					+ "\"},background:0,view_range:8f,brightness:{sky:15,block:15},transformation:{left_rotation:[0f,0f,0f,1f],right_rotation:[0f,0f,0f,1f],translation:[0f,0f,0f],scale:["
					+ (b < 99 ? "2.4f,2.4f,2.4f" : "1.8f,1.8f,1.8f") + "]}}");
		}
	}

	/** Before each take: the platform as new, and nobody on it. */
	static void clean(TestServerContext server) {
		server.runCommand("ride @p dismount");
		server.runCommand("kill @e[tag=stage]");
		server.runCommand("kill @e[type=item]");
		server.runCommand("clear @p");
		server.runCommand("effect clear @p jump_boost");
		fill(server, -7, 0, -7, 7, 12, 14, "air");
		fill(server, -5, -6, -6, 5, -2, 1, "stone_bricks");
		fill(server, -5, -1, -6, 5, -1, 1, "smooth_stone");
		for (int b = 0; b < 13; b++) {
			server.runCommand("setblock " + block(-2, b, -1) + (b % 2 == 0 ? " yellow_concrete" : " black_concrete"));
		}
	}
}
