package com.delversrealm.item;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;

/** The thunder sword: the use key blinks to whoever the player aims at, strikes and comes back (see {@link ThunderDash}). */
public class ThunderSwordItem extends Item {
	public ThunderSwordItem(Item.Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		LivingEntity target = hand == InteractionHand.MAIN_HAND ? Targets.aimedAt(player, ThunderDash.RANGE) : null;
		if (target == null) {
			return InteractionResult.PASS; // leaves the key to what the other hand holds, such as a shield
		}
		if (player instanceof ServerPlayer server) {
			ThunderDash.start(server, target);
		}
		return InteractionResult.CONSUME;
	}
}
