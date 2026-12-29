package com.chaos.client.mixin;

import com.chaos.client.Director;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.Mannequin;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Whoever is put somewhere else between two ticks must not be left out because of where they were. */
@Mixin(EntityRenderer.class)
public abstract class EntityRendererMixin {
	@Inject(method = "affectedByCulling", at = @At("HEAD"), cancellable = true)
	private void chaos$seen(Entity entity, CallbackInfoReturnable<Boolean> cir) {
		if (Director.films) {
			cir.setReturnValue(false);
		}
	}

	/** They come through the fire and do not mind. */
	@Inject(method = "extractRenderState", at = @At("TAIL"))
	private void chaos$unburnt(Entity entity, EntityRenderState state, float partialTicks, CallbackInfo ci) {
		if (Director.films && entity instanceof Mannequin) {
			state.displayFireAnimation = false;
		}
		if (Director.films && Director.acts != null && entity == Minecraft.getInstance().player) {
			state.y += Director.lift;
		}
	}
}
