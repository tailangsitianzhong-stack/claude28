package com.delversrealm.item;

import com.delversrealm.DelversRealm;
import com.delversrealm.enemy.Immunity;
import com.delversrealm.sound.ModSounds;
import java.util.Comparator;
import java.util.List;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * What the weapons made from the ores of the three dimensions do besides hurting. How they are swung is in {@link WeaponSwings}.
 * Everything here runs on the server.
 */
public final class RealmWeapons {
	/** Thunder sword: every so many hits lightning jumps from the target to others around it. */
	public static final int THUNDER_HITS = 4;
	public static final int THUNDER_TARGETS = 3;
	public static final double THUNDER_RANGE = 6.0;
	public static final float THUNDER_DAMAGE = 5.0f;
	/** Sun greatsword ({@link SunCombo}): share of the damage that those take who are not aimed at, and how long all burn. */
	public static final float CLEAVE_SHARE = 0.6f;
	public static final float BURN_SECONDS = 4.0f;
	/** Umbral scythe ({@link ScytheReap} sends its cuts flying): health for each kill. In dungeons it comes out of the limited healing like any other. */
	public static final float REAP_HEALING = 4.0f;

	/** Hits since the last lightning. */
	private static final AttachmentType<Integer> CHARGE = AttachmentRegistry.create(DelversRealm.id("thunder_charge"));

	private RealmWeapons() {}

	public static void init() {
		WeaponSwings.init();
		ThunderDash.init();
		SunCombo.init();
		Techniques.init();
		ScytheReap.init();
		TridentThrow.init();
		TridentRush.init();
		WhipPull.init();
		WhipThorns.init();
		HammerWave.init();
		HammerThrow.init();
		// a weapon that takes both hands leaves none for what is in the other: no torches placed while waiting for the next cut
		UseItemCallback.EVENT.register((player, level, hand) -> handsFull(player, hand) ? InteractionResult.FAIL : InteractionResult.PASS);
		UseBlockCallback.EVENT.register((player, level, hand, hit) -> handsFull(player, hand) ? InteractionResult.FAIL : InteractionResult.PASS);
		ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
			if (source.getEntity() instanceof ServerPlayer player && source.getDirectEntity() == player
					&& player.isAlive() && player.getMainHandItem().is(ModItems.UMBRAL_SCYTHE)) {
				reap(player, entity);
			}
		});
	}

	private static boolean handsFull(Player player, InteractionHand hand) {
		WeaponSwings.Style style = WeaponSwings.Style.of(player.getMainHandItem());
		return hand == InteractionHand.OFF_HAND && style != null && style.twoHanded() && !player.isSpectator();
	}

	/** Called after {@code player} struck {@code target} in close combat and hurt it. */
	public static void onHit(ServerPlayer player, Entity target, boolean fullStrength) {
		if (!fullStrength) {
			return;
		}
		if (player.getMainHandItem().is(ModItems.THUNDER_SWORD)) {
			charge(player, target);
		}
	}

	/** Those near {@code centre} that the blow may go on to. */
	private static List<LivingEntity> others(ServerPlayer player, Entity centre, Entity target, double range) {
		return player.level().getEntitiesOfClass(LivingEntity.class, centre.getBoundingBox().inflate(range),
				e -> e != target && Targets.mayHit(player, e) && e.distanceTo(centre) <= range && e.hasLineOfSight(centre));
	}

	private static void charge(ServerPlayer player, Entity target) {
		ServerLevel level = player.level();
		int hits = Math.min(player.getAttachedOrElse(CHARGE, 0) + 1, THUNDER_HITS);
		player.setAttached(CHARGE, hits);
		level.sendParticles(ParticleTypes.ELECTRIC_SPARK, target.getX(), target.getY(0.6), target.getZ(), hits * 3, 0.3, 0.3, 0.3, 0.1);
		if (hits < THUNDER_HITS) {
			return;
		}
		List<LivingEntity> struck = others(player, target, target, THUNDER_RANGE).stream()
				.filter(e -> !Immunity.LIGHTNING.covers(e))
				.sorted(Comparator.comparingDouble(e -> e.distanceToSqr(target))).limit(THUNDER_TARGETS).toList();
		if (struck.isEmpty()) {
			return; // stays charged until there is somebody to jump to
		}
		player.setAttached(CHARGE, 0);
		Vec3 from = target.position().add(0.0, target.getBbHeight() * 0.6, 0.0);
		for (LivingEntity enemy : struck) {
			arc(level, from, enemy.position().add(0.0, enemy.getBbHeight() * 0.6, 0.0));
			enemy.hurtServer(level, level.damageSources().playerAttack(player), THUNDER_DAMAGE);
		}
		level.playSound(null, target.blockPosition(), ModSounds.get("weapon.thunder_sword.chain"), SoundSource.PLAYERS, 1.0f, 1.0f);
	}

	private static void arc(ServerLevel level, Vec3 from, Vec3 to) {
		int steps = Math.max(2, (int) (from.distanceTo(to) * 5.0));
		for (int i = 0; i <= steps; i++) {
			// ragged in the middle, exact at both ends
			double wobble = i == 0 || i == steps ? 0.0 : 0.12;
			Vec3 p = from.lerp(to, (double) i / steps);
			level.sendParticles(ParticleTypes.ELECTRIC_SPARK, p.x, p.y, p.z, 2, wobble, wobble, wobble, 0.0);
		}
	}

	private static void reap(ServerPlayer player, LivingEntity killed) {
		if (player.getHealth() >= player.getMaxHealth()) {
			return;
		}
		player.heal(REAP_HEALING);
		ServerLevel level = player.level();
		level.sendParticles(ParticleTypes.SOUL, killed.getX(), killed.getY(0.5), killed.getZ(), 6, 0.3, 0.3, 0.3, 0.03);
		level.sendParticles(ParticleTypes.HEART, player.getX(), player.getY() + 1.6, player.getZ(), 2, 0.3, 0.2, 0.3, 0.0);
		level.playSound(null, player.blockPosition(), SoundEvents.SOUL_ESCAPE.value(), SoundSource.PLAYERS, 1.0f, 1.0f);
	}
}
