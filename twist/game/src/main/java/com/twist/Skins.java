package com.twist;

import com.mojang.blaze3d.platform.NativeImage;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.ClientAsset;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.entity.player.PlayerSkin;

/** Steve, whose eyes can look aside, and his friend. */
public final class Skins {
	private static final int FINE = 8;
	private static final Map<String, PlayerSkin> MADE = new ConcurrentHashMap<>();
	/** Where Steve looks: -1 to 1, from the right side of his face to the left; NaN: as always. */
	public static volatile float look = Float.NaN;
	/** Who is not Steve: one of the dolls, or he himself. */
	public static volatile UUID friend;

	private Skins() {
	}

	public static PlayerSkin of(UUID who) {
		if (who.equals(friend)) {
			return MADE.computeIfAbsent("friend", k -> make(k, friend()));
		}
		int step = Float.isNaN(look) ? 99 : Math.round((look + 1) / 2 * FINE);
		return MADE.computeIfAbsent("steve" + step, k -> make(k, steve(step)));
	}

	/** From the folder TWIST_SKINS; those that end in _s have thin arms. */
	static PlayerSkin named(String name) {
		return MADE.computeIfAbsent("own/" + name, k -> {
			try (var in = Files.newInputStream(Path.of(Twist.word("TWIST_SKINS", "skins"), name + ".png"))) {
				return make(k.replace("+", "_to_"), NativeImage.read(in), name.endsWith("_s") ? PlayerModelType.SLIM : PlayerModelType.WIDE);
			} catch (IOException e) {
				throw new UncheckedIOException(e);
			}
		});
	}

	private static PlayerSkin make(String name, NativeImage image) {
		return make(name, image, PlayerModelType.WIDE);
	}

	private static PlayerSkin make(String name, NativeImage image, PlayerModelType type) {
		Identifier id = Identifier.fromNamespaceAndPath("twist", "skins/" + name);
		Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(() -> name, image));
		return PlayerSkin.insecure(new ClientAsset.ResourceTexture(id, id), null, null, type);
	}

	/** The game's own Steve, eight times as fine, so that the pupils can glide from one point to the next. */
	private static NativeImage steve(int step) {
		try (var in = Minecraft.getInstance().getResourceManager().open(Identifier.withDefaultNamespace("textures/entity/player/wide/steve.png")); NativeImage small = NativeImage.read(in)) {
			NativeImage big = new NativeImage(64 * FINE, 64 * FINE, true);
			int white = small.getPixel(9, 12);
			int iris = small.getPixel(10, 12);
			for (int x = 0; x < 64 * FINE; x++) {
				for (int y = 0; y < 64 * FINE; y++) {
					int colour = small.getPixel(x / FINE, y / FINE);
					if (step <= FINE && y / FINE == 12) {
						for (int eye : new int[] {9, 13}) {
							if (x >= eye * FINE && x < (eye + 2) * FINE) {
								colour = x >= eye * FINE + step && x < (eye + 1) * FINE + step ? iris : white;
							}
						}
					}
					big.setPixel(x, y, colour);
				}
			}
			return big;
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	private static NativeImage friend() {
		try (var in = Files.newInputStream(Path.of(Twist.word("TWIST_FRIEND", "friend.png")))) {
			return NativeImage.read(in);
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}
}
