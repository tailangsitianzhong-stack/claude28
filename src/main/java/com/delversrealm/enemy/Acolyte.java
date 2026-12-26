package com.delversrealm.enemy;

import com.delversrealm.ally.Allies;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/** Has no weapon against anybody; it mends the others (see DungeonFight) and keeps out of reach. Some also have a {@link Gift} for them. */
public class Acolyte extends DungeonMonster {
	private static final double GIVES_WITHIN = 8.0;

	/** What the others get when it mends one of them: speed, or a skin of blood that takes eight points of damage. */
	public enum Gift { NONE, SPEED, BLOOD }

	private final Gift gift;

	public Acolyte(EntityType<? extends Acolyte> type, Level level, Look look, Gift gift) {
		super(type, level, look);
		this.gift = gift;
		this.xpReward = 8;
		if (level instanceof ServerLevel) {
			this.goalSelector.addGoal(2, new AvoidEntityGoal<>(this, Player.class, 8.0f, 1.0, 1.15));
			if (Allies.exist()) {
				this.goalSelector.addGoal(3, new AvoidEntityGoal<>(this, Allies.type(), 5.0f, 1.0, 1.15));
			}
		}
	}

	@Override
	protected String kin() {
		return "acolyte";
	}

	public static AttributeSupplier.Builder attributes() {
		return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 20.0).add(Attributes.ATTACK_DAMAGE, 2.0)
				.add(Attributes.MOVEMENT_SPEED, 0.25);
	}

	/** The dungeon makes a healer swing when it heals: that is when the staff is raised. */
	@Override
	public void swing(InteractionHand hand) {
		super.swing(hand);
		if (gift == Gift.BLOOD) { // it crushes one of its rings in its hands
			startAction(Action.HEAL, 30, 14);
		} else {
			startAction(Action.HEAL, 20, 8);
		}
	}

	@Override
	protected void blow(ServerLevel level, Action what) {
		if (gift == Gift.NONE) {
			return;
		}
		for (DungeonMonster m : level.getEntitiesOfClass(DungeonMonster.class, this.getBoundingBox().inflate(GIVES_WITHIN), m -> m != this && m.isAlive() && !(m instanceof Boss))) {
			if (gift == Gift.SPEED) {
				m.addEffect(new MobEffectInstance(MobEffects.SPEED, 100, 1));
				Sparks.line(level, this.getEyePosition(), m.getBoundingBox().getCenter());
			} else {
				m.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 160, 1));
				Blood.drain(level, this, m);
			}
		}
	}
}
