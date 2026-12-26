package com.delversrealm.dungeon;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.stream.IntStream;
import net.minecraft.network.chat.Component;

/**
 * Which of a row of statues is the true one: a few sentences that all hold for it, and for no other. None of them can be
 * left out, so every one has to be thought about.
 *
 * @param statues from left to right, as seen by whoever stands in front of them
 */
public record StatueClues(List<Statue> statues, int answer, List<Clue> clues) {
	public static final int ITEMS = 4;
	public static final int EYES = 3;
	public static final int TURNS = 3;

	/** What it holds (key, lantern, sword, cup), the colour of its eyes (blue, gold, violet) and where it looks (left, ahead, right). */
	public record Statue(int item, int eyes, int turn) {}

	public enum About { ITEM, EYES, TURN, EDGE, BESIDE_ITEM, BESIDE_EYES }

	/** @param holds whether it is so, or is not */
	public record Clue(About about, int value, boolean holds) {
		boolean fits(List<Statue> statues, int at) {
			Statue statue = statues.get(at);
			boolean so = switch (about) {
				case ITEM -> statue.item == value;
				case EYES -> statue.eyes == value;
				case TURN -> statue.turn == value;
				case EDGE -> at == 0 || at == statues.size() - 1;
				case BESIDE_ITEM -> at > 0 && statues.get(at - 1).item == value || at < statues.size() - 1 && statues.get(at + 1).item == value;
				case BESIDE_EYES -> at > 0 && statues.get(at - 1).eyes == value || at < statues.size() - 1 && statues.get(at + 1).eyes == value;
			};
			return so == holds;
		}

		public Component text() {
			String key = "riddle.delversrealm.clue." + about.name().toLowerCase(java.util.Locale.ROOT) + (holds ? "" : ".not");
			return switch (about) {
				case ITEM, BESIDE_ITEM -> Component.translatable(key, Component.translatable("riddle.delversrealm.item." + value));
				case EYES, BESIDE_EYES -> Component.translatable(key, Component.translatable("riddle.delversrealm.eyes." + value));
				case TURN -> Component.translatable(key, Component.translatable("riddle.delversrealm.turn." + value));
				case EDGE -> Component.translatable(key);
			};
		}
	}

	/** Which statues all of these hold for. */
	public static List<Integer> fitting(List<Statue> statues, List<Clue> clues) {
		return IntStream.range(0, statues.size()).filter(i -> clues.stream().allMatch(c -> c.fits(statues, i))).boxed().toList();
	}

	public static StatueClues create(Random random, int count, int clues) {
		while (true) {
			List<Statue> statues = new ArrayList<>();
			for (int i = 0; i < count; i++) {
				statues.add(new Statue(random.nextInt(ITEMS), random.nextInt(EYES), random.nextInt(TURNS)));
			}
			int answer = random.nextInt(count);
			List<Clue> all = new ArrayList<>();
			for (About about : About.values()) {
				int values = switch (about) {
					case ITEM, BESIDE_ITEM -> ITEMS;
					case EYES, BESIDE_EYES -> EYES;
					case TURN -> TURNS;
					case EDGE -> 1;
				};
				for (int value = 0; value < values; value++) {
					Clue clue = new Clue(about, value, true);
					all.add(clue.fits(statues, answer) ? clue : new Clue(about, value, false));
				}
			}
			for (int tries = 0; tries < 60; tries++) {
				List<Clue> chosen = new ArrayList<>();
				while (chosen.size() < clues) {
					Clue clue = all.get(random.nextInt(all.size()));
					if (!chosen.contains(clue)) {
						chosen.add(clue);
					}
				}
				boolean needed = chosen.stream().allMatch(c -> fitting(statues, chosen.stream().filter(o -> o != c).toList()).size() > 1);
				if (needed && fitting(statues, chosen).equals(List.of(answer))) {
					return new StatueClues(List.copyOf(statues), answer, List.copyOf(chosen));
				}
			}
		}
	}
}
