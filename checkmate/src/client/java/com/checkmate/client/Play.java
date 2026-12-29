package com.checkmate.client;

import com.checkmate.Stage;
import com.checkmate.Terrain;
import com.mojang.math.Axis;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/**
 * The last moves of a game, through the eyes of who has White: queen takes rook; queen to g1, check, for nothing; rook takes queen, there is no
 * other move; and the knight goes to f2. It is mate: all around the king stand his own.
 */
final class Play extends Scene {
	/** How wide an upright picture is from top to bottom. */
	private static final float TALL = 88;
	static final float END = 10.2f;
	/** White has the black queen in the hand from then to then. */
	private static final double TAKES = 4.15;
	private static final double DROPS = 8.45;
	private static final double MATE = 6.6;
	private static final double SEAT = Terrain.GROUND - 0.1;

	private final Board board = new Board();
	private final Gamer me;
	private final Gamer steve;

	Play() {
		super(0, 0, END);
		String[] white = {"ra1", "rf1", "bd2", "nc3", "pa2", "pb2", "pc2", "pd3", "pg2", "ph2"};
		String[] black = {"bc8", "rf8", "kg8", "pa7", "pb6", "pd6", "pf7", "pg7", "ph7"};
		for (String one : white) {
			if (!one.equals("rf1")) {
				board.put(one.charAt(0), false, one.substring(1));
			}
		}
		for (String one : black) {
			board.put(one.charAt(0), true, one.substring(1));
		}
		// what has been taken stands beside the board: White has more of it
		board.put('p', true, aside(0.95, 1.32));
		board.put('p', true, aside(0.72, 1.42));
		board.put('n', true, aside(0.5, 1.3));
		board.put('b', true, aside(0.95, 1.52));
		board.put('p', false, aside(-0.9, -1.35));
		board.put('p', false, aside(-0.65, -1.45));
		board.put('n', false, aside(-0.9, -1.55));

		// queen takes rook
		board.put('q', false, "e4").hop(-0.3, 0.2, Board.square("e4").add(0, 0.1, 0), 0).hop(0.42, 0.24, Board.square("a8"), 0.22);
		board.put('r', true, "a8").hop(0.6, 0.42, aside(0.25, 1.42), 0.3);
		// queen to g1
		Board.Man queen = board.put('q', true, "c5").hop(1.85, 0.12, Board.square("c5").add(0, 0.12, 0), 0).hop(2.35, 0.34, Board.square("g1"), 0.2);
		// rook takes queen, and into the hand with her
		board.put('r', false, "f1").hop(3.5, 0.1, Board.square("f1").add(0, 0.1, 0), 0).hop(3.86, 0.16, Board.square("g1"), 0.06);
		queen.hop(3.96, 0.2, new Vec3(0.75, 0.42, -0.5), 0.1).until(TAKES);
		// the knight
		Board.Man knight = board.put('n', true, "h3").hop(5.7, 0.62, Board.square("f2").add(0.02, 0.52, 0), 0.05).slam(MATE - 0.11, 0.11, Board.square("f2"));
		board.bang(MATE);
		board.put('k', false, "h1").falls(8.05);
		// and she falls out of it
		board.put('q', true, new Vec3(1.45, -0.35, -0.85)).from(DROPS + 0.15).falls(DROPS).slam(DROPS + 0.15, 0.14, new Vec3(1.3, -Board.HIGH, -1.1)).hop(DROPS + 0.29, 0.2, new Vec3(1.1, -Board.HIGH, -1.35), 0.07);

		me = new Gamer(-0.5, END, Stage.X + 1.4, Stage.Z, 90, 34, 21).sit(SEAT)
				.look(-0.45, 0.3, at("e4")).look(0.08, 0.3, at("a8")).spam(0.4, 0.44, 1)
				// well?
				.look(0.98, 0.34, face()).spam(1.12, 1.75, 5.6)
				.look(1.72, 0.3, at("c5")).track(2.4, 2.72, queen::at)
				// for nothing?
				.look(2.94, 0.24, face()).look(3.26, 0.2, at("f1")).spam(3.48, 3.52, 1).look(3.56, 0.2, at("g1")).spam(3.84, 3.88, 1)
				.look(4.28, 0.3, face())
				.look(4.72, 0.13, up(0.35)).look(4.88, 0.13, up(-0.3)).look(5.04, 0.13, up(0.3)).look(5.2, 0.13, up(-0.25)).look(5.36, 0.14, face())
				.look(5.66, 0.3, at("h3")).track(6.0, 6.55, knight::at)
				// there, there, there
				.look(7.0, 0.22, at("h1")).look(7.3, 0.13, at("h2")).look(7.5, 0.13, at("g2")).look(7.7, 0.13, at("g1")).look(7.9, 0.16, at("h1"))
				.look(8.8, 0.85, face()).fidget(0, 6.5).fidget(9.5, END);
		steve = new Gamer(-0.5, END, Stage.X - 1.4, Stage.Z, -90, 34, 5).sit(SEAT)
				.look(0.1, 0.4, at("a8")).look(1.45, 0.35, at("c5")).spam(1.84, 1.88, 1).look(1.98, 0.32, at("g1")).spam(2.33, 2.37, 1)
				.look(3.98, 0.3, at("g1"))
				.look(5.1, 0.5, at("h3")).spam(5.68, 5.72, 1).look(5.85, 0.45, at("f2")).spam(MATE - 0.15, MATE - 0.1, 1)
				// he has seen it long ago
				.look(9.0, 0.75, Stage.X + 1.4, SEAT + 1.62, Stage.Z);
	}

