package com.delversrealm.client.mixin;

import com.delversrealm.client.weapon.HeldWeapon;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.ArmedModel;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.ArmedEntityRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemInHandLayer.class)
public abstract class ItemInHandLayerMixin<S extends ArmedEntityRenderState, M extends EntityModel<S> & ArmedModel<S>> extends RenderLayer<S, M> {
	private ItemInHandLayerMixin(RenderLayerParent<S, M> renderer) {
		super(renderer);
	}

	@Inject(method = "submitArmWithItem", at = @At("HEAD"), cancellable = true)
	private void delversrealm$drawWeapon(S state, ItemStackRenderState item, ItemStack stack, HumanoidArm arm, PoseStack poseStack, SubmitNodeCollector collector,
			int light, CallbackInfo ci) {
		HeldWeapon weapon = state.getData(HeldWeapon.KEY);
		if (weapon != null && arm != state.mainArm && weapon.rig().twoHanded()) {
			// that hand is on the weapon, or holds a second one
			poseStack.pushPose();
			this.getParentModel().translateToHand(state, arm, poseStack);
			weapon.submitOther(poseStack, collector, light, state.outlineColor);
			poseStack.popPose();
			ci.cancel();
		} else if (weapon != null && arm == state.mainArm) {
			poseStack.pushPose();
			this.getParentModel().translateToHand(state, arm, poseStack);
			weapon.submit(poseStack, collector, light, state.outlineColor);
			poseStack.popPose();
			ci.cancel();
		}
	}
}
