package com.delversrealm.dungeon;

import com.delversrealm.dungeon.DungeonData.Dungeon;
import com.delversrealm.dungeon.DungeonLayout.Room;
import com.delversrealm.dungeon.RiddleProp.Act;
import com.delversrealm.dungeon.RiddleProp.Kind;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;

/**
 * Three doors that look the same, of which one may be opened: behind one is treasure, behind another are monsters, and
 * behind the last a guardian, who leaves the treasure to whoever beats him.
 */
final class FateDoors extends RiddleRoom {
	/** The house they are in: from here to the right, and from here forward (see {@link DungeonBuilder}). */
	static final int LEFT = -8;
	static final int FRONT = 2;

	enum Fate { GOOD, BAD, AWFUL }

	private final List<Fate> fates = new ArrayList<>(List.of(Fate.values()));

	FateDoors(ServerLevel level, Dungeon dungeon, Room room) {
		super(level, dungeon, room);
	}

	/** Lies between the two columns of that opening. */
	private static double middle(int door) {
		return LEFT + 2.5 + door * 5;
	}

	private BlockPos block(int right, int forward, int up) {
		return BlockPos.containing(at(right, forward)).above(up);
	}

	private void shut(int door, boolean shut) {
		for (int w = 0; w <= 1; w++) {
			for (int y = 0; y < 3; y++) {
				level.setBlock(block(LEFT + 2 + door * 5 + w, FRONT, y), (shut ? Blocks.BARRIER : Blocks.AIR).defaultBlockState(), Block.UPDATE_ALL);
			}
		}
	}

	@Override
	void arrange() {
		Collections.shuffle(fates, random);
		for (int i = 0; i < fates.size(); i++) {
			shut(i, true);
			stand(Kind.DOOR, 0, middle(i), FRONT);
		}
	}

	@Override
	Vec3 board() {
		return at(0.0, FRONT - 0.6).add(0.0, 3.7, 0.0);
	}

	@Override
	List<Component> words() {
		return List.of(Component.translatable("riddle.delversrealm.doors.how").withStyle(ChatFormatting.GRAY), Component.translatable("riddle.delversrealm.doors.what"));
	}

	private void open(int door) {
		props.get(door).act(Act.YES);
		shut(door, false);
	}

	@Override
	void touched(RiddleProp prop, ServerPlayer player) {
		int door = props.indexOf(prop);
		open(door);
		soundAt(prop, SoundEvents.IRON_DOOR_OPEN, 0.6f);
		after(25, () -> {
			Vec3 front = at(middle(door), FRONT - 2);
			switch (fates.get(door)) {
				case GOOD -> {
					treasure(door);
					tell("riddle.delversrealm.doors.good", ChatFormatting.GOLD);
					finish();
				}
				case BAD -> {
					tell("riddle.delversrealm.doors.bad", ChatFormatting.RED);
					fight(RiddleFight.Size.BAD, front, this::finish);
				}
				case AWFUL -> {
					tell("riddle.delversrealm.doors.awful", ChatFormatting.DARK_RED);
					sound(SoundEvents.WARDEN_ROAR, 0.8f);
					fight(RiddleFight.Size.AWFUL, front, () -> {
						treasure(door);
						finish();
					});
				}
			}
		});
	}

	/** The others open as well: there is nothing behind them any more. */
	private void finish() {
		for (int i = 0; i < props.size(); i++) {
			if (props.get(i).act() != Act.YES) {
				open(i);
			}
		}
		solve();
	}

	private void treasure(int door) {
		BlockPos pos = block(LEFT + 2 + door * 5, FRONT + 3, 0);
		BlockState chest = Blocks.CHEST.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, in.getOpposite());
		DungeonBuilder.container(level, pos, chest, "dungeon_fate", random.nextLong());
		level.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, 40, 0.6, 0.6, 0.6, 0.2);
	}

	@Override
	List<RiddleProp> solution() {
		return List.of(props.get(fates.indexOf(Fate.GOOD)));
	}

	/** For tests: what is behind each of them. */
	List<Fate> fates() {
		return fates;
	}
}
