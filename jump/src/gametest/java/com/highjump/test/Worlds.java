package com.highjump.test;

import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.world.level.levelgen.presets.WorldPresets;

/** Real land instead of a flat world. */
final class Worlds {
	private Worlds() {}

	static TestSingleplayerContext real(ClientGameTestContext context, String seed) {
		return context.worldBuilder().setUseConsistentSettings(false).adjustSettings(settings -> {
			settings.setWorldType(settings.getNormalPresetList().stream().filter(type -> type.preset() != null && type.preset().is(WorldPresets.NORMAL)).findFirst().orElseThrow());
			settings.setSeed(seed);
			settings.setGenerateStructures(true);
			settings.setAllowCommands(true);
		}).create();
	}

	/** Lets the game draw all there is to be seen from where the camera is. */
	static void land(ClientGameTestContext context) {
		int still = 0;
		for (int i = 0; i < 300 && still < 5; i++) {
			context.waitTick();
			java.util.concurrent.locks.LockSupport.parkNanos(20_000_000);
			still = i > 15 && context.computeOnClient(client -> client.levelRenderer.hasRenderedAllSections()) ? still + 1 : 0;
		}
	}

	static int number(String name, int otherwise) {
		return System.getenv(name) == null ? otherwise : Integer.parseInt(System.getenv(name));
	}
}
