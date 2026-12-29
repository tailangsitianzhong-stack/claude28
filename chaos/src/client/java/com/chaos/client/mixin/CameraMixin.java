package com.chaos.client.mixin;

import com.chaos.client.Director;
import net.minecraft.client.Camera;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The eyes stay the player's own; they are only thrown about when something blows up. */
@Mixin(Camera.class)
public abstract class CameraMixin {
	@Shadow
	private float xRot;

	@Shadow
	private float yRot;

	@Shadow
	@Final
	private Quaternionf rotation;

	@Shadow
	protected abstract void setRotation(float yRot, float xRot);

	@Shadow
	protected abstract void setPosition(Vec3 position);

	@Inject(method = "alignWithEntity", at = @At("TAIL"))
	private void chaos$shaken(float partialTick, CallbackInfo ci) {
		if (Director.films && Director.camera != null) {
			Director.Eye eye = Director.camera.apply(Director.seconds);
			setPosition(eye.at());
			setRotation(eye.yaw(), eye.pitch());
		}
		if (Director.films && (Director.shakeYaw != 0 || Director.shakePitch != 0 || Director.shakeRoll != 0)) {
			setRotation(yRot + Director.shakeYaw, xRot + Director.shakePitch);
			rotation.rotateZ((float) Math.toRadians(Director.shakeRoll));
		}
	}

	@Inject(method = "calculateFov", at = @At("RETURN"), cancellable = true)
	private void chaos$lens(float partialTick, CallbackInfoReturnable<Float> cir) {
		if (Director.films) {
			cir.setReturnValue(cir.getReturnValue() * Director.lens);
		}
	}
}
