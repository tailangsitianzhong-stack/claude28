package com.delversrealm.item;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;

/** The axe of the withered king: the use key spins it around the player until it is let go; see {@link KingAxe}. */
public class WitheredKingAxeItem extends Item {
	public WitheredKingAxeItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (hand != InteractionHand.MAIN_HAND || !Technique.SPIN.ready(player) || Techniques.isBusy(player)) {
			return InteractionResult.PASS;
		}
		if (player instanceof ServerPlayer server) {
			Techniques.press(server, WeaponSwings.USE);
		}
		return InteractionResult.CONSUME;
	}
}
