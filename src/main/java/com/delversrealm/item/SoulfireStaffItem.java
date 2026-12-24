package com.delversrealm.item;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;

/** The soulfire staff: the use key raises a pillar of fire where the player looks; see {@link SoulFire}. */
public class SoulfireStaffItem extends Item {
	public SoulfireStaffItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (hand != InteractionHand.MAIN_HAND || !Technique.PILLAR.ready(player) || Techniques.isBusy(player)) {
			return InteractionResult.PASS;
		}
		if (player instanceof ServerPlayer server) {
			Techniques.press(server, WeaponSwings.USE);
		}
		return InteractionResult.CONSUME;
	}
}
