package com.arrowchain.client.mixin;

import com.arrowchain.client.Scene;
import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Once the camera is on its own the mouse does not turn the player. */
@Mixin(MouseHandler.class)
public abstract class MouseHandlerMixin {
	@Inject(method = "turnPlayer", at = @At("HEAD"), cancellable = true)
	private void arrowchain$stays(double seconds, CallbackInfo ci) {
		if (Scene.directs()) {
			ci.cancel();
		}
	}
}
