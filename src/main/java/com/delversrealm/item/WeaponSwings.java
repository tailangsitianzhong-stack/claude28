package com.delversrealm.item;

import com.delversrealm.DelversRealm;
import com.delversrealm.mixin.LivingEntityAccessor;
import com.delversrealm.network.WeaponMotionPayload;
import com.delversrealm.network.WeaponSwingPayload;
import com.delversrealm.network.WhipPayload;
import com.delversrealm.sound.ModSounds;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.UseCooldown;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The left click with the weapons of the realms: swings that follow one another at the weapon's own pace while the key is
 * held or clicked, each of them at full strength, and strike everybody in front. The whip and the hammer have further
 * strokes, each with a key of its own. The client asks for each swing.
 */
public final class WeaponSwings {
	/** So long after a swing, the next one still comes from the other side. */
	public static final int CHAIN = 10;
	/** A swing may be asked for this much too early, as ticks of client and server are not in step. */
	private static final int EARLY = 3;
	/** From here on it is the tip of the whip that strikes, and how much harder. */
	public static final double TIP_FROM = 4.0;
	public static final float TIP_FORCE = 1.4f;
	/** Where the great hammer comes down, and how far around that it is felt. */
	public static final double SMASH_AHEAD = 2.1;
	public static final double SMASH_RADIUS = 2.4;

	/** Steps that ask for the strokes with keys of their own instead of the next one of the left click. */
	public static final int SECOND = -1;
	public static final int THIRD = -2;
	/** The keys that only techniques have: the one for the weapon's skill, and the use key. */
	public static final int SKILL = -3;
	public static final int USE = -4;
	/** From the start of one flurry of the whip to the next, in ticks. */
	public static final int FLURRY_COOLDOWN = 100;

	public enum Style {
		THUNDER(11, 3, 3.0, 50.0, 0.3f, WeaponMotionPayload.SLASH),
		SUN(18, 8, 3.2, 80.0, RealmWeapons.CLEAVE_SHARE, WeaponMotionPayload.SWING1, WeaponMotionPayload.SWING2),
		SCYTHE(12, 5, 3.6, 75.0, 0.5f, WeaponMotionPayload.REAP, WeaponMotionPayload.REAP_BACK),
		/** Far but narrow: through all that stand in line. */
		TRIDENT(11, 4, 4.2, 22.0, 0.6f, WeaponMotionPayload.THRUST),
		/** Straight ahead; with other keys all across, or a flurry with a last lash ahead; hardest at the tip. */
		WHIP(0.7f, 1, new Stroke(WeaponMotionPayload.LASH, 15, new Blow(7, 6.5, 22.0, 1.0f)),
				new Stroke(WeaponMotionPayload.SWEEP, 17, new Blow(6, 5.0, 85.0, 1.0f)),
				new Stroke(WeaponMotionPayload.FLURRY, 33, new Blow(5, 5.0, 45.0, 0.5f), new Blow(8, 5.0, 45.0, 0.5f), new Blow(12, 5.0, 45.0, 0.5f),
						new Blow(15, 5.0, 45.0, 0.5f), new Blow(23, 6.5, 22.0, 1.0f))),
		/** All across; with another key down on the ground, where it shakes everybody around. */
		HAMMER(0.7f, 1, new Stroke(WeaponMotionPayload.KNOCK, 19, new Blow(8, 3.5, 80.0, 1.0f)),
				new Stroke(WeaponMotionPayload.SMASH, 25, new Blow(12, SMASH_AHEAD + SMASH_RADIUS, 45.0, 1.5f))),
		/** Two blades, one after the other: fast, near, and hardest from behind. */
		TWIN(7, 2, 3.0, 70.0, 0.6f, WeaponMotionPayload.TWIN1, WeaponMotionPayload.TWIN2, WeaponMotionPayload.TWIN3, WeaponMotionPayload.TWIN4),
		/** Not what a bow is made for: it keeps enemies off. */
		BOW(0.6f, 2, new Stroke(WeaponMotionPayload.SWIPE1, 9, new Blow(3, 3.0, 75.0, 0.7f)), new Stroke(WeaponMotionPayload.SWIPE2, 9, new Blow(3, 3.0, 75.0, 0.7f))),
		/** Slow, and through everybody in front of it with all its weight. */
		AXE(1.0f, 2, new Stroke(WeaponMotionPayload.CLEAVE1, 24, new Blow(10, 4.0, 90.0, 1.0f)), new Stroke(WeaponMotionPayload.CLEAVE2, 23, new Blow(10, 4.0, 90.0, 1.0f))),
		/** Strikes nobody itself: each time a ball of fire leaves it, see {@link SoulBall}. */
		STAFF(13, 4, 0.0, 0.0, 0.0f, WeaponMotionPayload.BOLT1, WeaponMotionPayload.BOLT2);

