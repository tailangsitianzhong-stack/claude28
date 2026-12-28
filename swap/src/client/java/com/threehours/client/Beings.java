package com.threehours.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.threehours.Being;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.Identifier;

/** What wheat, ore and Steve look like. Wheat and ore are what they are in the field and in the rock, but for their arms. */
final class Beings {
	private static final RenderStateDataKey<Being.Kind> KIND = RenderStateDataKey.create(() -> "threehours kind");

	private Beings() {}

	private static final class Model extends HumanoidModel<HumanoidRenderState> {
		private Model(LayerDefinition layer) {
			super(layer.bakeRoot());
		}

		@Override
		public void setupAnim(HumanoidRenderState state) {
			super.setupAnim(state);
			float up = state.getDataOrDefault(Scene.ARMS, 0.0f);
			if (up != 0) {
				rightArm.xRot += (-2.9f - rightArm.xRot) * up;
				leftArm.xRot += (-2.9f - leftArm.xRot) * up;
			}
		}
	}

	/** Four sheets of it, as in the field, and arms of straw. */
	private static LayerDefinition wheat() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();
		PartDefinition head = root.addOrReplaceChild("head", CubeListBuilder.create()
				.texOffs(0, 0).addBox(-8, -16, -4, 16, 16, 0).texOffs(0, 0).addBox(-8, -16, 4, 16, 16, 0), PartPose.offset(0, 24, 0));
		head.addOrReplaceChild("across", CubeListBuilder.create().texOffs(0, 0).addBox(-8, -16, -4, 16, 16, 0).texOffs(0, 0).addBox(-8, -16, 4, 16, 16, 0),
				PartPose.rotation(0, (float) Math.PI / 2, 0));
		others(root, head, 16, 2, 9, 6, 15);
		return LayerDefinition.create(mesh, 64, 64);
	}

	/** A block of it, and arms of stone. */
	private static LayerDefinition ore() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();
		PartDefinition head = root.addOrReplaceChild("head", CubeListBuilder.create().texOffs(0, 0).addBox(-8, -16, -8, 16, 16, 16), PartPose.offset(0, 24, 0));
		others(root, head, 32, 4, 10, 10, 14);
		return LayerDefinition.create(mesh, 64, 64);
	}

	/** The arms, and nothing where the game looks for the rest of somebody. */
	private static void others(PartDefinition root, PartDefinition head, int v, float arm, float armLong, float armOut, float armUp) {
		head.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.ZERO);
		root.addOrReplaceChild("body", CubeListBuilder.create(), PartPose.ZERO);
		for (int side = -1; side <= 1; side += 2) {
			String name = side < 0 ? "right" : "left";
			root.addOrReplaceChild(name + "_arm", CubeListBuilder.create().texOffs(24, v).addBox(-arm / 2, -1, -arm / 2, arm, armLong, arm), PartPose.offset(side * armOut, armUp, 0));
			root.addOrReplaceChild(name + "_leg", CubeListBuilder.create(), PartPose.ZERO);
		}
	}

	private static LayerDefinition steve() {
		return LayerDefinition.create(net.minecraft.client.model.player.PlayerModel.createMesh(CubeDeformation.NONE, false), 64, 64);
	}

	static final class Renderer extends MobRenderer<Being, HumanoidRenderState, HumanoidModel<HumanoidRenderState>> {
		private final Model wheat = new Model(wheat());
		private final Model ore = new Model(ore());
		private final Model steve = new Model(steve());

		Renderer(EntityRendererProvider.Context context) {
			super(context, new Model(steve()), 0.4f);
			addLayer(new ItemInHandLayer<>(this));
		}

		@Override
		public HumanoidRenderState createRenderState() {
			return new HumanoidRenderState();
		}

		@Override
		public void extractRenderState(Being entity, HumanoidRenderState state, float partialTicks) {
			super.extractRenderState(entity, state, partialTicks);
			HumanoidMobRenderer.extractHumanoidRenderState(entity, state, partialTicks, itemModelResolver);
			state.setData(KIND, entity.kind);
		}

		@Override
		public Identifier getTextureLocation(HumanoidRenderState state) {
			return switch (state.getDataOrDefault(KIND, Being.Kind.STEVE)) {
				case WHEAT -> Skins.WHEAT;
				case ORE -> Skins.ORE;
				case STEVE -> Skins.STEVE;
			};
		}

		@Override
		public void submit(HumanoidRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
			model = switch (state.getDataOrDefault(KIND, Being.Kind.STEVE)) {
				case WHEAT -> wheat;
				case ORE -> ore;
				case STEVE -> steve;
			};
			super.submit(state, poseStack, collector, camera);
		}
	}
}
