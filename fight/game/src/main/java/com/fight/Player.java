package com.fight;

import java.util.List;
import java.util.Random;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Somebody who plays: keys and mouse, nothing else. He sprints and hops at the monster, strikes on the way down, lets go of W for a moment after a blow,
 * runs round it, turns his back on it and runs, and whirls round again; and he keeps out of the corners.
 */
final class Player {
	/** What he is just doing. */
	private enum Plan {
		RUSH, CIRCLE, BACK, AWAY, ROAM
	}

	private final Random random;
	private Hand hand;
	private Plan plan = Plan.RUSH;
	private double until = -1;
	/** 1 is to his right. */
	private int side = 1;
	private double away;
	private double noForward = -1;
	private double jumpUntil = -1;
	private boolean hops;
	private double struck = -9;
	private int hurt;
	private double driftYaw, driftPitch;
	/** What he fights at the moment. */
	Entity foe;
	/** How near he goes. */
	double near = 2.6;
	/** Puts up the shield when he steps back. */
	boolean shield;
	/** The foe is too far off or too hot: he runs to and fro before it and gets out of the way. */
	boolean roams;
	/** Something that flies at him and can be struck back. */
	Class<? extends Entity> bats;
	/** Where there is room. */
	Vec3 middle;

	Player(long seed) {
		random = new Random(seed);
	}

	private double some(double least, double most) {
		return least + (most - least) * random.nextDouble();
	}

	private static double toward(Vec3 way) {
		return Math.toDegrees(Math.atan2(-way.x, way.z));
	}

	private static Vec3 along(double yaw) {
		return new Vec3(-Math.sin(Math.toRadians(yaw)), 0, Math.cos(Math.toRadians(yaw)));
	}

	/** Which of several directions leads to where there is room. */
	private double freest(Vec3 from, double far, double... yaws) {
		if (middle == null) {
			return yaws[random.nextInt(yaws.length)];
		}
		double best = yaws[0];
		double least = 1e9;
		for (double yaw : yaws) {
			double off = from.add(along(yaw).scale(far)).subtract(middle).horizontalDistance() + 2.5 * random.nextDouble();
			if (off < least) {
				least = off;
				best = yaw;
			}
		}
		return best;
	}

	private void begin(Plan next, double t, LocalPlayer me, double line) {
		plan = next;
		hops = random.nextDouble() < 0.6;
		Vec3 at = me.position();
		switch (next) {
			case RUSH -> {
				until = t + 9;
				side = freest(at, 2, line + 60, line - 60) > line ? 1 : -1;
			}
			case CIRCLE -> {
				until = t + some(0.45, 1.05);
				side = freest(at, 3, line + 80, line - 80) > line ? 1 : -1;
			}
			case BACK -> {
				until = t + some(0.22, 0.42);
				side = random.nextBoolean() ? 1 : -1;
			}
			case AWAY -> {
				until = t + some(0.4, 0.75);
				away = freest(at, 4, line + some(105, 170), line - some(105, 170), line + some(80, 110), line - some(80, 110));
			}
			case ROAM -> {
				until = t + some(0.5, 1.0);
				side = -side;
				away = freest(at, 4.5, line + side * some(55, 80), line + side * some(60, 120), line - side * some(60, 100));
				hops = random.nextDouble() < 0.7;
			}
		}
	}

