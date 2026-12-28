package com.arrowchain.client;

import com.arrowchain.ArrowChain;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityRenderLayerRegistrationCallback;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;

/** What fright does to those who play: perfectly round eyes, and arms in the air. */
public final class Looks {
	/** How far the eyes are out, 0 as usual, 1 round. */
	public static final RenderStateDataKey<Float> EYES = RenderStateDataKey.create(() -> "arrowchain eyes");
	/** How far the arms are up. */
	public static final RenderStateDataKey<Float> PANIC = RenderStateDataKey.create(() -> "arrowchain panic");
	private static final Identifier EYE = Identifier.fromNamespaceAndPath(ArrowChain.ID, "textures/entity/eye.png");

	private Looks() {}

	static void init() {
		LivingEntityRenderLayerRegistrationCallback.EVENT.register((type, renderer, helper, context) -> {
			if ((type == EntityType.SKELETON || type == EntityType.WITHER_SKELETON || type == EntityType.PLAYER) && renderer.getModel() instanceof HumanoidModel<?>) {
				add(renderer, helper, type == EntityType.PLAYER);
			}
		});
	}

	@SuppressWarnings("unchecked")
	private static <S extends HumanoidRenderState, M extends HumanoidModel<S>> void add(LivingEntityRenderer<?, ?, ?> renderer,
			LivingEntityRenderLayerRegistrationCallback.RegistrationHelper helper, boolean hat) {
		helper.register(new Eyes<>((RenderLayerParent<S, M>) (Object) renderer, hat));
	}

	/** After everything else has moved them. */
	public static void arms(HumanoidModel<?> model, HumanoidRenderState state) {
		float panic = state.getDataOrDefault(PANIC, 0.0f);
		if (panic > 0.0f) {
			float t = state.ageInTicks * 1.15f;
			model.rightArm.xRot = Mth.lerp(panic, model.rightArm.xRot, -2.95f + 0.28f * Mth.sin(t));
			model.leftArm.xRot = Mth.lerp(panic, model.leftArm.xRot, -2.95f + 0.28f * Mth.sin(t + 2.2f));
			model.rightArm.yRot = model.leftArm.yRot = 0.0f;
			model.rightArm.zRot = Mth.lerp(panic, model.rightArm.zRot, -0.30f + 0.22f * Mth.sin(t * 0.9f + 1.0f));
			model.leftArm.zRot = Mth.lerp(panic, model.leftArm.zRot, 0.30f + 0.22f * Mth.sin(t * 0.9f + 3.4f));
		}
	}

	private static final class Eyes<S extends HumanoidRenderState, M extends HumanoidModel<S>> extends RenderLayer<S, M> {
		/** In front of the face, in pixels of the model; a player's hat is thicker. */
		private final float front;

		private Eyes(RenderLayerParent<S, M> renderer, boolean hat) {
			super(renderer);
			front = hat ? -4.62f : -4.12f;
		}

		@Override
		public void submit(PoseStack poses, SubmitNodeCollector nodes, int light, S state, float yRot, float xRot) {
			float much = state.getDataOrDefault(EYES, 0.0f);
			if (much <= 0.02f || state.isInvisible) {
				return;
			}
			poses.pushPose();
			getParentModel().root().translateAndRotate(poses); // wither skeletons are larger as a whole
			getParentModel().head.translateAndRotate(poses);
			float shivers = 0.05f * Mth.sin(state.ageInTicks * 2.3f);
			nodes.submitCustomGeometry(poses, RenderTypes.entityCutout(EYE), (pose, buffer) -> {
				for (int side = -1; side <= 1; side += 2) {
					float x = side * 2.15f;
					float r = 2.1f * much;
					// a ball that comes out of the face, of a few discs, and the pupil on it
					disc(pose, buffer, x, front, r, 0.0f);
					disc(pose, buffer, x, front - 0.45f * much, r * 0.96f, 0.0f);
					disc(pose, buffer, x + shivers, front - 0.55f * much, 0.62f * Math.min(1.0f, much), 0.5f);
				}
			});
			poses.popPose();
		}

		private static void disc(PoseStack.Pose pose, VertexConsumer buffer, float x, float z, float r, float u) {
			corner(pose, buffer, x - r, -4.1f + r, z, u, 1.0f);
			corner(pose, buffer, x + r, -4.1f + r, z, u + 0.5f, 1.0f);
			corner(pose, buffer, x + r, -4.1f - r, z, u + 0.5f, 0.0f);
			corner(pose, buffer, x - r, -4.1f - r, z, u, 0.0f);
		}

		private static void corner(PoseStack.Pose pose, VertexConsumer buffer, float x, float y, float z, float u, float v) {
			buffer.addVertex(pose, x / 16.0f, y / 16.0f, z / 16.0f).setColor(-1).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose, 0, 1, 0);
		}
	}
}
