package com.hypergamy.mixin;

import com.hypergamy.Face;
import com.hypergamy.Grey;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.animal.parrot.ParrotModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.layers.ParrotOnShoulderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.ParrotRenderState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A parrot is a mob, even where it is drawn as a part of the player. */
@Mixin(ParrotOnShoulderLayer.class)
public abstract class ParrotOnShoulderLayerMixin {
	@Shadow
	@Final
	private ParrotModel model;

	@WrapMethod(method = "submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;ILnet/minecraft/client/renderer/entity/state/AvatarRenderState;FF)V")
	private void hypergamy$parrot(PoseStack pose, SubmitNodeCollector collector, int light, AvatarRenderState state, float yRot, float xRot, Operation<Void> original) {
		int before = Grey.set(15);
		try {
			original.call(pose, collector, light, state, yRot, xRot);
		} finally {
			Grey.set(before);
		}
	}

	@Inject(method = "submitOnShoulder", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;popPose()V"))
	private void hypergamy$face(CallbackInfo ci, @Local(argsOnly = true) PoseStack pose, @Local(argsOnly = true) SubmitNodeCollector collector, @Local(argsOnly = true, ordinal = 0) int light, @Local ParrotRenderState state) {
		state.lightCoords = light;
		Face.submit(model, state, pose, collector, false);
	}
}
