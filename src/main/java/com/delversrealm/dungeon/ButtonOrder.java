package com.delversrealm.dungeon;

import com.delversrealm.dungeon.DungeonData.Dungeon;
import com.delversrealm.dungeon.DungeonLayout.Room;
import com.delversrealm.dungeon.RiddleProp.Act;
import com.delversrealm.dungeon.RiddleProp.Kind;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;

/** Five buttons in a half circle light up one after the other, each with a note of its own; three rounds, each longer than the last. */
public final class ButtonOrder extends RiddleRoom {
	public static final int BUTTONS = 5;
	private static final double RADIUS = 5.5;
	private static final float[] NOTES = {0.6f, 0.75f, 0.9f, 1.12f, 1.35f};
	/** In ticks: from one light to the next, and how long nobody has to do anything for it to be shown again. */
	private static final int PACE = 15;
	private static final int FORGOTTEN = 200;

	private int round;
	private List<Integer> order = List.of();
	/** How many were pressed rightly; -1 while it is being shown. */
	private int pressed;
	private int time;

	ButtonOrder(ServerLevel level, Dungeon dungeon, Room room) {
		super(level, dungeon, room);
	}

	/** How many lights each of the three rounds has. */
	public static int[] rounds(int tier) {
		return switch (tier) {
			case 1 -> new int[] {3, 4, 5};
			case 2 -> new int[] {3, 5, 6};
			default -> new int[] {3, 5, 7};
		};
	}

	/** Never the same twice in a row. */
	public static List<Integer> order(Random random, int length) {
		List<Integer> order = new ArrayList<>();
		while (order.size() < length) {
			int next = random.nextInt(BUTTONS);
			if (order.isEmpty() || order.getLast() != next) {
				order.add(next);
			}
		}
		return order;
	}

	@Override
	void arrange() {
		for (int i = 0; i < BUTTONS; i++) {
			double angle = Math.toRadians((i - (BUTTONS - 1) / 2.0) * 38.0);
			stand(Kind.BUTTON, i, Math.sin(angle) * RADIUS, Math.cos(angle) * RADIUS);
		}
		round = 0;
		next();
	}

	private void next() {
		order = order(random, rounds(tier)[round]);
		show(50);
	}

	private void show(int in) {
		pressed = -1;
		time = -in;
	}

	@Override
	List<Component> words() {
		return List.of(Component.translatable("riddle.delversrealm.order.how").withStyle(ChatFormatting.GRAY),
				Component.translatable("riddle.delversrealm.order.round", round + 1, rounds(tier).length, order.size()));
	}

	@Override
	void step() {
		if (players().isEmpty()) { // it waits until somebody has come in
			show(30);
			return;
		}
		time += DungeonFight.INTERVAL;
		if (pressed < 0) {
			if (time >= 0 && time % PACE == 0) {
				int at = time / PACE;
				if (at < order.size()) {
					RiddleProp button = props.get(order.get(at));
					button.act(Act.SHINE);
					soundAt(button, SoundEvents.NOTE_BLOCK_BELL.value(), NOTES[button.look()]);
				} else {
					pressed = 0;
					time = 0;
					tell("riddle.delversrealm.order.go", ChatFormatting.YELLOW);
				}
			}
		} else if (pressed == 0 && time >= FORGOTTEN) {
			show(10);
		}
	}

	@Override
	boolean listens() {
		return super.listens() && pressed >= 0;
	}

	@Override
	void touched(RiddleProp prop, ServerPlayer player) {
		if (prop.look() != order.get(pressed)) {
			fail(prop);
			return;
		}
		prop.act(Act.YES);
		soundAt(prop, SoundEvents.NOTE_BLOCK_BELL.value(), NOTES[prop.look()]);
		if (++pressed < order.size()) {
			return;
		}
		if (++round >= rounds(tier).length) {
			round--;
			solve();
			return;
		}
		tell("riddle.delversrealm.order.right", ChatFormatting.AQUA);
		next();
		rewrite();
	}

	@Override
	List<RiddleProp> solution() {
		return List.of(props.get(order.get(pressed)));
	}
}
