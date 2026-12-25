package com.delversrealm.item;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.level.Level;

/** The mist longbow: drawn while the use key is held, and shot when that is let go. It makes its own arrows; see {@link MistBow}. */
public class MistLongbowItem extends Item {
	public MistLongbowItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (hand != InteractionHand.MAIN_HAND || Techniques.isBusy(player)) {
			return InteractionResult.PASS;
		}
		player.startUsingItem(hand);
		return InteractionResult.CONSUME;
	}

	@Override
	public int getUseDuration(ItemStack stack, LivingEntity user) {
		return 72000;
	}

	@Override
	public ItemUseAnimation getUseAnimation(ItemStack stack) {
		return ItemUseAnimation.NONE;
	}

	@Override
	public void onUseTick(Level level, LivingEntity user, ItemStack stack, int remaining) {
		if (user instanceof ServerPlayer player) {
			int held = getUseDuration(stack, user) - remaining;
			if (held == MistBow.NOCKED) {
				WeaponSwings.sound(player, "mist_longbow.draw", 1.0f);
			} else if (held == MistBow.FULL) {
				WeaponSwings.sound(player, "mist_longbow.full", 1.0f); // as strong as it gets
			}
		}
	}

	@Override
	public boolean releaseUsing(ItemStack stack, Level level, LivingEntity user, int remaining) {
		if (user instanceof ServerPlayer player && player.getMainHandItem() == stack) {
			MistBow.release(player, getUseDuration(stack, user) - remaining);
		}
		return true;
	}
}
