package com.delversrealm.item;

import com.delversrealm.companion.CompanionEntity;
import com.delversrealm.companion.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;

/** Use on a block to recruit a new companion there. */
public class CompanionContractItem extends Item {
	public CompanionContractItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult useOn(UseOnContext context) {
		if (!(context.getLevel() instanceof ServerLevel level) || !(context.getPlayer() instanceof ServerPlayer player)) {
			return InteractionResult.SUCCESS;
		}
		BlockPos pos = context.getClickedPos().relative(context.getClickedFace());
		CompanionEntity companion = ModEntities.COMPANION.create(level, EntitySpawnReason.MOB_SUMMONED);
		if (companion == null) {
			return InteractionResult.FAIL;
		}
		companion.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, player.getYRot() + 180.0f, 0.0f);
		companion.recruit(player);
		level.addFreshEntity(companion);
		if (!player.getAbilities().instabuild) {
			context.getItemInHand().shrink(1);
		}
		player.sendSystemMessage(Component.translatable("companion.delversrealm.recruited", companion.getDisplayName()));
		return InteractionResult.SUCCESS;
	}
}
