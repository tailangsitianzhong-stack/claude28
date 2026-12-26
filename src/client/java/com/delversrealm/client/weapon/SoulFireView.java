package com.delversrealm.client.weapon;

import com.delversrealm.item.SoulBall;
import com.delversrealm.item.SoulFire;
import com.delversrealm.item.Swimming.Shift;
import com.delversrealm.item.WeaponSwings.Style;
import com.delversrealm.network.SoulBallPayload;
import com.delversrealm.network.TechniqueShowPayload;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;

/** How the soulfire staff looks while it is used: the flame on it, its balls of fire, its rings and pillars, and what they do to those on the player's side. */
final class SoulFireView {
	/** When the flame flares up in the motions of the techniques, and for how long, in ticks. */
	private static final Map<String, Float> FLARES = Map.of("pillar", 3.2f, "heal", 4.8f, "empower", 2.4f, "flame_ring", 11.2f);
	private static final float FLARE = 20.0f;

	/** Where the ball leaves the staff, to the right of, above and ahead of the feet, in pixels. */
	private record Leaves(double right, double up, double ahead) {}

	private static final Leaves[] LEAVES = {new Leaves(1.9, 19.5, 32.5), new Leaves(5.6, 19.7, 30.8)};
	private static final Leaves[] OWN_LEAVES = {new Leaves(6.6, 21.6, 36.9), new Leaves(4.9, 21.3, 36.9)};
	/** The player's eyes are so high in the motions for their own view. */
	private static final double EYES = 25.9;
	/** Seen with the own eyes, the flash would cover what is aimed at. */
	private static final float OWN_FLASH = 0.6f;
	/** It leaves the staff but flies from the eyes: after so many ticks it is where it would be then. */
	private static final float STRAYS = 8.0f;

	/** The ring that heals: ahead of the feet and to the right, where the butt is. */
	private static final double HEAL_AHEAD = 7.0 / 16.0;
	private static final double HEAL_RIGHT = 3.0 / 16.0;
	/** The ring of fire is drawn so far up the body of a swimmer. */
	private static final double DRAWN_SWIMMING = 2.5 / 16.0;
	private static final float DRAWN_FOR = 14.8f;

	private static final class Ball {
		final int player;
		final int id;
		final int target;
		final Vec3 stray;
		Vec3 before;
		Vec3 at;
		Vec3 way;
		boolean over;

		Ball(SoulBallPayload payload, Vec3 from) {
			this.player = payload.player();
			this.id = payload.ball();
			this.target = payload.target();
			this.before = payload.at();
			this.at = payload.at();
			this.way = payload.way();
			this.stray = from.subtract(payload.at());
		}
	}

	private static final List<Ball> BALLS = new ArrayList<>();
	/** Which of the flames of strength around somebody is the last one. */
	private static final Map<Integer, Integer> MIGHTS = new HashMap<>();
	private static int last;

	private SoulFireView() {}

	/** How far into that motion the flame is back at the beginning of its own, in ticks; -1 for a motion without anything special. */
	static int settles(String motion) {
		return motion.startsWith("bolt") ? Style.STAFF.pace : FLARES.containsKey(motion) ? Math.round(FLARES.get(motion) + FLARE) : -1;
	}

	/** The flame so long into a motion (null for none); {@code time} is how long it has been burning. */
	static HeldWeapon.Attached flame(Entity player, String motion, float acting, float time) {
		if (motion != null && motion.startsWith("bolt")) {
			return flame(player, "shoot", Math.min(acting, Style.STAFF.pace - 0.01f));
		}
		if (motion != null && FLARES.containsKey(motion)) {
			float flaring = acting - FLARES.get(motion);
			if (flaring >= 0.0f) {
				return flaring < FLARE ? flame(player, "flare", flaring) : flame(player, "burn", flaring - FLARE);
			}
		}
		return flame(player, "burn", time);
	}

	private static HeldWeapon.Attached flame(Entity player, String motion, float time) {
		return new HeldWeapon.Attached(WeaponEffects.of(player, "soul_flame"), motion, time, 0.0f, 0.0f, 1.0f, true);
	}

	// ------------------------------------------------------------------ the balls

	static void tick(Minecraft client) {
		for (Ball ball : BALLS) {
			Entity target = ball.target < 0 ? null : client.level.getEntity(ball.target);
			if (target != null && target.isAlive()) {
				ball.way = SoulBall.bend(ball.at, ball.way, SoulBall.middle(target));
			}
			ball.before = ball.at;
			ball.at = ball.at.add(ball.way.scale(SoulBall.SPEED));
		}
		BALLS.removeIf(ball -> ball.over);
	}

	static void clear() {
		BALLS.clear();
		MIGHTS.clear();
	}

