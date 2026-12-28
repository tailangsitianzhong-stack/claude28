package com.laserdodge.client;

import static com.laserdodge.client.Pose.BODY;
import static com.laserdodge.client.Pose.HEAD;
import static com.laserdodge.client.Pose.LEFT_ARM;
import static com.laserdodge.client.Pose.LEFT_LEG;
import static com.laserdodge.client.Pose.RIGHT_ARM;
import static com.laserdodge.client.Pose.RIGHT_LEG;
import static com.laserdodge.client.Pose.TURN_X;
import static com.laserdodge.client.Pose.TURN_Y;
import static com.laserdodge.client.Pose.TURN_Z;
import static com.laserdodge.client.Pose.X;
import static com.laserdodge.client.Pose.Y;
import static com.laserdodge.client.Pose.Z;

import com.laserdodge.Skit;
import com.laserdodge.Square;
import com.laserdodge.Wave;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** The one next to the player. He is only drawn: what he does follows from how far away the lasers are, so that it always fits. */
final class Steve {
	/** The game's own picture of him. */
	private static final Identifier SKIN = Identifier.withDefaultNamespace("textures/entity/player/wide/steve.png");
	private static final float PI = (float) Math.PI;
	private static SteveModel model;
	/** How many of his tricks have been seen to their middle. */
	private static int done;
	private static float untilBefore;

	private Steve() {}

	static void init() {
		LevelRenderEvents.COLLECT_SUBMITS.register(Steve::draw);
	}

	static void begin() {
		done = 0;
		untilBefore = -99.0f;
	}

	static float smooth(float from, float to, float at) {
		float part = Mth.clamp((at - from) / (to - from), 0.0f, 1.0f);
		return part * part * (3.0f - 2.0f * part);
	}

	/** 0 before and after, 1 from {@code in} on until {@code out}. */
	private static float held(float t, float starts, float in, float out, float ends) {
		return smooth(starts, in, t) - smooth(out, ends, t);
	}

	/** Swings and comes to rest: what springs back into shape. */
	private static float springs(float t) {
		return t < 0.0f ? 0.0f : (float) (Math.exp(-t * 0.35) * Math.sin(t * 1.5));
	}

	/** Ticks since that wave was where he stands; less than 0 before. */
	private static float since(Wave wave, float age) {
		return (float) ((Skit.ahead(LaserDodgeClient.mode) - wave.ahead(age)) / wave.speed());
	}

	private static LaserDodgeClient.Coming minds() {
		for (LaserDodgeClient.Coming coming : LaserDodgeClient.WAVES) {
			if (since(coming.wave, coming.age) < 12.0f) {
				return coming;
			}
		}
		return null;
	}

	/** What one hears of him. */
	static void tick() {
		if (!LaserDodgeClient.mode.sketch() || !LaserDodgeClient.playing() && !LaserDodgeClient.looksOn()) {
			return;
		}
		if (LaserDodgeClient.playing() && LaserDodgeClient.clock == 9) {
			Sounds.play(Sounds.POP, 0.8f, 0.7f);
		}
		if (LaserDodgeClient.mode.sketch() && LaserDodgeClient.playing()) {
			float a = Director.finale(1.0f);
			if (a >= 0.0f && LaserDodgeClient.mode.directed()) {
				if (at(a, Director.FIRST_LOOK)) Sounds.play(Sounds.LOOK, 1.0f, 0.6f);
				if (at(a, Director.SECOND_LOOK)) Sounds.play(Sounds.SHOCK);
				if (LaserDodgeClient.mode.first()) { // one does not see one's own head
					if (at(a, Director.FIRST_LOOK + 4)) LaserHud.say(Component.literal("?"), 0xFFFFFF, 10, 5.0f);
					if (at(a, Director.SECOND_LOOK)) LaserHud.say(Component.literal("!?"), 0xFF4040, 26, 5.0f);
					if (at(a, Director.TOO_LATE_FIRST)) LaserHud.say(Component.literal("!!!"), 0xFF4040, 12, 5.0f);
				}
			}
		}
		LaserDodgeClient.Coming coming = minds();
		if (coming == null) {
			return;
		}
		float t = since(coming.wave, coming.age);
		Skit.Act act = LaserDodgeClient.act(coming.wave);
		if (t >= 0.0f) {
			done = Math.max(done, act.ordinal() + 1);
		}
		switch (act) {
			case SPLITS -> sounds(t, -5, 5, 1.0f);
			case TURTLE -> sounds(t, -7, 5, 0.75f);
			case PAPER -> sounds(t, -7, 4, 1.2f);
			case LEGS_UP -> sounds(t, -9, 7, 0.9f);
			case HEAD_TOSS -> sounds(t, -7, 7, 1.35f);
			case PIECES -> sounds(t, -10, 8, 0.6f);
			case SHRINK -> {
				if (untilBefore < -9 && t >= -9) Sounds.play(Sounds.SHRINK);
				if (untilBefore < 5 && t >= 5) Sounds.play(Sounds.POP, 0.8f, 1.0f);
			}
			default -> {
			}
		}
		untilBefore = t;
	}

