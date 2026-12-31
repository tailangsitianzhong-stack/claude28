package com.twist.mixin;

import com.twist.Still;
import net.minecraft.client.renderer.entity.CreakingRenderer;
import net.minecraft.client.renderer.entity.state.CreakingRenderState;
import net.minecraft.world.entity.monster.creaking.Creaking;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** It freezes in the middle of whatever it was doing. */
@Mixin(CreakingRenderer.class)
public abstract class CreakingMixin {
	@Inject(method = "extractRenderState(Lnet/minecraft/world/entity/monster/creaking/Creaking;Lnet/minecraft/client/renderer/entity/state/CreakingRenderState;F)V", at = @At("TAIL"))
	private void twist$still(Creaking entity, CreakingRenderState state, float partialTicks, CallbackInfo ci) {
		Still still = Still.of(entity.getId());
		Still.DRAWN.put(state, still);
		if (still != null) {
			state.canMove = true;
			state.walkAnimationPos = still.stride();
			state.walkAnimationSpeed = still.stride() == 0 ? 0 : 1;
			state.eyesGlowing = true;
			state.yRot = still.yaw();
			state.xRot = still.pitch();
			if (still.blow() > 0) { // so far into its blow, in ticks
				state.ageInTicks = 100 + still.blow();
				state.attackAnimationState.start(100);
			} else {
				state.attackAnimationState.stop();
			}
		}
	}
}
