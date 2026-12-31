package com.doubletake.client.mixin;

import com.doubletake.client.Show;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.RenderBuffers;
import net.minecraft.client.renderer.SubmitNodeStorage;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import org.joml.Matrix4f;
import org.joml.Matrix4fStack;
import org.joml.Matrix4fc;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** One has the hands of whom the film is about, not one's own. */
@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {
	@Shadow
	@Final
	private RenderBuffers renderBuffers;

	@Shadow
	@Final
	private FeatureRenderDispatcher featureRenderDispatcher;

	@Shadow
	@Final
	private SubmitNodeStorage submitNodeStorage;

	@Inject(method = "renderItemInHand", at = @At("HEAD"), cancellable = true)
	private void doubletake$otherHand(CameraRenderState cameraState, float deltaPartialTick, Matrix4fc modelViewMatrix, CallbackInfo ci) {
		if (Show.plays()) {
			ci.cancel();
			featureRenderDispatcher.renderAllFeatures();
			renderBuffers.bufferSource().endBatch();
			PoseStack poses = new PoseStack();
			poses.mulPose(modelViewMatrix.invert(new Matrix4f()));
			Matrix4fStack view = RenderSystem.getModelViewStack();
			view.pushMatrix().mul(modelViewMatrix);
			Show.hand(poses, submitNodeStorage);
			featureRenderDispatcher.renderAllFeatures();
			renderBuffers.bufferSource().endBatch();
			view.popMatrix();
		}
	}
}
