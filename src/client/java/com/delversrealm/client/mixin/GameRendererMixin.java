package com.delversrealm.client.mixin;

import com.delversrealm.client.SkyView;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import org.joml.Matrix4fc;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** An eye high above the player neither sways with their steps nor has hands. */
@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {
	@Inject(method = {"bobView", "bobHurt"}, at = @At("HEAD"), cancellable = true)
	private void delversrealm$still(CameraRenderState camera, PoseStack poses, CallbackInfo ci) {
		if (SkyView.isAway()) {
			ci.cancel();
		}
	}

	@Inject(method = "renderItemInHand", at = @At("HEAD"), cancellable = true)
	private void delversrealm$noHands(CameraRenderState camera, float partialTick, Matrix4fc view, CallbackInfo ci) {
		if (SkyView.isAway()) {
			ci.cancel();
		}
	}
}
