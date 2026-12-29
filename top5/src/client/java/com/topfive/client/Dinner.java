package com.topfive.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.List;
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
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Quaternionf;

/** The honorable mention: a cat has its dinner, until a bird has it. Counted in pictures of the video. */
final class Dinner extends Clip {
	private static final Identifier CAT = Identifier.withDefaultNamespace("textures/entity/cat/cat_red.png");
	private static final Identifier BIRD = Identifier.withDefaultNamespace("textures/entity/chicken/chicken_temperate.png");
	/** How far the bird looks around to the camera. */
	private static final int TURNED = 24;
	private static final double HIGH = 1.35;
	private static final double WIDE = HIGH * 714 / 720;
	/** What is in the middle of the picture, and which way is up there. */
	private static final Vec3 MIDDLE = new Vec3(0, 0.6, -0.175);
	private static final Vec3 UP = new Vec3(0, 0.866, -0.5);
	private static final Vec3 TOWARD = new Vec3(0, 0.5, 0.866);
	/** Where the nose of the cat is in the picture, and to which side its head tips. */
	private final Keys cat = new Keys(new double[] {1161, 0.47, 0.66, 0}, new double[] {1168, 0.475, 0.668, 0}, new double[] {1175, 0.47, 0.66, 0}, new double[] {1184, 0.48, 0.665, 0}, new double[] {1187, 0.48, 0.63, 1}, new double[] {1190, 0.49, 0.58, 2},
			new double[] {1196, 0.55, 0.58, 4}, new double[] {1201, 0.6, 0.65, 9}, new double[] {1206, 0.62, 0.69, 12}, new double[] {1216, 0.61, 0.68, 12}, new double[] {1230, 0.61, 0.69, 12}, new double[] {1250, 0.62, 0.68, 13},
			new double[] {1270, 0.64, 0.68, 13}, new double[] {1284, 0.63, 0.69, 11}, new double[] {1294, 0.6, 0.71, 7}, new double[] {1321, 0.6, 0.7, 7});
	/** Where the tip of the beak is, how far it looks down, how far the beak is open. */
	private final Keys bird = new Keys(beak(1183, -0.12, 0.6, 0, 0), beak(1184, 0.03, 0.62, 4, 0), beak(1186, 0.36, 0.68, 18, 4), beak(1188, 0.52, 0.76, 20, 16), beak(1190, 0.56, 0.77, 24, 20), beak(1192, 0.55, 0.78, 25, 6), beak(1194, 0.66, 0.76, 20, 18),
			beak(1196, 0.52, 0.76, 28, 8), beak(1198, 0.58, 0.77, 34, 16), beak(1200, 0.48, 0.79, 60, 20), beak(1202, 0.53, 0.44, 14, 14), beak(1204, 0.78, 0.44, 18, 8), beak(1206, 0.54, 0.32, 0, 24), beak(1208, 0.87, 0.36, 8, 10), beak(1210, 0.7, 0.38, 6, 24),
			beak(1212, 0.95, 0.46, 14, 10), beak(1214, 0.7, 0.54, 14, 22), beak(1216, 0.78, 0.6, 16, 10), beak(1218, 0.75, 0.59, 22, 20), beak(1220, 0.65, 0.63, 28, 6), beak(1222, 0.82, 0.68, 25, 14), beak(1224, 0.7, 0.7, 28, 6), beak(1226, 0.68, 0.7, 30, 14),
			beak(1228, 0.58, 0.8, 48, 6), beak(1230, 0.65, 0.76, 34, 14), beak(1232, 0.57, 0.8, 44, 6), beak(1234, 0.62, 0.73, 32, 16), beak(1236, 0.57, 0.77, 44, 4), beak(1238, 0.58, 0.66, 20, 20), beak(1240, 0.62, 0.72, 30, 4), beak(1242, 0.58, 0.74, 44, 14),
			beak(1244, 0.56, 0.67, 20, 20), beak(1246, 0.56, 0.73, 30, 4), beak(1249, 0.52, 0.78, 46, 16), beak(1252, 0.46, 0.82, 58, 22), beak(1256, 0.54, 0.78, 50, 8), beak(1259, 0.52, 0.78, 50, 22), beak(1262, 0.54, 0.81, 54, 8), beak(1266, 0.55, 0.81, 54, 20),
			beak(1270, 0.6, 0.86, 58, 8), beak(1273, 0.65, 0.9, 60, 20), beak(1276, 0.66, 0.85, 56, 6), beak(1280, 0.7, 0.86, 58, 22), beak(1283, 0.6, 0.72, 34, 12), beak(1285, 0.84, 0.56, 16, 18), beak(1287, 0.8, 0.52, 14, 10), beak(1289, 0.86, 0.5, 12, 20),
			beak(1291, 0.62, 0.52, 14, 8), beak(1293, 0.94, 0.5, 14, 20), beak(1295, 0.76, 0.52, 14, 8), beak(1297, 1.0, 0.5, 14, 20), beak(1299, 0.8, 0.52, 14, 8), beak(1301, 0.97, 0.54, 15, 20), beak(1303, 0.74, 0.57, 15, 8), beak(1305, 0.88, 0.58, 15, 20),
			beak(1307, 0.7, 0.62, 16, 8), beak(1309, 0.96, 0.6, 15, 20), beak(1311, 0.96, 0.6, 16, 8), beak(1313, 0.84, 0.64, 20, 20), beak(1315, 0.62, 0.7, 30, 8), beak(1317, 0.74, 0.7, 26, 18), beak(1319, 0.62, 0.72, 28, 6), beak(1321, 0.8, 0.78, 34, 12));
	private final ModelPart catHead;
	private final ModelPart catLeg;
	private final ModelPart birdHead;
	private final ModelPart birdBeak;
	private final ModelPart birdNeck;

