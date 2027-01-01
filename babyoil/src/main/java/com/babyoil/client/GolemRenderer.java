package com.babyoil.client;

import com.babyoil.BabyOil;
import com.babyoil.OilGolem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.function.Function;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.BlockModelRenderState;
import net.minecraft.client.renderer.block.BlockModelResolver;
import net.minecraft.client.renderer.block.model.BlockDisplayContext;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

/** Its model has only joints; all that one sees are bottles that stand on them, and the skull. */
public final class GolemRenderer extends MobRenderer<OilGolem, GolemRenderer.State, GolemRenderer.GolemModel> {
	private static final BlockDisplayContext CONTEXT = BlockDisplayContext.create();
	private final BlockModelResolver resolver;

	public GolemRenderer(EntityRendererProvider.Context context) {
		super(context, new GolemModel(GolemModel.joints().bakeRoot()), 1.7F);
		resolver = context.getBlockModelResolver();
		addLayer(new Bottles(this));
	}

	public static final class State extends LivingEntityRenderState {
		final BlockModelRenderState bottle = new BlockModelRenderState();
		float risen, strike, arm;
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(OilGolem golem, State state, float partial) {
		super.extractRenderState(golem, state, partial);
		resolver.update(state.bottle, BabyOil.BOTTLE.defaultBlockState(), CONTEXT);
		state.risen = golem.risen(partial);
		state.strike = golem.strike(partial);
		state.arm = golem.arm(partial);
	}

	@Override
	protected void setupRotations(State state, PoseStack pose, float bodyRot, float scale) {
		float below = 1 - state.risen;
		pose.translate(0, -5.2F * below * below, 0);
		super.setupRotations(state, pose, bodyRot, scale);
	}

	@Override
	public Identifier getTextureLocation(State state) {
		return BabyOil.id("textures/skull.png");
	}

	/** In sixteenths, downwards, from 24 at the floor. */
	public static final class GolemModel extends EntityModel<State> {
		private final ModelPart body, head, rightArm, leftArm, rightLeg, leftLeg;

		GolemModel(ModelPart root) {
			super(root);
			body = root.getChild("body");
			head = body.getChild("head");
			rightArm = body.getChild("right_arm");
			leftArm = body.getChild("left_arm");
			rightLeg = root.getChild("right_leg");
			leftLeg = root.getChild("left_leg");
		}

		static LayerDefinition joints() {
			MeshDefinition mesh = new MeshDefinition();
			PartDefinition root = mesh.getRoot();
			PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create(), PartPose.offset(0, -6, 0));
			body.addOrReplaceChild("head", CubeListBuilder.create(), PartPose.offset(0, -31, -2));
			body.addOrReplaceChild("right_arm", CubeListBuilder.create(), PartPose.offset(-20, -28, 0));
			body.addOrReplaceChild("left_arm", CubeListBuilder.create(), PartPose.offset(20, -28, 0));
			root.addOrReplaceChild("right_leg", CubeListBuilder.create(), PartPose.offset(-8, -6, 0));
			root.addOrReplaceChild("left_leg", CubeListBuilder.create(), PartPose.offset(8, -6, 0));
			return LayerDefinition.create(mesh, 16, 16);
		}

