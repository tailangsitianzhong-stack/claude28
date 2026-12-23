package com.delversrealm.client.mixin;

import com.delversrealm.client.weapon.WeaponMotions;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemInHandRenderer.class)
public abstract class ItemInHandRendererMixin {
	@Inject(method = "renderArmWithItem", at = @At("HEAD"), cancellable = true)
	private void delversrealm$drawWeapon(AbstractClientPlayer player, float partialTick, float xRot, InteractionHand hand, float attack, ItemStack stack, float lowered,
			PoseStack poseStack, SubmitNodeCollector collector, int light, CallbackInfo ci) {
		if (hand == InteractionHand.OFF_HAND && WeaponMotions.hidesOffHand(player)) {
			ci.cancel();
		} else if (hand == InteractionHand.MAIN_HAND && !player.isScoping()
				&& WeaponMotions.drawOwn((ItemInHandRenderer) (Object) this, player, partialTick, stack, lowered, poseStack, collector, light)) {
			ci.cancel();
		}
	}
}
