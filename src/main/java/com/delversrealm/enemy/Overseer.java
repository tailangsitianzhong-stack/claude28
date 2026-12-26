package com.delversrealm.enemy;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import org.joml.Vector3fc;

/**
 * The guardians of the three abyssal dungeons: a wide cut, and now and then an art of their own that reaches further.
 * The captain of the gaol throws his chain and drags whoever it catches to his halberd; the canon of the cathedral drops
 * his censer, whose embers fly all about; the marchioness of the palace holds up her mirror, and pieces of it fly.
 */
public class Overseer extends DungeonMonster {
	public enum Art {
		CHAIN(Action.CHAIN, 32, 20, 7),
		INCENSE(Action.INCENSE, 32, 20, 6),
		REFLECT(Action.REFLECT, 32, 20, 6);

		final Action action;
		final int length;
		final int blow;
		/** Ticks before the blow from which on it no longer turns. */
		final int committed;

		Art(Action action, int length, int blow, int committed) {
			this.action = action;
			this.length = length;
			this.blow = blow;
			this.committed = committed;
		}
	}

	private static final int CUT = 24;
	private static final int CUTS = 13;
	private static final int EVERY = 130;
	/** The chain: how far it flies, how wide its lane is to either side, from how close it is not thrown, and how long it drags. */
	private static final double FAR = 9.0;
	private static final double WIDE = 0.8;
	private static final double NEAR = 4.0;
	private static final int DRAGS = 8;
	/** How far around the fallen censer the embers fly, and where it falls, blocks ahead. */
	public static final double EMBERS = 4.0;
	private static final double FALLS = 1.75;
	/** Degrees between the pieces of the mirror, two to each side of the middle one. */
	private static final double FAN = 14.0;

	/** Where the far end of the chain is, seen from his feet; nothing while it is not out. */
	private static final EntityDataAccessor<Vector3fc> END = SynchedEntityData.defineId(Overseer.class, EntityDataSerializers.VECTOR3);

	private final Art art;
	/** How far the cut reaches, and how many degrees to each side of where it faces. */
	private final double reach;
	private final double arc;
	private final List<LivingEntity> dragged = new ArrayList<>();
	private int artIn = 60;

	public Overseer(EntityType<? extends Overseer> type, Level level, Look look, Art art, double reach, double arc) {
		super(type, level, look);
		this.art = art;
		this.reach = reach;
		this.arc = arc;
		this.xpReward = 25;
		if (level instanceof ServerLevel) {
			this.goalSelector.addGoal(2, new SwingGoal(this, 1.0, 34, this::cut));
		}
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(END, new Vector3f());
	}

	/** Where the chain ends, seen from his feet, or null while it is not out. */
	public Vec3 chain() {
		Vec3 end = new Vec3(this.entityData.get(END));
		return end.lengthSqr() < 0.01 ? null : end;
	}

	public void cut() {
		startAction(Action.SWING, CUT, CUTS);
	}

	/** Its own art, whatever it was going to do. */
	public void unleash() {
		artIn = EVERY + this.random.nextInt(50);
		dragged.clear();
		startAction(art.action, art.length, art.blow);
	}

	@Override
	protected int committed(Action what) {
		return what == art.action ? art.committed : super.committed(what);
	}

	@Override
	public void aiStep() {
		super.aiStep();
		if (!(this.level() instanceof ServerLevel) || !this.isAlive()) {
			return;
		}
		if (!isDoing(Action.CHAIN) && !this.entityData.get(END).equals(new Vector3f())) {
			this.entityData.set(END, new Vector3f()); // cut off, the chain does not stay out
		}
		if (this.isNoAi() || busy()) {
			return;
		}
		LivingEntity target = this.getTarget();
		if (--artIn <= 0 && target != null && target.isAlive() && suits(this.distanceTo(target))
				&& Math.abs(target.getY() - this.getY()) < 2.0 && this.hasLineOfSight(target)) {
			unleash();
		}
	}

	private boolean suits(float distance) {
		return switch (art) {
			case CHAIN -> distance > NEAR && distance < FAR;
			case INCENSE -> distance < FALLS + EMBERS - 0.5;
			case REFLECT -> distance > 3.0 && distance < 14.0;
		};
	}

	@Override
	protected void windUp(ServerLevel level, Action what, int ticks) {
		if (what == Action.CHAIN) {
			chains(level, ticks);
		} else if (what == Action.INCENSE && ticks < art.blow && ticks % 4 == 1) {
			ring(level, ParticleTypes.SMALL_FLAME, before(FALLS, 0.0), EMBERS);
		} else if (what == Action.REFLECT && ticks < art.blow && ticks % 3 == 1) {
			for (int i = -2; i <= 2; i++) {
				Vec3 way = Vec3.directionFromRotation(0.0f, (float) (this.yBodyRot + i * FAN));
				for (double away = 1.5; away <= 8.0; away += 0.8) {
					Vec3 at = this.position().add(way.scale(away));
					level.sendParticles(ParticleTypes.WITCH, at.x, at.y + 0.15, at.z, 1, 0.0, 0.0, 0.0, 0.0);
				}
			}
		}
	}

