package com.babyoil.mixin.client;

import com.babyoil.client.Grey;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.layers.CarriedBlockLayer;
import net.minecraft.client.renderer.entity.state.EndermanRenderState;
import org.spongepowered.asm.mixin.Mixin;

/** The block an enderman carries keeps its colours, like everything that is held. */
@Mixin(CarriedBlockLayer.class)
public abstract class CarriedBlockLayerMixin {
	@WrapMethod(method = "submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;ILnet/minecraft/client/renderer/entity/state/EndermanRenderState;FF)V")
	private void babyoil$block(PoseStack pose, SubmitNodeCollector collector, int light, EndermanRenderState state, float yRot, float xRot, Operation<Void> original) {
		int before = Grey.set(0);
		try {
			original.call(pose, collector, light, state, yRot, xRot);
		} finally {
			Grey.set(before);
		}
	}
}
