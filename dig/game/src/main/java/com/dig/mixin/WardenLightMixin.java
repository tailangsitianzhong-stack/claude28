package com.dig.mixin;

import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.warden.Warden;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Around him it is dark, but he himself can be seen. */
@Mixin(EntityRenderer.class)
public abstract class WardenLightMixin {
	private static final int DIG$LIGHT = System.getenv("DIG_WARDEN") == null ? 14 : Integer.parseInt(System.getenv("DIG_WARDEN"));

	@Inject(method = "getPackedLightCoords", at = @At("RETURN"), cancellable = true)
	private void dig$seen(Entity entity, float partialTicks, CallbackInfoReturnable<Integer> cir) {
		if (entity instanceof Warden) {
			cir.setReturnValue(DIG$LIGHT << 4);
		}
	}
}
