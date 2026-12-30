package com.overbuilt.client;

import it.unimi.dsi.fastutil.longs.Long2ByteOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectLinkedOpenHashMap;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import com.mojang.blaze3d.vertex.QuadInstance;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.ModelBlockRenderer;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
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

	/** Whether there is light everywhere, whatever time it is. */
	boolean bright;

	/** How much light there is from lamps and fires around. */
	private Long2ByteOpenHashMap glow;

	private static boolean shines(BlockState state) {
		return state.getLightEmission() > 7 || state.is(Blocks.REDSTONE_BLOCK);
	}

	private void shine() {
		glow = new Long2ByteOpenHashMap();
		for (var cell : cells.long2ObjectEntrySet()) {
			if (shines(cell.getValue())) {
				long at = cell.getLongKey();
				for (int x = -4; x <= 4; x++) {
					for (int y = -4; y <= 4; y++) {
						for (int z = -4; z <= 4; z++) {
							int far = Math.abs(x) + Math.abs(y) + Math.abs(z);
							if (far <= 5) {
								long key = BlockPos.offset(at, x, y, z);
								glow.put(key, (byte) Math.max(glow.get(key), 14 - far * 2));
							}
						}
					}
				}
			}
		}
	}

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

	/** All faces; those between two blocks only if wanted, which is how it has to be while not all blocks are there; then they do not shade each other. */
	Map<ChunkSectionLayer, List<Face>> faces(boolean between, java.util.function.ToDoubleFunction<BlockPos> order) {
		Map<ChunkSectionLayer, List<Face>> faces = new EnumMap<>(ChunkSectionLayer.class);
		Minecraft client = Minecraft.getInstance();
		shine();
		ModelBlockRenderer renderer = new ModelBlockRenderer(!between, !between, client.getBlockColors());
		for (var cell : cells.long2ObjectEntrySet()) {
			BlockPos pos = BlockPos.of(cell.getLongKey());
			BlockState state = cell.getValue();
			if (!between && buried(pos)) {
				continue;
			}
			boolean full = state.isSolidRender();
			boolean lit = shines(state);
			float when = (float) order.applyAsDouble(pos);
			renderer.tesselateBlock((x, y, z, quad, light) -> {
				QuadInstance copy = new QuadInstance();
				for (int i = 0; i < 4; i++) {
					copy.setColor(i, light.getColor(i));
					copy.setLightCoords(i, lit ? 0xf000f0 : light.getLightCoords(i));
				}
				faces.computeIfAbsent(quad.materialInfo().layer(), layer -> new ArrayList<>()).add(new Face(quad, copy, x, y, z, full ? quad.direction() : null, when));
			}, pos.getX(), pos.getY(), pos.getZ(), this, pos, state, joined(client.getModelManager().getBlockStateModelSet().get(state), pos, state), state.getSeed(pos));
		}
		return faces;
	}

	private static final Map<Class<?>, java.util.Optional<Method>> JOINS = new java.util.HashMap<>();

	/** Create has models that look at what is around them, so that casings next to each other become one big plate; the game's own way of drawing does not ask for that. */
	private BlockStateModel joined(BlockStateModel model, BlockPos pos, BlockState state) {
		Method joins = JOINS.computeIfAbsent(model.getClass(), type -> {
			if (!type.getSimpleName().equals("CTModel")) {
				return java.util.Optional.empty(); // others ask for what is only in a world
			}
			try {
				return java.util.Optional.of(type.getMethod("addPartsWithInfo", BlockAndTintGetter.class, BlockPos.class, BlockState.class, RandomSource.class, List.class));
			} catch (NoSuchMethodException e) {
				return java.util.Optional.empty();
			}
		}).orElse(null);
		if (joins == null) {
			return model;
		}
		return new BlockStateModel() {
			@Override
			public void collectParts(RandomSource random, List<BlockStateModelPart> parts) {
				try {
					joins.invoke(model, Grid.this, pos, state, random, parts);
				} catch (ReflectiveOperationException e) {
					model.collectParts(random, parts);
				}
			}

			@Override
			public Material.Baked particleMaterial() {
				return model.particleMaterial();
			}

			@Override
			public int materialFlags() {
				return model.materialFlags();
			}
		};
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
		return layer == LightLayer.SKY || bright ? 15 : glow == null ? 0 : glow.get(pos.asLong());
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
