package com.overbuilt.client;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * How something is put together, as in a cartoon: blocks fly out of a hand and hop into their places, whole parts come from somewhere and
 * hit, and each time all of it wobbles. All places are those of the rig.
 */
final class Works {
	/** Where a whole part is on its way, by how much of the way is done; at 1 it is where it belongs. */
	interface Way {
		Matrix4f at(float part);
	}

	/** Thrown one by one, or growing where they are, or null: all at once. */
	private static final float FLIES = 0.26f;

	static final class Step {
		private final float when;
		private final float lasts;
		private final boolean grows;
		private final Way way;
		private final Vector3f touch;
		private final Vector3f along;

		private Step(double when, double lasts, boolean grows, Way way, Vector3f touch, Vector3f along) {
			this.when = (float) when;
			this.lasts = (float) lasts;
			this.grows = grows;
			this.way = way;
			this.touch = touch;
			this.along = along;
		}

		/** When all of it is there. */
		float ends() {
			return way != null ? when + lasts : when + lasts + FLIES + 0.03f;
		}
	}

	private final Map<String, Step> steps = new HashMap<>();
	private final List<float[]> hits = new ArrayList<>();
	private Function<Float, Vector3f> hand;
	private float bursts = Float.MAX_VALUE;
	private Vector3f middle;
	private boolean everywhere;

	Works hand(Function<Float, Vector3f> hand) {
		this.hand = hand;
		return this;
	}

	/** Its blocks come out of the hand from then on, for so long. */
	Works thrown(double when, double lasts, String... parts) {
		for (String part : parts) {
			steps.put(part, new Step(when, lasts, false, null, null, null));
		}
		return this;
	}

	/** Its blocks pop up from below. */
	Works grows(double when, double lasts, String... parts) {
		for (String part : parts) {
			steps.put(part, new Step(when, lasts, true, null, null, null));
		}
		return this;
	}

	/** They come that way together, touch the rest there and are squeezed along that. */
	Works comes(double when, double lasts, double much, Vector3f touch, Vector3f along, Way way, String... parts) {
		for (String part : parts) {
			steps.put(part, new Step(when, lasts, false, way, touch, along));
		}
		return hit(when + lasts, much);
	}

	/** All of it wobbles. */
	Works hit(double when, double much) {
		hits.add(new float[] {(float) when, (float) much});
		return this;
	}

	/** Then it flies to pieces, away from there. */
	Works bursts(double when, Vector3f middle) {
		bursts = (float) when;
		this.middle = middle;
		return this;
	}

	/** Then it flies to pieces to all sides, and nothing falls down. */
	Works explodes(double when) {
		everywhere = true;
		return bursts(when, new Vector3f(0.5f, 0, 0.5f));
	}

	Step step(String part) {
		return steps.get(part);
	}

	/** Falls from so high. */
	static Way falls(double high, Vector3f touch) {
		return u -> new Matrix4f().translate(0, (float) high * (1 - u * u), 0).translate(touch).scale(1 - 0.12f * u, 1 + 0.3f * u, 1 - 0.12f * u).translate(-touch.x, -touch.y, -touch.z);
	}

	/** Comes from there, turning around itself so many times. */
	static Way flies(double x, double y, double z, double turns, Vector3f touch) {
		return u -> {
			float left = 1 - u * u;
			return new Matrix4f().translate((float) x * left, (float) y * left, (float) z * left).translate(touch).rotateX((float) (turns * Math.PI * 2 * (1 - u))).translate(-touch.x, -touch.y, -touch.z);
		};
	}

	/** Hangs on something high above and swings while it is let down. */
	static Way hangs(double high, double from) {
		return u -> {
			float down = (1 - u) * (1 - u);
			float swings = (float) Math.toRadians(13 * Math.cos(u * 7) * (1 - u));
			return new Matrix4f().translate(0, (float) high * down, 0).translate(0.5f, (float) from, 0.5f).rotateZ(swings).rotateX(swings * 0.4f).translate(-0.5f, (float) -from, -0.5f);
		};
	}

	private static float bounces(float ago, float much, float fades, float often) {
		return ago < 0 || ago > 1.2f ? 0 : much * (float) (Math.exp(-ago * fades) * Math.cos(ago * often));
	}

	/** How all of it is squeezed. */
	Matrix4f wobble(float t) {
		float by = 0;
		for (float[] one : hits) {
			by += bounces(t - one[0], one[1], 6.5f, 21);
		}
		return new Matrix4f().translate(0.5f, 0, 0.5f).scale(1 + by * 0.5f, 1 - by, 1 + by * 0.5f).translate(-0.5f, 0, -0.5f);
	}

	/** Where the part is, or null if it is not there yet. */
	Matrix4f place(Step step, float t) {
		if (step == null) {
			return new Matrix4f();
		}
		if (t < step.when) {
			return null;
		}
		if (step.way == null) {
			return new Matrix4f();
		}
		if (t < step.ends()) {
			return step.way.at((t - step.when) / step.lasts);
		}
		float by = bounces(t - step.ends(), 0.3f, 9, 30);
		return new Matrix4f().translate(step.touch).mul(stretch(step.along, 1 - by, 1 + by * 0.5f)).translate(-step.touch.x, -step.touch.y, -step.touch.z);
	}

	/** Whether its blocks move one by one. */
	boolean loose(Step step, float t) {
		return t >= bursts || step != null && step.way == null && t < step.ends() + 0.25f;
	}

