package com.delversrealm.item;

import com.delversrealm.companion.CompanionContracts;
import com.delversrealm.companion.CompanionEntity;
import com.delversrealm.companion.CompanionJob;
import com.delversrealm.companion.PartyLimit;
import com.delversrealm.dungeon.Courses;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.phys.Vec3;

/**
 * Recruit contract: use on a block to recruit a companion there, leaving the player an empty contract.
 * {@code job == null} gives a random job; job-specific contracts are crafted with an extra ingredient.
 */
public class CompanionContractItem extends Item {
	private final CompanionJob job;

	public CompanionContractItem(Properties properties, CompanionJob job) {
		super(properties);
		this.job = job;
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
		CompanionEntity companion = CompanionContracts.recruit(level, player, Vec3.atBottomCenterOf(pos), job);
		if (companion == null) {
			return InteractionResult.FAIL;
		}
		ItemStack stack = context.getItemInHand();
		if (!player.getAbilities().instabuild) {
			stack.shrink(1);
			CompanionContracts.give(player, new ItemStack(ModItems.EMPTY_CONTRACT));
		}
		player.sendSystemMessage(Component.translatable("companion.delversrealm.recruited", companion.getDisplayName()));
		return InteractionResult.SUCCESS;
	}
}
