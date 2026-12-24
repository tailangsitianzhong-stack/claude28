package com.delversrealm.item;

import com.delversrealm.enemy.CrystalSpike;
import com.delversrealm.enemy.Immunity;
import com.delversrealm.network.HammerPayload;
import com.delversrealm.network.WeaponMotionPayload;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * What the great prism hammer gathers while the use key is held, and the wave it sends where the player aims when that is
 * let go: the longer, the stronger and farther. With all of it crystals break out of the floor behind the wave and throw up
 * whoever it strikes. Whoever gathers is covered in crystal and takes only half the damage. The times follow the
 * motions "charge" and "charge_swing".
 */
public final class HammerWave {
	/** Raising the hammer takes so many ticks (it is not swung before that), and gathering all there is so many. */
	public static final int RAISE = 12;
	public static final int FULL = 28;
	/** The swing: when the wave leaves the hammer, and how long it takes. */
	public static final int RELEASE = 5;
	public static final int LENGTH = 22;
	public static final int COOLDOWN = 40;
	/** The part of the damage that somebody who gathers takes. */
	public static final float GUARD = 0.5f;
	/** How far a wave goes at least and at most, and how far each tick. */
	public static final double RANGE = 6.0;
	public static final double FULL_RANGE = 14.0;
	public static final double SPEED = 1.0;
	public static final double WIDTH = 4.5;
	/** Shares of the attack damage, at least and at most. */
	public static final float FORCE = 0.8f;
	public static final float FULL_FORCE = 1.8f;
	/** Where the wave starts, ahead of the player and above the feet. */
	private static final double SHOWN_FROM = 2.1;
	private static final double HEIGHT = 0.875;
	/** It strikes so far above and below its way. */
	private static final double HALF_HEIGHT = 1.45;
	/** How far the floor under the crosshair is looked for, and how much higher or lower it may be to count as the one the player stands on. */
	private static final double SEEN = 40.0;
	private static final double LEVEL = 0.6;

	/** A swing on its way: when it starts, and when it lets the wave go. */
	private static final class Swing {
		final long start;
		final float power;
		boolean shown;

		Swing(long start, float power) {
			this.start = start;
			this.power = power;
		}
	}

	private static final class Wave {
		ServerPlayer player;
		ServerLevel level;
		ItemStack weapon;
		Vec3 from;
		Vec3 way;
		/** Where the player faced, level. */
		Vec3 ahead;
		double length;
		/** How far it may run on along the floor that it comes down on. */
		double left;
		double travelled;
		float damage;
		boolean full;
		boolean worn;
		final Set<Integer> passed = new HashSet<>();
	}

	private static final Map<UUID, Swing> SWINGS = new HashMap<>();
	private static final List<Wave> WAVES = new ArrayList<>();

	private HammerWave() {}

