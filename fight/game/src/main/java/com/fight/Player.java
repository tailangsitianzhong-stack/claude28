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
 * Somebody who plays: keys and mouse, nothing else. Runs at the monster, jumps and strikes when the sword is ready again, goes round it with A and D,
 * backs off after a blow, and gets out of the way of what flies.
 */
final class Player {
	private final Random random;
	private Hand hand;
	private double sideUntil;
	private int side = 1;
	private double backUntil = -1;
	private double jumpUntil = -1;
	private int hurt;
	/** What he fights at the moment. */
	Entity foe;
	/** How near he goes. */
	double near = 2.6;
	/** Uses the shield when it is not the moment to strike. */
	boolean shield;
	/** Strikes at all. */
	boolean strikes = true;
	/** Where he looks if not at the foe. */
	Vec3 looks;
	/** Something else than fighting: run there. */
	Vec3 runs;

	Player(long seed) {
		random = new Random(seed);
	}

	void play(double t) {
		Minecraft game = Minecraft.getInstance();
		LocalPlayer me = game.player;
		Options keys = game.options;
		if (foe == null || foe.isRemoved()) {
			foe = null;
		}
		Vec3 eye = me.getEyePosition();
		Vec3 aim = looks != null ? looks : runs != null ? runs.add(0, 1.4, 0) : foe != null ? nearest(foe.getBoundingBox().deflate(Math.min(0.3, foe.getBbWidth() / 4)), eye) : eye.add(me.getLookAngle());
		Vec3 way = aim.subtract(eye);
		if (hand == null) {
			hand = new Hand(random.nextLong(), me.getYRot(), me.getXRot());
		}
		double[] to = hand.at(t, Math.toDegrees(Math.atan2(-way.x, way.z)), -Math.toDegrees(Math.atan2(way.y, way.horizontalDistance())));
		me.setYRot((float) to[0]);
		me.setXRot((float) to[1]);

		boolean on = false;
		boolean back = false;
		int goes = 0;
		boolean jump = t < jumpUntil;
		boolean sprint = false;
		boolean block = false;
		if (runs != null) {
			double turned = Mth.wrapDegrees(Math.toDegrees(Math.atan2(-(runs.x - me.getX()), runs.z - me.getZ())) - me.getYRot());
			on = Math.abs(turned) < 70;
			goes = turned > 25 ? 1 : turned < -25 ? -1 : 0;
			sprint = on;
			if (me.horizontalCollision && me.onGround()) {
				jumpUntil = t + 0.1;
			}
		} else if (foe != null) {
			double far = Math.sqrt(foe.getBoundingBox().distanceToSqr(eye));
			if (me.hurtTime > hurt && random.nextDouble() < 0.55) {
				backUntil = t + 0.25 + 0.3 * random.nextDouble();
			}
			if (t > sideUntil) {
				sideUntil = t + 0.35 + 0.8 * random.nextDouble();
				side = random.nextDouble() < 0.62 ? -side : random.nextDouble() < 0.4 ? 0 : side;
			}
			back = t < backUntil;
			on = !back && far > near;
			sprint = on;
			goes = far < 9 ? side : 0;
			float ready = me.getAttackStrengthScale(0.5f);
			if (strikes && far < 4.4 && ready > 0.62 && me.onGround() && random.nextDouble() < 0.5) {
				jumpUntil = t + 0.1; // to strike on the way down
			}
			boolean falls = !me.onGround() && me.getDeltaMovement().y < 0;
			if (strikes && far < me.entityInteractionRange() - 0.1 && ready > 0.93 && (falls || random.nextDouble() < 0.35)) {
				keys.keyUse.setDown(false);
				game.gameMode.attack(me, foe);
				me.swing(InteractionHand.MAIN_HAND, me.getMainHandItem().getAttackAnimation(), false);
			} else if (strikes && far > 3 && far < 5 && ready >= 1 && random.nextDouble() < 0.05) {
				me.swing(InteractionHand.MAIN_HAND, me.getMainHandItem().getAttackAnimation(), false); // and misses
			}
			block = shield && ready < 0.6;
			if (me.horizontalCollision && me.onGround()) {
				jumpUntil = t + 0.1;
			}
		}
		hurt = me.hurtTime;
		keys.keyUp.setDown(on);
		keys.keyDown.setDown(back);
		keys.keyLeft.setDown(goes < 0);
		keys.keyRight.setDown(goes > 0);
		keys.keyJump.setDown(jump);
		keys.keySprint.setDown(sprint);
		keys.keyUse.setDown(block);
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
