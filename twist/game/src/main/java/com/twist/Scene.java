package com.twist;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.DoubleConsumer;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;

/** What every film needs: somebody who plays with a hand on the mouse, and ears. */
abstract class Scene {
	final Stage stage;
	final Takes takes;
	private final Ears ears = new Ears();
	Film film;
	Hand hand;
	private double wantsYaw, wantsPitch;
	/** Where his body points; NaN: wherever the game turns it. */
	float body = Float.NaN;

	Scene(Stage stage, Takes takes) {
		this.stage = stage;
		this.takes = takes;
	}

	final void look(double yaw, double pitch) {
		wantsYaw = yaw;
		wantsPitch = pitch;
	}

	/** Has turned there already. */
	final void face(double yaw, double pitch) {
		hand = new Hand(7, yaw, pitch);
		look(yaw, pitch);
	}

	final void mouse(double t) {
		LocalPlayer me = Minecraft.getInstance().player;
		double[] to = hand.at(t, wantsYaw, wantsPitch);
		me.setYRot((float) (to[0] + 0.5 * Math.sin(t * 2.1) + 0.3 * Math.sin(t * 5.3 + 1)));
		me.setXRot((float) (to[1] + 0.5 * Math.sin(t * 1.7 + 2)));
		me.yRotO = me.getYRot();
		me.xRotO = me.getXRot();
		me.yHeadRot = me.yHeadRotO = me.getYRot();
		if (!Float.isNaN(body)) {
			me.yBodyRot = me.yBodyRotO = body;
		}
	}

	static void swing() {
		LocalPlayer me = Minecraft.getInstance().player;
		me.swing(InteractionHand.MAIN_HAND, me.getMainHandItem().getAttackAnimation(), false);
	}

	static void rests() {
		Options keys = Minecraft.getInstance().options;
		for (KeyMapping key : List.of(keys.keyUp, keys.keyDown, keys.keyUse, keys.keyShift, keys.keyLeft, keys.keyRight, keys.keySprint, keys.keyJump)) {
			key.setDown(false);
		}
	}

	/** True in the one tick in which this moment comes. */
	static boolean at(double t, double moment) {
		return t >= moment - 1e-6 && t < moment + 0.05 - 1e-6;
	}

	static double ease(double t, double from, double lasts) {
		double p = Math.clamp((t - from) / lasts, 0, 1);
		return p * p * p * (10 - 15 * p + 6 * p * p);
	}

	final void soon(Consumer<ServerPlayer> what) {
		stage.soon(what);
	}

	/** Lets the game run while he does something in every tick. */
	final void roll(double seconds, DoubleConsumer plays) {
		film.roll(seconds, t -> {
			ears.hear(film::note);
			Minecraft.getInstance().gui.toastManager().clear();
			plays.accept(t);
		});
	}
}
