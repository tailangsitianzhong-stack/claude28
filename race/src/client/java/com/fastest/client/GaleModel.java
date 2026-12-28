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

/** As a player, but with knees and elbows, with hair and a scarf in the wind, and goggles. */
final class GaleModel extends Model<GaleModel.Moment> {
	/** A pose, and when it is, for what waves. */
	record Moment(Pose pose, float time) {}

	private static final int LINKS = 6;
	/** Where each lock of hair grows, which of the three kinds it is, and how it stands: up, and to the side. */
	private static final float[][] LOCKS = {
		{0, -8.1f, -4.3f, 0, 17, 0}, {-2.7f, -7.7f, -4.1f, 0, 10, -5}, {2.7f, -7.8f, -4.2f, 0, 13, 5},
		{-1.4f, -8.4f, -1, 1, 30, -6}, {1.6f, -8.3f, 0, 1, 25, 8}, {-3.2f, -6.4f, 0.5f, 2, 14, -16}, {3.2f, -6.6f, 0.2f, 2, 18, 16},
		{0, -6, 2.5f, 1, 12, 0}, {-2.4f, -4.4f, 2.6f, 2, 2, -12}, {2.4f, -4, 2.6f, 2, 5, 12}, {0.2f, -2.6f, 2.8f, 2, -8, 0},
	};

	private final ModelPart head;
	private final ModelPart goggles;
	private final ModelPart[] hair = new ModelPart[LOCKS.length];
	private final ModelPart body;
	private final ModelPart[] arm = new ModelPart[2];
	private final ModelPart[] fore = new ModelPart[2];
	private final ModelPart[] leg = new ModelPart[2];
	private final ModelPart[] shin = new ModelPart[2];
	private final ModelPart[][] scarf = new ModelPart[2][LINKS];

	GaleModel() {
		super(LayerDefinition.create(mesh(), 128, 64).bakeRoot(), RenderTypes::entityCutout);
		head = root.getChild("head");
		goggles = head.getChild("goggles");
		for (int i = 0; i < hair.length; i++) {
			hair[i] = head.getChild("hair" + i);
		}
		body = root.getChild("body");
		for (int side = 0; side < 2; side++) {
			arm[side] = root.getChild("arm" + side);
			fore[side] = arm[side].getChild("fore");
			leg[side] = root.getChild("leg" + side);
			shin[side] = leg[side].getChild("shin");
			ModelPart link = body;
			for (int i = 0; i < LINKS; i++) {
				link = scarf[side][i] = link.getChild(i == 0 ? "scarf" + side : "link");
			}
		}
	}

	private static MeshDefinition mesh() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();
		PartDefinition head = root.addOrReplaceChild("head", CubeListBuilder.create().texOffs(0, 0).addBox(-4, -8, -4, 8, 8, 8), PartPose.ZERO);
		head.addOrReplaceChild("goggles", CubeListBuilder.create().texOffs(64, 0).addBox(-4.5f, -1, -4.5f, 9, 2, 9)
				.texOffs(104, 0).addBox(-4.1f, -1.5f, -5.3f, 4, 3, 1).texOffs(104, 0).mirror().addBox(0.1f, -1.5f, -5.3f, 4, 3, 1), PartPose.offset(0, -4, 0));
		// up and back, in the way the wind has combed it
		for (int i = 0; i < LOCKS.length; i++) {
			float[] lock = LOCKS[i];
			int wide = (int) lock[3];
			CubeListBuilder cube = CubeListBuilder.create();
			switch (wide) {
				case 0 -> cube.texOffs(64, 40).addBox(-1.5f, -2, 0, 3, 3, 10);
				case 1 -> cube.texOffs(100, 20).addBox(-1.5f, -1, 0, 3, 2, 6);
				default -> cube.texOffs(100, 12).addBox(-1, -1, 0, 2, 2, 6);
			}
			head.addOrReplaceChild("hair" + i, cube, PartPose.offset(lock[0], lock[1], lock[2]));
		}
		PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(16, 16).addBox(-4, 0, -2, 8, 12, 4)
				.texOffs(64, 24).addBox(-4.5f, -0.6f, -2.5f, 9, 2, 5, new CubeDeformation(0.1f)), PartPose.ZERO);
		for (int side = 0; side < 2; side++) {
			PartDefinition link = body;
			for (int i = 0; i < LINKS; i++) {
				link = link.addOrReplaceChild(i == 0 ? "scarf" + side : "link", CubeListBuilder.create().texOffs(64, 32).addBox(-1.5f, 0, -0.5f, 3, 4, 1, new CubeDeformation(-0.03f * i)),
						i == 0 ? PartPose.offset(side == 0 ? -1.4f : 1.6f, 0.4f, 2.6f) : PartPose.offset(0, 3.7f, 0));
			}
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
	public void setupAnim(Moment moment) {
		super.setupAnim(moment);
		Pose pose = moment.pose;
		float t = moment.time * pose.wavesFast;
		turn(head, pose.headX, pose.headY, pose.headZ);
		goggles.y = Mth.lerp(pose.goggles, -4, -6.6f);
		goggles.xRot = -10 * Mth.DEG_TO_RAD * pose.goggles;
		for (int i = 0; i < hair.length; i++) {
			float flutter = pose.waves * (LOCKS[i][3] == 0 ? 1.2f : 4.5f);
			turn(hair[i], LOCKS[i][4] + flutter * Mth.sin(t * (1.7f + 0.13f * i) + i * 1.9f), LOCKS[i][5] + 0.4f * flutter * Mth.sin(t * 1.3f + i), 0);
		}
		for (int side = 0; side < 2; side++) {
			int in = side == 0 ? 1 : -1;
			turn(arm[side], -pose.shoulder[side], 0, pose.out[side] * in);
			turn(fore[side], -pose.elbow[side], 0, 0);
			turn(leg[side], -pose.hip[side], 0, pose.apart[side] * in);
			turn(shin[side], pose.knee[side], 0, 0);
			// behind them, whichever way they lean, and each link a little later than the one before it
			float back = pose.stream * (90 - pose.lean);
			float before = 0;
			float beside = 0;
			for (int i = 0; i < LINKS; i++) {
				float late = t * 1.35f - i * 0.95f + side * 1.3f;
				float wave = pose.waves * (4 + 5 * i) * Mth.sin(late);
				float sway = pose.waves * (2 + 2.5f * i) * Mth.sin(late * 0.63f + 2) + (side == 0 ? 5 : -5) + pose.aside * (side == 0 ? 0.75f : 1.15f);
				float now = back + wave;
				turn(scarf[side][i], now - before, 0, sway - beside);
				before = now;
				beside = sway;
			}
		}
	}
}