	private static boolean at(float a, float when) {
		return a >= when && a < when + 1.0f;
	}

	private static void sounds(float t, float out, float back, float pitch) {
		if (untilBefore < out && t >= out) {
			Sounds.play(Sounds.STRETCH, pitch, 0.9f);
		}
		if (untilBefore < back && t >= back) {
			Sounds.play(Sounds.POP, pitch, 0.9f);
		}
	}

	/** How far he has to turn to look at the player. */
	private static float toPlayer() {
		LocalPlayer player = Minecraft.getInstance().player;
		if (player == null) {
			return -90.0f;
		}
		Vec3 at = LaserDodgeClient.square.inside(player.position());
		float turned = (float) Math.toDegrees(Math.atan2(at.x - Skit.STEVE, at.z - Skit.ahead(LaserDodgeClient.mode)));
		return turned > 0.0f ? turned - 360.0f : turned; // always over his left shoulder
	}

	private static Pose stands(float time) {
		Pose pose = new Pose();
		float sways = Mth.sin(time * 0.12f);
		pose.set(RIGHT_ARM, TURN_Z, 0.06f + 0.03f * sways).set(LEFT_ARM, TURN_Z, -0.06f - 0.03f * sways);
		return pose.set(RIGHT_ARM, TURN_X, 0.05f * sways).set(LEFT_ARM, TURN_X, -0.05f * sways);
	}

	/** Put together again, but not quite as before. */
	private static void wrong(Pose pose, float share) {
		pose.add(HEAD, TURN_Z, PI * share).add(HEAD, Y, -8.0f * share);
		pose.add(RIGHT_ARM, X, 4.0f * share).add(RIGHT_ARM, Y, 12.0f * share).add(LEFT_ARM, X, -4.0f * share).add(LEFT_ARM, Y, 12.0f * share);
		pose.add(RIGHT_LEG, X, -5.1f * share).add(RIGHT_LEG, Y, -12.0f * share).add(LEFT_LEG, X, 5.1f * share).add(LEFT_LEG, Y, -12.0f * share);
	}

