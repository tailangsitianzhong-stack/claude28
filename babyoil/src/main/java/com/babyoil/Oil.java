package com.babyoil;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** What oil and soap do where they land. */
public final class Oil {
	private Oil() {
	}

	/** turns: whether the mobs that it hits turn. */
	public static void splash(ServerLevel level, Vec3 at, double wide, boolean turns) {
		RandomSource random = level.getRandom();
		int r = (int) Math.ceil(wide);
		BlockPos middle = BlockPos.containing(at);
		for (BlockPos pos : BlockPos.betweenClosed(middle.offset(-r, -1, -r), middle.offset(r, 1, r))) {
			double d = Math.hypot(pos.getX() + 0.5 - at.x, pos.getZ() + 0.5 - at.z);
			if (d < wide * (0.75 + 0.35 * random.nextDouble())) {
				PuddleBlock.pour(level, pos.immutable());
			}
		}
		drops(level, at, 40, wide * 0.35);
		level.playSound(null, at.x, at.y, at.z, SoundEvents.SLIME_BLOCK_BREAK, SoundSource.BLOCKS, 1, 0.8F);
		level.playSound(null, at.x, at.y, at.z, SoundEvents.HONEY_BLOCK_BREAK, SoundSource.BLOCKS, 1, 0.9F);
		if (turns) {
			for (Mob mob : level.getEntitiesOfClass(Mob.class, AABB.ofSize(at, 3.4, 3.4, 3.4))) {
				Plague.turn(mob);
			}
		}
	}

	public static void drops(ServerLevel level, Vec3 at, int many, double wide) {
		level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, BabyOil.POOL.defaultBlockState()), at.x, at.y + 0.2, at.z, many, wide, 0.25, wide, 0.1);
	}

	/** Cures whoever is near, and the floor. */
	public static void wash(ServerLevel level, Vec3 at, double wide) {
		for (LivingEntity one : level.getEntitiesOfClass(LivingEntity.class, AABB.ofSize(at, 2 * wide, 2 * wide, 2 * wide))) {
			if (one instanceof Mob || one instanceof Player) {
				Plague.cure(one);
			}
		}
		int r = (int) Math.ceil(wide);
		BlockPos middle = BlockPos.containing(at);
		for (BlockPos pos : BlockPos.betweenClosed(middle.offset(-r, -2, -r), middle.offset(r, 2, r))) {
			if (pos.distToCenterSqr(at) < wide * wide) {
				clean(level, pos, false);
			}
		}
		foam(level, at, wide);
		level.playSound(null, at.x, at.y, at.z, SoundEvents.GENERIC_SPLASH, SoundSource.BLOCKS, 0.5F, 1.5F);
		level.playSound(null, at.x, at.y, at.z, SoundEvents.BUBBLE_COLUMN_BUBBLE_POP, SoundSource.BLOCKS, 1, 1);
	}

	public static void foam(ServerLevel level, Vec3 at, double wide) {
		level.sendParticles(ParticleTypes.BUBBLE_POP, at.x, at.y + 0.4, at.z, 50, wide * 0.4, 0.5, wide * 0.4, 0.05);
		level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.PINK_CONCRETE_POWDER.defaultBlockState()), at.x, at.y + 0.3, at.z, 14, wide * 0.3, 0.3, wide * 0.3, 0.1);
		level.sendParticles(ParticleTypes.CLOUD, at.x, at.y + 0.3, at.z, 12, wide * 0.3, 0.3, wide * 0.3, 0.02);
	}

	/** bottles: these go too. */
	public static boolean clean(ServerLevel level, BlockPos pos, boolean bottles) {
		BlockState state = level.getBlockState(pos);
		if (state.is(BabyOil.PUDDLE) || bottles && state.is(BabyOil.BOTTLE)) {
			return level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
		}
		return state.is(BabyOil.POOL) && level.setBlockAndUpdate(pos, Blocks.WATER.defaultBlockState());
	}
}
