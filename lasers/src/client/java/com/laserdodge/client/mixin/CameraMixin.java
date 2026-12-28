package com.laserdodge.client.mixin;

import com.laserdodge.client.Director;
import net.minecraft.client.Camera;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The shots of the sketch, and the shake when something hits. */
@Mixin(Camera.class)
public abstract class CameraMixin {
	@Shadow
	private boolean detached;
	@Shadow
	private float xRot;
	@Shadow
	private float yRot;

	@Shadow
	protected abstract void setPosition(Vec3 position);

	@Shadow
	protected abstract void setRotation(float yRot, float xRot);

	@Inject(method = "alignWithEntity", at = @At("TAIL"))
	private void laserdodge$directed(float partialTick, CallbackInfo ci) {
		Director.Shot shot = Director.shot(partialTick);
		if (shot != null) {
			setRotation(shot.yaw(), shot.pitch());
			setPosition(shot.eye());
			detached = true;
		}
		float shakes = Director.shakes(partialTick);
		if (shakes > 0.0f) {
			setRotation(yRot + shakes * Director.wobble(partialTick, 0), xRot + shakes * Director.wobble(partialTick, 1));
		}
	}

	@Inject(method = "calculateFov", at = @At("RETURN"), cancellable = true)
	private void laserdodge$lens(float partialTick, CallbackInfoReturnable<Float> cir) {
		Director.Shot shot = Director.shot(partialTick);
		if (shot != null) {
			cir.setReturnValue(shot.fov());
		}
	}
}
