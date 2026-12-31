package com.trial.mixin;

import java.util.UUID;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.world.entity.player.PlayerSkin;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Whoever has no skin of their own is Steve. */
@Mixin(DefaultPlayerSkin.class)
public abstract class SkinMixin {
	@Shadow
	@Final
	private static PlayerSkin[] DEFAULT_SKINS;

	@Inject(method = "get(Ljava/util/UUID;)Lnet/minecraft/world/entity/player/PlayerSkin;", at = @At("HEAD"), cancellable = true)
	private static void trial$steve(UUID id, CallbackInfoReturnable<PlayerSkin> cir) {
		cir.setReturnValue(DEFAULT_SKINS[15]);
	}
}
