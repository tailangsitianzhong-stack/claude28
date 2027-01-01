package com.babyoil;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** A ring that grows: behind it nobody is turned and there is no oil. */
final class Wave {
	private static final double FAST = 0.7;
	private static final int HIGH = 24;
	private final ServerLevel level;
	private final Vec3 from;
	private final double end;
	private double r;

	Wave(ServerLevel level, Vec3 from, double end) {
		this.level = level;
		this.from = from;
		this.end = end;
	}

	/** True when it is over. */
	boolean tick() {
		double before = r;
		r += FAST;
		for (LivingEntity one : Plague.between(level, from, r)) {
			Plague.cure(one);
		}
		int wide = (int) Math.ceil(r), y = (int) Math.floor(from.y);
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		for (int dx = -wide; dx <= wide; dx++) {
			// only the ring, on both sides of it
			double out = Math.sqrt(Math.max(0, r * r - dx * dx)), in = Math.sqrt(Math.max(0, before * before - dx * dx));
			for (int side = -1; side <= 1; side += 2) {
				for (int dz = (int) Math.floor(in) - 1; dz <= Math.ceil(out); dz++) {
					int x = (int) Math.floor(from.x) + dx, z = (int) Math.floor(from.z) + side * dz;
					if (dz < 0 || !level.hasChunk(x >> 4, z >> 4)) {
						continue;
					}
					for (int dy = -HIGH; dy <= HIGH; dy++) {
						Oil.clean(level, pos.set(x, y + dy, z), true);
					}
				}
			}
		}
		int many = (int) Math.min(60, 6 + r * 2);
		for (int i = 0; i < many; i++) {
			double way = level.getRandom().nextDouble() * 2 * Math.PI, x = from.x + Math.cos(way) * r, z = from.z + Math.sin(way) * r;
			int top = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, (int) Math.floor(x), (int) Math.floor(z));
			level.sendParticles(i % 2 == 0 ? ParticleTypes.END_ROD : ParticleTypes.BUBBLE_POP, x, top + 0.3, z, 2, 0.2, 0.3, 0.2, 0.03);
		}
		if ((int) (r / 10) != (int) (before / 10)) {
			level.playSound(null, from.x, from.y, from.z, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.AMBIENT, 4, 0.7F + (float) (r / end) * 0.8F);
		}
		return r >= end;
	}
}
