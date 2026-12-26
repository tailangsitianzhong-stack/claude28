package com.delversrealm.dungeon;

import com.delversrealm.dungeon.DungeonData.Dungeon;
import com.delversrealm.dungeon.DungeonLayout.Room;
import com.delversrealm.dungeon.RiddleProp.Act;
import com.delversrealm.dungeon.RiddleProp.Kind;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.stream.IntStream;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;

/** Lamps in a circle: touching one turns it and the two beside it. All have to burn before the touches are used up. */
public final class LampRing extends RiddleRoom {
	private static final double RADIUS = 5.5;

	private boolean[] lit;
	/** Those that are to be touched, each once, in any order. */
	private List<Integer> way;
	private int left;

	LampRing(ServerLevel level, Dungeon dungeon, Room room) {
		super(level, dungeon, room);
	}

	/** Five, and seven for the last riddle: with a multiple of three, some could not be solved, and others in many ways. */
	public static int lamps(int tier) {
		return tier < 3 ? 5 : 7;
	}

	/** Which ones have to be touched; from all of them burning, the same touches lead to the start. */
	public static List<Integer> way(Random random, int tier) {
		List<Integer> all = new ArrayList<>(IntStream.range(0, lamps(tier)).boxed().toList());
		Collections.shuffle(all, random);
		return new ArrayList<>(all.subList(0, 1 + tier));
	}

	public static void turn(boolean[] lit, int at) {
		for (int i = -1; i <= 1; i++) {
			lit[Math.floorMod(at + i, lit.length)] ^= true;
		}
	}

	@Override
	void arrange() {
		lit = new boolean[lamps(tier)];
		java.util.Arrays.fill(lit, true);
		way = way(random, tier);
		way.forEach(at -> turn(lit, at));
		left = way.size() + 3;
		for (int i = 0; i < lit.length; i++) {
			double angle = (i + 0.5) * Math.PI * 2.0 / lit.length; // never on the line between the doors
			RiddleProp lamp = stand(Kind.LAMP, 0, Math.sin(angle) * RADIUS, Math.cos(angle) * RADIUS);
			if (lit[i]) {
				lamp.act(Act.YES);
			}
		}
	}

	@Override
	List<Component> words() {
		return List.of(Component.translatable("riddle.delversrealm.lamps.how").withStyle(ChatFormatting.GRAY), Component.translatable("riddle.delversrealm.lamps.left", left));
	}

	@Override
	void touched(RiddleProp prop, ServerPlayer player) {
		int at = props.indexOf(prop);
		turn(lit, at);
		for (int i = -1; i <= 1; i++) {
			int lamp = Math.floorMod(at + i, lit.length);
			props.get(lamp).act(lit[lamp] ? Act.YES : Act.REST);
		}
		if (!way.remove((Integer) at)) {
			way.add(at);
		}
		left--;
		soundAt(prop, lit[at] ? SoundEvents.FIRECHARGE_USE : SoundEvents.FIRE_EXTINGUISH, 1.2f);
		if (way.isEmpty()) {
			solve();
		} else if (left <= 0) {
			rewrite();
			fail(prop);
		} else {
			rewrite();
		}
	}

	@Override
	List<RiddleProp> solution() {
		return List.of(props.get(way.getFirst()));
	}
}
