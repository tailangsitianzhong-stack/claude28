package com.delversrealm.client.weapon;

import com.delversrealm.DelversRealm;
import com.delversrealm.client.DelversRealmClient;
import com.delversrealm.item.HammerThrow;
import com.delversrealm.item.HammerWave;
import com.delversrealm.item.KingAxe;
import com.delversrealm.item.MistBow;
import com.delversrealm.item.SoulFire;
import com.delversrealm.item.ModItems;
import com.delversrealm.item.SandDance;
import com.delversrealm.item.ScytheReap;
import com.delversrealm.item.SunBreak;
import com.delversrealm.item.SunCombo;
import com.delversrealm.item.Swimming;
import com.delversrealm.item.Swimming.Shift;
import com.delversrealm.item.Technique;
import com.delversrealm.item.Techniques;
import com.delversrealm.item.ThunderDash;
import com.delversrealm.item.ThunderStorm;
import com.delversrealm.item.TridentRush;
import com.delversrealm.item.TridentThrow;
import com.delversrealm.item.UmbralStorm;
import com.delversrealm.item.WeaponSwings;
import com.delversrealm.item.WeaponSwings.Style;
import com.delversrealm.item.WhipPull;
import com.delversrealm.item.WhipThorns;
import com.delversrealm.network.BowPayload;
import com.delversrealm.client.SkyView;
import com.delversrealm.network.DashPayload;
import com.delversrealm.network.HammerPayload;
import com.delversrealm.network.ScytheSlashPayload;
import com.delversrealm.network.SnarePayload;
import com.delversrealm.network.SoulBallPayload;
import com.delversrealm.network.TechniquePayload;
import com.delversrealm.network.TechniqueShowPayload;
import com.delversrealm.network.TridentPayload;
import com.delversrealm.network.WeaponMotionPayload;
import com.delversrealm.network.WeaponSwingPayload;
import com.delversrealm.network.WhipPayload;
import com.delversrealm.storage.ModComponents;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.event.client.player.ClientPreAttackCallback;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;

/**
 * Weapons that players hold and swing in their own way: the client's part of the swings ({@link WeaponSwings}) and
 * how they and the techniques of these weapons look.
 */
public final class WeaponMotions {
	/** The motions of the dash, one after the other, with the ticks they start at. */
	private static final String[] DASH = {"dash_out", "dash_slash", "dash_return"};
	private static final int[] DASH_STARTS = {0, ThunderDash.BLINK, ThunderDash.BACK, ThunderDash.END};
	/** The same for the rush with the trident. */
	private static final String[] RUSH = {"dash_start", "dash_loop", "dash_end"};
	private static final int[] RUSH_STARTS = {0, TridentRush.LOOP, TridentRush.STOP, TridentRush.END};
	/** The camera takes this long to follow a blink, so that it is a rush and no cut. */
	private static final float GLIDE = 1.6f;

	/** A motion that nothing follows eases into the stance in so many ticks. */
	private static final float SETTLING = 4.0f;

	/** A weapon stays raised this long after the key was let go, until the server says that it comes down. */
	private static final int RAISED_FOR = 10;
	/** The signs of the force gathered in the hammer: from when on they show, and until when after it was let go, in ticks. */
	private static final int GATHERS = 6;
	private static final int GATHERED = 4;
	/** The middle of the hammer's head from the grip, in blocks. */
	private static final float HEAD = 14.0f / 16.0f;
	/** The small sun over the greatsword and the middle of the scythe's blade, from the grip as well. */
	private static final float SUN_AT = 44.0f / 16.0f;
	private static final float BLADE_AHEAD = 20.0f / 16.0f;
	private static final float BLADE_DOWN = 8.0f / 16.0f;
	/** After the breaking sun its flames go out from then on, and take so long for it. */
	private static final float FLAMES_OUT = 12.0f;
	private static final float FLAMES_SHRINK = 8.0f;

	/** The cloud of sand is so wide, from its middle, with a little room. */
	private static final double CLOUD = 3.8;
	/** The flurry of the twin blades: when the light of each cut shows, in ticks, how far it is tilted (left side up), and when that of the last one does. */
	private static final int[] FRENZY_AT = {1, 4, 6, 8, 10, 12, 14, 16};
	private static final float[] FRENZY_TILT = {0.0f, 0.0f, -40.0f, 40.0f, 40.0f, -40.0f, 0.0f, 0.0f};
	private static final int FRENZY_LAST = 22;

	/** The model of the flying cut is 3 blocks wide. */
	private static final float SLASH_SIZE = (float) ScytheReap.WIDTH / 3.0f;

	private enum Act {
		SLASH(Style.THUNDER, "slash", Style.THUNDER.pace, 3), DASH(Style.THUNDER, null, ThunderDash.END, 0),
		SWING1(Style.SUN, "swing1", Style.SUN.pace, 7), SWING2(Style.SUN, "swing2", Style.SUN.pace, 7),
		RAISE(Style.SUN, "slam", 0, 0), SLAM(Style.SUN, "slam", SunCombo.SLAM_TICKS, SunCombo.SLAM_BLOW), IGNITE(Style.SUN, "ignite", SunCombo.IGNITE_TICKS, 0),
		REAP(Style.SCYTHE, "reap", ScytheReap.LENGTH, 4), REAP_BACK(Style.SCYTHE, "reap_back", ScytheReap.LENGTH, 4),
		THRUST(Style.TRIDENT, "thrust", Style.TRIDENT.pace, 4), THROW(Style.TRIDENT, "throw", TridentThrow.THROW_TICKS, 0),
		CATCH(Style.TRIDENT, "catch", TridentThrow.CATCH_TICKS, 0), RUSH(Style.TRIDENT, null, TridentRush.END, 0),
		LASH(Style.WHIP, "lash", Style.WHIP.stroke(0).length(), 0), SWEEP(Style.WHIP, "sweep", Style.WHIP.stroke(WeaponSwings.SECOND).length(), 0),
		FLURRY(Style.WHIP, "flurry", Style.WHIP.stroke(WeaponSwings.THIRD).length(), 0),
		PULL(Style.WHIP, "lash", WhipPull.LENGTH, WhipPull.GRIP), BIND(Style.WHIP, "slam", WhipThorns.LENGTH, 0),
		KNOCK(Style.HAMMER, "sweep", Style.HAMMER.stroke(0).length(), 7), SMASH(Style.HAMMER, "slam", Style.HAMMER.stroke(WeaponSwings.SECOND).length(), 12),
		CHARGE(Style.HAMMER, "charge", 0, 0), BLAST(Style.HAMMER, "charge_swing", HammerWave.LENGTH, 4),
		HURL(Style.HAMMER, "throw", HammerThrow.THROW_TICKS, 0), CATCH_HAMMER(Style.HAMMER, "catch", HammerThrow.CATCH_TICKS, 0),
		STORM(Style.THUNDER, "flurry", ThunderStorm.STORM_TICKS, 0), SURGE(Style.THUNDER, "surge", ThunderStorm.SURGE_TICKS, 0),
		BLINK1(Style.THUNDER, "blink1", ThunderStorm.BLINK_TICKS, 0), BLINK2(Style.THUNDER, "blink2", ThunderStorm.BLINK_TICKS, 0),
		FISSURE(Style.SUN, "fissure", SunBreak.FISSURE_TICKS, SunBreak.FISSURE_BLOW),
		SUN_GATHER(Style.SUN, "charge", 0, 0), SUN_BREAK(Style.SUN, "sun_break", SunBreak.BREAK_TICKS, 0),
		WHIRL(Style.SCYTHE, "whirl_start", 0, 0), WHIRL_THROW(Style.SCYTHE, "whirl_throw", HammerThrow.THROW_TICKS, 0),
		CATCH_SCYTHE(Style.SCYTHE, "catch", HammerThrow.CATCH_TICKS, 0),
		UMBRAL_GATHER(Style.SCYTHE, "charge", 0, 0), GREAT_REAP(Style.SCYTHE, "great_reap", UmbralStorm.REAP_TICKS, 4),
		TWIN1(Style.TWIN, "slash1", Style.TWIN.pace, 1), TWIN2(Style.TWIN, "slash2", Style.TWIN.pace, 1),
		TWIN3(Style.TWIN, "slash3", Style.TWIN.pace, 1), TWIN4(Style.TWIN, "slash4", Style.TWIN.pace, 1),
		// waits a little longer than it takes for what follows
		VANISH(Style.TWIN, "vanish", SandDance.BLINK + 6, 0), BACKSTAB(Style.TWIN, "backstab", SandDance.BACKSTAB_TICKS, 1),
		FRENZY(Style.TWIN, "flurry", SandDance.FRENZY_TICKS, 0), SANDSTORM(Style.TWIN, "sandstorm", SandDance.SANDSTORM_TICKS, 0),
		BLADES(Style.TWIN, "throw", HammerThrow.Kind.BLADES.throwTicks(), 0), CATCH_BLADES(Style.TWIN, "catch", HammerThrow.Kind.BLADES.catchTicks(), 0),
		SWIPE1(Style.BOW, "swipe1", Style.BOW.pace, 2), SWIPE2(Style.BOW, "swipe2", Style.BOW.pace, 2),
		DRAW(Style.BOW, "draw", 0, 0), SHOOT(Style.BOW, "shoot", MistBow.SHOOT_TICKS, 0), ARROW_RAIN(Style.BOW, "rain", MistBow.RAIN_TICKS, 0),
		BACKSTEP(Style.BOW, "backstep", MistBow.BACKSTEP_TICKS, 0), MIST_SHOT(Style.BOW, "mist_shot", MistBow.MIST_TICKS, 0),
		CLEAVE1(Style.AXE, "cleave1", Style.AXE.stroke(0).length(), 9), CLEAVE2(Style.AXE, "cleave2", Style.AXE.stroke(1).length(), 8),
		SPIN(Style.AXE, "spin_start", 0, 0), SPIN_END(Style.AXE, "spin_end", KingAxe.SPIN_END, 0),
		ROOT_BIND(Style.AXE, "root_bind", KingAxe.ROOT_TICKS, 0), GUARD_BREAK(Style.AXE, "guard_break", KingAxe.GUARD_TICKS, KingAxe.BITE),
		AXE_THROW(Style.AXE, "throw", HammerThrow.Kind.AXE.throwTicks(), 0), CATCH_AXE(Style.AXE, "catch", HammerThrow.Kind.AXE.catchTicks(), 0),
		BOLT1(Style.STAFF, "bolt1", Style.STAFF.pace, 0), BOLT2(Style.STAFF, "bolt2", Style.STAFF.pace, 0), PILLAR(Style.STAFF, "pillar", SoulFire.PILLAR_TICKS, 0),
		HEAL(Style.STAFF, "heal", SoulFire.HEAL_TICKS, 0), EMPOWER(Style.STAFF, "empower", SoulFire.MIGHT_TICKS, 0), FLAME_RING(Style.STAFF, "flame_ring", SoulFire.RING_TICKS, 0);

