package com.delversrealm.item;

import com.delversrealm.companion.CompanionEntity;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** Heals all players and companions nearby at once. Draws from the limited healing in dungeons like everything else. */
public class HealingIncenseItem extends Item {
	private static final double RANGE = 8.0;
	private static final float PLAYER_HEALING = 8.0f;
	private static final int COOLDOWN = 400;

	public HealingIncenseItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (level instanceof ServerLevel serverLevel) {
			ItemStack stack = player.getItemInHand(hand);
			for (LivingEntity friend : level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(RANGE),
					e -> e.isAlive() && !e.isSpectator() && (e instanceof Player || e instanceof CompanionEntity))) {
				friend.heal(friend instanceof Player ? PLAYER_HEALING : friend.getMaxHealth() / 2.0f);
				serverLevel.sendParticles(ParticleTypes.HAPPY_VILLAGER, friend.getX(), friend.getY() + 1.0, friend.getZ(), 12, 0.5, 0.7, 0.5, 0.0);
			}
			serverLevel.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, player.getX(), player.getY() + 0.5, player.getZ(), 10, 1.0, 0.2, 1.0, 0.01);
			level.playSound(null, player.blockPosition(), SoundEvents.BREWING_STAND_BREW, SoundSource.PLAYERS, 1.0f, 1.3f);
			player.getCooldowns().addCooldown(stack, COOLDOWN);
			stack.consume(1, player);
		}
		return InteractionResult.SUCCESS;
	}
}
