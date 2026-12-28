package com.fastest.client;

import com.fastest.Fastest;
import com.mojang.blaze3d.platform.NativeImage;
import java.io.IOException;
import java.io.InputStream;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

/** Steve and the others from the player's own game, with elbows and knees; no picture of them is in the mod. */
final class Skins {
	static final Identifier RUNS = Fastest.id("made/runs");
	static final Identifier ALEX = Fastest.id("made/alex");
	static final Identifier MAKENA = Fastest.id("made/makena");
	static final Identifier ELYTRA = Identifier.withDefaultNamespace("textures/entity/equipment/wings/elytra.png");
	static final Identifier REST = Fastest.id("made/rest");
	private static final int LASH = 0xff3a2516;
	/** Where an arm or a leg is, and where its lower half goes: on sleeves and trousers, which he has none of. */
	private static final int[][] HALVES = {{40, 16, 40, 32}, {32, 48, 48, 48}, {0, 16, 0, 32}, {16, 48, 0, 48}};

	private Skins() {}

	/** Anew each time, as the player may have other pictures by now. */
	static void make() {
		keep(RUNS, "steve", false);
		keep(REST, "steve", true);
		keep(ALEX, "alex", false);
		keep(MAKENA, "makena", false);
	}

	private static void keep(Identifier name, String who, boolean rests) {
		Identifier from = Identifier.withDefaultNamespace("textures/entity/player/wide/" + who + ".png");
		try (InputStream in = Minecraft.getInstance().getResourceManager().open(from); NativeImage steve = NativeImage.read(in)) {
			int times = Math.max(1, steve.getWidth() / 64);
			NativeImage made = new NativeImage(64 * times, 64 * times, true);
			part(steve, made, 0, 0, 0, 0, 64, 64, times);
			for (int[] half : HALVES) {
				part(steve, made, half[0], half[1] + 10, half[2], half[3] + 4, 16, 6, times); // around it
				part(steve, made, half[0] + 8, half[1], half[2] + 8, half[3], 4, 4, times); // the hand, the sole
				part(steve, made, half[0] + 4, half[1] + 10, half[2] + 4, half[3], 4, 4, times); // where it bends
				part(steve, made, half[0] + 4, half[1] + 6, half[0] + 8, half[1], 4, 4, times);
			}
			if (rests) { // the eyes are closed
				for (int x : new int[] {9, 10, 13, 14}) {
					made.fillRect(x * times, 12 * times, times, times, LASH);
				}
			}
			Minecraft.getInstance().getTextureManager().register(name, new DynamicTexture(name::toString, made));
		} catch (IOException e) {
			throw new IllegalStateException("no picture for " + name, e);
		}
	}

	private static void part(NativeImage from, NativeImage to, int u, int v, int tu, int tv, int w, int h, int times) {
		for (int x = 0; x < w * times; x++) {
			for (int y = 0; y < h * times; y++) {
				to.setPixel(tu * times + x, tv * times + y, from.getPixel(u * times + x, v * times + y));
			}
		}
	}
}
