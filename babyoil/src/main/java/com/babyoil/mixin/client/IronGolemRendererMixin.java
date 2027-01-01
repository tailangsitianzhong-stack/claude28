package com.babyoil.mixin.client;

import com.babyoil.BabyOil;
import com.babyoil.Turned;
import net.minecraft.client.renderer.block.BlockModelResolver;
import net.minecraft.client.renderer.entity.IronGolemRenderer;
import net.minecraft.client.renderer.entity.state.IronGolemRenderState;
import net.minecraft.world.entity.animal.golem.IronGolem;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Not a flower. */
@Mixin(IronGolemRenderer.class)
public abstract class IronGolemRendererMixin {
	@Shadow
	@Final
	private BlockModelResolver blockModelResolver;

	@Inject(method = "extractRenderState(Lnet/minecraft/world/entity/animal/golem/IronGolem;Lnet/minecraft/client/renderer/entity/state/IronGolemRenderState;F)V", at = @At("TAIL"))
	private void babyoil$holds(IronGolem golem, IronGolemRenderState state, float partial, CallbackInfo ci) {
		if (state.offerFlowerTick > 0 && Turned.of(golem).babyoil$shade() > 0) {
			blockModelResolver.update(state.flowerBlock, BabyOil.BOTTLE.defaultBlockState(), IronGolemRenderer.BLOCK_DISPLAY_CONTEXT);
		}
	}
}
