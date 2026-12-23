package com.delversrealm.enemy;

import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import com.delversrealm.block.ModBlocks;

/** What the red crystals of the Crimson Soul do: grow out of the floor and draw in life. */
public final class Blood {
	public static final ParticleOptions RED = new DustParticleOptions(0xE0243C, 1.2f);
	static final ParticleOptions BRIGHT = new DustParticleOptions(0xFF8A94, 0.9f);

	private Blood() {}

	/** Splinters of red crystal. */
	static ParticleOptions splinters() {
		return new BlockParticleOption(ParticleTypes.BLOCK, ModBlocks.BLOOD_CRYSTAL.defaultBlockState());
	}

	/** Life that runs from one body to another. */
	static void drain(ServerLevel level, Entity from, Entity to) {
		Vec3 a = from.getBoundingBox().getCenter();
		Vec3 b = to.getBoundingBox().getCenter();
		int dots = Math.max(4, (int) Math.ceil(a.distanceTo(b) / 0.3));
		for (int i = 0; i <= dots; i++) {
			double k = (double) i / dots;
			Vec3 p = a.lerp(b, k).add(0.0, Math.sin(k * Math.PI) * 0.5, 0.0);
			level.sendParticles(i % 3 == 0 ? BRIGHT : RED, p.x, p.y, p.z, 1, 0.03, 0.03, 0.03, 0.0);
		}
	}

	/** Crystal breaks out of a round piece of the floor: a great spike in the middle and smaller ones around it. */
	static void erupt(ServerLevel level, Vec3 floor, double radius) {
		CrystalSpike.grow(level, floor, (float) (0.9 + radius * 0.5));
		int around = (int) Math.round(radius * 4.0);
		double turn = level.getRandom().nextDouble() * Math.PI;
		for (int i = 0; i < around; i++) {
			double angle = turn + Math.PI * 2.0 * i / around;
			CrystalSpike.grow(level, floor.add(Math.cos(angle) * radius * 0.7, 0.0, Math.sin(angle) * radius * 0.7), 0.7f + level.getRandom().nextFloat() * 0.5f);
		}
		level.sendParticles(splinters(), floor.x, floor.y + 0.3, floor.z, 20, radius / 2.0, 0.3, radius / 2.0, 0.1);
		level.playSound(null, floor.x, floor.y, floor.z, SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.HOSTILE, 1.2f, 0.6f);
	}

	/** The floor below a point, or the point itself if there is none near. */
	static Vec3 floorBelow(ServerLevel level, Vec3 at, Entity who) {
		HitResult hit = level.clip(new ClipContext(at.add(0.0, 0.5, 0.0), at.add(0.0, -5.0, 0.0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, who));
		return hit.getType() == HitResult.Type.MISS ? at : hit.getLocation();
	}
}