	private static Pose act(Skit.Act act, float t, float time) {
		Pose pose = stands(time);
		switch (act) {
			case JUMP -> {
				float high = Math.max(0.0f, 1.0f - Mth.square(t / 5.5f));
				pose.up = 1.15f * high;
				pose.set(RIGHT_LEG, TURN_X, -0.5f * high).set(LEFT_LEG, TURN_X, 0.3f * high).set(RIGHT_ARM, TURN_X, 0.5f * high).set(LEFT_ARM, TURN_X, -0.6f * high);
			}
			case DUCK -> {
				float low = held(t, -8, -5, 4, 7);
				pose.up = -0.12f * low;
				pose.set(BODY, TURN_X, 0.5f * low).set(BODY, Y, 3.2f * low).set(HEAD, Y, 4.2f * low);
				for (int arm : new int[] {RIGHT_ARM, LEFT_ARM}) {
					pose.add(arm, TURN_X, 0.4f * low).set(arm, Y, 3.2f * low);
				}
				for (int leg : new int[] {RIGHT_LEG, LEFT_LEG}) {
					pose.set(leg, Z, 4.0f * low).set(leg, Y, 0.2f * low);
				}
			}
			case STEP -> {
				float out = held(t, -10, -4, 4, 10);
				float walks = 4.0f * out * (1.0f - out) * Mth.sin(t * 1.3f);
				pose.right = 0.7f * out;
				pose.set(RIGHT_LEG, TURN_X, walks).set(LEFT_LEG, TURN_X, -walks).add(RIGHT_ARM, TURN_X, -walks).add(LEFT_ARM, TURN_X, walks);
			}
			case SPLITS -> {
				float out = held(t, -5, -2, 3, 5.5f);
				pose.up = 0.35f * Math.max(0.0f, 1.0f - Mth.square(t / 6.0f));
				pose.set(RIGHT_LEG, TURN_Z, 1.55f * out).set(LEFT_LEG, TURN_Z, -1.55f * out).add(RIGHT_ARM, TURN_Z, 1.45f * out).add(LEFT_ARM, TURN_Z, -1.45f * out);
			}
			case TURTLE -> {
				float in = held(t, -7, -4.5f, 4.5f, 5.5f);
				pose.set(HEAD, Y, 8.3f * in - 7.0f * springs(t - 5.0f));
			}
			case PAPER -> {
				pose.wide = 1.0f - 0.94f * held(t, -7, -4.5f, 3.5f, 4.5f) + 0.8f * springs(t - 4.2f);
				pose.tall = 1.0f + 0.12f * held(t, -7, -4.5f, 3.5f, 4.5f);
			}
			case LEGS_UP -> {
				float up = held(t, -9, -4.5f, 4.5f, 8);
				pose.set(RIGHT_LEG, X, -4.1f * up).set(RIGHT_LEG, Y, -23.5f * up).set(RIGHT_LEG, TURN_Z, -PI / 2.0f * up);
				pose.set(LEFT_LEG, X, -7.9f * up).set(LEFT_LEG, Y, -27.5f * up).set(LEFT_LEG, TURN_Z, -PI / 2.0f * up);
				pose.add(RIGHT_ARM, TURN_X, -PI * up).add(LEFT_ARM, TURN_X, -PI * up);
				pose.up = up * 0.06f * Mth.sin(time * 0.8f);
			}
			case HEAD_TOSS -> {
				float part = Mth.clamp((t + 7.0f) / 14.0f, 0.0f, 1.0f);
				pose.set(HEAD, Y, -27.0f * 4.0f * part * (1.0f - part)).set(HEAD, TURN_X, part >= 1.0f ? 0.0f : -4.0f * PI * part);
				float reaches = held(t, -9, -7, -5, -3) + held(t, 3, 5, 7, 9);
				float waits = held(t, -5, -3, 3, 5);
				pose.add(RIGHT_ARM, TURN_X, -2.6f * reaches).add(LEFT_ARM, TURN_X, -2.6f * reaches).add(RIGHT_ARM, TURN_Z, 1.2f * waits).add(LEFT_ARM, TURN_Z, -1.2f * waits);
			}
			case PIECES -> {
				float apart = held(t, -11, -5, 3.5f, 8);
				float spins = 4.0f * apart * (1.0f - apart);
				wrong(pose, smooth(3.5f, 8, t) * 1.0f);
				float[][] to = {{0.0f, 1.72f}, {0.0f, 0.52f}, {Skit.BARS, 1.72f}, {-Skit.BARS, 1.72f}, {Skit.BARS, 0.52f}, {-Skit.BARS, 0.52f}};
				for (int part = 0; part < to.length; part++) {
					pose.put(part, to[part][0], to[part][1], apart);
					pose.add(part, TURN_Y, spins * (part % 2 == 0 ? 2.0f : -2.0f)).add(part, TURN_X, spins * 0.6f);
				}
				pose.set(RIGHT_ARM, TURN_Z, pose.get(RIGHT_ARM, TURN_Z) * (1.0f - apart)).set(LEFT_ARM, TURN_Z, pose.get(LEFT_ARM, TURN_Z) * (1.0f - apart));
			}
			case SHRINK -> {
				float small = held(t, -9, -6, 5, 7);
				wrong(pose, 1.0f - smooth(5, 7, t));
				pose.size(1.0f - 0.84f * small + 0.35f * springs(t - 6.0f));
				float a = t + Skit.lastReaches(LaserDodgeClient.mode);
				float greets = held(a, Director.SECOND_LOOK - 6, Director.SECOND_LOOK - 1, LaserDodgeClient.mode.first() ? 48.0f : Director.TOO_LATE - 2, LaserDodgeClient.mode.first() ? 52.0f : Director.TOO_LATE + 1);
				pose.turned = (LaserDodgeClient.mode.first() ? toPlayer() : -72.0f) * greets;
				// he waves with what he has there now
				pose.add(LEFT_LEG, TURN_Z, -(2.5f + 0.45f * Mth.sin(time * 0.9f)) * greets).add(HEAD, TURN_Z, 0.2f * Mth.sin(time * 0.45f) * greets);
			}
		}
		return pose;
	}

