package com.delversrealm.enemy;

import com.delversrealm.dungeon.Breach;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * A hand of the gaoler king, which breaks through the wall to the side of the room, does one thing or two and lies on the floor for
 * a while before it is drawn back. That is when it is best hit; if it is hit hard, it is drawn back at once.
 */
public class GaolerHand extends KingPart {
	/** Its middle lies so far before the wrist, where the model has its origin. */
	public static final double AHEAD = 3.0;
	/** How far its middle is from the wall. */
	private static final double REACHES = 4.0;
	/** How long the wall cracks before it comes. */
	private static final int COMES = 14;
	private static final int EMERGE = 16;
	/** When it is on the floor. */
	private static final int LANDS = 12;
	private static final int SLAM = 40;
	private static final int SLAMS = 24;
	private static final int SWEEP = 44;
	private static final int SWEEP_FROM = 20;
	private static final int SWEEP_TO = 32;
	private static final int GRAB = 44;
	private static final int GRABS = 24;
	private static final int CRUSHES = 32;
	private static final int LETS_GO = 41;
	private static final int RETREAT = 16;
	private static final double PALM = 3.0;
	private static final double FIST = 2.1;
	/** The ring its slam sends out: how wide it gets, and by how much each tick. */
	private static final double RING = 10.0;
	private static final double RING_SPEED = 0.55;
	/** From one end of the wall to the other. */
	private static final double END = 5.0;
	/** The share of the king's health after the loss of which it is drawn back. */
	private static final float ENOUGH = 0.06f;

	public enum Deed { SLAM, SWEEP, GRAB }

	private enum Stage { AWAY, WAITING, EMERGING, ACTING, LYING, LEAVING }

	private final boolean right;
	private Stage stage = Stage.AWAY;
	private Direction side;
	private double along;
	private Deed deed;
	private int more;
	private int left;
	private float lost;
	private LivingEntity caught;
	private final Set<UUID> hit = new HashSet<>();

	/** Both hands sound alike. */
	@Override
	protected String kin() {
		return "gaoler_hand";
	}

	public GaolerHand(EntityType<? extends GaolerHand> type, Level level, Look look, boolean right) {
		super(type, level, look);
		this.right = right;
		if (!level.isClientSide()) {
			this.setInvisible(true);
		}
	}

	void serve(GaolerKing king, Breach breach) {
		this.king = king;
		// he faces the door: his right is to the left of whoever comes in
		side = right ? breach.forward().getCounterClockWise() : breach.forward().getClockWise();
		place(breach, 0.0);
	}

	private void place(Breach breach, double where) {
		along = where;
		Vec3 at = breach.at(side, breach.wall(side) - REACHES, toWall(where), 0.0);
		this.snapTo(at.x, at.y, at.z, side.getOpposite().toYRot(), 0.0f);
		face(side.getOpposite().toYRot());
	}

	/** From steps towards the wall he looks through to steps to the right as one looks at its own wall. */
	private double toWall(double where) {
		return right ? where : -where;
	}

	public boolean isAway() {
		return stage == Stage.AWAY;
	}

	/** Whether it lies there and does nothing. */
	public boolean isLying() {
		return stage == Stage.LYING;
	}

	@Override
	public boolean isOut() {
		return stage == Stage.ACTING || stage == Stage.LYING || stage == Stage.EMERGING && actionTicks() >= LANDS;
	}

	/** How near to its wall somebody has to be so that it can reach them, seen from the middle of the room. */
	static double reach(Breach breach, Direction wall) {
		return breach.wall(wall) - REACHES - 3.2;
	}

	Direction side() {
		return side;
	}

	/** Breaks in as near as it can to {@code where} (steps towards the wall he looks through) and does that, and after it more. */
	void come(Breach breach, double where, Deed what, int more) {
		this.deed = what;
		this.more = more;
		this.lost = 0.0f;
		place(breach, what == Deed.SWEEP ? -END : Mth.clamp(where, -END, END));
		stage = Stage.WAITING;
		left = COMES; // the client has to know where it is before it is seen
	}

	/** He is beaten, or it was hit too hard. */
	void leave() {
		if (stage == Stage.AWAY || stage == Stage.LEAVING) {
			return;
		}
		letGo();
		if (stage == Stage.WAITING) {
			stage = Stage.AWAY;
			return;
		}
		stage = Stage.LEAVING;
		startAction(Action.RETREAT, RETREAT, 0);
		soundsAt("kneel", this.position(), 1.2f);
	}