	Dinner() {
		super(4, 1161, 1322, 714);
		// as the game has them, but what is asleep there moves here
		MeshDefinition cats = new MeshDefinition();
		cats.getRoot().addOrReplaceChild("head", CubeListBuilder.create().texOffs(0, 0).addBox(-2.5f, -2, -3, 5, 4, 5).texOffs(0, 24).addBox(-1.5f, 0, -4, 3, 2, 2).texOffs(0, 10).addBox(-2, -3, 0, 1, 1, 2).texOffs(6, 10).addBox(1, -3, 0, 1, 1, 2), PartPose.ZERO);
		cats.getRoot().addOrReplaceChild("leg", CubeListBuilder.create().texOffs(40, 0).addBox(-1, 0, -1, 2, 10, 2), PartPose.ZERO);
		ModelPart one = LayerDefinition.create(cats, 64, 32).bakeRoot();
		catHead = one.getChild("head");
		catLeg = one.getChild("leg");
		MeshDefinition birds = new MeshDefinition();
		birds.getRoot().addOrReplaceChild("head", CubeListBuilder.create().texOffs(0, 0).addBox(-2, -6, -2, 4, 6, 3).texOffs(14, 0).addBox(-2, -4, -4, 4, 1, 2), PartPose.ZERO);
		birds.getRoot().addOrReplaceChild("beak", CubeListBuilder.create().texOffs(14, 1).addBox(-2, 0, -2, 4, 1, 2).texOffs(14, 4).addBox(-1, 1, -1, 2, 2, 2), PartPose.offset(0, -3, -2));
		birds.getRoot().addOrReplaceChild("neck", CubeListBuilder.create().texOffs(0, 9).addBox(-1.5f, -2, 0, 3, 4, 6), PartPose.ZERO);
		ModelPart two = LayerDefinition.create(birds, 64, 32).bakeRoot();
		birdHead = two.getChild("head");
		birdBeak = two.getChild("beak");
		birdNeck = two.getChild("neck");
	}

	private static double[] beak(double when, double x, double y, double down, double open) {
		return new double[] {when, x, y, down, open};
	}

	/** Light comes from where the camera is, too. */
	private static void bright(PoseStack poses) {
		poses.last().normal().mulLocal(new Matrix3f(1, 0, 0, 0, 1, 0, 0, 0.85f, 0.5f));
	}

	/** Somewhere in the picture, and so much closer than its middle. */
	private static Vec3 seen(double x, double y, double closer) {
		double less = 1 - closer / 1.86;
		return MIDDLE.add(new Vec3((x - 0.5) * WIDE * less, 0, 0)).add(UP.scale((0.5 - y) * HIGH * less)).add(TOWARD.scale(closer));
	}

	@Override
	Shot shot(float t) {
		float f = t * Cards.FPS;
		// by hand
		double x = 0.012 * Math.sin(f * 0.21) + 0.008 * Math.sin(f * 0.47) - 0.05 * Mth.clamp((f - 1200) / 100, 0, 1);
		double y = 0.01 * Math.sin(f * 0.17 + 1);
		Vec3 eye = MIDDLE.add(TOWARD.scale(1.86)).add(x, y, 0);
		return new Shot(here(eye.x, eye.y, eye.z), 180, 30, 0, 39.9f);
	}

	private Role standing(Boxes boxes, double y, double size, int from, int to) {
		Vec3 at = here(0, y, 0);
		return new Thing(boxes, t -> t * Cards.FPS >= from && t * Cards.FPS < to ? at : null, 0, (float) size);
	}

	@Override
	List<Role> cast() {
		return List.of(standing(Props.TABLE, 0.02, 1, 0, 9999), standing(Props.PLATE, 0.015, 0.5, 0, 9999), standing(Props.DINNER[0], 0.04, 0.5, 0, 1194), standing(Props.DINNER[1], 0.04, 0.5, 1194, 1200), standing(Props.DINNER[2], 0.04, 0.5, 1200, 1281),
				standing(Props.DINNER[3], 0.04, 0.5, 1281, 9999), new Cat(), new Paws(), new Bird());
	}

	private final class Cat implements Role {
		@Override
		public Vec3 at(float t) {
			Vec3 nose = seen(cat.get(t * Cards.FPS, 1), cat.get(t * Cards.FPS, 2), 0.05);
			return here(nose.x, nose.y, nose.z);
		}

