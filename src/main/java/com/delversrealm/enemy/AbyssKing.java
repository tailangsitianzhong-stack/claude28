package com.delversrealm.enemy;

import com.delversrealm.block.ModBlocks;
import com.delversrealm.dungeon.DungeonFight;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The king of the abyss, the last enemy of all. Besides the cut, the three quick cuts, the slam and the call of a
 * {@link Boss} he has
 * <ul>
 * <li>cracks that run away from the sword he has driven into the floor, from the second phase on: stand between them;
 * <li>a wave: rings of soul fire from the heart in his chest, one more in each phase. They pass under whoever jumps;
 * <li>a spell with which he makes the floor of his hall attack (see BossHazards). Elsewhere pillars of soul fire do.
 * </ul>
 */
public class AbyssKing extends Boss {
	private static final int WAVE_LENGTH = 48;
	private static final int WAVE_BLOW = 24;
	private static final double WAVE_SPEED = 0.4;
	private static final double WAVE_FROM = 1.5;
	private static final double WAVE_TO = 15.0;
	/** Ticks from one ring to the next. */
	private static final int WAVE_NEXT = 15;
	private static final int CAST_LENGTH = 52;
	private static final int CAST_BLOW = 26;
	private static final double PILLAR_RADIUS = 1.9;
	private static final int PILLAR_SETTLED = 16;
	/** By phase. */
	private static final int[] WAVE_EVERY = {0, 260, 230, 200};
	private static final int[] CAST_EVERY = {0, 200, 170, 130};
	private static final int[] CRACKS = {0, 0, 6, 8};

	private static final double CRACK_SPEED = 1.1;
	private static final double CRACK_TO = 12.5;
	private static final double CRACK_HALF = 0.8;

	private int waveIn = 180;
	private int castIn = 60;
	private boolean floorDue;
	private final List<Ring> rings = new ArrayList<>();
	private final List<Vec3> pillars = new ArrayList<>();
	/** Whom the present cracks, or the slam before them, have already hit. */
	private final Set<UUID> cracked = new HashSet<>();

	private static final class Ring {
		private final Vec3 centre;
		private final Set<UUID> hit = new HashSet<>();
		/** Below zero: it has yet to start. */
		private int age;

		Ring(Vec3 centre, int in) {
			this.centre = centre;
			this.age = -in;
		}
	}

	public AbyssKing(EntityType<? extends Boss> type, Level level, Look look, Style style) {
		super(type, level, look, style);
		this.xpReward = 300;
	}

	/** Everything of his withers. */
	@Override
	protected boolean strike(ServerLevel level, LivingEntity target, float strength, double push) {
		boolean hurt = super.strike(level, target, strength, push);
		if (hurt) {
			SoulFire.wither(target, this);
		}
		return hurt;
	}

	@Override
	public boolean commandsFloor() {
		return true;
	}

	@Override
	public boolean raisesFloor() {
		boolean due = floorDue;
		floorDue = false;
		return due;
	}

	public void wave() {
		waveIn = WAVE_EVERY[phase()];
		this.playSound(SoundEvents.BEACON_ACTIVATE, 2.0f, 0.5f);
		startAction(Action.WAVE, WAVE_LENGTH, WAVE_BLOW);
	}

	public void cast() {
		castIn = CAST_EVERY[phase()];
		pillars.clear();
		floorDue = this.entityTags().contains(DungeonFight.TAG);
		this.playSound(SoundEvents.EVOKER_PREPARE_ATTACK, 2.0f, 0.5f);
		startAction(Action.CAST, CAST_LENGTH, CAST_BLOW);
	}

	@Override
	public void slam() {
		cracked.clear();
		super.slam();
	}

	/** In the place of the next swing when one of his spells is due: beside him his hands are hardly ever free. */
	@Override
	protected void attack() {
		if (this.getTarget() == null || !spell(this.getTarget())) {
			super.attack();
		}
	}

	@Override
	protected boolean startsOther(ServerLevel level, LivingEntity target) {
		return spell(target);
	}

	/** Starts the spell that is due; true if one was. */
	private boolean spell(LivingEntity target) {
		if (waveIn <= 0 && this.distanceTo(target) < WAVE_TO) {
			wave();
			return true;
		}
		if (castIn <= 0) {
			cast();
			return true;
		}
		return false;
	}

	@Override
	public void aiStep() {
		super.aiStep();
		// the time to his spells runs while he swings as well, only not while he casts one or appears
		if (this.getTarget() != null && this.isAlive() && !isDoing(Action.WAVE) && !isDoing(Action.CAST) && !isAppearing()) {
			waveIn--;
			castIn--;
		}
		if (this.level() instanceof ServerLevel level && !rings.isEmpty()) {
			rings.removeIf(ring -> !this.isAlive() || spread(level, ring));
		}
	}