	@Override
	protected void blow(ServerLevel level, Action what) {
		if (what == Action.SWING) {
			foesInFront(level, reach, arc).forEach(e -> strike(level, e, 1.0f, 0.8));
		} else if (what == Action.INCENSE) {
			embers(level);
		} else if (what == Action.REFLECT) {
			pieces(level);
		}
	}

	/** How far the chain flies before it meets a wall. */
	private double flight(ServerLevel level) {
		Vec3 from = this.position().add(0.0, 1.2, 0.0);
		HitResult wall = level.clip(new ClipContext(from, before(FAR, 0.0).add(0.0, 1.2, 0.0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
		return wall.getLocation().distanceTo(from);
	}

	private void chains(ServerLevel level, int ticks) {
		if (ticks < art.blow) {
			if (ticks % 3 == 1) {
				double far = flight(level);
				for (double away = 1.5; away <= far; away += 0.6) {
					for (int side = -1; side <= 1; side += 2) {
						Vec3 at = before(away, WIDE * side);
						level.sendParticles(SoulFire.BLUE, at.x, at.y + 0.15, at.z, 1, 0.0, 0.0, 0.0, 0.0);
					}
				}
			}
			return;
		}
		if (ticks == art.blow) {
			double far = flight(level);
			Vec3 facing = Vec3.directionFromRotation(0.0f, this.yBodyRot);
			for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().inflate(far), this::isFoe)) {
				Vec3 way = e.position().subtract(this.position()).multiply(1.0, 0.0, 1.0);
				double ahead = way.dot(facing);
				if (ahead > 0.0 && ahead < far + 0.5 && way.subtract(facing.scale(ahead)).length() < WIDE + e.getBbWidth() / 2.0
						&& Math.abs(e.getY() - this.getY()) < 2.5 && this.hasLineOfSight(e) && strike(level, e, 0.5f, 0.0)) {
					dragged.add(e);
				}
			}
			Vec3 end = dragged.isEmpty() ? before(far, 0.0).add(0.0, 1.0, 0.0) : dragged.get(0).getBoundingBox().getCenter();
			this.entityData.set(END, end.subtract(this.position()).toVector3f());
			return;
		}
		dragged.removeIf(e -> !e.isAlive() || e.level() != level);
		if (ticks <= art.blow + DRAGS) {
			Vec3 to = before(2.2, 0.0);
			for (LivingEntity e : dragged) {
				Vec3 way = to.subtract(e.position()).multiply(1.0, 0.0, 1.0);
				Vec3 pull = way.length() < 0.8 ? Vec3.ZERO : way.normalize().scale(Math.min(1.3, way.length() * 0.35));
				e.setDeltaMovement(pull.x, e.onGround() ? 0.12 : Math.min(0.0, e.getDeltaMovement().y), pull.z);
				e.hurtMarked = true;
			}
			if (!dragged.isEmpty()) {
				this.entityData.set(END, dragged.get(0).getBoundingBox().getCenter().subtract(this.position()).toVector3f());
			}
		}
		if (ticks == art.blow + DRAGS) {
			dragged.clear();
			this.entityData.set(END, new Vector3f());
		}
	}

	private void embers(ServerLevel level) {
		Vec3 centre = before(FALLS, 0.0);
		foesAround(level, centre, EMBERS).stream().filter(this::hasLineOfSight).forEach(e -> {
			if (strike(level, e, 1.0f, 0.5)) {
				e.igniteForSeconds(4);
			}
		});
		level.sendParticles(ParticleTypes.FLAME, centre.x, centre.y + 0.3, centre.z, 120, EMBERS * 0.4, 0.2, EMBERS * 0.4, 0.05);
		level.sendParticles(ParticleTypes.LARGE_SMOKE, centre.x, centre.y + 0.5, centre.z, 30, EMBERS * 0.3, 0.3, EMBERS * 0.3, 0.02);
		ring(level, ParticleTypes.FLAME, centre, EMBERS);
	}

	private void pieces(ServerLevel level) {
		// out of the face of the mirror, which she holds before her chest
		Vec3 from = before(1.2, 0.06).add(0.0, 2.3, 0.0);
		LivingEntity target = this.getTarget();
		double drop = 0.0;
		if (target != null) {
			Vec3 to = target.getBoundingBox().getCenter().subtract(from);
			drop = to.y / Math.max(1.0, to.horizontalDistance());
		}
		for (int i = -2; i <= 2; i++) {
			Vec3 way = Vec3.directionFromRotation(0.0f, (float) (this.yBodyRot + i * FAN)).add(0.0, drop, 0.0);
			level.addFreshEntity(GlassShard.send(ModEnemies.MIRROR_SHARD, level, this, from, way));
		}
		soundsLike(Action.REFLECT, SoundEvents.GLASS_BREAK, 1.2f, 0.7f);
	}
}