	void play(double t) {
		Minecraft game = Minecraft.getInstance();
		LocalPlayer me = game.player;
		Options keys = game.options;
		if (foe == null || foe.isRemoved()) {
			foe = null;
			rests();
			return;
		}
		Vec3 eye = me.getEyePosition();
		Vec3 body = nearest(foe.getBoundingBox().deflate(Math.min(0.3, foe.getBbWidth() / 4)), eye);
		double far = Math.sqrt(foe.getBoundingBox().distanceToSqr(eye));
		double line = toward(foe.position().subtract(me.position()));
		if (hand == null) {
			hand = new Hand(random.nextLong(), me.getYRot(), me.getXRot());
			begin(roams ? Plan.ROAM : Plan.RUSH, t, me, line);
		}
		float ready = me.getAttackStrengthScale(0.5f);

		Entity ball = bats == null ? null : game.level.getEntitiesOfClass(bats, me.getBoundingBox().inflate(9)).stream()
				.filter(e -> e.getDeltaMovement().dot(eye.subtract(e.position())) > 0).min(java.util.Comparator.comparingDouble(e -> e.distanceToSqr(me))).orElse(null);

		// what next
		if (me.hurtTime > hurt && plan != Plan.AWAY && t - struck > 0.1 && random.nextDouble() < 0.5) {
			begin(roams ? Plan.ROAM : random.nextDouble() < 0.5 ? Plan.AWAY : Plan.BACK, t, me, line);
		}
		if (t > until) {
			begin(roams ? Plan.ROAM : Plan.RUSH, t, me, line);
		}

		// the mouse
		driftYaw += 0.12 * (random.nextGaussian() * 9 - driftYaw);
		driftPitch += 0.12 * (random.nextGaussian() * 7 - driftPitch);
		Vec3 way = body.subtract(eye);
		double yaw = toward(way) + driftYaw;
		double pitch = -Math.toDegrees(Math.atan2(way.y, way.horizontalDistance())) + driftPitch;
		if (ball != null) {
			Vec3 to = ball.getBoundingBox().getCenter().subtract(eye);
			yaw = toward(to);
			pitch = -Math.toDegrees(Math.atan2(to.y, to.horizontalDistance()));
		} else if (plan == Plan.AWAY || plan == Plan.ROAM && t < until - 0.16) {
			yaw = away + driftYaw;
			pitch = 8 + driftPitch;
		} else if (plan == Plan.RUSH && far > 6) {
			yaw += side * 9; // one does not run straight
		}
		double[] to = hand.at(t, yaw, pitch);
		me.setYRot((float) to[0]);
		me.setXRot((float) to[1]);
		boolean sees = Math.abs(Mth.wrapDegrees(toward(way) - me.getYRot())) < 38;

		// the keys
		boolean on = false;
		boolean back = false;
		boolean block = false;
		int goes = 0;
		switch (plan) {
			case RUSH -> {
				on = far > near - 0.4 && t > noForward;
				goes = far > 5 ? side : far < near ? side : 0;
				if (me.onGround() && far > 4.6 && hops) {
					jumpUntil = t + 0.1; // sprinting and hopping one is faster
				}
			}
			case CIRCLE -> {
				goes = side;
				on = far > near + 0.35 && t > noForward;
				back = far < 1.0;
				if (hops && me.onGround() && random.nextDouble() < 0.10) {
					jumpUntil = t + 0.1;
				}
			}
			case BACK -> {
				back = true;
				goes = side;
				block = shield;
			}
			case AWAY, ROAM -> {
				on = true;
				goes = plan == Plan.ROAM && ball != null ? side : 0;
				if (me.onGround() && hops) {
					jumpUntil = t + 0.1;
				}
			}
		}
		boolean fights = plan != Plan.AWAY && plan != Plan.ROAM;
		if (fights && far < 4.2 && ready > 0.62 && me.onGround() && random.nextDouble() < 0.45) {
			jumpUntil = t + 0.1; // to strike on the way down
		}
		if (me.horizontalCollision && me.onGround()) {
			jumpUntil = t + 0.1;
		}
		boolean falls = !me.onGround() && me.getDeltaMovement().y < 0;
		if (ball != null && Math.sqrt(ball.getBoundingBox().distanceToSqr(eye)) < 3.4) {
			game.gameMode.attack(me, ball);
			swing(me);
		} else if (fights && sees && far < me.entityInteractionRange() - 0.1 && ready > 0.93 && (falls || random.nextDouble() < 0.3)) {
			keys.keyUse.setDown(false);
			game.gameMode.attack(me, foe);
			swing(me);
			struck = t;
			noForward = t + some(0.08, 0.2);
			double what = random.nextDouble();
			if (what < 0.42) {
				begin(Plan.CIRCLE, t, me, line);
			} else if (what < 0.62) {
				begin(Plan.BACK, t, me, line);
			} else if (what < 0.8) {
				begin(Plan.AWAY, t, me, line);
			}
		} else if (fights && far > 3 && far < 5 && ready >= 1 && random.nextDouble() < 0.06) {
			swing(me); // and misses
		}
		hurt = me.hurtTime;
		keys.keyUp.setDown(on);
		keys.keyDown.setDown(back);
		keys.keyLeft.setDown(goes < 0);
		keys.keyRight.setDown(goes > 0);
		keys.keyJump.setDown(t < jumpUntil);
		keys.keySprint.setDown(on);
		keys.keyUse.setDown(block);
	}

	private static void swing(LocalPlayer me) {
		me.swing(InteractionHand.MAIN_HAND, me.getMainHandItem().getAttackAnimation(), false);
	}

	void rests() {
		Options keys = Minecraft.getInstance().options;
		for (KeyMapping key : List.of(keys.keyUp, keys.keyDown, keys.keyLeft, keys.keyRight, keys.keyJump, keys.keySprint, keys.keyUse, keys.keyAttack)) {
			key.setDown(false);
		}
	}

	static Vec3 nearest(AABB box, Vec3 to) {
		return new Vec3(Math.clamp(to.x, box.minX, box.maxX), Math.clamp(to.y - 0.3, box.minY, box.maxY), Math.clamp(to.z, box.minZ, box.maxZ));
	}

	/** The nearest one of a kind. */
	static LivingEntity find(Class<? extends LivingEntity> kind, double far) {
		LocalPlayer me = Minecraft.getInstance().player;
		return Minecraft.getInstance().level.getEntitiesOfClass(kind, me.getBoundingBox().inflate(far), e -> e != me && e.isAlive()).stream().min(java.util.Comparator.comparingDouble(e -> e.distanceToSqr(me))).orElse(null);
	}
}
