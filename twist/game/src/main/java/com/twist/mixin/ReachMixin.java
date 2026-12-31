package com.twist.mixin;

import com.twist.Still;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.monster.creaking.CreakingModel;
import net.minecraft.client.renderer.entity.state.CreakingRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Its arms are lifted over somebody. */
@Mixin(CreakingModel.class)
public abstract class ReachMixin {
	@Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/CreakingRenderState;)V", at = @At("TAIL"))
	private void twist$reach(CreakingRenderState state, CallbackInfo ci) {
		Still still = Still.DRAWN.get(state);
		if (still != null && still.arms() != 0) {
			ModelPart body = ((EntityModel<?>) (Object) this).root().getChild("root").getChild("upper_body");
			body.xRot += (float) Math.toRadians(still.bends());
			if (body.hasChild("right_arm")) { // the glowing eyes are a model of their own, without arms
				ModelPart right = body.getChild("right_arm");
				ModelPart left = body.getChild("left_arm");
				right.xRot = (float) Math.toRadians(-still.arms());
				right.zRot = (float) Math.toRadians(16);
				left.xRot = (float) Math.toRadians(-still.arms() + 14);
				left.zRot = (float) Math.toRadians(-20);
			}
		}
	}
}
