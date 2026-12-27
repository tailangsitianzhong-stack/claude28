package com.delversrealm.client.guide;

import com.delversrealm.dungeon.Bestiary;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Util;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.lwjgl.glfw.GLFW;

/**
 * The guide book, open at two pages: the contents first, then each section from the top of a page, running over as many
 * pages as it needs on a screen of this size. Arrows, the wheel and the two buttons turn the leaves; a line of the
 * contents jumps to its section.
 */
public class GuideScreen extends Screen {
	private static final int INK = 0xFF3A2A18;
	private static final int LINK = 0xFF2D4F9E;
	private static final int PAPER = 0xFFEADFC3;
	private static final int COVER = 0xFF5A3420;
	private static final int LINE = 10;
	/** An empty line, between paragraphs. */
	private static final int GAP = 5;
	private static final int MARGIN = 9;
	/** Room for the icon and name over the first page of a section. */
	private static final int HEADING = 22;
	/** And for the row of things some sections show under them. */
	private static final int SHOWN = 22;

	/** Where the book was open when it was shut: a section, or the contents. */
	private static String lastSection;

	/** A recipe's name, its grid and the room under it. */
	private static final int NAME = 11;
	private static final int SLOT = 18;
	private static final int BETWEEN = 5;

	/** One side of a leaf. */
	private sealed interface Page {
		default GuideContents.Section section() {
			return null;
		}
	}
	private record Contents(GuideContents.Chapter chapter) implements Page {}
	/** Left empty, so that what follows starts on a left page. */
	private record Blank() implements Page {}
	/** The left page about a boss: what it looks like, where it is and what it leaves. */
	private record Portrait(GuideContents.Section section, BossPortrait picture) implements Page {}
	/** The right page about a boss: its attacks. */
	private record Attacks(GuideContents.Section section, BossPortrait picture, List<Move> moves) implements Page {}
	private record Move(Bestiary.Attack attack, Component name, List<String> lines, int y) {}
	private record Text(GuideContents.Section section, List<String> lines, boolean first) implements Page {}
	private record Recipes(GuideContents.Section section, List<GuideRecipes.Recipe> recipes, boolean first) implements Page {}

	/** Where an item was drawn, to name it under the mouse and to turn to its recipe. */
	public record Spot(int x, int y, ItemStack stack) {
		private boolean holds(double mouseX, double mouseY) {
			return mouseX >= x && mouseX < x + SLOT && mouseY >= y && mouseY < y + SLOT;
		}
	}

	private final List<GuideContents.Chapter> chapters = GuideContents.chapters();
	private final List<Page> pages = new ArrayList<>();
	private final List<Spot> spots = new ArrayList<>();
	private List<GuideRecipes.Recipe> recipes = List.of();
	private int spread;
	private int bookX;
	private int bookY;
	private int bookWidth;
	private int bookHeight;
	private Button back;
	private Button forward;

	public GuideScreen() {
		super(Component.translatable("item.delversrealm.guide_book"));
	}

	@Override
	protected void init() {
		bookWidth = Math.min(312, this.width - 8);
		bookHeight = Math.min(200, this.height - 34);
		bookX = (this.width - bookWidth) / 2;
		bookY = (this.height - bookHeight - 24) / 2;
		recipes = GuideRecipes.read(this.minecraft);
		layOut();
		int y = bookY + bookHeight + 4;
		back = this.addRenderableWidget(Button.builder(Component.translatable("guide.delversrealm.previous"), b -> turn(-1))
				.bounds(bookX, y, 60, 20).build());
		this.addRenderableWidget(Button.builder(Component.translatable("guide.delversrealm.contents"), b -> open(0))
				.bounds(this.width / 2 - 40, y, 80, 20).build());
		forward = this.addRenderableWidget(Button.builder(Component.translatable("guide.delversrealm.next"), b -> turn(1))
				.bounds(bookX + bookWidth - 60, y, 60, 20).build());
		open(lastSection == null ? 0 : firstPage(lastSection) / 2);
	}

	private int pageWidth() {
		return bookWidth / 2 - MARGIN * 2;
	}

