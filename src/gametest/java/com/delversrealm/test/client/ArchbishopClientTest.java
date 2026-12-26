package com.delversrealm.test.client;

import static com.delversrealm.test.client.AbyssClientTest.kingdom;
import static com.delversrealm.test.client.DungeonClientTest.check;
import static com.delversrealm.test.client.DungeonClientTest.dungeon;
import static com.delversrealm.test.client.DungeonClientTest.enter;
import static com.delversrealm.test.client.DungeonClientTest.enterRoom;
import static com.delversrealm.test.client.DungeonClientTest.monsters;
import static com.delversrealm.test.client.DungeonClientTest.player;
import static com.delversrealm.test.client.DungeonClientTest.waitUntil;

import com.delversrealm.client.SkyView;
import com.delversrealm.dungeon.AbyssAltars;
import com.delversrealm.dungeon.DungeonAltars;
import com.delversrealm.dungeon.DungeonData;
import com.delversrealm.dungeon.DungeonData.Altar;
import com.delversrealm.dungeon.DungeonLayout.Room;
import com.delversrealm.dungeon.DungeonTheme;
import com.delversrealm.dungeon.Dungeons;
import com.delversrealm.enemy.DungeonMonster.Action;
import com.delversrealm.enemy.Judgment;
import com.delversrealm.enemy.JudgmentArchbishop;
import com.delversrealm.enemy.LightPillar;
import com.delversrealm.item.ModItems;
import com.delversrealm.ruins.AbyssSites;
import java.util.Set;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.phys.Vec3;

/** The archbishop in his cathedral, from the entrance to the reward: how he fights, and both of his judgments as the player sees them from above. */
final class ArchbishopClientTest {
	private ArchbishopClientTest() {}

	private static JudgmentArchbishop judge(MinecraftServer s) {
		return player(s).level().getEntitiesOfClass(JudgmentArchbishop.class, player(s).getBoundingBox().inflate(60.0)).getFirst();
	}

	private static Room last(MinecraftServer s) {
		return dungeon(s).layout().last();
	}

	private static Direction forward(MinecraftServer s) {
		return last(s).fromParent();
	}

	/** A place on the floor: towards the pulpit, to the right of it, up. */
	private static Vec3 at(MinecraftServer s, double ahead, double right, double up) {
		Direction f = forward(s);
		Direction r = f.getClockWise();
		return Vec3.atBottomCenterOf(dungeon(s).origin().offset(last(s).floor())).add(f.getStepX() * ahead + r.getStepX() * right, up, f.getStepZ() * ahead + r.getStepZ() * right);
	}

