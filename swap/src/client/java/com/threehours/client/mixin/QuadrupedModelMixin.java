package com.threehours.client.mixin;

import com.threehours.client.Scene;
import net.minecraft.client.model.QuadrupedModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.util.Mth;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A pig that sits in the saddle like somebody on two legs: all of it is turned up already, so the head has to look ahead again and the legs go around what it rides. */
@Mixin(QuadrupedModel.class)
public abstract class QuadrupedModelMixin {
	@Shadow
	@Final
	protected ModelPart head;
	@Shadow
	@Final
	protected ModelPart rightHindLeg;
	@Shadow
	@Final
	protected ModelPart leftHindLeg;
	@Shadow
	@Final
	protected ModelPart rightFrontLeg;
	@Shadow
	@Final
	protected ModelPart leftFrontLeg;

	@Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;)V", at = @At("TAIL"))
	private void threehours$sits(LivingEntityRenderState state, CallbackInfo ci) {
		if (!state.getDataOrDefault(Scene.UPRIGHT, false)) {
			return;
		}
		head.z -= 6;
		head.y -= 2;
		head.zRot = head.yRot;
		head.yRot = 0;
		head.xRot += 1.47f;
		float rides = 0.12f * Mth.sin(state.ageInTicks * 0.7f);
		rightHindLeg.xRot = leftHindLeg.xRot = 0.75f + rides;
		rightHindLeg.zRot = 0.75f;
		leftHindLeg.zRot = -0.75f;
		rightFrontLeg.xRot = -0.1f + rides;
		leftFrontLeg.xRot = 0.35f - rides;
	}
}