		/** From the first swing to the next and until its blade gets there, in ticks. */
		public final int pace;
		public final int blow;
		/** The part of the damage that everybody but the first one struck takes; Sweeping Edge adds to it. */
		private final float share;
		/** Its strokes: first those of the left click, taking turns, then those with keys of their own. */
		private final List<Stroke> strokes;
		private final int turns;

		Style(int pace, int blow, double range, double halfAngle, float share, int... motions) {
			this(share, motions.length, Arrays.stream(motions).mapToObj(motion -> new Stroke(motion, pace, new Blow(blow, range, halfAngle, 1.0f))).toArray(Stroke[]::new));
		}

		Style(float share, int turns, Stroke... strokes) {
			this.pace = strokes[0].length;
			this.blow = strokes[0].blows[0].at;
			this.share = share;
			this.strokes = List.of(strokes);
			this.turns = turns;
		}

		/** The one that comes {@code step} after the first, or for {@link #SECOND} and {@link #THIRD} the one with that key; null if there is none. */
		public Stroke stroke(int step) {
			if (step >= 0) {
				return strokes.get(step % turns);
			}
			int own = turns - 1 - step;
			return own > 0 && own < strokes.size() ? strokes.get(own) : null;
		}

		/** Null for anything but the weapons of the realms. */
		public static Style of(ItemStack stack) {
			Item item = stack.getItem();
			return item == ModItems.THUNDER_SWORD ? THUNDER : item == ModItems.SUN_GREATSWORD ? SUN : item == ModItems.UMBRAL_SCYTHE ? SCYTHE
					: item == ModItems.POSEIDON_TRIDENT ? TRIDENT : item == ModItems.VERDANT_WHIP ? WHIP
					: item == ModItems.PRISM_HAMMER ? HAMMER : item == ModItems.SAND_KING_TWINBLADES ? TWIN : item == ModItems.MIST_LONGBOW ? BOW
					: item == ModItems.WITHERED_KING_AXE ? AXE : item == ModItems.SOULFIRE_STAFF ? STAFF : null;
		}

		/** Whether it takes both hands, so that the other one cannot do anything. */
		public boolean twoHanded() {
			return this != THUNDER && this != WHIP;
		}
	}

	/** When it strikes after the start of the stroke (in ticks), how far, how wide to either side (in degrees) and with what part of the damage. */
	public record Blow(int at, double range, double halfAngle, float force) {}

	/** A motion that takes so many ticks, with the blows in it. */
	public record Stroke(int motion, int length, Blow... blows) {}

	private static final class Swing {
		final Style style;
		final Stroke stroke;
		final long start;
		final int aimed;
		/** The next of its blows, and the next one that is to be heard coming. */
		int next;
		int heard;

		Swing(Style style, Stroke stroke, long start, int aimed) {
			this.style = style;
			this.stroke = stroke;
			this.start = start;
			this.aimed = aimed;
		}
	}

	private interface ToFloatFunction<T> {
		float applyAsFloat(T of);
	}

	private static final class State {
		/** The swing under way, until it has struck for the last time. */
		Swing swing;
		/** From when on the next one may start. */
		long free;
		/** One that was asked for too early, because the server lags behind: its step and whom it is aimed at. */
		int[] next;
	}

	private static final Identifier LIGHT_BLOW = DelversRealm.id("light_blow");
	private static final Map<UUID, State> STATES = new HashMap<>();

	/** Only there to ask the game how long the wait for the next flurry still is. */
	private static ItemStack timer;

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

	private static ItemStack timer() {
		if (timer == null) {
			timer = new ItemStack(Items.VINE);
			timer.set(DataComponents.USE_COOLDOWN, new UseCooldown(FLURRY_COOLDOWN / 20.0f, Optional.of(DelversRealm.id("whip_flurry"))));
		}
		return timer;
	}

	/** The part of the wait for the next flurry of the whip that is left, from 1 to 0; known to both sides. */
	public static float waiting(Player player, float partialTick) {
		return player.getCooldowns().getCooldownPercent(timer(), partialTick);
	}

