package com.babyoil.mixin;

import com.babyoil.BabyOil;
import com.babyoil.OilGolem;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.DefaultAttributes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(DefaultAttributes.class)
public abstract class DefaultAttributesMixin {
	@Unique
	private static AttributeSupplier babyoil$golem;

	@Inject(method = "getSupplier", at = @At("HEAD"), cancellable = true)
	private static void babyoil$its(EntityType<? extends LivingEntity> type, CallbackInfoReturnable<AttributeSupplier> cir) {
		if (type == BabyOil.GOLEM) {
			if (babyoil$golem == null) {
				babyoil$golem = OilGolem.attributes();
			}
			cir.setReturnValue(babyoil$golem);
		}
	}

	@Inject(method = "hasSupplier", at = @At("HEAD"), cancellable = true)
	private static void babyoil$has(EntityType<?> type, CallbackInfoReturnable<Boolean> cir) {
		if (type == BabyOil.GOLEM) {
			cir.setReturnValue(true);
		}
	}
}
