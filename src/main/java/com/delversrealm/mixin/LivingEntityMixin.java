package com.delversrealm.mixin;

import com.delversrealm.dungeon.DungeonRun;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Every kind of healing (potions, golden apples, priests) draws from the same limited supply in dungeons. */
@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin {
	@ModifyVariable(method = "heal", at = @At("HEAD"), argsOnly = true)
	private float delversrealm$limitHealing(float amount) {
		return (Object) this instanceof ServerPlayer player && player.isAlive() ? DungeonRun.limitHealing(player, amount) : amount;
	}
}
