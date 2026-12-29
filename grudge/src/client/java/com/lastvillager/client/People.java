package com.lastvillager.client;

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
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;

/** The game's player or villager, box for box, but they can bend, and the villager can unfold the arms. */
final class People extends Model<Pose> {
	private static final CubeDeformation THIN = new CubeDeformation(-0.02f);
	private static final CubeDeformation ROBE = new CubeDeformation(0.5f, 0, 0.5f);
	private final boolean villager;
	private final ModelPart chest;
	private final ModelPart head;
	private final ModelPart[] arm = new ModelPart[2];
	private final ModelPart[] fore = new ModelPart[2];
	private final ModelPart[] leg = new ModelPart[2];
	private final ModelPart[] shin = new ModelPart[2];
	private final ModelPart folded;
	private final ModelPart skirt;
	/** The armour is another body around the first one: the outer one or the leggings. */
	private final boolean armour;
	private final boolean inner;

	People(boolean villager) {
		this(villager, LayerDefinition.create(villager ? villager() : player(), 64, 64), false, false);
	}

	static People armour(boolean villager, boolean inner) {
		return new People(villager, LayerDefinition.create(armourMesh(villager, inner), 64, 32), true, inner);
	}

	private People(boolean villager, LayerDefinition mesh, boolean armour, boolean inner) {
		super(mesh.bakeRoot(), armour ? RenderTypes::armorCutoutNoCull : RenderTypes::entityCutout);
		this.armour = armour;
		this.inner = inner;
		this.villager = villager;
		chest = root.getChild("chest");
		head = chest.getChild("head");
		for (int side = 0; side < 2; side++) {
			arm[side] = chest.getChild("arm" + side);
			fore[side] = arm[side].getChild("fore");
			leg[side] = root.getChild("leg" + side);
			shin[side] = leg[side].getChild("shin");
		}
		if (armour) {
			for (int side = 0; side < 2; side++) {
				open(fore[side]);
				open(shin[side]);
			}
		}
		folded = villager && !armour ? chest.getChild("folded") : null;
		skirt = villager && !armour ? root.getChild("skirt") : null;
	}

	/** At the elbow and the knee there is no plate across the armour: the picture has other things where it would look for one. */
	private static void open(ModelPart part) {
		if (part.isEmpty()) {
			return;
		}
		ModelPart.Polygon[] sides = part.getRandomCube(RandomSource.create()).polygons;
		for (int i = 0; i < sides.length; i++) {
			if (Math.abs(sides[i].normal().y()) > 0.5f) {
				ModelPart.Vertex point = sides[i].vertices()[0];
				sides[i] = new ModelPart.Polygon(new ModelPart.Vertex[] {point, point, point, point}, sides[i].normal());
			}
		}
	}

