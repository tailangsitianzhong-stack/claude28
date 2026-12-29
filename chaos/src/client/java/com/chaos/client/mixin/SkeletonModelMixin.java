package com.chaos.client.mixin;

import com.chaos.client.Director;
import net.minecraft.client.model.monster.skeleton.SkeletonModel;
import net.minecraft.client.renderer.entity.state.SkeletonRenderState;
import net.minecraft.util.Mth;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Hands together before the chest, and an arm that gives the sign to shoot. */
@Mixin(SkeletonModel.class)
public abstract class SkeletonModelMixin {
	@Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/SkeletonRenderState;)V", at = @At("TAIL"))
	private void chaos$hands(SkeletonRenderState state, CallbackInfo ci) {
		SkeletonModel<?> model = (SkeletonModel<?>) (Object) this;
		float hands = Director.hands;
		if (Director.films && hands > 0) {
			model.rightArm.xRot = Mth.lerp(hands, model.rightArm.xRot, -1.25f);
			model.leftArm.xRot = Mth.lerp(hands, model.leftArm.xRot, -1.25f);
			model.rightArm.yRot = Mth.lerp(hands, model.rightArm.yRot, -0.5f);
			model.leftArm.yRot = Mth.lerp(hands, model.leftArm.yRot, 0.5f);
			model.rightArm.zRot = model.leftArm.zRot = 0;
		}
		float arm = Director.arm;
		if (Director.films && arm != 0) { // up over the head, and down at whoever is meant
			model.rightArm.xRot = arm;
			model.rightArm.yRot = 0;
			model.rightArm.zRot = 0;
		}
	}
}
