package com.delversrealm.enemy;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;

/** A soldier of the tomb with a curved sword in each hand: it cuts with the right and at once with the left. */
public class TombBlade extends Brawler {
	private static final int SECOND = 12;
	private final Set<UUID> cut = new HashSet<>();

	public TombBlade(EntityType<? extends TombBlade> type, Level level, Look look, Swing swing) {
		super(type, level, look, swing);
	}

	@Override
	protected void windUp(ServerLevel level, Action what, int ticks) {
		if (what != Action.ATTACK) {
			return;
		}
		if (ticks == 1) {
			cut.clear();
		} else if (ticks == SECOND) {
			for (LivingEntity e : foesInFront(level, swing().reach(), swing().arc())) {
				if (cut.contains(e.getUUID())) {
					e.invulnerableTime = 0; // too quick for the usual pause between two hits
				}
				strike(level, e, 0.7f, swing().push());
			}
			this.playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 0.8f, 1.6f);
		}
	}

	@Override
	protected void blow(ServerLevel level, Action what) {
		for (LivingEntity e : foesInFront(level, swing().reach(), swing().arc())) {
			if (strike(level, e, 0.6f, 0.15)) {
				cut.add(e.getUUID());
			}
		}
		this.playSound(swing().sound(), swing().volume(), swing().pitch());
	}
}
