package com.lastvillager.client.mixin;

import com.lastvillager.client.Show;
import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** While the scene plays, somebody else plays the player. */
@Mixin(MouseHandler.class)
public abstract class MouseHandlerMixin {
	@Inject(method = "turnPlayer", at = @At("HEAD"), cancellable = true)
	private void lastvillager$stays(double seconds, CallbackInfo ci) {
		if (Show.plays()) {
			ci.cancel();
		}
	}
}
