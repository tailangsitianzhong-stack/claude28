package com.highjump.client.mixin;

import com.highjump.client.Director;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Whoever goes a hundred blocks a tick is looked for where they are next, and would not be drawn where they are now. */
@Mixin(EntityRenderer.class)
public abstract class EntityRendererMixin {
	@Inject(method = "affectedByCulling", at = @At("HEAD"), cancellable = true)
	private void highjump$seen(Entity entity, CallbackInfoReturnable<Boolean> cir) {
		if (Director.shots != null) {
			cir.setReturnValue(false);
		}
	}
}
