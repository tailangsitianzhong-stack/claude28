package com.dreamhouse.client;

import com.dreamhouse.Terrain;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.VegetationBlock;

/** All of it, through the eyes of the one who goes to dig. */
final class Play extends Scene {
	/** How wide an upright picture is from top to bottom; from side to side it is far less than on a wide one. */
	private static final float TALL = 86;
	static final float DARK = 8.5f;
	private final Gamer me;
	private final Gamer friend;

	Play() {
		super(0, 0, DARK);
		// out at the field, face to face; both hit the button as fast as they can
		me = new Gamer(-0.5, DARK, 27.6, -2.1, 91, 4, 21).slot(-1, 4)
				.spam(-0.22, 2.1, 5.8).sneak(0.92, 1.1, 1.26, 1.43, 1.6, 1.78)
				// takes the pickaxe and off to the cave
				.slot(2.24, 0).look(2.34, 0.3, 32, 104.2, 3.5).look(2.56, 0.32, 36, 104.4, -5.1)
				.go(2.46, 3.62, 1, 0)
				// one more time
				.look(3.5, 0.42, 25.9, 104.1, -2.7).spam(3.94, 5.06, 5.4).sneak(4.46, 4.64, 4.8, 4.97)
				.look(5.16, 0.27, 33, 104, -9).look(5.38, 0.28, 37, 104.3, -5)
				.go(5.3, DARK, 1, 0).sprint(5.45, DARK)
				.look(6.12, 0.35, 39.8, 104.3, -2.4).look(6.62, 0.38, 41, 104.2, 1.5).look(7.15, 0.4, 42, 104, 7).look(7.8, 0.4, 43.4, 103.9, 11)
				.watch(0.15, 2.2, 24.1, 104.4, -1.9).watch(4.2, 5.05, 25.9, 104.1, -2.7)
				.fidget(0, DARK);
		friend = new Gamer(-0.5, DARK, 24.1, -1.9, -92, 0, 5)
				.spam(-0.4, 2.3, 5.4).sneak(0.42, 0.6, 0.76, 0.92, 1.8, 1.97, 2.12, 2.28)
				.go(2.7, 3.2, 1, 0).jump(3.3, 3.95, 4.7).spam(2.8, 3.3, 5).spam(3.7, 5.5, 5.2)
				.look(6, 0.35, 15, 104, 3).go(6.2, DARK, 1, 0).sprint(6.4, DARK);
		friend.watch(0.1, 5.8, me);
	}

	private static ItemStack of(ItemLike what, int many) {
		return new ItemStack(what.asItem(), many);
	}

	private static List<ItemStack> hotbar(ItemStack... what) {
		List<ItemStack> all = new ArrayList<>(List.of(what));
		while (all.size() < 9) {
			all.add(ItemStack.EMPTY);
		}
		return all;
	}

	private List<ItemStack> out;

	/** What one carries. */
	private List<ItemStack> hotbar(float t) {
		if (out == null) {
			out = hotbar(of(Items.IRON_PICKAXE, 1), of(Items.STONE_SHOVEL, 1), of(Items.TORCH, 24), of(Items.BREAD, 6));
		}
		return out;
	}

	@Override
	Gamer.Now eyes(float t) {
		return me.at(t);
	}

	@Override
	List<ItemStack> carries(float t) {
		return hotbar(t);
	}

	@Override
	void screen(float t, GuiGraphicsExtractor graphics) {
		int black = (int) (255 * Shot.smooth(DARK - 0.5f, DARK - 0.12f, t));
		if (black > 0) {
			graphics.fill(0, 0, graphics.guiWidth(), graphics.guiHeight(), black << 24);
		}
		Hud.draw(graphics, hotbar(t), me.at(t).slot() % 16, 2, 20, 19, 0.36);
	}

	@Override
	Shot shot(float t, boolean upright) {
		Gamer.Now now = me.at(t);
		return new Shot(now.eyes(), now.yaw(), now.pitch(), 0, (upright ? TALL : 70) * now.lens());
	}

	@Override
	void play(List<Role> cast) {
		cue(0, () -> {
			// what grows right in the way into the cave would fill the picture
			for (BlockPos pos : BlockPos.betweenClosed(36, Terrain.GROUND, -5, 41, Terrain.GROUND + 1, 1)) {
				if (Terrain.state(pos.getX(), pos.getY(), pos.getZ()).getBlock() instanceof VegetationBlock) {
					Changes.set(pos.immutable(), Blocks.AIR.defaultBlockState(), false);
				}
			}
		});
		ItemStack planks = of(Items.OAK_PLANKS, 40);
		cast.add(new Friend(friend, t -> planks));
	}

	@Override
	long day(float t) {
		return 1500;
	}
}
