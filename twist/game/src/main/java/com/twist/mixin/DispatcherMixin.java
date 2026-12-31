package com.twist.mixin;

import com.twist.Cast;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Only those who play in a shot are seen, and they do what it says. */
@Mixin(EntityRenderDispatcher.class)
public abstract class DispatcherMixin {
	@Inject(method = "shouldRender", at = @At("HEAD"), cancellable = true)
	private <E extends Entity> void twist$seen(E entity, Frustum culler, double camX, double camY, double camZ, float partialTicks, CallbackInfoReturnable<Boolean> cir) {
		if (Cast.on()) {
			cir.setReturnValue(Cast.plays(entity));
		}
	}

	@Inject(method = "extractEntity", at = @At("RETURN"))
	private <E extends Entity> void twist$plays(E entity, float partialTicks, CallbackInfoReturnable<EntityRenderState> cir) {
		Cast.pose(entity, cir.getReturnValue());
	}
}
