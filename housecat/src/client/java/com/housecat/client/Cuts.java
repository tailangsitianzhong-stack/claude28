package com.housecat.client;

import com.housecat.HouseCat;
import com.housecat.Terrain;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;

/** The same as {@link Play}, moment by moment, but cut like an edit: close to a face, down on the floor, and only now and then through one's own eyes. Only for the film: CAT_CUTS=1. */
final class Cuts extends Play {
	static final boolean ON = System.getenv("CAT_CUTS") != null;
	private static final double Y = Terrain.GROUND;
	/** From when; then null for one's own eyes, or from where to where, looking from where to where, and how wide: once for a wide picture and once for an upright one. */
	private static final Object[][] ALL = {
		{0.0, null, null},
		// it watches
		{0.6, n(21.6, 1.62, 1.98, 21.72, 1.63, 1.92, 22.35, 1.6, 1.58, 22.35, 1.61, 1.58, 40), n(21.45, 1.62, 2.06, 21.6, 1.63, 1.98, 22.35, 1.56, 1.58, 22.35, 1.58, 1.58, 56)},
		// somebody comes in
		{0.98, n(16.3, 0.35, 0.35, 16.45, 0.35, 0.3, 13.4, 1.1, -0.55, 14.4, 1.05, -0.6, 48), n(16.6, 0.35, 0.35, 16.75, 0.35, 0.3, 13.4, 1.2, -0.55, 14.4, 1.2, -0.6, 62)},
		{1.78, n(18.3, 1.25, 0.1, 18.2, 1.25, 0.05, 16.2, 1.3, -0.7, 16.75, 1.35, -0.7, 38), n(18.5, 1.25, 0.1, 18.4, 1.25, 0.05, 16.2, 1.25, -0.7, 16.75, 1.3, -0.7, 50)},
		{2.32, n(18.0, 0.55, 2.0, 18.0, 0.55, 1.8, 17.8, 0.8, -0.8, 17.8, 0.8, -0.8, 52), n(20.2, 0.75, 0.15, 20.05, 0.75, 0.1, 17.3, 0.85, -0.8, 17.3, 0.85, -0.8, 60)},
		// it grows
		{2.8, n(17.5, 0.4, 0.25, 17.4, 0.4, 0.3, 18.8, 0.75, -0.9, 18.75, 1.35, -0.9, 46), n(17.4, 0.4, 0.3, 17.3, 0.4, 0.35, 18.8, 0.8, -0.9, 18.75, 1.3, -0.9, 60)},
		{3.6, n(16.2, 0.45, -0.1, 16.15, 0.4, -0.05, 18.4, 1.65, -0.9, 18.4, 2.15, -0.9, 66), n(16.0, 0.45, -0.1, 15.95, 0.4, -0.05, 18.4, 1.6, -0.9, 18.4, 1.9, -0.9, 74)},
		{4.3, n(17.1, 2.75, -0.35, 16.95, 2.75, -0.3, 18.55, 3.3, -0.9, 18.4, 3.25, -0.9, 34), n(17.0, 2.75, -0.35, 16.85, 2.75, -0.3, 18.55, 3.3, -0.9, 18.4, 3.25, -0.9, 46)},
		// and takes it
		{4.76, n(18.9, 2.5, 0.5, 18.8, 2.45, 0.45, 16.95, 1.3, -0.75, 17.05, 1.5, -0.75, 44), n(19.0, 2.5, 0.6, 18.9, 2.45, 0.55, 16.9, 1.4, -0.75, 17.0, 1.6, -0.75, 62)},
		{5.46, null, null},
		{6.04, n(18.95, 1.75, 1.05, 18.85, 1.8, 0.85, 18.3, 2.05, -0.15, 18.3, 2.05, -0.15, 52), n(19.35, 1.8, 1.75, 19.2, 1.85, 1.5, 18.3, 2.1, -0.15, 18.3, 2.1, -0.15, 78)},
		{6.46, null, null},
		// then it is quiet
		{6.74, n(14.7, 1.55, 2.7, 14.6, 1.55, 2.75, 18.3, 1.55, 0.55, 18.3, 1.55, 0.55, 62), n(15.1, 1.5, -2.1, 15.0, 1.5, -2.15, 18.85, 1.7, 0.75, 18.85, 1.7, 0.75, 76)},
	};

