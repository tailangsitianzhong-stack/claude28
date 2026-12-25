package com.delversrealm.enemy;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Walks up and strikes what stands in front: the soldiers of the front line and the golems. */
public class Brawler extends DungeonMonster {
	/**
	 * @param length   ticks the swing lasts, after {@code blow} of which it hits
	 * @param interval ticks from one swing to the next
	 * @param reach    blocks beyond its own body, within {@code arc} degrees of where it faces
	 * @param push     knockback, and {@code lift} how far up it throws
	 * @param dust     whether the blow raises dust from the floor
	 */
	public record Swing(int length, int blow, int interval, double reach, double arc, double push, double lift, boolean dust,
			SoundEvent sound, float volume, float pitch) {}

	private final Swing swing;

	public Brawler(EntityType<? extends Brawler> type, Level level, Look look, Swing swing) {
		super(type, level, look);
		this.swing = swing;
		this.xpReward = swing.dust() ? 10 : 5;
		if (level instanceof ServerLevel) {
			this.goalSelector.addGoal(2, new SwingGoal(this, 1.0, swing.interval(), this::attack));
		}
	}

	public static AttributeSupplier.Builder soldier() {
		return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 22.0).add(Attributes.ATTACK_DAMAGE, 4.5)
				.add(Attributes.MOVEMENT_SPEED, 0.27).add(Attributes.ARMOR, 4.0);
	}

	public static AttributeSupplier.Builder golem() {
		return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 34.0).add(Attributes.ATTACK_DAMAGE, 7.0)
				.add(Attributes.MOVEMENT_SPEED, 0.21).add(Attributes.ARMOR, 6.0).add(Attributes.KNOCKBACK_RESISTANCE, 0.6);
	}

	protected Swing swing() {
		return swing;
	}

	public void attack() {
		startAction(Action.ATTACK, swing.length(), swing.blow());
	}

	@Override
	protected void blow(ServerLevel level, Action what) {
		foesInFront(level, swing.reach(), swing.arc()).forEach(e -> {
			if (strike(level, e, 1.0f, swing.push()) && swing.lift() > 0) {
				e.push(0.0, swing.lift(), 0.0);
			}
		});
		if (swing.dust()) {
			Vec3 at = before(1.2, 0.0);
			level.sendParticles(ParticleTypes.POOF, at.x, at.y + 0.1, at.z, 14, 0.5, 0.05, 0.5, 0.02);
		}
		soundsLike(what, swing.sound(), swing.volume(), swing.pitch());
	}
}
