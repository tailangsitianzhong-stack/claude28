package com.arrowchain.client.mixin;

import com.arrowchain.client.Looks;
import com.arrowchain.client.Scene;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** How frightened somebody of the scene is. */
@Mixin(LivingEntityRenderer.class)
public abstract class LivingEntityRendererMixin {
	@Inject(method = "extractRenderState(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;F)V", at = @At("TAIL"))
	private void arrowchain$fright(LivingEntity entity, LivingEntityRenderState state, float partialTicks, CallbackInfo ci) {
		if (Scene.plays()) {
			state.setData(Looks.EYES, Scene.eyes(entity, partialTicks));
			state.setData(Looks.PANIC, Scene.panic(entity, partialTicks));
		}
	}
}
