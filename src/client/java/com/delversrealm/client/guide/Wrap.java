package com.delversrealm.client.guide;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.Font;

/**
 * Breaks a text into lines. The game's own wrapping goes back to the last space, which leaves short lines in Japanese,
 * and lets a full stop begin a line. Here a word of letters stays whole, any other character may begin a line, and the
 * marks that close or open something stay with what they close or open.
 */
final class Wrap {
	private static final String NEVER_FIRST = "。、，．）」』】・：；！？ー々ぁぃぅぇぉっゃゅょァィゥェォッャュョ)]:;,.!?%";
	private static final String NEVER_LAST = "（「『【([";

	static List<String> lines(Font font, String text, int width) {
		List<String> lines = new ArrayList<>();
		for (String paragraph : text.split("\n", -1)) {
			StringBuilder line = new StringBuilder();
			for (String piece : pieces(paragraph)) {
				if (!line.isEmpty() && font.width(line + piece.stripTrailing()) > width) {
					lines.add(line.toString().stripTrailing());
					line.setLength(0);
				}
				line.append(piece);
			}
			lines.add(line.toString().stripTrailing());
		}
		return lines;
	}

	/** The parts a paragraph may be broken between. */
	private static List<String> pieces(String paragraph) {
		List<String> pieces = new ArrayList<>();
		StringBuilder piece = new StringBuilder();
		for (int i = 0; i < paragraph.length(); i++) {
			char c = paragraph.charAt(i);
			piece.append(c);
			if (i + 1 < paragraph.length()) {
				char next = paragraph.charAt(i + 1);
				boolean word = c < 0x80 && c != ' ' && next < 0x80; // inside a word, or before its space
				if (word || NEVER_FIRST.indexOf(next) >= 0 || NEVER_LAST.indexOf(c) >= 0 || next == ' ') {
					continue;
				}
			}
			pieces.add(piece.toString());
			piece.setLength(0);
		}
		return pieces;
	}

	private Wrap() {}
}
