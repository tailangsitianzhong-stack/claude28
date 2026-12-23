package com.delversrealm.item;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;

/** The whip of the verdant king: the use key pulls with a vine ({@link WhipPull}), another key lets thorns grow ({@link WhipThorns}). */
public class VerdantWhipItem extends Item {
	public VerdantWhipItem(Item.Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		LivingEntity target = hand == InteractionHand.MAIN_HAND ? Targets.aimedAt(player, WhipPull.RANGE) : null;
		if (target == null) {
			return InteractionResult.PASS; // leaves the key to what the other hand holds, such as a shield
		}
		if (player instanceof ServerPlayer server) {
			WhipPull.start(server, target);
		}
		return InteractionResult.CONSUME;
	}
}
