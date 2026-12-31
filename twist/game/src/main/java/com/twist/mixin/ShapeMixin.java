package com.twist.mixin;

import com.twist.Cast;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** How he holds the chart. */
@Mixin(HumanoidModel.class)
public abstract class ShapeMixin {
	@Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/HumanoidRenderState;)V", at = @At("TAIL"))
	private void twist$shape(HumanoidRenderState state, CallbackInfo ci) {
		Cast.shaped(state, (HumanoidModel<?>) (Object) this);
	}
}