	@Override
	protected void windUp(ServerLevel level, Action what, int ticks) {
		super.windUp(level, what, ticks);
		switch (what) {
			case SLAM -> cracks(level, ticks);
			case CAST -> aim(level, ticks);
			case WAVE -> {
				if (ticks < WAVE_BLOW && ticks % 2 == 0) { // drawn into his chest
					Vec3 heart = heart();
					for (int i = 0; i < 6; i++) {
						Vec3 off = new Vec3(this.random.nextGaussian(), this.random.nextGaussian(), this.random.nextGaussian()).normalize().scale(2.6);
						level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, heart.x + off.x, heart.y + off.y, heart.z + off.z, 0, -off.x, -off.y, -off.z, 0.08);
					}
					ring(level, SoulFire.BLUE, this.position(), WAVE_FROM + 0.5);
				}
			}
			default -> {}
		}
	}

	@Override
	protected void blow(ServerLevel level, Action what) {
		super.blow(level, what);
		if (what == Action.SLAM) {
			foesAround(level, this.position(), style().slam().radius()).forEach(e -> cracked.add(e.getUUID()));
		} else if (what == Action.WAVE) {
			for (int i = 0; i < phase(); i++) {
				rings.add(new Ring(this.position(), i * WAVE_NEXT));
			}
			Vec3 heart = heart();
			level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, heart.x, heart.y, heart.z, 60, 0.4, 0.4, 0.4, 0.25);
		} else if (what == Action.CAST) {
			this.playSound(SoundEvents.EVOKER_CAST_SPELL, 2.0f, 0.5f);
			pillars.forEach(at -> SoulFire.pillar(level, this, at, PILLAR_RADIUS, 0.8f));
			pillars.clear();
		}
	}

	private Vec3 heart() {
		return before(0.6, 0.0).add(0.0, 3.3, 0.0);
	}

	// ---------------------------------------------------------------- the wave

	/** One step of a ring; true when it has run out. */
	private boolean spread(ServerLevel level, Ring ring) {
		if (++ring.age <= 0) {
			return false;
		}
		if (ring.age == 1) {
			this.playSound(SoundEvents.FIRECHARGE_USE, 2.0f, 0.5f);
		}
		double radius = WAVE_FROM + ring.age * WAVE_SPEED;
		if (radius > WAVE_TO) {
			return true;
		}
		for (LivingEntity e : foesOnRing(level, ring.centre, radius, WAVE_SPEED)) {
			if (ring.hit.add(e.getUUID())) {
				strike(level, e, 0.7f, 0.4);
			}
		}
		SoulFire.ring(level, ring.centre, radius, WAVE_SPEED);
		return false;
	}

	// ---------------------------------------------------------------- the cracks from his sword

	private void cracks(ServerLevel level, int ticks) {
		int count = CRACKS[phase()];
		Slam slam = style().slam();
		if (ticks < slam.blow()) {
			if (ticks % 4 == 1) {
				for (int i = 0; i < count; i++) {
					double yaw = 360.0 * i / count;
					for (double away = slam.radius(); away <= CRACK_TO; away += 0.7) {
						edge(level, yaw, away, CRACK_HALF);
						edge(level, yaw, away, -CRACK_HALF);
					}
				}
			}
			return;
		}
		double away = slam.radius() + (ticks - slam.blow()) * CRACK_SPEED;
		if (away > CRACK_TO) {
			return;
		}
		for (int i = 0; i < count; i++) {
			Vec3 at = inDirection(360.0 * i / count, away, 0.0);
			if (!level.noBlockCollision(this, AABB.ofSize(at.add(0.0, 0.6, 0.0), 0.6, 0.8, 0.6))) {
				continue; // it does not run into walls
			}
			CrystalSpike.grow(level, at, 1.1f + this.random.nextFloat() * 0.6f, ModBlocks.ABYSS_CRYSTAL.defaultBlockState());
			level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, at.x, at.y + 0.3, at.z, 5, 0.3, 0.2, 0.3, 0.04);
			for (LivingEntity e : foesAround(level, at, CRACK_HALF + 0.3)) {
				if (cracked.add(e.getUUID()) && strike(level, e, 0.8f, 0.2)) {
					e.push(0.0, 0.4, 0.0);
				}
			}
		}
		if (count > 0) {
			this.playSound(SoundEvents.AMETHYST_CLUSTER_BREAK, 1.2f, 0.5f);
		}
	}

	private void edge(ServerLevel level, double yaw, double away, double side) {
		Vec3 at = inDirection(yaw, away, 0.15).add(Vec3.directionFromRotation(0.0f, this.yBodyRot + (float) yaw + 90.0f).scale(side));
		ParticleOptions mark = style().slam().mark();
		level.sendParticles(mark, at.x, at.y, at.z, 1, 0.0, 0.0, 0.0, 0.0);
	}

	// ---------------------------------------------------------------- the spell, where there is no hall that obeys him

	private void aim(ServerLevel level, int ticks) {
		if (this.entityTags().contains(DungeonFight.TAG) || ticks >= CAST_BLOW) {
			return;
		}
		if (ticks == CAST_BLOW - PILLAR_SETTLED) {
			level.getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().inflate(16.0, 4.0, 16.0), this::isFoe).forEach(e -> pillars.add(e.position()));
			for (int i = 0; i < phase() * 2; i++) {
				pillars.add(inDirection(this.random.nextDouble() * 360.0, 3.0 + this.random.nextDouble() * 8.0, 0.0));
			}
		}
		if (ticks % 3 == 1) {
			pillars.forEach(at -> ring(level, SoulFire.BLUE, at, PILLAR_RADIUS));
		}
	}
}
