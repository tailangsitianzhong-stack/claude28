package com.threehours.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.threehours.client.Scene;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.LivingEntity;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Whose skin somebody wears, and how they are turned over. */
@Mixin(LivingEntityRenderer.class)
public abstract class LivingEntityRendererMixin {
	@Inject(method = "extractRenderState(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;F)V", at = @At("TAIL"))
	private void threehours$looks(LivingEntity entity, LivingEntityRenderState state, float partialTicks, CallbackInfo ci) {
		Scene.dresses(entity, state);
	}

	@ModifyVariable(method = "getRenderType", at = @At("STORE"), ordinal = 0)
	private Identifier threehours$skin(Identifier texture, LivingEntityRenderState state) {
		Identifier skin = state.getData(Scene.SKIN);
		return skin == null ? texture : skin;
	}

	@Inject(method = "setupRotations", at = @At("TAIL"))
	private void threehours$tilts(LivingEntityRenderState state, PoseStack poses, float bodyRot, float scale, CallbackInfo ci) {
		Vector3f tilt = state.getData(Scene.TILT);
		if (tilt != null) {
			poses.translate(0, tilt.z / scale, 0);
			poses.mulPose(Axis.XP.rotationDegrees(-tilt.x));
			poses.mulPose(Axis.ZP.rotationDegrees(tilt.y));
			poses.translate(0, -tilt.z / scale, 0);
		}
	}
}
