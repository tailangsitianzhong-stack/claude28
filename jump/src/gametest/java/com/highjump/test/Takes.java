package com.highjump.test;

import com.highjump.client.Shot;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.hurtingprojectile.windcharge.WindCharge;
import net.minecraft.world.phys.Vec3;

/**
 * All the takes. The player really jumps, with the keys and by the rules of the game; only the camera is told where to go, and the villager
 * is helped along a little when he is hit.
 *
 *   JUMP_FILM=folder [JUMP_TAKES=honey,normal] [JUMP_WIDE=540] [JUMP_EVERY=6]
 */
public class Takes implements FabricClientGameTest {
	private static final String VILLAGER = "{Tags:[\"stage\",\"victim\"],Silent:0b,PersistenceRequired:1b,VillagerData:{profession:\"minecraft:farmer\",level:2,type:\"minecraft:plains\"},"
			+ "attributes:[{id:\"minecraft:movement_speed\",base:0.0},{id:\"minecraft:max_health\",base:1000.0}],Health:1000f,Rotation:[%sf,0f]}";

	private ClientGameTestContext context;
	private TestServerContext server;
	private Path folder;

	@Override
	public void runTest(ClientGameTestContext context) {
		if (System.getenv("JUMP_FILM") == null) {
			return;
		}
		this.context = context;
		folder = Path.of(System.getenv("JUMP_FILM"));
		Map<String, Runnable> takes = new LinkedHashMap<>();
		takes.put("honey", this::honey);
		takes.put("normal", this::normal);
		takes.put("leaping", this::leaping);
		takes.put("horse", this::horse);
		takes.put("piston", this::piston);
		takes.put("wind", this::wind);
		takes.put("mace", this::mace);
		takes.put("riptide", this::riptide);
		takes.put("tnt", this::tnt);
		takes.put("elytra", this::elytra);
		takes.put("hundred", this::hundred);
		takes.put("last", this::last);
		String only = System.getenv("JUMP_TAKES");
		context.getInput().resizeWindow(Film.WIDTH, Film.HEIGHT);
		try (TestSingleplayerContext world = Worlds.real(context, Stage.SEED)) {
			server = world.getServer();
			run("gamemode survival @p", "gamerule spawn_mobs false", "gamerule advance_time false", "gamerule advance_weather false", "gamerule block_drops false", "gamerule send_command_feedback false",
					"time set 3000", "weather clear", "effect give @p saturation infinite 0 true", "effect give @p resistance infinite 4 true", "tp @p " + Stage.at(0, 0, 0) + " -70 0");
			context.runOnClient(client -> {
				client.options.hideGui = true;
				client.options.renderDistance().set(12);
				client.options.cloudStatus().set(CloudStatus.FANCY);
				client.options.gamma().set(0.6);
				client.options.broadcastOptions();
				steve(client);
			});
			context.waitTicks(40);
			Stage.clean(server);
			Stage.post(server);
			context.waitTicks(20);
			for (var take : takes.entrySet()) {
				if (only == null || List.of(only.split(",")).contains(take.getKey())) {
					Stage.clean(server);
					take.getValue().run();
				}
			}
		}
	}

	private void run(String... commands) {
		for (String command : commands) {
			server.runCommand(command);
		}
	}

	/** On the spot, looking there: 0 is straight to the camera, + to its right. */
	private void stand(double b, float turned, float pitch) {
		run("tp @p " + Stage.at(0, b, 0) + " " + (-90 - turned) + " " + pitch);
		context.waitTicks(14);
		run("tp @p " + Stage.at(0, b, 0) + " " + (-90 - turned) + " " + pitch);
		context.waitTicks(4);
	}

	private void jumps(int ticks) {
		context.getInput().holdKeyFor(options -> options.keyJump, ticks);
	}

	private Film film(String name, Film.Look look) {
		return new Film(context, folder.resolve(name), look);
	}

	/**
	 * Stands before the platform, turned a little to one side (degrees, + is to the right) and going round slowly; goes up as soon as the
	 * player does, and never lets them out of the picture.
	 */
	private static Film.Look follow(double far, double a, double high, double slack, double side) {
		double[] up = {Double.NaN};
		return (step, seconds, me) -> {
			double wants = Math.max(0, me.y - slack);
			up[0] = Double.isNaN(up[0]) ? wants : up[0];
			up[0] += (wants - up[0]) * (1 - Math.exp(-step * 14));
			up[0] = Math.clamp(up[0], wants - 0.25, wants + 1.0);
			// a slow push in, so that no picture stands still
			double near = far - Math.min(0.5, seconds * 0.14);
			double turn = Math.toRadians(side - Math.signum(side) * seconds * 5);
			return Shot.of(Stage.point(a + near * Math.sin(turn), high + up[0], near * Math.cos(turn)), Stage.point(a, high - 0.2 + up[0], 0), 50);
		};
	}

