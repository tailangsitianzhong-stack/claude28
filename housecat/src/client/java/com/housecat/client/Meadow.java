package com.housecat.client;

import com.housecat.Terrain;
import java.util.List;
import net.minecraft.world.phys.Vec3;

/** Nothing but the field around the house, to be put behind something else. Only for the film: CAT_MEADOW=x,up,z,yaw,pitch,fov and, after semicolons, more of those, one a second. */
final class Meadow extends Clip {
	static final String VIEWS = System.getenv("CAT_MEADOW");
	private static final double[][] ALL = VIEWS == null ? null : java.util.Arrays.stream(VIEWS.split(";")).map(one -> java.util.Arrays.stream(one.split(",")).mapToDouble(Double::parseDouble).toArray()).toArray(double[][]::new);

	Meadow() {
		super(0, 0, ALL.length > 1 ? ALL.length : 12);
	}

	@Override
	Shot shot(float t, boolean upright) {
		double[] v = ALL[ALL.length > 1 ? Math.clamp((int) t, 0, ALL.length - 1) : 0];
		// it goes a little to the side, all the while
		double yaw = Math.toRadians(v[3]);
		double aside = ALL.length > 1 ? 0 : (t - 6) * 0.09;
		return new Shot(new Vec3(v[0] - Math.cos(yaw) * aside, Terrain.GROUND + v[1], v[2] - Math.sin(yaw) * aside), (float) v[3], (float) v[4], 0, (float) v[5]);
	}

	@Override
	long day(float t) {
		return 2500;
	}

	@Override
	List<Role> cast() {
		return List.of();
	}
}
