package com.arrowchain.client.mixin;

import com.arrowchain.client.Mood;
import net.minecraft.world.attribute.EnvironmentAttribute;
import net.minecraft.world.attribute.EnvironmentAttributeProbe;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The camera sees the stage in the light of a cave and of the Nether, wherever the world is in which it stands. */
@Mixin(EnvironmentAttributeProbe.class)
public abstract class EnvironmentAttributeProbeMixin {
	@Inject(method = "getValue", at = @At("HEAD"), cancellable = true)
	private <T> void arrowchain$mood(EnvironmentAttribute<T> attribute, float partialTicks, CallbackInfoReturnable<T> info) {
		T value = Mood.of(attribute);
		if (value != null) {
			info.setReturnValue(value);
		}
	}
}
