package com.doubletake.client.mixin;

import com.doubletake.client.Show;
import com.doubletake.client.Shot;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Final;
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
	@Final
	private Quaternionf rotation;

	@Shadow
	@Final
	private Vector3f up;

	@Shadow
	@Final
	private Vector3f left;

	@Shadow
	protected abstract void setPosition(Vec3 position);

	@Shadow
	protected abstract void setRotation(float yRot, float xRot);

	@Inject(method = "alignWithEntity", at = @At("TAIL"))
	private void doubletake$directed(float partialTick, CallbackInfo ci) {
		Shot shot = Show.shot(partialTick);
		if (shot != null) {
			setRotation(shot.yaw(), shot.pitch());
			rotation.rotateZ(-shot.roll() * Mth.DEG_TO_RAD);
			new Vector3f(0, 1, 0).rotate(rotation, up);
			new Vector3f(-1, 0, 0).rotate(rotation, left);
			setPosition(shot.eye());
			detached = true;
		}
	}

	@Inject(method = "extractRenderState", at = @At("TAIL"))
	private void doubletake$walks(CameraRenderState cameraState, float partialTick, CallbackInfo ci) {
		if (Show.plays()) {
			Show.rock(cameraState.entityRenderState);
		}
	}

	@Inject(method = "calculateFov", at = @At("RETURN"), cancellable = true)
	private void doubletake$lens(float partialTick, CallbackInfoReturnable<Float> cir) {
		Shot shot = Show.shot(partialTick);
		if (shot != null) {
			cir.setReturnValue(shot.fov());
		}
	}
}
