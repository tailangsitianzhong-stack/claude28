package com.delversrealm.test.mixin;

import com.delversrealm.test.client.Film;
import net.minecraft.client.Camera;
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

/** While something is filmed the camera is where {@link Film} wants it, whoever the player is and wherever. */
@Mixin(value = Camera.class, priority = 2000)
public abstract class FilmCameraMixin {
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
	private void film$view(float partialTick, CallbackInfo ci) {
		Film.View view = Film.view;
		if (view != null) {
			setRotation(view.yaw(), view.pitch());
			if (view.roll() != 0.0) {
				rotation.rotateZ((float) Math.toRadians(view.roll()));
				up.set(0.0f, 1.0f, 0.0f).rotate(rotation);
				left.set(-1.0f, 0.0f, 0.0f).rotate(rotation);
			}
			setPosition(view.eye());
			detached = true;
		}
	}

	@Inject(method = "calculateFov", at = @At("RETURN"), cancellable = true)
	private void film$lens(float partialTick, CallbackInfoReturnable<Float> cir) {
		if (Film.view != null) {
			cir.setReturnValue((float) Film.view.fov());
		}
	}
}
