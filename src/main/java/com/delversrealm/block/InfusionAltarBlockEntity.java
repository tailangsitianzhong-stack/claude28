package com.delversrealm.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Counts the time of an altar for shards or souls: on the server how long it still shines, on the client how long it has been as it is, for
 * the way it is drawn. Nothing of it is saved; an altar loaded shining goes dark.
 */
public class InfusionAltarBlockEntity extends BlockEntity {
	/** Ticks it still shines; server. */
	int left;
	private boolean shining;
	/** Ticks since it began or stopped shining; client. */
	private int since = 1000;

	public InfusionAltarBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlocks.INFUSION_ALTAR_ENTITY, pos, state);
	}

	public boolean shining() {
		return shining;
	}

	public int since() {
		return since;
	}

	void tick(Level level, BlockPos pos, BlockState state) {
		boolean lit = state.getValue(InfusionAltarBlock.LIT);
		if (level.isClientSide()) {
			since = lit == shining ? since + 1 : 0;
			shining = lit;
		} else if (lit && --left <= 0) {
			level.setBlockAndUpdate(pos, state.setValue(InfusionAltarBlock.LIT, false));
		}
	}
}
