package com.delversrealm.enemy;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** The face or a hand of the {@link VoidKing}: nothing of it is drawn, it is there to be hit. */
public class VoidPart extends BossPart {
	public enum Which {
		FACE("face"), RIGHT("right_palm"), LEFT("left_palm");

		final String point;

		Which(String point) {
			this.point = point;
		}
	}

	/** So high above the floor somebody with a sword still gets at it. */
	private static final double REACHABLE = 3.5;
	/** A hand no higher than that rests on the floor. */
	private static final double LEANS = 4.5;

	/** Both null on the client. */
	private VoidKing giant;
	private Which which;

	public VoidPart(EntityType<? extends VoidPart> type, Level level) {
		super(type, level, new Look(SoundEvents.WARDEN_HURT, SoundEvents.WARDEN_DEATH, 0.0, 0.0f, "void"));
	}

	static VoidPart of(VoidKing giant, EntityType<VoidPart> type, Which which, ServerLevel level) {
		VoidPart part = new VoidPart(type, level);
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
		return super.canBeSeenAsEnemy() && (giant instanceof VoidGiant || giant.isOpen(which)) && this.getY() < giant.getY() + REACHABLE;
	}

	@Override
	protected void live(ServerLevel level) {
		Vec3 at = giant.where(which.point);
		double low = at.y - this.getBbHeight() / 2.0;
		if ((which != Which.FACE || giant.isOpen(which) && giant instanceof VoidTitan) && low < giant.getY() + LEANS) { // his fingers reach the floor, and so does his chin when he kneels
			low = giant.getY();
		}
		this.setPos(at.x, low, at.z);
	}
}
