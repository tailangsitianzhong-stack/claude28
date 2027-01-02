package com.twist;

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
				default -> {
					if (name.equals("w_places")) {
						new Places(stage, this).run();
					} else if (name.startsWith("w_")) {
						new Weapon(stage, this).run(name);
					} else if (name.startsWith("k_")) {
						new Karen(stage, this).run(name);
					} else if (name.startsWith("d_")) {
						new Diddy(stage, this).run(name);
					} else if (name.startsWith("t_")) {
						new Town(stage, this).run(name);
					} else if (name.startsWith("c_")) {
						new Chess(stage, this).run(name);
					} else if (name.startsWith("f_")) {
						new Match(stage, this).run(name);
					} else if (name.startsWith("h_")) {
						new House(stage, this).run(name);
					} else {
						new Garden(stage, this).run(name);
					}
				}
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

	void hud(boolean shown) {
		stage.game(() -> {
			Minecraft game = Minecraft.getInstance();
			if (game.gui.hud.isHidden() == shown) {
				game.gui.hud.toggle();
			}
		});
	}

	/** Pictures from places: TWIST_LOOK="x y z yaw pitch lens;…"; y as ~n is so far above the ground. */
	private void look() {
		stage.say("gamemode spectator");
		hud(false);
		stage.game(() -> Minecraft.getInstance().options.setCameraType(CameraType.THIRD_PERSON_BACK));
		stage.say("time set " + Twist.word("TWIST_TIME", "noon"));
		Film film = new Film(stage, "look");
		int k = 0;
		for (String one : Twist.word("TWIST_LOOK", "").split(";")) {
			String[] w = one.trim().split(" ");
			double x = Double.parseDouble(w[0]);
			double z = Double.parseDouble(w[2]);
			stage.say(String.format(Locale.ROOT, "tp @s %.2f 120 %.2f", x, z));
			stage.game(() -> Eye.now = new Eye(new Vec3(x, 120, z), 0, 0, 0, 70));
			land();
			double y = w[1].startsWith("~") ? Double.parseDouble(w[1].substring(1)) + stage.server(player -> player.level().getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(x), (int) Math.floor(z))) : Double.parseDouble(w[1]);
			Eye eye = new Eye(new Vec3(x, y, z), Float.parseFloat(w[3]), Float.parseFloat(w[4]), 0, Float.parseFloat(w[5]));
			stage.say(String.format(Locale.ROOT, "tp @s %.2f %.2f %.2f", x, y, z));
			stage.game(() -> Eye.now = eye);
			land();
			System.out.println("[twist] look" + k + " at " + eye);
			film.still("look" + k++, eye, 0);
		}
	}
}