	private static double[] n(double... numbers) {
		return numbers;
	}

	private static int which(float t) {
		int i = ALL.length - 1;
		while (i > 0 && t < (double) ALL[i][0] - 1e-4) {
			i--;
		}
		return i;
	}

	private static boolean own(float t) {
		return ALL[which(t)][1] == null;
	}

	@Override
	Gamer.Now eyes(float t) {
		return own(t) ? super.eyes(t) : null;
	}

	@Override
	void screen(float t, GuiGraphicsExtractor graphics) {
		if (own(t)) {
			super.screen(t, graphics);
			return;
		}
		int dark = 120;
		graphics.blit(RenderPipelines.VIGNETTE, Identifier.withDefaultNamespace("textures/misc/vignette.png"), 0, 0, 0, 0, graphics.guiWidth(), graphics.guiHeight(), graphics.guiWidth(), graphics.guiHeight(), 0xff000000 | dark << 16 | dark << 8 | dark);
	}

	@Override
	Shot shot(float t, boolean upright) {
		int i = which(t);
		if (ALL[i][1] == null) {
			return super.shot(t, upright);
		}
		double[] k = (double[]) ALL[i][upright ? 2 : 1];
		double from = (double) ALL[i][0];
		double until = i + 1 < ALL.length ? (double) ALL[i + 1][0] : 7.2;
		double u = Math.min(1, (t - from) / (until - from));
		Vec3 eye = new Vec3(k[0], Y + k[1], k[2]).lerp(new Vec3(k[3], Y + k[4], k[5]), u);
		Vec3 at = new Vec3(k[6], Y + k[7], k[8]).lerp(new Vec3(k[9], Y + k[10], k[11]), u);
		double hit = jolt(t) * 0.7 * k[12] / 70;
		Shot shot = Shot.of(eye, at, 0, (float) k[12]);
		// a hand holds the camera, and it feels what is heavy
		return new Shot(eye, shot.yaw() + (float) (Math.sin(t * 2.1 + i) * 0.35 + Math.sin(t * 71) * hit), shot.pitch() + (float) (Math.sin(t * 2.7 + 2 * i) * 0.3 + Math.sin(t * 83 + 1) * hit), (float) (Math.sin(t * 65) * hit * 0.6), shot.fov());
	}

	@Override
	void play(List<Role> cast) {
		super.play(cast);
		cast.add(new Witness());
	}

	/** Whoever sees all this, as long as it is not seen through their eyes. */
	private final class Witness implements Role {
		private static final Identifier SKIN = HouseCat.id("textures/entity/miner.png");
		private static ModelPart body;

		@Override
		public Vec3 at(float t) {
			return own(t) ? null : gamer.at(t).at();
		}

		@Override
		public float shadow() {
			return 0.5f;
		}

		@Override
		public void draw(float t, PoseStack poses, SubmitNodeCollector nodes, int light, CameraRenderState camera) {
			if (body == null) {
				body = LayerDefinition.create(PlayerModel.createMesh(CubeDeformation.NONE, false), 64, 64).bakeRoot();
			}
			Gamer.Now now = gamer.at(t);
			poses.pushPose();
			poses.mulPose(Axis.YP.rotationDegrees(180 - now.yaw()));
			poses.scale(-0.9375f, -0.9375f, 0.9375f);
			poses.translate(0, -1.501f, 0);
			body.getAllParts().forEach(ModelPart::resetPose);
			body.getChild("head").xRot = (float) Math.toRadians(now.pitch());
			body.getChild("right_arm").zRot = 0.07f;
			body.getChild("left_arm").zRot = -0.07f;
			nodes.submitModelPart(body, poses, RenderTypes.entityTranslucent(SKIN), light, OverlayTexture.NO_OVERLAY, null);
			poses.popPose();
		}
	}
}
