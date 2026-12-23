package com.delversrealm.item;

import com.delversrealm.mixin.LivingEntityAccessor;
import com.delversrealm.network.WeaponMotionPayload;
import com.delversrealm.network.WeaponSwingPayload;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The left click with the weapons of the realms: swings that follow one another at the weapon's own pace while the key is
 * held or clicked, each of them at full strength, and strike everybody in front. The client asks for each swing.
 */
public final class WeaponSwings {
	/** So long after a swing, the next one still comes from the other side. */
	public static final int CHAIN = 10;
	/** A swing may be asked for this much too early, as ticks of client and server are not in step. */
	private static final int EARLY = 3;
	/** From here on it is the tip of the whip that strikes, and how much harder. */
	public static final double TIP_FROM = 4.0;
	public static final float TIP_FORCE = 1.4f;

	public enum Style {
		THUNDER(11, 3, 3.0, 50.0, 0.3f, WeaponMotionPayload.SLASH),
		SUN(18, 8, 3.2, 80.0, RealmWeapons.CLEAVE_SHARE, WeaponMotionPayload.SWING1, WeaponMotionPayload.SWING2),
		SCYTHE(12, 5, 3.6, 75.0, 0.5f, WeaponMotionPayload.REAP, WeaponMotionPayload.REAP_BACK),
		/** Far but narrow: through all that stand in line. */
		TRIDENT(11, 4, 4.2, 22.0, 0.6f, WeaponMotionPayload.THRUST),
		/** To and fro across everything in front, hardest at the tip. */
		WHIP(13, 5, 6.0, 40.0, 0.7f, WeaponMotionPayload.LASH, WeaponMotionPayload.LASH_BACK);

		/** From one swing to the next and until the blade gets there, in ticks. */
		public final int pace;
		public final int blow;
		private final double range;
		/** To either side of where the player looks, in degrees. */
		private final double halfAngle;
		/** The part of the damage that everybody but the first one struck takes; Sweeping Edge adds to it. */
		private final float share;
		/** Its motions, taking turns. */
		public final int[] motions;

		Style(int pace, int blow, double range, double halfAngle, float share, int... motions) {
			this.pace = pace;
			this.blow = blow;
			this.range = range;
			this.halfAngle = halfAngle;
			this.share = share;
			this.motions = motions;
		}

		/** Null for anything but the weapons of the realms. */
		public static Style of(ItemStack stack) {
			Item item = stack.getItem();
			return item == ModItems.THUNDER_SWORD ? THUNDER : item == ModItems.SUN_GREATSWORD ? SUN : item == ModItems.UMBRAL_SCYTHE ? SCYTHE
					: item == ModItems.POSEIDON_TRIDENT ? TRIDENT : item == ModItems.VERDANT_WHIP ? WHIP : null;
		}

		/** Whether it takes both hands, so that the other one cannot do anything. */
		public boolean twoHanded() {
			return this != THUNDER && this != WHIP;
		}
	}

	private record Swing(Style style, long start, int aimed) {}

	private interface ToFloatFunction<T> {
		float applyAsFloat(T of);
	}

	private static final class State {
		/** The swing under way, until it has struck. */
		Swing swing;
		/** From when on the next one may start. */
		long free;
		/** One that was asked for too early, because the server lags behind: its step and whom it is aimed at. */
		int[] next;
	}

	private static final Map<UUID, State> STATES = new HashMap<>();

	private WeaponSwings() {}

