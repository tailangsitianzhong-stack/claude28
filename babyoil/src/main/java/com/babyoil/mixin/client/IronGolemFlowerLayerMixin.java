package com.babyoil.mixin.client;

import com.babyoil.client.Grey;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.layers.IronGolemFlowerLayer;
import net.minecraft.client.renderer.entity.state.IronGolemRenderState;
import org.spongepowered.asm.mixin.Mixin;

/** The one thing on it that has a colour. */
@Mixin(IronGolemFlowerLayer.class)
public abstract class IronGolemFlowerLayerMixin {
	@WrapMethod(method = "submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;ILnet/minecraft/client/renderer/entity/state/IronGolemRenderState;FF)V")
	private void babyoil$bottle(PoseStack pose, SubmitNodeCollector collector, int light, IronGolemRenderState state, float yRot, float xRot, Operation<Void> original) {
		int before = Grey.set(0);
		try {
			original.call(pose, collector, light, state, yRot, xRot);
		} finally {
			Grey.set(before);
		}
	}
}
