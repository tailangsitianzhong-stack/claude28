package com.dreamhouse.client;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.function.Function;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.ClientAsset;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.entity.player.PlayerSkin;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** The other player, as one sees other players in the game: drawn by the game itself. */
final class Friend implements Role {
	private static final PlayerSkin STEVE = new PlayerSkin(new ClientAsset.ResourceTexture(Identifier.withDefaultNamespace("entity/player/wide/steve")), null, null, PlayerModelType.WIDE, true);
	private final Gamer gamer;
	private final Function<Float, ItemStack> holds;

	Friend(Gamer gamer, Function<Float, ItemStack> holds) {
		this.gamer = gamer;
		this.holds = holds;
	}

	@Override
	public Vec3 at(float t) {
		return gamer.at(t).at();
	}

	@Override
	public float shadow() {
		return 0.5f;
	}

	@Override
	public void draw(float t, PoseStack poses, SubmitNodeCollector nodes, int light, CameraRenderState camera) {
		Gamer.Now now = gamer.at(t);
		AvatarRenderState state = new AvatarRenderState();
		state.entityType = EntityType.PLAYER;
		state.skin = STEVE;
		state.showCape = false;
		state.lightCoords = light;
		state.ageInTicks = t * 20 + 300;
		state.bodyRot = now.body();
		state.yRot = Mth.wrapDegrees(now.yaw() - now.body());
		state.xRot = now.pitch();
		state.walkAnimationPos = now.legs();
		state.walkAnimationSpeed = now.brisk();
		state.attackTime = now.swing();
		state.isCrouching = now.low();
		ItemStack item = holds.apply(t);
		if (!item.isEmpty()) {
			state.rightArmPose = HumanoidModel.ArmPose.ITEM;
			state.rightHandItemStack = item;
			Minecraft client = Minecraft.getInstance();
			client.getItemModelResolver().updateForTopItem(state.rightHandItemState, item, ItemDisplayContext.THIRD_PERSON_RIGHT_HAND, client.level, null, 0);
		}
		poses.pushPose();
		if (state.isCrouching) {
			poses.translate(0, -0.125f, 0);
		}
		Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(state).submit(state, poses, nodes, camera);
		poses.popPose();
	}
}
