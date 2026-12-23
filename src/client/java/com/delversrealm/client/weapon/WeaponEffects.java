package com.delversrealm.client.weapon;

import com.delversrealm.DelversRealm;
import com.delversrealm.client.CompanionGeometry;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.animation.KeyframeAnimation;
import net.minecraft.client.model.Model;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;

/** Short-lived glowing models in the world that go with the blows of weapons: each plays its one animation and is gone. */
public final class WeaponEffects {
	/** The state is the time since the start in ticks. */
	private static final class EffectModel extends Model<Float> {
		private final KeyframeAnimation animation;
		private final float length;
		private final Identifier texture;

		EffectModel(String name, CompanionGeometry geometry) {
			super(geometry.root(), RenderTypes::eyes);
			String motion = geometry.animations().iterator().next();
			this.animation = geometry.animation(motion, (part, channel) -> true);
			this.length = geometry.length(motion) * 20.0f;
			this.texture = DelversRealm.id("textures/effect/" + name + ".png");
		}

		@Override
		public void setupAnim(Float time) {
			super.setupAnim(time);
			animation.apply((long) (time * 50.0f), 1.0f);
		}
	}

	private record Effect(EffectModel model, Vec3 at, float yaw, float pitch, float roll, float stretch, int start) {}

	private static final Map<String, EffectModel> MODELS = new HashMap<>();
	private static final List<Effect> EFFECTS = new ArrayList<>();

	private WeaponEffects() {}

	public static void init() {
		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			if (client.level == null) {
				EFFECTS.clear();
			}
			EFFECTS.removeIf(e -> WeaponMotions.ticks() - e.start >= e.model.length);
		});
		LevelRenderEvents.COLLECT_SUBMITS.register(WeaponEffects::draw);
	}

	/** Shows an effect with its origin at that place and its front turned that way (angles as those of entities), stretched along its front. */
	static void add(String name, Vec3 at, float yaw, float pitch, float roll, float stretch) {
		EffectModel model = MODELS.computeIfAbsent(name, n -> new EffectModel(n, CompanionGeometry.weapon("effect", n)));
		EFFECTS.add(new Effect(model, at, yaw, pitch, roll, stretch, WeaponMotions.ticks()));
	}

	private static void draw(LevelRenderContext context) {
		if (EFFECTS.isEmpty()) {
			return;
		}
		PoseStack poseStack = context.poseStack();
		Vec3 camera = context.levelState().cameraRenderState.pos;
		float now = WeaponMotions.now(Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false));
		for (Effect effect : EFFECTS) {
			float time = now - effect.start;
			if (time >= effect.model.length) {
				continue;
			}
			poseStack.pushPose();
			poseStack.translate(effect.at.x - camera.x, effect.at.y - camera.y, effect.at.z - camera.z);
			poseStack.mulPose(Axis.YP.rotationDegrees(180.0f - effect.yaw));
			poseStack.mulPose(Axis.XP.rotationDegrees(-effect.pitch));
			poseStack.mulPose(Axis.ZP.rotationDegrees(180.0f + effect.roll)); // the models are y down
			poseStack.scale(1.0f, 1.0f, effect.stretch);
			poseStack.translate(0.0f, -1.5f, 0.0f);
			context.submitNodeCollector().submitModel(effect.model, time, poseStack, effect.model.renderType(effect.model.texture), LightCoordsUtil.FULL_BRIGHT,
					OverlayTexture.NO_OVERLAY, 0, null);
			poseStack.popPose();
		}
	}
}
