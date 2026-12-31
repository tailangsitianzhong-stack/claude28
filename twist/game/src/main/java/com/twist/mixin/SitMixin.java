package com.twist.mixin;

import com.twist.Folk;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Who sits in school has nothing under him that the game would know. */
@Mixin(HumanoidMobRenderer.class)
public abstract class SitMixin {
	@Inject(method = "extractHumanoidRenderState", at = @At("TAIL"))
	private static void twist$sits(LivingEntity entity, HumanoidRenderState state, float partialTicks, ItemModelResolver items, CallbackInfo ci) {
		if (entity instanceof Folk folk && folk.sits()) {
			state.isPassenger = true;
		}
	}
}
