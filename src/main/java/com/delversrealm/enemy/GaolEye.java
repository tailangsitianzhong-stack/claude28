package com.delversrealm.enemy;

import com.delversrealm.dungeon.Breach;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import org.joml.Vector3fc;

/**
 * An eye that opens in the wall. It looks at somebody, narrows, and burns a line through the room to where it looked last; it
 * closes at once when it is hit.
 */
public class GaolEye extends KingPart {
	/** How much larger than its model it is, so that it is seen high up in the walls of so large a room. */
	public static final float SCALE = 2.6f;
	private static final int OPEN = 12;
	private static final int CHARGE = 24;
	/** From here on it looks at the same place until it fires. */
	private static final int FIXED = 15;
	private static final int FIRE = 16;
	private static final int BURNS_FROM = 2;
	private static final int BURNS_TO = 14;
	private static final int CLOSE = 12;
	private static final double FAR = 40.0;
	private static final double WIDE = 0.35;
	/** How far the end of the line follows somebody in a tick, while he is furious; slower than one walks. */
	private static final double FOLLOWS = 0.15;
	/** Where the line ends, seen from the eye; at the eye itself while there is none. */
	private static final EntityDataAccessor<Vector3fc> LINE = SynchedEntityData.defineId(GaolEye.class, EntityDataSerializers.VECTOR3);

	private LivingEntity foe;
	private Vec3 aim;
	private boolean closing;
	/** Nobody is burnt twice by one line. */
	private final Set<UUID> burnt = new HashSet<>();
	/** Client side: the line a tick ago. */
	private Vec3 lineBefore = Vec3.ZERO;
	private Vec3 lineNow = Vec3.ZERO;

	public GaolEye(EntityType<? extends GaolEye> type, Level level, Look look) {
		super(type, level, look);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(LINE, new Vector3f());
	}

	void open(GaolerKing king, Breach breach, Breach.Spot spot, LivingEntity foe) {
		this.king = king;
		this.foe = foe;
		Vec3 at = breach.at(spot.side(), breach.wall(spot.side()), spot.along(), spot.up() - this.getBbHeight() / 2.0);
		this.snapTo(at.x, at.y, at.z, spot.side().getOpposite().toYRot(), 0.0f);
		face(spot.side().getOpposite().toYRot());
		aim = foe.getBoundingBox().getCenter();
		startAction(Action.OPEN, OPEN, 0);
	}

	/** Its middle, on the face of the wall. */
	public Vec3 middle() {
		return this.position().add(0.0, this.getBbHeight() / 2.0, 0.0);
	}

	/** Where the line ends, seen from its middle; its length is 0 while there is none. */
	public Vec3 line(float partialTick) {
		return lineNow.lengthSqr() < 0.01 || lineBefore.lengthSqr() < 0.01 ? lineNow : lineBefore.lerp(lineNow, partialTick);
	}

	@Override
	public void tick() {
		super.tick();
		if (this.level().isClientSide()) {
			lineBefore = lineNow;
			lineNow = new Vec3(this.entityData.get(LINE));
		}
	}

	@Override
	public boolean isOut() {
		return !closing && !isDoing(Action.OPEN);
	}

	@Override
	protected void struck(float by) {
		shut();
	}

	/** Closes, whatever it was about to do. */
	void shut() {
		if (!closing) {
			closing = true;
			line(null);
			startAction(Action.CLOSE, CLOSE, 0);
		}
	}

	private void line(Vec3 end) {
		this.entityData.set(LINE, end == null ? new Vector3f() : end.subtract(middle()).toVector3f());
	}

	/** To the wall behind the place it looks at. */
	private Vec3 end(ServerLevel level) {
		Vec3 from = middle().add(Vec3.directionFromRotation(0.0f, this.getYRot()).scale(0.3));
		Vec3 to = from.add(aim.subtract(from).normalize().scale(FAR));
		return level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getLocation();
	}

	private void look() {
		Vec3 way = aim.subtract(middle());
		float yaw = (float) (Math.toDegrees(Math.atan2(way.z, way.x)) - 90.0);
		this.setYHeadRot(this.getYRot() + Mth.clamp(Mth.wrapDegrees(yaw - this.getYRot()), -30.0f, 30.0f));
		this.setXRot((float) Mth.clamp(-Math.toDegrees(Math.atan2(way.y, way.horizontalDistance())), -30.0, 30.0));
	}

	@Override
	protected void live(ServerLevel level) {
		if (closing) {
			if (!busy()) {
				this.discard();
			}
			return;
		}
		if (!king.isAlive()) {
			shut();
			return;
		}
		if (!busy()) {
			switch (shownAction()) {
				case OPEN -> startAction(Action.CHARGE, CHARGE, 0);
				case CHARGE -> startAction(Action.FIRE, FIRE, BURNS_FROM);
				default -> {
					shut();
					return;
				}
			}
		}
		boolean there = foe != null && foe.isAlive() && foe.level() == level;
		if (there && (isDoing(Action.OPEN) || isDoing(Action.CHARGE) && actionTicks() < FIXED)) {
			aim = foe.getBoundingBox().getCenter();
		} else if (there && isDoing(Action.FIRE) && king.isFurious()) {
			Vec3 way = foe.getBoundingBox().getCenter().subtract(aim);
			aim = aim.add(way.length() <= FOLLOWS ? way : way.normalize().scale(FOLLOWS));
		}
		look();
		if (isDoing(Action.CHARGE)) {
			line(end(level));
		} else if (isDoing(Action.FIRE)) {
			if (actionTicks() < BURNS_FROM) {
				return;
			}
			if (actionTicks() > BURNS_TO) {
				line(null);
				return;
			}
			Vec3 end = end(level);
			line(end);
			burn(level, end);
		}
	}

	private void burn(ServerLevel level, Vec3 end) {
		Vec3 from = middle();
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(from, end).inflate(1.0), king::isFoe)) {
			if (e.getBoundingBox().inflate(WIDE).clip(from, end).isPresent() && burnt.add(e.getUUID()) && king.strike(level, e, 0.55f, 0.0)) {
				SoulFire.wither(e, king);
			}
		}
		level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, end.x, end.y, end.z, 4, 0.15, 0.15, 0.15, 0.04);
		level.sendParticles(ParticleTypes.SMOKE, end.x, end.y, end.z, 3, 0.1, 0.1, 0.1, 0.02);
	}

	@Override
	public Vec3 getLightProbePosition(float partialTick) {
		return middle().add(Vec3.directionFromRotation(0.0f, this.getYRot()));
	}
}
