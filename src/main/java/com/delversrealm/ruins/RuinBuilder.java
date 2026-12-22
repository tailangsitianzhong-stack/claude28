package com.delversrealm.ruins;

import com.delversrealm.DelversRealm;
import com.delversrealm.item.ModItems;
import java.util.LinkedHashSet;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.ProblemReporter;
import net.minecraft.util.RandomSource;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BrushableBlockEntity;
import net.minecraft.world.level.block.entity.vault.VaultBlockEntity;
import net.minecraft.world.level.block.entity.vault.VaultConfig;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.loot.LootTable;

/**
 * Places blocks in the coordinates of a ruin: x to the right, y up (0 is the floor, level with the ground), z towards the
 * entrance. The whole ruin is turned so that its entrance faces {@code facing}.
 */
public final class RuinBuilder {
	private static final int DEEPEST_FOUNDATION = 28;

	final WorldGenLevel level;
	final RandomSource random;
	final RuinStyle style;
	private final BlockPos floor;
	private final Rotation rotation;
	/** Walls and stairs, whose shape depends on what ends up next to them. */
	private final Set<BlockPos> connecting = new LinkedHashSet<>();

	/** {@code ground} is the first free block above the ground in the middle of the ruin. */
	public RuinBuilder(WorldGenLevel level, BlockPos ground, Direction facing, RuinStyle style, RandomSource random) {
		this.level = level;
		this.random = random;
		this.style = style;
		this.floor = ground.below();
		this.rotation = switch (facing) {
			case WEST -> Rotation.CLOCKWISE_90;
			case NORTH -> Rotation.CLOCKWISE_180;
			case EAST -> Rotation.COUNTERCLOCKWISE_90;
			default -> Rotation.NONE;
		};
	}

	public BlockPos at(int x, int y, int z) {
		return floor.offset(new BlockPos(x, y, z).rotate(rotation));
	}

	BlockState get(int x, int y, int z) {
		return level.getBlockState(at(x, y, z));
	}

	void set(int x, int y, int z, BlockState state) {
		BlockPos pos = at(x, y, z);
		level.setBlock(pos, state.rotate(rotation), Block.UPDATE_CLIENTS);
		if (connects(state)) {
			connecting.add(pos);
		}
	}

	private boolean connects(BlockState state) {
		return state.is(style.wall) || state.is(style.stairs) || state.is(Blocks.IRON_BARS);
	}

	void set(int x, int y, int z, Block block) {
		set(x, y, z, block.defaultBlockState());
	}

	void brick(int x, int y, int z) {
		set(x, y, z, style.brick(random));
	}

	void tile(int x, int y, int z) {
		set(x, y, z, style.tile(random));
	}

	/** Places a brick unless that part has crumbled away. */
	void worn(int x, int y, int z, float missing) {
		if (random.nextFloat() >= missing) {
			brick(x, y, z);
		}
	}

	void air(int x, int y, int z) {
		if (!get(x, y, z).isAir()) {
			set(x, y, z, Blocks.AIR);
		}
	}

	void light(int x, int y, int z) {
		set(x, y, z, style.light());
	}

	/** A step one climbs by walking towards {@code up}. */
	void stairs(int x, int y, int z, Direction up) {
		set(x, y, z, style.stairs.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, up));
	}

	void stairsUpsideDown(int x, int y, int z, Direction up) {
		set(x, y, z, style.stairs.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, up).setValue(BlockStateProperties.HALF, Half.TOP));
	}

	void slab(int x, int y, int z, SlabType type) {
		set(x, y, z, style.slab.defaultBlockState().setValue(BlockStateProperties.SLAB_TYPE, type));
	}

	void pillar(int x, int from, int to, int z) {
		for (int y = from; y <= to; y++) {
			set(x, y, z, y == from || y == to ? style.accent : style.pillar);
		}
	}

	/** Fills the gap between the floor and the terrain below it. */
	void foundation(int x, int z, int from) {
		for (int y = from; y > from - DEEPEST_FOUNDATION; y--) {
			BlockState state = get(x, y, z);
			if (!state.canBeReplaced() && state.getFluidState().isEmpty() && !state.isAir() && state.isSolidRender()) {
				return;
			}
			brick(x, y, z);
		}
	}

	void clear(int x, int z, int from, int to) {
		for (int y = from; y <= to; y++) {
			air(x, y, z);
		}
	}

	// ---------------------------------------------------------------- things in it

	void chest(int x, int y, int z, Direction facing, String loot) {
		set(x, y, z, Blocks.CHEST.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, facing));
		RandomizableContainer.setBlockEntityLootTable(level, random, at(x, y, z), loot(loot));
	}

	void pot(int x, int y, int z) {
		set(x, y, z, Blocks.DECORATED_POT);
		if (random.nextInt(3) == 0) {
			RandomizableContainer.setBlockEntityLootTable(level, random, at(x, y, z), loot("spawners/ruin_supply"));
		}
	}

	/** Something to dig out with a brush. */
	void buried(int x, int y, int z) {
		set(x, y, z, style.suspicious);
		if (level.getBlockEntity(at(x, y, z)) instanceof BrushableBlockEntity dirt) {
			dirt.setLootTable(loot("archaeology/ruins"), random.nextLong());
		}
	}

	/** A trial spawner; {@code kind} is "patrol" (drops supplies) or "normal" (drops the sigil that opens the vault). */
	public void guards(int x, int y, int z, String kind) {
		set(x, y, z, Blocks.TRIAL_SPAWNER);
		BlockPos pos = at(x, y, z);
		CompoundTag tag = new CompoundTag();
		tag.putString("normal_config", style.guards(kind).toString());
		tag.putString("ominous_config", style.guards(kind.equals("normal") ? "ominous" : kind).toString());
		tag.putInt("required_player_range", 12);
		var spawner = level.getBlockEntity(pos);
		if (spawner != null) {
			spawner.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), tag));
			spawner.setChanged();
		} else {
			DelversRealm.LOGGER.warn("No trial spawner at {}", pos);
		}
	}

	public void vault(int x, int y, int z, Direction facing) {
		set(x, y, z, Blocks.VAULT.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, facing));
		if (level.getBlockEntity(at(x, y, z)) instanceof VaultBlockEntity vault) {
			vault.setConfig(new VaultConfig(loot("chests/ruin_vault"), 4.0, 4.5, new ItemStack(ModItems.RUIN_SIGIL), Optional.empty()));
			vault.setChanged();
		}
	}

	private static ResourceKey<LootTable> loot(String name) {
		return ResourceKey.create(Registries.LOOT_TABLE, DelversRealm.id(name));
	}

	/** Joins walls and turns the corners of stairs. */
	void finish() {
		for (BlockPos pos : connecting) {
			BlockState state = level.getBlockState(pos);
			if (connects(state)) {
				level.setBlock(pos, Block.updateFromNeighbourShapes(state, level, pos), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
			}
		}
	}
}
