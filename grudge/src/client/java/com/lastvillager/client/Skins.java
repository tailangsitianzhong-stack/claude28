package com.lastvillager.client;

import com.lastvillager.LastVillager;
import com.mojang.blaze3d.platform.NativeImage;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

/** Villagers put together from the game's own pictures, with more than one face each. */
final class Skins {
	static final Identifier STEVE = Identifier.withDefaultNamespace("textures/entity/player/wide/steve.png");
	private static final int LID = 0xffa8745a;
	private static final int LASH = 0xff5a3626;
	private static final int BROW = 0xff33230f;
	private static final int WHITE = 0xffffffff;
	private static final int GREEN = 0xff009a00;
	private static final Map<String, Identifier> MADE = new HashMap<>();

	enum Face {
		PLAIN, ASLEEP, WIDE, SAD, ANGRY, YELL
	}

	private Skins() {}

	/** Anew each time, as the player may have other pictures by now. */
	static void make() {
		MADE.clear();
	}

	/** A villager of the plains; the work may be null. */
	static Identifier villager(String work, Face face) {
		return MADE.computeIfAbsent(work + "_" + face, name -> made(work, face, LastVillager.id("made/" + name.toLowerCase(Locale.ROOT))));
	}

	private static Identifier made(String work, Face face, Identifier name) {
		NativeImage made = read("villager");
		int skin = made.getPixel(9, 15);
		int side = made.getPixel(8, 12);
		// the face is 8 wide from (8, 8): brow at 13, eyes at 14, mouth at 16
		switch (face) {
			case ASLEEP -> {
				for (int x : new int[] {9, 10, 13, 14}) {
					made.setPixel(x, 14, LASH);
				}
			}
			case WIDE -> {
				for (int x = 9; x < 15; x++) {
					made.setPixel(x, 13, side);
					made.setPixel(x, 11, BROW);
				}
				for (int x : new int[] {9, 10, 13, 14}) {
					made.setPixel(x, 13, WHITE);
					made.setPixel(x, 14, WHITE);
				}
				made.setPixel(10, 14, GREEN);
				made.setPixel(13, 14, GREEN);
				for (int x = 10; x < 14; x++) {
					made.setPixel(x, 17, 0xff3a1512);
				}
			}
			case SAD -> {
				for (int x : new int[] {9, 14}) {
					made.setPixel(x, 13, LID);
				}
				made.setPixel(11, 12, BROW);
				made.setPixel(12, 12, BROW);
				made.setPixel(11, 13, side);
				made.setPixel(12, 13, side);
			}
			case ANGRY, YELL -> {
				for (int x : new int[] {9, 14}) {
					made.setPixel(x, 13, side);
					made.setPixel(x, 12, BROW);
				}
				made.setPixel(11, 14, BROW);
				made.setPixel(12, 14, BROW);
				if (face == Face.YELL) {
					for (int x = 9; x < 15; x++) {
						made.setPixel(x, 16, x == 9 || x == 14 ? 0xff3a1512 : WHITE);
						made.setPixel(x, 17, 0xff3a1512);
					}
				}
			}
			default -> {}
		}
		over(made, "type/plains");
		if (work != null) {
			over(made, "profession/" + work);
		}
		Minecraft.getInstance().getTextureManager().register(name, new DynamicTexture(name::toString, made));
		return name;
	}

	private static NativeImage read(String what) {
		Identifier from = Identifier.withDefaultNamespace("textures/entity/villager/" + what + ".png");
		try (InputStream in = Minecraft.getInstance().getResourceManager().open(from)) {
			return NativeImage.read(in);
		} catch (IOException e) {
			throw new IllegalStateException("no picture " + from, e);
		}
	}

	private static void over(NativeImage made, String what) {
		try (NativeImage on = read(what)) {
			for (int x = 0; x < Math.min(made.getWidth(), on.getWidth()); x++) {
				for (int y = 0; y < Math.min(made.getHeight(), on.getHeight()); y++) {
					if (on.getPixel(x, y) >>> 24 > 25) {
						made.setPixel(x, y, on.getPixel(x, y));
					}
				}
			}
		}
	}
}
