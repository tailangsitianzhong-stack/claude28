package com.lastvillager.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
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
	/** The lower so many pixels of a back bend, those above are as stiff as ribs. */
	private static final float BENDS = 8;
	private final boolean villager;
	private final ModelPart chest;
	private final ModelPart head;
	private final ModelPart[] arm = new ModelPart[2];
	private final ModelPart[] fore = new ModelPart[2];
	private final ModelPart[] leg = new ModelPart[2];
	private final ModelPart[] shin = new ModelPart[2];
	private final ModelPart folded;
	/** The body, and the skirt of the robe. */
	private final Spine back;
	private final Spine skirt;
	/** The armour is another body around the first one: the outer one or the leggings. */
	private final boolean armour;
	private final boolean inner;

	People(boolean villager) {
		this(villager, LayerDefinition.create(villager ? villager() : player(), 64, 64).bakeRoot(), false, false,
				villager ? new Spine(true, BENDS, 64, new float[] {16, 20, 8, 12, 6, 0, 0, 0}, new float[] {0, 38, 8, 12, 6, 0.5f, 0, 0.5f}) : new Spine(true, BENDS, 64, new float[] {16, 16, 8, 12, 4, 0, 0, 0}),
				villager ? new Spine(false, 5, 64, new float[] {0, 50, 8, 8, 6, 0.5f, 0, 0.5f}) : null);
	}

	static People armour(boolean villager, boolean inner) {
		// the robe is under it, and must not come through
		float g = inner ? 0.5f : 1;
		return new People(villager, LayerDefinition.create(armourMesh(villager, inner), 64, 32).bakeRoot(), true, inner,
				new Spine(true, BENDS, 32, new float[] {16, 16, 8, 12, 4, g + (villager && inner ? 0.25f : 0.05f), g, villager ? g + (inner ? 1.3f : 1.1f) : g + 0.02f}), null);
	}

	private People(boolean villager, ModelPart limbs, boolean armour, boolean inner, Spine back, Spine skirt) {
		super(together(limbs, back, skirt), armour ? RenderTypes::armorCutoutNoCull : RenderTypes::entityCutout);
		this.back = back;
		this.skirt = skirt;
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
			}
		}
		folded = villager && !armour ? chest.getChild("folded") : null;
	}

	private static ModelPart together(ModelPart limbs, Spine back, Spine skirt) {
		Map<String, ModelPart> parts = new HashMap<>();
		for (String name : new String[] {"chest", "leg0", "leg1"}) {
			parts.put(name, limbs.getChild(name));
		}
		parts.put("back", back.part);
		if (skirt != null) {
			parts.put("skirt", skirt.part);
		}
		return new ModelPart(List.of(), parts);
	}

	/** At the elbow there is no plate across the armour: the picture has other things where it would look for one. */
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
		PartDefinition chest = root.addOrReplaceChild("chest", CubeListBuilder.create(), PartPose.offset(0, 12, 0));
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
		CubeDeformation upper = new CubeDeformation(g, inner ? 0.2f : 0.5f, g);
		CubeDeformation lower = new CubeDeformation(g - 0.04f, inner ? 0.2f : 0.5f, g - 0.04f);
		PartDefinition chest = root.addOrReplaceChild("chest", CubeListBuilder.create(), PartPose.offset(0, 12, 0));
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
			PartDefinition thigh = root.addOrReplaceChild("leg" + side, leg, PartPose.offset(mirror ? 1.95f : -1.95f, 12, 0));
			// closed at the knee, or one looks into it when it bends
			thigh.addOrReplaceChild("knee", inner ? CubeListBuilder.create().mirror(mirror).texOffs(0, 22).addBox(-2, 5, -2, 4, 1, 4, new CubeDeformation(g - 0.02f, 0.19f, g - 0.02f)) : CubeListBuilder.create(), PartPose.ZERO);
			thigh.addOrReplaceChild("shin", shin, PartPose.offset(0, 6, 0))
					.addOrReplaceChild("sole", inner ? CubeListBuilder.create() : CubeListBuilder.create().mirror(mirror).texOffs(0, 16).addBox(-2, 5, -2, 4, 1, 4, lower), PartPose.ZERO);
		}
		return mesh;
	}

	private static MeshDefinition villager() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();
		PartDefinition chest = root.addOrReplaceChild("chest", CubeListBuilder.create(), PartPose.offset(0, 12, 0));
		PartDefinition head = chest.addOrReplaceChild("head", CubeListBuilder.create().texOffs(0, 0).addBox(-4, -10, -4, 8, 10, 8)
				.texOffs(32, 0).addBox(-4, -10, -4, 8, 10, 8, new CubeDeformation(0.51f)).texOffs(24, 0).addBox(-1, -3, -6, 2, 4, 2), PartPose.offset(0, -12, 0));
		head.addOrReplaceChild("rim", CubeListBuilder.create().texOffs(30, 47).addBox(-8, -8, -6, 16, 16, 1), PartPose.rotation(-Mth.HALF_PI, 0, 0));
		chest.addOrReplaceChild("folded", CubeListBuilder.create().texOffs(44, 22).addBox(-8, -2, -2, 4, 8, 4).texOffs(44, 22).addBox(4, -2, -2, 4, 8, 4, true)
				.texOffs(40, 38).addBox(-4, 2, -2, 8, 4, 4), PartPose.offsetAndRotation(0, -9, -1, -0.75f, 0, 0));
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
		back.bend(chest.xRot, chest.yRot, chest.zRot);
		back.carry(chest, 12, chest.xRot, chest.yRot, chest.zRot);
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
			back.part.visible = (pose.wears & (inner ? 4 : 2)) != 0;
			for (int side = 0; side < 2; side++) {
				leg[side].skipDraw = (pose.wears & 4) == 0;
				leg[side].getChild("knee").visible = (pose.wears & 4) != 0;
			}
			if (pose.lift != 0) {
				head.y -= pose.lift;
			}
		} else if (villager) {
			folded.visible = pose.folded;
			skirt.part.visible = (pose.wears & 4) == 0;
			float both = (pose.leg(0, 0) + pose.leg(1, 0)) / 2;
			skirt.bend(-both * Mth.DEG_TO_RAD * (Math.abs(both) > 50 ? 1 : 0.6f), 0, 0);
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
