package com.delversrealm.item;

import com.delversrealm.dungeon.Dungeons;
import com.delversrealm.world.ModDimensions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.portal.TeleportTransition;

/** Hold for three seconds to go home to one's spawn point together with one's companions. Taking damage interrupts it. */
public class RecallStoneItem extends Item {
	public static final int USE_TICKS = 60;

	public RecallStoneItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (level.dimension() == Dungeons.DUNGEON) {
			if (player instanceof ServerPlayer serverPlayer) {
				serverPlayer.sendSystemMessage(Component.translatable("item.delversrealm.recall_stone.sealed"), true);
			}
			return InteractionResult.FAIL;
		}
		return ItemUtils.startUsingInstantly(level, player, hand);
	}

	@Override
	public int getUseDuration(ItemStack stack, LivingEntity user) {
		return USE_TICKS;
	}

	@Override
	public ItemUseAnimation getUseAnimation(ItemStack stack) {
		return ItemUseAnimation.BOW;
	}

	@Override
	public void onUseTick(Level level, LivingEntity user, ItemStack stack, int ticksRemaining) {
		if (!(level instanceof ServerLevel serverLevel)) {
			return;
		}
		if (user.hurtTime > 0) {
			user.stopUsingItem();
			if (user instanceof ServerPlayer player) {
				player.getCooldowns().addCooldown(stack, 20);
				player.sendSystemMessage(Component.translatable("item.delversrealm.recall_stone.interrupted"), true);
			}
			return;
		}
		serverLevel.sendParticles(ParticleTypes.PORTAL, user.getX(), user.getY() + 1.0, user.getZ(), 6, 0.4, 0.6, 0.4, 0.3);
		if (ticksRemaining % 20 == 0) {
			level.playSound(null, user.blockPosition(), SoundEvents.RESPAWN_ANCHOR_CHARGE, SoundSource.PLAYERS, 0.6f, 1.8f - ticksRemaining / 80.0f);
		}
	}

	@Override
	public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity user) {
		if (level instanceof ServerLevel origin && user instanceof ServerPlayer player && level.dimension() != Dungeons.DUNGEON) {
			stack.consume(1, player);
			player.stopRiding();
			TeleportTransition home = player.findRespawnPositionAndUseSpawnBlock(false, TeleportTransition.DO_NOTHING);
			if (player.teleport(home) != null) {
				if (home.newLevel() == origin) { // travelling between dimensions brings them along anyway
					ModDimensions.bringCompanions(player, origin, origin);
				}
				player.resetFallDistance();
				home.newLevel().playSound(null, player.blockPosition(), SoundEvents.CHORUS_FRUIT_TELEPORT, SoundSource.PLAYERS, 1.0f, 0.8f);
			}
		}
		return stack;
	}
}
