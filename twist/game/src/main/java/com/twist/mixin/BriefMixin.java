package com.twist.mixin;

import com.twist.Cast;
import net.minecraft.client.particle.BaseAshSmokeParticle;
import net.minecraft.client.particle.ExplodeParticle;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleEngine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Where all life is played, a bang is over at once: its smoke goes within a quarter of a second. */
@Mixin(ParticleEngine.class)
public abstract class BriefMixin {
	@Inject(method = "add", at = @At("HEAD"))
	private void twist$brief(Particle particle, CallbackInfo ci) {
		if (Cast.life && (particle instanceof ExplodeParticle || particle instanceof BaseAshSmokeParticle)) {
			particle.setLifetime(2 + particle.getLifetime() % 4);
		}
	}
}