	static void on(Minecraft client, SoulBallPayload payload) {
		if (payload.what() == SoulBallPayload.HIT) {
			BALLS.stream().filter(ball -> ball.player == payload.player() && ball.id == payload.ball()).forEach(ball -> ball.over = true);
			WeaponEffects.add(WeaponEffects.of(client.level.getEntity(payload.player()), "soul_bolt"), "hit", payload.at(), ThrownTridents.yaw(payload.way()), ThrownTridents.pitch(payload.way()), 0.0f, 1.0f, 1.0f);
			return;
		}
		if (!(client.level.getEntity(payload.player()) instanceof AbstractClientPlayer player)) {
			return;
		}
		boolean own = WeaponMotions.ownView(player);
		Vec3 from = from(player, (own ? OWN_LEAVES : LEAVES)[payload.what() == SoulBallPayload.BOLT2 ? 1 : 0], own);
		float yaw = ThrownTridents.yaw(payload.way());
		float pitch = ThrownTridents.pitch(payload.way());
		WeaponEffects.add(WeaponEffects.of(player, "soul_cast"), "flash", from, yaw, pitch, 0.0f, own ? OWN_FLASH : 1.0f, 1.0f);
		Ball ball = new Ball(payload, from);
		BALLS.add(ball);
		WeaponEffects.follow(WeaponEffects.of(player, "soul_bolt"), "fly", new WeaponEffects.Place() {
			@Override
			public Vec3 after(float time, float partialTick) {
				return ball.over ? null : ball.before.lerp(ball.at, partialTick).add(ball.stray.scale(Math.max(0.0f, 1.0f - time / STRAYS)));
			}

			@Override
			public Vec2 facing(float partialTick) {
				return new Vec2(ThrownTridents.pitch(ball.way), ThrownTridents.yaw(ball.way));
			}
		}, yaw, 0, SoulBall.LASTS + 4);
	}

	private static Vec3 from(AbstractClientPlayer player, Leaves leaves, boolean own) {
		double right = (right(player) ? leaves.right : -leaves.right) / 16.0;
		if (own) {
			float pitch = player.getXRot();
			return player.getEyePosition().add(Vec3.directionFromRotation(pitch, player.getYRot()).scale(leaves.ahead / 16.0))
					.add(Vec3.directionFromRotation(pitch - 90.0f, player.getYRot()).scale((leaves.up - EYES) / 16.0))
					.add(Vec3.directionFromRotation(0.0f, player.getYRot() + 90.0f).scale(right));
		}
		return WeaponMotions.spot(player, 1.0f, player.getYRot(), leaves.ahead / 16.0, right, leaves.up / 16.0, Shift.of(Style.STAFF));
	}

	private static boolean right(AbstractClientPlayer player) {
		return player.getMainArm() == HumanoidArm.RIGHT;
	}

	// ------------------------------------------------------------------ the techniques

	/** What a motion of the staff puts into the world so many ticks in. */
	static void plays(Minecraft client, AbstractClientPlayer player, String motion, int age) {
		if (motion.equals("heal") && age == SoulFire.HEAL_BLOW) {
			float yaw = player.getYRot();
			Vec3 feet = player.position().add(Vec3.directionFromRotation(0.0f, yaw).scale(HEAL_AHEAD))
					.add(Vec3.directionFromRotation(0.0f, yaw + 90.0f).scale(right(player) ? HEAL_RIGHT : -HEAL_RIGHT));
			Vec3 ground = WeaponMotions.ground(client, player, feet);
			if (ground != null) { // it runs along the ground: whoever swims high above it has none
				WeaponEffects.add("heal_circle", "heal", ground.add(0.0, 0.02, 0.0), yaw, 0.0f, 0.0f, 1.0f, 1.0f);
			}
		} else if (motion.equals("flame_ring") && age == SoulFire.RING_DRAWN) {
			WeaponEffects.follow(WeaponEffects.of(player, "flame_ring"), "draw", new KingAxeView.Ring(player, 0.0, DRAWN_SWIMMING, 0.0f, player::isAlive), 0.0f, 1.0f, right(player) ? 1.0f : -1.0f, 0, DRAWN_FOR);
		} else if (motion.equals("flame_ring") && age == SoulFire.RING_BURSTS) {
			WeaponEffects.add(WeaponEffects.of(player, "flame_ring"), "burst", WeaponMotions.spot(player, 1.0f, player.getYRot(), 0.0, 0.0, 0.0, Shift.FLAME_RING).add(0.0, 0.02, 0.0), player.getYRot(),
					WeaponMotions.tilt(player, 1.0f), 0.0f, 1.0f, 1.0f);
		}
	}

	/** The mark on the ground, the fire that comes out of it, and how it goes out. */
	static void pillar(Entity player, TechniqueShowPayload payload) {
		Vec3 at = payload.at().add(0.0, 0.02, 0.0);
		int erupts = SoulFire.PILLAR_ERUPTS - SoulFire.PILLAR_MARK;
		WeaponEffects.follow(WeaponEffects.of(player, "soul_pillar"), "warn", (time, partialTick) -> at, payload.turn(), 0, erupts);
		WeaponEffects.staged(WeaponEffects.of(player, "soul_pillar"), "erupt", "burn", "fade", (time, partialTick) -> at, payload.turn(), 1.0f, 1.0f, erupts, payload.ticks() + 10);
	}

	/** Goes along with somebody; nothing to see for them with their own eyes, whose view it would cover. */
	private static WeaponEffects.Place on(Entity entity) {
		return (time, partialTick) -> !entity.isAlive() || entity.isRemoved() || WeaponMotions.ownView(entity) ? null : entity.getPosition(partialTick);
	}

	static void mend(Entity friend, float size) {
		if (friend != null) {
			WeaponEffects.follow("soul_mend", "mend", on(friend), friend.getYRot(), size, 0, 26.0f);
		}
	}

	static void might(Entity friend, float size, int ticks) {
		if (friend == null) {
			return;
		}
		int id = ++last;
		MIGHTS.put(friend.getId(), id);
		WeaponEffects.Place place = on(friend);
		WeaponEffects.staged("soul_might", "apply", "hold", "end", (time, partialTick) -> MIGHTS.getOrDefault(friend.getId(), 0) == id ? place.after(time, partialTick) : null,
				friend.getYRot(), size, 1.0f, 1.0f, 0, ticks);
	}
}
