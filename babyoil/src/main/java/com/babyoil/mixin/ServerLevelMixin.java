package com.babyoil.mixin;

import com.babyoil.Plague;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerLevel.class)
public abstract class ServerLevelMixin {
	@Inject(method = "tick", at = @At("TAIL"))
	private void babyoil$tick(CallbackInfo ci) {
		Plague.tick((ServerLevel) (Object) this);
	}
}
