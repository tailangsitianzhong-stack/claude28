package com.overbuilt.client.mixin;

import com.overbuilt.client.Show;
import net.minecraft.client.renderer.CloudRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** When the days fly by the clouds do so too. */
@Mixin(CloudRenderer.class)
public abstract class CloudRendererMixin {
	@ModifyVariable(method = "render", at = @At("HEAD"), argsOnly = true, ordinal = 1)
	private float overbuilt$fly(float partialTick) {
		long day = Show.day();
		return day < 0 ? partialTick : partialTick + day * 0.25f;
	}
}
