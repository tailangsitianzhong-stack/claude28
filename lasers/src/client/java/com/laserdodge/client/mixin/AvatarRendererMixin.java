package com.laserdodge.client.mixin;

import com.laserdodge.client.LaserDodgeClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.Avatar;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Who was hit falls over as if dead, and is not. */
@Mixin(AvatarRenderer.class)
public abstract class AvatarRendererMixin {
	@Inject(method = "extractRenderState(Lnet/minecraft/world/entity/Avatar;Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;F)V", at = @At("TAIL"))
	private void laserdodge$fallsOver(Avatar entity, AvatarRenderState state, float partialTick, CallbackInfo ci) {
		if (entity == Minecraft.getInstance().player) {
			float down = LaserDodgeClient.down(partialTick);
			if (down > 0.0f) {
				state.deathTime = down;
				state.hasRedOverlay = down < 9.0f;
				state.isCrouching = false;
			}
		}
	}
}