		final Style style;
		/** The name of the motion, unless it is made of several. */
		final String motion;
		/** How long it takes and when its arc shows (0 for none), in ticks. */
		final int length;
		final int arcAt;

		Act(Style style, String motion, int length, int arcAt) {
			this.style = style;
			this.motion = motion;
			this.length = length;
			this.arcAt = arcAt;
		}

		/** Whether it ends with something in the air, for which the player waits. */
		boolean throwing() {
			return this == HURL || this == WHIRL_THROW || this == BLADES || this == AXE_THROW;
		}

		/** Whether it goes on for as long as the use key is held. */
		boolean raising() {
			return this == RAISE || this == CHARGE || this == DRAW;
		}

		/** Whether it goes on until the server says what follows. */
		boolean open() {
			return this == SUN_GATHER || this == UMBRAL_GATHER || this == WHIRL || this == SPIN;
		}

		/** What an open one goes on with after its beginning, and when, in ticks. */
		String loop() {
			return this == WHIRL ? "whirl" : this == SPIN ? "spin_loop" : "charge_loop";
		}

		int loopAt() {
			return this == WHIRL ? UmbralStorm.WHIRL_START : this == SPIN ? KingAxe.SPIN_START : this == SUN_GATHER ? SunBreak.RAISE : UmbralStorm.RAISE;
		}

		static Act of(int motion) {
			return switch (motion) {
				case WeaponMotionPayload.SWING2 -> SWING2;
				case WeaponMotionPayload.SLAM -> SLAM;
				case WeaponMotionPayload.IGNITE -> IGNITE;
				case WeaponMotionPayload.REAP -> REAP;
				case WeaponMotionPayload.REAP_BACK -> REAP_BACK;
				case WeaponMotionPayload.SLASH -> SLASH;
				case WeaponMotionPayload.THRUST -> THRUST;
				case WeaponMotionPayload.THROW -> THROW;
				case WeaponMotionPayload.LASH -> LASH;
				case WeaponMotionPayload.SWEEP -> SWEEP;
				case WeaponMotionPayload.FLURRY -> FLURRY;
				case WeaponMotionPayload.KNOCK -> KNOCK;
				case WeaponMotionPayload.SMASH -> SMASH;
				case WeaponMotionPayload.BLAST -> BLAST;
				case WeaponMotionPayload.HURL -> HURL;
				case WeaponMotionPayload.STORM -> STORM;
				case WeaponMotionPayload.SURGE -> SURGE;
				case WeaponMotionPayload.BLINK1 -> BLINK1;
				case WeaponMotionPayload.BLINK2 -> BLINK2;
				case WeaponMotionPayload.FISSURE -> FISSURE;
				case WeaponMotionPayload.SUN_GATHER -> SUN_GATHER;
				case WeaponMotionPayload.SUN_BREAK -> SUN_BREAK;
				case WeaponMotionPayload.WHIRL -> WHIRL;
				case WeaponMotionPayload.WHIRL_THROW -> WHIRL_THROW;
				case WeaponMotionPayload.UMBRAL_GATHER -> UMBRAL_GATHER;
				case WeaponMotionPayload.GREAT_REAP -> GREAT_REAP;
				case WeaponMotionPayload.TWIN1 -> TWIN1;
				case WeaponMotionPayload.TWIN2 -> TWIN2;
				case WeaponMotionPayload.TWIN3 -> TWIN3;
				case WeaponMotionPayload.TWIN4 -> TWIN4;
				case WeaponMotionPayload.VANISH -> VANISH;
				case WeaponMotionPayload.BACKSTAB -> BACKSTAB;
				case WeaponMotionPayload.FRENZY -> FRENZY;
				case WeaponMotionPayload.SANDSTORM -> SANDSTORM;
				case WeaponMotionPayload.BLADES -> BLADES;
				case WeaponMotionPayload.SWIPE1 -> SWIPE1;
				case WeaponMotionPayload.SWIPE2 -> SWIPE2;
				case WeaponMotionPayload.SHOOT -> SHOOT;
				case WeaponMotionPayload.RAIN -> ARROW_RAIN;
				case WeaponMotionPayload.BACKSTEP -> BACKSTEP;
				case WeaponMotionPayload.MIST_SHOT -> MIST_SHOT;
				case WeaponMotionPayload.CLEAVE1 -> CLEAVE1;
				case WeaponMotionPayload.CLEAVE2 -> CLEAVE2;
				case WeaponMotionPayload.SPIN -> SPIN;
				case WeaponMotionPayload.SPIN_END -> SPIN_END;
				case WeaponMotionPayload.ROOT_BIND -> ROOT_BIND;
				case WeaponMotionPayload.GUARD_BREAK -> GUARD_BREAK;
				case WeaponMotionPayload.AXE_THROW -> AXE_THROW;
				case WeaponMotionPayload.BOLT1 -> BOLT1;
				case WeaponMotionPayload.BOLT2 -> BOLT2;
				case WeaponMotionPayload.PILLAR -> PILLAR;
				case WeaponMotionPayload.HEAL -> HEAL;
				case WeaponMotionPayload.EMPOWER -> EMPOWER;
				case WeaponMotionPayload.FLAME_RING -> FLAME_RING;
				default -> SWING1;
			};
		}
	}

	private static final class Motion {
		int heldSince;
		Act act;
		int start;
		boolean arcShown;
		/** How long the weapon was raised before the blow; until then, when it was last seen raised. */
		int raised;
		/** For the end of the spinning axe: how far its last turn was over when that began, in ticks; below 0 it was not yet. */
		float over;
		/** When the vortex on the axe or the flame on the staff was at the beginning of its motion, in ticks. */
		int vortex;
		/** Where the vine of the whip goes to. */
		Vec3 vineTo;
		/** The motion that just ended and is to ease into the stance, when, and how far into it that was, in ticks. */
		Act ended;
		int endedAt;
		float endedIn;
		/** When the player was last in water, and whether they lie flat without any: in a gap the weapon would be in the floor. */
		int wetAt = -100;
		boolean crawls;
	}

	private static Map<Item, WeaponRig> rigs;
	private static final Map<Integer, Motion> MOTIONS = new HashMap<>();
	/** Counts the client's ticks; all times here are measured with it. */
	private static int ticks;

	private static Vec3 glideFrom;
	private static Vec3 glideTo;
	private static int glideStart;
	/** The own player's swings: which one was the last, from when on the next one may start, and which key was pressed too early and waits for that. */
	private static int step = -1;
	private static int free;
	private static int queued = 1;
	/** What may wait: nothing, a left click, or one of the strokes with keys of their own (below 0). */
	private static final int NOTHING = 1;
	private static final int CLICK = 0;
	/** The key of the technique that goes on for as long as it is held, or 0; and how long to wait for the server's answer, in ticks. */
	private static int holding;
	private static final int ANSWER = 8;
	/** The start of the last spin with the axe of which the server knows that the use key has been let go. */
	private static int spinOver = -1;
	/** Until when the own player hangs beside the enemy; over earlier with the blink back. */
	private static int awayUntil;
	/** The own player's rush: when it started and where to; null when there is none. */
	private static int rushStart;
	private static Vec3 rushWay;

	/** Where the vine draws the own player to, and until when at most; null when it does not. */
	private static Vec3 flyTo;
	private static int flyUntil;
	/** The lash of the whip reaches this far from the player's eyes when it is stretched out, and so much of that is lash, in blocks. */
	private static final float LASH_REACH = 6.8f;
	private static final float LASH_LENGTH = 5.5f;

	private WeaponMotions() {}

