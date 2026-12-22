package com.delversrealm.item;

import com.delversrealm.world.RealmGate;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

/** Use on the frame of a gate (2 x 3 opening) to open it. Not used up. */
public class GateKeyItem extends Item {
	private final Supplier<RealmGate> gate;

	public GateKeyItem(Properties properties, Supplier<RealmGate> gate) {
		super(properties);
		this.gate = gate;
	}

	@Override
	public InteractionResult useOn(UseOnContext context) {
		Level level = context.getLevel();
		if (!gate.get().isFrame(level.getBlockState(context.getClickedPos()))) {
			return InteractionResult.PASS;
		}
		if (level.isClientSide()) {
			return InteractionResult.SUCCESS;
		}
		BlockPos inside = context.getClickedPos().relative(context.getClickedFace());
		String problem = !gate.get().canOpenIn(level) ? "wrong_dimension" : !openAround(level, inside, context.getClickedPos()) ? "incomplete" : null;
		if (problem != null) {
			if (context.getPlayer() instanceof ServerPlayer player) {
				player.sendSystemMessage(Component.translatable(getDescriptionId() + "." + problem), true);
			}
			return InteractionResult.FAIL;
		}
		level.playSound(null, inside, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.BLOCKS, 1.5f, 0.8f);
		level.playSound(null, inside, SoundEvents.END_PORTAL_FRAME_FILL, SoundSource.BLOCKS, 1.0f, 1.2f);
		return InteractionResult.SUCCESS;
	}

	/** Any face of any frame block will do: tries the clicked side first, then every block around the clicked one. */
	private boolean openAround(Level level, BlockPos inside, BlockPos frame) {
		if (gate.get().open(level, inside)) {
			return true;
		}
		for (BlockPos pos : BlockPos.betweenClosed(frame.offset(-1, -1, -1), frame.offset(1, 1, 1))) {
			if (level.getBlockState(pos).isAir() && gate.get().open(level, pos.immutable())) {
				return true;
			}
		}
		return false;
	}
}
