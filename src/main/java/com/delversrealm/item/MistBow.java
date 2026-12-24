package com.delversrealm.item;

import com.delversrealm.enemy.Immunity;
import com.delversrealm.network.BowPayload;
import com.delversrealm.network.WeaponMotionPayload;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.item.v1.EnchantmentEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.util.TriState;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * What the mist longbow does: arrows that need no quiver, the stronger the longer it is drawn; a rain of them; a leap
 * back with a shot; and one that leaves a mist in which enemies hardly get on. The times follow the motions of the rig.
 */
public final class MistBow {
	/** The arrow is there after so many ticks (let go before that, nothing happens), and the bow is drawn all the way after so many. */
	public static final int NOCKED = 4;
	public static final int FULL = 18;
	/** Letting go takes so long, and the bow is not drawn again before. */
	public static final int SHOOT_TICKS = 10;
	/** Shares of the attack damage, at least and at most. */
	public static final float FORCE = 0.5f;
	public static final float FULL_FORCE = 2.2f;

	/** The rain: when the arrow goes up, how long the motion takes, and when the first ones come down after that. */
	public static final int RAIN_SHOT = 14;
	public static final int RAIN_TICKS = 34;
	private static final int RAIN_FALLS = 6;
	/** Three times around its motion between beginning and end, in ticks; they strike from 6 on every 8 until 54. */
	public static final int RAIN_LASTS = 6 + 3 * 16 + 15;
	private static final int RAIN_FIRST = 6;
	private static final int RAIN_LAST = 54;
	private static final int RAIN_EVERY = 8;
	private static final float RAIN_FORCE = 0.45f;
	public static final double RAIN_RANGE = 24.0;
	public static final double RAIN_RADIUS = 2.5;

	/** The leap back: off the ground, the shot, back on it, the end. */
	public static final int LEAP = 3;
	public static final int LEAP_SHOT = 9;
	public static final int LAND = 14;
	public static final int BACKSTEP_TICKS = 20;
	/** How far it goes, and with what speed upwards it begins, for a height of just under a block. */
	public static final double LEAP_BACK = 3.25;
	public static final double LEAP_UP = 0.36;
	public static final float BACKSTEP_FORCE = 1.6f;

	/** The mist: when its arrow is shot, how long the motion takes, and twice around its motion between beginning and end. */
	public static final int MIST_SHOT = 15;
	public static final int MIST_TICKS = 24;
	public static final int MIST_LASTS = 12 + 2 * 60 + 16;
	private static final int MIST_FADES = 16;
	public static final double MIST_RADIUS = 3.5;
	private static final double MIST_HEIGHT = 2.5;
	private static final float MIST_FORCE = 1.0f;
	/** Slowness IV, for big ones and bosses II, for so long after they are out of it. */
	private static final int SLOWED = 3;
	private static final int SLOWED_HEAVY = 1;
	private static final int SLOWED_TICKS = 20;
	/** How far below its end an arrow finds the ground. */
	private static final double DEEP = 6.0;

	/** A place where arrows rain or a mist lies. */
	private static final class Field {
		final ServerPlayer player;
		final ServerLevel level;
		final Vec3 at;
		final long start;
		/** Each arrow's damage; 0 for the mist. */
		final float damage;

		Field(ServerPlayer player, Vec3 at, int delay, float damage) {
			this.player = player;
			this.level = player.level();
			this.at = at;
			this.start = level.getGameTime() + delay;
			this.damage = damage;
		}
	}

	private static final List<Field> FIELDS = new ArrayList<>();

	private MistBow() {}

