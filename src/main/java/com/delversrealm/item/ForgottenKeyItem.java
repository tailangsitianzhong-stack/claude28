package com.delversrealm.item;

import com.delversrealm.ruins.GreatRuins;
import com.delversrealm.world.ModDimensions;
import com.delversrealm.world.RealmGate;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/** Opens the gates to the Forgotten Ruins. Used in the air there, it points to the nearest great ruin its user has not been to. */
public class ForgottenKeyItem extends GateKeyItem {
	public ForgottenKeyItem(Properties properties) {
		super(properties, () -> RealmGate.FORGOTTEN);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (level instanceof ServerLevel serverLevel && player instanceof ServerPlayer serverPlayer) {
			serverPlayer.sendSystemMessage(point(serverLevel, serverPlayer), true);
			level.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.0f, 0.7f);
			player.getCooldowns().addCooldown(player.getItemInHand(hand), 10);
		}
		return InteractionResult.SUCCESS;
	}

	private static Component point(ServerLevel level, ServerPlayer player) {
		if (level.dimension() != ModDimensions.FORGOTTEN_RUINS) {
			return Component.translatable("item.delversrealm.forgotten_key.elsewhere");
		}
		BlockPos from = player.blockPosition();
		Optional<GreatRuins.Site> nearest = GreatRuins.nearest(level, from, player.isShiftKeyDown() ? null : player);
		return nearest.<Component>map(site -> Component.translatable("item.delversrealm.forgotten_key.points", DungeonKeyItem.arrow(from, site.centre(), player.getYRot()),
				site.type().title(), (int) GreatRuins.horizontal(site.centre(), from), site.centre().getY()))
				.orElseGet(() -> Component.translatable("item.delversrealm.forgotten_key.none"));
	}
}
