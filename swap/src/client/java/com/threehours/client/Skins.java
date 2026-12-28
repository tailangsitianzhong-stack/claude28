package com.threehours.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.threehours.ThreeHours;
import java.io.IOException;
import java.io.InputStream;
import java.util.function.BiConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

/** What those wear who have changed places. All of it is put together from the pictures of the player's own game, none of which are in the mod. */
final class Skins {
	/** Steve, cut to the shape of others. */
	static final Identifier GOLEM = id("golem");
	static final Identifier CREEPER = id("creeper");
	static final Identifier PIG = id("pig");
	/** A sheep that has had enough. */
	static final Identifier SHEEP = id("sheep");
	static final Identifier WHEAT = id("wheat");
	static final Identifier ORE = id("ore");
	static final Identifier STEVE = Identifier.withDefaultNamespace("textures/entity/player/wide/steve.png");

	/** The six faces of a box as they lie in a picture: where, and how wide, high and deep it is. */
	private record Box(int u, int v, int w, int h, int d) {}

	private static final Box HEAD = new Box(0, 0, 8, 8, 8);
	private static final Box BODY = new Box(16, 16, 8, 12, 4);
	private static final Box ARM = new Box(40, 16, 4, 12, 4);
	private static final Box LEG = new Box(0, 16, 4, 12, 4);

	private Skins() {}

	private static Identifier id(String name) {
		return Identifier.fromNamespaceAndPath(ThreeHours.ID, "made/" + name);
	}

	/** Anew each time, as the player may have other pictures by now. */
	static void make() {
		make(GOLEM, 128, 128, STEVE, (to, steve) -> {
			box(to, new Box(0, 0, 8, 10, 8), steve, HEAD);
			box(to, new Box(0, 40, 18, 12, 11), steve, BODY);
			box(to, new Box(0, 70, 9, 5, 6), steve, new Box(0, 16, 4, 6, 4)); // the hips have trousers on
			box(to, new Box(60, 21, 4, 30, 6), steve, ARM);
			box(to, new Box(60, 58, 4, 30, 6), steve, ARM);
			box(to, new Box(37, 0, 6, 16, 5), steve, LEG);
			box(to, new Box(60, 0, 6, 16, 5), steve, LEG);
		});
		make(CREEPER, 64, 32, STEVE, (to, steve) -> {
			box(to, HEAD, steve, HEAD);
			box(to, BODY, steve, BODY);
			box(to, new Box(0, 16, 4, 6, 4), steve, LEG);
		});
		make(PIG, 64, 64, STEVE, (to, steve) -> {
			box(to, HEAD, steve, HEAD);
			box(to, new Box(28, 8, 10, 16, 8), steve, BODY);
			box(to, new Box(0, 16, 4, 6, 4), steve, LEG);
		});
		make(SHEEP, 64, 32, Identifier.withDefaultNamespace("textures/entity/sheep/sheep.png"), (to, sheep) -> {
			part(to, 0, 0, 64, 32, sheep, 0, 0, 64, 32);
			int red = 0xffe01010;
			int dark = 0xff2a1710;
			for (int side = 0; side < 2; side++) {
				int outer = side == 0 ? 8 : 13;
				int inner = side == 0 ? 9 : 12;
				to.setPixel(outer, 10, 0xffffffff);
				to.setPixel(inner, 10, red);
				to.setPixel(outer, 9, dark); // the brows go down in the middle
				to.setPixel(inner, 9, dark);
				to.setPixel(side == 0 ? 10 : 11, 10, dark);
			}
		});
		make(WHEAT, 64, 64, block("wheat_stage7"), (to, wheat) -> {
			for (int i = 0; i < 4; i++) {
				part(to, i * 16, 0, 16, 16, wheat, 0, 0, 16, 16);
			}
			other(block("hay_block_side"), hay -> part(to, 0, 16, 64, 32, hay, 0, 0, 16, 8));
			eyes(to);
		});
		make(ORE, 64, 64, block("diamond_ore"), (to, ore) -> {
			for (int i = 0; i < 4; i++) {
				part(to, i * 16, 16, 16, 16, ore, 0, 0, 16, 16);
				part(to, i * 16, 0, 16, 16, ore, 0, 0, 16, 16);
			}
			other(block("cobblestone"), stone -> {
				for (int i = 0; i < 4; i++) {
					part(to, i * 16, 32, 16, 16, stone, 0, 0, 16, 16);
				}
			});
			eyes(to);
		});
	}

	/** White at 0, 56 and black at 8, 56. */
	private static void eyes(NativeImage to) {
		for (int x = 0; x < 16; x++) {
			for (int y = 56; y < 64; y++) {
				to.setPixel(x, y, x < 8 ? 0xfff4f4f4 : 0xff101014);
			}
		}
	}

	private static Identifier block(String name) {
		return Identifier.withDefaultNamespace("textures/block/" + name + ".png");
	}

	private static void make(Identifier name, int wide, int high, Identifier from, BiConsumer<NativeImage, NativeImage> paints) {
		NativeImage image = new NativeImage(wide, high, true);
		other(from, picture -> paints.accept(image, picture));
		Minecraft.getInstance().getTextureManager().register(name, new DynamicTexture(name::toString, image));
	}

	private static void other(Identifier from, java.util.function.Consumer<NativeImage> does) {
		try (InputStream in = Minecraft.getInstance().getResourceManager().open(from); NativeImage picture = NativeImage.read(in)) {
			does.accept(picture);
		} catch (IOException e) {
			throw new IllegalStateException("no picture " + from, e);
		}
	}

	private static void box(NativeImage to, Box a, NativeImage from, Box b) {
		part(to, a.u + a.d, a.v, a.w, a.d, from, b.u + b.d, b.v, b.w, b.d);
		part(to, a.u + a.d + a.w, a.v, a.w, a.d, from, b.u + b.d + b.w, b.v, b.w, b.d);
		part(to, a.u, a.v + a.d, a.d, a.h, from, b.u, b.v + b.d, b.d, b.h);
		part(to, a.u + a.d, a.v + a.d, a.w, a.h, from, b.u + b.d, b.v + b.d, b.w, b.h);
		part(to, a.u + a.d + a.w, a.v + a.d, a.d, a.h, from, b.u + b.d + b.w, b.v + b.d, b.d, b.h);
		part(to, a.u + 2 * a.d + a.w, a.v + a.d, a.w, a.h, from, b.u + 2 * b.d + b.w, b.v + b.d, b.w, b.h);
	}

	/** One rectangle onto another, however large. Pictures of skins count 64 across and those of blocks 16. */
	private static void part(NativeImage to, int u, int v, int w, int h, NativeImage from, int fu, int fv, int fw, int fh) {
		int times = Math.max(1, from.getWidth() / (from.getWidth() < 64 ? 16 : 64));
		for (int x = 0; x < w; x++) {
			for (int y = 0; y < h; y++) {
				int sx = (int) ((fu + (x + 0.5f) * fw / w) * times);
				int sy = (int) ((fv + (y + 0.5f) * fh / h) * times);
				to.setPixel(u + x, v + y, from.getPixel(Math.min(sx, from.getWidth() - 1), Math.min(sy, from.getHeight() - 1)));
			}
		}
	}
}
