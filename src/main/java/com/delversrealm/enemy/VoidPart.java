package com.delversrealm.enemy;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** The face or a hand of the {@link VoidGiant}: nothing of it is drawn, it is there to be hit. */
public class VoidPart extends BossPart {
	public enum Which {
		FACE("face", 4.0), RIGHT("right_palm", 1.8), LEFT("left_palm", 1.8);

		final String point;
		/** How far its middle is above its lower end. */
		final double half;

		Which(String point, double half) {
			this.point = point;
			this.half = half;
		}
	}

	/** So high above the floor somebody with a sword still gets at it. */
	private static final double REACHABLE = 3.5;

	/** Both null on the client. */
	private VoidGiant giant;
	private Which which;

	public VoidPart(EntityType<? extends VoidPart> type, Level level) {
		super(type, level, new Look(SoundEvents.WARDEN_HURT, SoundEvents.WARDEN_DEATH));
	}

	static VoidPart of(VoidGiant giant, Which which, ServerLevel level) {
		VoidPart part = new VoidPart(which == Which.FACE ? ModEnemies.VOID_FACE : ModEnemies.VOID_HAND, level);
		part.giant = giant;
		part.which = which;
		part.setPersistenceRequired();
		part.live(level);
		level.addFreshEntity(part);
		return part;
	}

	@Override
	protected DungeonMonster whole() {
		return giant;
	}

	public Which which() {
		return which;
	}

	@Override
	protected boolean pass(ServerLevel level, DamageSource source, float damage) {
		return giant.throughPart(level, this, source, damage);
	}

	@Override
	public boolean isOut() {
		return giant != null && giant.canBeHurt();
	}

	@Override
	public boolean canBeSeenAsEnemy() {
		return super.canBeSeenAsEnemy() && this.getY() < giant.getY() + REACHABLE;
	}

	@Override
	protected void live(ServerLevel level) {
		Vec3 at = giant.where(which.point);
		this.setPos(at.x, Math.max(at.y - which.half, which == Which.FACE ? -1000.0 : giant.getY()), at.z);
	}
}
