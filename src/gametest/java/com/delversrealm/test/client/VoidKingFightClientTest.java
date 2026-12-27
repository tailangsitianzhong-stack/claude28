package com.delversrealm.test.client;

import static com.delversrealm.test.client.AbyssClientTest.kingdom;
import static com.delversrealm.test.client.DungeonClientTest.companions;
import static com.delversrealm.test.client.DungeonClientTest.player;
import static com.delversrealm.test.client.HollowClientTest.giant;
import static com.delversrealm.test.client.HollowClientTest.titan;

import com.delversrealm.client.DelversRealmClient;
import com.delversrealm.client.SkyView;
import com.delversrealm.dungeon.DungeonRun;
import com.delversrealm.enemy.DungeonMonster;
import com.delversrealm.item.ArmorSet;
import com.delversrealm.item.Infusion;
import com.delversrealm.item.ModItems;
import com.delversrealm.ruins.AbyssSites;
import com.mojang.blaze3d.platform.NativeImage;
import java.io.BufferedOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.function.Function;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Options;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.equipment.ArmorType;

/**
 * "fight": the whole fight against the Void King as a player in survival has it, with the keys of a player; see {@link Fighter}. Only by name.
 * DR_FIGHT_FROM=titan or lord begins there, to try that part of it; DR_FILM_OUT films it out of the eyes of the player.
 */
public class VoidKingFightClientTest implements FabricClientGameTest {
	private float yaw;
	private float pitch;
	private float yawBefore;
	private float pitchBefore;
	private final java.util.Set<String> held = new java.util.HashSet<>();

