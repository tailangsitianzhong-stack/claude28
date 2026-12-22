package com.delversrealm.item;

import com.delversrealm.companion.PartyLimit;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;

/** Use to raise the number of companions you may have by one (up to {@link PartyLimit#MAX}). */
public class PartyCharterItem extends Item {
	public PartyCharterItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (!(player instanceof ServerPlayer serverPlayer)) {
			return InteractionResult.SUCCESS;
		}
		if (!PartyLimit.unlockOne(serverPlayer)) {
			serverPlayer.sendSystemMessage(Component.translatable("companion.delversrealm.party_max", PartyLimit.MAX), true);
			return InteractionResult.FAIL;
		}
		if (!serverPlayer.getAbilities().instabuild) {
			player.getItemInHand(hand).shrink(1);
		}
		serverPlayer.playSound(SoundEvents.PLAYER_LEVELUP, 0.7f, 1.4f);
		serverPlayer.sendSystemMessage(Component.translatable("companion.delversrealm.party_grew", PartyLimit.limit(serverPlayer)), true);
		return InteractionResult.SUCCESS;
	}
}
