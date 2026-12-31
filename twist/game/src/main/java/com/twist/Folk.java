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
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.PlayerSkin;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Somebody in the town. Goes and looks as a real player once did: tools/town.py has cut that out of recordings. */
public final class Folk extends ClientMannequin {
	/** eyes: pixels of the skin above the neck; more: leads, sits, holds a microphone; steps: x, y, z, yaw, pitch, crouches; and if the eyes go another way than the head: how (0 looks, 1 has found, 2 looks away) and the point they are at. */
	record Track(String skin, int colour, double eyes, List<String> more, double[][] steps) {
		/** One of those whom it is about. */
		boolean leads() {
			return more.contains("leads");
		}

		static List<Track> read(Path file) {
			try {
				List<Track> all = new ArrayList<>();
				for (String line : Files.readAllLines(file)) {
					String[] w = line.split("\t");
					double[][] steps = new double[w.length - 4][];
					for (int i = 4; i < w.length; i++) {
						steps[i - 4] = java.util.Arrays.stream(w[i].split(" ")).mapToDouble(Double::parseDouble).toArray();
					}
					all.add(new Track(w[0], Integer.parseInt(w[1], 16), Double.parseDouble(w[2]), List.of(w[3].split(",")), steps));
				}
				return all;
			} catch (IOException e) {
				throw new UncheckedIOException(e);
			}
		}
	}

	/** Which step of the recordings it is. */
	static volatile int now;
	private static final int[] HOW = {0xFFD21A, 0xFF2438, 0x30E0FF};
	final Track track;
	private final double x0, y0, z0;
	private final float body;

	Folk(Track track, double x0, double y0, double z0) {
		super(Minecraft.getInstance().level, Minecraft.getInstance().playerSkinRenderCache());
		this.track = track;
		this.x0 = x0;
		this.y0 = y0;
		this.z0 = z0;
		setNoGravity(true);
		if (track.more.contains("asks")) {
			setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.END_ROD));
		}
		double[] s = track.steps[0];
		body = track.more.stream().filter(m -> m.startsWith("body")).map(m -> Float.parseFloat(m.substring(4))).findFirst().orElse((float) s[3]);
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
		setOnGround(to[1] == from[1]);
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
		if (sits()) { // the seat does not turn
			yBodyRot = yBodyRotO = body;
		}
	}

	/** What the eyes are at, if that is not simply ahead. */
	@Nullable Vec3 target(float part) {
		double[] from = track.steps[Math.clamp(now - 1, 0, track.steps.length - 1)], to = track.steps[Math.clamp(now, 0, track.steps.length - 1)];
		return to.length < 10 ? null : new Vec3(x0 + Mth.lerp(part, from[7], to[7]), y0 + Mth.lerp(part, from[8], to[8]), z0 + Mth.lerp(part, from[9], to[9]));
	}

	int colour() {
		double[] to = track.steps[Math.clamp(now, 0, track.steps.length - 1)];
		return to.length < 10 ? track.colour : HOW[(int) to[6]];
	}

	public boolean asks() {
		return track.more.contains("asks");
	}

	public boolean sits() {
		return track.more.contains("sits");
	}

	@Override
	public PlayerSkin getSkin() {
		Vec3 to = target(1);
		if (to == null) {
			return Skins.named(track.skin);
		}
		double aside = Mth.wrapDegrees(Math.toDegrees(Math.atan2(-(to.x - getX()), to.z - getZ())) - yHeadRot);
		return Skins.named(track.skin + (aside > 9 ? "+r" : aside < -9 ? "+l" : ""));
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