	private static void well(MinecraftServer s, int resistance) {
		ServerPlayer p = player(s);
		p.removeAllEffects();
		p.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 12000, resistance, false, false));
		p.setHealth(p.getMaxHealth());
		p.clearFire();
		p.invulnerableTime = 0;
		p.setDeltaMovement(Vec3.ZERO);
	}

	private static boolean hurt(MinecraftServer s) {
		return player(s).getHealth() < player(s).getMaxHealth();
	}

	private static void stand(ClientGameTestContext context, TestServerContext server, double ahead, double right, double toAhead, double toRight, double toUp) {
		server.runOnServer(s -> {
			Vec3 from = at(s, ahead, right, 0.0);
			Vec3 way = at(s, toAhead, toRight, toUp).subtract(from.add(0.0, 1.62, 0.0));
			player(s).teleportTo(player(s).level(), from.x, from.y, from.z, Set.of(), (float) Math.toDegrees(Math.atan2(-way.x, way.z)),
					(float) -Math.toDegrees(Math.atan2(way.y, way.horizontalDistance())), true);
			well(s, 2);
		});
		context.waitTicks(2);
	}

	private static float strike(MinecraftServer s, float damage) {
		float before = judge(s).getHealth();
		judge(s).invulnerableTime = 0;
		judge(s).hurtServer(player(s).level(), player(s).damageSources().playerAttack(player(s)), damage);
		return before - judge(s).getHealth();
	}

	private static float share(MinecraftServer s) {
		return judge(s).getHealth() / judge(s).getMaxHealth();
	}

	/** He stands there and looks at the player. */
	private static void faced(MinecraftServer s, double ahead, double right) {
		Vec3 where = at(s, ahead, right, 0.0);
		judge(s).teleportTo(where.x, where.y, where.z);
		judge(s).setTarget(player(s));
		judge(s).lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.FEET, player(s).position());
		judge(s).setYBodyRot(judge(s).getYRot());
	}

	static void fight(ClientGameTestContext context, TestServerContext server) {
		Altar altar = null;
		for (int cell = 0; altar == null; cell++) {
			for (int tower = 0; tower < AbyssSites.TOWERS && altar == null; tower++) {
				altar = AbyssAltars.theme(cell, 0, tower) == DungeonTheme.CATHEDRAL ? DeepClientTest.go(context, server, cell, 0, tower) : null;
				altar = altar == null || altar.base().isEmpty() ? null : altar;
			}
		}
		BlockPos base = altar.base().orElseThrow();
		Direction facing = altar.facing();
		server.runCommand("gamemode survival @p");
		server.runOnServer(s -> {
			BlockPos spot = base.relative(facing, 2);
			player(s).teleportTo(kingdom(s), spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, Set.of(), facing.getOpposite().toYRot(), 0.0f, true);
			check(Dungeons.open(kingdom(s), DungeonAltars.altarBlock(base, facing), 1).isEmpty(), "opened");
		});
		waitUntil(context, server, 400, "the gate opens", s -> dungeon(s).phase() == DungeonData.Phase.OPEN);
		context.waitTicks(20);
		enter(context, server, base, facing);
		server.runOnServer(s -> {
			enterRoom(s, last(s));
			player(s).getInventory().clearContent();
			well(s, 2);
		});
		waitUntil(context, server, 300, "the master", s -> !monsters(s).isEmpty());
		for (int at : new int[] {20, 34, 60, 87}) {
			waitUntil(context, server, 60, "his entrance", s -> judge(s).tickCount >= at);
			context.takeScreenshot("archbishop_01_comes_" + at);
		}
		waitUntil(context, server, 60, "he is there", s -> !judge(s).isAppearing());
		fights(context, server);
		first(context, server);
		second(context, server);
		falls(context, server);
		System.out.println("[archbishop] done");
	}

	// ---------------------------------------------------------------- with crosier and light

	private static void fights(ClientGameTestContext context, TestServerContext server) {
		server.runOnServer(s -> check(judge(s).getMaxHealth() > 570.0f && judge(s).getMaxHealth() < 580.0f, "his health: " + judge(s).getMaxHealth()));
		waitUntil(context, server, 100, "nothing yet", s -> !judge(s).busy());
		stand(context, server, -9.0, 5.0, 8.0, 0.0, 6.0);
		context.waitTicks(2);
		context.takeScreenshot("archbishop_02_chancel");
		waitUntil(context, server, 100, "nothing", s -> !judge(s).busy());
		stand(context, server, -9.0, 0.0, 0.0, 0.0, 2.0);
		waitUntil(context, server, 100, "nothing", s -> !judge(s).busy());
		server.runOnServer(s -> {
			well(s, 2);
			faced(s, 0.0, 0.0);
			judge(s).rays();
		});
		context.waitTicks(18);
		context.takeScreenshot("archbishop_03_rays_lines");
		context.waitTicks(9);
		context.takeScreenshot("archbishop_03_rays");
		waitUntil(context, server, 60, "done with that", s -> !judge(s).busy());
		stand(context, server, -7.0, 3.0, 0.0, 0.0, 2.0);
		waitUntil(context, server, 100, "nothing", s -> !judge(s).busy());
		server.runOnServer(s -> {
			well(s, 2);
			faced(s, 0.0, 0.0);
			judge(s).slam();
		});
		context.waitTicks(14);
		context.takeScreenshot("archbishop_04_light_marks");
		waitUntil(context, server, 20, "the light falls", s -> judge(s).actionTicks() >= 24);
		context.takeScreenshot("archbishop_04_light_falls");
		waitUntil(context, server, 20, "it hurts", ArchbishopClientTest::hurt);
		waitUntil(context, server, 60, "done with that as well", s -> !judge(s).busy());
		stand(context, server, -3.6, 0.0, 0.0, 0.0, 2.0);
		waitUntil(context, server, 100, "nothing", s -> !judge(s).busy());
		server.runOnServer(s -> {
			faced(s, 0.0, 0.0);
			judge(s).sweep();
		});
		context.waitTicks(10);
		context.takeScreenshot("archbishop_05_crosier_raised");
		context.waitTicks(5);
		context.takeScreenshot("archbishop_05_crosier");
	}

	// ---------------------------------------------------------------- judgment

	/** Puts the player on the middle of the nearest square of that colour, or of any other. */
	private static void goTo(MinecraftServer s, boolean safe) {
		Judgment judgment = judge(s).judgment();
		double best = Double.MAX_VALUE;
		Vec3 to = null;
		for (int x = -Judgment.REACH + 2; x <= Judgment.REACH - 2; x++) {
			for (int z = -Judgment.REACH + 2; z <= Judgment.REACH - 2; z++) {
				boolean all = Judgment.isFloor(x, z);
				for (int i = 0; i < 9 && all; i++) { // not at the edge of it
					all = (judgment.hueAt(x + i / 3 - 1, z + i % 3 - 1) == judgment.called()) == safe;
				}
				Vec3 there = judgment.position().add(x, 0.0, z);
				if (all && player(s).level().getBlockState(BlockPos.containing(there)).isAir() && there.distanceToSqr(player(s).position()) < best) {
					best = there.distanceToSqr(player(s).position());
					to = there;
				}
			}
		}
		check(to != null, "a place with the colour " + judgment.called());
		player(s).teleportTo(player(s).level(), to.x, to.y, to.z, Set.of(), player(s).getYRot(), 0.0f, true);
	}

	private static void rises(ClientGameTestContext context, TestServerContext server, int phase, float to) {
		stand(context, server, -6.0, 2.0, 0.0, 0.0, 2.5);
		waitUntil(context, server, 200, "nothing", s -> !judge(s).busy() && !judge(s).isInvulnerable());
		server.runOnServer(s -> {
			strike(s, 100_000.0f);
			check(Math.abs(share(s) - to) < 0.001f, "one blow does not get him past his judgment: " + share(s));
		});
		waitUntil(context, server, 20, "he rises", s -> judge(s).isJudging() && judge(s).isDoing(Action.ASCEND));
		server.runOnServer(s -> check(strike(s, 50.0f) == 0.0f, "nothing hurts him now"));
		for (int at : new int[] {8, 19, 24, 29}) {
			waitUntil(context, server, 40, "on his way", s -> !judge(s).isDoing(Action.ASCEND) || judge(s).actionTicks() >= at);
			context.takeScreenshot("archbishop_" + (phase == 2 ? "06" : "08") + "_rises_" + (at < 10 ? "0" + at : at));
		}
		waitUntil(context, server, 40, "he waits on the pulpit", s -> judge(s).isDoing(Action.JUDGE_IDLE));
		server.runOnServer(s -> {
			check(judge(s).position().distanceTo(at(s, Judgment.REACH - 1, 0.0, 4.0)) < 0.2, "on the pulpit: " + judge(s).position() + " instead of " + at(s, Judgment.REACH - 1, 0.0, 4.0));
			check(strike(s, 50.0f) == 0.0f, "and out of reach");
		});
		context.waitTicks(4);
		context.runOnClient(client -> {
			check(SkyView.isUp() && SkyView.share(1.0f) > 0.99f, "seen from above");
			Vec3 eye = client.gameRenderer.getMainCamera().position();
			check(eye.y - client.player.getY() > 20.0, "from high up: " + eye);
		});
	}

	private static void called(ClientGameTestContext context, TestServerContext server, String name) {
		waitUntil(context, server, 80, "the floor", s -> judge(s).judgment().called() == null && judge(s).judgment().sincePainted(0.0f) >= 18.0f);
		context.takeScreenshot(name + "_a_floor");
		waitUntil(context, server, 80, "a colour", s -> judge(s).judgment().called() != null);
		context.waitTicks(12);
		context.takeScreenshot(name + "_b_colour");
	}

	private static void burns(ClientGameTestContext context, TestServerContext server, String name) {
		waitUntil(context, server, 100, "nearly", s -> judge(s).judgment().sinceBurning(0.0f) >= -10.0f);
		context.takeScreenshot(name + "_c_warns");
		waitUntil(context, server, 40, "it burns", s -> judge(s).judgment().sinceBurning(0.0f) >= 2.0f);
		context.takeScreenshot(name + "_d_burns");
	}

	private static void first(ClientGameTestContext context, TestServerContext server) {
		rises(context, server, 2, 0.75f);
		// the keys go where they point on the screen, whichever way the player looked, and the mouse turns nothing
		server.runOnServer(s -> {
			Vec3 to = at(s, 0.0, 0.0, 0.0);
			player(s).teleportTo(player(s).level(), to.x, to.y, to.z, Set.of(), forward(s).toYRot() + 130.0f, 40.0f, true);
			well(s, 4);
		});
		context.waitTicks(3);
		walks(context, server, "right", o -> o.keyRight, 0, 1);
		walks(context, server, "up", o -> o.keyUp, 1, 0);
		walks(context, server, "left", o -> o.keyLeft, 0, -1);
		walks(context, server, "down", o -> o.keyDown, -1, 0);
		called(context, server, "archbishop_07_1");
		float before = context.computeOnClient(client -> client.player.getYRot());
		context.getInput().moveCursor(300.0, 120.0);
		context.waitTicks(3);
		context.runOnClient(client -> check(Math.abs(Mth.wrapDegrees(client.player.getYRot() - before)) < 0.01f, "the mouse turned the player by " + (client.player.getYRot() - before)));
		server.runOnServer(s -> {
			well(s, 2);
			goTo(s, true);
		});
		burns(context, server, "archbishop_07_1");
		server.runOnServer(s -> check(!hurt(s), "the colour he showed is safe"));
		called(context, server, "archbishop_07_2");
		server.runOnServer(s -> {
			well(s, 2);
			goTo(s, false);
		});
		burns(context, server, "archbishop_07_2");
		server.runOnServer(s -> {
			check(hurt(s) && player(s).isOnFire(), "the others burn");
			System.out.println("[archbishop] judgment takes " + (player(s).getMaxHealth() - player(s).getHealth()) + " with Resistance III");
			well(s, 4);
		});
		called(context, server, "archbishop_07_3");
		server.runOnServer(s -> {
			well(s, 2);
			goTo(s, true);
		});
		burns(context, server, "archbishop_07_3");
		server.runOnServer(s -> check(!hurt(s), "safe again"));
		comesDown(context, server, "archbishop_07_4", false);
	}

	private static void walks(ClientGameTestContext context, TestServerContext server, String name, java.util.function.Function<net.minecraft.client.Options, net.minecraft.client.KeyMapping> key, int ahead, int right) {
		Vec3 from = context.computeOnClient(client -> client.player.position());
		context.getInput().holdKeyFor(key::apply, 6);
		context.waitTicks(1);
		Vec3 went = context.computeOnClient(client -> client.player.position()).subtract(from);
		Direction f = server.computeOnServer(ArchbishopClientTest::forward);
		double up = went.x * f.getStepX() + went.z * f.getStepZ();
		double side = went.x * f.getClockWise().getStepX() + went.z * f.getClockWise().getStepZ();
		System.out.printf("[archbishop] key %s: %.2f up, %.2f to the right on the screen%n", name, up, side);
		check(up * ahead + side * right > 0.6 && Math.abs(up * right) + Math.abs(side * ahead) < 0.35, name + " on the screen: " + up + " up, " + side + " right");
	}

	private static void comesDown(ClientGameTestContext context, TestServerContext server, String name, boolean flawless) {
		waitUntil(context, server, 100, "he comes down", s -> judge(s).isDoing(Action.DESCEND));
		context.waitTicks(10);
		context.takeScreenshot(name + "_down");
		waitUntil(context, server, 40, "among them again", s -> !judge(s).isJudging());
		server.runOnServer(s -> {
			check(judge(s).isStunned(), "he rests");
			check(judge(s).position().distanceTo(at(s, 0.0, 0.0, 0.0)) < 0.5, "in the middle of the floor: " + judge(s).position());
			check(strike(s, 5.0f) > 0.0f, "and can be hurt");
		});
		context.waitTicks(20);
		context.runOnClient(client -> check(!SkyView.isAway() && client.gameRenderer.getMainCamera().position().distanceTo(client.player.getEyePosition()) < 0.5, "their own eyes again"));
		context.takeScreenshot(name + "_stunned");
		server.runOnServer(s -> check(player(s).level().getEntitiesOfClass(Judgment.class, player(s).getBoundingBox().inflate(60.0)).isEmpty(), "the floor is a floor again"));
		context.waitTicks(20);
		boolean still = server.computeOnServer(s -> judge(s).isStunned());
		check(still == flawless, "stunned for long: " + still);
	}

	private static void second(ClientGameTestContext context, TestServerContext server) {
		rises(context, server, 3, 0.4f);
		for (int i = 1; i <= 4; i++) {
			called(context, server, "archbishop_09_" + i);
			server.runOnServer(s -> {
				well(s, 2);
				goTo(s, true);
			});
			burns(context, server, "archbishop_09_" + i);
			server.runOnServer(s -> {
				check(!hurt(s), "safe");
				check(judge(s).position().distanceTo(at(s, Judgment.REACH - 1, 0.0, 4.0)) < 0.1, "still in the middle of the pulpit: " + judge(s).position());
			});
		}
		comesDown(context, server, "archbishop_09_5", true);
	}

	// ---------------------------------------------------------------- his end

	private static void falls(ClientGameTestContext context, TestServerContext server) {
		waitUntil(context, server, 200, "awake", s -> !judge(s).busy());
		// left to himself in his last phase he uses all he can
		Set<Action> seen = new java.util.HashSet<>();
		for (int i = 0; i < 30; i++) {
			if (i % 5 == 0) {
				stand(context, server, i % 2 == 0 ? -6.0 : 5.0, i % 3 * 4 - 4.0, 0.0, 0.0, 2.0);
				server.runOnServer(s -> well(s, 4));
			}
			context.waitTicks(12);
			seen.add(server.computeOnServer(s -> judge(s).shownAction() == null ? Action.STAGGER : judge(s).shownAction()));
		}
		System.out.println("[archbishop] seen of him: " + seen);
		check(seen.contains(Action.RAYS) && (seen.contains(Action.SLAM) || seen.contains(Action.ATTACK)), "what he does by himself: " + seen);
		context.takeScreenshot("archbishop_10_last_phase");
		stand(context, server, -6.0, 0.0, 0.0, 0.0, 2.0);
		server.runOnServer(s -> {
			well(s, 4);
			faced(s, 0.0, 0.0);
			strike(s, 100_000.0f);
			check(!judge(s).isAlive(), "beaten: " + judge(s).getHealth());
		});
		for (int at : new int[] {10, 32, 60, 80, 96}) {
			waitUntil(context, server, 60, "his end", s -> player(s).level().getEntitiesOfClass(JudgmentArchbishop.class, player(s).getBoundingBox().inflate(60.0)).stream().allMatch(k -> k.deathTime >= at));
			context.takeScreenshot("archbishop_11_falls_" + at);
		}
		waitUntil(context, server, 200, "victory", s -> dungeon(s).completed());
		context.waitTicks(20);
		context.takeScreenshot("archbishop_12_victory");
		server.runOnServer(s -> {
			var level = player(s).level();
			var room = last(s).inside(dungeon(s).origin());
			check(level.getEntitiesOfClass(Entity.class, room, e -> e instanceof LivingEntity && !(e instanceof ServerPlayer) || e instanceof Judgment || e instanceof LightPillar).isEmpty(), "nothing of him is left");
			int souls = 0;
			for (BlockPos pos : BlockPos.betweenClosed(room)) {
				if (level.getBlockState(pos).is(Blocks.CHEST) && level.getBlockEntity(pos) instanceof RandomizableContainerBlockEntity chest) {
					souls += chest.countItem(ModItems.ABYSS_SOUL);
				}
			}
			check(souls >= 4, "a reward: " + souls + " souls");
		});
	}
}
