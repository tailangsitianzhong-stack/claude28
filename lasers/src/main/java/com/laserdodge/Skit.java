package com.laserdodge;

import java.util.ArrayList;
import java.util.List;

/**
 * The sketch: Steve stands next to the player and dodges the same lasers, at first as anybody would, and then in ways that nobody can.
 * While the player still stares at him, there comes one that cannot be dodged. The waves of it are numbered from 0, so that the number
 * tells what Steve does about it.
 */
public final class Skit {
	/** Where Steve stands, and where the player begins. */
	public static final float STEVE = 1.1f;
	private static final float PLAYER = -0.9f;
	/** Who sees through their own eyes does not see who stands next to them: there he is some steps ahead. */
	private static final float AHEAD = 4.2f;

	/** What Steve does. */
	public enum Act {
		JUMP, DUCK, STEP, SPLITS, TURTLE, PAPER, LEGS_UP, HEAD_TOSS, PIECES, SHRINK
	}

	private record Step(Wave.Kind kind, float speed, int gap) {}

	private static final List<Step> STEPS = List.of(new Step(Wave.Kind.LOW, 0.55f, 36), new Step(Wave.Kind.HIGH, 0.55f, 36), new Step(Wave.Kind.SIDE, 0.6f, 36),
			new Step(Wave.Kind.LOW, 0.6f, 34), new Step(Wave.Kind.HIGH, 0.6f, 34), new Step(Wave.Kind.SIDE, 0.65f, 34), new Step(Wave.Kind.LOW, 0.65f, 34), new Step(Wave.Kind.HIGH, 0.65f, 40),
			new Step(Wave.Kind.NET, 0.6f, 58), new Step(Wave.Kind.LAST, 0.35f, 9999));

	/** Bars of the nets stand so far apart: room for an arm, a leg or a head. */
	public static final float BARS = 0.7f;
	public static final float LOWER = 1.1f;
	public static final float UPPER = 2.4f;
	/** Where the way through the net is, and the mouse hole in the last wall. */
	private static final float WAY = -1.0f;
	public static final float MOUSE = 0.24f;
	public static final float MOUSE_TALL = 0.42f;
	private static final float WALL = 5.2f;

	private Skit() {}

	/** How far ahead of the middle Steve is. */
	public static float ahead(Mode mode) {
		return mode.first() ? AHEAD : 0.0f;
	}

	static float player(Mode mode) {
		return mode.first() ? 0.0f : PLAYER;
	}

	/** The age of the last wave at which it is where Steve stands. */
	public static float lastReaches(Mode mode) {
		return (float) (Wave.STARTS - ahead(mode)) / STEPS.getLast().speed;
	}

	public static int size() {
		return STEPS.size();
	}

	static int gap(int id) {
		return STEPS.get(id).gap;
	}

	static Wave wave(int id, double playerX) {
		Step step = STEPS.get(id);
		float half = (float) Square.HALF;
		List<Beam> beams = new ArrayList<>();
		float from = 0.0f;
		switch (step.kind) {
			case LOW -> beams.add(new Beam(-half, Wave.KNEE, half, Wave.KNEE));
			case HIGH -> beams.add(new Beam(-half, Wave.BROW, half, Wave.BROW));
			case SIDE -> {
				float at = (float) Math.clamp(playerX, -3.2, 3.2);
				beams.add(upright(at, Wave.TALL));
				// so that the player stays close to the middle
				beams.add(upright(at > -0.6f ? at + 1.1f : at - 1.1f, Wave.TALL));
				if (Act.values()[id] == Act.PAPER) { // one on each side of him, with less between them than he is wide
					beams.add(upright(STEVE - 0.2f, Wave.TALL));
					beams.add(upright(STEVE + 0.2f, Wave.TALL));
				} else {
					beams.add(upright(STEVE, Wave.TALL));
				}
			}
			case NET -> {
				from = WAY;
				frame(beams, WAY, Wave.HOLE, 2.3f);
				bars(beams, WAY, Wave.HOLE);
			}
			case LAST -> {
				from = STEVE;
				frame(beams, STEVE, MOUSE, MOUSE_TALL);
				bars(beams, STEVE, MOUSE);
				beams.add(new Beam(STEVE - BARS / 2.0f, 0.75f, STEVE + BARS / 2.0f, 0.75f));
			}
			default -> throw new IllegalStateException();
		}
		return new Wave(id, step.kind, step.speed, from, 0, beams);
	}

	private static Beam upright(float x, float tall) {
		return new Beam(x, 0.0f, x, tall);
	}

	private static void frame(List<Beam> beams, float x, float half, float top) {
		beams.add(upright(x - half, top));
		beams.add(upright(x + half, top));
		beams.add(new Beam(x - half, top, x + half, top));
	}

	/** Everything but the hole; Steve is always in the middle between two bars. */
	private static void bars(List<Beam> beams, float hole, float half) {
		for (int i = -10; i <= 6; i++) {
			float x = STEVE + (i + 0.5f) * BARS;
			if (Math.abs(x) <= WALL && Math.abs(x - hole) > half + 0.1f) {
				beams.add(upright(x, 3.0f));
			}
		}
		for (float y : new float[] {LOWER, UPPER}) {
			if (half > BARS / 2.0f) {
				beams.add(new Beam(-WALL, y, hole - half, y));
				beams.add(new Beam(hole + half, y, WALL, y));
			} else {
				beams.add(new Beam(-WALL, y, WALL, y));
			}
		}
	}
}
