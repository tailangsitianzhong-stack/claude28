package com.delversrealm.item;

import com.delversrealm.block.DungeonAltarBlock;
import com.delversrealm.ruins.AbyssSites;
import com.delversrealm.ruins.GreatRuins;
import com.delversrealm.world.ModDimensions;
import com.delversrealm.world.RealmGate;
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

/** Opens the gates to the Abyssal Kingdom. Used in the air there, it points to the castle and the next seal tower. */
public class AbyssKeyItem extends GateKeyItem {
	public AbyssKeyItem(Properties properties) {
		super(properties, () -> RealmGate.ABYSS);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (level instanceof ServerLevel serverLevel && player instanceof ServerPlayer serverPlayer) {
			serverPlayer.sendSystemMessage(point(serverLevel, serverPlayer), true);
			level.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.0f, 0.5f);
			player.getCooldowns().addCooldown(player.getItemInHand(hand), 10);
		}
		return InteractionResult.SUCCESS;
	}

	private static Component point(ServerLevel level, ServerPlayer player) {
		if (level.dimension() != ModDimensions.ABYSSAL_KINGDOM) {
			return Component.translatable("item.delversrealm.abyss_key.elsewhere");
		}
		BlockPos from = player.blockPosition();
		BlockPos castle = AbyssSites.castle(level, from.getX(), from.getZ()).centre();
		BlockPos tower = AbyssSites.nextTower(level, player).centre();
		return Component.translatable("item.delversrealm.abyss_key.points",
				DungeonKeyItem.arrow(from, castle, player.getYRot()), (int) GreatRuins.horizontal(castle, from),
				DungeonKeyItem.arrow(from, tower, player.getYRot()), (int) GreatRuins.horizontal(tower, from),
				player.getInventory().countItem(ModItems.ABYSS_SIGIL), DungeonAltarBlock.SIGILS);
	}
}
