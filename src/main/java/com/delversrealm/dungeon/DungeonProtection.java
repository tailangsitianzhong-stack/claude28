package com.delversrealm.dungeon;

import com.delversrealm.block.DungeonTrapBlock;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;

/** Dungeons cannot be dug through, walled off or skipped. Creative players may do anything. */
public final class DungeonProtection {
	private DungeonProtection() {}

	static void init() {
		PlayerBlockBreakEvents.BEFORE.register((level, player, pos, state, blockEntity) -> {
			if (!applies(level, player) || state.is(Blocks.DECORATED_POT)) {
				return true;
			}
			if (DungeonTrapBlock.disarm(level, pos)) {
				player.giveExperiencePoints(2);
				tell(player, "disarmed");
				return false;
			}
			tell(player, "no_digging");
			return false;
		});
		UseBlockCallback.EVENT.register(DungeonProtection::useBlock);
		UseItemCallback.EVENT.register((player, level, hand) ->
				applies(level, player) && isForbidden(player.getItemInHand(hand).getItem()) ? refuse(player) : InteractionResult.PASS);
	}

	private static boolean applies(Level level, Player player) {
		return level.dimension() == Dungeons.DUNGEON && !player.getAbilities().instabuild;
	}

	private static InteractionResult useBlock(Player player, Level level, InteractionHand hand, BlockHitResult hit) {
		ItemStack stack = player.getItemInHand(hand);
		// Edible block items (carrots, berries) stay usable; nothing in a dungeon is farmland.
		if (!applies(level, player) || stack.has(DataComponents.FOOD) && !isForbidden(stack.getItem()) || !(stack.getItem() instanceof BlockItem) && !isForbidden(stack.getItem())) {
			return InteractionResult.PASS;
		}
		// Chests and barrels still open with a block in hand.
		boolean opens = level.getBlockState(hit.getBlockPos()).getMenuProvider(level, hit.getBlockPos()) != null && !player.isSecondaryUseActive();
		return opens ? InteractionResult.PASS : refuse(player);
	}

	/** Liquids, fire, explosives, and the fruit that teleports through walls. */
	private static boolean isForbidden(Item item) {
		return item instanceof BucketItem || item == Items.FLINT_AND_STEEL || item == Items.FIRE_CHARGE || item == Items.END_CRYSTAL || item == Items.CHORUS_FRUIT;
	}

	private static InteractionResult refuse(Player player) {
		tell(player, "no_building");
		return InteractionResult.FAIL;
	}

	private static void tell(Player player, String key) {
		player.sendOverlayMessage(Component.translatable("dungeon.delversrealm." + key));
	}
}
