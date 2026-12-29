package com.chaos.client.mixin;

import com.chaos.client.Director;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The body does not turn with the head while the scene holds it. */
@Mixin(LivingEntityRenderer.class)
public abstract class LivingEntityRendererMixin {
	@Inject(method = "extractRenderState(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;F)V", at = @At("TAIL"))
	private void chaos$faces(LivingEntity entity, LivingEntityRenderState state, float partialTicks, CallbackInfo ci) {
		if (Director.films && Director.acts != null && entity == Minecraft.getInstance().player) {
			state.bodyRot = Director.faces;
			state.yRot = 0;
			state.xRot = 0;
		}
	}
}
