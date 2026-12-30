package com.overbuilt.client;

import com.overbuilt.Terrain;
import java.util.List;
import java.util.function.Function;
import net.minecraft.world.phys.Vec3;

/** All of them, one after the other. */
final class Gallery extends Scene {
	private static final double Y = Terrain.GROUND;
	private static final float[] FROM = {0, 2, 4, 6.5f, 9, 13};
	private static final double[] HIGH = {4, 11, 20, 42, 118};
	private static final double[] FAR = {6, 14, 27, 48, 125};
	private static final Vec3 AT = new Vec3(0.5, Y, 0.5);

	Gallery() {
		super(0, 0, 16);
	}

	private static int which(float t) {
		int i = 0;
		while (i < 4 && t >= FROM[i + 1]) {
			i++;
		}
		return i;
	}

	@Override
	Shot shot(float t, boolean upright) {
		if (t >= 13) {
			double u = (t - 13) / 3;
			return Shot.of(new Vec3(24 + 14 * u, Y + 3 + 15 * u, 5), new Vec3(-20, Y + 20 + 6 * u, 1), 0, upright ? 95 : 80);
		}
		int i = which(t);
		double u = (t - FROM[i]) / (FROM[i + 1] - FROM[i]);
		double turn = Math.toRadians(-70 + 80 * u);
		Vec3 eye = AT.add(Math.sin(turn) * FAR[i], i == 4 ? 14 + 40 * u : HIGH[i] * (0.3 + 0.3 * u) + 1, Math.cos(turn) * FAR[i]);
		return Shot.of(eye, AT.add(0, HIGH[i] * 0.5, 0), 0, upright ? 90 : 62);
	}

	@Override
	void play(List<Role> cast) {
		Function<Float, Vec3> eye = t -> shot(t, false).eye();
		Rig[] rigs = {Robots.first(), Robots.second(), Robots.third(), Robots.fourth(), Robots.fifth()};
		Gamer steve = new Gamer(0, 16, 15.5, Y, 3.5, -90, 0, 1).sneak(13, 13.15, 13.3, 13.45, 13.6, 13.75, 13.9, 14.05, 14.2, 14.35, 14.5, 14.65, 14.8, 14.95, 15.1, 15.25, 15.4, 15.55);
		Gamer me = new Gamer(0, 16, 14.5, Y, 7.5, -90, 0, 1).sneak(13.1, 13.2, 13.35, 13.5, 13.7, 13.8, 14, 14.1, 14.3, 14.4, 14.6, 14.7, 14.9, 15);
		cast.add(new Friend(Friend.STEVE, steve, t -> net.minecraft.world.item.ItemStack.EMPTY).there(t -> t >= 13));
		cast.add(new Friend(Friend.MINER, me, t -> net.minecraft.world.item.ItemStack.EMPTY).there(t -> t >= 13));
		for (int i = 0; i < 5; i++) {
			int one = i;
			cast.add(new Robot(rigs[i], eye, t -> {
				if (t >= 13) {
					// all in a row
					Vec3 at = new Vec3[] {v(13.5, Y, 0.5), v(8.5, Y, 11.5), v(-6.5, Y, -14.5), v(-26.5, Y, 24.5), v(-84, Y - 16, -18)}[one];
					double low = 0.5 - 0.5 * Math.cos(t * 2 * Math.PI / 0.7 + one);
					return new Robot.Now(at, one == 4 ? -80 : -90, one == 0 ? Moves.first(t, low) : one == 1 ? Moves.two(t, low, 11, 0.6) : one == 2 ? Moves.four(t, low, 18, 4.5, 0, 0) : one == 3 ? Moves.two(t, low, 40, 2) : Moves.four(t, low * 0.6, 100, 16, 0, 0), t * 2.5f, 1, 0);
				}
				if (which(t) != one) {
					return null;
				}
				float u = t - FROM[one];
				float half = (FROM[one + 1] - FROM[one]) / 2;
				double low = u > half * 1.2 ? 0.5 - 0.5 * Math.cos((u - half * 1.2) * 2 * Math.PI / 0.6) : 0;
				Rig.Stance stance = switch (one) {
					case 0 -> Moves.first(t, low);
					case 1 -> Moves.two(t, low, 11, 0.6);
					case 2 -> Moves.four(t, low, 18, 4.5, u, 5);
					case 3 -> Moves.two(t, low, 40, 2);
					default -> Moves.four(t, 0, 100, 16, u * 0.4, 22);
				};
				return new Robot.Now(AT, 0, stance, u * 2.5f, one == 1 || one == 3 ? Math.min(1, u / half) : 1, one == 4 ? Shot.smooth(2, 4, u) : 0);
			}));
		}
	}

	@Override
	long day(float t) {
		return 2500;
	}
}
