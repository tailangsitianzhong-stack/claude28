package com.twist.mixin;

import com.twist.Oil;
import net.minecraft.client.renderer.entity.IronGolemRenderer;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** It gives no poppy any more. */
@Mixin(IronGolemRenderer.class)
public abstract class GolemGiftMixin {
	@ModifyArg(method = "extractRenderState(Lnet/minecraft/world/entity/animal/golem/IronGolem;Lnet/minecraft/client/renderer/entity/state/IronGolemRenderState;F)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/block/BlockModelResolver;update(Lnet/minecraft/client/renderer/block/BlockModelRenderState;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/client/renderer/block/model/BlockDisplayContext;)V"), index = 1)
	private BlockState twist$gives(BlockState poppy) {
		return Oil.THIN.get().defaultBlockState().setValue(Oil.FACING, Direction.EAST);
	}
}
