package com.fastest.client.mixin;

import com.fastest.client.Scene;
import com.fastest.client.Tumble;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Who is in the picture, at exactly which moment, and which way up. */
@Mixin(EntityRenderDispatcher.class)
public abstract class EntityRenderDispatcherMixin {
	@Inject(method = "shouldRender", at = @At("HEAD"), cancellable = true)
	private void fastest$inPicture(Entity entity, Frustum culler, double camX, double camY, double camZ, CallbackInfoReturnable<Boolean> cir) {
		Boolean seen = Scene.seen(entity);
		if (seen != null) {
			cir.setReturnValue(seen);
		}
	}

	@Inject(method = "extractEntity", at = @At("RETURN"))
	private void fastest$moment(Entity entity, float partialTicks, CallbackInfoReturnable<EntityRenderState> cir) {
		Scene.dress(entity, cir.getReturnValue(), partialTicks);
	}

	@Inject(method = "submit", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/entity/EntityRenderer;submit(Lnet/minecraft/client/renderer/entity/state/EntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V"))
	private void fastest$turned(EntityRenderState state, CameraRenderState camera, double x, double y, double z, PoseStack poses, SubmitNodeCollector nodes, CallbackInfo ci) {
		Tumble tumble = state.getData(Tumble.KEY);
		if (tumble != null) {
			poses.translate(0, tumble.middle(), 0);
			poses.mulPose(Axis.YP.rotationDegrees(-tumble.yaw()));
			poses.mulPose(Axis.ZP.rotationDegrees(-tumble.over()));
			poses.mulPose(Axis.XP.rotationDegrees(tumble.roll()));
			poses.translate(0, -tumble.middle(), 0);
		}
	}
}
