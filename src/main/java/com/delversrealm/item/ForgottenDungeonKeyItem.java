package com.delversrealm.item;

import com.delversrealm.dungeon.RuinAltars;
import com.delversrealm.world.ModDimensions;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * Used up at a sealed altar beside a great ruin of the Forgotten Ruins; where that stands says which dungeon opens. Used in
 * the air it points to the nearest of those altars, and while sneaking to the nearest of every dungeon.
 */
public class ForgottenDungeonKeyItem extends Item {
	public ForgottenDungeonKeyItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (level instanceof ServerLevel serverLevel && player instanceof ServerPlayer serverPlayer) {
			serverPlayer.sendSystemMessage(point(serverLevel, serverPlayer, player.getItemInHand(hand)), true);
			level.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.0f, 0.9f);
			player.getCooldowns().addCooldown(player.getItemInHand(hand), 10);
		}
		return InteractionResult.SUCCESS;
	}

	/** Where its altars are. */
	protected ResourceKey<Level> realm() {
		return ModDimensions.FORGOTTEN_RUINS;
	}

	/** The altars it still opens, the nearest first. */
	protected List<RuinAltars.Found> altars(ServerLevel level, BlockPos from, ItemStack key) {
		return RuinAltars.nearest(level, from).stream().filter(found -> !SunKey.conquered(key).contains(found.theme().id)).toList(); // a sunlit key has no more to do there
	}

	private Component point(ServerLevel level, ServerPlayer player, ItemStack key) {
		if (level.dimension() != realm()) {
			return Component.translatable(getDescriptionId() + ".elsewhere");
		}
		BlockPos from = player.blockPosition();
		List<RuinAltars.Found> altars = altars(level, from, key);
		return altars.isEmpty() ? Component.translatable("item.delversrealm.forgotten_dungeon_key.none")
				: ComponentUtils.formatList(player.isShiftKeyDown() ? altars : altars.subList(0, 1), Component.literal("  "), found ->
						Component.translatable("item.delversrealm.forgotten_dungeon_key.points", DungeonKeyItem.arrow(from, found.pos(), player.getYRot()), found.theme().title(),
								(int) Math.hypot(found.pos().getX() - from.getX(), found.pos().getZ() - from.getZ())));
	}
}
