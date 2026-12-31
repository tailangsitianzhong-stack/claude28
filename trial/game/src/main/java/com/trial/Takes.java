package com.trial;

import java.util.Locale;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;

final class Takes {
	private final Stage stage;

	Takes(Stage stage) {
		this.stage = stage;
	}

	void run(String[] names) {
		for (String name : names) {
			switch (name) {
				case "look" -> look();
				case "trial" -> new Chamber(stage, this).run();
				default -> throw new IllegalArgumentException(name);
			}
		}
	}

	/** Until all of the land around is there. */
	void land() {
		for (int i = 0, there = 0; i < 400 && there < 12; i++) {
			stage.tick();
			Stage.nap(40);
			there = stage.game(() -> Minecraft.getInstance().levelRenderer.hasRenderedAllSections()) ? there + 1 : 0;
		}
	}

	/** Pictures from places: TRIAL_LOOK="x y z yaw pitch lens;…" */
	private void look() {
		stage.say("gamemode spectator");
		stage.game(() -> {
			Minecraft game = Minecraft.getInstance();
			game.options.setCameraType(CameraType.THIRD_PERSON_BACK);
			if (!game.gui.hud.isHidden()) {
				game.gui.hud.toggle();
			}
		});
		Film film = new Film(stage, "look");
		int k = 0;
		for (String one : Trial.word("TRIAL_LOOK", "").split(";")) {
			String[] w = one.trim().split(" ");
			Vec3 at = new Vec3(Double.parseDouble(w[0]), Double.parseDouble(w[1]), Double.parseDouble(w[2]));
			stage.say(String.format(Locale.ROOT, "tp @s %.2f %.2f %.2f", at.x, at.y, at.z));
			Eye eye = new Eye(at, Float.parseFloat(w[3]), Float.parseFloat(w[4]), 0, Float.parseFloat(w[5]));
			stage.game(() -> Eye.now = eye);
			land();
			film.still("look" + k++, eye, 0);
		}
	}
}
