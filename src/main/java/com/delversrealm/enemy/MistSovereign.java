package com.delversrealm.enemy;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * The master of the mist corridor. It sweeps with its great lantern, sends the small lights around it at those in front, and
 * turns into mist to come out of it behind somebody. Behind its barrier it is not where it seems to be: see dungeon/MistHunt.
 */
public class MistSovereign extends WardedBoss {
	private static final int VOLLEY = 36;
	private static final int SENDS = 22;
	private static final int BLINK = 24;
	private static final int MOVES = 10;
	private static final double BEHIND = 3.0;
	/** The ways of the four lights, to the sides of straight ahead: two to hit who stands there, two for who steps aside. */
	private static final double[] WAYS = {-22.0, -4.0, 4.0, 22.0};

	/** The flare: when its lantern bursts open, only close to it or behind a pillar is one safe from the light. */
	private static final int FLARE = 48;
	private static final int FLARES = 30;
	private static final double SHELTER = 4.5;
	private static final double FLARE_REACH = 24.0;

	private int volleyIn = 100;
	private int blinkIn = 160;
	private int cuts;
	/** Not to be seen: it stands behind one of the lanterns. */
	private boolean hidden;

	public MistSovereign(EntityType<? extends Boss> type, Level level, Look look, Style style) {
		super(type, level, look, style);
	}

	@Override
	public int wardColour() {
		return 0xFF9F40;
	}

	@Override
	protected void attack() {
		if (++cuts % 3 == 0) {
			volley();
		} else {
			sweep();
		}
	}

	public void volley() {
		volleyIn = (phase() >= 3 ? 100 : 140) + this.random.nextInt(40);
		startAction(Action.VOLLEY, VOLLEY, SENDS);
		this.playSound(SoundEvents.ILLUSIONER_PREPARE_MIRROR, 2.0f, 0.7f);
	}

	public void blink() {
		blinkIn = (phase() >= 3 ? 130 : 180) + this.random.nextInt(60);
		startAction(Action.BLINK, BLINK, MOVES);
		this.playSound(SoundEvents.ILLUSIONER_MIRROR_MOVE, 2.0f, 0.7f);
	}

	/** Holds back the light in its lantern until it can no more. */
	@Override
	public void sunAttack() {
		startAction(Action.SUNFLARE, FLARE, FLARES);
		this.playSound(SoundEvents.WARDEN_SONIC_CHARGE, 3.0f, 1.3f);
		if (this.level() instanceof ServerLevel level) {
			for (ServerPlayer player : level.getPlayers(p -> p.distanceTo(this) < FLARE_REACH)) {
				player.sendSystemMessage(Component.translatable("dungeon.delversrealm.sunflare").withStyle(ChatFormatting.YELLOW), true);
			}
		}
	}

