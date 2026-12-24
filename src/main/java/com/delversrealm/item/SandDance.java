package com.delversrealm.item;

import com.delversrealm.enemy.Boss;
import com.delversrealm.network.TechniqueShowPayload;
import com.delversrealm.network.WeaponMotionPayload;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.tag.convention.v2.ConventionalEntityTypeTags;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PositionMoveRotation;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * The techniques of the sand king's twin blades: vanishing and striking from behind, a flurry, and a cloud of sand in which
 * enemies lose sight of everybody. The two blades are thrown by {@link HammerThrow}. The times follow the motions.
 */
public final class SandDance {
	/** How much harder a cut from behind is. */
	public static final float BEHIND_FORCE = 1.5f;
	/** So far to either side of an enemy's back still counts as behind, in degrees. */
	private static final double BEHIND_ANGLE = 65.0;

	/** How far the target may be; when the player is gone and there again, strikes, and is done, in ticks. */
	public static final double RANGE = 10.0;
	public static final int BLINK = 4;
	public static final int BLOW = 7;
	public static final int BACKSTAB_TICKS = 11;
	public static final float BACKSTAB_FORCE = 2.0f;
	/** From the enemy's back to the player. */
	private static final double DISTANCE = 1.95;

	/** The flurry: when each cut lands, the last one, how long it takes, and their share of the damage. */
	private static final int[] CUTS = {3, 5, 8, 10, 12, 14, 16, 18};
	private static final int LAST_CUT = 24;
	public static final int FRENZY_TICKS = 33;
	public static final float CUT_FORCE = 0.55f;
	public static final float LAST_FORCE = 1.8f;

	/** The cloud: how long it takes to raise, when it spreads, and how long it hangs there. */
	public static final int SANDSTORM_TICKS = 18;
	public static final int SPREADS = 7;
	public static final int CLOUD_TICKS = 70;
	/** Who is this close when it spreads loses sight for so long; and so does, for a moment, whoever is inside later on. */
	public static final double LOST_RANGE = 8.0;
	public static final int LOST_TICKS = 80;
	private static final double INSIDE = 3.5;
	private static final int INSIDE_TICKS = 20;

	private record Cloud(ServerLevel level, Vec3 at, Player player, long until) {}

	private static final List<Cloud> CLOUDS = new ArrayList<>();
	/** Those that have lost sight of everybody, and until when in ticks of their world. */
	private static final Map<Mob, Long> LOST = new HashMap<>();

	private SandDance() {}

