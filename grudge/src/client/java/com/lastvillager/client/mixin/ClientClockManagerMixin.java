package com.lastvillager.client.mixin;

import com.lastvillager.client.Show;
import net.minecraft.client.ClientClockManager;
import net.minecraft.core.Holder;
import net.minecraft.world.clock.WorldClock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The time of the day is that of the film. */
@Mixin(ClientClockManager.class)
public abstract class ClientClockManagerMixin {
	@Inject(method = "getTotalTicks", at = @At("HEAD"), cancellable = true)
	private void lastvillager$day(Holder<WorldClock> clock, CallbackInfoReturnable<Long> cir) {
		long day = Show.day();
		if (day >= 0) {
			cir.setReturnValue(day);
		}
	}
}
