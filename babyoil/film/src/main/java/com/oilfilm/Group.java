package com.oilfilm;

import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

/** A picture of the village with some of those who live there, as they are without the mod. */
final class Group {
	private static final int X = 649, Y = 64, Z = 808;
	private static final List<String> WHO = List.of("cow -1.6 5", "pig 1.9 4.2", "sheep 3.6 7", "sheep 4.6 8.2 {Color:12b}", "chicken 0.4 3.4", "villager -3.4 7.5 {VillagerData:{profession:farmer,level:2,type:plains}}", "villager -0.2 8.5 {VillagerData:{profession:librarian,level:2,type:plains}}", "iron_golem 1.6 10.5", "cat -2.3 3.6", "horse -5.6 10", "creeper -5.4 6.3", "wolf 2.9 3.3");
	private final Stage stage;

	Group(Stage stage) {
		this.stage = stage;
	}

	void run() {
		for (String order : List.of("gamerule minecraft:spawn_mobs false", "gamerule minecraft:advance_time false", "gamerule minecraft:advance_weather false", "babyoil stop", "weather clear", "time set 3000", "gamemode spectator", "tp @s " + X + " " + (Y + 3) + " " + (Z - 8))) {
			stage.say(order);
		}
		stage.ticks(40);
		stage.server(player -> {
			ServerLevel level = player.level();
			level.getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(60)).forEach(Entity::discard);
			return null;
		});
		for (String one : WHO) {
			String[] w = one.split(" ", 4);
			double dx = Double.parseDouble(w[1]), dz = Double.parseDouble(w[2]);
			String more = w.length > 3 ? "," + w[3].substring(1) : "}";
			stage.say("execute positioned " + (X + 0.5 + dx) + " 100 " + (Z + dz) + " positioned over motion_blocking_no_leaves run summon " + w[0] + " ~ ~ ~ {Rotation:[" + Math.round(Math.toDegrees(Math.atan2(dx, -dz)) + 25 * Math.sin(dx * 7)) + "f,0f]" + more);
		}
		Eye eye = new Eye(new Vec3(X + 0.5, Y + 2.1, Z - 1), 0, 7, 0, 62);
		stage.game(() -> {
			Minecraft.getInstance().options.hideGui = true;
			Eye.now = eye;
		});
		Main.land(stage);
		Film film = new Film(stage, "group");
		for (int i = 0; i < 2; i++) {
			film.still("group" + i, eye, 0.5f);
			stage.ticks(3);
		}
		film.end();
	}
}