	private void honey() {
		run("setblock " + Stage.block(0, -1, 0) + " honey_block");
		stand(-1 / 16.0, 25, 0);
		Film film = film("honey", follow(4.7, -0.5, 1.45, 9, 20));
		film.floor = -1 / 16.0;
		film.roll(9);
		jumps(2);
		film.roll(15);
		jumps(2);
		film.roll(15);
		jumps(2);
		film.roll(17);
		film.end();
	}

	private void normal() {
		stand(0, 25, 0);
		Film film = film("normal", follow(4.9, -0.5, 1.6, 9, -20));
		film.roll(9);
		jumps(2);
		film.roll(33);
		film.end();
	}

	private void leaping() {
		run("item replace entity @p weapon.mainhand with potion[potion_contents={potion:\"minecraft:strong_leaping\"}]");
		stand(0, 25, 0);
		context.getInput().holdKey(options -> options.keyUse);
		context.waitTicks(16);
		Film film = film("leaping", follow(5.0, -0.5, 1.5, 0.6, 22));
		film.roll(24);
		context.getInput().releaseKey(options -> options.keyUse);
		film.roll(5);
		jumps(2);
		film.roll(30);
		film.end();
	}

	private void horse() {
		stand(0, 40, 0);
		run("summon horse " + Stage.at(0, 0, 0) + " {Tags:[\"stage\",\"horse\"],Tame:1b,Variant:0,Rotation:[-130f,0f],equipment:{saddle:{id:\"minecraft:saddle\"}},attributes:[{id:\"minecraft:jump_strength\",base:1.0}]}");
		context.waitTicks(6);
		run("ride @p mount @e[tag=horse,limit=1]");
		context.waitTicks(16);
		Film film = film("horse", follow(6.6, -0.3, 1.8, 0.5, -24));
		film.roll(4);
		jumps(11);
		film.roll(48);
		film.end();
	}

	/** A piston under a slime block, open to the front so that it can be seen. */
	private void launcher() {
		Stage.fill(server, 0, -2, 1, 0, -1, 1, "air");
		run("setblock " + Stage.block(0, -2, 0) + " piston[facing=up]", "setblock " + Stage.block(0, -1, 0) + " slime_block");
	}

	private void push() {
		run("setblock " + Stage.block(0, -2, -1) + " redstone_block");
	}

	private void piston() {
		launcher();
		stand(0, 25, 0);
		Film film = film("piston", follow(6.2, -0.4, 1.0, 0.1, 18));
		film.roll(12);
		push();
		film.roll(46);
		film.end();
	}

	private void wind() {
		run("item replace entity @p weapon.mainhand with wind_charge 16");
		stand(0, 25, 90);
		Film film = film("wind", follow(5.6, -0.4, 1.5, 0.5, -22));
		film.roll(10);
		context.getInput().holdKey(options -> options.keyJump);
		context.getInput().pressKey(options -> options.keyUse);
		film.roll(1);
		context.getInput().releaseKey(options -> options.keyJump);
		looksUp(film, 90, 0, 8);
		film.roll(37);
		film.end();
	}

	private Entity victim(net.minecraft.server.MinecraftServer s) {
		for (Entity entity : s.overworld().getAllEntities()) {
			if (entity.entityTags().contains("victim")) {
				return entity;
			}
		}
		throw new AssertionError("no villager");
	}

	/** Away with him: to the right, up and towards the camera, blocks a tick. */
	private void flies(double a, double b, double c) {
		server.runOnServer(s -> {
			Entity victim = victim(s);
			victim.setDeltaMovement(c, b, -a);
			victim.hurtMarked = true;
			victim.needsSync = true;
		});
	}

	private void looksUp(Film film, float from, float to, int ticks) {
		for (int i = 1; i <= ticks; i++) {
			float pitch = from + (to - from) * Shot.smooth(0, ticks, i);
			context.runOnClient(client -> client.player.setXRot(pitch));
			film.roll(1);
		}
	}

