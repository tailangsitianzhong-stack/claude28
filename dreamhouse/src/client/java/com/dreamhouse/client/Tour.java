package com.dreamhouse.client;

import com.dreamhouse.Terrain;
import java.util.List;
import net.minecraft.core.BlockPos;

/** A walk around the place, a second at each spot. */
final class Tour extends Scene {
	Tour() {
		super(0, 0, 12);
		double y = Terrain.GROUND + 1.62;
		look(0, 35, y, -4, 0, y + 1, 0.5, 70);
		look(1, 3, y, 0.5, 36, y + 1, 0, 70);
		look(2, 45, y, 6, 34, y, 0, 70);
		look(3, 34, y, -4, 0, y + 9, 0.5, 70);
		look(4, 21, y, -3, 0, y + 11, 2, 70);
		look(5, 11.5, y, 1.1, 0, y + 10, 0.5, 70);
		look(6, -24, y + 7, 15, -3, y + 5, 0, 70);
		look(7, 34, y + 20, 30, 0, y + 9, 0, 70);
		look(8, 3, y, -27, -1, y + 6, 0, 70);
		look(9, -12, y + 22, 34, 20, y, 0, 70);
		look(10, 41, y, 1, 10, y + 5, -2, 70);
	}

	private void look(double when, double x, double y, double z, double ax, double ay, double az, double fov) {
		cut(when, at(x, y, z, x, y, z, ax, ay, az, ax, ay, az, fov), fov);
	}

	@Override
	void play(List<Role> cast) {
		cue(2.9, () -> {
			for (String part : new String[] {"after", "garden", "props", "hut", "front"}) {
				Terrain.built(part).forEach((pos, state) -> Changes.set(pos, state, false));
			}
		});
	}

	@Override
	long day(float t) {
		return t < 2.9 ? 1500 : 11200;
	}
}
