package com.delversrealm.item;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;

/** One item for both blades. The right click vanishes and strikes the enemy aimed at from behind; see {@link SandDance}. */
public class SandKingTwinbladesItem extends Item {
	public SandKingTwinbladesItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (hand != InteractionHand.MAIN_HAND || !Technique.VANISH.ready(player) || Techniques.isBusy(player) || SandDance.target(player) == null) {
			return InteractionResult.PASS;
		}
		if (player instanceof ServerPlayer server) {
			Techniques.press(server, WeaponSwings.USE);
		}
		return InteractionResult.CONSUME;
	}
}