	private static MeshDefinition player() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();
		PartDefinition chest = root.addOrReplaceChild("chest", CubeListBuilder.create().texOffs(16, 16).addBox(-4, -12, -2, 8, 12, 4), PartPose.offset(0, 12, 0));
		chest.addOrReplaceChild("head", CubeListBuilder.create().texOffs(0, 0).addBox(-4, -8, -4, 8, 8, 8).texOffs(32, 0).addBox(-4, -8, -4, 8, 8, 8, new CubeDeformation(0.5f)), PartPose.offset(0, -12, 0));
		for (int side = 0; side < 2; side++) {
			int u = side == 0 ? 40 : 32;
			int v = side == 0 ? 16 : 48;
			float x = side == 0 ? -3 : -1;
			chest.addOrReplaceChild("arm" + side, CubeListBuilder.create().texOffs(u, v).addBox(x, -2, -2, 4, 6, 4), PartPose.offset(side == 0 ? -5 : 5, -10, 0))
					.addOrReplaceChild("fore", CubeListBuilder.create().texOffs(u, v + 6).addBox(x, 0, -2, 4, 6, 4, THIN), PartPose.offset(0, 4, 0));
			u = side == 0 ? 0 : 16;
			root.addOrReplaceChild("leg" + side, CubeListBuilder.create().texOffs(u, v).addBox(-2, 0, -2, 4, 6, 4), PartPose.offset(side == 0 ? -1.9f : 1.9f, 12, 0))
					.addOrReplaceChild("shin", CubeListBuilder.create().texOffs(u, v + 6).addBox(-2, 0, -2, 4, 6, 4, THIN), PartPose.offset(0, 6, 0));
		}
		return mesh;
	}

	private static MeshDefinition armourMesh(boolean villager, boolean inner) {
		float g = inner ? 0.5f : 1;
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();
		CubeDeformation around = new CubeDeformation(g + 0.05f, g, villager ? g + 1.1f : g + 0.02f);
		CubeDeformation upper = new CubeDeformation(g, inner ? 0.2f : 0.5f, g);
		CubeDeformation lower = new CubeDeformation(g - 0.04f, inner ? 0.2f : 0.5f, g - 0.04f);
		PartDefinition chest = root.addOrReplaceChild("chest", CubeListBuilder.create().texOffs(16, 16).addBox(-4, -12, -2, 8, 12, 4, around), PartPose.offset(0, 12, 0));
		CubeListBuilder helmet = CubeListBuilder.create();
		chest.addOrReplaceChild("head", inner ? helmet : helmet.texOffs(0, 0).addBox(-4, villager ? -10 : -8, -4, 8, 8, 8, new CubeDeformation(g)), PartPose.offset(0, -12, 0));
		for (int side = 0; side < 2; side++) {
			boolean mirror = side == 1;
			CubeListBuilder arm = CubeListBuilder.create();
			CubeListBuilder fore = CubeListBuilder.create();
			CubeListBuilder leg = CubeListBuilder.create();
			CubeListBuilder shin = CubeListBuilder.create().mirror(mirror).texOffs(0, 22).addBox(-2, 0, -2, 4, 6, 4, lower);
			float x = mirror ? -1 : -3;
			if (inner) {
				leg.mirror(mirror).texOffs(0, 16).addBox(-2, 0, -2, 4, 6, 4, upper);
			} else {
				arm.mirror(mirror).texOffs(40, 16).addBox(x, -2, -2, 4, 6, 4, upper);
				fore.mirror(mirror).texOffs(40, 22).addBox(x, 0, -2, 4, 6, 4, lower);
			}
			chest.addOrReplaceChild("arm" + side, arm, PartPose.offset(mirror ? 5 : -5, -10, 0)).addOrReplaceChild("fore", fore, PartPose.offset(0, 4, 0));
			root.addOrReplaceChild("leg" + side, leg, PartPose.offset(mirror ? 1.95f : -1.95f, 12, 0)).addOrReplaceChild("shin", shin, PartPose.offset(0, 6, 0))
					.addOrReplaceChild("sole", inner ? CubeListBuilder.create() : CubeListBuilder.create().mirror(mirror).texOffs(0, 16).addBox(-2, 5, -2, 4, 1, 4, lower), PartPose.ZERO);
		}
		return mesh;
	}

	private static MeshDefinition villager() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();
		PartDefinition chest = root.addOrReplaceChild("chest", CubeListBuilder.create().texOffs(16, 20).addBox(-4, -12, -3, 8, 12, 6)
				.texOffs(0, 38).addBox(-4, -12, -3, 8, 12, 6, ROBE), PartPose.offset(0, 12, 0));
		PartDefinition head = chest.addOrReplaceChild("head", CubeListBuilder.create().texOffs(0, 0).addBox(-4, -10, -4, 8, 10, 8)
				.texOffs(32, 0).addBox(-4, -10, -4, 8, 10, 8, new CubeDeformation(0.51f)).texOffs(24, 0).addBox(-1, -3, -6, 2, 4, 2), PartPose.offset(0, -12, 0));
		head.addOrReplaceChild("rim", CubeListBuilder.create().texOffs(30, 47).addBox(-8, -8, -6, 16, 16, 1), PartPose.rotation(-Mth.HALF_PI, 0, 0));
		chest.addOrReplaceChild("folded", CubeListBuilder.create().texOffs(44, 22).addBox(-8, -2, -2, 4, 8, 4).texOffs(44, 22).addBox(4, -2, -2, 4, 8, 4, true)
				.texOffs(40, 38).addBox(-4, 2, -2, 8, 4, 4), PartPose.offsetAndRotation(0, -9, -1, -0.75f, 0, 0));
		root.addOrReplaceChild("skirt", CubeListBuilder.create().texOffs(0, 50).addBox(-4, 0, -3, 8, 8, 6, ROBE), PartPose.offset(0, 12, 0));
		for (int side = 0; side < 2; side++) {
			boolean mirror = side == 1;
			float x = mirror ? -1 : -3;
			chest.addOrReplaceChild("arm" + side, CubeListBuilder.create().mirror(mirror).texOffs(44, 22).addBox(x, -2, -2, 4, 6, 4), PartPose.offset(mirror ? 5 : -5, -10, 0))
					.addOrReplaceChild("fore", CubeListBuilder.create().mirror(mirror).texOffs(44, 26).addBox(x, 0, -2, 4, 4, 4, THIN).texOffs(16, 8).addBox(x, 4, -2, 4, 2, 4, new CubeDeformation(-0.12f)), PartPose.offset(0, 4, 0));
			root.addOrReplaceChild("leg" + side, CubeListBuilder.create().mirror(mirror).texOffs(0, 22).addBox(-2, 0, -2, 4, 6, 4), PartPose.offset(mirror ? 2 : -2, 12, 0))
					.addOrReplaceChild("shin", CubeListBuilder.create().mirror(mirror).texOffs(0, 28).addBox(-2, 0, -2, 4, 6, 4, THIN), PartPose.offset(0, 6, 0));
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
		for (int side = 0; side < 2; side++) {
			int in = side == 0 ? 1 : -1;
			turn(arm[side], -pose.arm(side, 0), pose.arm(side, 2) * in, pose.arm(side, 1) * in);
			turn(fore[side], -pose.arm(side, 3), 0, 0);
			turn(leg[side], -pose.leg(side, 0), 0, pose.leg(side, 1) * in);
			turn(shin[side], pose.leg(side, 2), 0, 0);
			arm[side].visible = armour ? (pose.wears & 2) != 0 : !villager || !pose.folded;
			shin[side].visible = !armour || (pose.wears & (inner ? 4 : 8)) != 0;
		}
		if (armour) {
			head.visible = (pose.wears & 1) != 0;
			// the chestplate alone goes away, not what hangs on it
			chest.skipDraw = (pose.wears & (inner ? 4 : 2)) == 0;
			for (int side = 0; side < 2; side++) {
				leg[side].skipDraw = (pose.wears & 4) == 0;
			}
			if (pose.lift != 0) {
				head.y -= pose.lift;
			}
		} else if (villager) {
			folded.visible = pose.folded;
			skirt.visible = (pose.wears & 4) == 0;
			float both = (pose.leg(0, 0) + pose.leg(1, 0)) / 2;
			skirt.xRot = -both * Mth.DEG_TO_RAD * (Math.abs(both) > 50 ? 1 : 0.6f);
		}
	}

	/** From where they stand into the model. Fallen is how far over to the side, as the game has the dead do it. */
	static void into(Pose pose, float fallen, PoseStack poses) {
		poses.mulPose(Axis.YP.rotationDegrees(180 - pose.yaw()));
		poses.mulPose(Axis.ZP.rotationDegrees(fallen));
		poses.translate(0, Pose.HIPS, 0);
		poses.mulPose(Axis.ZP.rotationDegrees(-pose.lean(1)));
		poses.mulPose(Axis.XP.rotationDegrees(-pose.lean(0)));
		poses.mulPose(Axis.YP.rotationDegrees(pose.lean(2)));
		poses.scale(-1, -1, 1);
		poses.translate(0, Pose.HIPS, 0);
		poses.scale(0.9375f, 0.9375f, 0.9375f);
		poses.translate(0, -1.501f, 0);
	}

	void toHead(Pose pose, PoseStack poses) {
		setupAnim(pose);
		chest.translateAndRotate(poses);
		head.translateAndRotate(poses);
	}

	/** To where the game puts what is held. */
	void toHand(Pose pose, int side, PoseStack poses) {
		setupAnim(pose);
		chest.translateAndRotate(poses);
		arm[side].translateAndRotate(poses);
		fore[side].translateAndRotate(poses);
		if (pose.wrist() != 0) {
			poses.translate(0, 5 / 16f, 0);
			poses.mulPose(Axis.XP.rotationDegrees(pose.wrist()));
			poses.translate(0, -5 / 16f, 0);
		}
		poses.translate(0, -4 / 16f, 0);
		poses.mulPose(Axis.XP.rotationDegrees(-90));
		poses.mulPose(Axis.YP.rotationDegrees(180));
		poses.translate((side == 0 ? 1 : -1) / 16f, 2 / 16f, -10 / 16f);
	}
}
