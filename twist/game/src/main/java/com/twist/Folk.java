package com.twist;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.ClientMannequin;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.PlayerSkin;
import org.jspecify.annotations.Nullable;

/** Somebody in the town. Goes and looks as a real player once did: tools/town.py has cut that out of recordings. */
final class Folk extends ClientMannequin {
	/** eyes: pixels of the skin above the neck; steps: x, y, z, yaw, pitch, crouches. */
	record Track(String skin, int colour, double eyes, double[][] steps) {
		/** The two whom it is about. */
		boolean leads() {
			return skin.equals("friend") || colour == 0xFF1010;
		}

		static List<Track> read(Path file) {
			try {
				List<Track> all = new ArrayList<>();
				for (String line : Files.readAllLines(file)) {
					String[] w = line.split("\t");
					double[][] steps = new double[w.length - 3][];
					for (int i = 3; i < w.length; i++) {
						steps[i - 3] = java.util.Arrays.stream(w[i].split(" ")).mapToDouble(Double::parseDouble).toArray();
					}
					all.add(new Track(w[0], Integer.parseInt(w[1], 16), Double.parseDouble(w[2]), steps));
				}
				return all;
			} catch (IOException e) {
				throw new UncheckedIOException(e);
			}
		}
	}

	/** Which step of the recordings it is. */
	static volatile int now;
	final Track track;
	private final double x0, y0, z0;

	Folk(Track track, double x0, double y0, double z0) {
		super(Minecraft.getInstance().level, Minecraft.getInstance().playerSkinRenderCache());
		this.track = track;
		this.x0 = x0;
		this.y0 = y0;
		this.z0 = z0;
		setNoGravity(true);
		double[] s = track.steps[0];
		snapTo(x0 + s[0], y0 + s[1], z0 + s[2], (float) s[3], (float) s[4]);
		yBodyRot = yBodyRotO = yHeadRot = yHeadRotO = (float) s[3];
	}

	@Override
	public void tick() {
		double[] from = track.steps[Math.clamp(now - 1, 0, track.steps.length - 1)], to = track.steps[Math.clamp(now, 0, track.steps.length - 1)];
		setPos(x0 + to[0], y0 + to[1], z0 + to[2]);
		xo = x0 + from[0];
		yo = y0 + from[1];
		zo = z0 + from[2];
		setYRot((float) to[3]);
		setPose(to[5] > 0 ? Pose.CROUCHING : Pose.STANDING);
		setOnGround(to[1] < 0.01);
		super.tick();
		setPos(x0 + to[0], y0 + to[1], z0 + to[2]);
		setDeltaMovement(0, 0, 0);
		xOld = xo = x0 + from[0];
		yOld = yo = y0 + from[1];
		zOld = zo = z0 + from[2];
		yRotO = yHeadRotO = (float) from[3];
		yHeadRot = (float) to[3];
		setYRot((float) to[3]);
		xRotO = (float) from[4];
		setXRot((float) to[4]);
	}

	@Override
	public PlayerSkin getSkin() {
		return Skins.named(track.skin);
	}

	@Override
	public @Nullable Component belowNameDisplay() {
		return null;
	}

	@Override
	public boolean shouldShowName() {
		return false;
	}
}
