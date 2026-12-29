package com.lastvillager.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/** Draws the game's own items. */
final class Items {
	private Items() {}

	static ItemStackRenderState of(ItemStack stack, ItemDisplayContext how) {
		ItemStackRenderState state = new ItemStackRenderState();
		Minecraft client = Minecraft.getInstance();
		client.getItemModelResolver().updateForTopItem(state, stack, how, client.level, null, 0);
		return state;
	}

	static void draw(ItemStack stack, ItemDisplayContext how, PoseStack poses, SubmitNodeCollector nodes, int light) {
		of(stack, how).submit(poses, nodes, light, OverlayTexture.NO_OVERLAY, 0);
	}
}
