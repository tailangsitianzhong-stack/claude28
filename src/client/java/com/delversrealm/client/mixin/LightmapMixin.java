package com.delversrealm.client.mixin;

import com.delversrealm.client.DarkHall;
import net.minecraft.client.renderer.LightmapRenderStateExtractor;
import net.minecraft.client.renderer.state.LightmapRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LightmapRenderStateExtractor.class)
abstract class LightmapMixin {
	/** The hall of the light eater is darker than any other place. */
	@Inject(method = "extract", at = @At("RETURN"))
	private void delversrealm$darken(LightmapRenderState state, float partialTick, CallbackInfo info) {
		if (state.needsUpdate) {
			state.darknessEffectScale += DarkHall.amount(partialTick);
		}
	}
}