	/** So much along that and so much across. */
	private static Matrix4f stretch(Vector3f d, float along, float across) {
		float k = along - across;
		return new Matrix4f(across + k * d.x * d.x, k * d.x * d.y, k * d.x * d.z, 0, k * d.x * d.y, across + k * d.y * d.y, k * d.y * d.z, 0, k * d.x * d.z, k * d.y * d.z, across + k * d.z * d.z, 0, 0, 0, 0, 1);
	}

	private static float noise(float x, float y, float z, int which) {
		double noise = Math.sin(x * 12.9898 + y * 78.233 + z * 37.719 + which * 17.13) * 43758.5453;
		return (float) (noise - Math.floor(noise));
	}

	/** The block of a part that is there on the way to its place; the order is from 0 to 1. Null if one cannot see it. */
	Matrix4f block(Step step, float t, float x, float y, float z, float order, Matrix4f part) {
		Matrix4f m = new Matrix4f();
		if (t >= bursts) {
			if (everywhere) {
				float ago = t - bursts;
				Vector3f out = new Vector3f(x + 0.5f - middle.x, y + 0.5f - middle.y, z + 0.5f - middle.z);
				float far = Math.max(out.length(), 0.1f);
				// quick at first; what was outside flies ahead
				float by = (1 - (float) Math.exp(-ago * 6)) * (3 + far * 0.7f) + ago * (6 + far * (0.6f + 2.2f * noise(x, y, z, 4)));
				// most of it burns up on the way
				float lasts = noise(x, y, z, 7) > 0.93f ? 9 : 0.5f + 1.3f * noise(x, y, z, 8);
				float size = 1 - (float) Math.pow(Math.min(1, ago / lasts), 3);
				if (size <= 0) {
					return null;
				}
				out.div(far).add(noise(x, y, z, 2) * 0.5f - 0.25f, noise(x, y, z, 3) * 0.5f - 0.25f, noise(x, y, z, 6) * 0.5f - 0.25f).mul(by);
				float turn = ago * (1 + 5 * noise(x, y, z, 5));
				return m.translate(x + out.x + 0.5f, y + out.y + 0.5f, z + out.z + 0.5f).rotateXYZ(turn, turn * 0.7f, turn * 0.4f).scale(size).translate(-0.5f, -0.5f, -0.5f);
			}
			float ago = t - bursts - 0.12f * noise(x, y, z, 1);
			if (ago > 1.5f) {
				return null;
			}
			if (ago > 0) {
				Vector3f away = new Vector3f(x - middle.x, 0, z - middle.z);
				away.add(noise(x, y, z, 2) * 4 - 2, 0, noise(x, y, z, 3) * 4 - 2).normalize(5 + 12 * noise(x, y, z, 4));
				float turn = ago * (5 + 9 * noise(x, y, z, 5));
				return m.translate(x + away.x * ago + 0.5f, y + (3 + 9 * noise(x, y, z, 6)) * ago - 16 * ago * ago + 0.5f, z + away.z * ago + 0.5f).rotateXYZ(turn, turn * 0.7f, turn * 0.4f).translate(-0.5f, -0.5f, -0.5f);
			}
		}
		if (step == null) {
			return m.translate(x, y, z);
		}
		float starts = step.when + step.lasts * order;
		if (t < starts) {
			return null;
		}
		if (step.grows) {
			float u = Math.min((t - starts) / 0.22f, 1) - 1;
			float size = 1 + 2.7f * u * u * u + 1.7f * u * u;
			return m.translate(x + 0.5f, y, z + 0.5f).scale(2 - Math.max(size, 0.3f), Math.max(size, 0.01f), 2 - Math.max(size, 0.3f)).translate(-0.5f, 0, -0.5f);
		}
		float u = (t - starts) / FLIES;
		if (u < 1) {
			Vector3f from = new Matrix4f(part).invert().transformPosition(hand.apply(starts));
			Vector3f to = new Vector3f(x + 0.5f, y + 0.5f, z + 0.5f);
			Vector3f way = new Vector3f(to).sub(from);
			float far = way.length();
			float bow = (float) Math.sin(Math.PI * u) * far * 0.24f;
			Vector3f at = new Vector3f(way).mul(u * (1.35f - 0.35f * u)).add(from).add((noise(x, y, z, 2) - 0.5f) * bow, (0.4f + noise(x, y, z, 3)) * bow, (noise(x, y, z, 4) - 0.5f) * bow);
			float size = 0.1f + 0.95f * u * u; // small in the hand, or they would all be one lump
			float turn = (1 - u) * (4 + 5 * noise(x, y, z, 5));
			return m.translate(at).mul(stretch(way.div(far), 1.4f - 0.4f * u, 0.95f + 0.05f * u)).rotateXYZ(turn, turn * 0.8f, 0).scale(size).translate(-0.5f, -0.5f, -0.5f);
		}
		float by = bounces(t - starts - FLIES, 0.42f, 13, 32);
		return m.translate(x + 0.5f, y, z + 0.5f).scale(1 + by * 0.6f, 1 - by, 1 + by * 0.6f).translate(-0.5f, 0, -0.5f);
	}

	/** A wheel is put on when the rest is there: how big it is and how much further it has turned; null if it is not there yet. */
	float[] wheel(Step step, float t, int which, boolean still) {
		if (t >= bursts) {
			return null;
		}
		if (step == null || step.way != null) {
			return new float[] {1, 0};
		}
		float ago = t - step.ends() - 0.02f - (still ? 0.012f : 0.05f) * (which % 12);
		return ago < 0 ? null : new float[] {1 + 1.2f * (float) Math.exp(-ago * 13), -14 * (float) Math.exp(-ago * 4)};
	}
}
