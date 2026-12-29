package com.highjump.test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

/**
 * How high each way to jump really goes: the feet of the player above the ground they stood on, in a flat world, with the real keys.
 *
 *   JUMP_MEASURE=all xvfb-run -a ./gradlew runClientGameTest      or a list: JUMP_MEASURE=normal,honey
 */
public class Measure implements FabricClientGameTest {
	private static final double GROUND = -60;

	private final List<String> found = new ArrayList<>();
	private ClientGameTestContext context;
	private TestServerContext server;
	private String only;

	@Override
	public void runTest(ClientGameTestContext context) {
		only = System.getenv("JUMP_MEASURE");
		if (only == null) {
			return;
		}
		this.context = context;
		try (TestSingleplayerContext world = context.worldBuilder().adjustSettings(settings -> settings.setAllowCommands(true)).create()) {
			server = world.getServer();
			run("gamerule spawn_mobs false", "gamerule advance_weather false", "gamerule advance_time false", "time set 6000", "weather clear", "gamemode survival @p",
					"effect give @p saturation infinite 0 true", "effect give @p resistance infinite 4 true");
			context.runOnClient(client -> client.options.renderDistance().set(5));

			if (wants("honey")) {
				reset();
				run("setblock 0 -61 0 honey_block");
				context.waitTicks(10);
				jump("honey", -60 - 1 / 16.0, 30);
			}
			if (wants("normal")) {
				reset();
				jump("normal", GROUND, 30);
			}
			if (wants("leaping")) {
				reset();
				run("effect give @p jump_boost 90 1");
				context.waitTicks(3);
				jump("leaping II", GROUND, 30);
			}
			if (wants("horse")) {
				horse();
			}
			if (wants("piston")) {
				piston(false);
				piston(true);
			}
			if (wants("wind")) {
				for (int late = 0; late < 5; late++) {
					wind(late);
				}
			}
			if (wants("mace")) {
				for (int ledge : new int[] {2, 4, 6}) {
					mace(ledge);
				}
			}
			if (wants("riptide")) {
				riptide();
			}
			if (wants("tnt")) {
				for (int count : new int[] {1, 2, 4}) {
					tnt(count);
				}
			}
			if (wants("elytra")) {
				elytra();
			}
			if (wants("hundred")) {
				for (int count : new int[] {1, 2, 10, 100}) {
					hundred(count);
				}
			}
			System.out.println();
			found.forEach(line -> System.out.println("[height] " + line));
		}
	}

	private boolean wants(String name) {
		return only.equals("all") || Arrays.asList(only.split(",")).contains(name);
	}

	private void run(String... commands) {
		for (String command : commands) {
			server.runCommand(command);
		}
	}

	/** Back to the middle, on flat ground, with nothing in the hands. */
	private void reset() {
		run("ride @p dismount", "kill @e[type=!player]", "clear @p", "effect clear @p jump_boost", "weather clear", "fill -6 -60 -6 6 -40 6 air", "fill -6 -61 -6 6 -61 6 grass_block", "fill -6 -63 -6 6 -62 6 dirt",
				"tp @p 0.5 -60 0.5 0 0");
		context.waitTicks(12);
		run("tp @p 0.5 -60 0.5 0 0");
		context.waitTicks(12);
	}

	private double y() {
		return context.computeOnClient(client -> client.player.getY());
	}

	private double follow(int most) {
		double high = y();
		int down = 0;
		for (int i = 0; i < most; i++) {
			context.waitTick();
			double y = y();
			down = y < high ? down + 1 : 0;
			high = Math.max(high, y);
			if (down > 6) {
				break;
			}
		}
		return high;
	}

	private void note(String name, double from, double high) {
		String line = String.format(Locale.ROOT, "%-34s %8.3f blocks", name, high - from);
		System.out.println("[height] " + line);
		found.add(line);
	}

	private void jump(String name, double from, int most) {
		context.getInput().holdKeyFor(options -> options.keyJump, 2);
		note(name, from, follow(most));
	}

	private void horse() {
		reset();
		run("summon horse 0.5 -60 0.5 {Tags:[\"v\"],Tame:1b,equipment:{saddle:{id:\"minecraft:saddle\"}},attributes:[{id:\"minecraft:jump_strength\",base:1.0}]}");
		context.waitTicks(5);
		run("ride @p mount @e[tag=v,limit=1]");
		context.waitTicks(10);
		double from = context.computeOnClient(client -> client.player.getVehicle().getY());
		context.getInput().holdKeyFor(options -> options.keyJump, 11);
		double high = from;
		for (int i = 0; i < 50; i++) {
			context.waitTick();
			high = Math.max(high, context.computeOnClient(client -> client.player.getVehicle().getY()));
		}
		note("horse, strength 1.0", from, high);
	}

