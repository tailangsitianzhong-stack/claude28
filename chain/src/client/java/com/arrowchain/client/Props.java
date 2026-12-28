package com.arrowchain.client;

import com.arrowchain.Arena;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.monster.skeleton.Skeleton;
import net.minecraft.world.entity.monster.skeleton.WitherSkeleton;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** The bodies of those who play. They are only in the player's own game, do what the script says and nothing else, and nobody can hurt them. */
final class Props {
	private Props() {}

	/** What all of them have in common. */
	interface Prop {
		Actor actor();

		void drawing(boolean on, boolean anew);
	}

	static LivingEntity body(Actor actor, ClientLevel level) {
		LivingEntity body = switch (actor.kind) {
			case SKELETON -> new Bone(level, actor);
			case WITHER_SKELETON -> new Dark(level, actor);
			case WITHER -> new Boss(level, actor);
			case PLAYER -> new Me(level, actor);
		};
		if (actor.kind == Actor.Kind.SKELETON || actor.kind == Actor.Kind.WITHER_SKELETON) {
			body.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(actor.kind == Actor.Kind.SKELETON ? Items.BOW : Items.STONE_SWORD));
		}
		return body;
	}

	/** Before its own tick, so that its legs go as far as it does. */
	private static void place(LivingEntity body, Actor actor) {
		Vec3 at = actor.world(Scene.stage(), Scene.clock());
		body.setPos(at);
		body.setDeltaMovement(Vec3.ZERO);
		boolean drawn = actor.drawn(Scene.clock());
		((Prop) body).drawing(drawn, drawn && actor.starts(Scene.clock()));
	}

	/** After it, as its own tick turns it as it likes. */
	private static void face(LivingEntity body, Actor actor) {
		actor.turn(Scene.clock(), false);
		float yaw = Scene.stage().facing().toYRot() + actor.yaw;
		yaw = body.yHeadRotO + Mth.wrapDegrees(yaw - body.yHeadRotO); // the short way round
		body.setYRot(yaw);
		body.setYHeadRot(yaw);
		if (body instanceof Me) { // the game turns the body of a player after the head and the feet
			body.setXRot(actor.pitch);
			return;
		}
		body.setYBodyRot(body.yBodyRotO + Mth.clamp(Mth.wrapDegrees(yaw - body.yBodyRotO), -28.0f, 28.0f));
		body.setXRot(actor.pitch);
	}

	/** At once, for the first moment and after a cut. */
	static void snap(Actor actor) {
		LivingEntity body = actor.body;
		body.setPos(actor.world(Scene.stage(), Scene.clock()));
		actor.turn(Scene.clock(), true);
		float yaw = Scene.stage().facing().toYRot() + actor.yaw;
		body.setYRot(yaw);
		body.setYHeadRot(yaw);
		body.setYBodyRot(yaw);
		body.setXRot(actor.pitch);
		body.setOldPosAndRot();
		body.yHeadRotO = body.yBodyRotO = yaw;
	}

	private static final class Bone extends Skeleton implements Prop {
		private final Actor actor;

		private Bone(Level level, Actor actor) {
			super(EntityType.SKELETON, level);
			this.actor = actor;
		}

		@Override
		public Actor actor() {
			return actor;
		}

		@Override
		public void drawing(boolean on, boolean anew) {
			draw(this, on, anew);
			setLivingEntityFlag(1, on);
		}

		@Override
		public void aiStep() {
			place(this, actor);
			super.aiStep();
		}

		@Override
		public void tick() {
			super.tick();
			face(this, actor);
		}

		@Override
		public boolean isPushable() {
			return false;
		}
	}

	private static final class Dark extends WitherSkeleton implements Prop {
		private final Actor actor;

		private Dark(Level level, Actor actor) {
			super(EntityType.WITHER_SKELETON, level);
			this.actor = actor;
		}

		@Override
		public Actor actor() {
			return actor;
		}

		@Override
		public void drawing(boolean on, boolean anew) {
			setAggressive(actor.fights(Scene.clock()));
		}

		@Override
		public void aiStep() {
			place(this, actor);
			super.aiStep();
		}

		@Override
		public void tick() {
			super.tick();
			face(this, actor);
		}

		@Override
		public boolean isPushable() {
			return false;
		}
	}

	private static void draw(Mob body, boolean on, boolean anew) {
		if (!on || anew) {
			body.stopUsingItem();
		}
		if (on) {
			body.startUsingItem(InteractionHand.MAIN_HAND);
		}
		body.setAggressive(on);
	}

	private static final class Boss extends WitherBoss implements Prop {
		private final Actor actor;
		private boolean big = true;

		private Boss(Level level, Actor actor) {
			super(EntityType.WITHER, level);
			this.actor = actor;
			size(Script.BIG);
		}

		private void size(double size) {
			getAttribute(Attributes.SCALE).setBaseValue(size);
			refreshDimensions();
		}

		@Override
		public Actor actor() {
			return actor;
		}

		@Override
		public void drawing(boolean on, boolean anew) {}

		@Override
		public void aiStep() {
			int t = Scene.clock();
			if (big && t >= Script.BACK) { // or it would not come through the portal
				big = false;
				size(1.15);
			}
			if (t > Script.BACK && t <= Script.BACK + 24) { // and it would look small behind them
				size(Mth.lerp((t - Script.BACK) / 24.0, 1.15, 1.5));
			}
			setInvulnerableTicks(t >= Script.RISES && t < Script.RISES + 30 ? 1 + (t - Script.RISES) / 3 * 5 % 10 : 0);
			place(this, actor);
			if (t < Script.LAST.from() || !Scene.hides(this)) { // no smoke where it is not to be seen
				super.aiStep();
			}
		}

		@Override
		public void tick() {
			super.tick();
			face(this, actor);
			// until it is hit, each head looks at something else
			float bored = 1.0f - Mth.clamp((Scene.clock() - Script.RISES) / 12.0f, 0, 1);
			for (int side = 0; side < 2; side++) {
				getHeadXRots()[side] = getXRot() + 14.0f * bored * Mth.sin(Scene.clock() * 0.05f + side * 2);
				getHeadYRots()[side] = yBodyRot + (side == 0 ? -1 : 1) * 28.0f * bored * (1 + Mth.sin(Scene.clock() * 0.04f + side));
			}
		}

		@Override
		public boolean isPushable() {
			return false;
		}
	}

	/** The player, once the camera has left them; they look and are dressed the same. */
	private static final class Me extends RemotePlayer implements Prop {
		private final Actor actor;

		private Me(ClientLevel level, Actor actor) {
			super(level, new GameProfile(UUID.randomUUID(), "arrowchain"));
			this.actor = actor;
			LocalPlayer player = Minecraft.getInstance().player;
			getEntityData().set(DATA_PLAYER_MODE_CUSTOMISATION, player.getEntityData().get(DATA_PLAYER_MODE_CUSTOMISATION));
			for (EquipmentSlot slot : EquipmentSlot.values()) {
				ItemStack worn = player.getItemBySlot(slot);
				setItemSlot(slot, worn.isEmpty() ? new ItemStack(usual(slot)) : worn.copy());
			}
		}

		/** For those who come with nothing. */
		private static net.minecraft.world.item.Item usual(EquipmentSlot slot) {
			return switch (slot) {
				case MAINHAND -> Items.IRON_SWORD;
				case OFFHAND -> Items.SHIELD;
				case HEAD -> Items.IRON_HELMET;
				case CHEST -> Items.IRON_CHESTPLATE;
				case LEGS -> Items.IRON_LEGGINGS;
				case FEET -> Items.IRON_BOOTS;
				default -> Items.AIR;
			};
		}

		@Override
		protected PlayerInfo getPlayerInfo() {
			Minecraft client = Minecraft.getInstance();
			return client.getConnection().getPlayerInfo(client.player.getUUID());
		}

		@Override
		public boolean shouldShowName() {
			return false;
		}

		@Override
		public Actor actor() {
			return actor;
		}

		@Override
		public void drawing(boolean on, boolean anew) {
			boolean blocks = actor.blocks(Scene.clock()) && getOffhandItem().is(Items.SHIELD);
			if (blocks && !isUsingItem()) {
				startUsingItem(InteractionHand.OFF_HAND);
			} else if (!blocks) {
				stopUsingItem();
			}
			setLivingEntityFlag(1, blocks);
			setLivingEntityFlag(2, blocks);
		}

		@Override
		public void aiStep() {
			place(this, actor);
			setShiftKeyDown(actor.ducked(Scene.clock()));
			super.aiStep();
		}

		@Override
		public void tick() {
			super.tick();
			face(this, actor);
		}

		@Override
		public boolean isPushable() {
			return false;
		}
	}

	static final class Shaft extends Arrow {
		private final Flight flight;
		private Vec3 sticks;
		private float turned;

		Shaft(Level level, Flight flight) {
			super(EntityType.ARROW, level);
			this.flight = flight;
			put(flight.from);
			setOldPosAndRot();
		}

		private void put(float t) {
			Arena.Stage stage = Scene.stage();
			Vec3 at = Flight.world(stage, flight.real(flight.line(t)));
			Vec3 way = Flight.world(stage, flight.way(t)).subtract(Flight.world(stage, Vec3.ZERO));
			setPos(at);
			setYRot((float) Math.toDegrees(Math.atan2(way.x, way.z)));
			setXRot((float) Math.toDegrees(Math.atan2(way.y, way.horizontalDistance())));
		}

		Flight flight() {
			return flight;
		}

		@Override
		public void tick() {
			int t = Scene.clock();
			if (t <= flight.to) {
				Vec3 before = position();
				put(t);
				if (before.distanceToSqr(position()) > 36) { // through the portal, not along the way between
					setOldPosAndRot();
				}
				if (!flight.plain) {
					level().addParticle(ParticleTypes.CRIT, getX(), getY(), getZ(), 0, 0, 0);
				}
			} else if (flight.hits != null) {
				// it stays in them and turns with them
				LivingEntity body = flight.hits.body;
				if (sticks == null) {
					sticks = position().subtract(body.position()).yRot((float) Math.toRadians(body.yBodyRot));
					turned = getYRot() + body.yBodyRot;
				}
				setPos(body.position().add(sticks.yRot((float) -Math.toRadians(body.yBodyRot))));
				setYRot(turned - body.yBodyRot);
				yRotO = getYRot();
			}
		}
	}
}
