package com.delversrealm.mixin;

import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(LivingEntity.class)
public interface LivingEntityAccessor {
	/** Ticks since the last attack, which decide how strong the next one is. */
	@Accessor("attackStrengthTicker")
	void delversrealm$setAttackStrengthTicker(int ticks);
}
