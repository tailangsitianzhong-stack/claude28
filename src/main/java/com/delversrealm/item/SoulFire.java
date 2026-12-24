package com.delversrealm.item;

import com.delversrealm.DelversRealm;
import com.delversrealm.companion.CompanionEntity;
import com.delversrealm.enemy.Immunity;
import com.delversrealm.network.SoulBallPayload;
import com.delversrealm.network.TechniqueShowPayload;
import com.delversrealm.network.WeaponMotionPayload;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * The techniques of the soulfire staff: a pillar of fire where the player looks, a ring that heals and a flame that
 * strengthens the player and those on their side, and a ring of fire all around. Its left click is {@link SoulBall}.
 * The times follow its motions.
 */
public final class SoulFire {
	/** The pillar: when its place is marked on the ground, when it comes out, how long the motion takes, how long it burns, and the time between its flames. */
	public static final int PILLAR_MARK = 6;
	public static final int PILLAR_ERUPTS = 12;
	public static final int PILLAR_TICKS = 25;
	public static final int PILLAR_BURNS = 64;
	private static final int PILLAR_EVERY = 10;
	public static final double PILLAR_RANGE = 16.0;
	public static final double PILLAR_RADIUS = 1.1;
	private static final double PILLAR_HEIGHT = 3.5;
	public static final float PILLAR_FORCE = 2.0f;
	public static final float FLAME_FORCE = 0.3f;
	private static final double PILLAR_UP = 0.45;
	/** An enemy so high above the ground is still in its reach, and it finds the ground below a place without one for so far. */
	private static final double PILLAR_BELOW = 2.5;
	private static final double DEEP = 12.0;

	/** The healing ring: the butt on the ground, how long the motion takes, how long the ring runs and how far. */
	public static final int HEAL_BLOW = 14;
	public static final int HEAL_TICKS = 38;
	private static final int HEAL_SPREADS = 20;
	public static final double HEAL_RADIUS = 4.0;
	/** It gives back so much health, and to companions so much of theirs if that is more. */
	public static final float HEALS = 8.0f;
	public static final float HEALS_PART = 0.35f;

	/** The strength: when it is given, how long the motion takes, how far it reaches, how long it lasts and how much it adds. */
	public static final int MIGHT_GIVEN = 12;
	public static final int MIGHT_TICKS = 32;
	public static final double MIGHT_RADIUS = 8.0;
	public static final int MIGHT_LASTS = 12 + 5 * 40 + 8;
	public static final double MIGHT = 0.3;

	/** The ring of fire: when the staff begins to draw it, when it bursts, how long the motion takes, how long it spreads, from and to where. */
	public static final int RING_DRAWN = 6;
	public static final int RING_BURSTS = 20;
	public static final int RING_TICKS = 40;
	private static final int RING_SPREADS = 14;
	private static final double RING_FROM = 1.7;
	public static final double RING_RADIUS = 5.5;
	public static final float RING_FORCE = 1.8f;
	private static final double RING_PUSH = 0.8;
	private static final float RING_IGNITES = 4.0f;

	private static final Identifier STRONGER = DelversRealm.id("soul_might");

	private enum Kind { PILLAR, HEAL, RING }

	/** Something burning in the world, for some time after its staff has done its part. */
	private static final class Fire {
		final Kind kind;
		final ServerPlayer player;
		final ServerLevel level;
		final ItemStack staff;
		final Vec3 at;
		final float damage;
		final long start;
		final Set<Integer> reached = new HashSet<>();
		boolean worn;

		Fire(Kind kind, ServerPlayer player, Vec3 at, int delay) {
			this.kind = kind;
			this.player = player;
			this.level = player.level();
			this.staff = player.getMainHandItem();
			this.at = at;
			this.damage = Techniques.damage(player);
			this.start = level.getGameTime() + delay;
		}

		int age() {
			return (int) (level.getGameTime() - start);
		}

		void sound(SoundEvent sound, float volume, float pitch) {
			level.playSound(null, at.x, at.y, at.z, sound, SoundSource.PLAYERS, volume, pitch);
		}

		/** Hurts somebody with that part of the attack damage, and with the first of them the staff wears a little. */
		boolean burn(LivingEntity enemy, float force) {
			boolean hurt = Techniques.cut(player, enemy, damage * force);
			if (hurt && !worn && player.getMainHandItem() == staff) {
				worn = true;
				staff.hurtAndBreak(1, player, EquipmentSlot.MAINHAND);
			}
			return hurt;
		}
	}

	private static final List<Fire> FIRES = new ArrayList<>();
	/** Those with the strength of the flame, and until when. */
	private static final Map<LivingEntity, Long> MIGHTY = new HashMap<>();

	private SoulFire() {}

