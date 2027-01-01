package com.babyoil.mixin.client;

import com.babyoil.Turned;
import com.babyoil.client.Grey;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;

/** His own hand, before he knows. */
@Mixin(AvatarRenderer.class)
public abstract class AvatarRendererMixin {
	@WrapMethod(method = "renderHand")
	private void babyoil$hand(PoseStack pose, SubmitNodeCollector collector, int light, Identifier skin, ModelPart arm, boolean sleeve, Operation<Void> original) {
		LocalPlayer player = Minecraft.getInstance().player;
		int before = Grey.set(player == null ? 0 : Turned.of(player).babyoil$shade());
		try {
			original.call(pose, collector, light, skin, arm, sleeve);
		} finally {
			Grey.set(before);
		}
	}
}
