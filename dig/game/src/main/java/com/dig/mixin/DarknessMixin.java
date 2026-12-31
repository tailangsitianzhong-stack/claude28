package com.dig.mixin;

import net.minecraft.client.renderer.fog.environment.DarknessFogEnvironment;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/** How far one sees in the warden's darkness: 15 blocks in the game. */
@Mixin(DarknessFogEnvironment.class)
public abstract class DarknessMixin {
	@ModifyConstant(method = "setupFog", constant = @Constant(floatValue = 15f))
	private float dig$far(float near) {
		return System.getenv("DIG_SEES") == null ? near : Float.parseFloat(System.getenv("DIG_SEES"));
	}
}