	static void init() {
		PayloadTypeRegistry.clientboundPlay().register(SoulBallPayload.TYPE, SoulBallPayload.CODEC);
		SoulBall.init();
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			FIRES.removeIf(fire -> fire.player.isRemoved() || fire.player.level() != fire.level || !tick(fire));
			MIGHTY.entrySet().removeIf(entry -> {
				LivingEntity ally = entry.getKey();
				if (ally.isAlive() && !ally.isRemoved() && ally.level().getGameTime() < entry.getValue()) {
					return false;
				}
				strength(ally, false);
				return true;
			});
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			FIRES.clear();
			MIGHTY.clear();
		});
	}

	static void start(ServerPlayer player, Techniques.Run run) {
		switch (run.technique) {
			case PILLAR -> begin(player, WeaponMotionPayload.PILLAR, PILLAR_TICKS);
			case HEAL -> begin(player, WeaponMotionPayload.HEAL, HEAL_TICKS);
			case EMPOWER -> begin(player, WeaponMotionPayload.EMPOWER, MIGHT_TICKS);
			default -> begin(player, WeaponMotionPayload.FLAME_RING, RING_TICKS);
		}
	}

	private static void begin(ServerPlayer player, int motion, int ticks) {
		Techniques.occupy(player, ticks);
		WeaponSwings.show(player, motion, true);
		WeaponSwings.sound(player, SoundEvents.SOUL_ESCAPE.value(), 1.0f, 0.8f);
	}

	/** False at the end. */
	static boolean tick(ServerPlayer player, Techniques.Run run) {
		int age = run.age();
		switch (run.technique) {
			case PILLAR -> {
				if (age == PILLAR_MARK) {
					mark(player);
				}
				return age < PILLAR_TICKS;
			}
			case HEAL -> {
				if (age == HEAL_BLOW) {
					WeaponSwings.sound(player, SoundEvents.AMETHYST_BLOCK_CHIME, 1.2f, 0.8f);
					WeaponSwings.sound(player, SoundEvents.BEACON_POWER_SELECT, 0.5f, 1.6f);
					FIRES.add(new Fire(Kind.HEAL, player, player.position(), 0));
				}
				return age < HEAL_TICKS;
			}
			case EMPOWER -> {
				if (age == MIGHT_GIVEN) {
					empower(player);
				}
				return age < MIGHT_TICKS;
			}
			default -> {
				if (age == RING_BURSTS) {
					WeaponSwings.sound(player, SoundEvents.MACE_SMASH_GROUND, 0.6f, 1.1f);
					WeaponSwings.sound(player, SoundEvents.FIRECHARGE_USE, 1.0f, 0.7f);
					FIRES.add(new Fire(Kind.RING, player, player.position(), 0));
				}
				return age < RING_TICKS;
			}
		}
	}

	/** False when it has gone out. */
	private static boolean tick(Fire fire) {
		return switch (fire.kind) {
			case PILLAR -> burn(fire, fire.age());
			case HEAL -> heal(fire, fire.age());
			case RING -> spread(fire, fire.age());
		};
	}

	/** Not behind a wall, seen from a little above {@code at}. */
	private static boolean open(Fire fire, LivingEntity entity) {
		Vec3 from = fire.at.add(0.0, 0.8, 0.0);
		Vec3 to = new Vec3(entity.getX(), Math.max(entity.getY(0.5), from.y), entity.getZ());
		return fire.level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, entity)).getType() == HitResult.Type.MISS;
	}

	private static List<LivingEntity> within(Fire fire, double radius, double below, double above) {
		return fire.level.getEntitiesOfClass(LivingEntity.class, new AABB(fire.at, fire.at).inflate(radius + 2.0, 0.0, radius + 2.0).expandTowards(0.0, above, 0.0).expandTowards(0.0, -below, 0.0),
				e -> WeaponSwings.flat(e.position().subtract(fire.at)).length() <= radius + e.getBbWidth() / 2.0);
	}

	// ------------------------------------------------------------------ the pillar

	private static void mark(ServerPlayer player) {
		LivingEntity enemy = Targets.aimedAt(player, PILLAR_RANGE);
		Vec3 eye = player.getEyePosition();
		Vec3 view = player.getViewVector(1.0f);
		Vec3 at;
		if (enemy != null) {
			at = MistBow.ground(player, enemy.position().add(0.0, 0.5, 0.0), PILLAR_BELOW);
		} else {
			at = MistBow.ground(player, ScytheReap.clip(player, eye, eye.add(view.scale(PILLAR_RANGE))).subtract(view.scale(0.2)), DEEP);
		}
		Fire fire = new Fire(Kind.PILLAR, player, at, PILLAR_ERUPTS - PILLAR_MARK);
		FIRES.add(fire);
		Techniques.show(player, TechniqueShowPayload.PILLAR, at, at, player.getYRot(), 1.0f, PILLAR_BURNS);
		fire.sound(SoundEvents.SOUL_ESCAPE.value(), 1.2f, 0.6f);
	}

	private static boolean burn(Fire fire, int age) {
		if (age >= 0 && age % PILLAR_EVERY == 0) {
			boolean erupts = age == 0;
			if (erupts) {
				fire.sound(SoundEvents.FIRECHARGE_USE, 1.0f, 0.6f);
				fire.sound(SoundEvents.GENERIC_EXPLODE.value(), 0.4f, 1.5f);
			}
			for (LivingEntity enemy : within(fire, PILLAR_RADIUS, 0.5, PILLAR_HEIGHT)) {
				if (!Targets.mayHit(fire.player, enemy) || !open(fire, enemy) || !erupts && Immunity.BURNING.covers(enemy)) {
					continue;
				}
				if (fire.burn(enemy, erupts ? PILLAR_FORCE : FLAME_FORCE) && erupts) {
					HammerWave.throwUp(enemy, PILLAR_UP);
				}
			}
		}
		return age < PILLAR_BURNS;
	}

	// ------------------------------------------------------------------ for those on the player's side

	/** Themselves, other players and all companions, as with the healing incense. */
	private static boolean friendly(LivingEntity entity) {
		return entity.isAlive() && !entity.isSpectator() && (entity instanceof Player || entity instanceof CompanionEntity companion && !companion.isDowned());
	}

	private static boolean heal(Fire fire, int age) {
		for (LivingEntity friend : within(fire, HEAL_RADIUS * Math.min(1.0, (age + 1.0) / HEAL_SPREADS), 2.0, 3.0)) {
			if (!friendly(friend) || !fire.reached.add(friend.getId())) {
				continue;
			}
			float before = friend.getHealth();
			friend.heal(friend instanceof Player ? HEALS : Math.max(HEALS, friend.getMaxHealth() * HEALS_PART));
			if (friend.getHealth() > before) { // unhurt otherwise, or the healing a dungeon allows is used up
				show(fire.player, friend, TechniqueShowPayload.MEND, 0);
				if (!fire.worn && fire.player.getMainHandItem() == fire.staff) {
					fire.worn = true;
					fire.staff.hurtAndBreak(1, fire.player, EquipmentSlot.MAINHAND);
				}
			}
		}
		return age < HEAL_SPREADS;
	}

	private static void empower(ServerPlayer player) {
		WeaponSwings.sound(player, SoundEvents.BEACON_ACTIVATE, 0.7f, 1.5f);
		WeaponSwings.sound(player, SoundEvents.BLAZE_SHOOT, 0.6f, 0.7f);
		for (LivingEntity friend : player.level().getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(MIGHT_RADIUS),
				e -> friendly(e) && e.distanceTo(player) <= MIGHT_RADIUS)) {
			strength(friend, true);
			MIGHTY.put(friend, player.level().getGameTime() + MIGHT_LASTS);
			show(player, friend, TechniqueShowPayload.MIGHT, MIGHT_LASTS);
		}
		player.getMainHandItem().hurtAndBreak(1, player, EquipmentSlot.MAINHAND);
	}

	/** Shows something on somebody, who takes the place of the player in the message. */
	private static void show(ServerPlayer player, LivingEntity friend, int what, int ticks) {
		WeaponSwings.send(player, new TechniqueShowPayload(friend.getId(), what, friend.position(), friend.position(), friend.getYRot(), friend.getBbHeight() / 1.8f, ticks), true);
	}

	private static void strength(LivingEntity friend, boolean on) {
		AttributeInstance attack = friend.getAttribute(Attributes.ATTACK_DAMAGE);
		if (attack != null) {
			attack.removeModifier(STRONGER);
			if (on) {
				attack.addTransientModifier(new AttributeModifier(STRONGER, MIGHT, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
			}
		}
	}

	// ------------------------------------------------------------------ the ring of fire

	private static boolean spread(Fire fire, int age) {
		double left = 1.0 - Math.min(1.0, age / (double) RING_SPREADS);
		for (LivingEntity enemy : within(fire, RING_RADIUS + (RING_FROM - RING_RADIUS) * left * left, 1.0, 2.5)) {
			if (fire.reached.contains(enemy.getId()) || !Targets.mayHit(fire.player, enemy) || !open(fire, enemy)) {
				continue;
			}
			fire.reached.add(enemy.getId());
			if (fire.burn(enemy, RING_FORCE)) {
				enemy.knockback(RING_PUSH, fire.at.x - enemy.getX(), fire.at.z - enemy.getZ());
				if (!Immunity.BURNING.covers(enemy)) {
					enemy.igniteForSeconds(RING_IGNITES);
				}
				fire.level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, enemy.getX(), enemy.getY(0.5), enemy.getZ(), 8, 0.3, 0.4, 0.3, 0.03);
			}
		}
		return age < RING_SPREADS;
	}
}
