package com.babyoil.mixin.client;

import com.babyoil.client.Grey;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import org.spongepowered.asm.mixin.Mixin;

/** All that belongs to a mob is grey, whatever layers it has. */
@Mixin(EntityRenderDispatcher.class)
public abstract class EntityRenderDispatcherMixin {
	@WrapMethod(method = "submit")
	private void babyoil$mob(EntityRenderState state, CameraRenderState camera, double x, double y, double z, PoseStack pose, SubmitNodeCollector collector, Operation<Void> original) {
		int before = Grey.set(Grey.of(state));
		try {
			original.call(state, camera, x, y, z, pose, collector);
		} finally {
			Grey.set(before);
		}
	}
}
