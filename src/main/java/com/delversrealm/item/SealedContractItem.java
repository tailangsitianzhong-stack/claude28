package com.delversrealm.item;

import com.delversrealm.companion.CompanionContracts;
import com.delversrealm.companion.PartyLimit;
import com.delversrealm.dungeon.Courses;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.phys.Vec3;

/** A companion sealed into a contract. Use on a block to call it back (the user becomes its owner). */
public class SealedContractItem extends Item {
	public SealedContractItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult useOn(UseOnContext context) {
		if (!(context.getLevel() instanceof ServerLevel level) || !(context.getPlayer() instanceof ServerPlayer player)) {
			return InteractionResult.SUCCESS;
		}
		if (Courses.isForgotten(player)) {
			player.sendSystemMessage(Component.translatable("dungeon.delversrealm.no_companions"), true);
			return InteractionResult.FAIL;
		}
		if (!PartyLimit.canAdd(player)) {
			player.sendSystemMessage(Component.translatable("companion.delversrealm.party_full", PartyLimit.limit(player)), true);
			return InteractionResult.FAIL;
		}
		BlockPos pos = context.getClickedPos().relative(context.getClickedFace());
		if (CompanionContracts.release(level, player, context.getItemInHand(), Vec3.atBottomCenterOf(pos)) == null) {
			player.sendSystemMessage(Component.translatable("companion.delversrealm.contract_broken"), true);
			return InteractionResult.FAIL;
		}
		return InteractionResult.SUCCESS;
	}
}
