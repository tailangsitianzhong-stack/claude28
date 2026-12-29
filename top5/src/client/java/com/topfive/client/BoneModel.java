package com.topfive.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.util.Mth;

/** The game's skeleton, box for box, but it can bend: jaw, spine, elbows and knees. Or somebody broader, with a villager's head. */
final class BoneModel extends Model<Pose> {
	private static final CubeDeformation THIN = new CubeDeformation(-0.02f);
	private final boolean broad;
	private final ModelPart chest;
	private final ModelPart head;
	private final ModelPart jaw;
	private final ModelPart[] arm = new ModelPart[2];
	private final ModelPart[] fore = new ModelPart[2];
	private final ModelPart[] leg = new ModelPart[2];
	private final ModelPart[] shin = new ModelPart[2];

	/** Broad is somebody of flesh, without a head of their own. */
	BoneModel(boolean broad) {
		super(LayerDefinition.create(mesh(broad), 64, 64).bakeRoot(), RenderTypes::entityCutout);
		this.broad = broad;
		chest = root.getChild("chest");
		head = chest.getChild("head");
		jaw = head.getChild("jaw");
		for (int side = 0; side < 2; side++) {
			arm[side] = chest.getChild("arm" + side);
			fore[side] = arm[side].getChild("fore");
			leg[side] = root.getChild("leg" + side);
			shin[side] = leg[side].getChild("shin");
		}
	}

	private static MeshDefinition mesh(boolean broad) {
		int w = broad ? 4 : 2;
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();
		root.addOrReplaceChild("hips", CubeListBuilder.create().texOffs(16, 32).addBox(-4, 8, -2, 8, 4, 4, THIN), PartPose.ZERO);
		PartDefinition chest = root.addOrReplaceChild("chest", CubeListBuilder.create().texOffs(16, 16).addBox(-4, -8, -2, 8, 8, 4), PartPose.offset(0, 8, 0));
		CubeListBuilder skull = CubeListBuilder.create();
		CubeListBuilder chin = CubeListBuilder.create();
		chest.addOrReplaceChild("head", broad ? skull : skull.texOffs(0, 0).addBox(-4, -8, -4, 8, 6, 8), PartPose.offset(0, -8, 0))
				.addOrReplaceChild("jaw", broad ? chin : chin.texOffs(0, 48).addBox(-4, 0, -7, 8, 2, 8, THIN), PartPose.offset(0, -2, 3));
		for (int side = 0; side < 2; side++) {
			boolean mirror = side == 1;
			chest.addOrReplaceChild("arm" + side, CubeListBuilder.create().texOffs(40, 16).mirror(mirror).addBox(broad ? mirror ? -1 : -3 : -1, -2, -w / 2f, w, 6, w), PartPose.offset(mirror ? 5 : -5, -6, 0))
					.addOrReplaceChild("fore", CubeListBuilder.create().texOffs(40, 32).mirror(mirror).addBox(broad ? mirror ? -1 : -3 : -1, 0, -w / 2f, w, 6, w, THIN), PartPose.offset(0, 4, 0));
			root.addOrReplaceChild("leg" + side, CubeListBuilder.create().texOffs(0, 16).mirror(mirror).addBox(-w / 2f, 0, -w / 2f, w, 6, w), PartPose.offset(mirror ? 2 : -2, 12, 0))
					.addOrReplaceChild("shin", CubeListBuilder.create().texOffs(0, 32).mirror(mirror).addBox(-w / 2f, 0, -w / 2f, w, 6, w, THIN), PartPose.offset(0, 6, 0));
		}
		return mesh;
	}

	private static void turn(ModelPart part, float x, float y, float z) {
		part.xRot = x * Mth.DEG_TO_RAD;
		part.yRot = y * Mth.DEG_TO_RAD;
		part.zRot = z * Mth.DEG_TO_RAD;
	}

	@Override
	public void setupAnim(Pose pose) {
		super.setupAnim(pose);
		turn(chest, pose.chest(0), -pose.chest(1), -pose.chest(2));
		turn(head, -pose.head(0), -pose.head(1), -pose.head(2));
		jaw.xRot = pose.jaw() * Mth.DEG_TO_RAD;
		jaw.y = -2 + pose.jaw() * 0.02f; // it also comes down a little
		for (int side = 0; side < 2; side++) {
			int in = side == 0 ? 1 : -1;
			turn(arm[side], -pose.arm(side, 0), pose.arm(side, 2) * in, pose.arm(side, 1) * in);
			turn(fore[side], -pose.arm(side, 3), 0, 0);
			turn(leg[side], -pose.leg(side, 0), 0, pose.leg(side, 1) * in);
			turn(shin[side], pose.leg(side, 2), 0, 0);
		}
	}

	/** To where the head is, as the game puts hats there. */
	void toHead(Pose pose, PoseStack poses) {
		setupAnim(pose);
		chest.translateAndRotate(poses);
		head.translateAndRotate(poses);
	}

	/** To the end of an arm. */
	void toHand(Pose pose, int side, PoseStack poses) {
		setupAnim(pose);
		chest.translateAndRotate(poses);
		arm[side].translateAndRotate(poses);
		fore[side].translateAndRotate(poses);
		poses.translate(broad ? side == 0 ? -1 / 16.0f : 1 / 16.0f : 0, 6 / 16.0f, 0);
	}
}