		@Override
		public void setupAnim(State state) {
			super.setupAnim(state);
			float pos = state.walkAnimationPos * 0.7F, fast = Math.min(1, state.walkAnimationSpeed * 1.4F);
			rightLeg.xRot = -0.9F * Mth.triangleWave(pos, 13) * fast;
			leftLeg.xRot = 0.9F * Mth.triangleWave(pos, 13) * fast;
			rightArm.xRot = 0.6F * Mth.triangleWave(pos, 13) * fast;
			leftArm.xRot = -0.6F * Mth.triangleWave(pos, 13) * fast;
			body.zRot = 0.07F * Mth.triangleWave(pos + 3, 13) * fast;
			rightArm.zRot = 0.06F + 0.03F * Mth.sin(state.ageInTicks * 0.06F);
			leftArm.zRot = -rightArm.zRot;
			head.yRot = state.yRot * Mth.DEG_TO_RAD;
			head.xRot = state.xRot * Mth.DEG_TO_RAD * 0.6F;
			if (state.strike > 0) {
				float t = OilGolem.LIFTS + OilGolem.AFTER - state.strike;
				// up slowly, down at once, and it stays there for a moment
				float up = t < OilGolem.LIFTS - 2 ? Mth.sin(Math.min(1, t / 9) * Mth.HALF_PI) : Math.max(0, 1 - (t - OilGolem.LIFTS + 2) / 2);
				float down = t < OilGolem.LIFTS - 2 ? 0 : Math.min(1, (t - OilGolem.LIFTS + 2) / 2) * Math.min(1, state.strike / 4);
				rightArm.xRot = leftArm.xRot = -2.9F * up - 0.75F * down;
				body.xRot = -0.18F * up + 0.55F * down;
				head.xRot = 0.2F * up - 0.3F * down;
			} else if (state.arm > 0) {
				rightArm.xRot = -2.6F * Mth.sin(state.arm / 8 * Mth.PI);
			}
			if (state.risen < 1) { // it holds itself up
				float in = 1 - state.risen;
				rightArm.xRot = leftArm.xRot = -2.6F * Math.min(1, in * 2);
			}
		}
	}

	/** One bottle: where its foot is, how it is turned, how big it is. */
	private record One(Function<GolemModel, List<ModelPart>> joint, float x, float y, float z, float yRot, float zRot, float size) {
	}

	private static final class Bottles extends RenderLayer<State, GolemModel> {
		private static final List<One> ALL = all();

		Bottles(RenderLayerParent<State, GolemModel> parent) {
			super(parent);
		}

		/** Packed like in a box, but by somebody who did not care. Always the same ones. */
		private static List<One> all() {
			List<One> all = new ArrayList<>();
			Random random = new Random(7);
			for (int row = 0; row < 2; row++) {
				for (int x = -1; x <= 1; x++) {
					for (int z = -1; z <= 1; z++) {
						add(all, random, m -> List.of(m.body), x * 10.5F, -15.5F * row, z * 6, 1);
					}
				}
			}
			for (int side = -1; side <= 1; side += 2) {
				boolean right = side < 0;
				Function<GolemModel, List<ModelPart>> arm = m -> List.of(m.body, right ? m.rightArm : m.leftArm), leg = m -> List.of(right ? m.rightLeg : m.leftLeg);
				for (int part = 0; part < 3; part++) {
					for (int z = -1; z <= 1; z += 2) {
						add(all, random, arm, 0, 11 + 13.5F * part, z * 2.6F, 0.95F);
					}
				}
				add(all, random, arm, side * -3, 6, 0, 1.1F);
				for (int part = 0; part < 2; part++) {
					for (int z = -1; z <= 1; z += 2) {
						add(all, random, leg, 0, 15 + 15 * part, z * 3, 1);
					}
				}
			}
			all.add(new One(m -> List.of(m.body, m.head), 0, 2, 0, 0, 0, 1.45F));
			return all;
		}

		private static void add(List<One> all, Random random, Function<GolemModel, List<ModelPart>> joint, float x, float y, float z, float size) {
			all.add(new One(joint, x + (random.nextFloat() - 0.5F) * 1.5F, y, z + (random.nextFloat() - 0.5F) * 1.2F, (random.nextFloat() - 0.5F) * 40 + (z > 0 ? 180 : 0), (random.nextFloat() - 0.5F) * 12, size));
		}

		@Override
		public void submit(PoseStack pose, SubmitNodeCollector collector, int light, State state, float yRot, float xRot) {
			int overlay = LivingEntityRenderer.getOverlayCoords(state, 0);
			for (One one : ALL) {
				pose.pushPose();
				one.joint.apply(getParentModel()).forEach(part -> part.translateAndRotate(pose));
				pose.translate(one.x / 16, one.y / 16, one.z / 16);
				// up is up again, and its front is in front
				pose.mulPose(Axis.XP.rotationDegrees(180));
				pose.mulPose(Axis.YP.rotationDegrees(one.yRot));
				pose.mulPose(Axis.ZP.rotationDegrees(one.zRot));
				pose.scale(one.size, one.size, one.size);
				pose.translate(-0.5F, 0, -0.5F);
				state.bottle.submit(pose, collector, light, overlay, state.outlineColor);
				pose.popPose();
			}
		}
	}
}
