package com.babyoil.mixin.client;

import com.babyoil.client.Grey;
import net.minecraft.client.renderer.SubmitNodeCollection;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** In both the second number is the overlay. */
@Mixin(SubmitNodeCollection.class)
public abstract class SubmitNodeCollectionMixin {
	@ModifyVariable(method = {"submitModel", "submitModelPart"}, at = @At("HEAD"), argsOnly = true, ordinal = 1)
	private int babyoil$grey(int overlayCoords) {
		return Grey.into(overlayCoords);
	}
}
