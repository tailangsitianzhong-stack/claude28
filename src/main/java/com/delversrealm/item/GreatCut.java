package com.delversrealm.item;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** The great cuts that the techniques of the sun greatsword and the umbral scythe send flying: straight on, through everybody, until a wall or the end of their range. */
final class GreatCut {
	/** How wide it is, how far below and above its way it strikes, and how far it flies each tick. */
	record Shape(double width, double below, double above, double speed) {}

	private static final double SEEN = 40.0;
	private static final double LEVEL = 0.6;

	private static final List<GreatCut> CUTS = new ArrayList<>();

	final ServerPlayer player;
	final ServerLevel level;
	final Vec3 from;
	final Vec3 way;
	final Vec3 side;
	final Vec3 up;
	final double length;
	private final Shape shape;
	private final float damage;
	/** Those that have been struck; may be shared with others. */
	private final Set<Integer> passed;
	/** The weapon if it has yet to wear by one, which it does for the first one hurt. */
	private ItemStack weapon;
	private double travelled;
	private Consumer<LivingEntity> struck = enemy -> {};
	private Runnable ended = () -> {};

	/** {@code side} is level and to the right of the way. */
	GreatCut(ServerPlayer player, Vec3 from, Vec3 way, Vec3 side, double range, Shape shape, float damage, Set<Integer> passed) {
		this.player = player;
		this.level = player.level();
		this.from = from;
		this.way = way;
		this.side = side;
		this.up = side.cross(way);
		this.length = ScytheReap.clip(player, from, from.add(way.scale(range))).distanceTo(from);
		this.shape = shape;
		this.damage = damage;
		this.passed = passed;
	}

	static void init() {
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			// what ends may send others
			for (GreatCut cut : List.copyOf(CUTS)) {
				if (cut.player.isRemoved() || cut.player.level() != cut.level || !cut.fly()) {
					CUTS.remove(cut);
				}
			}
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> CUTS.clear());
	}

	/** Towards what is under the crosshair; level for those who look at the floor they stand on, or it would go right into that. */
	static Vec3 aim(ServerPlayer player, Vec3 from, double range) {
		Vec3 eye = player.getEyePosition();
		BlockHitResult seen = player.level().clip(new ClipContext(eye, eye.add(player.getViewVector(1.0f).scale(SEEN)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
		if (seen.getType() == HitResult.Type.BLOCK && seen.getDirection() == Direction.UP && Math.abs(seen.getLocation().y - player.getY()) <= LEVEL) {
			return Vec3.directionFromRotation(0.0f, player.getYRot());
		}
		return ScytheReap.way(player, from, range);
	}

	static Vec3 right(ServerPlayer player) {
		return Vec3.directionFromRotation(0.0f, player.getYRot() + 90.0f);
	}

	GreatCut wearing(ItemStack weapon) {
		this.weapon = weapon;
		return this;
	}

	GreatCut onStruck(Consumer<LivingEntity> struck) {
		this.struck = struck;
		return this;
	}

	GreatCut onEnd(Runnable ended) {
		this.ended = ended;
		return this;
	}

	Vec3 at(double along) {
		return from.add(way.scale(Math.min(along, length)));
	}

	/** Lets it go; it shows from {@code shown} on, and strikes those before that at once. */
	void send(double shown) {
		travelled = Math.min(shown, length);
		strike(0.0, travelled);
		if (travelled < length) {
			CUTS.add(this);
		} else {
			ended.run();
		}
	}

	private boolean fly() {
		double to = Math.min(length, travelled + shape.speed);
		strike(travelled, to);
		travelled = to;
		if (to < length) {
			return true;
		}
		ended.run();
		return false;
	}

	private void strike(double near, double far) {
		AABB area = new AABB(at(near), at(far)).inflate(shape.width / 2.0 + 1.5);
		for (LivingEntity enemy : level.getEntitiesOfClass(LivingEntity.class, area, e -> !passed.contains(e.getId()) && Targets.mayHit(player, e))) {
			Vec3 heart = enemy.getBoundingBox().getCenter();
			Vec3 to = heart.subtract(from);
			double wide = enemy.getBbWidth() / 2.0;
			double tall = enemy.getBbHeight() / 2.0;
			double steep = Math.abs(way.y);
			double along = to.dot(way);
			double over = to.dot(up);
			double half = wide + (tall - wide) * steep;
			double high = tall + (wide - tall) * steep;
			if (along < near - half || along > far + half || Math.abs(to.dot(side)) > shape.width / 2.0 + wide || over > shape.above + high || over < -shape.below - high
					|| !player.hasLineOfSight(enemy) && ScytheReap.clip(player, at(Math.max(0.0, along)), heart).distanceToSqr(heart) > 0.01) {
				continue;
			}
			passed.add(enemy.getId());
			enemy.invulnerableTime = 0;
			if (enemy.hurtServer(level, level.damageSources().playerAttack(player), damage)) {
				enemy.knockback(0.5, -way.x, -way.z);
				struck.accept(enemy);
				if (weapon != null && player.getMainHandItem() == weapon) {
					weapon.hurtAndBreak(1, player, EquipmentSlot.MAINHAND);
				}
				weapon = null;
			}
		}
	}
}
