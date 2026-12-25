package com.delversrealm.dungeon;

import com.delversrealm.dungeon.DungeonData.Dungeon;
import com.delversrealm.dungeon.DungeonLayout.Room;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

/** In the clock tower: cores of time fly around the regent, and all of them have to be shot down with the four cannons that come out of the floor. */
final class CoreHunt extends Ordeal {
	private static final int LIMIT = 45 * 20;
	/** How far from the middle the cannons stand; between them and the pillars there is room to walk. */
	private static final int CANNONS = 9;

	private final List<TimeCore> cores = new ArrayList<>();
	private final List<ClockCannon> cannons = new ArrayList<>();

	CoreHunt(ServerLevel level, Dungeon dungeon, Room room) {
		super(level, dungeon, room);
	}

	@Override
	int limit() {
		return LIMIT;
	}

	@Override
	void begin(List<ServerPlayer> players, int time) {
		clear();
		cannons.removeIf(ClockCannon::isRemoved);
		if (cannons.isEmpty()) {
			for (Direction side : Direction.Plane.HORIZONTAL) {
				cannons.add(ClockCannon.rise(level, Vec3.atBottomCenterOf(centre.relative(side, CANNONS)), side.getOpposite().toYRot()));
			}
			sound(SoundEvents.PISTON_EXTEND, 0.5f);
			for (ServerPlayer player : players) {
				player.sendSystemMessage(Component.translatable("dungeon.delversrealm.ordeal.clocktower.how"));
			}
		}
		int count = 1 + time + players.size();
		double turn = level.getRandom().nextDouble() * Math.PI * 2.0;
		for (int i = 0; i < count; i++) {
			// they fly to and fro at different heights, each at a pace of its own
			double speed = (0.02 + 0.003 * i) * (time > 1 ? 1.35 : 1.0) * (i % 2 == 0 ? 1.0 : -1.0);
			cores.add(TimeCore.fly(level, Vec3.atBottomCenterOf(centre), turn + Math.PI * 2.0 * i / count, speed, i));
		}
		sound(SoundEvents.BELL_BLOCK, 0.6f);
	}

	@Override
	boolean tick(List<ServerPlayer> players) {
		cores.removeIf(core -> core.isShot() || core.isRemoved());
		return cores.isEmpty();
	}

	@Override
	Component goal() {
		return Component.translatable("dungeon.delversrealm.ordeal.clocktower.goal", cores.size());
	}

	@Override
	void fail() {
		clear();
		cannons.forEach(ClockCannon::ejectPassengers);
	}

	@Override
	void end() {
		clear();
		cannons.forEach(ClockCannon::sink);
		cannons.clear();
	}

	private void clear() {
		for (TimeCore core : cores) {
			level.sendParticles(ParticleTypes.POOF, core.getX(), core.getY() + 0.6, core.getZ(), 10, 0.3, 0.3, 0.3, 0.02);
			core.discard();
		}
		cores.clear();
	}

	private void sound(SoundEvent sound, float pitch) {
		level.playSound(null, centre, sound, SoundSource.HOSTILE, 3.0f, pitch);
	}
}
