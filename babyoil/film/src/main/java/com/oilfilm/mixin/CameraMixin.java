package com.oilfilm.mixin;

import com.oilfilm.Eye;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Looks from wherever the film wants it. */
@Mixin(Camera.class)
public abstract class CameraMixin {
	@Shadow
	private boolean detached;

	@Shadow
	protected abstract void setRotation(float yRot, float xRot, float roll);

	@Shadow
	protected abstract void setPosition(Vec3 position);

	@Inject(method = "alignWithEntity", at = @At("TAIL"))
	private void film$from(float partialTicks, CallbackInfo ci) {
		Eye eye = Eye.now;
		if (eye != null) {
			detached = true;
			setRotation(eye.yaw(), eye.pitch(), eye.roll());
			setPosition(eye.at());
		}
	}

	/** The picture is upright: without this his hand would be beside it. */
	@Inject(method = "calculateHudFov", at = @At("RETURN"), cancellable = true)
	private void film$hand(float partialTicks, CallbackInfoReturnable<Float> cir) {
		cir.setReturnValue(98f);
	}

	@Inject(method = "calculateFov", at = @At("RETURN"), cancellable = true)
	private void film$lens(float partialTicks, CallbackInfoReturnable<Float> cir) {
		if (Eye.now != null) {
			cir.setReturnValue(Eye.now.lens());
		} else if (!Double.isNaN(Eye.zoom)) {
			// as wide as the film wants it, and wider when he runs
			cir.setReturnValue((float) (cir.getReturnValue() / Minecraft.getInstance().options.fov().get() * Eye.zoom));
		}
	}
}