	/** What he makes of the end: looks at who is lying there, turns to the camera and shrugs. */
	private static Pose afterwards(float t, float time) {
		Pose pose = stands(time);
		float turns = smooth(26, 32, t);
		pose.turned = LaserDodgeClient.mode.first() ? toPlayer() : -115.0f - 65.0f * turns;
		pose.set(HEAD, TURN_X, 0.45f * (1.0f - turns));
		float shrugs = smooth(33, 37, t) * (0.85f + 0.15f * Mth.sin(t * 0.7f));
		pose.add(RIGHT_ARM, TURN_Z, 1.05f * shrugs).add(LEFT_ARM, TURN_Z, -1.05f * shrugs).add(RIGHT_ARM, TURN_X, -0.7f * shrugs).add(LEFT_ARM, TURN_X, -0.7f * shrugs);
		pose.set(RIGHT_ARM, Y, -1.5f * shrugs).set(LEFT_ARM, Y, -1.5f * shrugs).set(HEAD, TURN_Z, 0.22f * shrugs * Mth.sin(t * 0.35f));
		return pose;
	}

	private static Pose pose(float partialTick) {
		float time = LaserDodgeClient.clock + partialTick;
		Pose pose = null;
		LaserDodgeClient.Coming coming = minds();
		if (coming != null) {
			pose = act(LaserDodgeClient.act(coming.wave), since(coming.wave, Math.max(0.0f, coming.age - 1 + partialTick)), time);
		}
		if (pose == null) {
			pose = stands(time);
			if (done == Skit.Act.PIECES.ordinal() + 1) {
				wrong(pose, 1.0f);
			}
		}
		if (time < LaserDodgeClient.countdown && LaserDodgeClient.playing()) {
			// falls from the sky and says hello
			pose.up = 6.0f * (1.0f - smooth(2, 10, time) * smooth(0, 10, time));
			float lands = springs(time - 9.0f);
			pose.tall = 1.0f - 0.5f * lands;
			pose.wide = pose.deep = 1.0f + 0.4f * lands;
			if (LaserDodgeClient.countdown >= 60) {
				float greets = held(time, 18, 24, 44, 50);
				pose.turned = toPlayer() * greets;
				pose.add(LEFT_ARM, TURN_Z, -(2.4f + 0.4f * Mth.sin(time * 0.8f)) * greets);
			}
		}
		if (!LaserDodgeClient.playing()) {
			float t = LaserDodgeClient.since(partialTick);
			pose = pose.towards(afterwards(t, time), smooth(14, 20, t));
		}
		return pose;
	}

