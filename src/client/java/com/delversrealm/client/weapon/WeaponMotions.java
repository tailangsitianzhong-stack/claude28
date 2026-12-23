package com.delversrealm.client.weapon;

import com.delversrealm.item.ModItems;
import com.delversrealm.item.ScytheReap;
import com.delversrealm.item.SunCombo;
import com.delversrealm.item.ThunderDash;
import com.delversrealm.network.DashPayload;
import com.delversrealm.network.ScytheReapPayload;
import com.delversrealm.network.ScytheSlashPayload;
import com.delversrealm.network.SunSwingPayload;
import com.delversrealm.network.ThunderDashPayload;
import com.delversrealm.network.WeaponMotionPayload;
import com.delversrealm.storage.ModComponents;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.event.client.player.ClientPreAttackCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Weapons that players hold and swing in their own way: the dash of the thunder sword, the three blows of the sun
 * greatsword and the sweeps of the umbral scythe as the client sees them.
 */
public final class WeaponMotions {
	/** The motions of the dash, one after the other, with the ticks they start at. */
	private static final String[] DASH = {"dash_out", "dash_slash", "dash_return"};
	private static final int[] DASH_STARTS = {0, ThunderDash.BLINK, ThunderDash.BACK, ThunderDash.END};
	/** When the blade passes in front of the player in "slash", in ticks. */
	private static final int SLASH_BLOW = 3;
	/** A swing that is this far along gives way to the next one. */
	private static final int SLASH_YIELDS = 5;
	/** The camera takes this long to follow a blink, so that it is a rush and no cut. */
	private static final float GLIDE = 1.6f;

	/** When the arcs of the swings and the shock of the slam show, in ticks. */
	private static final int ARC_AT = 7;
	/** A motion with the greatsword that nothing follows eases into the stance in so many ticks. */
	private static final float SETTLING = 4.0f;

	/** When the arc of a sweep of the scythe shows, in ticks. */
	private static final int REAP_ARC_AT = 4;

	private enum Act {
		SLASH(null, 0), DASH(null, 0), SWING1("swing1", SunCombo.LENGTHS[0]), SWING2("swing2", SunCombo.LENGTHS[1]), SLAM("slam", SunCombo.LENGTHS[2]),
		IGNITE("ignite", SunCombo.IGNITE_TICKS), REAP("reap", ScytheReap.LENGTH), REAP_BACK("reap_back", ScytheReap.LENGTH);

		/** The name and length in ticks of the motion, for those that are one motion from start to end. */
		final String motion;
		final int length;

		Act(String motion, int length) {
			this.motion = motion;
			this.length = length;
		}

		boolean sun() {
			return this == SWING1 || this == SWING2 || this == SLAM || this == IGNITE;
		}

		boolean reap() {
			return this == REAP || this == REAP_BACK;
		}
	}

	private static final Act[] BLOWS = {Act.SWING1, Act.SWING2, Act.SLAM};
	private static final Act[] SWEEPS = {Act.REAP, Act.REAP_BACK};

	private static final class Motion {
		int heldSince;
		Act act;
		int start;
		boolean arcShown;
		/** The last blow of the greatsword or sweep of the scythe, when it ends, and whether the next one has been asked for already. */
		int step = -1;
		int stepEnd;
		boolean queued;
		/** Only the look of a swing the game made: it is no blow and stands in the way of none. */
		boolean visual;
		/** The motion that just ended and is to ease into the stance, and when. */
		Act ended;
		int endedAt;
	}

	private static Map<Item, WeaponRig> rigs;
	private static final Map<Integer, Motion> MOTIONS = new HashMap<>();
	/** Counts the client's ticks; all times here are measured with it. */
	private static int ticks;

	private static Vec3 glideFrom;
	private static Vec3 glideTo;
	private static int glideStart;
	/** Until when the own player hangs beside the enemy; over earlier with the blink back. */
	private static int awayUntil;