	@Override
	public void runTest(ClientGameTestContext context) {
		if (!"fight".equals(System.getenv("DR_CLIENT_TEST"))) {
			return;
		}
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			TestServerContext server = world.getServer();
			for (String cmd : new String[] {"gamerule spawn_mobs false", "difficulty normal", "gamemode creative @p"}) {
				server.runCommand(cmd);
			}
			context.getInput().resizeWindow(Film.number("DR_FILM_WIDTH", 1280), Film.number("DR_FILM_WIDTH", 1280) * 9 / 16);
			context.runOnClient(client -> {
				client.options.languageCode = "ja_jp";
				client.getLanguageManager().setSelected("ja_jp");
				client.options.fov().set(88);
				client.reloadResourcePacks();
			});
			context.waitTicks(20);
			context.waitFor(client -> client.getOverlay() == null, 2400);
			AbyssSites.Site site = server.computeOnServer(s -> AbyssSites.castle(kingdom(s), 0, 0));
			HollowClientTest.key(context, server, site.altar(), site.facing());
			server.runOnServer(s -> {
				companions(player(s).level()).forEach(Entity::discard);
				gear(player(s));
			});
			context.waitTicks(40);
			fight(context, server);
		}
	}

	private static ItemStack full(ItemStack stack) {
		while (!Infusion.isFull(stack) && Infusion.pour(stack)) {
			// one more shard
		}
		return stack;
	}

	/** All there is to be had in survival, and nothing else. */
	private static void gear(ServerPlayer p) {
		p.getInventory().clearContent();
		p.setItemSlot(EquipmentSlot.HEAD, full(new ItemStack(ArmorSet.WITHERED_KING.get(ArmorType.HELMET))));
		p.setItemSlot(EquipmentSlot.CHEST, full(new ItemStack(ArmorSet.WITHERED_KING.get(ArmorType.CHESTPLATE))));
		p.setItemSlot(EquipmentSlot.LEGS, full(new ItemStack(ArmorSet.WITHERED_KING.get(ArmorType.LEGGINGS))));
		p.setItemSlot(EquipmentSlot.FEET, full(new ItemStack(ArmorSet.WITHERED_KING.get(ArmorType.BOOTS))));
		p.getInventory().setItem(Fighter.AXE, full(new ItemStack(ModItems.WITHERED_KING_AXE)));
		p.getInventory().setItem(Fighter.TWIN, full(new ItemStack(ModItems.SAND_KING_TWINBLADES)));
		for (int i = Fighter.POTIONS; i <= Fighter.POTIONS_TO; i++) {
			p.getInventory().setItem(i, PotionContents.createItemStack(Items.SPLASH_POTION, Potions.STRONG_HEALING));
		}
		p.getInventory().setItem(Fighter.APPLE, new ItemStack(Items.GOLDEN_APPLE, 8));
		p.getInventory().setItem(Fighter.FOOD, new ItemStack(Items.GOLDEN_CARROT, 32));
		p.getInventory().setSelectedSlot(Fighter.AXE);
	}

	private void key(ClientGameTestContext context, String name, Function<Options, KeyMapping> key, boolean down) {
		if (down && held.add(name)) {
			context.getInput().holdKey(key);
		} else if (!down && held.remove(name)) {
			context.getInput().releaseKey(key);
		}
	}

	private static float step(double to, double from, double most) {
		double d = to - from;
		return (float) Math.clamp(d * 0.45, -most, most);
	}

	private void fight(ClientGameTestContext context, TestServerContext server) {
		String from = System.getenv("DR_FIGHT_FROM");
		boolean skipGiant = "beam".equals(from) || "titan".equals(from) || "lord".equals(from);
		boolean skipTitan = "lord".equals(from);
		String out = System.getenv("DR_FILM_OUT");
		Fighter fighter = new Fighter();
		context.runOnClient(client -> {
			client.options.hideGui = false;
			client.options.setCameraType(CameraType.FIRST_PERSON);
			client.getTutorial().stop();
			client.getToastManager().clear();
			yaw = client.player.getYRot();
			pitch = client.player.getXRot();
		});
		HollowClientTest.go(context, server);
		context.runOnClient(client -> {
			yaw = yawBefore = client.player.getYRot();
			pitch = pitchBefore = client.player.getXRot();
		});
		Camera camera = out == null ? null : new Camera(context, Path.of(out));
		String[] last = {""};
		float[] health = {0.0f};
		float[] taken = {0.0f, 0.0f};
		int after = -1;
		String end = "time is up";
		for (int tick = 0; tick < 20 * 60 * 25; tick++) {
			if (skipGiant || skipTitan) {
				server.runOnServer(s -> {
					if (skipGiant && giant(s) != null && !giant(s).isEmerging() && !giant(s).isSpent()) {
						giant(s).setHealth(1.0f);
					}
					if ("beam".equals(from) && titan(s) != null && !titan(s).isRising() && titan(s).getHealth() > 600.0f) {
						titan(s).setHealth(590.0f);
					}
					if (skipTitan && titan(s) != null && !titan(s).isRising() && !titan(s).isSpent()) {
						titan(s).setHealth(1.0f);
					}
				});
			}
			Fighter.Me me = context.computeOnClient(client -> {
				yaw = client.player.getYRot(); // the mod itself turns the player while the king stares
				pitch = client.player.getXRot();
				return new Fighter.Me(client.player.position(), client.player.getDeltaMovement(), client.player.onGround(), yaw, pitch, client.player.getInventory().getSelectedSlot(), SkyView.isUp() ? SkyView.yaw(1.0f) : Float.NaN);
			});
			int now = tick;
			Fighter.Order order = server.computeOnServer(s -> {
				Fighter.Order o = fighter.decide(s, me);
				DungeonMonster boss = boss(s);
				String does = boss == null || !boss.busy() ? "" : boss.shownAction() + "";
				if (!does.equals(last[0])) {
					last[0] = does;
					System.out.printf(Locale.ROOT, "[fight] %5d > %s %.0f %.1f%n", now, does, boss == null ? 0.0f : boss.getHealth(), player(s).getHealth());
				}
				String told = tell(s, o, health, taken);
				if (told != null) {
					System.out.printf(Locale.ROOT, "[fight] %5d %s%n", now, told);
				} else if (now % 100 == 0) {
					System.out.printf(Locale.ROOT, "[fight] %5d . %s%n", now, state(s, o));
				}
				return o;
			});
			obey(context, order);
			context.waitTick();
			if (camera != null) {
				camera.tick(context, yawBefore, pitchBefore, yaw, pitch);
			}
			boolean dead = server.computeOnServer(s -> !player(s).isAlive());
			boolean won = after < 0 && !dead && server.computeOnServer(s -> player(s).getInventory().contains(stack -> stack.is(ModItems.THOUSAND_EYE_KEY)));
			if (dead && after < 0) {
				end = "lost";
				after = tick + 30;
			} else if (won) {
				end = "won";
				after = tick + 160;
			}
			if (after >= 0 && tick >= after) {
				break;
			}
		}
		if (camera != null) {
			if ("won".equals(end)) { // what one has got for it
				obey(context, still());
				context.getInput().pressKey(options -> options.keyInventory);
				for (int i = 0; i < 70; i++) {
					context.waitTick();
					camera.tick(context, yaw, pitch, yaw, pitch);
				}
				context.setScreen(() -> null);
			}
			camera.close(context);
		}
		String how = end;
		server.runOnServer(s -> System.out.printf(Locale.ROOT, "[fight] END %s: %.1f taken in all, %d healing left%n", how, taken[0], (int) DungeonRun.healingLeft(player(s))));
		for (String name : java.util.List.copyOf(held)) {
			held.remove(name);
		}
	}

	private Fighter.Order still() {
		return new Fighter.Order(Double.NaN, false, false, yaw, pitch, false, 0, false, false, false, Fighter.TWIN, "still");
	}

	private static DungeonMonster boss(MinecraftServer s) {
		DungeonMonster boss = giant(s);
		boss = boss == null ? titan(s) : boss;
		return boss == null ? VoidLordClientTest.lord(s) : boss;
	}

	private static String state(MinecraftServer s, Fighter.Order o) {
		DungeonMonster boss = boss(s);
		ServerPlayer p = player(s);
		var at = p.position().subtract(HollowClientTest.hollow(s).point(0.0, 0.0, 0.0));
		return String.format(Locale.ROOT, "me %.1f+%.0f/%.0f heal %.0f food %d at %.1f %.1f %.1f | %s %.0f %s %d | %s", p.getHealth(), p.getAbsorptionAmount(), p.getMaxHealth(), DungeonRun.healingLeft(p), p.getFoodData().getFoodLevel(),
				at.x, at.y, at.z, boss == null ? "-" : boss.getClass().getSimpleName(), boss == null ? 0.0f : boss.getHealth(), boss == null || boss.shownAction() == null || !boss.busy() ? "rest" : boss.shownAction(), boss == null ? 0 : boss.actionTicks(), o.why() + String.format(Locale.ROOT, " way %.0f%s yaw %.0f", o.way(), o.sprint() ? "+" : "", o.yaw()));
	}

	private static String tell(MinecraftServer s, Fighter.Order o, float[] health, float[] taken) {
		ServerPlayer p = player(s);
		float now = p.getHealth() + p.getAbsorptionAmount();
		float lost = health[0] - now;
		health[0] = now;
		if (lost > 0.3f) {
			taken[0] += lost;
			var source = p.getLastDamageSource();
			return String.format(Locale.ROOT, "HIT -%.1f by %s: %s", lost, source == null ? "?" : source.getMsgId(), state(s, o));
		}
		return null;
	}

	private void obey(ClientGameTestContext context, Fighter.Order order) {
		yawBefore = yaw;
		pitchBefore = pitch;
		double turn = Mth.wrapDegrees(order.yaw() - yaw);
		yaw += step(turn, 0.0, 26.0);
		pitch = Math.clamp(pitch + step(order.pitch(), pitch, 26.0), -89.0f, 89.0f);
		context.runOnClient(client -> {
			client.player.setYRot(yaw);
			client.player.setXRot(pitch);
		});
		float seen = context.computeOnClient(client -> SkyView.isUp() ? SkyView.yaw(1.0f) : yaw);
		boolean moves = !Double.isNaN(order.way());
		int eighth = moves ? Math.floorMod(Math.round((float) Mth.wrapDegrees(order.way() - seen) / 45.0f), 8) : -1;
		key(context, "up", o -> o.keyUp, eighth == 0 || eighth == 1 || eighth == 7);
		key(context, "down", o -> o.keyDown, eighth == 3 || eighth == 4 || eighth == 5);
		key(context, "right", o -> o.keyRight, eighth == 1 || eighth == 2 || eighth == 3);
		key(context, "left", o -> o.keyLeft, eighth == 5 || eighth == 6 || eighth == 7);
		key(context, "sprint", o -> o.keySprint, order.sprint() && !order.hold());
		key(context, "jump", o -> o.keyJump, order.jump());
		key(context, "shift", o -> o.keyShift, order.sneak());
		int slot = context.computeOnClient(client -> client.player.getInventory().getSelectedSlot());
		if (slot != order.slot()) {
			key(context, "attack", o -> o.keyAttack, false);
			key(context, "use", o -> o.keyUse, false);
			context.getInput().pressKey(o -> o.keyHotbarSlots[order.slot()]);
			return;
		}
		key(context, "attack", o -> o.keyAttack, order.attack());
		key(context, "use", o -> o.keyUse, order.hold());
		if (order.use()) {
			context.getInput().pressKey(o -> o.keyUse);
		}
		if (order.press() == Fighter.SKILL) {
			context.getInput().pressKey(DelversRealmClient.WEAPON_SKILL);
		} else if (order.press() == Fighter.SECOND) {
			context.getInput().pressKey(DelversRealmClient.WEAPON_SECOND);
		} else if (order.press() == Fighter.THIRD) {
			context.getInput().pressKey(DelversRealmClient.WEAPON_THIRD);
		}
	}

	/** Films what the player sees, with everything on the screen, straight into a film. */
	private static final class Camera {
		private final Path folder;
		private final Process coder;
		private final OutputStream film;
		private final Deque<CompletableFuture<NativeImage>> coming = new ArrayDeque<>();
		private final Film.Ear ear = new Film.Ear();
		private long pictures;
		private long ticks;
		private byte[] bytes;

		Camera(ClientGameTestContext context, Path folder) {
			this.folder = folder;
			folder.toFile().mkdirs();
			int[] size = context.computeOnClient(client -> new int[] {client.getWindow().getWidth(), client.getWindow().getHeight()});
			try {
				coder = new ProcessBuilder("ffmpeg", "-y", "-loglevel", "error", "-f", "rawvideo", "-pix_fmt", "rgba", "-s", size[0] + "x" + size[1], "-r", String.valueOf(Film.FPS), "-i", "-",
						"-c:v", "libx264", "-preset", "veryfast", "-crf", "17", "-pix_fmt", "yuv420p", folder.resolve("film.mkv").toString()).redirectErrorStream(true).redirectOutput(folder.resolve("ffmpeg.log").toFile()).start();
			} catch (IOException e) {
				throw new UncheckedIOException(e);
			}
			film = new BufferedOutputStream(coder.getOutputStream(), 1 << 20);
			context.runOnClient(client -> client.getSoundManager().addListener(ear));
			System.out.println("[fight] films " + size[0] + "x" + size[1]);
		}

		/** The pictures between the tick before and this one. */
		void tick(ClientGameTestContext context, float yawFrom, float pitchFrom, float yaw, float pitch) {
			ticks++;
			ear.now = ticks / 20.0;
			while (pictures * 20.0 / Film.FPS < ticks) {
				float part = (float) (pictures * 20.0 / Film.FPS - (ticks - 1));
				coming.add(context.computeOnClient(client -> {
					var p = client.player;
					if (SkyView.isAway()) {
						return Film.taken(client, new Film.Moment(part));
					}
					float y = Mth.lerp(part, yawFrom, yaw);
					float x = Mth.lerp(part, pitchFrom, pitch);
					p.setYRot(y);
					p.yRotO = y;
					p.setXRot(x);
					p.xRotO = x;
					var read = Film.taken(client, new Film.Moment(part));
					p.setYRot(yaw);
					p.setXRot(pitch);
					return read;
				}));
				pictures++;
				while (coming.size() > 2) {
					write(coming.removeFirst().join());
				}
			}
		}

		private void write(NativeImage image) {
			try (image) {
				int[] pixels = image.getPixelsABGR();
				bytes = bytes == null ? new byte[pixels.length * 4] : bytes;
				java.nio.ByteBuffer.wrap(bytes).order(java.nio.ByteOrder.LITTLE_ENDIAN).asIntBuffer().put(pixels);
				film.write(bytes);
			} catch (IOException e) {
				throw new UncheckedIOException(e);
			}
		}

		void close(ClientGameTestContext context) {
			while (!coming.isEmpty()) {
				write(coming.removeFirst().join());
			}
			context.runOnClient(client -> client.getSoundManager().removeListener(ear));
			try {
				film.close();
				coder.waitFor();
				Files.write(folder.resolve("sounds.tsv"), ear.heard);
			} catch (IOException e) {
				throw new UncheckedIOException(e);
			} catch (InterruptedException e) {
				throw new IllegalStateException(e);
			}
			System.out.println("[fight] " + pictures + " pictures");
		}
	}
}
