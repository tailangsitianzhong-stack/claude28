package com.twist.mixin;

import com.twist.Cast;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** People can flash, as a creeper does. */
@Mixin(LivingEntityRenderer.class)
public abstract class WhiteMixin {
	@Inject(method = "getWhiteOverlayProgress", at = @At("RETURN"), cancellable = true)
	private void twist$white(LivingEntityRenderState state, CallbackInfoReturnable<Float> cir) {
		float white = Cast.white(state);
		if (white > 0) {
			cir.setReturnValue(white);
		}
	}
}
