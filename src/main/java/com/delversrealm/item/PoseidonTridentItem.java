package com.delversrealm.item;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;

/** Poseidon's trident: the use key throws it (see {@link TridentThrow}), another key rushes ahead with it ({@link TridentRush}). */
public class PoseidonTridentItem extends Item {
	public PoseidonTridentItem(Item.Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (hand != InteractionHand.MAIN_HAND) {
			return InteractionResult.PASS;
		}
		if (player instanceof ServerPlayer server) {
			TridentThrow.start(server);
		}
		return InteractionResult.CONSUME;
	}
}
