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

	/** Where an effect is so long after its start, in ticks. */
	interface Place {
		Vec3 after(float time, float partialTick);
	}

	/** Starts at {@code start} and is shown for {@code life} ticks. */
	private record Effect(EffectModel model, Place place, float yaw, float pitch, float roll, float size, float stretch, int start, float life) {}

	private static final Map<String, EffectModel> MODELS = new HashMap<>();
	private static final List<Effect> EFFECTS = new ArrayList<>();

	private WeaponEffects() {}

	public static void init() {
		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			if (client.level == null) {
				EFFECTS.clear();
			}
			EFFECTS.removeIf(e -> WeaponMotions.ticks() - e.start >= e.life);
		});
		LevelRenderEvents.COLLECT_SUBMITS.register(WeaponEffects::draw);
	}

	/** Shows an effect with its origin at that place and its front turned that way (angles as those of entities), stretched along its front. */
	static void add(String name, Vec3 at, float yaw, float pitch, float roll, float stretch) {
		add(name, null, at, yaw, pitch, roll, 1.0f, stretch);
	}

	static void add(String name, String motion, Vec3 at, float yaw, float pitch, float roll, float size, float stretch) {
		EffectModel model = model(name, motion);
		EFFECTS.add(new Effect(model, (time, partialTick) -> at, yaw, pitch, roll, size, stretch, WeaponMotions.ticks(), model.length));
	}

	/** Shows an effect that flies from {@code from} to {@code to} at {@code speed} blocks a tick, and fades there with the motion {@code fade}. */
	static void fly(String name, String motion, String fade, Vec3 from, Vec3 to, double speed, float yaw, float pitch, float size) {
		Vec3 way = to.subtract(from);
		float ticks = (float) (way.length() / speed);
		int now = WeaponMotions.ticks();
		if (ticks > 0.0f) {
			EFFECTS.add(new Effect(model(name, motion), (time, partialTick) -> from.add(way.scale(time / ticks)), yaw, pitch, 0.0f, size, 1.0f, now, ticks));
		}
		EffectModel fading = model(name, fade);
		EFFECTS.add(new Effect(fading, (time, partialTick) -> to, yaw, pitch, 0.0f, size, 1.0f, now + Math.round(ticks), fading.length));
	}

	/** Shows an effect that goes along with something for {@code life} ticks, turned that way all the while; it starts in {@code delay} ticks. */
	static void follow(String name, String motion, Place place, float yaw, int delay, float life) {
		EFFECTS.add(new Effect(model(name, motion), place, yaw, 0.0f, 0.0f, 1.0f, 1.0f, WeaponMotions.ticks() + delay, life));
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
		float partialTick = Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false);
		float now = WeaponMotions.now(partialTick);
		for (Effect effect : EFFECTS) {
			float time = now - effect.start;
			if (time < 0.0f || time >= effect.life) {
				continue;
			}
			Vec3 at = effect.place.after(time, partialTick);
			poseStack.pushPose();
			poseStack.translate(at.x - camera.x, at.y - camera.y, at.z - camera.z);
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
