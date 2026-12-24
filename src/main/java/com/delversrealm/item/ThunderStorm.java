package com.delversrealm.item;

import com.delversrealm.DelversRealm;
import com.delversrealm.network.TechniqueShowPayload;
import com.delversrealm.network.WeaponMotionPayload;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PositionMoveRotation;
import net.minecraft.world.entity.Relative;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The two techniques of the thunder sword. The storm: the player vanishes, cuts through a place three blocks ahead five
 * times from all sides and comes down on it; only the picture of the player goes there. The surge: for a while each press
 * of the key blinks the player five blocks ahead, through whoever is in the way, whom that cuts. The times follow the
 * motions "flurry", "surge", "blink1" and "blink2".
 */
public final class ThunderStorm {
	/** The storm: its length, when the player is gone and back, and when it strikes, in ticks. */
	public static final int STORM_TICKS = 30;
	public static final int GONE = 4;
	public static final int BACK = 22;
	private static final int[] CUTS = {5, 7, 9, 12, 14};
	public static final int FINISH = 20;
	/** Where, how far around, and the parts of the damage. */
	public static final double STORM_AHEAD = 3.0;
	private static final double STORM_RADIUS = 2.3;
	public static final float CUT_FORCE = 0.4f;
	public static final float FINISH_FORCE = 1.5f;

	/** The surge: how long the motion takes, when it begins and how long it lasts. */
	public static final int SURGE_TICKS = 14;
	private static final int SURGED = 6;
	public static final int SURGE_LASTS = 300;
	/** A blink: its length, when the player moves and when the blade gets there. */
	public static final int BLINK_TICKS = 6;
	private static final int BLINK = 2;
	private static final int BLOW = 3;
	public static final double BLINK_RANGE = 5.0;
	public static final float BLINK_FORCE = 0.8f;
	/** How far to either side of its way a blink cuts, and how far ahead of where it ends. */
	private static final double BLINK_GIRTH = 1.1;
	private static final double BLINK_AHEAD = 1.8;
	/** What a run remembers when it is a blink. */
	static final int BLINKS = 1;
	/** Whether the last cut of a blink came from the right, so that the next one comes from the left. */
	private static final AttachmentType<Boolean> LAST_BLINK = AttachmentRegistry.create(DelversRealm.id("last_blink"));

	private ThunderStorm() {}

