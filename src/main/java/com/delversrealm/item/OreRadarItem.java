package com.delversrealm.item;

import com.delversrealm.radar.OreRadar;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;

/** Right-click to make nearby ores glow through walls for a few seconds. */
public class OreRadarItem extends Item {
	public static final int COOLDOWN_TICKS = 60;

	private final int radius;

	public OreRadarItem(Properties properties, int radius) {
		super(properties);
		this.radius = radius;
	}

	public int radius() {
		return radius;
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (level.isClientSide() || !(player instanceof ServerPlayer serverPlayer)) {
			return InteractionResult.SUCCESS;
		}
		int found = OreRadar.scan(serverPlayer, radius);
		serverPlayer.getCooldowns().addCooldown(player.getItemInHand(hand), COOLDOWN_TICKS);
		serverPlayer.sendSystemMessage(found > 0
				? Component.translatable("message.delversrealm.radar.found", found)
				: Component.translatable("message.delversrealm.radar.none"), true);
		return InteractionResult.SUCCESS;
	}
}
