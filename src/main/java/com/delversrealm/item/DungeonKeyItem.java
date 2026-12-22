package com.delversrealm.item;

import com.delversrealm.dungeon.DungeonAltars;
import com.delversrealm.world.ModDimensions;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;

/** Used up at a sealed altar to open a dungeon (see DungeonAltarBlock). Used in the air it points to the nearest altar. */
public class DungeonKeyItem extends Item {
	private static final String[] ARROWS = {"↑", "↗", "→", "↘", "↓", "↙", "←", "↖"};

	public DungeonKeyItem(Properties properties) {
		super(properties);
	}

	/** Arrow towards {@code target} as seen by someone at {@code from} looking along {@code yaw}. */
	public static String arrow(BlockPos from, BlockPos target, float yaw) {
		double direction = Math.toDegrees(Math.atan2(-(target.getX() - from.getX()), target.getZ() - from.getZ()));
		return ARROWS[Math.floorMod(Math.round(Mth.wrapDegrees((float) direction - yaw) / 45.0f), 8)];
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (level instanceof ServerLevel serverLevel && player instanceof ServerPlayer serverPlayer) {
			Component message;
			if (level.dimension() != ModDimensions.CRYSTAL_CAVERNS) {
				message = Component.translatable("item.delversrealm.dungeon_key.wrong_dimension");
			} else {
				BlockPos from = player.blockPosition();
				Optional<BlockPos> altar = DungeonAltars.nearest(serverLevel, from);
				message = altar.<Component>map(pos -> Component.translatable("item.delversrealm.dungeon_key.points", arrow(from, pos, player.getYRot()),
						(int) Math.hypot(pos.getX() - from.getX(), pos.getZ() - from.getZ()), pos.getY() - from.getY() > 8 ? "▲" : pos.getY() - from.getY() < -8 ? "▼" : ""))
						.orElseGet(() -> Component.translatable("item.delversrealm.dungeon_key.none"));
				level.playSound(null, from, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.0f, 1.2f);
			}
			serverPlayer.sendSystemMessage(message, true);
			player.getCooldowns().addCooldown(player.getItemInHand(hand), 10);
		}
		return InteractionResult.SUCCESS;
	}
}