	private WeaponMotions() {}

	public static void init() {
		ClientPreAttackCallback.EVENT.register(WeaponMotions::attack);
		ClientTickEvents.START_CLIENT_TICK.register(client -> {
			if (ticks < awayUntil && client.player != null) {
				client.player.setDeltaMovement(Vec3.ZERO); // no falling or running off in the few ticks beside the enemy
			}
		});
		ClientTickEvents.END_CLIENT_TICK.register(WeaponMotions::tick);
		ClientPlayNetworking.registerGlobalReceiver(DashPayload.TYPE, (payload, context) -> dash(context.client(), payload));
		ClientPlayNetworking.registerGlobalReceiver(WeaponMotionPayload.TYPE, (payload, context) -> {
			Act act = switch (payload.motion()) {
				case WeaponMotionPayload.IGNITE -> Act.IGNITE;
				case WeaponMotionPayload.REAP -> Act.REAP;
				case WeaponMotionPayload.REAP_BACK -> Act.REAP_BACK;
				default -> BLOWS[Math.floorMod(payload.motion(), BLOWS.length)];
			};
			start(MOTIONS.computeIfAbsent(payload.player(), id -> held()), act);
		});
		ClientPlayNetworking.registerGlobalReceiver(ScytheSlashPayload.TYPE, (payload, context) -> {
			Vec3 way = payload.to().subtract(payload.from());
			float yaw = (float) Math.toDegrees(Math.atan2(-way.x, way.z));
			float pitch = (float) -Math.toDegrees(Math.atan2(way.y, way.horizontalDistance()));
			WeaponEffects.fly("umbral_slash", "fly", "fade", payload.from(), payload.to(), ScytheReap.SPEED, yaw, pitch);
		});
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> client.execute(() -> {
			MOTIONS.clear();
			awayUntil = 0;
			glideTo = null;
		}));
	}

	static float now(float partialTick) {
		return ticks + partialTick;
	}

	static int ticks() {
		return ticks;
	}

	private static WeaponRig rig(ItemStack stack) {
		if (rigs == null) {
			rigs = Map.of(ModItems.THUNDER_SWORD, new WeaponRig("thunder_sword", 0.56f, -6.1f, false),
					ModItems.SUN_GREATSWORD, new WeaponRig("sun_greatsword", 0.88f, -4.55f, true),
					ModItems.UMBRAL_SCYTHE, new WeaponRig("umbral_scythe", 0.9f, 0.3f, true));
		}
		return rigs.get(stack.getItem());
	}

	// ------------------------------------------------------------------ what players do

	private static void tick(Minecraft client) {
		if (client.level == null || client.isPaused()) {
			return;
		}
		ticks++;
		MOTIONS.keySet().removeIf(id -> client.level.getEntity(id) == null);
		for (AbstractClientPlayer player : client.level.players()) {
			if (rig(player.getMainHandItem()) == null) {
				MOTIONS.remove(player.getId());
				continue;
			}
			Motion motion = MOTIONS.computeIfAbsent(player.getId(), id -> held());
			if (player.getMainHandItem().is(ModItems.SUN_GREATSWORD)) {
				greatsword(client, player, motion);
				continue;
			}
			if (player.getMainHandItem().is(ModItems.UMBRAL_SCYTHE)) {
				scythe(client, player, motion);
				continue;
			}
			int age = ticks - motion.start;
			if (motion.act == Act.DASH && age >= ThunderDash.END || motion.act != null && motion.act.motion != null) {
				motion.act = null;
				motion.heldSince = ticks;
			}
			boolean swung = swung(player);
			if (swung && (motion.act == null || motion.act == Act.SLASH && age >= SLASH_YIELDS)) {
				motion.act = Act.SLASH;
				motion.start = ticks;
				motion.arcShown = false;
			} else if (motion.act == Act.SLASH && age >= SLASH_BLOW && !motion.arcShown) {
				motion.arcShown = true;
				Vec3 ahead = Vec3.directionFromRotation(0.0f, player.getYRot());
				WeaponEffects.add("thunder_arc", player.position().add(ahead.scale(1.6)).add(0.0, 1.2, 0.0), player.getYRot(), 0.0f,
						player.getMainArm() == HumanoidArm.RIGHT ? 0.0f : 180.0f, 1.0f);
			} else if (motion.act == Act.SLASH && age >= 8) {
				motion.act = null;
				motion.heldSince = ticks;
			}
		}
	}

	private static boolean swung(AbstractClientPlayer player) {
		return player.swinging && player.swingTime == 0 && player.swingingArm == InteractionHand.MAIN_HAND;
	}

	private static void start(Motion motion, Act act) {
		motion.act = act;
		motion.start = ticks + 1; // shown from the end of this tick on
		motion.arcShown = false;
		motion.visual = false;
		motion.ended = null;
	}

	/** Ends a motion whose time is up, to ease from it into the stance. */
	private static boolean ends(Motion motion) {
		if (ticks - motion.start < motion.act.length) {
			return false;
		}
		motion.ended = motion.act;
		motion.endedAt = ticks;
		motion.act = null;
		motion.heldSince = ticks;
		return true;
	}

	/** One tick of somebody holding the scythe. */
	private static void scythe(Minecraft client, AbstractClientPlayer player, Motion motion) {
		if (motion.act != null && !motion.act.reap()) {
			motion.act = null;
		}
		if (motion.act != null && ends(motion)) {
			return;
		}
		if (motion.act == null) {
			if (swung(player)) { // a blow that sends nothing flying: the look of a sweep, nothing more
				start(motion, Act.REAP);
				motion.start = ticks;
				motion.arcShown = true;
				motion.visual = true;
			}
			return;
		}
		if (!motion.arcShown && ticks - motion.start >= REAP_ARC_AT) {
			motion.arcShown = true;
			// the sweep back comes from the other side, and so does everything of a left-handed player
			boolean back = (motion.act == Act.REAP_BACK) == (player.getMainArm() == HumanoidArm.RIGHT);
			WeaponEffects.add("umbral_arc", null, player.position().add(0.0, 0.75, 0.0), player.getYRot(), 0.0f, back ? 180.0f : 0.0f, 1.0f, 1.0f);
		}
	}

	/**
	 * A click with the scythe at full strength: tell the server to send a cut flying. The blow itself stays the game's
	 * own, so this never takes the click away.
	 */
	private static void reap(Minecraft client, LocalPlayer player) {
		if (player.isSpectator() || player.getAttackStrengthScale(0.5f) <= 0.9f || !ClientPlayNetworking.canSend(ScytheReapPayload.TYPE)) {
			return;
		}
		int aimed = -1;
		if (client.hitResult instanceof EntityHitResult hit) {
			if (!(hit.getEntity() instanceof Enemy)) {
				return; // no cut through the herd when butchering, nor at things
			}
			aimed = hit.getEntity().getId();
		} else {
			Entity far = aimedAt(player, ScytheReap.RANGE, e -> e instanceof Enemy && e.isAlive() && player.hasLineOfSight(e));
			if (far != null) {
				aimed = far.getId();
			} else if (client.hitResult != null && client.hitResult.getType() == HitResult.Type.BLOCK && !foeNear(player, ScytheReap.RANGE)) {
				return; // mining
			}
		}
		Motion motion = MOTIONS.computeIfAbsent(player.getId(), id -> held());
		if (motion.act != null && motion.act.reap() && !motion.visual && ticks + 1 - motion.start < motion.act.length - 2) {
			return;
		}
		int step = motion.step >= 0 && ticks + 1 - motion.stepEnd <= SunCombo.CHAIN - 2 ? (motion.step + 1) % SWEEPS.length : 0;
		start(motion, SWEEPS[step]);
		motion.step = step;
		motion.stepEnd = motion.start + SWEEPS[step].length;
		ClientPlayNetworking.send(new ScytheReapPayload(step, aimed));
	}

	/** One tick of somebody holding the greatsword. */
	private static void greatsword(Minecraft client, AbstractClientPlayer player, Motion motion) {
		if (motion.act != null && !motion.act.sun()) {
			motion.act = null;
		}
		int age = ticks - motion.start;
		if (motion.act != null && ends(motion)) {
			if (motion.queued && player == client.player) {
				motion.queued = false;
				blow(motion, -1);
			}
			return;
		}
		if (motion.act == null) {
			if (swung(player)) { // the game's own swing, at animals or at blocks: the look of the first blow, nothing more
				start(motion, Act.SWING1);
				motion.start = ticks;
				motion.arcShown = true;
				motion.visual = true;
			}
			return;
		}
		int shows = motion.act == Act.SLAM ? SunCombo.BLOWS[2] : ARC_AT;
		if (motion.act == Act.IGNITE || motion.arcShown || age < shows) {
			return;
		}
		motion.arcShown = true;
		boolean flaming = SunCombo.sinceIgnited(player.getMainHandItem(), client.level.getGameTime()) >= 0;
		boolean right = player.getMainArm() == HumanoidArm.RIGHT;
		if (motion.act == Act.SLAM) {
			Vec3 ahead = Vec3.directionFromRotation(0.0f, player.getYRot());
			Vec3 at = player.position().add(ahead.scale(flaming ? SunCombo.FLAME_SLAM_AHEAD : SunCombo.SLAM_AHEAD));
			// on the ground there, a step up or down
			var ground = client.level.clip(new ClipContext(at.add(0.0, 1.5, 0.0), at.add(0.0, -2.5, 0.0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
			if (ground.getType() == HitResult.Type.BLOCK) {
				at = new Vec3(at.x, ground.getLocation().y, at.z);
			}
			WeaponEffects.add("sun_shockwave", null, at.add(0.0, 0.05, 0.0), player.getYRot(), 0.0f, 0.0f, flaming ? 1.25f : 1.0f, 1.0f);
		} else {
			boolean back = (motion.act == Act.SWING2) == right; // the second swing comes from the other side
			WeaponEffects.add("sun_arc", null, player.position().add(0.0, 0.7, 0.0), player.getYRot(), 0.0f, back ? 180.0f : 0.0f, flaming ? 1.5f : 1.0f,
					1.0f);
		}
	}

	/** Starts the next of the three blows on the player's own screen and asks the server for it. */
	private static void blow(Motion motion, int aimed) {
		// a little less time to follow on than the server allows
		int step = motion.step >= 0 && ticks + 1 - motion.stepEnd <= SunCombo.CHAIN - 2 ? (motion.step + 1) % BLOWS.length : 0;
		start(motion, BLOWS[step]);
		motion.step = step;
		motion.stepEnd = motion.start + SunCombo.LENGTHS[step];
		motion.queued = false;
		ClientPlayNetworking.send(new SunSwingPayload(step, aimed));
	}

	/** Left click with the greatsword, held or not: one blow after the other, except at animals, things and blocks. */
	private static boolean swingGreatsword(Minecraft client, LocalPlayer player, int clicks) {
		if (player.isSpectator() || !ClientPlayNetworking.canSend(SunSwingPayload.TYPE)) {
			return false;
		}
		int aimed = -1;
		if (client.hitResult instanceof EntityHitResult hit) {
			if (!(hit.getEntity() instanceof Enemy)) {
				return false;
			}
			aimed = hit.getEntity().getId();
		}
		Motion motion = MOTIONS.computeIfAbsent(player.getId(), id -> held());
		if (motion.act != null && motion.act.sun() && !motion.visual && ticks + 1 - motion.start < motion.act.length) {
			motion.queued |= clicks > 0 && motion.act != Act.IGNITE;
			return true;
		}
		if (aimed < 0 && client.hitResult != null && client.hitResult.getType() == HitResult.Type.BLOCK && !foeNear(player, SunCombo.FLAME_SWING_RANGE)) {
			return false; // mining
		}
		blow(motion, aimed);
		return true;
	}

	private static boolean foeNear(LocalPlayer player, double range) {
		return !player.level().getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(range),
				e -> e instanceof Enemy && e.isAlive()).isEmpty();
	}

	private static Motion held() {
		Motion motion = new Motion();
		motion.heldSince = ticks;
		return motion;
	}

	/** Left click with the thunder sword at an enemy out of reach: ask the server for a dash instead of hitting the air. */
	private static boolean attack(Minecraft client, LocalPlayer player, int clicks) {
		if (player.getMainHandItem().is(ModItems.SUN_GREATSWORD)) {
			return swingGreatsword(client, player, clicks);
		}
		if (player.getMainHandItem().is(ModItems.UMBRAL_SCYTHE)) {
			if (clicks > 0) {
				reap(client, player);
			}
			return false;
		}
		if (!player.getMainHandItem().is(ModItems.THUNDER_SWORD)) {
			return false;
		}
		Motion motion = MOTIONS.get(player.getId());
		if (motion != null && motion.act == Act.DASH && ticks - motion.start < ThunderDash.END) {
			return true;
		}
		if (clicks == 0 || client.hitResult instanceof EntityHitResult || !ClientPlayNetworking.canSend(ThunderDashPayload.TYPE)) {
			return false;
		}
		Entity target = aimedAt(player, ThunderDash.RANGE, e -> ThunderDash.canDash(player, e, ThunderDash.RANGE));
		if (target == null) {
			return false;
		}
		ClientPlayNetworking.send(new ThunderDashPayload(target.getId()));
		return true;
	}

	/** The nearest of those wanted within range under the crosshair or, the farther away the more, next to it. */
	private static Entity aimedAt(LocalPlayer player, double range, Predicate<LivingEntity> wanted) {
		Vec3 eye = player.getEyePosition();
		Vec3 look = player.getViewVector(1.0f);
		Vec3 end = player.level().clip(new ClipContext(eye, eye.add(look.scale(range)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player))
				.getLocation();
		Entity best = null;
		double nearest = Double.MAX_VALUE;
		for (LivingEntity entity : player.level().getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(range + 2.0), wanted::test)) {
			double margin = 0.2 + 0.03 * entity.distanceTo(player);
			var hit = entity.getBoundingBox().inflate(margin).clip(eye, end);
			if (hit.isPresent() && hit.get().distanceToSqr(eye) < nearest) {
				nearest = hit.get().distanceToSqr(eye);
				best = entity;
			}
		}
		return best;
	}

	private static void dash(Minecraft client, DashPayload payload) {
		boolean own = client.player != null && client.player.getId() == payload.player();
		switch (payload.step()) {
			case DashPayload.START -> {
				Motion motion = MOTIONS.computeIfAbsent(payload.player(), id -> held());
				motion.act = Act.DASH;
				motion.start = ticks + 1; // shown from the end of this tick on
			}
			case DashPayload.BLINK -> {
				Vec3 from = payload.from().add(0.0, 1.0, 0.0);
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
					WeaponEffects.add("thunder_arc", payload.to().add(0.0, 1.1, 0.0), player.getYRot() + (right ? 90.0f : -90.0f), 0.0f, right ? 180.0f : 0.0f, 1.0f);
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

	private static WeaponRig.Pose pose(WeaponRig rig, AbstractClientPlayer player, float partialTick, String view) {
		Motion motion = MOTIONS.get(player.getId());
		String name = "idle";
		float time = motion == null ? 0.0f : now(partialTick) - motion.heldSince;
		if (motion != null && motion.act != null) {
			float acting = Math.max(0.0f, now(partialTick) - motion.start);
			if (motion.act == Act.SLASH && acting < rig.length("slash")) {
				name = "slash";
				time = acting;
			} else if (motion.act == Act.DASH && acting < ThunderDash.END) {
				int step = acting < DASH_STARTS[1] ? 0 : acting < DASH_STARTS[2] ? 1 : 2;
				name = DASH[step];
				time = acting - DASH_STARTS[step];
			} else if (motion.act.motion != null) {
				name = motion.act.motion;
				time = Math.min(acting, rig.length(name));
			} else {
				time = 0.0f;
			}
		}
		WeaponRig.Pose pose = rig.pose(name + view, time);
		// only from motions of the weapon now held: another one may have been taken up meanwhile
		if (motion != null && motion.act == null && motion.ended != null && rig.has(motion.ended.motion)) {
			float settled = (now(partialTick) - motion.endedAt) / SETTLING;
			if (settled < 1.0f) {
				pose = rig.pose(motion.ended.motion + view, rig.length(motion.ended.motion)).towards(pose, Math.max(0.0f, settled));
			}
		}
		return player.getMainArm() == HumanoidArm.RIGHT ? pose : pose.mirrored();
	}

	/** The flames on the blade of that stack, or null. */
	private static HeldWeapon.Flame flame(AbstractClientPlayer player, ItemStack stack, float partialTick) {
		Long ignited = stack.get(ModComponents.SUN_IGNITED);
		if (ignited == null || !stack.is(ModItems.SUN_GREATSWORD)) {
			return null;
		}
		long since = player.level().getGameTime() - ignited;
		// the client's time may be a few ticks behind the server's
		return since >= -10 && since < SunCombo.FLAME_AT + SunCombo.FLAME_TICKS ? HeldWeapon.Flame.after(Math.max(0.0f, since + partialTick)) : null;
	}

	/** For the renderer of players: how this one holds its weapon, or null if in the game's own way. */
	public static HeldWeapon held(AbstractClientPlayer player, AvatarRenderState state, float partialTick) {
		ItemStack stack = player.getMainHandItem();
		WeaponRig rig = rig(stack);
		if (rig == null || state.isFallFlying || state.isAutoSpinAttack || state.isUsingItem || state.swimAmount > 0.0f || state.deathTime > 0.0f
				|| player.isSleeping() || state.isSpectator) {
			return null;
		}
		ItemStackRenderState item = new ItemStackRenderState();
		Minecraft.getInstance().getItemModelResolver().updateForLiving(item, stack, ItemDisplayContext.NONE, player);
		return new HeldWeapon(rig, pose(rig, player, partialTick, ""), item, flame(player, stack, partialTick));
	}

	/** Whether the player's other hand is on the weapon, so that nothing it holds is shown. */
	public static boolean hidesOffHand(AbstractClientPlayer player) {
		WeaponRig rig = rig(player.getMainHandItem());
		return rig != null && rig.twoHanded() && !player.isUsingItem();
	}

	/** Draws the main hand in the player's own view; false to leave it to the game. */
	public static boolean drawOwn(ItemInHandRenderer renderer, AbstractClientPlayer player, float partialTick, ItemStack stack, float lowered,
			PoseStack poseStack, SubmitNodeCollector collector, int light) {
		WeaponRig rig = rig(stack);
		if (rig == null || player.isUsingItem()) {
			return false;
		}
		WeaponRig.Pose pose = pose(rig, player, partialTick, "_fp");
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
		poseStack.mulPose(WeaponRig.blocks(right ? pose.rightArm() : pose.leftArm()));
		poseStack.pushPose();
		rig.toWeapon(poseStack, pose);
		renderer.renderItem(player, stack, ItemDisplayContext.NONE, poseStack, collector, light);
		poseStack.popPose();
		HeldWeapon.Flame flame = flame(player, stack, partialTick);
		if (flame != null) {
			flame.submit(poseStack, collector, pose);
		}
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