	private void piston(boolean jumps) {
		reset();
		run("setblock 0 -62 0 piston[facing=up]", "setblock 0 -61 0 slime_block");
		context.waitTicks(10);
		if (jumps) {
			context.getInput().holdKey(options -> options.keyJump);
		}
		run("setblock 1 -62 0 redstone_block");
		double high = follow(60);
		context.getInput().releaseKey(options -> options.keyJump);
		note("slime + piston" + (jumps ? ", jumping" : ""), GROUND, high);
	}

	private void wind(int late) {
		reset();
		run("item replace entity @p weapon.mainhand with wind_charge 16", "tp @p 0.5 -60 0.5 0 90");
		context.waitTicks(5);
		context.getInput().holdKey(options -> options.keyJump);
		context.waitTicks(late);
		context.getInput().pressKey(options -> options.keyUse);
		context.waitTick();
		context.getInput().releaseKey(options -> options.keyJump);
		note("wind charge " + late + " ticks after the jump", GROUND, follow(80));
	}

	private void mace(int ledge) {
		reset();
		run("setblock 0 " + (-61 + ledge) + " 0 stone", "tp @p 0.5 " + (-60 + ledge) + " 0.5 0 60", "summon villager 0.5 -60 2.3 {Tags:[\"v\"],NoAI:1b,attributes:[{id:\"minecraft:max_health\",base:1000.0}],Health:1000f}",
				"item replace entity @p weapon.mainhand with mace[enchantments={wind_burst:3}]");
		context.waitTicks(20);
		context.getInput().holdKeyFor(options -> options.keyUp, 6);
		double high = y();
		boolean struck = false;
		for (int i = 0; i < 120; i++) {
			if (!struck) {
				context.runOnClient(client -> {
					var foe = client.level.getEntities(client.player, client.player.getBoundingBox().inflate(6), e -> e instanceof net.minecraft.world.entity.npc.villager.Villager);
					if (!foe.isEmpty()) {
						client.player.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, foe.getFirst().getEyePosition());
					}
				});
				boolean can = context.computeOnClient(client -> client.player.fallDistance > 1.5 && client.hitResult instanceof net.minecraft.world.phys.EntityHitResult);
				if (can) {
					context.getInput().pressKey(options -> options.keyAttack);
					struck = true;
					high = -60;
				}
			}
			context.waitTick();
			if (struck) {
				high = Math.max(high, y());
			}
		}
		note("wind burst III from a ledge of " + ledge + (struck ? "" : " (missed)"), GROUND, high);
	}

	private void riptide() {
		reset();
		run("weather rain", "item replace entity @p weapon.mainhand with trident[enchantments={riptide:3}]", "tp @p 0.5 -60 0.5 0 -90");
		context.waitTicks(140);
		context.getInput().holdKeyFor(options -> options.keyUse, 14);
		note("riptide III, straight up", GROUND, follow(120));
	}

	private void tnt(int count) {
		reset();
		run("fill -6 -61 -6 6 -61 6 obsidian");
		for (int i = 0; i < count; i++) {
			run("summon tnt 0.5 -60 0.5 {fuse:20}");
		}
		context.waitTicks(16);
		context.getInput().holdKeyFor(options -> options.keyJump, 3);
		note("tnt x" + count, GROUND, follow(200));
	}

	private void elytra() {
		reset();
		run("setblock 0 -62 0 piston[facing=up]", "setblock 0 -61 0 slime_block", "item replace entity @p armor.chest with elytra", "item replace entity @p weapon.mainhand with firework_rocket[fireworks={flight_duration:3}] 64",
				"tp @p 0.5 -60 0.5 0 -90");
		context.waitTicks(10);
		run("setblock 1 -62 0 redstone_block");
		context.waitTicks(8);
		context.getInput().holdKeyFor(options -> options.keyJump, 2);
		context.waitTick();
		context.getInput().pressKey(options -> options.keyUse);
		context.waitTicks(2);
		boolean flies = context.computeOnClient(client -> client.player.isFallFlying());
		note("elytra, one rocket (flying: " + flies + ")", GROUND, follow(400));
	}

	private void hundred(int count) {
		reset();
		run("fill -6 -61 -6 6 -61 6 obsidian");
		context.waitTicks(5);
		server.runOnServer(s -> {
			var level = s.overworld();
			for (int i = 0; i < count; i++) {
				var charge = new net.minecraft.world.entity.projectile.hurtingprojectile.windcharge.WindCharge(level, 0.5, -59.6, 0.5, new net.minecraft.world.phys.Vec3(0, -1, 0));
				level.addFreshEntity(charge);
			}
		});
		note("wind charge x" + count, GROUND, follow(1200));
	}
}
