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
import net.minecraft.client.renderer.SubmitNodeCollector;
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

		EffectModel(String name, CompanionGeometry geometry, String motion) {
			super(geometry.root(), RenderTypes::eyes);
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

	private record Effect(EffectModel model, Vec3 at, float yaw, float pitch, float roll, float size, float stretch, int start) {}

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
		add(name, null, at, yaw, pitch, roll, 1.0f, stretch);
	}

	static void add(String name, String motion, Vec3 at, float yaw, float pitch, float roll, float size, float stretch) {
		EFFECTS.add(new Effect(model(name, motion), at, yaw, pitch, roll, size, stretch, WeaponMotions.ticks()));
	}

	/** The model {@code name} playing {@code motion}, or its only one. */
	private static EffectModel model(String name, String motion) {
		return MODELS.computeIfAbsent(name + "/" + motion, key -> {
			CompanionGeometry geometry = CompanionGeometry.weapon("effect", name);
			return new EffectModel(name, geometry, motion != null ? motion : geometry.animations().iterator().next());
		});
	}

	/** Draws a model that is part of a weapon: its origin is where the weapon is held, {@code poseStack} is there. */
	static void submitOnWeapon(String name, String motion, float time, PoseStack poseStack, SubmitNodeCollector collector) {
		EffectModel model = model(name, motion);
		poseStack.pushPose();
		poseStack.translate(0.0f, -1.5f, 0.0f);
		collector.submitModel(model, time, poseStack, model.renderType(model.texture), LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 0, null);
		poseStack.popPose();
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
			poseStack.scale(effect.size, effect.size, effect.size * effect.stretch);
			poseStack.translate(0.0f, -1.5f, 0.0f);
			context.submitNodeCollector().submitModel(effect.model, time, poseStack, effect.model.renderType(effect.model.texture), LightCoordsUtil.FULL_BRIGHT,
					OverlayTexture.NO_OVERLAY, 0, null);
			poseStack.popPose();
		}
	}
}
