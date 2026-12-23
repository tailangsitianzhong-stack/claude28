package com.delversrealm.client.mixin;

import com.delversrealm.client.weapon.HeldWeapon;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Players, and what they wear, take the pose of the weapon they hold. */
@Mixin(HumanoidModel.class)
public abstract class HumanoidModelMixin {
	@Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/HumanoidRenderState;)V", at = @At("TAIL"))
	private void delversrealm$poseWithWeapon(HumanoidRenderState state, CallbackInfo ci) {
		HeldWeapon weapon = state.getData(HeldWeapon.KEY);
		if (weapon != null) {
			weapon.apply((HumanoidModel<?>) (Object) this, state);
		}
	}
}
