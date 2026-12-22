package com.delversrealm.ruins;

import com.delversrealm.world.ModDimensions;
import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/** Remains of the city that once covered everything: pillars, arches, corners of houses, paved squares. */
public class RuinFragmentFeature extends Feature<NoneFeatureConfiguration> {
	public RuinFragmentFeature(Codec<NoneFeatureConfiguration> codec) {
		super(codec);
	}

	@Override
	public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
		WorldGenLevel level = context.level();
		BlockPos ground = context.origin();
		boolean taken = level.getLevel().dimension() == ModDimensions.ABYSSAL_KINGDOM ? AbyssSites.isBuilt(level.getLevel(), ground)
				: GreatRuins.horizontal(GreatRuins.at(level.getLevel(), ground.getX(), ground.getZ()).centre(), ground) < 32;
		if (taken || !level.getFluidState(ground).isEmpty() || !level.getBlockState(ground.below()).isSolidRender()) {
			return false;
		}
		RandomSource random = context.random();
		RuinBuilder b = new RuinBuilder(level, ground, Direction.from2DDataValue(random.nextInt(4)), RuinStyle.of(level, ground), random);
		switch (random.nextInt(5)) {
			case 0 -> pillars(b);
			case 1 -> arch(b);
			case 2, 3 -> house(b);
			default -> square(b);
		}
		b.finish();
		return true;
	}

	/** Free above, solid within a few blocks below: what follows the ground instead of hanging in the air. */
	private static boolean grounded(RuinBuilder b, int x, int z) {
		for (int y = 0; y >= -4; y--) {
			if (b.get(x, y, z).isSolidRender()) {
				return true;
			}
		}
		return false;
	}

	private static void column(RuinBuilder b, int x, int z, int height) {
		if (grounded(b, x, z)) {
			b.foundation(x, z, 0);
			b.pillar(x, 1, height, z);
		}
	}

	private static void pillars(RuinBuilder b) {
		for (int side = -1; side <= 1; side += 2) {
			for (int i = -1; i <= 1; i++) {
				if (b.random.nextInt(4) > 0) {
					column(b, side * 2, i * 4, 1 + b.random.nextInt(6));
				}
			}
		}
		// One that fell over.
		for (int i = 0; i < 4; i++) {
			if (b.get(-1 + i, 0, 1).isSolidRender() && b.get(-1 + i, 1, 1).canBeReplaced()) {
				b.set(-1 + i, 1, 1, i == 3 ? b.style.accent : b.style.pillar);
			}
		}
	}

	private static void arch(RuinBuilder b) {
		int height = 4 + b.random.nextInt(3);
		column(b, -3, 0, height);
		column(b, 3, 0, height);
		if (!grounded(b, -3, 0) || !grounded(b, 3, 0)) {
			return;
		}
		boolean broken = b.random.nextInt(3) == 0;
		for (int x = -3; x <= 3; x++) {
			if (!broken || x < 0 || x > 1) {
				b.brick(x, height + 1, 0);
				if (b.random.nextInt(3) > 0) {
					b.slab(x, height + 2, 0, SlabType.BOTTOM);
				}
			}
		}
		b.stairsUpsideDown(-2, height, 0, Direction.WEST);
		b.stairsUpsideDown(2, height, 0, Direction.EAST);
	}

	private static void house(RuinBuilder b) {
		int hx = 3 + b.random.nextInt(2);
		int hz = 3 + b.random.nextInt(2);
		for (int x = -hx; x <= hx; x++) {
			for (int z = -hz; z <= hz; z++) {
				if (!grounded(b, x, z)) {
					continue;
				}
				boolean wall = Math.abs(x) == hx || Math.abs(z) == hz;
				b.clear(x, z, 1, 4);
				if (!wall) {
					if (b.random.nextInt(4) > 0) {
						b.foundation(x, z, 0);
						b.tile(x, 0, z);
					}
					continue;
				}
				if (z == hz && Math.abs(x) <= 1) {
					continue; // the door
				}
				b.foundation(x, z, 0);
				// Highest in the back left corner.
				int height = Math.max(0, 5 - (x + hx + z + hz) / 3 - b.random.nextInt(2));
				for (int y = 1; y <= height; y++) {
					b.brick(x, y, z);
				}
				if (height > 0 && height < 4 && b.random.nextInt(3) == 0) {
					b.slab(x, height + 1, z, SlabType.BOTTOM);
				}
			}
		}
		if (b.get(-hx + 1, 0, -hz + 1).isSolidRender()) {
			if (b.random.nextInt(4) == 0) {
				b.chest(-hx + 1, 1, -hz + 1, Direction.EAST, b.style.chest());
			} else {
				b.pot(-hx + 1, 1, -hz + 1);
			}
		}
		if (b.get(1, 0, 0).isSolidRender()) {
			b.buried(1, 0, 0);
		}
	}

	private static void square(RuinBuilder b) {
		for (int x = -4; x <= 4; x++) {
			for (int z = -4; z <= 4; z++) {
				if (x * x + z * z <= 18 && b.random.nextInt(4) > 0 && b.get(x, 0, z).isSolidRender() && b.get(x, 1, z).canBeReplaced()) {
					b.tile(x, 0, z);
				}
			}
		}
		if (grounded(b, 0, 0)) {
			b.foundation(0, 0, 0);
			b.pillar(0, 1, 3, 0);
			b.set(0, 4, 0, b.style.wall);
			b.light(0, 5, 0);
			for (Direction d : Direction.Plane.HORIZONTAL) {
				if (b.get(d.getStepX(), 1, d.getStepZ()).canBeReplaced() && b.get(d.getStepX(), 0, d.getStepZ()).isSolidRender()) {
					b.stairs(d.getStepX(), 1, d.getStepZ(), d.getOpposite());
				}
			}
		}
		if (b.get(2, 0, 2).isSolidRender() && b.get(2, 1, 2).isAir()) {
			b.buried(2, 0, 2);
		}
	}
}
