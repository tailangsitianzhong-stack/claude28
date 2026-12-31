package com.twist.mixin;

import com.twist.Skins;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.entity.player.PlayerSkin;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AbstractClientPlayer.class)
public abstract class PlayerMixin {
	@Inject(method = "getSkin", at = @At("HEAD"), cancellable = true)
	private void twist$skin(CallbackInfoReturnable<PlayerSkin> cir) {
		cir.setReturnValue(Skins.of(((AbstractClientPlayer) (Object) this).getUUID()));
	}
}
