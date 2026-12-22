package com.delversrealm.world;

import com.delversrealm.ruins.AbyssSites;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.util.valueproviders.IntProvider;
import net.minecraft.util.valueproviders.IntProviders;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.FeatureConfiguration;

/** A leaning, pointed crystal growing from the floor or the ceiling of a cave, with smaller ones at its foot. */
public class CrystalSpikeFeature extends Feature<CrystalSpikeFeature.Config> {
	/** How far from the starting point the floor or ceiling may be. */
	private static final int SCAN = 24;

	public record Config(BlockState crystal, BlockState cluster, IntProvider length) implements FeatureConfiguration {
		public static final Codec<Config> CODEC = RecordCodecBuilder.create(i -> i.group(
				BlockState.CODEC.fieldOf("crystal").forGetter(Config::crystal),
				BlockState.CODEC.fieldOf("cluster").forGetter(Config::cluster),
				IntProviders.CODEC.fieldOf("length").forGetter(Config::length)
		).apply(i, Config::new));
	}

	public CrystalSpikeFeature(Codec<Config> codec) {
		super(codec);
	}

	@Override
	public boolean place(FeaturePlaceContext<Config> context) {
		WorldGenLevel level = context.level();
		RandomSource random = context.random();
		if (level.getLevel().dimension() == ModDimensions.ABYSSAL_KINGDOM && AbyssSites.isBuilt(level.getLevel(), context.origin())) {
			return false;
		}
		Config config = context.config();
		Direction toward = random.nextInt(3) == 0 ? Direction.UP : Direction.DOWN;
		BlockPos root = findRoot(level, context.origin(), toward, SCAN);
		if (root == null) {
			return false;
		}
		int length = config.length().sample(random);
		List<BlockPos> placed = new ArrayList<>();
		grow(level, random, config, root, toward.getOpposite(), length, placed);
		int companions = 1 + random.nextInt(3);
		for (int i = 0; i < companions; i++) {
			BlockPos start = root.relative(toward.getOpposite(), 2).offset(random.nextInt(7) - 3, 0, random.nextInt(7) - 3);
			BlockPos foot = findRoot(level, start, toward, 5);
			if (foot != null) {
				grow(level, random, config, foot, toward.getOpposite(), Math.max(2, length / 2 - random.nextInt(3)), placed);
			}
		}
		for (BlockPos pos : placed) {
			if (random.nextInt(3) == 0) {
				Direction out = Direction.getRandom(random);
				BlockPos next = pos.relative(out);
				if (level.isEmptyBlock(next)) {
					level.setBlock(next, config.cluster().trySetValue(BlockStateProperties.FACING, out), Block.UPDATE_CLIENTS);
				}
			}
		}
		return !placed.isEmpty();
	}

	/** Moves from an air block toward the floor or ceiling; null when starting in rock, meeting water, or finding nothing. */
	private static BlockPos findRoot(WorldGenLevel level, BlockPos start, Direction toward, int distance) {
		if (!level.isEmptyBlock(start)) {
			return null;
		}
		BlockPos.MutableBlockPos pos = start.mutable();
		for (int i = 0; i < distance; i++) {
			pos.move(toward);
			if (level.isOutsideBuildHeight(pos)) {
				return null;
			}
			BlockState state = level.getBlockState(pos);
			if (!state.isAir()) {
				return state.isFaceSturdy(level, pos, toward.getOpposite()) && !state.is(BlockTags.FEATURES_CANNOT_REPLACE) ? pos.immutable() : null;
			}
		}
		return null;
	}

	private static void grow(WorldGenLevel level, RandomSource random, Config config, BlockPos root, Direction up, int length, List<BlockPos> placed) {
		double leanX = (random.nextDouble() - 0.5) * 0.7;
		double leanZ = (random.nextDouble() - 0.5) * 0.7;
		double thickness = 0.5 + length / 7.5;
		for (int i = -2; i < length; i++) {
			double radius = Math.max(0.45, thickness * (1.0 - Math.max(0, i) / (double) length));
			double cx = leanX * i;
			double cz = leanZ * i;
			int reach = (int) Math.ceil(radius);
			for (int dx = -reach; dx <= reach; dx++) {
				for (int dz = -reach; dz <= reach; dz++) {
					double x = dx + Math.round(cx) - cx;
					double z = dz + Math.round(cz) - cz;
					if (Math.abs(x) + Math.abs(z) * 0.6 > radius && Math.abs(z) + Math.abs(x) * 0.6 > radius) {
						continue;
					}
					BlockPos pos = root.relative(up, i + 1).offset((int) Math.round(cx) + dx, 0, (int) Math.round(cz) + dz);
					BlockState old = level.getBlockState(pos);
					boolean free = old.isAir() || old.canBeReplaced();
					boolean rock = i < 0 && !old.is(BlockTags.FEATURES_CANNOT_REPLACE);
					if (!level.isOutsideBuildHeight(pos) && (free || rock)) {
						level.setBlock(pos, config.crystal(), Block.UPDATE_CLIENTS);
						placed.add(pos);
					}
				}
			}
		}
	}
}
