package com.delversrealm.block;

import com.delversrealm.dungeon.Dungeons;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.portal.TeleportTransition;

/** The gate between a sealed altar and its dungeon. It is opened and closed by the dungeon, not by its frame. */
public class DungeonGateBlock extends CrystalGateBlock {
	public static final MapCodec<DungeonGateBlock> CODEC = simpleCodec(DungeonGateBlock::new);

	public DungeonGateBlock(BlockBehaviour.Properties properties) {
		super(properties);
	}

	@Override
	public MapCodec<DungeonGateBlock> codec() {
		return CODEC;
	}

	@Override
	protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction direction,
			BlockPos neighbourPos, BlockState neighbour, RandomSource random) {
		return state;
	}

	@Override
	public int getPortalTransitionTime(ServerLevel level, Entity entity) {
		return Math.min(30, super.getPortalTransitionTime(level, entity));
	}

	@Override
	public TeleportTransition getPortalDestination(ServerLevel level, Entity entity, BlockPos entry) {
		return Dungeons.destination(level, entity, entry);
	}
}
