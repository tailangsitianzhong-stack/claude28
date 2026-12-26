package com.delversrealm.dungeon;

import com.delversrealm.dungeon.DungeonData.Dungeon;
import com.delversrealm.dungeon.DungeonLayout.Room;
import com.delversrealm.dungeon.RiddleProp.Act;
import com.delversrealm.dungeon.RiddleProp.Kind;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;

/** Four to six statues in a row, and what is known about the true one. */
final class TrueStatue extends RiddleRoom {
	private static final double APART = 3.0;

	private StatueClues riddle;

	TrueStatue(ServerLevel level, Dungeon dungeon, Room room) {
		super(level, dungeon, room);
	}

	@Override
	void arrange() {
		riddle = StatueClues.create(random, 3 + tier, 1 + tier);
		int count = riddle.statues().size();
		for (int i = 0; i < count; i++) {
			stand(Kind.STATUE, RiddleProp.look(riddle.statues().get(i)), (i - (count - 1) / 2.0) * APART, 3.0);
		}
	}

	@Override
	List<Component> words() {
		List<Component> words = new ArrayList<>();
		words.add(Component.translatable("riddle.delversrealm.true_one.how").withStyle(ChatFormatting.GRAY));
		riddle.clues().forEach(clue -> words.add(clue.text()));
		return words;
	}

	@Override
	void touched(RiddleProp prop, ServerPlayer player) {
		if (props.indexOf(prop) == riddle.answer()) {
			prop.act(Act.YES);
			soundAt(prop, SoundEvents.CONDUIT_ACTIVATE, 1.2f);
			solve();
		} else {
			fail(prop);
		}
	}

	@Override
	List<RiddleProp> solution() {
		return List.of(props.get(riddle.answer()));
	}
}
