package com.dig.mixin;

import net.minecraft.client.renderer.fog.environment.DarknessFogEnvironment;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/** In the warden's darkness the gate behind him can still be made out. */
@Mixin(DarknessFogEnvironment.class)
public abstract class DarknessMixin {
	@ModifyConstant(method = "setupFog", constant = @Constant(floatValue = 15f))
	private float dig$far(float near) {
		return 44;
	}
}
