package com.twist.mixin;

import com.hypergamy.Grey;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.layers.IronGolemFlowerLayer;
import net.minecraft.client.renderer.entity.state.IronGolemRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

/** What it holds keeps its colours. */
@Mixin(IronGolemFlowerLayer.class)
public abstract class GolemArmMixin {
	@WrapMethod(method = "submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;ILnet/minecraft/client/renderer/entity/state/IronGolemRenderState;FF)V")
	private void twist$gift(PoseStack pose, SubmitNodeCollector collector, int light, IronGolemRenderState state, float yRot, float xRot, Operation<Void> original) {
		int before = Grey.set(0);
		try {
			original.call(pose, collector, light, state, yRot, xRot);
		} finally {
			Grey.set(before);
		}
	}

	/** A bottle is bigger than a poppy. */
	@ModifyArgs(method = "submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;ILnet/minecraft/client/renderer/entity/state/IronGolemRenderState;FF)V", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;scale(FFF)V"))
	private void twist$big(Args by) {
		by.setAll(0.85f, 0.85f, 0.85f);
	}
}