	private void flare(ServerLevel level) {
		for (LivingEntity e : foesAround(level, this.position(), FLARE_REACH)) {
			if (e.position().subtract(this.position()).horizontalDistance() > SHELTER && this.hasLineOfSight(e) && strike(level, e, 1.1f, 0.6)) {
				e.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 40, 0), this);
			}
		}
		for (int i = 0; i < 160; i++) {
			Vec3 way = Vec3.directionFromRotation(this.random.nextFloat() * 30.0f - 15.0f, this.random.nextFloat() * 360.0f);
			Vec3 at = this.position().add(0.0, 1.6, 0.0).add(way.scale(SHELTER));
			level.sendParticles(ParticleTypes.END_ROD, at.x, at.y, at.z, 0, way.x, way.y, way.z, 0.7);
		}
		level.sendParticles(ColorParticleOption.create(ParticleTypes.FLASH, 0xFFFFF0C0), this.getX(), this.getY() + 3.0, this.getZ(), 3, 0.5, 0.5, 0.5, 0.0);
		this.playSound(SoundEvents.WARDEN_SONIC_BOOM, 2.5f, 1.4f);
		this.playSound(SoundEvents.FIRECHARGE_USE, 2.5f, 0.5f);
	}

	@Override
	protected int committed(Action what) {
		return what == Action.VOLLEY ? 6 : super.committed(what);
	}

	@Override
	protected boolean startsOther(ServerLevel level, LivingEntity target) {
		double distance = this.distanceTo(target);
		blinkIn--;
		volleyIn--;
		if (blinkIn <= 0 || distance > 9.0 && blinkIn <= 80) {
			blink();
			return true;
		}
		if (volleyIn <= 0 && distance > 4.0 && distance < 18.0 && this.hasLineOfSight(target)) {
			volley();
			return true;
		}
		return false;
	}

	@Override
	protected void windUp(ServerLevel level, Action what, int ticks) {
		super.windUp(level, what, ticks);
		if (what == Action.SUNFLARE && ticks < FLARES) {
			if (ticks % 3 == 1) {
				ring(level, ParticleTypes.WAX_ON, this.position(), SHELTER);
			}
			Vec3 way = Vec3.directionFromRotation(0.0f, this.random.nextFloat() * 360.0f).scale(6.0); // drawn into the lantern
			level.sendParticles(ParticleTypes.END_ROD, this.getX() + way.x, this.getY() + 1.5, this.getZ() + way.z, 0, -way.x, 1.0, -way.z, 0.06);
		}
		if (what == Action.VOLLEY && ticks < SENDS && ticks % 4 == 1) { // the ways the lights will take
			for (double yaw : WAYS) {
				for (double away = 3.0; away <= 12.0; away += 1.5) {
					Vec3 at = inDirection(yaw, away, 0.0);
					level.sendParticles(ParticleTypes.SMALL_FLAME, at.x, at.y + 0.15, at.z, 1, 0.0, 0.0, 0.0, 0.0);
				}
			}
		}
	}

	@Override
	protected void blow(ServerLevel level, Action what) {
		if (what == Action.VOLLEY) {
			LivingEntity target = this.getTarget();
			double aimY = target == null ? this.getY() + 1.0 : target.getY() + target.getBbHeight() / 2.0;
			for (double yaw : WAYS) {
				Vec3 from = inDirection(yaw, 2.4, Math.abs(yaw) < 10.0 && yaw < 0 ? 2.6 : 2.0); // not one inside of the other
				Vec3 to = inDirection(yaw, 8.0, aimY - this.getY());
				level.addFreshEntity(LampOrb.send(level, this, from, to.subtract(from)));
			}
			this.playSound(SoundEvents.FIRECHARGE_USE, 2.0f, 0.7f);
		} else if (what == Action.BLINK) {
			moveBehind(level);
		} else if (what == Action.SUNFLARE) {
			flare(level);
		} else {
			super.blow(level, what);
		}
	}

	private void moveBehind(ServerLevel level) {
		LivingEntity target = this.getTarget();
		if (target == null) {
			return;
		}
		for (float turn : new float[] {180.0f, 135.0f, -135.0f, 90.0f, -90.0f, 45.0f, -45.0f}) {
			Vec3 at = target.position().add(Vec3.directionFromRotation(0.0f, target.getYRot() + turn).scale(BEHIND));
			if (level.noCollision(this, this.getDimensions(this.getPose()).makeBoundingBox(at))) {
				mist(level, this.position());
				this.teleportTo(at.x, at.y, at.z);
				mist(level, at);
				Vec3 way = target.position().subtract(at);
				this.setYRot((float) (Math.toDegrees(Math.atan2(way.z, way.x)) - 90.0));
				this.yBodyRot = this.getYRot();
				return;
			}
		}
	}

	private void mist(ServerLevel level, Vec3 at) {
		level.sendParticles(ParticleTypes.CLOUD, at.x, at.y + 2.0, at.z, 30, 0.7, 1.4, 0.7, 0.02);
	}

	// ---------------------------------------------------------------- the lanterns

	/** Is gone from sight, while its shapes stand behind the lanterns. */
	public void vanish() {
		hidden = true;
		this.setInvisible(true);
	}

	/** Is there again, at that place. */
	public void reveal(Vec3 at, float yaw) {
		hidden = false;
		this.setInvisible(false);
		this.snapTo(at.x, at.y, at.z, yaw, 0.0f);
		this.yBodyRot = yaw;
		this.yHeadRot = yaw;
	}

	public boolean isHidden() {
		return hidden;
	}

	/** For whoever lights the lantern before an empty shape. */
	public void punish(ServerLevel level, LivingEntity who) {
		strike(level, who, 0.6f, 0.6);
	}

	@Override
	public void aiStep() {
		super.aiStep();
		if (hidden && !this.level().isClientSide()) {
			this.setInvisible(true);
		}
	}

	@Override
	protected boolean fends() {
		return !hidden; // an unseen wall in the middle of the room would give it away
	}

	@Override
	public boolean isPickable() {
		return !this.isInvisible() && super.isPickable();
	}
}