	private void mace() {
		Stage.fill(server, 1, 0, 0, 1, 3, 0, "stone_bricks");
		run("item replace entity @p weapon.mainhand with mace[enchantments={wind_burst:3}]", "summon villager " + Stage.at(-0.8, 0, 0) + " " + VILLAGER.formatted("-90"));
		run("tp @p " + Stage.at(1, 4, 0) + " 0 50");
		context.waitTicks(20);
		Film film = film("mace", follow(8.2, 0, 2.5, 3.0, 14));
		film.roll(12);
		context.getInput().holdKeyFor(options -> options.keyUp, 6);
		boolean struck = false;
		for (int i = 0; i < 87; i++) {
			if (!struck) {
				boolean can = context.computeOnClient(client -> {
					var foe = client.level.getEntities(client.player, client.player.getBoundingBox().inflate(6), e -> e instanceof net.minecraft.world.entity.npc.villager.Villager);
					if (!foe.isEmpty()) {
						client.player.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, foe.getFirst().getEyePosition());
					}
					return client.player.fallDistance > 1.5 && client.hitResult instanceof net.minecraft.world.phys.EntityHitResult;
				});
				if (can) {
					context.getInput().pressKey(options -> options.keyAttack);
					film.roll(1);
					film.counts();
					flies(0.12, 0.75, 0.95);
					struck = true;
					looksUp(film, 50, -15, 8);
					continue;
				}
			}
			film.roll(1);
		}
		film.end();
	}

	private void riptide() {
		run("weather rain", "item replace entity @p weapon.mainhand with trident[enchantments={riptide:3}]");
		stand(0, 25, 0);
		context.waitTicks(110);
		Film film = film("riptide", follow(6.0, -0.4, 1.5, 0.5, -24));
		// looks up while it is drawn back
		context.getInput().holdKey(options -> options.keyUse);
		for (int i = 0; i < 15; i++) {
			float pitch = -90 * Shot.smooth(0, 11, i);
			context.runOnClient(client -> client.player.setXRot(pitch));
			film.roll(1);
		}
		context.getInput().releaseKey(options -> options.keyUse);
		film.roll(65);
		film.end();
		run("weather clear");
		context.waitTicks(110);
	}

	private void tnt() {
		stand(0, 25, 0);
		run("summon villager " + Stage.at(1.85, 0, 0.1) + " " + VILLAGER.formatted("-60"), "attribute @p knockback_resistance base set 1");
		context.waitTicks(10);
		Film film = film("tnt", follow(6.6, 0, 1.7, 0.6, 14));
		film.roll(4);
		server.runOnServer(s -> { // all in the same moment, or one blows the others away
			for (int i = 0; i < 6; i++) {
				Vec3 p = Stage.point(i % 3 - 1, 0, i < 3 ? -0.5 : 0.5);
				var tnt = new net.minecraft.world.entity.item.PrimedTnt(s.overworld(), p.x, p.y, p.z, null);
				tnt.setDeltaMovement(Vec3.ZERO);
				tnt.setFuse(80);
				tnt.addTag("stage");
				s.overworld().addFreshEntity(tnt);
			}
		});
		run("playsound entity.tnt.primed block @a " + Stage.at(0, 0, 0));
		for (int i = 0; i < 32; i++) {
			if (i == 24) { // white and swollen, as before any other bang
				server.runOnServer(s -> tnt(s).forEach(tnt -> tnt.setFuse(8)));
			}
			if (i == 28) {
				jumps(2);
			}
			if (i == 31) {
				server.runOnServer(s -> {
					var all = tnt(s);
					all.forEach(Entity::discard);
					all.forEach(tnt -> s.overworld().explode(tnt, tnt.getX(), tnt.getY(0.0625), tnt.getZ(), 4, net.minecraft.world.level.Level.ExplosionInteraction.TNT));
				});
				film.mark("boom");
				flies(0.10, 0.85, 0.95);
				film.after = client -> client.player.setDeltaMovement(0, client.player.getDeltaMovement().y, 0); // straight up, next to the post
			}
			film.roll(1);
		}
		film.roll(76);
		film.end();
		run("attribute @p knockback_resistance base set 0");
	}

	private static List<net.minecraft.world.entity.item.PrimedTnt> tnt(net.minecraft.server.MinecraftServer s) {
		List<net.minecraft.world.entity.item.PrimedTnt> found = new ArrayList<>();
		for (Entity entity : s.overworld().getAllEntities()) {
			if (entity instanceof net.minecraft.world.entity.item.PrimedTnt tnt) {
				found.add(tnt);
			}
		}
		return found;
	}

	private void elytra() {
		launcher();
		run("item replace entity @p armor.chest with elytra", "item replace entity @p weapon.mainhand with firework_rocket[fireworks={flight_duration:3}] 64");
		stand(0, 25, -90);
		Film film = film("elytra", follow(6.4, -0.4, 1.0, 0.1, -20));
		film.roll(10);
		push();
		film.roll(8);
		jumps(2);
		film.roll(3);
		context.getInput().pressKey(options -> options.keyUse);
		film.roll(95);
		film.end();
	}

	private void hundred() {
		run("time set 3000", "effect give @p night_vision 120 0 true");
		stand(0, 10, 0);
		run("summon villager " + Stage.at(1.1, 0, 0.1) + " " + VILLAGER.formatted("-80"));
		List<Vec3> around = new ArrayList<>();
		for (int i = 0; i < 100; i++) { // evenly over the upper part of a ball
			double high = 1 - (i + 0.5) / 100 * 1.15;
			double turned = i * Math.PI * (3 - Math.sqrt(5));
			double flat = Math.sqrt(1 - high * high);
			around.add(new Vec3(flat * Math.cos(turned), high, flat * Math.sin(turned)));
		}
		int[] ids = server.computeOnServer(s -> {
			int[] made = new int[100];
			for (int i = 0; i < 100; i++) {
				Vec3 p = ball(around.get(i), 2.5, 0);
				WindCharge charge = new WindCharge(s.overworld(), p.x, p.y, p.z, Vec3.ZERO);
				charge.addTag("stage");
				s.overworld().addFreshEntity(charge);
				made[i] = charge.getId();
			}
			return made;
		});
		context.waitTicks(4);
		Vec3[] eye = {null};
		Film film = film("hundred", (step, seconds, me) -> Shot.of(Stage.point(0.3 - 1.5 + seconds * 0.5, 2.0, 8.0 - Math.min(1.8, seconds * 0.6)), Stage.point(0.3, 1.7, 0), 50));
		for (int t = 0; t < 58; t++) { // round and round, and at last all at once to the feet
			double wide = 2.5 - 1.5 * Shot.smooth(42, 57, t);
			double turned = t * 0.03 + 3.5 * Math.pow(t / 58.0, 3);
			place(ids, around, wide, turned);
			film.roll(1);
		}
		film.slow = 6;
		film.mark("boom");
		server.runOnServer(s -> {
			for (int id : ids) {
				Entity charge = s.overworld().getEntity(id);
				if (charge != null) {
					Vec3 p = Stage.point(0, 0.4, 0);
					charge.setPos(p);
					charge.setDeltaMovement(0, -1, 0);
				}
			}
		});
		film.roll(1);
		flies(0, 30, 0); // he goes with him
		film.roll(4);
		run("playsound entity.villager.hurt neutral @a " + Stage.at(0, 2, 4) + " 2 1");
		film.slow = 3;
		// what is left behind, and then after them
		film.look = (step, seconds, me) -> {
			float up = Shot.smooth(0.15, 1.0, (eye[0] == null ? 0 : seconds - eye[0].x));
			eye[0] = eye[0] == null ? new Vec3(seconds, 0, 0) : eye[0];
			return Shot.of(Stage.point(0.25, 2.0, 6.2), Stage.point(0.25, 1.7 + 20 * up, 0), 50 + 14 * up);
		};
		film.roll(20);
		context.runOnClient(client -> client.player.setXRot(-20));
		film.mark("sky");
		// beside them, out of the day into the night
		eye[0] = null;
		film.slow = 2;
		int victim = server.computeOnServer(s -> victim(s).getId());
		film.after = client -> {
			Entity him = client.level.getEntity(victim);
			if (him != null) {
				var me = client.player;
				him.setPos(me.position().add(0.6, 0.5, -1.9));
				him.xo = him.xOld = me.xo + 0.6;
				him.yo = him.yOld = me.yo + 0.5;
				him.zo = him.zOld = me.zo - 1.9;
			}
		};
		film.look = (step, seconds, me) -> {
			eye[0] = eye[0] == null ? new Vec3(seconds, 0, 0) : eye[0];
			double t = seconds - eye[0].x;
			double turn = 0.35 + (Math.PI - 0.5) * Shot.smooth(0, 4.6, t);
			Vec3 at = Stage.point(me.x + 0.95, me.y + 1.1, me.z + 0.3);
			// at last from below, with the moon behind them
			return Shot.of(at.add(5.6 * Math.cos(turn), 0.4 - 3.2 * Shot.smooth(1.5, 4.6, t), 5.6 * Math.sin(turn)), at, 55);
		};
		double top = -1;
		int over = 0;
		for (int i = 0; i < 400; i++) {
			run("time set " + (int) (3000 + 11900 * Shot.smooth(0, 95, i)));
			if (i == 12 || i == 60) {
				run("execute as @p at @s run playsound entity.villager.hurt neutral @a ~ ~ ~ 2 1");
			}
			beside();
			film.roll(1);
			double y = context.computeOnClient(client -> client.player.getY());
			if (y < top && ++over > 45) { // hangs there for a moment
				break;
			}
			top = Math.max(top, y);
		}
		film.end();
		run("time set 3000", "effect clear @p night_vision", "tp @p " + Stage.at(0, 0, 0));
		context.waitTicks(20);
	}

	/** He was just as light; keeps him next to the player on the way up, or he would soon be out of the picture. */
	private void beside() {
		server.runOnServer(s -> {
			var player = s.getPlayerList().getPlayers().getFirst();
			Entity victim = victim(s);
			victim.setPos(player.getX() + 0.6, player.getY() + 0.5, player.getZ() - 1.9);
			victim.setDeltaMovement(Vec3.ZERO);
		});
	}

	private static Vec3 ball(Vec3 at, double wide, double turned) {
		double cos = Math.cos(turned);
		double sin = Math.sin(turned);
		return Stage.point((at.x * cos - at.z * sin) * wide + 0.3, 0.75 + Math.max(-0.35, at.y * wide), (at.x * sin + at.z * cos) * wide);
	}

	/** Both on the server and here, as the server tells of them only every now and then. */
	private void place(int[] ids, List<Vec3> around, double wide, double turned) {
		server.runOnServer(s -> {
			for (int i = 0; i < ids.length; i++) {
				Entity charge = s.overworld().getEntity(ids[i]);
				if (charge != null) {
					charge.setPos(ball(around.get(i), wide, turned));
					charge.setDeltaMovement(Vec3.ZERO);
				}
			}
		});
		context.runOnClient(client -> {
			for (int i = 0; i < ids.length; i++) {
				Entity charge = client.level.getEntity(ids[i]);
				if (charge != null) {
					charge.setPos(ball(around.get(i), wide, turned));
					charge.setDeltaMovement(Vec3.ZERO);
				}
			}
		});
	}

	/** The villager alone, safe at last. */
	private void last() {
		run("tp @p " + Stage.at(0, 0, -5.4) + " 90 0", "summon villager " + Stage.at(-0.2, 0, 0) + " " + VILLAGER.formatted("-90"), "effect give @p invisibility 20 0 true");
		context.waitTicks(20);
		Film film = film("last", (step, seconds, me) -> Shot.of(Stage.point(-0.6, 1.7, 7.2 - seconds * 0.5), Stage.point(-0.6, 1.5, 0), 50));
		film.roll(22);
		run("playsound entity.villager.yes neutral @a " + Stage.at(0, 1, 2) + " 1 1");
		film.roll(22);
		server.runOnServer(s -> {
			Vec3 p = Stage.point(-0.2, 5.2, 0);
			WindCharge charge = new WindCharge(s.overworld(), p.x, p.y, p.z, new Vec3(0, -0.4, 0));
			charge.addTag("stage");
			s.overworld().addFreshEntity(charge);
			charge.setDeltaMovement(0, -0.35, 0);
		});
		boolean hit = false;
		for (int i = 0; i < 34; i++) {
			film.roll(1);
			if (!hit && server.computeOnServer(s -> {
				for (Entity entity : s.overworld().getAllEntities()) {
					if (entity instanceof WindCharge) {
						return false;
					}
				}
				return true;
			})) {
				hit = true;
				film.mark("boom");
				flies(0.02, 1.2, 0.75);
				run("playsound entity.villager.hurt neutral @a " + Stage.at(0, 1, 2) + " 1.5 1");
			}
		}
		film.end();
		run("effect clear @p invisibility");
	}

	/** Whoever plays looks like Steve. */
	private static void steve(Minecraft client) {
		try {
			var all = net.minecraft.client.resources.DefaultPlayerSkin.class.getDeclaredField("DEFAULT_SKINS");
			all.setAccessible(true);
			for (var skin : (net.minecraft.world.entity.player.PlayerSkin[]) all.get(null)) {
				if (skin.body().texturePath().getPath().endsWith("wide/steve.png")) {
					var info = client.getConnection().getPlayerInfo(client.player.getUUID());
					var looks = info.getClass().getDeclaredField("skinLookup");
					looks.setAccessible(true);
					looks.set(info, (java.util.function.Supplier<?>) () -> skin);
				}
			}
		} catch (ReflectiveOperationException e) {
			throw new AssertionError(e);
		}
	}
}