	public static void init() {
		PayloadTypeRegistry.serverboundPlay().register(WeaponSwingPayload.TYPE, WeaponSwingPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(WeaponMotionPayload.TYPE, WeaponMotionPayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(WeaponSwingPayload.TYPE, (payload, context) -> swing(context.player(), payload.step(), payload.aimed()));
		ServerTickEvents.END_SERVER_TICK.register(server -> STATES.entrySet().removeIf(entry -> {
			ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
			return player == null || !player.isAlive() || !tick(player, entry.getValue());
		}));
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> STATES.clear());
	}

	/** Starts a swing with the weapon in the player's hand; false if it cannot start now (it does so by itself if that is soon). */
	public static boolean swing(ServerPlayer player, int step, int aimed) {
		Style style = Style.of(player.getMainHandItem());
		if (style == null || player.isSpectator() || !player.isAlive() || player.isUsingItem() || ThunderDash.isDashing(player)
				|| style == Style.TRIDENT && TridentThrow.isAway(player)) {
			return false;
		}
		State state = STATES.computeIfAbsent(player.getUUID(), id -> new State());
		long now = player.level().getGameTime();
		if (now < state.free - EARLY) {
			state.next = new int[] {step, aimed};
			return false;
		}
		state.next = null;
		state.swing = new Swing(style, now, aimed);
		state.free = now + style.pace;
		show(player, style.motions[Math.floorMod(step, style.motions.length)], false);
		return true;
	}

	/** No swing for so many ticks: the player does something else with the weapon. What has been swung still strikes. */
	static void occupy(ServerPlayer player, int ticks) {
		STATES.computeIfAbsent(player.getUUID(), id -> new State()).free = player.level().getGameTime() + ticks;
	}

	private static boolean tick(ServerPlayer player, State state) {
		long now = player.level().getGameTime();
		if (state.swing != null && now - state.swing.start >= state.swing.style.blow) {
			Swing swing = state.swing;
			state.swing = null;
			if (Style.of(player.getMainHandItem()) == swing.style) {
				strike(player, swing);
			}
		}
		if (state.next != null && now >= state.free) {
			int[] next = state.next;
			state.next = null;
			swing(player, next[0], next[1]);
		}
		return state.swing != null || state.next != null || now < state.free;
	}

	private static void strike(ServerPlayer player, Swing swing) {
		Style style = swing.style;
		ItemStack weapon = player.getMainHandItem();
		boolean flaming = style == Style.SUN && SunCombo.flaming(weapon, player.level().getGameTime());
		sound(player, SoundEvents.PLAYER_ATTACK_SWEEP, style == Style.THUNDER || style == Style.TRIDENT || style == Style.WHIP ? 0.6f : 1.0f,
				style == Style.SUN ? 0.65f : style == Style.SCYTHE ? 0.8f : style == Style.TRIDENT ? 1.6f : style == Style.WHIP ? 1.8f : 1.3f);
		List<LivingEntity> struck = hit(player, reached(player, flaming ? SunCombo.FLAME_SWING_RANGE : style.range, style.halfAngle, swing.aimed), e -> force(player, style, e),
				flaming ? 1.0f : style.share, 0.4);
		if (style == Style.WHIP && struck.stream().anyMatch(e -> force(player, style, e) > 1.0f)) {
			sound(player, SoundEvents.FIREWORK_ROCKET_BLAST, 0.5f, 1.8f);
		}
		if (style == Style.SUN) {
			SunCombo.landed(player, weapon, struck);
		}
	}

	private static float force(Player player, Style style, LivingEntity enemy) {
		return style == Style.WHIP && flat(enemy.position().subtract(player.position())).length() - enemy.getBbWidth() / 2.0 >= TIP_FROM ? TIP_FORCE : 1.0f;
	}

	/** Those a swing reaches, the one aimed at (or else the one nearest to the middle of the view) first. */
	static List<LivingEntity> reached(Player player, double range, double halfAngle, int aimed) {
		Vec3 ahead = Vec3.directionFromRotation(0.0f, player.getYRot());
		return player.level().getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(range + 3.0, 3.0, range + 3.0),
						e -> Targets.mayHit(player, e) && inReach(player, ahead, e, range, halfAngle, e.getId() == aimed) && player.hasLineOfSight(e))
				.stream().sorted(first(player, ahead, aimed)).toList();
	}

