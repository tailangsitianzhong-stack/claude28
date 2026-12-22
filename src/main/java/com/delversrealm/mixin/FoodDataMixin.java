package com.delversrealm.mixin;

import com.delversrealm.dungeon.DungeonRun;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.food.FoodData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** A full stomach does not heal in dungeons. */
@Mixin(FoodData.class)
public abstract class FoodDataMixin {
	@ModifyExpressionValue(method = "tick", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/level/gamerules/GameRules;get(Lnet/minecraft/world/level/gamerules/GameRule;)Ljava/lang/Object;"))
	private Object delversrealm$noNaturalHealing(Object original, @Local(argsOnly = true) ServerPlayer player) {
		return DungeonRun.blocksNaturalHealing(player) ? Boolean.FALSE : original;
	}
}
