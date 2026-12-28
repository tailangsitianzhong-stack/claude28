package com.threehours.client.mixin;

import com.threehours.client.Scene;
import net.minecraft.client.model.animal.golem.IronGolemModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.state.IronGolemRenderState;
import net.minecraft.util.Mth;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The golem that looks at its own hands, and has no head for as long as the camera is in it. */
@Mixin(IronGolemModel.class)
public abstract class IronGolemModelMixin {
	@Shadow
	@Final
	private ModelPart head;
	@Shadow
	@Final
	private ModelPart rightArm;
	@Shadow
	@Final
	private ModelPart leftArm;

	@Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/IronGolemRenderState;)V", at = @At("TAIL"))
	private void threehours$hands(IronGolemRenderState state, CallbackInfo ci) {
		boolean mine = state.getDataOrDefault(Scene.HEADLESS, false);
		head.visible = !mine;
		if (mine) { // or one would see little else
			rightArm.xRot *= 0.62f;
			leftArm.xRot *= 0.62f;
		}
		float up = state.getDataOrDefault(Scene.ARMS, 0.0f);
		rightArm.yRot = leftArm.yRot = rightArm.zRot = leftArm.zRot = 0;
		if (up > 0) {
			float t = state.ageInTicks;
			rightArm.xRot = Mth.lerp(up, rightArm.xRot, -1.28f + 0.10f * Mth.sin(t * 0.21f));
			leftArm.xRot = Mth.lerp(up, leftArm.xRot, -1.24f + 0.12f * Mth.sin(t * 0.17f + 2));
			rightArm.yRot = up * (-0.30f + 0.05f * Mth.sin(t * 0.13f));
			leftArm.yRot = up * (0.30f + 0.05f * Mth.sin(t * 0.11f + 1));
			rightArm.zRot = up * 0.25f * Mth.sin(t * 0.15f);
			leftArm.zRot = up * 0.25f * Mth.sin(t * 0.14f + 1.5f);
		}
	}
}