	public static void init() {
		ClientPreAttackCallback.EVENT.register(WeaponMotions::attack);
		ClientTickEvents.START_CLIENT_TICK.register(client -> {
			if (client.player != null && (ticks < awayUntil || age(client.player, Act.STORM) >= 0 && age(client.player, Act.STORM) < ThunderStorm.BACK)) {
				client.player.setDeltaMovement(Vec3.ZERO); // no falling or running off in the few ticks beside the enemy
			}
			rush(client);
			leap(client);
			fly(client);
		});
		ClientTickEvents.END_CLIENT_TICK.register(WeaponMotions::tick);
		ClientPlayNetworking.registerGlobalReceiver(DashPayload.TYPE, (payload, context) -> dash(context.client(), payload));
		ClientPlayNetworking.registerGlobalReceiver(TridentPayload.TYPE, (payload, context) -> trident(context.client(), payload));
		ClientPlayNetworking.registerGlobalReceiver(WhipPayload.TYPE, (payload, context) -> whip(context.client(), payload));
		ClientPlayNetworking.registerGlobalReceiver(SnarePayload.TYPE, (payload, context) -> snare(payload));
		ClientPlayNetworking.registerGlobalReceiver(HammerPayload.TYPE, (payload, context) -> hammer(context.client(), payload));
		ThrownTridents.init();
		ThrownHammers.init();
		ClientPlayNetworking.registerGlobalReceiver(WeaponMotionPayload.TYPE, (payload, context) -> {
			Motion motion = MOTIONS.computeIfAbsent(payload.player(), id -> held());
			boolean own = context.client().player != null && context.client().player.getId() == payload.player();
			if (payload.motion() == WeaponMotionPayload.STOP) {
				if (motion.act == Act.DRAW) { // let go too early
					motion.ended = motion.act;
					motion.endedAt = ticks;
					motion.endedIn = Math.max(0, motion.raised - motion.start);
				}
				motion.act = null;
				motion.heldSince = ticks;
				if (own) {
					free = ticks;
					holding = 0;
				}
				return;
			}
			Act act = Act.of(payload.motion());
			int raised = motion.act != null && motion.act.open() || motion.act == Act.RAISE ? ticks - motion.start : motion.act == Act.CHARGE || motion.act == Act.DRAW ? motion.raised - motion.start : 0;
			float turned = motion.act == Act.SPIN ? (ticks + 1 - motion.start - KingAxe.SPIN_START) / KingAxe.TURN : 0.0f;
			start(motion, act);
			if (act == Act.SLAM) {
				motion.raised = raised;
				motion.start -= Math.min(raised, SunCombo.SLAM_RAISED); // goes on from where it is
			} else if (act == Act.BLAST || act == Act.SUN_BREAK || act == Act.GREAT_REAP || act == Act.SHOOT) {
				motion.raised = raised;
			} else if (act == Act.WHIRL && context.client().level.getEntity(payload.player()) instanceof AbstractClientPlayer player) {
				whirl(player, motion);
			} else if (act == Act.SPIN_END) {
				motion.over = Mth.clamp(turned - Math.round(turned), -0.3f, 0.3f) * KingAxe.TURN;
				if (context.client().level.getEntity(payload.player()) instanceof AbstractClientPlayer player) {
					KingAxeView.slows(player, KingAxeView.SLOWS - motion.over);
				}
			} else if (act == Act.SPIN && context.client().level.getEntity(payload.player()) instanceof AbstractClientPlayer player) {
				int began = motion.start;
				KingAxeView.spins(player, () -> motion.act == Act.SPIN && motion.start == began && player.isAlive()
						|| motion.act == Act.SPIN_END && now(0.0f) - motion.start + motion.over < KingAxeView.SLOWS);
			} else if (act == Act.STORM && context.client().level.getEntity(payload.player()) instanceof AbstractClientPlayer player) {
				WeaponEffects.later(ThunderStorm.GONE, "thunder_burst", null, middle(player, player.position()), 0.0f, 0.0f, 0.0f, 1.0f, 1.0f);
			} else if (act == Act.VANISH && context.client().level.getEntity(payload.player()) instanceof AbstractClientPlayer player && !ownView(player)) {
				WeaponEffects.later(1, "sand_veil", "vanish", player.position(), player.getYRot(), 0.0f, 0.0f, 1.0f, 1.0f);
			}
			if (own) {
				free = motion.start + act.length;
			}
		});
		ClientPlayNetworking.registerGlobalReceiver(TechniqueShowPayload.TYPE, (payload, context) -> show(context.client(), payload));
		ClientPlayNetworking.registerGlobalReceiver(BowPayload.TYPE, (payload, context) -> MistBowView.on(context.client(), payload));
		ClientPlayNetworking.registerGlobalReceiver(SoulBallPayload.TYPE, (payload, context) -> SoulFireView.on(context.client(), payload));
		ClientPlayNetworking.registerGlobalReceiver(ScytheSlashPayload.TYPE, (payload, context) -> {
			Vec3 way = payload.to().subtract(payload.from());
			float yaw = (float) Math.toDegrees(Math.atan2(-way.x, way.z));
			float pitch = (float) -Math.toDegrees(Math.atan2(way.y, way.horizontalDistance()));
			WeaponEffects.fly("umbral_slash", "fly", "fade", payload.from(), payload.to(), ScytheReap.SPEED, yaw, pitch, SLASH_SIZE);
		});
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> client.execute(() -> {
			MOTIONS.clear();
			awayUntil = 0;
			rushWay = null;
			flyTo = null;
			ThrownTridents.clear();
			ThrownHammers.clear();
			MistBowView.clear();
			SoulFireView.clear();
			glideTo = null;
			step = -1;
			free = 0;
			queued = NOTHING;
			holding = 0;
		}));
	}

	static float now(float partialTick) {
		return ticks + partialTick;
	}

	static int ticks() {
		return ticks;
	}

	/** Whether that is the own player, looking out of their own eyes: what is close around the body would only be in the way. */
	static boolean ownView(Entity player) {
		Minecraft client = Minecraft.getInstance();
		return player == client.player && client.options.getCameraType().isFirstPerson();
	}

	/** The blade in the leading or the other hand, of a stack that is both; any other stack as it is. */
	static ItemStack blade(ItemStack stack, boolean other) {
		if (!stack.is(ModItems.SAND_KING_TWINBLADES)) {
			return stack;
		}
		ItemStack one = stack.copy();
		one.set(DataComponents.ITEM_MODEL, other ? WIND : SUN);
		return one;
	}

	private static final Identifier SUN = DelversRealm.id("sand_king_sun");
	private static final Identifier WIND = DelversRealm.id("sand_king_wind");

	static WeaponRig rig(ItemStack stack) {
		if (rigs == null) {
			rigs = Map.of(ModItems.THUNDER_SWORD, new WeaponRig("thunder_sword", 0.56f, -6.1f, false),
					ModItems.SUN_GREATSWORD, new WeaponRig("sun_greatsword", 0.88f, -4.55f, true),
					ModItems.UMBRAL_SCYTHE, new WeaponRig("umbral_scythe", 0.9f, 0.3f, true),
					ModItems.POSEIDON_TRIDENT, new WeaponRig("poseidon_trident", 0.85f, -1.9f, true),
					ModItems.VERDANT_WHIP, new WeaponRig("verdant_whip", 0.6f, 0.0f, false),
					ModItems.PRISM_HAMMER, new WeaponRig("prism_hammer", 0.85f, 2.1f, true),
					ModItems.SAND_KING_TWINBLADES, new WeaponRig("sand_king_twinblades", 0.56f, -5.7f, true),
					ModItems.MIST_LONGBOW, new WeaponRig("mist_longbow", 0.6f, 4.1f, true),
					ModItems.WITHERED_KING_AXE, new WeaponRig("withered_king_axe", 0.85f, -0.7f, true),
					ModItems.SOULFIRE_STAFF, new WeaponRig("soulfire_staff", 0.8f, -1.35f, true));
		}
		return rigs.get(stack.getItem());
	}

	/** For drawing a trident that is in nobody's hand. */
	static WeaponRig trident() {
		return rig(new ItemStack(ModItems.POSEIDON_TRIDENT));
	}

	// ------------------------------------------------------------------ what players do

	private static void tick(Minecraft client) {
		if (client.level == null || client.isPaused()) {
			return;
		}
		ticks++;
		MistBowView.tick();
		SoulFireView.tick(client);
		MOTIONS.keySet().removeIf(id -> client.level.getEntity(id) == null);
		for (AbstractClientPlayer player : client.level.players()) {
			if (rig(player.getMainHandItem()) == null) {
				MOTIONS.remove(player.getId());
				continue;
			}
			tick(client, player, MOTIONS.computeIfAbsent(player.getId(), id -> held()));
		}
		ThrownTridents.tick(client, player -> {
			if (Style.of(player.getMainHandItem()) != Style.TRIDENT) {
				return;
			}
			Motion motion = MOTIONS.computeIfAbsent(player.getId(), id -> held());
			start(motion, Act.CATCH);
			if (player == client.player) {
				free = motion.start + TridentThrow.CATCH_TICKS;
			}
		});
		ThrownHammers.tick(client, player -> {
			Style style = Style.of(player.getMainHandItem());
			if (style != Style.HAMMER && style != Style.SCYTHE && style != Style.TWIN && style != Style.AXE) {
				return;
			}
			Motion motion = MOTIONS.computeIfAbsent(player.getId(), id -> held());
			start(motion, style == Style.HAMMER ? Act.CATCH_HAMMER : style == Style.SCYTHE ? Act.CATCH_SCYTHE : style == Style.AXE ? Act.CATCH_AXE : Act.CATCH_BLADES);
			if (player == client.player) {
				free = motion.start + motion.act.length;
			}
		});
		if (holding != 0 && (client.player == null || client.screen != null || !(holding == WeaponSwings.SECOND ? DelversRealmClient.WEAPON_SECOND : DelversRealmClient.WEAPON_THIRD).isDown())) {
			if (client.player != null && ClientPlayNetworking.canSend(TechniquePayload.TYPE)) {
				ClientPlayNetworking.send(new TechniquePayload(holding, false));
			}
			holding = 0;
		}
		Motion own = client.player == null ? null : MOTIONS.get(client.player.getId());
		if (own != null && own.act == Act.SPIN && spinOver != own.start && (client.screen != null || !client.options.keyUse.isDown()) && ClientPlayNetworking.canSend(TechniquePayload.TYPE)) {
			spinOver = own.start;
			ClientPlayNetworking.send(new TechniquePayload(WeaponSwings.USE, false));
		}
		if (queued != NOTHING && client.player != null && ticks + 1 >= free && !thrown(client.player)) {
			int next = queued;
			queued = NOTHING;
			if (Style.of(client.player.getMainHandItem()) != null && !busy(client.player) && ready(client.player, next)) {
				act(client, client.player, next);
			}
		}
	}

	/** Whether the player's trident or hammer is in the air, so that there is nothing to strike with. */
	private static boolean thrown(AbstractClientPlayer player) {
		return ThrownTridents.away(player.getId()) && player.getMainHandItem().is(ModItems.POSEIDON_TRIDENT)
				|| ThrownHammers.away(player.getId()) && (player.getMainHandItem().is(ModItems.PRISM_HAMMER) || player.getMainHandItem().is(ModItems.UMBRAL_SCYTHE)
						|| player.getMainHandItem().is(ModItems.SAND_KING_TWINBLADES) || player.getMainHandItem().is(ModItems.WITHERED_KING_AXE));
	}

	/** Carries the own player along in a rush; walls, steps and ledges are left to the game. */
	private static void rush(Minecraft client) {
		if (rushWay == null || client.player == null || client.isPaused()) {
			return;
		}
		int age = ticks - rushStart;
		if (age > TridentRush.STOP || !client.player.isAlive() || client.player.isPassenger() || !client.player.getMainHandItem().is(ModItems.POSEIDON_TRIDENT)) {
			client.player.setDeltaMovement(client.player.getDeltaMovement().multiply(0.3, 1.0, 0.3));
			rushWay = null;
		} else if (age >= TridentRush.LEAP) {
			// onto the ground while there is some, so that steps are climbed, and straight on over gaps
			client.player.setDeltaMovement(rushWay.x * TridentRush.SPEED, client.player.onGround() ? -0.08 : 0.0, rushWay.z * TridentRush.SPEED);
		}
	}

	/** Carries the own player back in the leap with the bow: off the ground once, and on as long as they are in the air. */
	private static void leap(Minecraft client) {
		LocalPlayer player = client.player;
		int age = player == null ? -1 : age(player, Act.BACKSTEP) + 1; // the one that begins
		if (age < MistBow.LEAP || age > MistBow.LAND + 1 || client.isPaused() || !player.isAlive() || player.isPassenger()) {
			return;
		}
		if (age > MistBow.LAND) {
			player.setDeltaMovement(player.getDeltaMovement().multiply(0.3, 1.0, 0.3));
			return;
		}
		Vec3 back = Vec3.directionFromRotation(0.0f, player.getYRot()).scale(-MistBow.LEAP_BACK / (MistBow.LAND - MistBow.LEAP));
		player.setDeltaMovement(back.x, age == MistBow.LEAP && !player.isInWater() ? MistBow.LEAP_UP : player.getDeltaMovement().y, back.z);
	}

	/** Carries the own player along the vine until it is there, it takes too long or something is in the way. */
	private static void fly(Minecraft client) {
		LocalPlayer player = client.player;
		if (flyTo == null || player == null || client.isPaused()) {
			return;
		}
		Vec3 way = flyTo.subtract(player.position());
		if (ticks >= flyUntil || way.length() < 0.15 || !player.isAlive() || player.isPassenger() || player.isShiftKeyDown()) {
			player.setDeltaMovement(way.length() < 0.15 ? Vec3.ZERO : player.getDeltaMovement().scale(0.3));
			flyTo = null;
			return;
		}
		if (way.horizontalDistance() > 0.6) {
			way = way.add(0.0, 0.7, 0.0); // comes from above, so that no edge stops it
		}
		Vec3 speed = way.normalize().scale(Math.min(WhipPull.SPEED, way.length()));
		player.setDeltaMovement(speed.x, speed.y, speed.z);
		player.fallDistance = 0.0;
	}

	/** Three small rows of the whip's thorns, which cross where somebody stands. */
	private static void snare(SnarePayload payload) {
		float size = Mth.clamp(0.35f + 0.25f * payload.width(), 0.45f, 1.0f);
		for (int row = 0; row < 3; row++) {
			float yaw = 30.0f + row * 120.0f;
			// a row begins 1.6 blocks ahead of its origin and ends at 6.4
			Vec3 from = payload.at().subtract(Vec3.directionFromRotation(0.0f, yaw).scale(4.0 * size));
			WeaponEffects.stay("whip_thorns", from, yaw, size, 4.0f, 9.0f, payload.ticks());
		}
	}

	private static void whip(Minecraft client, WhipPayload payload) {
		if (payload.step() == WhipPayload.THORNS) {
			for (int row = -1; row <= 1; row++) {
				WeaponEffects.stay("whip_thorns", payload.at(), payload.yaw() + row * WhipThorns.ROWS, 1.0f, 4.0f, 9.0f, WhipThorns.LASTS);
			}
			return;
		}
		if (payload.step() == WhipPayload.SNAP) {
			WeaponEffects.add("whip_snap", payload.at(), payload.yaw(), 0.0f, 0.0f, 1.0f);
			return;
		}
		if (!(client.level.getEntity(payload.player()) instanceof AbstractClientPlayer player)) {
			return;
		}
		if (payload.step() == WhipPayload.FLY) {
			if (player == client.player) {
				flyTo = payload.at();
				flyUntil = ticks + WhipPull.FLIGHT;
			}
			return;
		}
		Motion motion = MOTIONS.computeIfAbsent(payload.player(), id -> held());
		start(motion, payload.step() == WhipPayload.PULL ? Act.PULL : Act.BIND);
		motion.vineTo = payload.at();
		if (player == client.player) {
			free = motion.start + motion.act.length;
		}
	}

	private static float yawOf(Minecraft client, int player) {
		var entity = client.level.getEntity(player);
		return entity == null ? 0.0f : entity.getYRot();
	}

	private static void hammer(Minecraft client, HammerPayload payload) {
		if (payload.step() == HammerPayload.WAVE) {
			Vec3 way = payload.way();
			WeaponEffects.fly("hammer_shock", "wave", "fade", payload.from(), payload.from().add(way), HammerWave.SPEED,
					way.horizontalDistance() > 0.01 ? ThrownTridents.yaw(way) : yawOf(client, payload.player()), ThrownTridents.pitch(way), 1.0f);
		} else if (client.level.getEntity(payload.player()) instanceof AbstractClientPlayer player) {
			ThrownHammers.start(player, payload);
		}
	}

	private static void trident(Minecraft client, TridentPayload payload) {
		switch (payload.step()) {
			case TridentPayload.RUSH -> {
				if (!(client.level.getEntity(payload.player()) instanceof AbstractClientPlayer player)) {
					return;
				}
				Motion motion = MOTIONS.computeIfAbsent(payload.player(), id -> held());
				start(motion, Act.RUSH);
				float yaw = ThrownTridents.yaw(payload.to());
				WeaponEffects.Place place = new WeaponEffects.Place() {
					@Override
					public Vec3 after(float time, float partialTick) {
						return spot(player, partialTick, yaw, 0.0, 0.0, 1.0, Shift.RUSH);
					}

					@Override
					public Vec2 facing(float partialTick) {
						return new Vec2(tilt(player, partialTick), yaw);
					}
				};
				WeaponEffects.follow("trident_rush", "rush", place, yaw, 1 + TridentRush.LOOP, TridentRush.STOP - TridentRush.LOOP);
				WeaponEffects.follow("trident_rush", "fade", place, yaw, 1 + TridentRush.STOP, 4.0f);
				if (player == client.player) {
					free = motion.start + TridentRush.END;
					rushStart = ticks;
					rushWay = payload.to();
				}
			}
			case TridentPayload.BURST -> WeaponEffects.add("trident_burst", payload.at(), 0.0f, 0.0f, 0.0f, 1.0f);
			default -> ThrownTridents.on(payload);
		}
	}

	private static void tick(Minecraft client, AbstractClientPlayer player, Motion motion) {
		Style style = Style.of(player.getMainHandItem());
		if (player.isInWater()) {
			motion.wetAt = ticks;
		}
		if (player.isVisuallySwimming()) {
			motion.crawls = ticks - motion.wetAt > 2;
		} else if (player.getSwimAmount(1.0f) <= 0.0f) {
			motion.crawls = false;
		}
		if (motion.act != null && motion.act.style != style) {
			motion.act = null;
			motion.heldSince = ticks;
		}
		if (raising(player)) {
			Act act = style == Style.HAMMER ? Act.CHARGE : style == Style.BOW ? Act.DRAW : Act.RAISE;
			if (motion.act != act) {
				start(motion, act);
				motion.start = ticks;
			}
			motion.raised = ticks;
			if (act == Act.CHARGE && player == client.player) {
				free = Math.max(ticks + 3, motion.start + HammerWave.RAISE + 3); // let go too early, it is raised all the way first
			} else if (act == Act.DRAW && player == client.player) {
				free = ticks + 3;
			}
			return;
		}
		if (motion.act == null) {
			// the game's own swing, at things or while mining: only the look of one
			if (swung(player) && (player != client.player || ticks >= free)) {
				start(motion, Act.of(style.stroke(0).motion()));
				motion.start = ticks;
			}
			return;
		}
		if (motion.act == Act.FRENZY) {
			frenzy(player, ticks - motion.start);
		} else if (motion.act == Act.BACKSTEP) {
			MistBowView.leap(player, ticks - motion.start);
		}
		if (motion.act == Act.ROOT_BIND || motion.act == Act.GUARD_BREAK) {
			if (ticks - motion.start == KingAxeView.settles(motion.act == Act.ROOT_BIND)) {
				motion.vortex = ticks;
			}
		}
		if (style == Style.STAFF) {
			int age = ticks - motion.start;
			SoulFireView.plays(client, player, motion.act.motion, age);
			if (age == SoulFireView.settles(motion.act.motion)) {
				motion.vortex = ticks;
			}
		}
		if (motion.act.throwing() && ThrownHammers.away(player.getId())) {
			return; // waits for it, hand outstretched
		}
		if (motion.act.open()) {
			if (player == client.player) {
				free = ticks + 3;
			}
			if (ticks - motion.start > Techniques.LONGEST + 60) { // the end must have been missed
				motion.act = null;
				motion.heldSince = ticks;
			}
			return;
		}
		if (motion.act.raising() ? ticks - motion.raised > RAISED_FOR + (motion.act == Act.CHARGE ? HammerWave.RAISE : 0) : ticks - motion.start >= motion.act.length) {
			motion.ended = motion.act.raising() ? null : motion.act;
			motion.endedAt = ticks;
			motion.endedIn = Float.MAX_VALUE;
			motion.act = null;
			motion.heldSince = ticks;
			return;
		}
		if (motion.act.arcAt > 0 && !motion.arcShown && ticks - motion.start >= motion.act.arcAt) {
			motion.arcShown = true;
			arc(client, player, motion);
		}
	}

	/** Whether the player holds the greatsword up for a slam, gathers force with the hammer or draws the bow. */
	private static boolean raising(AbstractClientPlayer player) {
		return player.isUsingItem() && player.getUsedItemHand() == InteractionHand.MAIN_HAND
				&& (player.getMainHandItem().is(ModItems.SUN_GREATSWORD) || player.getMainHandItem().is(ModItems.PRISM_HAMMER) || player.getMainHandItem().is(ModItems.MIST_LONGBOW));
	}

	/** For how long the player has been raising the weapon, or -1. */
	static int raisedFor(AbstractClientPlayer player) {
		Motion motion = MOTIONS.get(player.getId());
		return motion != null && motion.act != null && motion.act.raising() && raising(player) ? ticks - motion.start : -1;
	}

	/** How far the player is into that, in ticks, or -1. */
	private static int age(AbstractClientPlayer player, Act act) {
		Motion motion = MOTIONS.get(player.getId());
		return motion != null && motion.act == act ? Math.max(0, ticks - motion.start) : -1;
	}

	/** For how long the player has been gathering force for one of the great cuts, or -1. */
	static int gatheredFor(AbstractClientPlayer player) {
		return Math.max(age(player, Act.SUN_GATHER), age(player, Act.UMBRAL_GATHER));
	}

	/** The part of the own player's pace that what they do leaves them. */
	public static float pace() {
		LocalPlayer player = Minecraft.getInstance().player;
		if (player == null) {
			return 1.0f;
		}
		int storm = age(player, Act.STORM);
		int fissure = age(player, Act.FISSURE);
		if (storm >= 0 && storm < ThunderStorm.BACK || fissure >= 0 && fissure < SunBreak.FISSURE_BLOW + 9) {
			return 0.0f;
		}
		if (age(player, Act.VANISH) >= 0 || age(player, Act.BACKSTEP) >= 0 && age(player, Act.BACKSTEP) < MistBow.LAND) {
			return 0.0f;
		}
		if (age(player, Act.ROOT_BIND) >= 0 && age(player, Act.ROOT_BIND) < KingAxe.ROOT_BLOW + 9) {
			return 0.0f;
		}
		if (age(player, Act.GUARD_BREAK) >= 0 || age(player, Act.HEAL) >= 0 || age(player, Act.FLAME_RING) >= 0) {
			return 0.35f;
		}
		if (age(player, Act.ARROW_RAIN) >= 0 || age(player, Act.MIST_SHOT) >= 0 || age(player, Act.PILLAR) >= 0 || age(player, Act.EMPOWER) >= 0) {
			return 0.5f;
		}
		return gatheredFor(player) >= 0 || age(player, Act.SANDSTORM) >= 0 ? 0.5f : age(player, Act.FRENZY) >= 0 ? 0.7f : age(player, Act.WHIRL) >= 0 || age(player, Act.SPIN) >= 0 || age(player, Act.SPIN_END) >= 0 ? 0.8f : 1.0f;
	}

	/** A place on a player who may be swimming, turned like {@code yaw}: see {@link Swimming#spot}. */
	static Vec3 spot(AbstractClientPlayer player, float partialTick, float yaw, double ahead, double right, double up, Shift shift) {
		return Swimming.spot(player.getPosition(partialTick), yaw, player.getViewXRot(partialTick), Swimming.amount(player, partialTick), ahead, right, up, shift);
	}

	/** By how much what goes with a player's blows is turned down: those of a swimmer go where they look. */
	static float tilt(AbstractClientPlayer player, float partialTick) {
		return Swimming.amount(player, partialTick) * player.getViewXRot(partialTick);
	}

	/** The middle of the body, were the player at {@code feet}. */
	private static Vec3 middle(Entity entity, Vec3 feet) {
		return Swimming.middle(feet, entity instanceof AbstractClientPlayer player ? Swimming.amount(player, 1.0f) : 0.0f);
	}

	/** Something that goes round a player's body so high up it, or {@code swimming} on a swimmer, and lies down with it the way the game does that. */
	record Around(AbstractClientPlayer player, double standing, double swimming, java.util.function.BooleanSupplier shown) implements WeaponEffects.Place {
		private float turned(float partialTick) {
			return Swimming.amount(player, partialTick) * (90.0f + player.getViewXRot(partialTick));
		}

		private float yaw(float partialTick) {
			return Mth.rotLerp(partialTick, player.yBodyRotO, player.yBodyRot);
		}

		@Override
		public Vec3 after(float time, float partialTick) {
			if (!shown.getAsBoolean()) {
				return null;
			}
			Vec3 feet = player.getPosition(partialTick);
			float amount = Swimming.amount(player, partialTick);
			if (amount <= 0.0f) {
				return feet.add(0.0, standing, 0.0);
			}
			// AvatarRenderer turns about the feet and moves by a block towards them and by 0.3 to the back
			double up = Mth.lerp(amount, standing, swimming) - (player.isVisuallySwimming() ? 1.0 : 0.0);
			double back = player.isVisuallySwimming() ? 0.3 : 0.0;
			float turned = turned(partialTick);
			return feet.add(Vec3.directionFromRotation(turned - 90.0f, yaw(partialTick)).scale(up)).subtract(Vec3.directionFromRotation(turned, yaw(partialTick)).scale(back));
		}

		@Override
		public Vec2 facing(float partialTick) {
			return Swimming.amount(player, partialTick) <= 0.0f ? null : new Vec2(turned(partialTick), yaw(partialTick));
		}
	}

	/** The ring around whoever whirls the scythe, until it is thrown. */
	private static void whirl(AbstractClientPlayer player, Motion motion) {
		int began = motion.start;
		WeaponEffects.Place place = new Around(player, 13.0 / 16.0, 16.0 / 16.0, () -> (motion.act == Act.WHIRL && motion.start == began
				|| motion.act == Act.WHIRL_THROW && ticks - motion.start < HammerThrow.RELEASE) && player.isAlive());
		WeaponEffects.follow("umbral_whirl", "spin", place, player.getYRot(), 3, UmbralStorm.WHIRL_START + UmbralStorm.TURN * UmbralStorm.TURNS + HammerThrow.RELEASE + 10);
	}

	/** What a technique puts into the world. */
	private static void show(Minecraft client, TechniqueShowPayload payload) {
		Vec3 way = payload.to().subtract(payload.at());
		float yaw = way.horizontalDistance() > 0.01 ? ThrownTridents.yaw(way) : yawOf(client, payload.player());
		float pitch = ThrownTridents.pitch(way);
		switch (payload.what()) {
			case TechniqueShowPayload.STORM -> {
				if (client.level.getEntity(payload.player()) instanceof AbstractClientPlayer player && Swimming.amount(player, 1.0f) > 0.0f) {
					double ahead = payload.at().subtract(payload.to()).horizontalDistance();
					WeaponEffects.add("thunder_flurry", Swimming.spot(payload.to(), payload.turn(), player.getXRot(), Swimming.amount(player, 1.0f), ahead, 0.0, 0.0,
							Shift.of(Style.THUNDER)), payload.turn(), tilt(player, 1.0f), 0.0f, 1.0f);
				} else {
					WeaponEffects.add("thunder_flurry", payload.at(), payload.turn(), 0.0f, 0.0f, 1.0f);
				}
				WeaponEffects.later(payload.ticks(), "thunder_burst", null, middle(client.level.getEntity(payload.player()), payload.to()), 0.0f, 0.0f, 0.0f, 1.0f, 1.0f);
			}
			case TechniqueShowPayload.AURA -> {
				if (client.level.getEntity(payload.player()) instanceof AbstractClientPlayer player) {
					WeaponEffects.add("thunder_burst", spot(player, 1.0f, player.getYRot(), 0.0, 0.0, 1.9, Shift.SURGE), 0.0f, 0.0f, 0.0f, 1.0f);
					// its lines would run right across the own view
					WeaponEffects.staged("thunder_aura", "start", "aura", "end", new Around(player, 0.0, 0.0, () -> player.isAlive() && !player.isRemoved() && player.getMainHandItem().is(ModItems.THUNDER_SWORD)
							&& age(player, Act.STORM) < ThunderStorm.GONE && !(player == client.player && client.options.getCameraType().isFirstPerson())), 0.0f, 1.0f, 1.0f, 0, payload.ticks());
				}
			}
			case TechniqueShowPayload.BLINK -> blink(client, payload, way, payload.turn(), pitch);
			case TechniqueShowPayload.CRACK -> {
				Vec3 at = payload.at().add(0.0, 0.03, 0.0);
				WeaponEffects.staged("sun_fissure", "erupt", "burn", "close", (time, partialTick) -> at, payload.turn(), payload.ticks() % 2 == 0 ? 1.0f : -1.0f, payload.size(),
						1 + Math.round(payload.ticks() * SunBreak.PIECE_DELAY), SunBreak.CRACK_LASTS);
			}
			case TechniqueShowPayload.SUN_CUT -> WeaponEffects.fly("sun_giant", "fly", "fade", payload.at(), payload.to(), SunBreak.SPEED, yaw, pitch, payload.turn(), payload.size(), 0);
			case TechniqueShowPayload.APPEAR -> {
				if (client.level.getEntity(payload.player()) instanceof AbstractClientPlayer player && !ownView(player)) {
					WeaponEffects.add("sand_veil", "appear", payload.to(), payload.turn(), 0.0f, 0.0f, 1.0f, 1.0f);
				}
			}
			case TechniqueShowPayload.CLOUD -> {
				Entity raiser = client.level.getEntity(payload.player());
				double up = raiser instanceof AbstractClientPlayer player ? Swimming.middle(Vec3.ZERO, Swimming.amount(player, 1.0f)).y - 1.0 : 0.0;
				Vec3 at = payload.at().add(0.0, up, 0.0);
				// whoever raised it sees out while inside
				WeaponEffects.staged("sand_storm", "burst", "drift", "fade", (time, partialTick) -> raiser != null && ownView(raiser) && raiser.position().distanceTo(at) < CLOUD ? null : at,
						payload.turn(), 1.0f, 1.0f, 0, payload.ticks());
			}
			case TechniqueShowPayload.ROOT -> KingAxeView.root(client.level.getEntity(payload.player()), payload.at(), payload.to(), payload.turn());
			case TechniqueShowPayload.ROOTS -> KingAxeView.roots(client.level.getEntity(payload.player()), client.level.getEntity(payload.ticks()), payload.at(), payload.turn(), payload.size());
			case TechniqueShowPayload.PILLAR -> SoulFireView.pillar(client.level.getEntity(payload.player()), payload);
			case TechniqueShowPayload.MEND -> SoulFireView.mend(client.level.getEntity(payload.player()), payload.size());
			case TechniqueShowPayload.MIGHT -> SoulFireView.might(client.level.getEntity(payload.player()), payload.size(), payload.ticks());
			case TechniqueShowPayload.UMBRAL_CUT -> WeaponEffects.fly("umbral_great", "fly", "split", payload.at(), payload.to(), UmbralStorm.SPEED, yaw, pitch, 0.0f, payload.size(), 0);
			case TechniqueShowPayload.SHARD -> WeaponEffects.fly("umbral_slash", "fly", "fade", payload.at(), payload.to(), UmbralStorm.SHARD_SPEED, yaw, pitch, 0.0f, payload.size(), UmbralStorm.BREAKS);
			default -> {
			}
		}
	}

	private static void blink(Minecraft client, TechniqueShowPayload payload, Vec3 way, float yaw, float pitch) {
		Entity who = client.level.getEntity(payload.player());
		WeaponEffects.add("thunder_burst", middle(who, payload.at()), 0.0f, 0.0f, 0.0f, 1.0f);
		WeaponEffects.add("thunder_burst", middle(who, payload.to()), 0.0f, 0.0f, 0.0f, 1.0f);
		if (way.length() > 0.3) {
			WeaponEffects.add("thunder_rush", middle(who, payload.at()), yaw, pitch, 0.0f, (float) (way.length() / ThunderStorm.BLINK_RANGE));
		}
		AbstractClientPlayer player = who instanceof AbstractClientPlayer p ? p : null;
		boolean right = player == null || player.getMainArm() == HumanoidArm.RIGHT;
		Vec3 blow = Swimming.spot(payload.to(), yaw, player == null ? 0.0f : player.getXRot(), player == null ? 0.0f : Swimming.amount(player, 1.0f), 1.4, 0.0, 1.0, Shift.of(Style.THUNDER));
		WeaponEffects.later(1, "thunder_arc", null, blow, yaw, player == null ? 0.0f : tilt(player, 1.0f), payload.ticks() == 1 == right ? 180.0f : 0.0f, 1.0f, 1.0f);
		if (client.player != null && client.player.getId() == payload.player()) {
			glideFrom = payload.at();
			glideTo = payload.to();
			glideStart = ticks + 1;
		}
	}

	/** The light of one of the twin blades: that in the leading hand is gold and goes to the other side, that in the other comes back; {@code raised} is how far the left side is up. */
	private static void cut(AbstractClientPlayer player, boolean other, float raised) {
		boolean right = player.getMainArm() == HumanoidArm.RIGHT;
		double up = raised == 0.0f ? 11.5 : Math.abs(raised) > 41.0f ? 14.0 : 13.0;
		WeaponEffects.add(other ? "sand_slash_wind" : "sand_slash_sun", "flash", spot(player, 1.0f, player.getYRot(), 2.0 / 16.0, 0.0, up / 16.0, Shift.of(Style.TWIN)), player.getYRot(),
				tilt(player, 1.0f), right ? -raised : 180.0f + raised, 1.0f, 1.0f);
	}

	/** Both blades at once, in the shape of an X. */
	private static void cross(AbstractClientPlayer player, double ahead, double up, float size) {
		WeaponEffects.add("sand_cross", "flash", spot(player, 1.0f, player.getYRot(), ahead / 16.0, 0.0, up / 16.0, Shift.of(Style.TWIN)), player.getYRot(), tilt(player, 1.0f), 0.0f, size, 1.0f);
	}

	private static void frenzy(AbstractClientPlayer player, int age) {
		for (int i = 0; i < FRENZY_AT.length; i++) {
			if (age == FRENZY_AT[i]) {
				cut(player, i % 2 == 1, FRENZY_TILT[i]);
			}
		}
		if (age == FRENZY_LAST) {
			cross(player, 36.0, 13.0, 1.3f);
		}
	}

	private static void arc(Minecraft client, AbstractClientPlayer player, Motion motion) {
		boolean right = player.getMainArm() == HumanoidArm.RIGHT;
		float yaw = player.getYRot();
		// those that come back come from the other side, and so does everything of a left-handed player
		float over = (motion.act == Act.SWING2 || motion.act == Act.REAP_BACK) == right ? 180.0f : 0.0f;
		boolean flaming = SunCombo.sinceIgnited(player.getMainHandItem(), client.level.getGameTime()) >= 0;
		float swims = Swimming.amount(player, 1.0f);
		float tilt = tilt(player, 1.0f);
		Shift shift = Shift.of(motion.act.style);
		switch (motion.act) {
			case SLASH -> WeaponEffects.add("thunder_arc", spot(player, 1.0f, yaw, 1.6, 0.0, 1.2, shift), yaw, tilt, right ? 0.0f : 180.0f, 1.0f);
			case TWIN1, TWIN2 -> cut(player, motion.act == Act.TWIN2, 0.0f);
			case TWIN3 -> cut(player, false, -42.0f);
			case TWIN4 -> cut(player, true, 42.0f);
			case BACKSTAB -> cross(player, 31.0, 12.0, 1.0f);
			case CLEAVE1, CLEAVE2 -> KingAxeView.cleave(player, motion.act == Act.CLEAVE2);
			case GUARD_BREAK -> KingAxeView.shatter(player);
			case SWIPE1, SWIPE2 -> MistBowView.sweep(player, motion.act == Act.SWIPE2);
			case SWING1, SWING2 -> WeaponEffects.add("sun_arc", null, spot(player, 1.0f, yaw, 0.0, 0.0, 0.7, shift), yaw, tilt, over, flaming ? 1.5f : 1.0f, 1.0f);
			case REAP, REAP_BACK -> WeaponEffects.add("umbral_arc", null, spot(player, 1.0f, yaw, 0.0, 0.0, 0.75, shift), yaw, tilt, over, 1.0f, 1.0f);
			case THRUST -> {
				// others see it level, like the arm; in the own view arm and trident go where the player looks
				boolean own = player == client.player && client.options.getCameraType().isFirstPerson();
				float pitch = own ? player.getXRot() : tilt;
				Vec3 at = swims > 0.0f ? spot(player, 1.0f, yaw, 2.6, 0.0, 1.12, shift)
						: player.getEyePosition().add(0.0, -0.5, 0.0).add(Vec3.directionFromRotation(pitch, yaw).scale(2.6));
				WeaponEffects.add("trident_pierce", at, yaw, pitch, 0.0f, 1.0f);
			}
			case KNOCK, BLAST -> WeaponEffects.add("hammer_sweep", null, spot(player, 1.0f, yaw, 0.0, 0.0, (motion.act == Act.KNOCK ? 11.0 : 14.0) / 16.0, shift), yaw, tilt, over, 1.0f, 1.0f);
			case SMASH -> {
				Vec3 at = player.position().add(Vec3.directionFromRotation(0.0f, yaw).scale(WeaponSwings.SMASH_AHEAD)).add(Vec3.directionFromRotation(0.0f, yaw).yRot((float) (right ? Math.PI / 2.0 : -Math.PI / 2.0)).scale(0.125));
				Vec3 ground = ground(client, player, at);
				if (ground != null || swims < 0.5f) { // crystals do not grow out of open water
					WeaponEffects.add("hammer_quake", ground == null ? at : ground, yaw, 0.0f, 0.0f, 1.0f);
				}
			}
			case GREAT_REAP -> WeaponEffects.add("umbral_arc", null, spot(player, 1.0f, yaw, 0.0, 0.0, 0.75, shift), yaw, tilt, over, 1.3f, 1.0f);
			case FISSURE -> shockwave(client, player, yaw, 2.9, 1.0f);
			case PULL -> WeaponEffects.add("whip_snap", motion.vineTo, yaw, 0.0f, 0.0f, 1.0f);
			case SLAM -> {
				float size = (float) (SunCombo.slamRadius(flaming, SunCombo.power(motion.raised)) / SunCombo.slamRadius(false, 0.0f));
				shockwave(client, player, yaw, SunCombo.slamAhead(flaming), size);
			}
			default -> {
			}
		}
	}

	/** The ring of the greatsword: over the ground so far ahead; for a swimmer who has none beneath, where the blade comes down. */
	private static void shockwave(Minecraft client, AbstractClientPlayer player, float yaw, double ahead, float size) {
		Vec3 at = player.position().add(Vec3.directionFromRotation(0.0f, yaw).scale(ahead));
		Vec3 ground = ground(client, player, at);
		boolean floats = ground == null && Swimming.amount(player, 1.0f) >= 0.5f;
		Vec3 middle = floats ? spot(player, 1.0f, yaw, ahead, 0.0, 0.0, Shift.SLAM) : ground == null ? at : ground;
		WeaponEffects.add("sun_shockwave", null, middle.add(0.0, 0.05, 0.0), yaw, floats ? tilt(player, 1.0f) : 0.0f, 0.0f, size, 1.0f);
	}

	/** The ground there, a step up or down, or null. */
	static Vec3 ground(Minecraft client, AbstractClientPlayer player, Vec3 at) {
		var ground = client.level.clip(new ClipContext(at.add(0.0, 1.5, 0.0), at.add(0.0, -2.5, 0.0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
		return ground.getType() == HitResult.Type.BLOCK ? new Vec3(at.x, ground.getLocation().y, at.z) : null;
	}

	private static boolean swung(AbstractClientPlayer player) {
		return player.swinging && player.swingTime == 0 && player.swingingArm == InteractionHand.MAIN_HAND;
	}

	private static void start(Motion motion, Act act) {
		motion.act = act;
		motion.start = ticks + 1; // shown from the end of this tick on
		motion.arcShown = false;
		motion.ended = null;
	}

	/** Whether the player cannot swing at all just now. */
	private static boolean busy(LocalPlayer player) {
		return SkyView.isUp() || player.isSpectator() || player.isUsingItem() || player.isHandsBusy() || !ClientPlayNetworking.canSend(WeaponSwingPayload.TYPE);
	}

	private static Technique technique(LocalPlayer player, int which) {
		return Technique.of(Style.of(player.getMainHandItem()), which);
	}

	/** Whether the weapon in hand has that stroke or technique, and it need not wait: of the strokes only the flurry of the whip does. */
	private static boolean ready(LocalPlayer player, int which) {
		Technique technique = technique(player, which);
		if (technique != null) {
			return technique.ready(player) && !Techniques.isBusy(player) && ClientPlayNetworking.canSend(TechniquePayload.TYPE);
		}
		WeaponSwings.Stroke stroke = Style.of(player.getMainHandItem()).stroke(which);
		return stroke != null && (stroke.motion() != WeaponMotionPayload.FLURRY || WeaponSwings.waiting(player, 0.0f) <= 0.0f);
	}

	/** The next swing of the left click, a stroke or a technique, whatever that is with the weapon in hand. */
	private static void act(Minecraft client, LocalPlayer player, int which) {
		Technique technique = technique(player, which);
		if (technique == null) {
			swing(client, player, which);
			return;
		}
		// the server starts it
		ClientPlayNetworking.send(new TechniquePayload(which, true));
		free = ticks + ANSWER;
		holding = technique.held ? which : 0;
		step = -1;
	}

	/** Starts a swing on the player's own screen and asks the server for it: the next one of the left click, or the stroke with a key of its own. */
	private static void swing(Minecraft client, LocalPlayer player, int which) {
		Style style = Style.of(player.getMainHandItem());
		// a little less time to follow on than there is for the eye
		step = which < 0 ? which : step >= 0 && ticks + 1 - free <= WeaponSwings.CHAIN ? step + 1 : 0;
		Motion motion = MOTIONS.computeIfAbsent(player.getId(), id -> held());
		WeaponSwings.Stroke stroke = style.stroke(step);
		start(motion, Act.of(stroke.motion()));
		free = motion.start + stroke.length();
		int aimed = client.hitResult instanceof EntityHitResult hit && hit.getEntity() instanceof LivingEntity ? hit.getEntity().getId() : -1;
		ClientPlayNetworking.send(new WeaponSwingPayload(step, aimed));
	}

	/**
	 * Left click with one of the weapons, held or not: one swing after the other at the weapon's pace, whatever is under the
	 * crosshair; a click that comes too early waits. Blocks are mined at the same time, by the game. True keeps the game out.
	 */
	private static boolean attack(Minecraft client, LocalPlayer player, int clicks) {
		if (Style.of(player.getMainHandItem()) == null || busy(player)) {
			return false;
		}
		if (client.hitResult instanceof EntityHitResult hit && (!(hit.getEntity() instanceof LivingEntity) || hit.getEntity() instanceof ArmorStand)) {
			return false; // boats, paintings, armour stands: as with any other item
		}
		if (ticks + 1 >= free && !thrown(player)) {
			int next = queued < 0 && ready(player, queued) ? queued : CLICK; // another key pressed while this one is held comes first
			queued = NOTHING;
			act(client, player, next);
		} else if (clicks > 0) {
			queued = CLICK;
		}
		return client.hitResult == null || client.hitResult.getType() != HitResult.Type.BLOCK;
	}

	/** One press, one technique; pressed in the middle of another one or of a swing, it waits. */
	static void press(Minecraft client, LocalPlayer player, int which) {
		if (busy(player) || !technique(player, which).ready(player)) {
			return;
		}
		if (ticks + 1 >= free && !thrown(player) && ready(player, which)) {
			queued = NOTHING;
			act(client, player, which);
		} else if (holding == 0) {
			queued = which;
		}
	}

	/** One of the keys for a stroke of its own, at the end of a tick: like the left click it goes on while it is held, and pressed too early it waits. */
	public static void stroke(Minecraft client, KeyMapping key, int which) {
		boolean pressed = false;
		while (key.consumeClick()) {
			pressed = true;
		}
		LocalPlayer player = client.player;
		if (!pressed && !key.isDown() || player == null || client.screen != null || Style.of(player.getMainHandItem()) == null || busy(player)) {
			return;
		}
		if (technique(player, which) != null) {
			if (pressed) {
				press(client, player, which);
			}
			return;
		}
		if (!ready(player, which)) {
			return;
		}
		if (ticks + 1 >= free && !thrown(player)) {
			queued = NOTHING;
			swing(client, player, which);
		} else if (pressed) {
			queued = which;
		}
	}

	private static Motion held() {
		Motion motion = new Motion();
		motion.heldSince = ticks;
		return motion;
	}

	private static void dash(Minecraft client, DashPayload payload) {
		boolean own = client.player != null && client.player.getId() == payload.player();
		switch (payload.step()) {
			case DashPayload.START -> {
				Motion motion = MOTIONS.computeIfAbsent(payload.player(), id -> held());
				start(motion, Act.DASH);
				if (own) {
					free = motion.start + ThunderDash.END;
				}
			}
			case DashPayload.BLINK -> {
				Vec3 from = middle(client.level.getEntity(payload.player()), payload.from());
				Vec3 way = payload.to().subtract(payload.from());
				WeaponEffects.add("thunder_burst", from, 0.0f, 0.0f, 0.0f, 1.0f);
				WeaponEffects.add("thunder_burst", from.add(way), 0.0f, 0.0f, 0.0f, 1.0f);
				float yaw = (float) Math.toDegrees(Math.atan2(-way.x, way.z));
				float pitch = (float) -Math.toDegrees(Math.atan2(way.y, way.horizontalDistance()));
				int pieces = Math.max(1, (int) Math.round(way.length()));
				for (int i = 0; i < pieces; i++) {
					WeaponEffects.add("thunder_trail", from.add(way.scale((double) i / pieces)), yaw, pitch, 0.0f, (float) (way.length() / pieces));
				}
				if (own) {
					awayUntil = ticks < awayUntil ? 0 : ticks + ThunderDash.BACK - ThunderDash.BLINK + 2;
					glideFrom = payload.from();
					glideTo = payload.to();
					glideStart = ticks + 1;
				}
			}
			case DashPayload.BLOW -> {
				// out to the side of the weapon, turned over so that it runs from front to back like the blade
				if (client.level.getEntity(payload.player()) instanceof AbstractClientPlayer player) {
					boolean right = player.getMainArm() == HumanoidArm.RIGHT;
					WeaponEffects.add("thunder_arc", payload.to().add(0.0, 1.1 - Swimming.amount(player, 1.0f) * Shift.of(Style.THUNDER).down(), 0.0), player.getYRot() + (right ? 90.0f : -90.0f), 0.0f, right ? 180.0f : 0.0f, 1.0f);
				}
			}
			default -> {
			}
		}
	}

	/** By how much the camera lags behind the player after a blink. */
	public static Vec3 cameraOffset(Entity entity, float partialTick) {
		float share = glideTo == null ? 1.0f : Mth.clamp((now(partialTick) - glideStart) / GLIDE, 0.0f, 1.0f);
		if (share >= 1.0f || entity != Minecraft.getInstance().player || entity.position().distanceToSqr(glideTo) > entity.position().distanceToSqr(glideFrom)) {
			return Vec3.ZERO;
		}
		return glideFrom.subtract(glideTo).scale(1.0f - share);
	}

	// ------------------------------------------------------------------ how it looks

	/** One of the motions of a weapon, so many ticks in. */
	private record Moment(String motion, float time) {}

	/** What the player does with {@code stack}, the weapon drawn with {@code rig}, just now. */
	private static Moment moment(WeaponRig rig, ItemStack stack, Motion motion, float partialTick) {
		String name = "idle";
		float time = motion == null ? 0.0f : now(partialTick) - motion.heldSince;
		// A weapon has no motions but its own, and the one drawn need not be the one a motion began with: the mouse wheel
		// changes what is held between two ticks, and the own view goes on showing the old weapon for a moment.
		Style style = Style.of(stack);
		if (motion != null && motion.act != null && motion.act.style == style) {
			float acting = Math.max(0.0f, now(partialTick) - motion.start);
			if (motion.act == Act.DASH || motion.act == Act.RUSH) {
				int[] starts = motion.act == Act.DASH ? DASH_STARTS : RUSH_STARTS;
				acting = Math.min(acting, starts[3] - 0.01f);
				int step = acting < starts[1] ? 0 : acting < starts[2] ? 1 : 2;
				name = (motion.act == Act.DASH ? DASH : RUSH)[step];
				time = acting - starts[step];
			} else if (motion.act == Act.RAISE) {
				name = motion.act.motion;
				time = Math.min(acting, SunCombo.SLAM_RAISED);
			} else if (motion.act == Act.CHARGE && acting >= HammerWave.RAISE) {
				name = "charge_loop";
				time = acting - HammerWave.RAISE;
			} else if (motion.act == Act.DRAW && acting >= rig.length("draw")) {
				name = "draw_hold";
				time = acting - rig.length("draw");
			} else if (motion.act == Act.SPIN_END) {
				acting += motion.over;
				name = acting < 0.0f ? "spin_loop" : "spin_end"; // the turn before it goes on to its end
				time = acting < 0.0f ? KingAxe.TURN + acting : Math.min(acting, rig.length(name));
			} else if (motion.act.open() && acting >= motion.act.loopAt()) {
				name = motion.act.loop();
				time = acting - motion.act.loopAt();
			} else if (motion.act.throwing() && acting >= motion.act.length) {
				name = "throw_wait";
				time = acting - motion.act.length;
			} else if (motion.act.motion != null) {
				name = motion.act.motion;
				time = Math.min(acting, rig.length(name));
			}
		}
		return new Moment(name, time);
	}

	/** How the player holds it just now. {@code swims} is how far they lie in the water, in their own view always 0. */
	private static WeaponRig.Pose pose(WeaponRig rig, ItemStack stack, AbstractClientPlayer player, float partialTick, String view, float swims) {
		WeaponRig.Pose pose = swims < 1.0f ? pose(rig, stack, player, partialTick, "", view) : null;
		if (swims > 0.0f) {
			WeaponRig.Pose swimmer = pose(rig, stack, player, partialTick, WeaponRig.SWIM, view);
			pose = pose == null ? swimmer : pose.laid(swimmer, swims);
		}
		return player.getMainArm() == HumanoidArm.RIGHT ? pose : pose.mirrored();
	}

	private static WeaponRig.Pose pose(WeaponRig rig, ItemStack stack, AbstractClientPlayer player, float partialTick, String way, String view) {
		Motion motion = MOTIONS.get(player.getId());
		Style style = Style.of(stack);
		Moment moment = moment(rig, stack, motion, partialTick);
		WeaponRig.Pose pose = rig.pose(way + moment.motion + view, moment.time);
		if (motion != null && motion.act == Act.SHOOT && style == Style.BOW && moment.time < 1.0f && motion.raised < rig.length("draw")) {
			// let go before it was drawn all the way: the motion begins from there
			pose = rig.pose(way + "draw" + view, motion.raised).towards(pose, moment.time);
		}
		// only from motions of the weapon now held: another one may have been taken up meanwhile
		if (motion != null && motion.act == null && motion.ended != null && motion.ended.style == style && rig.has(motion.ended.motion)) {
			float settled = (now(partialTick) - motion.endedAt) / SETTLING;
			if (settled < 1.0f) {
				pose = rig.pose(way + motion.ended.motion + view, Math.min(motion.endedIn, rig.length(motion.ended.motion))).towards(pose, Math.max(0.0f, settled));
			}
		}
		return pose;
	}

	/** What the leading hand holds of that stack: one of two blades, or a bow bent as far as it is drawn. */
	private static ItemStack leading(WeaponRig rig, ItemStack stack, AbstractClientPlayer player, float partialTick) {
		if (!stack.is(ModItems.MIST_LONGBOW)) {
			return blade(stack, false);
		}
		Moment moment = moment(rig, stack, MOTIONS.get(player.getId()), partialTick);
		return MistBowView.bent(stack, moment.motion, moment.time);
	}

	/** The lash of the whip on that stack, or null for other weapons. It goes along with the pose. */
	private static HeldWeapon.Lash lash(WeaponRig rig, ItemStack stack, AbstractClientPlayer player, float partialTick, String view, float swims) {
		if (!stack.is(ModItems.VERDANT_WHIP)) {
			return null;
		}
		Motion motion = MOTIONS.get(player.getId());
		Moment moment = moment(rig, stack, motion, partialTick);
		float stretch = 1.0f;
		if (motion != null && motion.act == Act.PULL) {
			// as far as whoever it winds round, while it is out
			float needed = Mth.clamp(1.0f + ((float) motion.vineTo.distanceTo(player.getEyePosition(partialTick)) - LASH_REACH) / LASH_LENGTH, 0.3f, 1.8f);
			float out = Math.min((moment.time - 5.0f) / (WhipPull.GRIP - 5.0f), (WhipPull.TUG + 4.0f - moment.time) / 4.0f);
			stretch = Mth.lerp(Mth.clamp(out, 0.0f, 1.0f), 1.0f, needed);
		}
		return new HeldWeapon.Lash(moment.motion + view, moment.time, swims, stretch, player.getMainArm() == HumanoidArm.LEFT, stack.hasFoil());
	}

	/** The flames on that stack, or null. */
	private static HeldWeapon.Attached flame(AbstractClientPlayer player, ItemStack stack, float partialTick) {
		Long ignited = stack.get(ModComponents.SUN_IGNITED);
		if (ignited == null || !stack.is(ModItems.SUN_GREATSWORD)) {
			return null;
		}
		long since = player.level().getGameTime() - ignited;
		// the client's time may be a few ticks behind the server's
		return since >= -10 && since < SunCombo.FLAME_AT + SunCombo.FLAME_TICKS ? HeldWeapon.Attached.flames(Math.max(0.0f, since + partialTick)) : null;
	}

	/** What glows on the weapon just now. {@code own} is the player's own view, where some of it is smaller. */
	private static List<HeldWeapon.Attached> attached(AbstractClientPlayer player, ItemStack stack, float partialTick, boolean own) {
		Motion motion = MOTIONS.get(player.getId());
		Style style = Style.of(stack);
		Act act = motion == null || motion.act == null || motion.act.style != style ? null : motion.act;
		float acting = motion == null ? 0.0f : Math.max(0.0f, now(partialTick) - motion.start);
		List<HeldWeapon.Attached> glowing = new ArrayList<>();
		if (style == Style.BOW) {
			Moment moment = moment(rig(stack), stack, motion, partialTick);
			glowing.add(MistBowView.ring(moment.motion, moment.time, now(partialTick)));
		} else if (style == Style.AXE) {
			float turning = motion == null ? now(partialTick) : now(partialTick) - motion.vortex;
			if (!thrown(player)) {
				glowing.add(act == Act.ROOT_BIND || act == Act.GUARD_BREAK ? KingAxeView.vortex(player, act == Act.ROOT_BIND, acting, turning) : KingAxeView.vortex(player, turning));
			}
		} else if (style == Style.STAFF) {
			glowing.add(SoulFireView.flame(player, act == null ? null : act.motion, acting, motion == null ? now(partialTick) : Math.max(0.0f, now(partialTick) - motion.vortex)));
		} else if (style == Style.SUN) {
			HeldWeapon.Attached flame = flame(player, stack, partialTick);
			if (flame == null && act == Act.SUN_GATHER) {
				flame = HeldWeapon.Attached.flames(acting);
			} else if (flame == null && act == Act.SUN_BREAK && acting < FLAMES_OUT + FLAMES_SHRINK) {
				// burns on for the blow, then draws back the way it grew
				flame = acting < FLAMES_OUT ? new HeldWeapon.Attached("sun_flame", "burn", acting, 0.0f, 0.0f, 1.0f)
						: new HeldWeapon.Attached("sun_flame", "grow", 16.0f * (1.0f - (acting - FLAMES_OUT) / FLAMES_SHRINK), 0.0f, 0.0f, 1.0f);
			}
			if (flame != null) {
				glowing.add(flame);
			}
			float size = own ? 0.6f : 1.0f;
			if (act == Act.SUN_GATHER && acting >= GATHERS) {
				boolean full = acting >= SunBreak.FULL;
				boolean grown = acting >= GATHERS + 10.0f;
				glowing.add(new HeldWeapon.Attached("sun_gather", full ? "full" : grown ? "gather" : "grow", acting - GATHERS - (grown && !full ? 10.0f : 0.0f), SUN_AT, 0.0f, size));
			} else if (act == Act.SUN_BREAK && acting < SunBreak.BREAK_BLOW - 1) {
				glowing.add(new HeldWeapon.Attached("sun_gather", motion.raised >= SunBreak.FULL ? "full" : "gather", acting, SUN_AT, 0.0f, size));
			}
		} else if (style == Style.SCYTHE) {
			if (act == Act.UMBRAL_GATHER && acting >= GATHERS || act == Act.GREAT_REAP && acting < UmbralStorm.REAP_BLOW - 1) {
				boolean full = act == Act.UMBRAL_GATHER ? acting >= UmbralStorm.FULL : motion.raised >= UmbralStorm.FULL;
				glowing.add(new HeldWeapon.Attached("umbral_gather", full ? "full" : "gather", acting, BLADE_AHEAD, BLADE_DOWN, own ? 0.4f : 1.0f));
			}
		} else if (act == Act.CHARGE || act == Act.BLAST) {
			float gathered = act == Act.CHARGE ? Math.min(acting, motion.raised + 1 - motion.start) : motion.raised;
			if (act == Act.BLAST ? acting < GATHERED && gathered >= GATHERS : acting >= GATHERS) {
				glowing.add(new HeldWeapon.Attached("hammer_charge", gathered >= HammerWave.FULL ? "full" : "gather", acting, HEAD, 0.0f, own ? 0.45f : 1.0f));
			}
		}
		return glowing;
	}

	/** For the renderer of players: how this one holds its weapon, or null if in the game's own way. */
	public static HeldWeapon held(AbstractClientPlayer player, AvatarRenderState state, float partialTick) {
		ItemStack stack = player.getMainHandItem();
		WeaponRig rig = rig(stack);
		if (rig == null || state.isFallFlying || state.isAutoSpinAttack || state.isUsingItem && !raising(player) || state.deathTime > 0.0f
				|| player.isSleeping() || state.isSpectator) {
			return null;
		}
		Motion motion = MOTIONS.get(player.getId());
		if (state.swimAmount > 0.0f && motion != null && motion.crawls) {
			return null;
		}
		HeldWeapon.Lash lash = lash(rig, stack, player, partialTick, "", state.swimAmount);
		ItemStackRenderState item = null;
		ItemStackRenderState other = null;
		if (lash == null && !thrown(player)) {
			item = new ItemStackRenderState();
			Minecraft.getInstance().getItemModelResolver().updateForLiving(item, leading(rig, stack, player, partialTick), ItemDisplayContext.NONE, player);
			if (stack.is(ModItems.SAND_KING_TWINBLADES)) {
				other = new ItemStackRenderState();
				Minecraft.getInstance().getItemModelResolver().updateForLiving(other, blade(stack, true), ItemDisplayContext.NONE, player);
			}
		}
		return new HeldWeapon(rig, pose(rig, stack, player, partialTick, "", state.swimAmount), item, other, attached(player, stack, partialTick, false), lash);
	}

	/** Whether the player's other hand is on the weapon, so that nothing it holds is shown. */
	public static boolean hidesOffHand(AbstractClientPlayer player) {
		WeaponRig rig = rig(player.getMainHandItem());
		return rig != null && rig.twoHanded();
	}

	/** Draws the main hand in the player's own view; false to leave it to the game. */
	public static boolean drawOwn(ItemInHandRenderer renderer, AbstractClientPlayer player, float partialTick, ItemStack stack, float lowered,
			PoseStack poseStack, SubmitNodeCollector collector, int light) {
		WeaponRig rig = rig(stack);
		if (rig == null || player.isUsingItem() && !raising(player)) {
			return false;
		}
		WeaponRig.Pose pose = pose(rig, stack, player, partialTick, "_fp", 0.0f);
		boolean right = player.getMainArm() == HumanoidArm.RIGHT;
		Motion motion = MOTIONS.get(player.getId());
		boolean settled = motion != null && (motion.act != null || now(partialTick) - motion.heldSince > 8.0f) && player.getMainHandItem() == stack;
		poseStack.pushPose();
		// raised and lowered while changing items only, not after each blow
		poseStack.translate(0.0f, settled ? 0.0f : lowered * -0.6f, 0.0f);
		// from the camera's space to that of the player model, whose neck is 1.9 pixels below the eyes
		poseStack.mulPose(Axis.ZP.rotationDegrees(180.0f));
		poseStack.translate(0.0f, 1.9f / 16.0f, 0.0f);
		if (!player.isInvisible()) {
			arm(player, right ? pose.rightArm() : pose.leftArm(), right, poseStack, collector, light);
			if (rig.twoHanded() || player.getOffhandItem().isEmpty()) {
				arm(player, right ? pose.leftArm() : pose.rightArm(), !right, poseStack, collector, light);
			}
		}
		if (stack.is(ModItems.SAND_KING_TWINBLADES) && !thrown(player)) {
			poseStack.pushPose();
			poseStack.mulPose(WeaponRig.blocks(right ? pose.leftArm() : pose.rightArm()));
			rig.toWeapon(poseStack, pose, true);
			renderer.renderItem(player, blade(stack, true), ItemDisplayContext.NONE, poseStack, collector, light);
			poseStack.popPose();
		}
		poseStack.mulPose(WeaponRig.blocks(right ? pose.rightArm() : pose.leftArm()));
		HeldWeapon.Lash lash = lash(rig, stack, player, partialTick, "_fp", 0.0f);
		if (lash != null) {
			lash.submit(poseStack, collector, pose, light, 0);
		} else if (!thrown(player)) {
			poseStack.pushPose();
			rig.toWeapon(poseStack, pose, false);
			renderer.renderItem(player, leading(rig, stack, player, partialTick), ItemDisplayContext.NONE, poseStack, collector, light);
			poseStack.popPose();
		}
		attached(player, stack, partialTick, true).forEach(glowing -> glowing.submit(poseStack, collector, pose));
		poseStack.popPose();
		return true;
	}

	private static void arm(AbstractClientPlayer player, org.joml.Matrix4f pose, boolean right, PoseStack poseStack, SubmitNodeCollector collector, int light) {
		AvatarRenderer<AbstractClientPlayer> renderer = Minecraft.getInstance().getEntityRenderDispatcher().getPlayerRenderer(player);
		Identifier skin = player.getSkin().body().texturePath();
		PartPose rest = (right ? renderer.getModel().rightArm : renderer.getModel().leftArm).getInitialPose();
		poseStack.pushPose();
		poseStack.mulPose(WeaponRig.blocks(pose));
		// undo the pose the renderer gives a bare hand
		poseStack.mulPose(Axis.ZP.rotation(right ? -0.1f : 0.1f));
		poseStack.translate(-rest.x() / 16.0f, -rest.y() / 16.0f, -rest.z() / 16.0f);
		if (right) {
			renderer.renderRightHand(poseStack, collector, light, skin, player.isModelPartShown(PlayerModelPart.RIGHT_SLEEVE));
		} else {
			renderer.renderLeftHand(poseStack, collector, light, skin, player.isModelPartShown(PlayerModelPart.LEFT_SLEEVE));
		}
		poseStack.popPose();
	}
}