	static void init() {
		PayloadTypeRegistry.clientboundPlay().register(BowPayload.TYPE, BowPayload.CODEC);
		MistArrow.init();
		ServerTickEvents.END_SERVER_TICK.register(server -> FIELDS.removeIf(field -> field.player.isRemoved() || field.player.level() != field.level || !tick(field)));
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> FIELDS.clear());
		// it needs no arrows anyway
		EnchantmentEvents.ALLOW_ENCHANTING.register((enchantment, stack, context) -> stack.is(ModItems.MIST_LONGBOW) && enchantment.is(Enchantments.INFINITY) ? TriState.FALSE : TriState.DEFAULT);
	}

	/** How far it is drawn after so many ticks, from 0 to 1; known to both sides. */
	public static float power(int held) {
		return Mth.clamp((held - NOCKED) / (float) (FULL - NOCKED), 0.0f, 1.0f);
	}

	/** The use key has been let go after so many ticks. */
	static void release(ServerPlayer player, int held) {
		if (held < NOCKED) {
			WeaponSwings.show(player, WeaponMotionPayload.STOP, true);
			return;
		}
		WeaponSwings.show(player, WeaponMotionPayload.SHOOT, true);
		player.getCooldowns().addCooldown(player.getMainHandItem(), SHOOT_TICKS);
		WeaponSwings.occupy(player, SHOOT_TICKS);
		MistArrow.shoot(player, BowPayload.SHOT, Mth.lerp(power(held), FORCE, FULL_FORCE), at -> {});
	}

	static void start(ServerPlayer player, Techniques.Run run) {
		switch (run.technique) {
			case ARROW_RAIN -> begin(player, WeaponMotionPayload.RAIN, RAIN_TICKS);
			case BACKSTEP -> begin(player, WeaponMotionPayload.BACKSTEP, BACKSTEP_TICKS);
			default -> begin(player, WeaponMotionPayload.MIST_SHOT, MIST_TICKS);
		}
	}

	private static void begin(ServerPlayer player, int motion, int ticks) {
		Techniques.occupy(player, ticks);
		WeaponSwings.show(player, motion, true);
		WeaponSwings.sound(player, SoundEvents.CROSSBOW_LOADING_START.value(), 0.6f, 1.4f);
	}

	/** False at the end. */
	static boolean tick(ServerPlayer player, Techniques.Run run) {
		int age = run.age();
		switch (run.technique) {
			case ARROW_RAIN -> {
				if (age == RAIN_SHOT) {
					rain(player);
				}
				return age < RAIN_TICKS;
			}
			case BACKSTEP -> {
				if (age == LEAP) {
					WeaponSwings.sound(player, SoundEvents.BREEZE_JUMP, 0.6f, 1.3f);
				} else if (age == LEAP_SHOT) {
					MistArrow.shoot(player, BowPayload.BACKSTEP_SHOT, BACKSTEP_FORCE, at -> {});
				}
				return age < BACKSTEP_TICKS;
			}
			default -> {
				if (age == MIST_SHOT) {
					MistArrow.shoot(player, BowPayload.MIST_SHOT, MIST_FORCE, at -> mist(player, at));
				}
				return age < MIST_TICKS;
			}
		}
	}

	// ------------------------------------------------------------------ the rain and the mist

	private static void rain(ServerPlayer player) {
		LivingEntity enemy = Targets.aimedAt(player, RAIN_RANGE);
		Vec3 eye = player.getEyePosition();
		Vec3 at = ground(player, enemy != null ? enemy.position().add(0.0, 0.5, 0.0) : ScytheReap.clip(player, eye, eye.add(player.getViewVector(1.0f).scale(RAIN_RANGE)))
				.subtract(player.getViewVector(1.0f).scale(0.2)), DEEP * 2.0);
		MistArrow.leaves(player, BowPayload.RAIN_SHOT, 0, at);
		WeaponSwings.send(player, new BowPayload(player.getId(), BowPayload.RAIN, RAIN_FALLS, at, RAIN_LASTS), true);
		FIELDS.add(new Field(player, at, RAIN_FALLS, MistArrow.damage(player, RAIN_FORCE)));
	}

	private static void mist(ServerPlayer player, Vec3 end) {
		Vec3 at = ground(player, end, DEEP);
		WeaponSwings.send(player, new BowPayload(player.getId(), BowPayload.MIST, 0, at, MIST_LASTS), true);
		player.level().playSound(null, at.x, at.y, at.z, SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), SoundSource.PLAYERS, 0.7f, 0.7f);
		FIELDS.add(new Field(player, at, 0, 0.0f));
	}

	/** The ground below that, or the place itself if there is none for so far. */
	private static Vec3 ground(ServerPlayer player, Vec3 at, double deep) {
		BlockHitResult ground = player.level().clip(new ClipContext(at, at.add(0.0, -deep, 0.0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
		return ground.getType() == HitResult.Type.BLOCK ? ground.getLocation() : at;
	}

	private static boolean tick(Field field) {
		int age = (int) (field.level.getGameTime() - field.start);
		if (field.damage == 0.0f) {
			if (age % 5 == 0) {
				for (LivingEntity enemy : within(field, MIST_RADIUS, MIST_HEIGHT)) {
					if (!Immunity.BINDING.covers(enemy)) {
						enemy.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, SLOWED_TICKS, WhipPull.isHeavy(enemy) ? SLOWED_HEAVY : SLOWED), field.player);
					}
				}
			}
			return age < MIST_LASTS - MIST_FADES;
		}
		if (age >= RAIN_FIRST && (age - RAIN_FIRST) % RAIN_EVERY == 0) {
			field.level.playSound(null, field.at.x, field.at.y, field.at.z, SoundEvents.ARROW_HIT, SoundSource.PLAYERS, 0.7f, 1.2f + field.level.getRandom().nextFloat() * 0.4f);
			field.level.sendParticles(ParticleTypes.POOF, field.at.x, field.at.y + 0.1, field.at.z, 6, RAIN_RADIUS * 0.5, 0.05, RAIN_RADIUS * 0.5, 0.02);
			for (LivingEntity enemy : within(field, RAIN_RADIUS, 4.0)) {
				Techniques.cut(field.player, enemy, field.damage);
			}
		}
		return age < RAIN_LAST;
	}

	/** Those in there, not behind a wall. */
	private static List<LivingEntity> within(Field field, double radius, double height) {
		Vec3 middle = field.at.add(0.0, 0.8, 0.0);
		AABB area = new AABB(field.at, field.at.add(0.0, height, 0.0)).inflate(radius + 1.0, 1.0, radius + 1.0);
		return field.level.getEntitiesOfClass(LivingEntity.class, area, e -> Targets.mayHit(field.player, e)
				&& WeaponSwings.flat(e.position().subtract(field.at)).length() <= radius + e.getBbWidth() / 2.0
				&& field.level.clip(new ClipContext(middle, new Vec3(e.getX(), Math.max(e.getY(0.5), middle.y), e.getZ()), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, e)).getType() == HitResult.Type.MISS);
	}
}
