package com.delversrealm.dungeon;

import com.delversrealm.enemy.WardedBoss;
import java.util.List;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;

/** In the trial corridor: the king calls his guard around the room, and all of it has to be struck down before the time is over. */
final class TrialHunt extends Ordeal {
	/** Outside of the barrier and inside of the pillars. */
	private static final double OUT = 6.5;
	private static final double IN = WardedBoss.WARD + 1.0;

	TrialHunt(DungeonFight fight) {
		super(fight);
	}

	@Override
	void begin(List<ServerPlayer> players, int time) {
		int more = players.size() - 1;
		for (int i = 0; i < 3 + more + time - 1; i++) {
			call(players, EnemyRole.FRONT);
		}
		for (int i = 0; i < 2 + more; i++) {
			call(players, EnemyRole.RANGED);
		}
		if (time > 1) {
			call(players, EnemyRole.SUPPORT);
		}
		for (ServerPlayer player : players) {
			player.sendSystemMessage(Component.translatable("dungeon.delversrealm.ordeal.tomb.how"));
		}
		level.playSound(null, centre, SoundEvents.EVOKER_PREPARE_SUMMON, SoundSource.HOSTILE, 3.0f, 0.6f);
	}

	private void call(List<ServerPlayer> players, EnemyRole role) {
		Mob mob = fight.spawn(role, players);
		if (mob == null) {
			return;
		}
		// The boss room lies deepest of all: without this each of them would take far longer than there is time for.
		// Nor does the sun make them tougher, as it already takes ten seconds away.
		DungeonFight.scale(mob, Attributes.MAX_HEALTH, fight.dungeon.layout().theme.toughness() / fight.dungeon.layout().toughness() / (1.0 + 0.08 * room.depth()));
		mob.setHealth(mob.getMaxHealth());
		Vec3 middle = Vec3.atBottomCenterOf(centre);
		Vec3 way = mob.position().subtract(middle).multiply(1.0, 0.0, 1.0);
		if (way.length() < IN) { // not inside of the barrier
			Vec3 at = middle.add((way.lengthSqr() < 0.01 ? new Vec3(1.0, 0.0, 0.0) : way.normalize()).scale(OUT));
			mob.teleportTo(at.x, at.y, at.z);
		}
		level.sendParticles(ParticleTypes.POOF, mob.getX(), mob.getY() + 1.0, mob.getZ(), 16, 0.4, 0.8, 0.4, 0.02);
	}

	/** Everyone who fights for the king, however they came. */
	private List<Mob> guard() {
		return fight.monsters().stream().filter(m -> !(m instanceof WardedBoss)).toList();
	}

	@Override
	boolean tick(List<ServerPlayer> players) {
		return guard().isEmpty();
	}

	@Override
	Component goal() {
		return Component.translatable("dungeon.delversrealm.ordeal.tomb.goal", guard().size());
	}

	@Override
	void fail() {
		dismiss();
	}

	@Override
	void end() {
		dismiss();
	}

	private void dismiss() {
		for (Mob mob : guard()) {
			level.sendParticles(ParticleTypes.POOF, mob.getX(), mob.getY() + mob.getBbHeight() / 2.0, mob.getZ(), 12, 0.3, 0.4, 0.3, 0.02);
			mob.discard();
		}
	}
}
