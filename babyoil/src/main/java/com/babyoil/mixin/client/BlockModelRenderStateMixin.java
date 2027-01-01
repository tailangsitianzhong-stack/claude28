package com.babyoil.mixin.client;

import com.babyoil.client.Grey;
import net.minecraft.client.renderer.block.BlockModelRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** The mushrooms of a mooshroom and the pumpkin of a snow golem. Here and not where it is collected: the Fabric API has its own way from here on. */
@Mixin(BlockModelRenderState.class)
public abstract class BlockModelRenderStateMixin {
	@ModifyVariable(method = "submit", at = @At("HEAD"), argsOnly = true, ordinal = 1)
	private int babyoil$grey(int overlayCoords) {
		return Grey.into(overlayCoords);
	}
}
