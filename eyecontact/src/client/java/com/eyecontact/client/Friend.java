package com.eyecontact.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.eyecontact.EyeContact;
import java.util.function.Function;
import java.util.function.Predicate;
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
	static final PlayerSkin STEVE = skin(Identifier.withDefaultNamespace("entity/player/wide/steve"));
	static final PlayerSkin ALEX = slim("alex");
	static final PlayerSkin NOOR = slim("noor");
	static final PlayerSkin EFE = slim("efe");
	static final PlayerSkin KAI = skin(Identifier.withDefaultNamespace("entity/player/wide/kai"));
	static final PlayerSkin ZURI = skin(Identifier.withDefaultNamespace("entity/player/wide/zuri"));
	/** White all over, and a face that says nothing. */
	static final PlayerSkin MINER = skin(EyeContact.id("entity/miner"));
	private final PlayerSkin skin;
	private Function<Float, ItemStack> helmet = t -> ItemStack.EMPTY;
	private Function<Float, HumanoidModel.ArmPose> pose = t -> HumanoidModel.ArmPose.ITEM;
	private Predicate<Float> there = t -> true;
	private final Gamer gamer;
	private final Function<Float, ItemStack> holds;

	private static PlayerSkin skin(Identifier picture) {
		return new PlayerSkin(new ClientAsset.ResourceTexture(picture), null, null, PlayerModelType.WIDE, true);
	}

	private static PlayerSkin slim(String name) {
		return new PlayerSkin(new ClientAsset.ResourceTexture(Identifier.withDefaultNamespace("entity/player/slim/" + name)), null, null, PlayerModelType.SLIM, true);
	}

	Friend(PlayerSkin skin, Gamer gamer, Function<Float, ItemStack> holds) {
		this.skin = skin;
		this.gamer = gamer;
		this.holds = holds;
	}

	Friend helmet(Function<Float, ItemStack> helmet) {
		this.helmet = helmet;
		return this;
	}

	/** How they hold what they hold. */
	Friend pose(Function<Float, HumanoidModel.ArmPose> pose) {
		this.pose = pose;
		return this;
	}

	/** Only then one sees them. */
	Friend there(Predicate<Float> there) {
		this.there = there;
		return this;
	}

	@Override
	public Vec3 at(float t) {
		return there.test(t) ? gamer.at(t).at() : null;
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
		state.skin = skin;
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
		Minecraft client = Minecraft.getInstance();
		ItemStack worn = helmet.apply(t);
		if (!worn.isEmpty()) {
			client.getItemModelResolver().updateForTopItem(state.headItem, worn, ItemDisplayContext.HEAD, client.level, null, 0);
		}
		ItemStack item = holds.apply(t);
		if (!item.isEmpty()) {
			state.rightArmPose = pose.apply(t);
			state.rightHandItemStack = item;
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
