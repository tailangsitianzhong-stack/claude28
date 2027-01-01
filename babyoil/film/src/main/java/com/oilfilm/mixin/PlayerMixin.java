package com.oilfilm.mixin;

import com.oilfilm.Main;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.entity.player.PlayerSkin;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AbstractClientPlayer.class)
public abstract class PlayerMixin {
	@Inject(method = "getSkin", at = @At("HEAD"), cancellable = true)
	private void film$skin(CallbackInfoReturnable<PlayerSkin> cir) {
		cir.setReturnValue(Main.skin());
	}
}
