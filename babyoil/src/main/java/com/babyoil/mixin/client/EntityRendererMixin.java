package com.babyoil.mixin.client;

import com.babyoil.Turned;
import com.babyoil.client.Shade;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(EntityRenderer.class)
public abstract class EntityRendererMixin {
	@Inject(method = "extractRenderState", at = @At("TAIL"))
	private void babyoil$shade(Entity entity, EntityRenderState state, float partial, CallbackInfo ci) {
		((Shade) state).babyoil$shade(entity instanceof LivingEntity one ? Turned.of(one).babyoil$shade() : 0);
	}
}
