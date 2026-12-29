package com.lastvillager.client;

import com.lastvillager.Stage;
import java.util.List;
import net.minecraft.world.phys.Vec3;

/** Only for a look around while the places are being built. */
final class Tour extends Clip {
	private final float each;
	private final long day;
	private final double[][] shots;
	private Fumes fumes;

	/** Each of the shots, some seconds long: from where to where, looking from where to where, how wide. */
	Tour(int stand, float from, float each, long day, double[]... shots) {
		super(stand, from, from + each * shots.length);
		this.each = each;
		this.day = day;
		this.shots = shots;
	}

	@Override
	Shot shot(float t, boolean upright) {
		int which = Math.clamp((int) ((t - from) / each), 0, shots.length - 1);
		double part = (t - from) / each - which;
		double[] now = shots[which];
		int east = stand == 0 ? 0 : Stage.LATER;
		Vec3 eye = new Vec3(now[0] + east, now[1], now[2]).lerp(new Vec3(now[3] + east, now[4], now[5]), part);
		Vec3 at = new Vec3(now[6] + east, now[7], now[8]).lerp(new Vec3(now[9] + east, now[10], now[11]), part);
		return Shot.of(eye, at, 0, (float) now[12]);
	}

	@Override
	long day(float t) {
		return day;
	}

	@Override
	List<Role> cast() {
		return List.of();
	}

	@Override
	void tick(float t) {
		if (stand == 1) {
			if (fumes == null) {
				fumes = new Fumes();
			}
			fumes.tick(Stage.LATER, Fumes.HOUSES.length);
		}
	}

	static double[] at(double... numbers) {
		return numbers;
	}
}
