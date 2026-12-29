package com.topfive.client;

import java.util.List;
import net.minecraft.util.Mth;

/** A skeleton that shows what it can do, until there is something better. */
final class Trial extends Clip {
	private final Bones bones;

	Trial(int set, int first, int end, int wide, Bones bones) {
		super(set, first, end, wide);
		this.bones = bones;
	}

	@Override
	Shot shot(float t) {
		return Shot.of(here(1.2, 1.7, 4), here(0, 1.05, 0), 6 * Mth.sin(t), 45);
	}

	@Override
	List<Role> cast() {
		return List.of(new Skeleton(bones, t -> {
			double a = Math.sin(t * 5);
			double b = Math.cos(t * 5);
			return stands(0.1 * a, 0, 0, 10).lean(4 * b, 6 * a, 0).chest(10 * b, 12 * a, -14 * a).head(6 * b, 25 * a, 8 * a).jaw(14 + 14 * b)
					.right(70 + 60 * a, 30, 0, 60 + 40 * b).left(70 - 60 * a, 30, 0, 60 - 40 * b).legs(18 + 14 * a, 8, 22 + 20 * a, 18 - 14 * a, 8, 22 - 20 * a);
		}));
	}
}
