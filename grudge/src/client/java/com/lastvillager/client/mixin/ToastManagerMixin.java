package com.lastvillager.client.mixin;

import com.lastvillager.client.Show;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.toasts.ToastManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** No word on the screen while the scene plays, not from the game either. */
@Mixin(ToastManager.class)
public abstract class ToastManagerMixin {
	@Inject(method = "extractRenderState", at = @At("HEAD"), cancellable = true)
	private void lastvillager$silent(GuiGraphicsExtractor graphics, CallbackInfo ci) {
		if (Show.plays()) {
			ci.cancel();
		}
	}
}