	private static Vec3 aside(double x, double z) {
		return new Vec3(x, -0.0625, z);
	}

	private static Vec3 at(String square) {
		return Board.square(square, 0.12);
	}

	private static Vec3 up(double much) {
		return face().add(0, much, 0);
	}

	private static Vec3 face() {
		return new Vec3(Stage.X - 1.4, SEAT + 1.6, Stage.Z);
	}

	@Override
	Gamer.Now eyes(float t) {
		return me.at(t);
	}

	@Override
	Hand.Thing thing(float t) {
		return t < TAKES || t >= DROPS + 0.25 ? null : (poses, nodes, light) -> {
			// look what I have; and in the end there is nothing left to hold it for
			float shows = Shot.smooth(4.3f, 4.5f, t) - Shot.smooth(5.5f, 5.75f, t);
			double slips = Math.max(0, t - DROPS);
			// on an upright screen the hand is further in, and would hide who is to see it
			var window = Minecraft.getInstance().getWindow();
			poses.translate(-0.05f + shows * (window.getHeight() > window.getWidth() ? 0.17f : -0.12f), -0.06f + shows * (0.2f + 0.05f * (float) Math.sin(t * 31)) - (float) (16 * slips * slips), 0);
			poses.mulPose(Axis.ZP.rotationDegrees(shows * (float) Math.sin(t * 25) * 17));
			poses.mulPose(Axis.XP.rotationDegrees(-8));
			poses.mulPose(Axis.ZP.rotationDegrees(-6));
			Pieces.draw('q', true, poses, nodes, light);
		};
	}

	@Override
	void screen(float t, GuiGraphicsExtractor graphics) {
		List<ItemStack> hotbar = new ArrayList<>(List.of(ItemStack.EMPTY, new ItemStack(Items.IRON_PICKAXE), new ItemStack(Items.TORCH, 24), new ItemStack(Items.BREAD, 6)));
		while (hotbar.size() < 9) {
			hotbar.add(ItemStack.EMPTY);
		}
		Hud.draw(graphics, hotbar, 0, 2, 20, 20, 0.36, true);
	}

	@Override
	Shot shot(float t, boolean upright) {
		Gamer.Now now = me.at(t);
		double ago = t - MATE;
		double jolt = ago < 0 || ago > 1 ? 0 : 1.6 * Math.exp(-ago * 9);
		// closer and closer to the one who knew
		float closer = 1 - 0.55f * Shot.smooth(9.45f, END, t);
		return new Shot(now.eyes(), now.yaw() + (float) (Math.sin(t * 71) * jolt), now.pitch() + (float) (Math.sin(t * 83 + 1) * jolt), (float) (Math.sin(t * 65) * jolt * 0.6), (upright ? TALL : 70) * closer);
	}

	@Override
	void play(List<Role> cast) {
		cast.add(board);
		cast.add(new Friend(Friend.STEVE, steve, t -> ItemStack.EMPTY).sits());
	}

	@Override
	long day(float t) {
		return 2600;
	}
}