	private static void draw(LevelRenderContext context) {
		if (!LaserDodgeClient.mode.sketch() || !LaserDodgeClient.playing() && !LaserDodgeClient.looksOn()) {
			return;
		}
		if (model == null) {
			model = new SteveModel();
		}
		Minecraft client = Minecraft.getInstance();
		float partialTick = client.getDeltaTracker().getGameTimeDeltaPartialTick(false);
		Square square = LaserDodgeClient.square;
		Pose pose = pose(partialTick);
		Vec3 camera = context.levelState().cameraRenderState.pos;
		Vec3 at = square.at(Skit.STEVE + pose.right, pose.up, Skit.ahead(LaserDodgeClient.mode));
		int light = LevelRenderer.getLightCoords(client.level, BlockPos.containing(at.x, square.middle().y + 1.0, at.z));
		light = LightCoordsUtil.pack(Math.max(10, LightCoordsUtil.block(light)), LightCoordsUtil.sky(light)); // he is not to be missed
		PoseStack poses = context.poseStack();
		poses.pushPose();
		poses.translate(at.x - camera.x, at.y - camera.y, at.z - camera.z);
		if (LaserDodgeClient.playing() && LaserDodgeClient.clock < LaserDodgeClient.countdown) {
			context.submitNodeCollector().submitNameTag(poses, new Vec3(0.0, 1.8, 0.0), 0, Component.literal("Steve"), false, LightCoordsUtil.FULL_BRIGHT, 16.0, context.levelState().cameraRenderState);
		}
		poses.mulPose(Axis.YP.rotationDegrees(180.0f - square.facing().toYRot() - pose.turned));
		poses.scale(-0.9375f * pose.wide, -0.9375f * pose.tall, 0.9375f * pose.deep);
		poses.translate(0.0f, -1.501f, 0.0f);
		context.submitNodeCollector().submitModel(model, pose, poses, model.renderType(SKIN), light, OverlayTexture.NO_OVERLAY, 0, null);
		poses.popPose();
		wonders(context, client, partialTick, camera);
	}

	/** The marks over the player's head. */
	private static void wonders(LevelRenderContext context, Minecraft client, float partialTick, Vec3 camera) {
		LocalPlayer player = client.player;
		float a = Director.finale(partialTick);
		if (player == null || !LaserDodgeClient.playing() || a < 0.0f || LaserDodgeClient.mode.first()) {
			return;
		}
		boolean second = a >= Director.SECOND_LOOK;
		float age = second ? a - Director.SECOND_LOOK : a - Director.FIRST_LOOK - 3;
		if (age < 0.0f || !second && a > Director.LOOKS_AWAY + 2) {
			return;
		}
		String mark = second ? a > Director.TOO_LATE + 1 ? "!!!" : "!?" : "?";
		float size = 0.055f * (1.0f + (float) Math.exp(-age * 0.8f)) * (second ? 1.25f : 1.0f);
		Vec3 at = player.getPosition(partialTick).add(0.0, 2.0, 0.0).subtract(camera);
		size *= (float) Mth.clamp(at.length() / 5.0, 0.2, 1.4); // as large in every shot
		PoseStack poses = context.poseStack();
		poses.pushPose();
		poses.translate(at.x, at.y, at.z);
		poses.mulPose(context.levelState().cameraRenderState.orientation);
		poses.scale(size, -size, size);
		context.submitNodeCollector().submitText(poses, -client.font.width(mark) / 2.0f, -9.0f, Component.literal(mark).getVisualOrderText(), false, Font.DisplayMode.NORMAL, LightCoordsUtil.FULL_BRIGHT, second ? 0xFFFF4040 : 0xFFFFFFFF, 0,
				0xFF000000);
		poses.popPose();
	}
}
