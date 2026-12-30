package com.overbuilt.client;

import it.unimi.dsi.fastutil.longs.Long2ObjectLinkedOpenHashMap;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import com.mojang.blaze3d.vertex.QuadInstance;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.ModelBlockRenderer;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.CardinalLighting;
import net.minecraft.world.level.ColorResolver;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.lighting.LevelLightEngine;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;

/** Blocks that are in no world, but lie next to each other as if they were, and shade each other. */
final class Grid implements BlockAndTintGetter {
	/** One face of a block; full ones cannot be seen from behind; the order is when its block is built, from 0 to 1. */
	record Face(BakedQuad quad, QuadInstance light, float x, float y, float z, Direction full, float order) {}

	private static final BlockState AIR = Blocks.AIR.defaultBlockState();
	final Long2ObjectLinkedOpenHashMap<BlockState> cells = new Long2ObjectLinkedOpenHashMap<>();

	void set(int x, int y, int z, BlockState state) {
		long key = BlockPos.asLong(x, y, z);
		if (state == null || state.isAir()) {
			cells.remove(key);
		} else {
			cells.put(key, state);
		}
	}

	BlockState get(int x, int y, int z) {
		return cells.getOrDefault(BlockPos.asLong(x, y, z), AIR);
	}

	/** Whether nobody can see it, since there is something on all of its sides. */
	private boolean buried(BlockPos pos) {
		for (Direction side : Direction.values()) {
			if (!getBlockState(pos.relative(side)).isSolidRender()) {
				return false;
			}
		}
		return true;
	}

	/** All faces; those between two blocks only if wanted, which is how it has to be while not all blocks are there. */
	Map<ChunkSectionLayer, List<Face>> faces(boolean between, java.util.function.ToDoubleFunction<BlockPos> order) {
		Map<ChunkSectionLayer, List<Face>> faces = new EnumMap<>(ChunkSectionLayer.class);
		Minecraft client = Minecraft.getInstance();
		ModelBlockRenderer renderer = new ModelBlockRenderer(true, !between, client.getBlockColors());
		for (var cell : cells.long2ObjectEntrySet()) {
			BlockPos pos = BlockPos.of(cell.getLongKey());
			BlockState state = cell.getValue();
			if (buried(pos)) {
				continue;
			}
			boolean full = state.isSolidRender();
			float when = (float) order.applyAsDouble(pos);
			renderer.tesselateBlock((x, y, z, quad, light) -> {
				QuadInstance copy = new QuadInstance();
				for (int i = 0; i < 4; i++) {
					copy.setColor(i, light.getColor(i));
					copy.setLightCoords(i, light.getLightCoords(i));
				}
				faces.computeIfAbsent(quad.materialInfo().layer(), layer -> new ArrayList<>()).add(new Face(quad, copy, x, y, z, full ? quad.direction() : null, when));
			}, pos.getX(), pos.getY(), pos.getZ(), this, pos, state, client.getModelManager().getBlockStateModelSet().get(state), state.getSeed(pos));
		}
		return faces;
	}

	@Override
	public BlockState getBlockState(BlockPos pos) {
		return cells.getOrDefault(pos.asLong(), AIR);
	}

	@Override
	public BlockEntity getBlockEntity(BlockPos pos) {
		return null;
	}

	@Override
	public FluidState getFluidState(BlockPos pos) {
		return Fluids.EMPTY.defaultFluidState();
	}

	@Override
	public CardinalLighting cardinalLighting() {
		return CardinalLighting.DEFAULT;
	}

	@Override
	public int getBlockTint(BlockPos pos, ColorResolver resolver) {
		return -1;
	}

	@Override
	public LevelLightEngine getLightEngine() {
		return LevelLightEngine.EMPTY;
	}

	@Override
	public int getBrightness(LightLayer layer, BlockPos pos) {
		return layer == LightLayer.SKY ? 15 : 0;
	}

	@Override
	public int getHeight() {
		return 1024;
	}

	@Override
	public int getMinY() {
		return -512;
	}
}
