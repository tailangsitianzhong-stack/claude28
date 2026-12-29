package com.topfive.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.topfive.TopFive;
import java.util.function.Function;
import java.util.function.Predicate;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;

/** A villager in uniform. */
final class Officer implements Role {
	static BoneModel model;
	private static final Identifier UNIFORM = TopFive.id("textures/entity/officer.png");
	private static final Identifier VILLAGER = Identifier.withDefaultNamespace("textures/entity/villager/villager.png");
	private static final ModelPart HEAD = head();
	private final Function<Float, Pose> poses;
	private final Predicate<Float> hurts;

	Officer(Function<Float, Pose> poses, Predicate<Float> hurts) {
		this.poses = poses;
		this.hurts = hurts;
	}

	/** As the game has it. */
	private static ModelPart head() {
		MeshDefinition mesh = new MeshDefinition();
		mesh.getRoot().addOrReplaceChild("head", CubeListBuilder.create().texOffs(0, 0).addBox(-4, -10, -4, 8, 10, 8), PartPose.ZERO)
				.addOrReplaceChild("nose", CubeListBuilder.create().texOffs(24, 0).addBox(-1, -1, -6, 2, 4, 2), PartPose.offset(0, -2, 0));
		return LayerDefinition.create(mesh, 64, 64).bakeRoot();
	}

	@Override
	public Vec3 at(float t) {
		Pose pose = poses.apply(t);
		return pose == null ? null : pose.where();
	}

	@Override
	public float shadow() {
		return 0.5f;
	}

	@Override
	public void draw(float t, PoseStack stack, SubmitNodeCollector nodes, int light, CameraRenderState camera) {
		Pose pose = poses.apply(t);
		int red = hurts.test(t) ? OverlayTexture.pack(0, OverlayTexture.RED_OVERLAY_V) : OverlayTexture.NO_OVERLAY;
		stack.pushPose();
		Skeleton.into(pose, stack);
		nodes.submitModel(model, pose, stack, UNIFORM, light, red, 0, null);
		stack.pushPose();
		model.toHead(pose, stack);
		nodes.submitModelPart(HEAD, stack, RenderTypes.entityCutout(VILLAGER), light, red, null);
		stack.translate(0, -1 / 16.0f, 0);
		Props.CAP.draw(stack, nodes, light);
		stack.popPose();
		stack.pushPose();
		model.toHand(pose, 0, stack);
		Props.GUN.draw(stack, nodes, light);
		stack.popPose();
		stack.popPose();
	}
}