	private void layOut() {
		pages.clear();
		for (GuideContents.Chapter chapter : chapters) {
			pages.add(new Contents(chapter));
		}
		startOnTheLeft(); // the first section starts on a spread of its own
		int height = bookHeight - MARGIN * 2 - LINE; // the page number takes the bottom line
		for (GuideContents.Chapter chapter : chapters) {
			for (GuideContents.Section section : chapter.sections()) {
				if (section.boss() != null) {
					boss(section);
				} else if (section.makes() == null) {
					words(section, height);
				} else {
					recipes(section, height);
				}
			}
		}
	}

	private void startOnTheLeft() {
		if (pages.size() % 2 != 0) {
			pages.add(new Blank());
		}
	}

	private void boss(GuideContents.Section section) {
		startOnTheLeft();
		BossPortrait picture = section.known() ? new BossPortrait(section.boss(), this.minecraft) : null;
		pages.add(new Portrait(section, picture));
		List<Move> moves = picture == null ? List.of() : moves(section, GAP);
		if (!fits(moves)) { // somebody with many attacks
			moves = moves(section, GAP / 2);
		}
		pages.add(new Attacks(section, picture, moves));
	}

	private List<Move> moves(GuideContents.Section section, int gap) {
		List<Move> moves = new ArrayList<>();
		int y = 0;
		for (Bestiary.Attack attack : section.boss().attacks) {
			List<String> lines = Wrap.lines(this.font, Component.translatable("guide.delversrealm.boss." + section.id() + "." + attack.id()).getString(), pageWidth());
			moves.add(new Move(attack, Component.translatable("guide.delversrealm.attack." + attack.id()), lines, y));
			y += NAME + lines.size() * LINE + gap;
		}
		return moves;
	}

	private boolean fits(List<Move> moves) {
		return moves.isEmpty() || moves.getLast().y() + NAME + moves.getLast().lines().size() * LINE <= bookHeight - MARGIN * 2 - LINE;
	}

	private void words(GuideContents.Section section, int height) {
		List<String> lines = Wrap.lines(this.font, section.body().getString(), pageWidth());
		int from = 0;
		do {
			boolean first = from == 0;
			int room = height - (first ? HEADING + (section.shows().isEmpty() ? 0 : SHOWN) : 0);
			int to = from;
			for (int used = 0; to < lines.size(); to++) {
				used += heightOf(lines.get(to));
				if (used > room && to > from) {
					break;
				}
			}
			pages.add(new Text(section, lines.subList(from, to), first));
			from = to;
			while (from < lines.size() && lines.get(from).isEmpty()) {
				from++; // no page begins with a gap
			}
		} while (from < lines.size());
	}

	/** The recipes a section shows: of the things it lists, or of whatever no section lists. */
	private List<GuideRecipes.Recipe> shownBy(GuideContents.Section section) {
		if (!section.makes().isEmpty()) {
			return section.makes().stream().flatMap(item -> recipes.stream().filter(r -> r.result().is(item))).toList();
		}
		return recipes.stream().filter(r -> chapters.stream().flatMap(c -> c.sections().stream())
				.noneMatch(other -> other.makes() != null && other.makes().stream().anyMatch(r.result()::is))).toList();
	}

	private void recipes(GuideContents.Section section, int height) {
		List<GuideRecipes.Recipe> all = shownBy(section);
		int from = 0;
		do {
			boolean first = from == 0;
			int room = height - (first ? HEADING : 0);
			int to = from;
			for (int used = 0; to < all.size(); to++) {
				used += heightOf(all.get(to));
				if (used - BETWEEN > room && to > from) {
					break;
				}
			}
			pages.add(new Recipes(section, all.subList(from, to), first));
			from = to;
		} while (from < all.size());
	}

	private static int heightOf(GuideRecipes.Recipe recipe) {
		return NAME + recipe.rows() * SLOT + BETWEEN;
	}

	private static int heightOf(String line) {
		return line.isEmpty() ? GAP : LINE;
	}

	private int firstPage(String section) {
		for (int i = 0; i < pages.size(); i++) {
			if (pages.get(i).section() != null && pages.get(i).section().id().equals(section)) {
				return i;
			}
		}
		return 0;
	}

