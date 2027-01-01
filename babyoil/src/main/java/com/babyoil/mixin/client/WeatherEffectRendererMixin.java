package com.babyoil.mixin.client;

import com.babyoil.BabyOil;
import com.babyoil.Stage;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.WeatherEffectRenderer;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.resources.Identifier;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(WeatherEffectRenderer.class)
public abstract class WeatherEffectRendererMixin {
	@Unique
	private static final Identifier BABYOIL$RAIN = BabyOil.id("textures/rain.png");

	/** NeoForge has two of them, and only one looks for the picture. */
	@ModifyExpressionValue(method = "render*", at = @At(value = "FIELD", opcode = Opcodes.GETSTATIC, target = "Lnet/minecraft/client/renderer/WeatherEffectRenderer;RAIN_LOCATION:Lnet/minecraft/resources/Identifier;"))
	private Identifier babyoil$rain(Identifier rain) {
		return babyoil$oil() ? BABYOIL$RAIN : rain;
	}

	/** Oil does not splash. */
	@WrapWithCondition(method = "tickRainParticles", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/ClientLevel;addParticle(Lnet/minecraft/core/particles/ParticleOptions;DDDDDD)V"))
	private boolean babyoil$splash(ClientLevel level, ParticleOptions particle, double x, double y, double z, double xa, double ya, double za) {
		return !babyoil$oil();
	}

	@Unique
	private static boolean babyoil$oil() {
		return Minecraft.getInstance().player instanceof Stage player && player.babyoil$stage() >= 3;
	}
}
