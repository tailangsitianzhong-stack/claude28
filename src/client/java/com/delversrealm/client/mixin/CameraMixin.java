package com.delversrealm.client.mixin;

import com.delversrealm.client.ScreenShake;
import com.delversrealm.client.SkyView;
import com.delversrealm.client.weapon.WeaponMotions;
import net.minecraft.client.Camera;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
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
	private Entity entity;
	@Shadow
	private Vec3 position;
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
	private void delversrealm$rushAfterBlink(float partialTick, CallbackInfo ci) {
		Vec3 offset = WeaponMotions.cameraOffset(entity, partialTick);
		if (offset != Vec3.ZERO) {
			setPosition(position.add(offset));
		}
		float above = SkyView.share(partialTick);
		if (above > 0.0f) {
			setRotation(yRot + Mth.wrapDegrees(SkyView.yaw(partialTick) - yRot) * above, Mth.lerp(above, xRot, SkyView.pitch(partialTick)));
			setPosition(position.lerp(SkyView.position(partialTick), above));
			detached |= above > 0.04f; // before that it would see the inside of the player's head
		}
		float shakes = ScreenShake.turn(partialTick, false);
		if (shakes != 0.0f) {
			setRotation(yRot + ScreenShake.turn(partialTick, true), xRot + shakes);
		}
	}

	@Inject(method = "calculateFov", at = @At("RETURN"), cancellable = true)
	private void delversrealm$wholeFloor(float partialTick, CallbackInfoReturnable<Float> cir) {
		float above = SkyView.share(partialTick);
		if (above > 0.0f) {
			cir.setReturnValue(Mth.lerp(above, cir.getReturnValue(), SkyView.fov()));
		}
	}
}
