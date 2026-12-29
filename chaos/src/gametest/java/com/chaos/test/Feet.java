package com.chaos.test;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.TestInput;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** Two fingers on W, A, S and D: goes from place to place with whichever keys lead there, wherever the eyes are at that moment. */
final class Feet {
	private final ClientGameTestContext context;
	private final Deque<Vec3> way = new ArrayDeque<>();
	private final boolean[] down = new boolean[5];
	private boolean runs;
	private int jumps;
	private boolean digs;

	Feet(ClientGameTestContext context) {
		this.context = context;
	}

	void go(boolean runs, List<Vec3> places) {
		this.runs = runs;
		way.clear();
		way.addAll(places);
	}

	/** The same way, but no longer in a hurry. */
	void slower() {
		runs = false;
	}

	void stop() {
		way.clear();
	}

	void jump() {
		jumps = 2;
	}

	/** W, S, D, A, space, control and the button of the mouse, as somebody held them. */
	void press(double[] keys) {
		TestInput input = context.getInput();
		for (int key = 0; key < 4; key++) {
			set(input, key, keys[key] > 0);
		}
		set(input, 4, keys[5] > 0);
		if (keys[4] > 0) {
			jumps = 2;
			input.holdKey(options -> options.keyJump);
		} else if (jumps > 0) {
			jumps = 0;
			input.releaseKey(options -> options.keyJump);
		}
		if (digs != keys[6] > 0) {
			digs = !digs;
			if (digs) {
				input.holdMouse(0);
			} else {
				input.releaseMouse(0);
			}
		}
	}

	void tick() {
		double[] me = context.computeOnClient(client -> client.player == null ? null : new double[] {client.player.getX(), client.player.getZ(), client.player.getYRot(), client.player.horizontalCollision && client.player.onGround() ? 1 : 0});
		if (me == null) {
			return;
		}
		while (!way.isEmpty() && Math.hypot(way.getFirst().x - me[0], way.getFirst().z - me[1]) < (way.size() > 1 ? 0.7 : 0.35)) {
			way.removeFirst();
		}
		boolean[] now = new boolean[5];
		if (!way.isEmpty()) {
			double turned = Mth.wrapDegrees(Math.toDegrees(Math.atan2(-(way.getFirst().x - me[0]), way.getFirst().z - me[1])) - me[2]);
			double side = Math.abs(turned);
			now[0] = side < 67.5;
			now[1] = side > 112.5;
			now[2] = turned > 22.5 && side < 157.5;
			now[3] = turned < -22.5 && side < 157.5;
			now[4] = runs && now[0];
			if (me[3] > 0) {
				jumps = 2;
			}
		}
		TestInput input = context.getInput();
		set(input, 0, now[0]);
		set(input, 1, now[1]);
		set(input, 2, now[2]);
		set(input, 3, now[3]);
		set(input, 4, now[4]);
		if (jumps == 2) {
			input.holdKey(options -> options.keyJump);
		} else if (jumps == 1) {
			input.releaseKey(options -> options.keyJump);
		}
		jumps = Math.max(0, jumps - 1);
	}

	private void set(TestInput input, int key, boolean now) {
		if (down[key] == now) {
			return;
		}
		down[key] = now;
		java.util.function.Function<net.minecraft.client.Options, net.minecraft.client.KeyMapping> which = options -> switch (key) {
			case 0 -> options.keyUp;
			case 1 -> options.keyDown;
			case 2 -> options.keyRight;
			case 3 -> options.keyLeft;
			default -> options.keySprint;
		};
		if (now) {
			input.holdKey(which);
		} else {
			input.releaseKey(which);
		}
	}
}
