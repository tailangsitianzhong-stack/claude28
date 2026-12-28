package com.fastest;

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
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.blending.Blender;

/** Builds the course as its chunks are needed, rather than all of it at once. */
public final class CourseGenerator extends ChunkGenerator {
	public static final MapCodec<CourseGenerator> CODEC = RecordCodecBuilder.mapCodec(
			i -> i.group(Biome.CODEC.fieldOf("biome").forGetter(generator -> generator.biome)).apply(i, i.stable(CourseGenerator::new)));
	private final Holder<Biome> biome;

	public CourseGenerator(Holder<Biome> biome) {
		super(new FixedBiomeSource(biome));
		this.biome = biome;
	}

	@Override
	protected MapCodec<? extends ChunkGenerator> codec() {
		return CODEC;
	}

	/** Beyond what there is of the course the sea goes on to where one cannot see. */
	private static BlockState at(int x, int y, int z) {
		if (x < Terrain.X || x >= Terrain.X + Terrain.WIDE || z < Terrain.Z || z >= Terrain.Z + Terrain.LONG) {
			return y >= 63 ? Blocks.AIR.defaultBlockState() : y >= 48 ? Blocks.WATER.defaultBlockState() : Blocks.STONE.defaultBlockState();
		}
		BlockState state = Terrain.state(x, y, z);
		return state == null ? Blocks.STONE.defaultBlockState() : state;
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
				// a little under the lowest ground of the course, and nothing under that
				for (int y = Terrain.Y - 8; y < Terrain.Y + Terrain.HIGH; y++) {
					BlockState state = at(left + x, y, north + z);
					if (!state.isAir()) {
						chunk.setBlockState(pos.set(left + x, y, north + z), state);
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
			if (type.isOpaque().test(at(x, y, z))) {
				return y + 1;
			}
		}
		return Terrain.Y;
	}

	@Override
	public NoiseColumn getBaseColumn(int x, int z, LevelHeightAccessor level, RandomState randomState) {
		BlockState[] column = new BlockState[256];
		for (int y = 0; y < column.length; y++) {
			column[y] = y < Terrain.Y - 8 ? Blocks.AIR.defaultBlockState() : at(x, y, z);
		}
		return new NoiseColumn(0, column);
	}

	@Override
	public void addDebugScreenInfo(List<String> result, RandomState randomState, BlockPos feet) {}
}
