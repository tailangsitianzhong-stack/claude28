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
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** Short-lived glowing models in the world that go with the blows of weapons: each plays its one animation and is gone. */
public final class WeaponEffects {
	/** The state is the time since the start in ticks. */
	private static final class EffectModel extends Model<Float> {
		private final KeyframeAnimation animation;
		private final float length;
		private final Identifier texture;
		private final Identifier glow;

		EffectModel(String name, CompanionGeometry geometry, String motion) {
			super(geometry.root(), RenderTypes::eyes);
			this.animation = geometry.animation(motion, (part, channel) -> true);
			this.length = geometry.length(motion) * 20.0f;
			this.texture = DelversRealm.id("textures/effect/" + name + ".png");
			this.glow = DelversRealm.id("textures/effect/" + name + "_glow.png");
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
	private record Effect(EffectModel model, Place place, float yaw, float pitch, float roll, float size, float stretch, int start, float life, Play play) {}

	/** Where in its motion an effect is so long after its start, both in ticks. */
	private interface Play {
		float at(float time);
	}

	private static final Play PLAIN = time -> time;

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
		EFFECTS.add(new Effect(model, (time, partialTick) -> at, yaw, pitch, roll, size, stretch, WeaponMotions.ticks(), model.length, PLAIN));
	}

	/** Shows an effect that flies from {@code from} to {@code to} at {@code speed} blocks a tick, and fades there with the motion {@code fade}. */
	static void fly(String name, String motion, String fade, Vec3 from, Vec3 to, double speed, float yaw, float pitch, float size) {
		Vec3 way = to.subtract(from);
		float ticks = (float) (way.length() / speed);
		int now = WeaponMotions.ticks();
		if (ticks > 0.0f) {
			EFFECTS.add(new Effect(model(name, motion), (time, partialTick) -> from.add(way.scale(time / ticks)), yaw, pitch, 0.0f, size, 1.0f, now, ticks, PLAIN));
		}
		EffectModel fading = model(name, fade);
		EFFECTS.add(new Effect(fading, (time, partialTick) -> to, yaw, pitch, 0.0f, size, 1.0f, now + Math.round(ticks), fading.length, PLAIN));
	}

	/** Shows an effect that goes along with something for {@code life} ticks, turned that way all the while; it starts in {@code delay} ticks. */
	static void follow(String name, String motion, Place place, float yaw, int delay, float life) {
		EFFECTS.add(new Effect(model(name, motion), place, yaw, 0.0f, 0.0f, 1.0f, 1.0f, WeaponMotions.ticks() + delay, life, PLAIN));
	}

	/** Shows an effect for {@code life} ticks: it grows, stirs a little between {@code from} and {@code to} (ticks of its motion), and ends as it would. */
	static void stay(String name, Vec3 at, float yaw, float size, float from, float to, float life) {
		EffectModel model = model(name, null);
		float ending = life - (model.length - to);
		EFFECTS.add(new Effect(model, (time, partialTick) -> at, yaw, 0.0f, 0.0f, size, 1.0f, WeaponMotions.ticks(), life, time -> {
			if (time <= from) {
				return time;
			}
			if (time >= ending) {
				return to + time - ending;
			}
			// to and fro, and at its end when the rest follows
			float turns = Math.max(1, Math.round((ending - from) / 24.0f)) - 0.5f;
			return Mth.lerp(0.5f - 0.5f * Mth.cos((time - from) / (ending - from) * turns * Mth.TWO_PI), from, to);
		}));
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

	/** The same for one that is lit like the things around it, but for what {@code _glow.png} shows. */
	static void submitSolid(String name, String motion, float time, boolean glint, PoseStack poseStack, SubmitNodeCollector collector, int light, int outline) {
		EffectModel model = model(name, motion);
		poseStack.pushPose();
		poseStack.translate(0.0f, -1.5f, 0.0f);
		collector.submitModel(model, time, poseStack, RenderTypes.entityCutout(model.texture), light, OverlayTexture.NO_OVERLAY, outline, null);
		collector.order(1).submitModel(model, time, poseStack, RenderTypes.eyes(model.glow), LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 0, null);
		if (glint) {
			collector.order(2).submitModel(model, time, poseStack, RenderTypes.entityGlint(), light, OverlayTexture.NO_OVERLAY, 0, null);
		}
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
			context.submitNodeCollector().submitModel(effect.model, effect.play.at(time), poseStack, effect.model.renderType(effect.model.texture), LightCoordsUtil.FULL_BRIGHT,
					OverlayTexture.NO_OVERLAY, 0, null);
			poseStack.popPose();
		}
	}
}
