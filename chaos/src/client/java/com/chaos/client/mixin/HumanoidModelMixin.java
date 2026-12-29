package com.chaos.client.mixin;

import com.chaos.client.Director;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The player, and the armour on the player, move as the scene wants it. */
@Mixin(HumanoidModel.class)
public abstract class HumanoidModelMixin {
	@Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/HumanoidRenderState;)V", at = @At("TAIL"))
	private void chaos$acts(HumanoidRenderState state, CallbackInfo ci) {
		var acts = Director.acts;
		if (Director.films && acts != null && state instanceof AvatarRenderState) {
			acts.accept((HumanoidModel<?>) (Object) this, Director.seconds);
		}
	}
}
