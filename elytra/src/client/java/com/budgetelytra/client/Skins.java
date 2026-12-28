package com.budgetelytra.client;

import com.budgetelytra.BudgetElytra;
import com.mojang.blaze3d.platform.NativeImage;
import java.io.IOException;
import java.io.InputStream;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

/** What they look like. The wings are put together from the picture of the player's own game, which is not in the mod. */
final class Skins {
	static final Identifier STEVE = Identifier.withDefaultNamespace("textures/entity/player/wide/steve.png");
	static final Identifier ALEX = Identifier.withDefaultNamespace("textures/entity/player/slim/alex.png");
	static final Identifier ELYTRA = Identifier.withDefaultNamespace("textures/entity/equipment/wings/elytra.png");
	static final Identifier WINGS = id("wings");
	/** Which part of each row of a wing is there, from its front edge on: the shape of an elytra. */
	private static final int[][] SHAPE = {{0, 6}, {0, 7}, {0, 8}, {0, 8}, {0, 8}, {0, 9}, {0, 9}, {0, 9}, {0, 10}, {0, 10}, {0, 10}, {0, 10}, {0, 10}, {0, 10}, {1, 10}, {1, 10}, {1, 10}, {2, 10}, {2, 10}, {3, 10}};

	private Skins() {}

	private static Identifier id(String name) {
		return Identifier.fromNamespaceAndPath(BudgetElytra.ID, "made/" + name);
	}

	/** Anew each time, as the player may have other pictures by now. */
	static void make() {
		reads(STEVE, steve -> wings(WINGS, steve));
	}

	/** An arm along the front edge, half of the shirt and half of the trousers; and the head on its own. */
	private static void wings(Identifier name, NativeImage steve) {
		NativeImage image = new NativeImage(64, 64, true);
		for (int row = 0; row < 20; row++) {
			for (int i = SHAPE[row][0]; i < SHAPE[row][1]; i++) {
				int pixel = i < 4 && row < 14 ? steve.getPixel(times(steve, 44 + i), times(steve, 20 + row * 12 / 14))
						: row < 10 ? steve.getPixel(times(steve, 20 + (i - 4) * 4 / 6), times(steve, 20 + row * 12 / 10))
						: steve.getPixel(times(steve, 4 + i * 4 / 10), times(steve, 20 + (row - 10) * 12 / 10));
				image.setPixel(23 + 9 - i, 1 + row, pixel);
				image.setPixel(34 + i, 1 + row, pixel);
				if (i == 0 || i == 9) { // and its edges
					image.setPixel(i == 0 ? 33 : 22, 1 + row, pixel);
				}
				if (row == 0 || row == 19) {
					image.setPixel((row == 0 ? 32 : 42) - i, 0, pixel);
				}
			}
		}
		part(image, 1, 41, 8, 8, steve, 24, 8, 8, 8);
		part(image, 10, 41, 8, 8, steve, 8, 8, 8, 8);
		part(image, 1, 40, 16, 1, steve, 8, 0, 8, 1);
		part(image, 0, 41, 1, 8, steve, 0, 8, 1, 8);
		part(image, 9, 41, 1, 8, steve, 0, 8, 1, 8);
		keep(name, image);
	}

	private static int times(NativeImage picture, int at) {
		return at * Math.max(1, picture.getWidth() / 64);
	}

	private static void keep(Identifier name, NativeImage image) {
		Minecraft.getInstance().getTextureManager().register(name, new DynamicTexture(name::toString, image));
	}

	private static void reads(Identifier from, Consumer<NativeImage> does) {
		try (InputStream in = Minecraft.getInstance().getResourceManager().open(from); NativeImage picture = NativeImage.read(in)) {
			does.accept(picture);
		} catch (IOException e) {
			throw new IllegalStateException("no picture " + from, e);
		}
	}

	/** One rectangle onto another, however large. Pictures count 64 across, however fine they are. */
	private static void part(NativeImage to, int u, int v, int w, int h, NativeImage from, int fu, int fv, int fw, int fh) {
		int times = Math.max(1, from.getWidth() / 64);
		for (int x = 0; x < w; x++) {
			for (int y = 0; y < h; y++) {
				int sx = (int) ((fu + (x + 0.5f) * fw / w) * times);
				int sy = (int) ((fv + (y + 0.5f) * fh / h) * times);
				to.setPixel(u + x, v + y, from.getPixel(Math.min(sx, from.getWidth() - 1), Math.min(sy, from.getHeight() - 1)));
			}
		}
	}
}
