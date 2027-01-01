package com.oilfilm;

import com.mojang.blaze3d.platform.NativeImage;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.ClientAsset;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.entity.player.PlayerSkin;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.common.NeoForge;

/** FILM=places looks for somewhere to play, FILM=backs_out is the film. */
@Mod(value = "oilfilm", dist = Dist.CLIENT)
public final class Main {
	private static PlayerSkin skin;

	public Main() {
		new Stage(stage -> () -> {
			stage.game(() -> {
				var options = Minecraft.getInstance().options;
				options.pauseOnLostFocus = false;
				options.renderDistance().set(number("FILM_FAR", 8));
				options.simulationDistance().set(6);
				options.enableVsync().set(false);
				options.chunkSectionFadeInTime().set(0.0);
				options.bobView().set(true);
				options.gamma().set(0.7);
			});
			world(stage, "oilfilm");
			if (word("FILM", "").equals("places")) {
				new Places(stage).run();
			} else if (word("FILM", "").equals("group")) {
				new Group(stage).run();
			} else {
				new BacksOut(stage).run();
			}
		});
		// an upright picture: his hand comes in from the side
		NeoForge.EVENT_BUS.addListener(RenderHandEvent.class, event -> event.getPoseStack().translate(-0.25f, 0, 0));
	}

	static int number(String name, int otherwise) {
		return System.getenv(name) == null ? otherwise : Integer.parseInt(System.getenv(name));
	}

	static String word(String name, String otherwise) {
		return System.getenv(name) == null ? otherwise : System.getenv(name);
	}

	/** FILM_SKIN: a picture of what he wears. */
	public static PlayerSkin skin() {
		if (skin == null) {
			try (var in = Files.newInputStream(Path.of(word("FILM_SKIN", "skin.png")))) {
				Identifier id = Identifier.fromNamespaceAndPath("oilfilm", "skin");
				NativeImage image = NativeImage.read(in);
				Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(() -> "skin", image));
				skin = PlayerSkin.insecure(new ClientAsset.ResourceTexture(id, id), null, null, PlayerModelType.WIDE);
			} catch (IOException e) {
				throw new UncheckedIOException(e);
			}
		}
		return skin;
	}

	private static void world(Stage stage, String name) {
		stage.game(() -> {
			Minecraft game = Minecraft.getInstance();
			if (game.getLevelSource().levelExists(name)) {
				game.createWorldOpenFlows().openWorld(name, () -> System.out.println("[film] FAILED to open the world"));
			} else {
				game.createWorldOpenFlows().createFreshLevel(name, new LevelSettings(name, GameType.CREATIVE, new LevelSettings.DifficultySettings(Difficulty.NORMAL, false, false), true, WorldDataConfiguration.DEFAULT),
					new WorldOptions(number("FILM_SEED", 1), true, false), WorldPresets::createNormalWorldDimensions, game.screen);
			}
		});
		for (int i = 0; stage.game(() -> Minecraft.getInstance().screen != null || Minecraft.getInstance().player == null || Minecraft.getInstance().level == null); i++) {
			stage.tick();
			if (i % 200 == 199) {
				System.out.println("[film] waits at " + stage.game(() -> String.valueOf(Minecraft.getInstance().screen)));
			}
		}
		stage.ticks(20);
	}

	/** Until all of the land around is there. */
	static void land(Stage stage) {
		for (int i = 0, there = 0; i < 400 && there < 12; i++) {
			stage.tick();
			Stage.nap(40);
			there = stage.game(() -> Minecraft.getInstance().levelRenderer.hasRenderedAllSections()) ? there + 1 : 0;
		}
	}
}