	static Comparator<LivingEntity> first(Player player, Vec3 ahead, int aimed) {
		return Comparator.<LivingEntity>comparingInt(e -> e.getId() == aimed ? 0 : 1)
				.thenComparingDouble(e -> -flat(e.position().subtract(player.position())).normalize().dot(ahead));
	}

	private static boolean inReach(Player player, Vec3 ahead, LivingEntity enemy, double range, double halfAngle, boolean aimed) {
		AABB box = enemy.getBoundingBox();
		if (aimed && player.isWithinEntityInteractionRange(box, 1.0)) {
			return true; // whatever the crosshair was on, also above or below
		}
		if (box.maxY < player.getY() - 1.0 || box.minY > player.getY() + 2.6) {
			return false;
		}
		Vec3 to = flat(enemy.position().subtract(player.position()));
		double half = enemy.getBbWidth() / 2.0;
		double distance = to.length();
		return distance <= range + half
				&& (distance <= 1.2 + half || Math.toDegrees(Math.acos(Math.clamp(to.normalize().dot(ahead), -1.0, 1.0))) <= halfAngle);
	}

	/**
	 * Strikes all of them; the first one as if attacked directly, with everything the weapon is enchanted with, the others
	 * with {@code share} of the damage. Returns those it hurt.
	 */
	static List<LivingEntity> hit(ServerPlayer player, List<LivingEntity> reached, float force, float share, double push) {
		return hit(player, reached, e -> force, share, push);
	}

	private static List<LivingEntity> hit(ServerPlayer player, List<LivingEntity> reached, ToFloatFunction<LivingEntity> forces, float share, double push) {
		ServerLevel level = player.level();
		float others = Math.min(1.0f, share + (float) player.getAttributeValue(Attributes.SWEEPING_DAMAGE_RATIO));
		List<LivingEntity> hurt = new ArrayList<>();
		for (int i = 0; i < reached.size(); i++) {
			LivingEntity enemy = reached.get(i);
			float force = forces.applyAsFloat(enemy);
			float damage = (float) player.getAttributeValue(Attributes.ATTACK_DAMAGE) * force;
			float before = enemy.getHealth() + enemy.getAbsorptionAmount();
			enemy.invulnerableTime = 0; // the pace of the weapon is all there is to wait for
			if (i == 0) {
				((LivingEntityAccessor) player).delversrealm$setAttackStrengthTicker(100);
				player.attack(enemy);
				if (force > 1.0f && enemy.isAlive()) {
					enemy.invulnerableTime = 0;
					enemy.hurtServer(level, level.damageSources().playerAttack(player), damage * (1.0f - 1.0f / force));
				}
			} else if (enemy.hurtServer(level, level.damageSources().playerAttack(player), damage * others)) {
				enemy.knockback(push, player.getX() - enemy.getX(), player.getZ() - enemy.getZ());
			}
			if (enemy.getHealth() + enemy.getAbsorptionAmount() < before || !enemy.isAlive()) {
				hurt.add(enemy);
			}
		}
		return hurt;
	}

	static Vec3 flat(Vec3 v) {
		return v.multiply(1.0, 0.0, 1.0);
	}

	static void sound(ServerPlayer player, SoundEvent sound, float volume, float pitch) {
		player.level().playSound(null, player.getX(), player.getY(), player.getZ(), sound, SoundSource.PLAYERS, volume, pitch);
	}

	/** Shows everybody around a motion of the player, the player too unless the client has started it on its own. */
	static void show(ServerPlayer player, int motion, boolean own) {
		send(player, new WeaponMotionPayload(player.getId(), motion), own);
	}

	static void send(ServerPlayer player, CustomPacketPayload payload, boolean own) {
		for (ServerPlayer viewer : PlayerLookup.around(player.level(), player.position(), 64.0)) {
			if ((own || viewer != player) && ServerPlayNetworking.canSend(viewer, payload.type())) {
				ServerPlayNetworking.send(viewer, payload);
			}
		}
	}
}
