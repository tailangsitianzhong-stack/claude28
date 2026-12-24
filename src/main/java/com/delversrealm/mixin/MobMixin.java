package com.delversrealm.mixin;

import com.delversrealm.item.ArmorEffects;
import com.delversrealm.item.SandDance;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Whoever has lost sight of everybody in a cloud of sand takes no aim at anybody; and nobody at one hidden by the sand king's garb. */
@Mixin(Mob.class)
public abstract class MobMixin {
	@ModifyVariable(method = "setTarget", at = @At("HEAD"), argsOnly = true)
	private LivingEntity delversrealm$lost(LivingEntity target) {
		Mob self = (Mob) (Object) this;
		return target != null && !self.level().isClientSide() && (SandDance.isLost(self) || target instanceof ServerPlayer player && ArmorEffects.hidden(self, player)) ? null : target;
	}
}