	static void init() {
		// Whoever is not there cannot be hurt.
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) ->
				!(entity instanceof ServerPlayer player && isAway(player)) || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY));
	}

	public static boolean isAway(ServerPlayer player) {
		Techniques.Run run = Techniques.running(player);
		return run != null && run.technique == Technique.STORM && run.age() >= GONE && run.age() < BACK;
	}

	static void start(ServerPlayer player, Techniques.Run run) {
		if (run.technique == Technique.STORM) {
			Techniques.occupy(player, STORM_TICKS);
			WeaponSwings.show(player, WeaponMotionPayload.STORM, true);
		} else if (run.step == BLINKS) {
			Techniques.occupy(player, BLINK_TICKS);
			// one from the right, one from the left
			run.mark = player.getAttachedOrElse(LAST_BLINK, false) ? 1 : 0;
			player.setAttached(LAST_BLINK, run.mark == 0);
			WeaponSwings.show(player, run.mark == 0 ? WeaponMotionPayload.BLINK1 : WeaponMotionPayload.BLINK2, true);
		} else {
			Techniques.occupy(player, SURGE_TICKS);
			WeaponSwings.show(player, WeaponMotionPayload.SURGE, true);
			WeaponSwings.sound(player, SoundEvents.TRIDENT_RIPTIDE_1.value(), 0.6f, 1.6f);
		}
	}

	static boolean tick(ServerPlayer player, Techniques.Run run) {
		int age = run.age();
		if (run.technique == Technique.STORM) {
			storm(player, run, age);
			return age < STORM_TICKS;
		}
		if (run.step == BLINKS) {
			if (age == BLINK) {
				blink(player, run);
			} else if (age == BLOW && run.at != null) {
				blow(player, run);
			}
			return age < BLINK_TICKS;
		}
		if (age == SURGED) {
			Techniques.surge(player, SURGE_LASTS);
			player.setAttached(LAST_BLINK, false);
			Techniques.show(player, TechniqueShowPayload.AURA, player.position(), player.position(), 0.0f, 1.0f, SURGE_LASTS);
			WeaponSwings.sound(player, SoundEvents.LIGHTNING_BOLT_THUNDER, 0.35f, 1.9f);
			WeaponSwings.sound(player, SoundEvents.LIGHTNING_BOLT_IMPACT, 0.7f, 1.5f);
		}
		return age < SURGE_TICKS;
	}

	// ------------------------------------------------------------------ the storm

	private static void storm(ServerPlayer player, Techniques.Run run, int age) {
		if (age == GONE) {
			run.yaw = player.getYRot();
			run.at = player.position().add(Vec3.directionFromRotation(0.0f, run.yaw).scale(STORM_AHEAD));
			Techniques.show(player, TechniqueShowPayload.STORM, run.at, player.position(), run.yaw, 1.0f, BACK - GONE);
			WeaponSwings.sound(player, SoundEvents.LIGHTNING_BOLT_IMPACT, 0.4f, 1.8f);
		}
		if (run.at == null) {
			return;
		}
		for (int cut : CUTS) {
			if (age == cut) {
				run.level.playSound(null, run.at.x, run.at.y, run.at.z, SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 0.8f, 1.2f + 0.04f * cut);
				inStorm(player, run.at).forEach(e -> Techniques.cut(player, e, Techniques.damage(player) * CUT_FORCE));
			}
		}
		if (age == FINISH) {
			run.level.playSound(null, run.at.x, run.at.y, run.at.z, SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.PLAYERS, 0.5f, 1.7f);
			run.level.playSound(null, run.at.x, run.at.y, run.at.z, SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.PLAYERS, 0.9f, 1.1f);
			run.level.sendParticles(ParticleTypes.ELECTRIC_SPARK, run.at.x, run.at.y + 0.3, run.at.z, 40, 1.0, 0.3, 1.0, 0.3);
			WeaponSwings.hit(player, inStorm(player, run.at), FINISH_FORCE, 1.0f, 0.5);
		}
	}

	private static List<LivingEntity> inStorm(ServerPlayer player, Vec3 at) {
		return player.level().getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(STORM_RADIUS + 2.0, 3.0, STORM_RADIUS + 2.0), e -> {
			AABB box = e.getBoundingBox();
			return WeaponSwings.flat(e.position().subtract(at)).length() <= STORM_RADIUS + e.getBbWidth() / 2.0 && box.maxY >= at.y - 1.0 && box.minY <= at.y + 2.8
					&& Targets.mayHit(player, e) && player.hasLineOfSight(e);
		}).stream().sorted(Comparator.comparingDouble(e -> e.distanceToSqr(at))).toList();
	}

	// ------------------------------------------------------------------ the blinks

	private static void blink(ServerPlayer player, Techniques.Run run) {
		Vec3 from = player.position();
		run.yaw = player.getYRot();
		Vec3 to = landing(player, Vec3.directionFromRotation(0.0f, run.yaw), BLINK_RANGE);
		run.at = from;
		Techniques.show(player, TechniqueShowPayload.BLINK, from, to, run.yaw, 1.0f, (int) run.mark);
		if (to.distanceToSqr(from) > 1.0E-4) {
			// looks and falls on as before
			player.connection.teleport(new PositionMoveRotation(to, Vec3.ZERO, 0.0f, 0.0f), Relative.union(Relative.ROTATION, Relative.DELTA));
		}
		player.level().playSound(null, to.x, to.y, to.z, SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.PLAYERS, 0.35f, 1.9f);
	}

	/** As far as there is room for the player that way, up a block where that is needed. */
	static Vec3 landing(ServerPlayer player, Vec3 way, double range) {
		Vec3 at = player.position();
		Vec3 step = way.scale(0.25);
		for (int i = 0; i < Math.round(range * 4.0); i++) {
			Vec3 next = at.add(step);
			if (!free(player, next)) {
				Vec3 up = List.of(0.5, 1.0).stream().map(h -> next.add(0.0, h, 0.0)).filter(spot -> free(player, spot)).findFirst().orElse(null);
				if (up == null || !free(player, new Vec3(at.x, up.y, at.z))) {
					return at;
				}
				at = up;
			} else {
				at = next;
			}
		}
		return at;
	}

	private static boolean free(ServerPlayer player, Vec3 spot) {
		AABB box = player.getDimensions(player.getPose()).makeBoundingBox(spot).deflate(1.0E-5);
		return player.level().noCollision(player, box) && player.level().getWorldBorder().isWithinBounds(box);
	}

	/** Cuts those the player came through and those right ahead. */
	private static void blow(ServerPlayer player, Techniques.Run run) {
		Vec3 ahead = Vec3.directionFromRotation(0.0f, run.yaw);
		Vec3 to = player.position().add(ahead.scale(BLINK_AHEAD));
		Vec3 way = WeaponSwings.flat(to.subtract(run.at));
		double length = way.dot(ahead);
		List<LivingEntity> struck = new ArrayList<>(player.level().getEntitiesOfClass(LivingEntity.class, new AABB(run.at, to).inflate(3.0, 2.0, 3.0), e -> {
			Vec3 there = WeaponSwings.flat(e.position().subtract(run.at));
			double half = e.getBbWidth() / 2.0;
			double along = there.dot(ahead);
			AABB box = e.getBoundingBox();
			return along >= -0.3 - half && along <= length + half && there.subtract(ahead.scale(along)).length() <= BLINK_GIRTH + half
					&& box.maxY >= Math.min(run.at.y, to.y) - 0.5 && box.minY <= Math.max(run.at.y, to.y) + 2.3 && Targets.mayHit(player, e) && player.hasLineOfSight(e);
		}));
		struck.sort(Comparator.comparingDouble(e -> e.distanceToSqr(player)));
		WeaponSwings.sound(player, SoundEvents.PLAYER_ATTACK_SWEEP, 0.7f, 1.5f);
		WeaponSwings.hit(player, struck, BLINK_FORCE, 1.0f, 0.2);
	}
}