		@Override
		public void draw(float t, PoseStack poses, SubmitNodeCollector nodes, int light, CameraRenderState camera) {
			float f = t * Cards.FPS;
			float size = 2.1f;
			double eats = f < 1186 ? Math.sin(f * 0.55) : 0.3 * Math.sin(f * 0.4);
			poses.pushPose();
			bright(poses);
			poses.scale(size, size, size);
			poses.pushPose();
			poses.mulPose(Axis.ZP.rotationDegrees(-(float) cat.get(f, 3)));
			poses.mulPose(Axis.XP.rotationDegrees(38 + 2 * (float) eats)); // its face goes down to the plate
			poses.scale(-1, -1, 1);
			poses.mulPose(Axis.YP.rotationDegrees(180));
			poses.scale(-1, 1, 1);
			poses.scale(-1, 1, 1);
			poses.translate(0, -1.2 / 16, 4.0 / 16);
			nodes.submitModelPart(catHead, poses, RenderTypes.entityCutout(CAT), light, OverlayTexture.NO_OVERLAY, null);
			poses.popPose();
			poses.popPose();
		}
	}

	/** Of the cat, too: they stand behind its head and do not move. */
	private final class Paws implements Role {
		@Override
		public Vec3 at(float t) {
			return here(0.5, 0.02, -1.05);
		}

		@Override
		public void draw(float t, PoseStack poses, SubmitNodeCollector nodes, int light, CameraRenderState camera) {
			poses.pushPose();
			bright(poses);
			poses.scale(-2.1f, -2.1f, 2.1f);
			for (int side = 0; side < 2; side++) {
				poses.pushPose();
				poses.translate(side == 0 ? -0.105 : 0.12, -10 / 16f, 0);
				nodes.submitModelPart(catLeg, poses, RenderTypes.entityCutout(CAT), light, OverlayTexture.NO_OVERLAY, null);
				poses.popPose();
			}
			poses.popPose();
		}
	}

	/** Where the tip of the beak is: when it looks up, it is before the face of the cat. */
	private Vec3 tip(float f) {
		return seen(bird.get(f, 1), bird.get(f, 2), 0.32 + Mth.clamp((0.74 - bird.get(f, 2)) * 1.4, 0, 0.32));
	}

	private final class Bird implements Role {
		@Override
		public Vec3 at(float t) {
			float f = t * Cards.FPS;
			if (f < 1183) {
				return null;
			}
			Vec3 tip = tip(f);
			return here(tip.x, tip.y, tip.z);
		}

		@Override
		public void draw(float t, PoseStack poses, SubmitNodeCollector nodes, int light, CameraRenderState camera) {
			float f = t * Cards.FPS;
			float down = (float) bird.get(f, 3);
			float open = (float) bird.get(f, 4);
			float size = 1.25f;
			poses.pushPose();
			bright(poses);
			// its neck comes from the left, however far that is
			Vec3 head = new Vec3(-Mth.cos(down * Mth.DEG_TO_RAD), Mth.sin(down * Mth.DEG_TO_RAD), 0).scale(size * 4.6 / 16).add(0, 0, -0.02);
			Vec3 to = seen(-0.45, 0.8, 0.2).subtract(tip(f)).subtract(head);
			poses.pushPose();
			poses.translate(head.x, head.y, head.z);
			poses.mulPose(new Quaternionf().rotationTo(0, 0, 1, (float) to.x, (float) to.y, (float) to.z));
			poses.scale(size, size, (float) to.length() * 16 / 6);
			nodes.submitModelPart(birdNeck, poses, RenderTypes.entityCutout(BIRD), light, OverlayTexture.NO_OVERLAY, null);
			poses.popPose();
			poses.scale(size, size, size);
			poses.mulPose(Axis.YP.rotationDegrees(90 - TURNED)); // now south is to the right in the picture
			poses.mulPose(Axis.XP.rotationDegrees(down));
			poses.scale(-1, -1, 1);
			poses.mulPose(Axis.YP.rotationDegrees(180));
			poses.translate(0, 3 / 16f, 4 / 16f);
			Props.BIRD_EYES.draw(poses, nodes, light);
			birdBeak.xRot = open * Mth.DEG_TO_RAD;
			nodes.submitModelPart(birdHead, poses, RenderTypes.entityCutout(BIRD), light, OverlayTexture.NO_OVERLAY, null);
			nodes.submitModelPart(birdBeak, poses, RenderTypes.entityCutout(BIRD), light, OverlayTexture.NO_OVERLAY, null);
			if (f > 1200 && f < 1218 || f > 1237 && f < 1240 || f > 1283 && f < 1316) {
				poses.pushPose();
				poses.translate(0, -2.6 / 16, -3.4 / 16);
				poses.mulPose(Axis.XP.rotationDegrees(open * 0.6f + 8 * Mth.sin(f)));
				Props.MORSEL.draw(poses, nodes, light);
				poses.popPose();
			}
			poses.popPose();
		}
	}
}
