package com.checkmate.client;

import com.checkmate.Stage;
import com.checkmate.Terrain;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** The board and all that stands on it. White sits in the east. */
final class Board implements Role {
	static final double HIGH = 0.8125;
	private static final Vec3 MIDDLE = new Vec3(Stage.X, Terrain.GROUND + HIGH, Stage.Z);

	/** To where, on which way, and whether it hurries only at the end of it. */
	private record Hop(double when, double lasts, Vec3 to, double high, boolean slams) {}

	static final class Man {
		private final char kind;
		private final boolean black;
		private final Vec3 start;
		private final float turned;
		private final float light;
		private final List<Hop> hops = new ArrayList<>();
		private double from = -9;
		private double until = 999;
		private double falls = 999;

		private Man(char kind, boolean black, Vec3 start, float turned, float light) {
			this.kind = kind;
			this.black = black;
			this.start = start;
			this.turned = turned;
			this.light = light;
		}

		Man hop(double when, double lasts, Vec3 to, double high) {
			hops.add(new Hop(when, lasts, to, high, false));
			return this;
		}

		Man slam(double when, double lasts, Vec3 to) {
			hops.add(new Hop(when, lasts, to, 0, true));
			return this;
		}

		/** Only from then on it is there. */
		Man from(double when) {
			from = when;
			return this;
		}

		Man until(double when) {
			until = when;
			return this;
		}

		/** Tips over. */
		Man falls(double when) {
			falls = when;
			return this;
		}

		private Vec3 on(double t) {
			Vec3 at = start;
			for (Hop hop : hops) {
				if (t <= hop.when) {
					break;
				}
				double u = Math.min(1, (t - hop.when) / hop.lasts);
				double part = hop.slams ? u * u : u * u * (3 - 2 * u);
				at = at.lerp(hop.to, part).add(0, hop.high * 4 * u * (1 - u), 0);
			}
			return at;
		}

		/** In the world. */
		Vec3 at(float t) {
			return on(t).add(MIDDLE);
		}
	}

	private final List<Man> men = new ArrayList<>();
	/** When somebody bangs on it. */
	private double bang = 999;

	/** By the letter and the number it has. */
	static Vec3 square(String name) {
		return new Vec3(0.875 - (name.charAt(1) - '1') * 0.25, 0, 0.875 - (name.charAt(0) - 'a') * 0.25);
	}

	/** The same in the world, that much above the board. */
	static Vec3 square(String name, double up) {
		return square(name).add(MIDDLE).add(0, up, 0);
	}

	Man put(char kind, boolean black, Vec3 at) {
		// nobody puts them down quite straight
		float turned = (black ? 90 : -90) + (Mth.sin(men.size() * 37.7f) * 7);
		Man man = new Man(kind, black, at.add(Mth.sin(men.size() * 11.3f) * 0.012, 0, Mth.sin(men.size() * 17.9f) * 0.012), turned, 0.5f + 0.5f * Mth.sin(men.size() * 5.1f));
		men.add(man);
		return man;
	}

	Man put(char kind, boolean black, String at) {
		return put(kind, black, square(at));
	}

	void bang(double when) {
		bang = when;
	}

	@Override
	public Vec3 at(float t) {
		return MIDDLE;
	}

	@Override
	public void draw(float t, PoseStack poses, SubmitNodeCollector nodes, int light, CameraRenderState camera) {
		Pieces.table(HIGH, poses, nodes, light);
		for (Man man : men) {
			if (t < man.from || t >= man.until) {
				continue;
			}
			Vec3 at = man.on(t);
			double jump = (t - bang) / (0.13 + 0.07 * man.light);
			double up = jump > 0 && jump < 1 ? (0.03 + 0.05 * man.light) * 4 * jump * (1 - jump) : 0;
			poses.pushPose();
			poses.translate(at.x, 0.002, at.z);
			if (at.y > -0.07) {
				Pieces.shade((float) (at.y + up), poses, nodes, light);
			}
			poses.translate(0, at.y + up, 0);
			double fell = t - man.falls;
			if (fell > 0) {
				// slowly at first, then it lies, after it has jumped up once more
				double over = Math.min(1, Math.pow(fell / 0.42, 2.4));
				double back = (fell - 0.42) / 0.16;
				float angle = (float) (over * 90 - (back > 0 && back < 1 ? 9 * 4 * back * (1 - back) : 0));
				poses.translate(0, 0, -0.1);
				poses.mulPose(Axis.XP.rotationDegrees(-angle));
				poses.translate(0, 0, 0.1);
			}
			poses.mulPose(Axis.YP.rotationDegrees(man.turned));
			Pieces.draw(man.kind, man.black, poses, nodes, light);
			poses.popPose();
		}
	}
}