	/** Starts a swing with the weapon in the player's hand; false if it cannot start now (it does so by itself if that is soon). */
	public static boolean swing(ServerPlayer player, int step, int aimed) {
		Style style = Style.of(player.getMainHandItem());
		if (style == null || player.isSpectator() || !player.isAlive() || player.isUsingItem() || ThunderDash.isDashing(player)
				|| style == Style.TRIDENT && TridentThrow.isAway(player) || HammerThrow.throwsIt(style) && HammerThrow.isAway(player)) {
			return false;
		}
		Stroke stroke = style.stroke(step);
		boolean flurry = stroke != null && stroke.motion == WeaponMotionPayload.FLURRY;
		if (stroke == null || flurry && waiting(player, 0.0f) * FLURRY_COOLDOWN > EARLY) {
			return false;
		}
		State state = STATES.computeIfAbsent(player.getUUID(), id -> new State());
		long now = player.level().getGameTime();
		if (now < state.free - EARLY) {
			state.next = new int[] {step, aimed};
			return false;
		}
		state.next = null;
		if (flurry) {
			player.getCooldowns().addCooldown(timer(), FLURRY_COOLDOWN);
		}
		state.swing = new Swing(style, stroke, now, aimed);
		state.free = now + stroke.length;
		show(player, stroke.motion, false);
		return true;
	}

	/** Whether a swing (or anything else the player has been doing with the weapon) is over, as good as. */
	static boolean isFree(ServerPlayer player) {
		State state = STATES.get(player.getUUID());
		return state == null || player.level().getGameTime() >= state.free - EARLY;
	}

	/** No swing for so many ticks: the player does something else with the weapon. What has been swung still strikes, but a flurry ends. */
	static void occupy(ServerPlayer player, int ticks) {
		State state = STATES.computeIfAbsent(player.getUUID(), id -> new State());
		state.free = player.level().getGameTime() + ticks;
		if (state.swing != null && state.swing.stroke.blows.length > 1) {
			state.swing = null;
		}
	}

	private static boolean tick(ServerPlayer player, State state) {
		long now = player.level().getGameTime();
		if (state.swing != null) {
			approach(player, state.swing, now);
		}
		if (state.swing != null && now - state.swing.start >= state.swing.stroke.blows[state.swing.next].at) {
			Swing swing = state.swing;
			Blow blow = swing.stroke.blows[swing.next++];
			boolean held = Style.of(player.getMainHandItem()) == swing.style;
			if (!held || swing.next == swing.stroke.blows.length) {
				state.swing = null;
			}
			if (held) {
				strike(player, swing, blow);
			}
		}
		if (state.next != null && now >= state.free) {
			int[] next = state.next;
			state.next = null;
			swing(player, next[0], next[1]);
		}
		return state.swing != null || state.next != null || now < state.free;
	}

	/** The sound of a swing begins before the blow, the earlier the heavier the weapon, and is at its loudest with it. */
	private static void approach(ServerPlayer player, Swing swing, long now) {
		ModSounds.Entry own = Style.of(player.getMainHandItem()) == swing.style ? own(player.getMainHandItem(), "swing") : null;
		if (own == null || swing.heard >= swing.stroke.blows.length) {
			return;
		}
		int at = swing.stroke.blows[swing.heard].at;
		if (now - swing.start >= at - own.ticks()) {
			swing.heard++;
			sound(player, own.event(), 1.0f, Math.max(1.0f, own.ticks() / (float) at) * (0.97f + player.getRandom().nextFloat() * 0.06f));
		}
	}

	private static void strike(ServerPlayer player, Swing swing, Blow blow) {
		Style style = swing.style;
		ItemStack weapon = player.getMainHandItem();
		boolean flaming = style == Style.SUN && SunCombo.flaming(weapon, player.level().getGameTime());
		if (style == Style.STAFF) {
			SoulBall.leaves(player, swing.stroke.motion == WeaponMotionPayload.BOLT2);
			return;
		}
		if (style == Style.TWIN) {
			cuts(player, reached(player, blow.range, blow.halfAngle, swing.aimed), blow.force);
			return;
		}
		boolean smash = swing.stroke.motion == WeaponMotionPayload.SMASH;
		List<LivingEntity> struck = hit(player, smash ? SunCombo.slammed(player, SMASH_AHEAD, SMASH_RADIUS)
				: reached(player, flaming ? SunCombo.FLAME_SWING_RANGE : blow.range, blow.halfAngle, swing.aimed), e -> blow.force * force(player, style, e),
				flaming ? 1.0f : style.share, 0.4);
		if (style == Style.WHIP && struck.stream().anyMatch(e -> force(player, style, e) > 1.0f)) {
			sound(player, "verdant_whip.tip", 1.0f);
		}
		if (style == Style.WHIP) {
			snap(player, struck, swing.stroke.blows.length > 1 && blow.force < 1.0f || swing.stroke.motion == WeaponMotionPayload.SWEEP ? 0.0 : blow.range - 0.5);
		}
		if (style == Style.SUN) {
			SunCombo.landed(player, weapon, struck);
		}
		if (style == Style.HAMMER) {
			heavy(player, struck, smash);
		}
	}

