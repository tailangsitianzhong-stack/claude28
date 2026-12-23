package com.delversrealm.item;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.level.Level;

/** The great prism hammer: holding the use key gathers force, letting go sends a wave ahead ({@link HammerWave}); another key throws it ({@link HammerThrow}). */
public class PrismHammerItem extends Item {
	public PrismHammerItem(Item.Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (hand != InteractionHand.MAIN_HAND) {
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
		if (!(user instanceof ServerPlayer player)) {
			return;
		}
		int held = getUseDuration(stack, user) - remaining;
		if (held == HammerWave.FULL) {
			WeaponSwings.sound(player, SoundEvents.AMETHYST_CLUSTER_PLACE, 1.0f, 0.6f); // as strong as it gets
			WeaponSwings.sound(player, SoundEvents.AMETHYST_BLOCK_RESONATE, 1.2f, 1.4f);
		} else if (held < HammerWave.FULL && held % 6 == 3) {
			WeaponSwings.sound(player, SoundEvents.AMETHYST_BLOCK_CHIME, 0.8f, 0.6f + 0.8f * held / HammerWave.FULL);
		}
	}

	@Override
	public boolean releaseUsing(ItemStack stack, Level level, LivingEntity user, int remaining) {
		if (user instanceof ServerPlayer player && player.getMainHandItem() == stack) {
			HammerWave.release(player, getUseDuration(stack, user) - remaining);
		}
		return true;
	}
}
