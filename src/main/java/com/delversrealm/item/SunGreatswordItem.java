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

/** The sun greatsword: holding the use key raises it, letting go slams it down (see {@link SunCombo}). */
public class SunGreatswordItem extends Item {
	public SunGreatswordItem(Item.Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (hand != InteractionHand.MAIN_HAND) {
			return InteractionResult.PASS;
		}
		if (Techniques.isBusy(player)) {
			return InteractionResult.FAIL;
		}
		player.startUsingItem(hand);
		return InteractionResult.CONSUME; // no swing of the arm: the sword is raised instead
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
		if (user instanceof ServerPlayer player && getUseDuration(stack, user) - remaining == SunCombo.SLAM_FULL) {
			WeaponSwings.sound(player, SoundEvents.ANVIL_LAND, 0.25f, 1.8f); // as strong as it gets
		}
	}

	@Override
	public boolean releaseUsing(ItemStack stack, Level level, LivingEntity user, int remaining) {
		if (user instanceof ServerPlayer player && player.getMainHandItem() == stack) {
			SunCombo.slam(player, getUseDuration(stack, user) - remaining);
		}
		return true;
	}
}
