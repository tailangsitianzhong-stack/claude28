package com.delversrealm.item;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;

/** The sun greatsword: a right click with a full gauge sets it alight (see {@link SunCombo}). */
public class SunGreatswordItem extends Item {
	public SunGreatswordItem(Item.Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (hand != InteractionHand.MAIN_HAND || !SunCombo.ready(player.getItemInHand(hand), level.getGameTime())) {
			return super.use(level, player, hand);
		}
		if (player instanceof ServerPlayer server) {
			SunCombo.ignite(server);
		}
		return InteractionResult.CONSUME; // no swing of the arm: the sword is raised instead
	}
}
