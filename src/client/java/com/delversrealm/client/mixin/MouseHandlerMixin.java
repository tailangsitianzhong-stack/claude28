package com.delversrealm.client.mixin;

import com.delversrealm.client.SkyView;
import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Seen from above the player looks where they walk: the mouse turns nothing. */
@Mixin(MouseHandler.class)
public abstract class MouseHandlerMixin {
	@Inject(method = "turnPlayer", at = @At("HEAD"), cancellable = true)
	private void delversrealm$stays(double seconds, CallbackInfo ci) {
		if (SkyView.isUp()) {
			ci.cancel();
		}
	}
}