	public static void init() {
		PayloadTypeRegistry.clientboundPlay().register(HammerPayload.TYPE, HammerPayload.CODEC);
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			SWINGS.entrySet().removeIf(entry -> {
				ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
				return player == null || !player.isAlive() || !player.getMainHandItem().is(ModItems.PRISM_HAMMER) || !tick(player, entry.getValue());
			});
			WAVES.removeIf(wave -> wave.player.isRemoved() || wave.player.level() != wave.level || !run(wave));
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			SWINGS.clear();
			WAVES.clear();
		});
	}

	/** How much has been gathered after so many ticks, from 0 to 1; known to both sides. */
	public static float power(float held) {
		return Mth.clamp((held - RAISE / 2.0f) / (FULL - RAISE / 2.0f), 0.0f, 1.0f);
	}

	/** Whether that damage to {@code entity} is halved by the crystal around it. */
	public static boolean guards(LivingEntity entity, DamageSource source) {
		return entity instanceof Player && entity.isUsingItem() && entity.getUseItem().is(ModItems.PRISM_HAMMER) && !source.is(DamageTypeTags.BYPASSES_RESISTANCE);
	}

	static boolean isSwinging(ServerPlayer player) {
		return SWINGS.containsKey(player.getUUID());
	}

	/** The use key has been let go after so many ticks: the swing follows as soon as the hammer is up. */
	static void release(ServerPlayer player, int held) {
		int wait = Math.max(0, RAISE - held);
		Swing swing = new Swing(player.level().getGameTime() + wait, power(held));
		SWINGS.put(player.getUUID(), swing);
		player.getCooldowns().addCooldown(player.getMainHandItem(), wait + COOLDOWN);
		WeaponSwings.occupy(player, wait + LENGTH);
		tick(player, swing);
	}

	/** False when the wave is on its way. */
	private static boolean tick(ServerPlayer player, Swing swing) {
		long since = player.level().getGameTime() - swing.start;
		if (since >= 0 && !swing.shown) {
			swing.shown = true;
			WeaponSwings.show(player, WeaponMotionPayload.BLAST, true);
		}
		if (since < RELEASE) {
			return true;
		}
		send(player, swing.power);
		return false;
	}

	private static void send(ServerPlayer player, float power) {
		Wave wave = new Wave();
		wave.player = player;
		wave.level = player.level();
		wave.weapon = player.getMainHandItem();
		wave.ahead = Vec3.directionFromRotation(0.0f, player.getYRot());
		wave.damage = (float) player.getAttributeValue(Attributes.ATTACK_DAMAGE) * Mth.lerp(power, FORCE, FULL_FORCE);
		wave.full = power >= 1.0f;
		aim(wave, Mth.lerp(power, RANGE, FULL_RANGE));
		WeaponSwings.sound(player, SoundEvents.PLAYER_ATTACK_SWEEP, 1.0f, 0.4f);
		WeaponSwings.sound(player, SoundEvents.AMETHYST_CLUSTER_BREAK, 1.2f, wave.full ? 0.5f : 0.8f);
		if (wave.full) {
			WeaponSwings.sound(player, SoundEvents.MACE_SMASH_GROUND, 0.9f, 0.8f);
		}
		wave.travelled = Math.min(SHOWN_FROM, wave.length);
		show(wave);
		strike(wave, 0.0, wave.travelled);
		if (wave.travelled < wave.length || glide(wave)) {
			WAVES.add(wave);
		}
	}

	/**
	 * Towards what is under the crosshair, up and down as well. Whoever looks at the floor they stand on means those who
	 * stand there too: then it runs along that floor.
	 */
	private static void aim(Wave wave, double range) {
		ServerPlayer player = wave.player;
		Vec3 low = player.position().add(0.0, HEIGHT, 0.0);
		Vec3 eye = player.getEyePosition();
		Vec3 look = player.getViewVector(1.0f);
		BlockHitResult seen = hit(player, eye, eye.add(look.scale(SEEN)));
		if (isFloor(seen) && Math.abs(seen.getLocation().y - player.getY()) <= LEVEL) {
			lead(wave, low, wave.ahead, range);
			return;
		}
		Vec3 spot = seen.getLocation().distanceTo(eye) > range ? eye.add(look.scale(range)) : seen.getLocation();
		// from higher up if an edge that the eye looks over is in the way
		for (Vec3 from : new Vec3[] {low, eye.add(0.0, -0.35, 0.0), eye}) {
			lead(wave, from, towards(from, spot, look), range);
			if (wave.length > Math.min(range, spot.distanceTo(from)) - 0.5) {
				return;
			}
		}
	}

	private static Vec3 towards(Vec3 from, Vec3 spot, Vec3 look) {
		return spot.distanceTo(from) < 2.0 ? look : spot.subtract(from).normalize();
	}

	/** Lets it go from there that way, as far as there is room and no farther than {@code range}. */
	private static void lead(Wave wave, Vec3 from, Vec3 way, double range) {
		BlockHitResult end = hit(wave.player, from, from.add(way.scale(range)));
		wave.from = from;
		wave.way = way;
		wave.length = end.getLocation().distanceTo(from);
		wave.travelled = 0.0;
		wave.left = isFloor(end) ? range - wave.length : 0.0;
	}

	private static BlockHitResult hit(ServerPlayer player, Vec3 from, Vec3 to) {
		return player.level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
	}

	private static boolean isFloor(BlockHitResult hit) {
		return hit.getType() == HitResult.Type.BLOCK && hit.getDirection() == Direction.UP;
	}

	/** Come down on a floor, it runs on along it for what is left of its way; false if there is nothing left. */
	private static boolean glide(Wave wave) {
		if (wave.left < 1.0) {
			return false;
		}
		lead(wave, wave.from.add(wave.way.scale(wave.length)).add(0.0, HEIGHT, 0.0), wave.ahead, wave.left);
		wave.left = 0.0;
		if (wave.length < 0.5) {
			return false;
		}
		show(wave);
		return true;
	}

	/** Shows the rest of the way to everybody. */
	private static void show(Wave wave) {
		WeaponSwings.send(wave.player, new HammerPayload(wave.player.getId(), HammerPayload.WAVE, wave.from.add(wave.way.scale(wave.travelled)),
				wave.way.scale(wave.length - wave.travelled), 0.0f, 0), true);
	}

	private static boolean run(Wave wave) {
		double to = Math.min(wave.length, wave.travelled + SPEED);
		strike(wave, wave.travelled, to);
		wave.travelled = to;
		if (wave.full) {
			crystals(wave, to);
		}
		return to < wave.length || glide(wave);
	}

	/** Three rows of crystals, a step further on; where there is no floor below, only splinters in the air. */
	private static void crystals(Wave wave, double at) {
		var random = wave.level.getRandom();
		Vec3 side = new Vec3(-wave.ahead.z, 0.0, wave.ahead.x);
		Vec3 last = null;
		for (int row = -1; row <= 1; row++) {
			Vec3 spot = wave.from.add(wave.way.scale(at + (random.nextDouble() - 0.5) * 0.6)).add(side.scale(row * 1.2 + (random.nextDouble() - 0.5) * 0.5));
			Vec3 floor = ScytheReap.clip(wave.player, spot, spot.add(0.0, -3.0, 0.0));
			if (spot.y - floor.y > 2.9 || spot.y - floor.y < 0.05) {
				continue; // no floor there, or inside a wall
			}
			CrystalSpike.grow(wave.level, floor, (row == 0 ? 1.4f : 0.8f) + random.nextFloat() * 0.5f, Blocks.AMETHYST_BLOCK.defaultBlockState());
			last = floor;
		}
		if (last == null) {
			Vec3 middle = wave.from.add(wave.way.scale(at));
			splinters(wave.level, middle, 10, 0.8);
			wave.level.sendParticles(ParticleTypes.END_ROD, middle.x, middle.y, middle.z, 5, 0.9, 0.2, 0.9, 0.02);
		}
		if (last != null) {
			splinters(wave.level, last, 8, 0.8);
			wave.level.playSound(null, last.x, last.y, last.z, SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.PLAYERS, 0.7f, 0.7f + (float) at * 0.03f);
		}
	}

	static void splinters(ServerLevel level, Vec3 at, int count, double spread) {
		level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.AMETHYST_BLOCK.defaultBlockState()), at.x, at.y + 0.2, at.z, count, spread, 0.15, spread, 0.1);
	}

	/** Hurts those between these two distances along the way. */
	private static void strike(Wave wave, double near, double far) {
		ServerPlayer player = wave.player;
		Vec3 side = new Vec3(-wave.ahead.z, 0.0, wave.ahead.x);
		Vec3 up = side.cross(wave.way);
		double steep = Math.abs(wave.way.y);
		AABB area = new AABB(wave.from.add(wave.way.scale(near)), wave.from.add(wave.way.scale(far))).inflate(WIDTH / 2.0 + 1.0);
		for (LivingEntity enemy : wave.level.getEntitiesOfClass(LivingEntity.class, area, e -> !wave.passed.contains(e.getId()) && Targets.mayHit(player, e))) {
			Vec3 heart = enemy.getBoundingBox().getCenter();
			Vec3 to = heart.subtract(wave.from);
			double wide = enemy.getBbWidth() / 2.0;
			double tall = enemy.getBbHeight() / 2.0;
			double along = to.dot(wave.way);
			double half = Mth.lerp(steep, wide, tall);
			if (along < near - half || along > far + half || Math.abs(to.dot(side)) > WIDTH / 2.0 + wide || Math.abs(to.dot(up)) > HALF_HEIGHT + Mth.lerp(steep, tall, wide)
					|| !player.hasLineOfSight(enemy) && !isOpen(player, wave.from.add(wave.way.scale(Mth.clamp(along, 0.0, wave.length))), heart)) {
				continue;
			}
			wave.passed.add(enemy.getId());
			enemy.invulnerableTime = 0;
			if (enemy.hurtServer(wave.level, wave.level.damageSources().playerAttack(player), wave.damage)) {
				enemy.knockback(wave.full ? 0.5 : 0.8, -wave.ahead.x, -wave.ahead.z);
				if (wave.full) {
					throwUp(enemy, 0.75);
				}
				// it wears by one for a wave that hurts anybody
				if (!wave.worn && player.getMainHandItem() == wave.weapon) {
					wave.worn = true;
					wave.weapon.hurtAndBreak(1, player, EquipmentSlot.MAINHAND);
				}
			}
		}
	}

	/** Whether no wall is between the two: a wave that has run on below a ledge strikes those its owner cannot see. */
	private static boolean isOpen(ServerPlayer player, Vec3 from, Vec3 to) {
		return hit(player, from, to).getType() == HitResult.Type.MISS;
	}

	/** Off the ground, the less the better they stand. */
	static void throwUp(LivingEntity enemy, double speed) {
		if (Immunity.LAUNCH.covers(enemy)) {
			return;
		}
		double up = speed * (1.0 - Math.min(1.0, enemy.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE)));
		if (up > 0.05) {
			Vec3 now = enemy.getDeltaMovement();
			enemy.setDeltaMovement(now.x, Math.max(now.y, up), now.z);
			enemy.needsSync = true;
			if (enemy instanceof ServerPlayer) {
				enemy.hurtMarked = true;
			}
		}
	}
}