	static void init() {
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			CLOUDS.removeIf(cloud -> !tick(cloud));
			LOST.entrySet().removeIf(entry -> {
				Mob mob = entry.getKey();
				if (mob.isRemoved() || !mob.isAlive() || mob.level().getGameTime() >= entry.getValue()) {
					return true;
				}
				forget(mob);
				if (mob.tickCount % 8 == 0 && mob.level() instanceof ServerLevel level) {
					level.sendParticles(sand(), mob.getX(), mob.getEyeY() + 0.35, mob.getZ(), 3, mob.getBbWidth() * 0.35, 0.1, mob.getBbWidth() * 0.35, 0.0);
				}
				return false;
			});
		});
		// Nobody can strike what is not there.
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) ->
				!(entity instanceof ServerPlayer player && isAway(player)) || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY));
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			CLOUDS.clear();
			LOST.clear();
		});
	}

	/** Whether the player has sunk into the sand and not struck yet. */
	public static boolean isAway(ServerPlayer player) {
		Techniques.Run run = Techniques.running(player);
		return run != null && run.technique == Technique.VANISH && run.age() < BLOW;
	}

	/** Whether that enemy has lost sight of everybody, so that it can have no target. */
	public static boolean isLost(Mob mob) {
		return !LOST.isEmpty() && LOST.containsKey(mob);
	}

	/** Whether the player stands behind that enemy, whichever way the player looks. */
	public static boolean isBehind(LivingEntity player, LivingEntity enemy) {
		Vec3 to = WeaponSwings.flat(player.position().subtract(enemy.position()));
		return to.lengthSqr() > 1.0E-4 && Vec3.directionFromRotation(0.0f, enemy.yBodyRot + 180.0f).dot(to.normalize()) >= Math.cos(Math.toRadians(BEHIND_ANGLE));
	}

	/** Whether a click now would take the player behind somebody; both sides know as much. */
	public static LivingEntity target(Player player) {
		return player.isPassenger() || player.isFallFlying() || player.isSleeping() ? null : Targets.aimedAt(player, RANGE);
	}

	// ------------------------------------------------------------------ the techniques

	/** False if there is nobody to go behind, or no room there. */
	static boolean start(ServerPlayer player, Techniques.Run run) {
		switch (run.technique) {
			case VANISH -> {
				run.target = target(player);
				if (run.target == null || landing(player, run.target) == null) {
					return false;
				}
				Techniques.occupy(player, BLINK + BACKSTAB_TICKS);
				WeaponSwings.show(player, WeaponMotionPayload.VANISH, true);
				WeaponSwings.sound(player, SoundEvents.SAND_BREAK, 1.2f, 0.7f);
			}
			case FRENZY -> {
				Techniques.occupy(player, FRENZY_TICKS);
				WeaponSwings.show(player, WeaponMotionPayload.FRENZY, true);
			}
			case SANDSTORM -> {
				Techniques.occupy(player, SANDSTORM_TICKS);
				WeaponSwings.show(player, WeaponMotionPayload.SANDSTORM, true);
				WeaponSwings.sound(player, SoundEvents.BRUSH_SAND, 1.5f, 0.7f);
			}
			default -> HammerThrow.launch(player, HammerThrow.Kind.BLADES);
		}
		return true;
	}

	static boolean tick(ServerPlayer player, Techniques.Run run) {
		return switch (run.technique) {
			case VANISH -> vanish(player, run);
			case FRENZY -> frenzy(player, run);
			case SANDSTORM -> {
				if (run.age() == SPREADS) {
					spread(player);
				}
				yield run.age() < SANDSTORM_TICKS;
			}
			default -> false;
		};
	}

	private static boolean vanish(ServerPlayer player, Techniques.Run run) {
		int age = run.age();
		LivingEntity target = run.target;
		boolean there = target.isAlive() && !target.isRemoved() && target.level() == run.level;
		if (age == BLINK) {
			Vec3 spot = there && player.distanceTo(target) < RANGE + 6.0 ? landing(player, target) : null;
			if (spot != null) {
				appear(player, run, spot);
			}
			WeaponSwings.show(player, WeaponMotionPayload.BACKSTAB, true);
		} else if (age == BLOW) {
			WeaponSwings.sound(player, SoundEvents.PLAYER_ATTACK_SWEEP, 0.8f, 1.2f);
			if (there && run.step == 1 && player.distanceTo(target) < 4.0 + target.getBbWidth()) {
				// the enemy may have begun to turn round: what counts is where the player came from
				float force = BACKSTAB_FORCE * (run.mark == 1 ? BEHIND_FORCE : 1.0f);
				WeaponSwings.hit(player, List.of(target), force, 1.0f, 0.0);
				if (run.mark == 1) {
					stabbed(player, target);
				}
			}
		}
		return age < BLINK + BACKSTAB_TICKS;
	}

	private static void appear(ServerPlayer player, Techniques.Run run, Vec3 spot) {
		Vec3 from = player.position();
		Vec3 eye = spot.add(0.0, player.getEyeHeight(), 0.0);
		Vec3 look = run.target.position().add(0.0, run.target.getBbHeight() * 0.6, 0.0).subtract(eye);
		float yaw = (float) Math.toDegrees(Math.atan2(-look.x, look.z));
		float pitch = (float) Math.clamp(-Math.toDegrees(Math.atan2(look.y, look.horizontalDistance())), -50.0, 50.0);
		player.connection.teleport(new PositionMoveRotation(spot, Vec3.ZERO, yaw, pitch), Set.of());
		player.fallDistance = 0.0;
		run.step = 1;
		run.mark = isBehind(player, run.target) ? 1 : 0;
		Techniques.show(player, TechniqueShowPayload.APPEAR, from, spot, yaw, 1.0f, 0);
		run.level.sendParticles(sand(), from.x, from.y + 0.9, from.z, 25, 0.3, 0.6, 0.3, 0.0);
		run.level.sendParticles(sand(), spot.x, spot.y + 0.9, spot.z, 15, 0.3, 0.6, 0.3, 0.0);
		run.level.playSound(null, spot.x, spot.y, spot.z, SoundEvents.SAND_PLACE, SoundSource.PLAYERS, 1.2f, 0.8f);
	}

	private static boolean frenzy(ServerPlayer player, Techniques.Run run) {
		int age = run.age();
		if (run.step < CUTS.length && age >= CUTS[run.step]) {
			run.step++;
			WeaponSwings.sound(player, SoundEvents.PLAYER_ATTACK_SWEEP, 0.5f, 1.4f + run.step * 0.05f);
			WeaponSwings.cuts(player, 3.2, 65.0, CUT_FORCE);
		} else if (age == LAST_CUT) {
			WeaponSwings.sound(player, SoundEvents.PLAYER_ATTACK_SWEEP, 1.0f, 0.8f);
			WeaponSwings.sound(player, SoundEvents.PLAYER_ATTACK_STRONG, 0.8f, 0.8f);
			WeaponSwings.cuts(player, 3.8, 50.0, LAST_FORCE);
		}
		return age < FRENZY_TICKS;
	}

	/** Shows and lets be heard that a cut came from behind. */
	static void stabbed(ServerPlayer player, LivingEntity enemy) {
		player.level().sendParticles(ParticleTypes.CRIT, enemy.getX(), enemy.getY(0.6), enemy.getZ(), 8, 0.2, 0.3, 0.2, 0.25);
		player.level().playSound(null, enemy.getX(), enemy.getY(), enemy.getZ(), SoundEvents.PLAYER_ATTACK_CRIT, SoundSource.PLAYERS, 0.6f, 1.1f);
	}

	// ------------------------------------------------------------------ where to come out of the sand

	/** Right behind the enemy, or a little to the side, nearer, higher or lower where there is no room; beside it if it has its back to a wall; null if there is no room at all. */
	static Vec3 landing(ServerPlayer player, LivingEntity target) {
		Vec3 behind = landing(player, target, 0.0f, 30.0f, -30.0f, 60.0f, -60.0f);
		return behind != null ? behind : landing(player, target, 95.0f, -95.0f, 120.0f, -120.0f);
	}

	private static Vec3 landing(ServerPlayer player, LivingEntity target, float... sides) {
		double half = target.getBbWidth() / 2.0;
		for (double away : new double[] {DISTANCE + half, 1.2 + half}) {
			for (double up : new double[] {0.0, 1.0, -1.0}) {
				for (float side : sides) {
					Vec3 spot = target.position().add(Vec3.directionFromRotation(0.0f, target.yBodyRot + 180.0f + side).scale(away)).add(0.0, up, 0.0);
					if (free(player, target, spot)) {
						return spot;
					}
				}
			}
		}
		return null;
	}

	private static boolean free(ServerPlayer player, LivingEntity target, Vec3 spot) {
		ServerLevel level = player.level();
		AABB box = player.getDimensions(player.getPose()).makeBoundingBox(spot);
		Vec3 eye = spot.add(0.0, player.getEyeHeight(), 0.0);
		return level.noCollision(player, box) && level.getWorldBorder().isWithinBounds(box) && level.getBlockStates(box).noneMatch(s -> s.getFluidState().is(FluidTags.LAVA))
				&& ThunderDash.clear(player, player.getEyePosition(), eye) && ThunderDash.clear(player, eye, target.getBoundingBox().getCenter())
				&& (player.isInWater() || player.getAbilities().flying || floor(player, spot));
	}

	/** Not over an abyss, nor over lava. */
	private static boolean floor(ServerPlayer player, Vec3 spot) {
		var below = player.level().clip(new ClipContext(spot.add(0.0, 0.1, 0.0), spot.add(0.0, -4.0, 0.0), ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, player));
		return below.getType() == HitResult.Type.BLOCK && !player.level().getFluidState(below.getBlockPos()).is(FluidTags.LAVA);
	}

	// ------------------------------------------------------------------ the cloud

	private static BlockParticleOption sand() {
		return new BlockParticleOption(ParticleTypes.FALLING_DUST, Blocks.SAND.defaultBlockState());
	}

	private static void spread(ServerPlayer player) {
		ServerLevel level = player.level();
		Vec3 at = player.position();
		CLOUDS.add(new Cloud(level, at, player, level.getGameTime() + CLOUD_TICKS));
		Techniques.show(player, TechniqueShowPayload.CLOUD, at, at, player.getYRot(), 1.0f, CLOUD_TICKS);
		WeaponSwings.sound(player, SoundEvents.SAND_BREAK, 1.6f, 0.5f);
		WeaponSwings.sound(player, SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), 0.8f, 0.6f);
		level.sendParticles(sand(), at.x, at.y + 1.0, at.z, 120, 1.8, 0.9, 1.8, 0.0);
		for (Mob mob : enemies(level, at, player, LOST_RANGE)) {
			lose(mob, LOST_TICKS);
		}
	}

	private static List<Mob> enemies(ServerLevel level, Vec3 at, Player player, double range) {
		return level.getEntitiesOfClass(Mob.class, AABB.ofSize(at.add(0.0, 1.0, 0.0), range * 2.0, 8.0, range * 2.0),
				mob -> WeaponSwings.flat(mob.position().subtract(at)).length() <= range && Targets.mayHit(player, mob) && canLose(mob));
	}

	/** Bosses see through it. */
	private static boolean canLose(Mob mob) {
		return !(mob instanceof Boss) && !mob.is(ConventionalEntityTypeTags.BOSSES);
	}

	private static void lose(Mob mob, int ticks) {
		LOST.merge(mob, mob.level().getGameTime() + ticks, Math::max);
		forget(mob);
		mob.getNavigation().stop();
	}

	private static void forget(Mob mob) {
		mob.setTarget(null);
		if (mob.getBrain().hasMemoryValue(MemoryModuleType.ATTACK_TARGET)) {
			mob.getBrain().eraseMemory(MemoryModuleType.ATTACK_TARGET);
		}
	}

	private static boolean tick(Cloud cloud) {
		long left = cloud.until - cloud.level.getGameTime();
		if (left % 5 == 0) {
			cloud.level.sendParticles(sand(), cloud.at.x, cloud.at.y + 1.0, cloud.at.z, 12, 1.6, 0.8, 1.6, 0.0);
			if (left > 10) {
				for (Mob mob : enemies(cloud.level, cloud.at, cloud.player, INSIDE)) {
					lose(mob, INSIDE_TICKS);
				}
			}
		}
		return left > 0;
	}
}