	/** A cut of one of the twin blades, at those it reaches. */
	static void cuts(ServerPlayer player, double range, double halfAngle, float force) {
		cuts(player, reached(player, range, halfAngle, -1), force);
	}

	/** They follow one another so fast that each may push only a little, or nobody would stay in reach. */
	private static void cuts(ServerPlayer player, List<LivingEntity> reached, float force) {
		Map<LivingEntity, Vec3> moving = new HashMap<>();
		reached.forEach(enemy -> moving.put(enemy, enemy.getDeltaMovement()));
		List<LivingEntity> behind = reached.stream().filter(enemy -> SandDance.isBehind(player, enemy)).toList();
		for (LivingEntity enemy : hit(player, reached, e -> behind.contains(e) ? force * SandDance.BEHIND_FORCE : force, Style.TWIN.share, 0.0)) {
			if (!(enemy instanceof Player)) {
				enemy.setDeltaMovement(moving.get(enemy).lerp(enemy.getDeltaMovement(), 0.25));
			}
			if (behind.contains(enemy)) {
				SandDance.stabbed(player, enemy);
			}
		}
	}

	/** What the great hammer strikes flies: far away from a blow across, up from one on the ground. */
	private static void heavy(ServerPlayer player, List<LivingEntity> struck, boolean smash) {
		for (LivingEntity enemy : struck) {
			enemy.knockback(smash ? 0.3 : 1.0, player.getX() - enemy.getX(), player.getZ() - enemy.getZ());
			if (smash) {
				HammerWave.throwUp(enemy, 0.5);
			}
		}
		if (smash) {
			Vec3 at = player.position().add(Vec3.directionFromRotation(0.0f, player.getYRot()).scale(SMASH_AHEAD));
			HammerWave.splinters(player.level(), at, 30, 1.0);
			sound(player, "prism_hammer.smash", 1.0f);
		}
	}

	/** Shows how the lash cracks on those it struck, or if there are none, so far ahead (0 for not at all). */
	private static void snap(ServerPlayer player, List<LivingEntity> struck, double ahead) {
		for (LivingEntity enemy : struck) {
			send(player, new WhipPayload(player.getId(), WhipPayload.SNAP, enemy.position().add(0.0, enemy.getBbHeight() * 0.55, 0.0), player.getYRot()), true);
		}
		if (struck.isEmpty() && ahead > 0.0) {
			Vec3 from = player.getEyePosition().add(0.0, -0.4, 0.0);
			Vec3 tip = ScytheReap.clip(player, from, from.add(player.getLookAngle().scale(ahead)));
			send(player, new WhipPayload(player.getId(), WhipPayload.SNAP, tip, player.getYRot()), true);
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
				var attribute = player.getAttribute(Attributes.ATTACK_DAMAGE);
				if (force < 1.0f) {
					attribute.addTransientModifier(new AttributeModifier(LIGHT_BLOW, force - 1.0f, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
				}
				player.attack(enemy);
				attribute.removeModifier(LIGHT_BLOW);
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

	/** One of the weapon sounds of the mod's own, at a place; louder than 1 it carries farther. */
	static void sound(ServerLevel level, Vec3 at, String own, float volume, float pitch) {
		level.playSound(null, at.x, at.y, at.z, ModSounds.get("weapon." + own), SoundSource.PLAYERS, volume, pitch);
	}

	/** One of the weapon sounds of the mod's own. */
	static void sound(ServerPlayer player, String own, float pitch) {
		sound(player, ModSounds.get("weapon." + own), 1.0f, pitch);
	}

	/** What this weapon sounds like when it does that, or null if it has no sound for it. */
	public static ModSounds.Entry own(ItemStack weapon, String what) {
		return Style.of(weapon) == null ? null : ModSounds.find("weapon." + BuiltInRegistries.ITEM.getKey(weapon.getItem()).getPath() + "." + what);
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
