package com.budgetelytra.client;

import com.budgetelytra.Person;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.model.object.equipment.ElytraModel;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

/** Draws them as the script says, not as the game would: as thick as a body or as a sheet of paper, with wings or as wings. */
final class PersonRenderer extends EntityRenderer<Person, PersonRenderer.State> {
	static final class State extends EntityRenderState {
		private Look look;
		private boolean steve;
		private net.minecraft.world.phys.Vec3 off = net.minecraft.world.phys.Vec3.ZERO;
	}

	private static final class Body extends Model<State> {
		private final ModelPart head;
		private final ModelPart body;
		private final ModelPart rightArm;
		private final ModelPart leftArm;
		private final ModelPart rightLeg;
		private final ModelPart leftLeg;

		private Body(boolean slim) {
			super(LayerDefinition.create(PlayerModel.createMesh(CubeDeformation.NONE, slim), 64, 64).bakeRoot(), RenderTypes::entityCutout);
			head = root.getChild("head");
			body = root.getChild("body");
			rightArm = root.getChild("right_arm");
			leftArm = root.getChild("left_arm");
			rightLeg = root.getChild("right_leg");
			leftLeg = root.getChild("left_leg");
		}

		@Override
		public void setupAnim(State state) {
			super.setupAnim(state);
			Look look = state.look;
			turn(head, look.headX, look.headY, look.headZ);
			turn(rightArm, look.armsX, 0, look.armsOut);
			turn(leftArm, look.armsX2, 0, -look.armsOut);
			turn(rightLeg, look.legsX, 0, look.legsOut);
			turn(leftLeg, look.legsX2, 0, -look.legsOut);
			for (ModelPart part : new ModelPart[] {head, body, rightArm, leftArm, rightLeg, leftLeg}) {
				part.zScale = look.thick;
				part.getAllParts().forEach(over -> over.visible = over == part || look.thick > 0.5f); // there is no room for it otherwise
			}
			head.visible = body.visible = !look.headless;
		}
	}

	private static void turn(ModelPart part, float x, float y, float z) {
		part.xRot = x * Mth.DEG_TO_RAD;
		part.yRot = y * Mth.DEG_TO_RAD;
		part.zRot = z * Mth.DEG_TO_RAD;
	}

	private static final class Wings extends Model<State> {
		private final ModelPart left;
		private final ModelPart right;
		private final ModelPart neck;

		private Wings(LayerDefinition layer) {
			super(layer.bakeRoot(), RenderTypes::entityCutout);
			left = root.getChild("left_wing");
			right = root.getChild("right_wing");
			neck = root.hasChild("neck") ? root.getChild("neck") : null;
		}

		@Override
		public void setupAnim(State state) {
			super.setupAnim(state);
			Look look = state.look;
			turn(left, 15 + 5 * look.open, look.beat, -15 - 72 * look.open);
			turn(right, 15 + 5 * look.open, -look.beat, 15 + 72 * look.open);
			if (neck != null) {
				turn(neck, look.neck, 0, 0);
				neck.y = 1 + 8 * look.sits + 2 * look.peeks;
				neck.x = -7 * look.peeks;
				neck.zRot = -0.3f * look.peeks;
				turn(neck.getChild("head"), 0, look.neckY + 180 * look.peeks, 0);
			}
		}
	}

	/** Two halves of Steve in the shape of an elytra, and his head between them, which looks back. */
	private static LayerDefinition steveWings() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();
		root.addOrReplaceChild("left_wing", CubeListBuilder.create().texOffs(22, 0).addBox(-10, 0, 0, 10, 20, 1), PartPose.offset(5, 0, 0));
		root.addOrReplaceChild("right_wing", CubeListBuilder.create().texOffs(22, 0).mirror().addBox(0, 0, 0, 10, 20, 1), PartPose.offset(-5, 0, 0));
		root.addOrReplaceChild("neck", CubeListBuilder.create(), PartPose.offset(0, 1, 1.5f))
				.addOrReplaceChild("head", CubeListBuilder.create().texOffs(0, 40).addBox(-4, -8, -0.5f, 8, 8, 1), PartPose.ZERO);
		return LayerDefinition.create(mesh, 64, 64);
	}

	private final Body steve = new Body(false);
	private final Body alex = new Body(true);
	private final Wings elytra = new Wings(ElytraModel.createLayer());
	private final Wings wings = new Wings(steveWings());

	PersonRenderer(EntityRendererProvider.Context context) {
		super(context);
		shadowRadius = 0.45f;
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public boolean shouldRender(Person entity, Frustum culler, double camX, double camY, double camZ) {
		return Scene.look(entity) != null;
	}

	@Override
	public void extractRenderState(Person entity, State state, float partialTicks) {
		super.extractRenderState(entity, state, partialTicks);
		state.look = Scene.look(entity);
		if (state.look != null && state.look.thick < 0.5f && state.look.lean == 0) { // the light in front of the wall, not that in it
			state.lightCoords = LevelRenderer.getLightCoords(entity.level(), BlockPos.containing(state.look.at.add(-0.6, state.look.high == 0 ? 1 : 0, 0)));
		}
		state.steve = Scene.steve(entity);
		if (state.look != null) {
			state.off = state.look.at.subtract(state.x, state.y, state.z);
		}
	}

	@Override
	public void submit(State state, PoseStack poses, SubmitNodeCollector nodes, CameraRenderState camera) {
		Look look = state.look;
		if (look == null) {
			return;
		}
		poses.pushPose();
		poses.translate(state.off.x, state.off.y, state.off.z);
		poses.mulPose(Axis.YP.rotationDegrees(180 - look.yaw));
		poses.mulPose(Axis.ZP.rotationDegrees(look.roll));
		poses.mulPose(Axis.XP.rotationDegrees(-look.lean));
		poses.mulPose(Axis.YP.rotationDegrees(look.twist));
		poses.scale(-look.wide, -look.tall, 1);
		poses.translate(0, look.high, 0);
		poses.scale(0.9375f, 0.9375f, 0.9375f);
		poses.translate(0, -1.501f, 0);
		if (look.body) {
			Identifier skin = state.steve ? look.shocked ? Skins.STEVE_SHOCKED : Skins.STEVE : look.shocked ? Skins.ALEX_SHOCKED : Skins.ALEX;
			nodes.submitModel(state.steve ? steve : alex, state, poses, skin, state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor, null);
		}
		if (look.wings != Look.Wings.NONE) {
			poses.translate(0, 0, 0.125f);
			boolean real = look.wings == Look.Wings.ELYTRA;
			nodes.submitModel(real ? elytra : wings, state, poses, real ? Skins.ELYTRA : look.shocked ? Skins.WINGS_SHOCKED : Skins.WINGS, state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor, null);
		}
		poses.popPose();
		super.submit(state, poses, nodes, camera);
	}
}
