package com.delversrealm.client.mixin;

import com.delversrealm.client.weapon.HeldWeapon;
import com.delversrealm.client.RealmArmorRenderer;
import com.delversrealm.client.weapon.WeaponMotions;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.Avatar;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AvatarRenderer.class)
public abstract class AvatarRendererMixin {
	@Inject(method = "extractRenderState(Lnet/minecraft/world/entity/Avatar;Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;F)V", at = @At("TAIL"))
	private void delversrealm$holdWeapon(Avatar entity, AvatarRenderState state, float partialTick, CallbackInfo ci) {
		state.setData(HeldWeapon.KEY, entity instanceof AbstractClientPlayer player ? WeaponMotions.held(player, state, partialTick) : null);
		if (RealmArmorRenderer.hidesCape(state.chestEquipment)) {
			state.showCape = false; // it would hang through what stands out from the back
		}
	}
}
