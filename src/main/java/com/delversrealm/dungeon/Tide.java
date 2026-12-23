package com.delversrealm.dungeon;

import com.delversrealm.dungeon.DungeonLayout.Room;
import com.delversrealm.dungeon.DungeonLayout.Type;
import java.util.List;
import java.util.Random;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * In some rooms of the temple in the sea the water comes and goes while there is fighting: ankle-deep, it slows down
 * everybody but the monsters, who are at home in it. The stands that the room has for this stay dry.
 */
public final class Tide {
	private static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS | Block.UPDATE_SKIP_ON_PLACE;
	/** Of the eight steps to a full block. */
	public static final int DEPTH = 3;
	private static final int LOW = 220;
	private static final int WARNING = 40;
	private static final int HIGH = 180;
	private static final int CYCLE = LOW + WARNING + HIGH;

	private final ServerLevel level;
	private final Room room;
	private final BlockPos centre;
	/** It comes for the first time a little sooner. */
	private int time = LOW / 2;
	private int depth;

	/** @param centre the middle of the room, where one stands */
	public Tide(ServerLevel level, Room room, BlockPos centre) {
		this.level = level;
		this.room = room;
		this.centre = centre;
	}

	/** Known from the plan alone, so that the builder can put stands there. */
	public static boolean comesTo(DungeonLayout layout, Room room) {
		if (layout.theme != DungeonTheme.OCEAN || room.type() != Type.COMBAT || room.depth() < 2) {
			return false;
		}
		Random random = new Random(layout.seed * 524_287L + room.index() * 131L);
		random.nextInt();
		return room.feature() == DungeonLayout.Feature.POOLS || random.nextInt(100) < 50;
	}

	/** Water of the tide, and not of a pool. */
	static boolean isTide(BlockState state) {
		return state.is(Blocks.WATER) && state.getValue(LiquidBlock.LEVEL) != 0;
	}

	/** Every {@link DungeonFight#INTERVAL} ticks during the fight. */
	void tick(List<ServerPlayer> players) {
		time = (time + DungeonFight.INTERVAL) % CYCLE;
		if (time == LOW) {
			tell(players, "tide_rising", SoundEvents.CONDUIT_AMBIENT_SHORT, 0.6f);
		} else if (time > LOW && time < LOW + WARNING) {
			level.sendParticles(ParticleTypes.SPLASH, centre.getX() + 0.5, centre.getY() + 0.05, centre.getZ() + 0.5, 60, room.hx() * 0.5, 0.0, room.hz() * 0.5, 0.0);
		} else if (time == LOW + WARNING) {
			sound(SoundEvents.PLAYER_SPLASH_HIGH_SPEED, 0.6f);
		} else if (time == 0) {
			tell(players, "tide_falling", SoundEvents.BUBBLE_COLUMN_WHIRLPOOL_INSIDE, 0.8f);
		}
		int wanted = time >= LOW + WARNING ? DEPTH : 0;
		if (depth != wanted) {
			setDepth(depth + Integer.signum(wanted - depth));
		}
	}

	private void tell(List<ServerPlayer> players, String key, SoundEvent sound, float pitch) {
		players.forEach(p -> p.sendSystemMessage(Component.translatable("dungeon.delversrealm." + key).withStyle(ChatFormatting.AQUA), true));
		sound(sound, pitch);
	}

	private void sound(SoundEvent sound, float pitch) {
		level.playSound(null, centre, sound, SoundSource.BLOCKS, 1.5f, pitch);
	}

	public void setDepth(int depth) {
		this.depth = depth;
		flood(level, room, centre, depth);
	}

	/** Fills everything open above the floor, or empties it. Nothing is told to its neighbours, so the water stays as it is put. */
	private static void flood(ServerLevel level, Room room, BlockPos centre, int depth) {
		BlockState water = depth == 0 ? Blocks.AIR.defaultBlockState() : Blocks.WATER.defaultBlockState().setValue(LiquidBlock.LEVEL, 8 - depth);
		for (int x = -room.hx(); x <= room.hx(); x++) {
			for (int z = -room.hz(); z <= room.hz(); z++) {
				BlockPos pos = centre.offset(x, 0, z);
				BlockState there = level.getBlockState(pos);
				if (room.contains(x, z) && (there.isAir() && depth > 0 || isTide(there))) {
					level.setBlock(pos, water, FLAGS);
				}
			}
		}
	}

	/** After a crash at high tide, when nobody remembers it. */
	static void drain(ServerLevel level, DungeonData.Dungeon dungeon, Room room) {
		flood(level, room, dungeon.origin().offset(room.floor()), 0);
	}
}
