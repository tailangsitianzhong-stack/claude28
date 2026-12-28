package com.fastest.client.mixin;

import com.fastest.client.Scene;
import net.minecraft.client.particle.ParticleEngine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** When the scene stands still, so does what is in the air. */
@Mixin(ParticleEngine.class)
public abstract class ParticleEngineMixin {
	@Inject(method = "tick", at = @At("HEAD"), cancellable = true)
	private void fastest$held(CallbackInfo ci) {
		if (Scene.held) {
			ci.cancel();
		}
	}
}
