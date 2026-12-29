package com.topfive.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.topfive.TopFive;
import java.io.IOException;
import java.io.InputStream;
import java.util.function.IntUnaryOperator;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;

/** What the skeletons look like: made from the player's own game, no picture of them is in the mod. */
enum Bones {
	/** As it is. */
	WHITE("skeleton", 1, 1, 1),
	/** Close to a lamp. */
	CREAM("skeleton", 1.42f, 1.34f, 1.24f),
	/** As a bad camera sees it in a dark room. */
	ROSY("skeleton", 1.6f, 1.42f, 1.42f),
	/** From the desert: brown and dry. */
	BROWN("skeleton", 0.80f, 0.57f, 0.48f),
	/** Old, with a yellow skull. */
	OLD("skeleton", 0.72f, 0.6f, 0.5f),
	BLACK("wither_skeleton", 1, 1, 1);

	private static final int INSIDE = 0xff1d1a1a;
	final Identifier skin;
	private final String from;
	private final float red;
	private final float green;
	private final float blue;

	Bones(String from, float red, float green, float blue) {
		this.from = from;
		this.red = red;
		this.green = green;
		this.blue = blue;
		skin = TopFive.id("made/" + name().toLowerCase(java.util.Locale.ROOT));
	}

	/** Anew each time, as the player may have other pictures by now. */
	static void make() {
		for (Bones one : values()) {
			one.keep();
		}
	}

	private void keep() {
		Identifier file = Identifier.withDefaultNamespace("textures/entity/skeleton/" + from + ".png");
		try (InputStream in = Minecraft.getInstance().getResourceManager().open(file); NativeImage game = NativeImage.read(in)) {
			int n = Math.max(1, game.getWidth() / 64);
			NativeImage made = new NativeImage(64 * n, 64 * n, true);
			IntUnaryOperator body = color -> ARGB.color(ARGB.alpha(color), Math.min(255, (int) (ARGB.red(color) * red)), Math.min(255, (int) (ARGB.green(color) * green)), Math.min(255, (int) (ARGB.blue(color) * blue)));
			// a skull may have a color of its own
			IntUnaryOperator tint = this != OLD ? body : color -> ARGB.color(ARGB.alpha(color), Math.min(255, (int) (ARGB.red(color) * 1.24f)), (int) (ARGB.green(color) * 0.88f), (int) (ARGB.blue(color) * 0.54f));
			IntUnaryOperator ribs = this != OLD ? body : color -> ARGB.color(ARGB.alpha(color), Math.min(255, (int) (ARGB.red(color) * 1.12f)), (int) (ARGB.green(color) * 0.97f), (int) (ARGB.blue(color) * 0.82f));
			part(game, made, 0, 0, 0, 0, 64, 32, n, body);
			part(game, made, 0, 0, 0, 0, 32, 16, n, tint);
			part(game, made, 16, 16, 16, 16, 24, 16, n, ribs);
			// the jaw: the lowest two rows around the head, and what is under them
			part(game, made, 0, 14, 0, 56, 32, 2, n, tint);
			part(game, made, 16, 0, 16, 48, 8, 8, n, tint);
			for (int u : new int[] {16, 8}) { // the roof of the mouth, and the floor of it
				int v = u == 16 ? 0 : 48;
				made.fillRect(u * n, v * n, 8 * n, 8 * n, tint.applyAsInt(game.getPixel(12 * n, 15 * n)));
				made.fillRect((u + 1) * n, (v + 1) * n, 6 * n, 6 * n, INSIDE);
			}
			// the hips go on where the chest ends
			part(game, made, 16, 28, 16, 36, 24, 4, n, body);
			part(game, made, 28, 16, 28, 32, 8, 4, n, body);
			made.fillRect(28 * n, 16 * n, 8 * n, 4 * n, 0);
			for (int u : new int[] {0, 40}) { // the lower halves of the legs and the arms
				part(game, made, u, 24, u, 34, 8, 6, n, body);
				part(game, made, u + 2, 16, u + 2, 32, 4, 2, n, body);
			}
			Minecraft.getInstance().getTextureManager().register(skin, new DynamicTexture(skin::toString, made));
		} catch (IOException e) {
			throw new IllegalStateException("no picture for " + this, e);
		}
	}

	private static void part(NativeImage from, NativeImage to, int u, int v, int tu, int tv, int w, int h, int n, IntUnaryOperator tint) {
		for (int x = 0; x < w * n; x++) {
			for (int y = 0; y < h * n; y++) {
				int color = from.getPixel(u * n + x, v * n + y);
				to.setPixel(tu * n + x, tv * n + y, ARGB.alpha(color) == 0 ? 0 : tint.applyAsInt(color));
			}
		}
	}
}