	public int spreads() {
		return (pages.size() + 1) / 2;
	}

	public int spread() {
		return spread;
	}

	private void open(int target) {
		spread = Math.clamp(target, 0, spreads() - 1);
		back.active = spread > 0;
		forward.active = spread < spreads() - 1;
		// remember the section on show; the contents are not one
		lastSection = null;
		for (int side = 1; side >= 0; side--) {
			int i = spread * 2 + side;
			if (i < pages.size() && pages.get(i).section() != null) {
				lastSection = pages.get(i).section().id();
			}
		}
	}

	private void turn(int by) {
		int before = spread;
		open(spread + by);
		if (spread != before) {
			rustle();
		}
	}

	private void rustle() {
		this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 1.0f));
	}

	/** The top left of a side's writing. */
	private int pageX(int side) {
		return bookX + side * (bookWidth / 2) + MARGIN;
	}

	/** A point on the link to the rest of the contents, for clicking. */
	public int[] moreLink() {
		return new int[] {moreX() + 2, moreY() + 4};
	}

	/** Whether every list of the contents ends above its page's number, and above the link where there is one. */
	public boolean contentsFit() {
		for (int i = 0; i < pages.size() && pages.get(i) instanceof Contents contents; i++) {
			boolean link = i % 2 == 1 && i + 1 < pages.size() && pages.get(i + 1) instanceof Contents;
			if (entryY(contents.chapter().sections().size() - 1) + 6 > (link ? moreY() : bookY + bookHeight - 14)) {
				return false;
			}
		}
		return true;
	}

	/** The middle of the {@code n}th line of a contents page, for clicking. */
	public int entryY(int n) {
		return bookY + MARGIN + 18 + n * entryHeight() + 4;
	}

	/** The lines of the contents move together a little where a chapter has too many sections for the page. */
	private int entryHeight() {
		int most = chapters.stream().mapToInt(chapter -> chapter.sections().size()).max().orElse(1);
		return most > 15 ? LINE - 1 : LINE;
	}

	public int entryX(int side) {
		return pageX(side) + 30;
	}

	/** The section of the contents under the mouse, or null. */
	private GuideContents.Section entryAt(double x, double y) {
		for (int side = 0; side < 2; side++) {
			int i = spread * 2 + side;
			if (i >= pages.size() || !(pages.get(i) instanceof Contents contents) || x < pageX(side) || x >= pageX(side) + pageWidth()) {
				continue;
			}
			List<GuideContents.Section> sections = contents.chapter().sections();
			for (int n = 0; n < sections.size(); n++) {
				if (y >= entryY(n) - 5 && y < entryY(n) - 5 + entryHeight()) {
					return sections.get(n);
				}
			}
		}
		return null;
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
		int half = bookWidth / 2;
		graphics.fill(bookX - 4, bookY - 4, bookX + bookWidth + 4, bookY + bookHeight + 2, COVER);
		graphics.fill(bookX, bookY, bookX + bookWidth, bookY + bookHeight - 2, PAPER);
		spots.clear();
		// the fold between the two pages
		graphics.fill(bookX + half - 3, bookY, bookX + half + 3, bookY + bookHeight - 2, 0x18000000);
		graphics.fill(bookX + half - 1, bookY, bookX + half + 1, bookY + bookHeight - 2, 0x40000000);
		for (int side = 0; side < 2; side++) {
			int i = spread * 2 + side;
			if (i >= pages.size()) {
				break;
			}
			int x = pageX(side);
			int y = bookY + MARGIN;
			switch (pages.get(i)) {
				case Contents contents -> contents(graphics, contents.chapter(), x, y, mouseX, mouseY);
				case Blank blank -> {}
				case Portrait page -> portrait(graphics, page, x, y);
				case Attacks page -> attacks(graphics, page, x, y, mouseX, mouseY);
				case Text text -> text(graphics, text, x, y);
				case Recipes page -> recipes(graphics, page, x, y);
			}
			String number = Integer.toString(i + 1);
			graphics.text(this.font, number, x + (side == 0 ? 0 : pageWidth() - this.font.width(number)), bookY + bookHeight - 14, 0xFF8A7658, false);
		}
		if (moreContents()) {
			Component more = more();
			graphics.text(this.font, more, moreX(), moreY(), overMore(mouseX, mouseY) ? 0xFFB0481C : LINK, false);
		}
		super.extractRenderState(graphics, mouseX, mouseY, a);
		for (Spot spot : spots) {
			if (spot.holds(mouseX, mouseY) && !spot.stack().isEmpty()) {
				graphics.fill(spot.x() + 1, spot.y() + 1, spot.x() + SLOT - 1, spot.y() + SLOT - 1, 0x50FFFFFF);
				graphics.setTooltipForNextFrame(this.font, spot.stack(), mouseX, mouseY);
			}
		}
	}

	/** Whether the contents go on after this spread. */
	private boolean moreContents() {
		return spread * 2 + 2 < pages.size() && pages.get(spread * 2 + 2) instanceof Contents;
	}

	private Component more() {
		return Component.translatable("guide.delversrealm.more", ((Contents) pages.get(spread * 2 + 2)).chapter().title());
	}

	private int moreX() {
		return pageX(1) + pageWidth() - this.font.width(more());
	}

	private int moreY() {
		return bookY + bookHeight - 28;
	}

	private boolean overMore(double x, double y) {
		return moreContents() && x >= moreX() && x < moreX() + this.font.width(more()) && y >= moreY() - 2 && y < moreY() + 10;
	}

	private void contents(GuiGraphicsExtractor graphics, GuideContents.Chapter chapter, int x, int y, int mouseX, int mouseY) {
		Component title = chapter.title().copy().withStyle(ChatFormatting.BOLD);
		graphics.text(this.font, title, x + (pageWidth() - this.font.width(title)) / 2, y, INK, false);
		graphics.fill(x, y + 11, x + pageWidth(), y + 12, 0x60000000);
		GuideContents.Section hovered = entryAt(mouseX, mouseY);
		List<GuideContents.Section> sections = chapter.sections();
		for (int n = 0; n < sections.size(); n++) {
			GuideContents.Section section = sections.get(n);
			Component name = section == hovered ? section.title().copy().withStyle(ChatFormatting.UNDERLINE) : section.title();
			graphics.text(this.font, "・", x, entryY(n) - 4, LINK, false);
			graphics.text(this.font, name, x + 10, entryY(n) - 4, section == hovered ? 0xFFB0481C : LINK, false);
		}
	}

	/** The name of a section over its first page; returns where the writing starts. */
	private int heading(GuiGraphicsExtractor graphics, GuideContents.Section section, int x, int y) {
		graphics.item(new ItemStack(section.icon()), x, y - 2);
		graphics.text(this.font, section.title().copy().withStyle(ChatFormatting.BOLD), x + 20, y + 2, INK, false);
		graphics.fill(x, y + 17, x + pageWidth(), y + 18, 0x60000000);
		return y + HEADING;
	}

	private void portrait(GuiGraphicsExtractor graphics, Portrait page, int x, int y) {
		Component title = page.section().title().copy().withStyle(ChatFormatting.BOLD);
		graphics.text(this.font, title, x, y, INK, false);
		graphics.fill(x, y + 11, x + pageWidth(), y + 12, 0x60000000);
		int bottom = bookY + bookHeight - 20;
		if (page.picture() == null) {
			graphics.fill(x, y + 17, x + pageWidth(), bottom, 0x18000000);
			Component notMet = Component.translatable("guide.delversrealm.boss.not_met");
			graphics.text(this.font, notMet, x + (pageWidth() - this.font.width(notMet)) / 2, (y + bottom) / 2, 0xFF8A7658, false);
			return;
		}
		Bestiary.Entry entry = page.section().boss();
		Component where = entry.theme == null ? Component.translatable("guide.delversrealm.boss.void")
				: Component.translatable("guide.delversrealm.boss." + (entry == Bestiary.Entry.ABYSS_KING ? "king" : entry.boss ? "master" : "guardian"),
						Component.translatable("dungeon.delversrealm." + entry.theme.id));
		graphics.text(this.font, where, x, y + 16, INK, false);
		graphics.text(this.font, Component.translatable("guide.delversrealm.boss.health", entry.health), x, y + 26, INK, false);
		int drops = bottom - SLOT;
		graphics.fill(x, y + 38, x + pageWidth(), drops - 14, 0xFF4A4038);
		page.picture().draw(graphics, x + 1, y + 39, x + pageWidth() - 1, drops - 15);
		graphics.text(this.font, Component.translatable("guide.delversrealm.boss.drops"), x, drops - 11, INK, false);
		if (Bestiary.hasBeaten(this.minecraft.player, entry)) {
			if (entry.drops().isEmpty()) {
				graphics.text(this.font, Component.translatable("guide.delversrealm.boss.nothing"), x, drops + 4, 0xFF8A7658, false);
			}
			int n = 0;
			for (ItemStack drop : entry.drops()) {
				slot(graphics, drop, x + n++ * (SLOT + 2), drops);
			}
		} else {
			graphics.text(this.font, Component.translatable("guide.delversrealm.boss.not_beaten"), x, drops + 4, 0xFF8A7658, false);
		}
	}

	private void attacks(GuiGraphicsExtractor graphics, Attacks page, int x, int y, int mouseX, int mouseY) {
		Move hovered = moveAt(mouseX, mouseY);
		for (Move move : page.moves()) {
			int color = move.attack().action() == null ? INK : move == hovered ? 0xFFB0481C : LINK;
			graphics.text(this.font, move.name().copy().withStyle(ChatFormatting.BOLD), x, y + move.y(), color, false);
			if (move.attack().action() != null) {
				graphics.text(this.font, "▶", x + pageWidth() - 8, y + move.y(), color, false);
			}
			int line = y + move.y() + NAME;
			for (String text : move.lines()) {
				graphics.text(this.font, text, x, line, INK, false);
				line += LINE;
			}
		}
	}

	/** The attack in view whose name is under the mouse and which can be shown, or null. */
	private Move moveAt(double x, double y) {
		if (attacksInView() == null || x < pageX(1) || x >= pageX(1) + pageWidth()) {
			return null;
		}
		return attacksInView().moves().stream().filter(m -> m.attack().action() != null
				&& y >= bookY + MARGIN + m.y() - 1 && y < bookY + MARGIN + m.y() + LINE).findFirst().orElse(null);
	}

	private Attacks attacksInView() {
		int right = spread * 2 + 1;
		return right < pages.size() && pages.get(right) instanceof Attacks page ? page : null;
	}

	/** Whom the attacks in view are of, or null. */
	public Bestiary.Entry bossInView() {
		return attacksInView() == null ? null : attacksInView().section().boss();
	}

	/** A point on the name of the {@code n}th attack in view, for clicking. */
	public int[] attackLink(int n) {
		return new int[] {pageX(1) + 4, bookY + MARGIN + attacksInView().moves().get(n).y() + 4};
	}

	/** Whether the attacks of every boss in the book fit on their page. */
	public boolean attacksFit() {
		return pages.stream().allMatch(p -> !(p instanceof Attacks page) || fits(page.moves()));
	}

	private void recipes(GuiGraphicsExtractor graphics, Recipes page, int x, int y) {
		if (page.first()) {
			y = heading(graphics, page.section(), x, y);
		}
		if (page.recipes().isEmpty()) {
			graphics.text(this.font, Component.translatable("guide.delversrealm.recipe.none"), x, y, INK, false);
		}
		// where several things may lie in a slot, they take turns
		long turn = Util.getMillis() / 1000;
		for (GuideRecipes.Recipe recipe : page.recipes()) {
			graphics.text(this.font, this.font.plainSubstrByWidth(recipe.result().getHoverName().getString(), pageWidth()), x, y + 1, INK, false);
			y += NAME;
			for (int n = 0; n < recipe.inputs().size(); n++) {
				List<ItemStack> may = recipe.inputs().get(n);
				slot(graphics, may.isEmpty() ? ItemStack.EMPTY : may.get((int) (turn % may.size())), x + n % recipe.width() * SLOT, y + n / recipe.width() * SLOT);
			}
			int middle = y + (recipe.rows() * SLOT - SLOT) / 2;
			graphics.text(this.font, "→", x + 3 * SLOT + 3, middle + 5, INK, false);
			slot(graphics, recipe.result(), x + 3 * SLOT + 15, middle);
			String note = switch (recipe.kind()) {
				case SHAPED -> null;
				case SHAPELESS -> recipe.inputs().size() > 1 ? "shapeless" : null;
				case FURNACE -> "furnace";
				case STONECUTTER -> "stonecutter";
			};
			if (note != null) {
				graphics.text(this.font, Component.translatable("guide.delversrealm.recipe." + note), x + 4 * SLOT + 18, middle + 5, 0xFF8A7658, false);
			}
			y += recipe.rows() * SLOT + BETWEEN;
		}
	}

	private void slot(GuiGraphicsExtractor graphics, ItemStack stack, int x, int y) {
		graphics.fill(x, y, x + SLOT, y + SLOT, 0xFFA8977A);
		graphics.fill(x + 1, y + 1, x + SLOT - 1, y + SLOT - 1, 0xFFCDBD9C);
		if (!stack.isEmpty()) {
			graphics.item(stack, x + 1, y + 1);
			graphics.itemDecorations(this.font, stack, x + 1, y + 1);
			spots.add(new Spot(x, y, stack));
		}
	}

	/** How many recipes the book holds, on all its pages together. */
	public int recipeCount() {
		return pages.stream().mapToInt(page -> page instanceof Recipes r ? r.recipes().size() : 0).sum();
	}

	/** The things drawn on the pages in view. */
	public List<Spot> spots() {
		return List.copyOf(spots);
	}

	/** The section on the right page, or else the left one; null on the contents. */
	public String section() {
		return lastSection;
	}

	/** Turns to the recipe of {@code stack}, if the book has it. */
	private boolean openRecipe(ItemStack stack) {
		for (int i = 0; i < pages.size(); i++) {
			if (pages.get(i) instanceof Recipes page && page.recipes().stream().anyMatch(r -> r.result().is(stack.getItem()))) {
				if (i / 2 == spread) {
					return false;
				}
				open(i / 2);
				return true;
			}
		}
		return false;
	}

	private void text(GuiGraphicsExtractor graphics, Text page, int x, int y) {
		if (page.first()) {
			y = heading(graphics, page.section(), x, y);
			List<Item> shows = page.section().shows();
			for (int n = 0; n < shows.size(); n++) {
				slot(graphics, new ItemStack(shows.get(n)), x + n * (SLOT + 2), y);
			}
			y += shows.isEmpty() ? 0 : SHOWN;
		}
		for (String line : page.lines()) {
			graphics.text(this.font, line, x, y, INK, false);
			y += heightOf(line);
		}
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (event.button() == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
			GuideContents.Section section = entryAt(event.x(), event.y());
			if (section != null) {
				open(firstPage(section.id()) / 2);
				rustle();
				return true;
			}
			if (overMore(event.x(), event.y())) {
				turn(1);
				return true;
			}
			Move move = moveAt(event.x(), event.y());
			if (move != null) {
				attacksInView().picture().show(move.attack());
				this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0f));
				return true;
			}
			for (Spot spot : spots) {
				if (spot.holds(event.x(), event.y()) && openRecipe(spot.stack())) {
					rustle();
					return true;
				}
			}
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
		if (scrollY != 0) {
			turn(scrollY < 0 ? 1 : -1);
			return true;
		}
		return super.mouseScrolled(x, y, scrollX, scrollY);
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (event.key() == GLFW.GLFW_KEY_LEFT || event.key() == GLFW.GLFW_KEY_PAGE_UP) {
			turn(-1);
			return true;
		}
		if (event.key() == GLFW.GLFW_KEY_RIGHT || event.key() == GLFW.GLFW_KEY_PAGE_DOWN) {
			turn(1);
			return true;
		}
		if (this.minecraft.options.keyInventory.matches(event)) {
			this.onClose();
			return true;
		}
		return super.keyPressed(event);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