	@Override
	protected void struck(float by) {
		lost += by;
		if (lost > king.getMaxHealth() * ENOUGH && stage != Stage.LEAVING) {
			king.wince();
			leave();
		}
	}

	private void begin() {
		stage = Stage.ACTING;
		hit.clear();
		switch (deed) {
			case SLAM -> startAction(Action.SLAM, SLAM, SLAMS);
			case SWEEP -> startAction(Action.SWEEP, SWEEP, SWEEP_FROM);
			case GRAB -> startAction(Action.GRAB, GRAB, GRABS);
		}
	}

	@Override
	protected void live(ServerLevel level) {
		if (!king.isAlive()) {
			leave();
		}
		Breach breach = king.breach();
		if (breach == null) {
			this.discard();
			return;
		}
		switch (stage) {
			case WAITING -> {
				breach.tremble(side, (int) Math.round(toWall(along)), 3, 5, 1.0 - (double) left / COMES);
				if (--left <= 0) {
					stage = Stage.EMERGING;
					this.setInvisible(false);
					startAction(Action.EMERGE, EMERGE, 0);
				}
			}
			case EMERGING -> {
				if (actionTicks() == 5) {
					open(breach);
					soundsAt("slam.blow", this.position(), 1.3f);
					shove(level);
				}
				if (!busy()) {
					begin();
				}
			}
			case ACTING -> {
				act(level, breach);
				if (!busy()) {
					letGo();
					stage = Stage.LYING;
					left = king.isFurious() ? 26 : 40;
				}
			}
			case LYING -> {
				if (--left <= 0) {
					LivingEntity foe = more > 0 ? king.prey() : null;
					if (foe != null && breach.towards(foe.position(), side) > reach(breach, side) && Math.abs(breach.towards(foe.position(), breach.forward()) - along) < 4.0) {
						more--;
						deed = this.random.nextBoolean() ? Deed.SLAM : Deed.GRAB;
						begin();
					} else {
						leave();
					}
				}
			}
			case LEAVING -> {
				if (!busy()) {
					this.setInvisible(true);
					stopAction();
					stage = Stage.AWAY;
				}
			}
			default -> {}
		}
		if (this.isInvisible() && !king.isAlive()) {
			this.discard();
		}
	}

	private void open(Breach breach) {
		int middle = (int) Math.round(toWall(along));
		breach.burst(side, middle - 3, middle + 3, 4);
	}

	private Vec3 inwards() {
		return Vec3.atLowerCornerOf(side.getOpposite().getUnitVec3i());
	}

	/** Whoever stands where it comes in is pushed into the room. */
	private void shove(ServerLevel level) {
		for (LivingEntity e : king.foesAround(level, this.position(), PALM)) {
			king.strike(level, e, 0.35f, 0.0);
			throwTo(e, inwards().scale(0.9), 0.3);
		}
	}

	static void throwTo(LivingEntity e, Vec3 push, double up) {
		e.push(push.x, up, push.z);
		e.hurtMarked = true;
	}

	private void act(ServerLevel level, Breach breach) {
		int t = actionTicks();
		switch (deed) {
			case SLAM -> {
				if (t < SLAMS && t % 4 == 1) {
					ring(level, SoulFire.BLUE, this.position(), PALM);
					ring(level, SoulFire.BLUE, this.position(), PALM * 0.5);
				}
				if (t == SLAMS) {
					for (LivingEntity e : king.foesAround(level, this.position(), PALM)) {
						hit.add(e.getUUID());
						king.strike(level, e, 1.3f, 0.0);
						throwTo(e, inwards().scale(0.7), 0.45);
					}
					level.sendParticles(ParticleTypes.EXPLOSION, this.getX(), this.getY() + 0.3, this.getZ(), 10, 1.6, 0.1, 1.6, 0.0);
					level.sendParticles(ParticleTypes.POOF, this.getX(), this.getY() + 0.3, this.getZ(), 40, 1.8, 0.2, 1.8, 0.04);
				}
				double radius = PALM + (t - SLAMS) * RING_SPEED;
				if (t > SLAMS && radius <= RING) {
					SoulFire.ring(level, this.position(), radius, 0.4);
					for (LivingEntity e : king.foesOnRing(level, this.position(), radius, RING_SPEED)) {
						if (hit.add(e.getUUID()) && king.strike(level, e, 0.6f, 0.0)) {
							SoulFire.wither(e, king);
							throwTo(e, Vec3.ZERO, 0.4);
						}
					}
				}
			}
			case SWEEP -> sweep(level, breach, t);
			case GRAB -> grab(level, t);
		}
	}

