package com.threehours.client.mixin;

import com.threehours.client.Scene;
import com.threehours.client.Shot;
import net.minecraft.client.Camera;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The shots of the scene. */
@Mixin(Camera.class)
public abstract class CameraMixin {
	@Shadow
	private boolean detached;

	@Shadow
	protected abstract void setPosition(Vec3 position);

	@Shadow
	protected abstract void setRotation(float yRot, float xRot);

	@Inject(method = "alignWithEntity", at = @At("TAIL"))
	private void threehours$directed(float partialTick, CallbackInfo ci) {
		Shot shot = Scene.shot(partialTick);
		if (shot != null) {
			setRotation(shot.yaw(), shot.pitch());
			setPosition(shot.eye());
			detached = true;
		}
	}

	@Inject(method = "calculateFov", at = @At("RETURN"), cancellable = true)
	private void threehours$lens(float partialTick, CallbackInfoReturnable<Float> cir) {
		Shot shot = Scene.shot(partialTick);
		if (shot != null) {
			cir.setReturnValue(shot.fov());
		}
	}
}
