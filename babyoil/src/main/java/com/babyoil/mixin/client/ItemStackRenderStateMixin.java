package com.babyoil.mixin.client;

import com.babyoil.client.Grey;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import org.spongepowered.asm.mixin.Mixin;

/** What a mob holds keeps its colours, also a shield or a trident, which are models like the mob itself. */
@Mixin(ItemStackRenderState.class)
public abstract class ItemStackRenderStateMixin {
	@WrapMethod(method = "submit")
	private void babyoil$item(PoseStack pose, SubmitNodeCollector collector, int light, int overlay, int outline, Operation<Void> original) {
		int before = Grey.set(0);
		try {
			original.call(pose, collector, light, overlay, outline);
		} finally {
			Grey.set(before);
		}
	}
}
