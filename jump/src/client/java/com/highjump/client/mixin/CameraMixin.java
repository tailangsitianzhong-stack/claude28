package com.highjump.client.mixin;

import com.highjump.client.Director;
import com.highjump.client.Shot;
import net.minecraft.client.Camera;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Camera.class)
public abstract class CameraMixin {
	@Shadow
	private boolean detached;

	@Shadow
	protected abstract void setPosition(Vec3 position);

	@Shadow
	protected abstract void setRotation(float yRot, float xRot);

	@Inject(method = "alignWithEntity", at = @At("TAIL"))
	private void highjump$directed(float partialTick, CallbackInfo ci) {
		Shot shot = Director.shot(partialTick);
		if (shot != null) {
			setRotation(shot.yaw(), shot.pitch());
			setPosition(shot.eye());
			detached = true;
		}
	}

	@Inject(method = "calculateFov", at = @At("RETURN"), cancellable = true)
	private void highjump$lens(float partialTick, CallbackInfoReturnable<Float> cir) {
		Shot shot = Director.shot(partialTick);
		if (shot != null) {
			cir.setReturnValue(shot.fov());
		}
	}
}
