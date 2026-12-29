package com.lastvillager.client;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** What the film does to the blocks, only in the picture and not in the world. All of it is undone afterwards. */
final class Changes {
	private static final int QUIET = Block.UPDATE_CLIENTS | Block.UPDATE_IMMEDIATE | Block.UPDATE_KNOWN_SHAPE;
	private static final Map<BlockPos, BlockState> BEFORE = new HashMap<>();

	private Changes() {}

	/** Dust is whether it flies to pieces. */
	static void set(BlockPos pos, BlockState state, boolean dust) {
		ClientLevel level = Minecraft.getInstance().level;
		BlockState old = level.getBlockState(pos);
		if (old == state) {
			return;
		}
		if (dust) {
			level.addDestroyBlockEffect(pos, old);
		}
		BEFORE.putIfAbsent(pos.immutable(), old);
		level.setBlock(pos, state, QUIET);
		if (state.isAir() && !(old.getBlock() instanceof BaseFireBlock)) { // the fires on it have nothing left
			for (Direction side : Direction.values()) {
				BlockPos next = pos.relative(side);
				if (level.getBlockState(next).is(Blocks.FIRE)) {
					fire(next);
				}
			}
		}
	}

	/** Sets a fire there as it would burn there, or none if there is nothing to burn. */
	static void fire(BlockPos pos) {
		ClientLevel level = Minecraft.getInstance().level;
		BlockState old = level.getBlockState(pos);
		if (old.isAir() || old.is(Blocks.FIRE)) {
			BlockState fire = BaseFireBlock.getState(level, pos);
			set(pos, fire.canSurvive(level, pos) ? fire : Blocks.AIR.defaultBlockState(), false);
		}
	}

	static java.util.Set<BlockPos> touched() {
		return BEFORE.keySet();
	}

	static void undo(ClientLevel level) {
		BEFORE.forEach((pos, state) -> level.setBlock(pos, state, QUIET));
		BEFORE.clear();
		level.setRainLevel(0);
	}
}