	/** Along the whole wall, breaking it as the arm goes through. */
	private void sweep(ServerLevel level, Breach breach, int t) {
		double inner = breach.wall(side) - REACHES - AHEAD;
		if (t < SWEEP_FROM) {
			if (t % 4 == 1) {
				for (double w = -END - 2.5; w <= END + 2.5; w += 0.5) {
					Vec3 at = breach.at(side, inner, toWall(w), 0.15);
					level.sendParticles(SoulFire.BLUE, at.x, at.y, at.z, 1, 0.0, 0.0, 0.0, 0.0);
				}
				Vec3 front = breach.at(side, inner + 3.0, toWall(-END + 3.5 + (t % 20) * 0.35), 0.4);
				level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, front.x, front.y, front.z, 14, 1.0, 0.2, 1.0, 0.01);
			}
			return;
		}
		if (t > SWEEP_TO) {
			return;
		}
		double where = Mth.lerp((double) (t - SWEEP_FROM) / (SWEEP_TO - SWEEP_FROM), -END, END);
		Vec3 at = breach.at(side, breach.wall(side) - REACHES, toWall(where), 0.0);
		along = where;
		this.setPos(at.x, at.y, at.z);
		open(breach);
		if (t % 3 == 0) {
			soundsAt("slash.blow", at, 0.7f);
		}
		level.sendParticles(ParticleTypes.POOF, at.x, at.y + 0.3, at.z, 5, 2.0, 0.2, 2.0, 0.03);
		Vec3 way = Vec3.atLowerCornerOf(breach.forward().getUnitVec3i());
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(3.4, 2.4, 3.4), king::isFoe)) {
			double depth = breach.towards(e.position(), side);
			if (depth > inner - 0.2 && Math.abs(breach.towards(e.position(), breach.forward()) - where) < 1.6 && hit.add(e.getUUID())) {
				king.strike(level, e, 1.1f, 0.0);
				throwTo(e, way.scale(1.1).add(inwards().scale(0.5)), 0.35);
			}
		}
	}

	private void grab(ServerLevel level, int t) {
		if (t < GRABS) {
			if (t % 3 == 1) {
				double closing = FIST + (GRABS - t) * 0.08;
				ring(level, ParticleTypes.SOUL_FIRE_FLAME, this.position(), closing);
			}
			return;
		}
		if (t == GRABS) {
			king.foesAround(level, this.position(), FIST).stream().min((a, b) -> Double.compare(a.distanceToSqr(this), b.distanceToSqr(this))).ifPresent(e -> {
				caught = e;
				king.strike(level, e, 0.4f, 0.0);
				e.stopRiding();
				e.startRiding(this, true, true);
			});
		}
		if (caught != null && caught.getVehicle() != this) { // slipped out of it
			caught = null;
		}
		if (caught != null && t == CRUSHES) {
			caught.invulnerableTime = 0;
			if (king.strike(level, caught, 0.8f, 0.0)) {
				SoulFire.wither(caught, king);
			}
			level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, caught.getX(), caught.getY() + 1.0, caught.getZ(), 24, 0.5, 0.6, 0.5, 0.05);
		}
		if (t == LETS_GO) {
			letGo();
		}
	}

	private void letGo() {
		if (caught == null) {
			return;
		}
		LivingEntity free = caught;
		caught = null;
		if (free.getVehicle() == this) {
			free.stopRiding();
			throwTo(free, inwards().scale(1.1), 0.35);
		}
	}

	/** Whom it holds, or null. */
	public LivingEntity held() {
		return caught;
	}

	@Override
	protected void positionRider(Entity rider, MoveFunction move) {
		Vec3 fist = this.position().add(Vec3.directionFromRotation(0.0f, this.getYRot()).scale(0.2));
		move.accept(rider, fist.x, fist.y + 1.1, fist.z);
	}

	@Override
	public Vec3 getDismountLocationForPassenger(LivingEntity rider) {
		return this.position().add(0.0, 0.3, 0.0);
	}
}
