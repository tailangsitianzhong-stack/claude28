package com.budgetelytra.client.mixin;

import com.budgetelytra.client.Scene;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Those of the scene go where the script says. */
@Mixin(ClientLevel.class)
public abstract class ClientLevelMixin {
	@Inject(method = "tickNonPassenger", at = @At("HEAD"), cancellable = true)
	private void budgetelytra$plays(Entity entity, CallbackInfo ci) {
		if (Scene.ticks(entity)) {
			ci.cancel();
		}
	}
}
