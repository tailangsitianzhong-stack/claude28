package com.fastest.client;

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

/** As a player, but with knees and elbows. */
final class SteveModel extends Model<Pose> {
	private final ModelPart head;
	private final ModelPart[] arm = new ModelPart[2];
	private final ModelPart[] fore = new ModelPart[2];
	private final ModelPart[] leg = new ModelPart[2];
	private final ModelPart[] shin = new ModelPart[2];

	SteveModel() {
		super(LayerDefinition.create(mesh(), 64, 64).bakeRoot(), RenderTypes::entityCutout);
		head = root.getChild("head");
		for (int side = 0; side < 2; side++) {
			arm[side] = root.getChild("arm" + side);
			fore[side] = arm[side].getChild("fore");
			leg[side] = root.getChild("leg" + side);
			shin[side] = leg[side].getChild("shin");
		}
	}

	private static MeshDefinition mesh() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();
		root.addOrReplaceChild("head", CubeListBuilder.create().texOffs(0, 0).addBox(-4, -8, -4, 8, 8, 8), PartPose.ZERO);
		root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(16, 16).addBox(-4, 0, -2, 8, 12, 4), PartPose.ZERO);
		for (int side = 0; side < 2; side++) {
			int u = side == 0 ? 40 : 32;
			int v = side == 0 ? 16 : 48;
			float x = side == 0 ? -3 : -1;
			root.addOrReplaceChild("arm" + side, CubeListBuilder.create().texOffs(u, v).addBox(x, -2, -2, 4, 6, 4), PartPose.offset(side == 0 ? -5 : 5, 2, 0))
					.addOrReplaceChild("fore", CubeListBuilder.create().texOffs(side == 0 ? 40 : 48, side == 0 ? 32 : 48).addBox(x, 0, -2, 4, 6, 4, new CubeDeformation(-0.02f)), PartPose.offset(0, 4, 0));
			u = side == 0 ? 0 : 16;
			root.addOrReplaceChild("leg" + side, CubeListBuilder.create().texOffs(u, v).addBox(-2, 0, -2, 4, 6, 4), PartPose.offset(side == 0 ? -2 : 2, 12, 0))
					.addOrReplaceChild("shin", CubeListBuilder.create().texOffs(0, side == 0 ? 32 : 48).addBox(-2, 0, -2, 4, 6, 4, new CubeDeformation(-0.02f)), PartPose.offset(0, 6, 0));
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
		turn(head, pose.headX, pose.headY, pose.headZ);
		for (int side = 0; side < 2; side++) {
			int in = side == 0 ? 1 : -1;
			turn(arm[side], -pose.shoulder[side], 0, pose.out[side] * in);
			turn(fore[side], -pose.elbow[side], 0, 0);
			turn(leg[side], -pose.hip[side], 0, pose.apart[side] * in);
			turn(shin[side], pose.knee[side], 0, 0);
		}
	}
}
