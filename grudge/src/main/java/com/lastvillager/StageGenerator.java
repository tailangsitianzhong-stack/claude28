package com.lastvillager;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.biome.FixedBiomeSource;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.blending.Blender;

/** Builds the places as their chunks are needed. */
public final class StageGenerator extends ChunkGenerator {
	public static final MapCodec<StageGenerator> CODEC = RecordCodecBuilder.mapCodec(
			i -> i.group(Biome.CODEC.fieldOf("biome").forGetter(generator -> generator.biome)).apply(i, i.stable(StageGenerator::new)));
	private final Holder<Biome> biome;

	public StageGenerator(Holder<Biome> biome) {
		super(new FixedBiomeSource(biome));
		this.biome = biome;
	}

	@Override
	protected MapCodec<? extends ChunkGenerator> codec() {
		return CODEC;
	}

	@Override
	public CompletableFuture<ChunkAccess> fillFromNoise(Blender blender, RandomState randomState, StructureManager structures, ChunkAccess chunk) {
		int left = chunk.getPos().getMinBlockX();
		int north = chunk.getPos().getMinBlockZ();
		Heightmap floor = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.OCEAN_FLOOR_WG);
		Heightmap surface = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.WORLD_SURFACE_WG);
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		for (int x = 0; x < 16; x++) {
			for (int z = 0; z < 16; z++) {
				for (int y = Terrain.Y; y < Terrain.Y + Terrain.HIGH; y++) {
					BlockState state = Stage.state(left + x, y, north + z);
					if (!state.isAir()) {
						chunk.setBlockState(pos.set(left + x, y, north + z), state);
						if (state.getBlock() instanceof EntityBlock block) { // beds, bells and chests are not to be seen without
							BlockEntity entity = block.newBlockEntity(pos.immutable(), state);
							if (entity != null) {
								chunk.setBlockEntity(entity);
							}
						}
						floor.update(x, y, z, state);
						surface.update(x, y, z, state);
					}
				}
			}
		}
		return CompletableFuture.completedFuture(chunk);
	}

	@Override
	public void buildSurface(WorldGenRegion level, StructureManager structures, RandomState randomState, ChunkAccess chunk) {}

	@Override
	public void applyCarvers(WorldGenRegion region, long seed, RandomState randomState, BiomeManager biomes, StructureManager structures, ChunkAccess chunk) {}

	@Override
	public void spawnOriginalMobs(WorldGenRegion region) {}

	@Override
	public int getGenDepth() {
		return 256;
	}

	@Override
	public int getSeaLevel() {
		return 63;
	}

	@Override
	public int getMinY() {
		return 0;
	}

	@Override
	public int getBaseHeight(int x, int z, Heightmap.Types type, LevelHeightAccessor level, RandomState randomState) {
		for (int y = Terrain.Y + Terrain.HIGH - 1; y >= Terrain.Y; y--) {
			if (type.isOpaque().test(Stage.state(x, y, z))) {
				return y + 1;
			}
		}
		return Terrain.Y;
	}

	@Override
	public NoiseColumn getBaseColumn(int x, int z, LevelHeightAccessor level, RandomState randomState) {
		BlockState[] column = new BlockState[256];
		for (int y = 0; y < column.length; y++) {
			column[y] = Stage.state(x, y, z);
		}
		return new NoiseColumn(0, column);
	}

	@Override
	public void addDebugScreenInfo(List<String> result, RandomState randomState, BlockPos feet) {}
}
