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

/** What wheat, ore and Steve look like. They move like anybody on two legs. */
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

	/** Four sheets of it, as in the field, with eyes, on legs of straw. */
	private static LayerDefinition wheat() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();
		PartDefinition head = root.addOrReplaceChild("head", CubeListBuilder.create()
				.texOffs(0, 0).addBox(-8, -14, -4, 16, 16, 0).texOffs(0, 0).addBox(-8, -14, 4, 16, 16, 0)
				.texOffs(0, 56).addBox(-3.5f, -7.5f, -5.2f, 3, 3, 1).texOffs(0, 56).addBox(0.5f, -7.5f, -5.2f, 3, 3, 1)
				.texOffs(8, 56).addBox(-2.0f, -6.5f, -5.5f, 1, 1.5f, 1).texOffs(8, 56).addBox(1.0f, -6.5f, -5.5f, 1, 1.5f, 1), PartPose.offset(0, 14, 0));
		head.addOrReplaceChild("across", CubeListBuilder.create().texOffs(0, 0).addBox(-8, -14, -4, 16, 16, 0).texOffs(0, 0).addBox(-8, -14, 4, 16, 16, 0),
				PartPose.rotation(0, (float) Math.PI / 2, 0));
		head.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.ZERO);
		root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 16).addBox(-3, -4, -3, 6, 6, 6), PartPose.offset(0, 14, 0));
		limbs(root, 16, 2, 10, 4.5f, 10, 2, 8, 2);
		return LayerDefinition.create(mesh, 64, 64);
	}

	/** A block of it, with eyes, on short legs of stone. */
	private static LayerDefinition ore() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();
		PartDefinition head = root.addOrReplaceChild("head", CubeListBuilder.create().texOffs(0, 0).addBox(-8, -8, -8, 16, 16, 16)
				.texOffs(0, 56).addBox(-5, -3, -8.6f, 3, 3, 1).texOffs(0, 56).addBox(2, -3, -8.6f, 3, 3, 1)
				.texOffs(8, 56).addBox(-3.5f, -2, -8.9f, 1.5f, 1.5f, 1).texOffs(8, 56).addBox(2, -2, -8.9f, 1.5f, 1.5f, 1), PartPose.offset(0, 11, 0));
		head.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.ZERO);
		root.addOrReplaceChild("body", CubeListBuilder.create(), PartPose.ZERO);
		limbs(root, 32, 4, 10, 10, 10, 4, 5, 3.5f);
		return LayerDefinition.create(mesh, 64, 64);
	}

	private static void limbs(PartDefinition root, int v, float arm, float armLong, float armOut, float armUp, float leg, float legLong, float legOut) {
		for (int side = -1; side <= 1; side += 2) {
			String name = side < 0 ? "right" : "left";
			root.addOrReplaceChild(name + "_arm", CubeListBuilder.create().texOffs(24, v).addBox(-arm / 2, -1, -arm / 2, arm, armLong, arm), PartPose.offset(side * armOut, armUp, 0));
			root.addOrReplaceChild(name + "_leg", CubeListBuilder.create().texOffs(24, v).addBox(-leg / 2, 0, -leg / 2, leg, legLong, leg), PartPose.offset(side * legOut, 24 - legLong, 0));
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
