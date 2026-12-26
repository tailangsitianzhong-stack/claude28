package com.delversrealm.dungeon;

import com.delversrealm.block.DungeonTrapBlock;
import com.delversrealm.dungeon.DungeonData.Dungeon;
import com.delversrealm.dungeon.DungeonLayout.Room;
import com.delversrealm.dungeon.RiddleProp.Act;
import com.delversrealm.dungeon.RiddleProp.Kind;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * A room of a dungeon of the Abyssal Kingdom with something to be found out. Whoever gets it wrong is burnt or attacked,
 * and then it begins again with another answer.
 */
abstract class RiddleRoom {
	private static final float BURNS = 6.0f;

	final ServerLevel level;
	final Dungeon dungeon;
	final Room room;
	final int tier;
	final Random random;
	final AABB inside;
	/** The way one comes in; "forward" in all of this. */
	final Direction in;
	final Vec3 centre;
	final List<RiddleProp> props = new ArrayList<>();
	private RiddleProp board;
	private boolean solved;
	@Nullable
	private DungeonFight fight;
	private Runnable won;
	/** Ticks until {@link #then}. */
	private int wait;
	private Runnable then;

	RiddleRoom(ServerLevel level, Dungeon dungeon, Room room) {
		this.level = level;
		this.dungeon = dungeon;
		this.room = room;
		this.tier = dungeon.layout().riddleTier(room);
		this.random = new Random(level.getRandom().nextLong());
		this.inside = room.inside(dungeon.origin());
		this.in = room.fromParent();
		this.centre = Vec3.atBottomCenterOf(dungeon.origin().offset(room.floor()));
	}

	static RiddleRoom of(ServerLevel level, Dungeon dungeon, Room room) {
		RiddleRoom riddle = switch (dungeon.layout().riddle(room)) {
			case TRUE_ONE -> new TrueStatue(level, dungeon, room);
			case ORDER -> new ButtonOrder(level, dungeon, room);
			case DOORS -> new FateDoors(level, dungeon, room);
			case LAMPS -> new LampRing(level, dungeon, room);
		};
		// what a restart in the middle of a fight has left
		level.getEntitiesOfClass(Mob.class, riddle.inside.inflate(3.0), m -> m.entityTags().contains(DungeonFight.TAG)).forEach(Entity::discard);
		DungeonBuilder.door(level, dungeon.origin(), room, room.fromParent().getOpposite(), false);
		riddle.begin();
		return riddle;
	}

	// ---------------------------------------------------------------- what the riddles say

	/** Puts everything there, with a new answer. */
	abstract void arrange();

	/** What is written in the room. */
	abstract List<Component> words();

	/** One of the things was touched while the room listens. */
	abstract void touched(RiddleProp prop, ServerPlayer player);

	/** Every few ticks while there is no fight and nothing is being waited for. */
	void step() {}

	/** What is to be touched next. */
	abstract List<RiddleProp> solution();

	// ---------------------------------------------------------------- running

	/** From the start. */
	final void begin() {
		props.forEach(Entity::discard);
		props.clear();
		arrange();
		for (RiddleProp prop : props) {
			level.sendParticles(ParticleTypes.SOUL, prop.getX(), prop.getY() + prop.getBbHeight() / 2.0, prop.getZ(), 6, 0.3, 0.5, 0.3, 0.02);
		}
		rewrite();
	}

	final void rewrite() {
		if (board == null || board.isRemoved()) {
			board = RiddleProp.stand(this, Kind.BOARD, 0, board(), 0.0f);
		}
		MutableComponent text = Component.translatable("riddle.delversrealm." + dungeon.layout().riddle(room).name().toLowerCase(java.util.Locale.ROOT) + ".title")
				.withStyle(ChatFormatting.GOLD);
		(solved ? List.<Component>of(Component.translatable("riddle.delversrealm.solved").withStyle(ChatFormatting.AQUA)) : words())
				.forEach(line -> text.append("\n").append(line.copy().withStyle(style -> style.getColor() == null ? style.withColor(ChatFormatting.WHITE) : style)));
		board.write(text);
	}

	final Component written() {
		return board.text();
	}

	/** Where it is written: before the far wall, above the heads of the statues and the door, so that it stays in sight from close by. */
	Vec3 board() {
		return at(0.0, 8.0).add(0.0, 3.5, 0.0);
	}

	final List<ServerPlayer> players() {
		return level.getPlayers(p -> p.isAlive() && !p.isSpectator() && inside.contains(p.position()));
	}

	final boolean isSolved() {
		return solved;
	}

	final boolean isFighting() {
		return fight != null;
	}

	boolean listens() {
		return !solved && fight == null && wait <= 0;
	}

	final void touch(RiddleProp prop, ServerPlayer player) {
		if (listens() && props.contains(prop) && inside.contains(player.position())) {
			touched(prop, player);
		}
	}

	final void tick() {
		if (fight != null) {
			switch (fight.tick()) {
				case RUNNING -> {}
				case WON -> {
					endFight();
					won.run();
				}
				case ABANDONED -> {
					endFight();
					begin();
				}
			}
		} else if (wait > 0) {
			wait -= DungeonFight.INTERVAL;
			if (wait <= 0) {
				then.run();
			}
		} else {
			step();
		}
	}

	private void endFight() {
		fight.stop();
		fight = null;
		DungeonBuilder.door(level, dungeon.origin(), room, in.getOpposite(), false);
	}

	/** Nobody is here any more. */
	final void close() {
		if (fight != null) {
			endFight();
		}
		props.forEach(Entity::discard);
		if (board != null) {
			board.discard();
		}
	}

	/** Does that in so many ticks and listens to nobody until then. */
	final void after(int ticks, Runnable what) {
		wait = ticks;
		then = what;
	}

	final void solve() {
		solved = true;
		wait = 0;
		rewrite();
		sound(SoundEvents.BEACON_ACTIVATE, 1.4f);
	}

	/** That was wrong: a moment to see it, and then they are burnt or attacked. */
	final void fail(RiddleProp prop) {
		prop.act(Act.NO);
		sound(SoundEvents.WITHER_HURT, 0.6f);
		tell("riddle.delversrealm.wrong", ChatFormatting.RED);
		after(25, () -> {
			if (random.nextBoolean()) {
				for (ServerPlayer player : players()) {
					DungeonTrapBlock.strike(level, player, DungeonTrapBlock.trapDamage(level), BURNS);
					level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, player.getX(), player.getY() + 0.3, player.getZ(), 40, 0.4, 0.6, 0.4, 0.05);
				}
				sound(SoundEvents.FIRECHARGE_USE, 0.7f);
				after(30, this::begin);
			} else {
				fight(RiddleFight.Size.WARNING, null, this::begin);
			}
		});
	}

	final void fight(RiddleFight.Size size, @Nullable Vec3 from, Runnable won) {
		List<ServerPlayer> players = players();
		if (players.isEmpty()) {
			begin();
			return;
		}
		this.won = won;
		fight = new RiddleFight(level, dungeon, room, players, size, tier, from);
		DungeonBuilder.door(level, dungeon.origin(), room, in.getOpposite(), true);
	}

	// ---------------------------------------------------------------- places, sounds

	/** So many steps to the right and forward of the middle, as seen by whoever comes in. */
	final Vec3 at(double right, double forward) {
		Direction side = in.getClockWise();
		return centre.add(side.getStepX() * right + in.getStepX() * forward, 0.0, side.getStepZ() * right + in.getStepZ() * forward);
	}

	/** One that looks towards the way in. */
	final RiddleProp stand(Kind kind, int look, double right, double forward) {
		RiddleProp prop = RiddleProp.stand(this, kind, look, at(right, forward), in.getOpposite().toYRot());
		props.add(prop);
		return prop;
	}

	final void sound(SoundEvent sound, float pitch) {
		level.playSound(null, centre.x, centre.y + 1.0, centre.z, sound, SoundSource.BLOCKS, 1.4f, pitch);
	}

	final void soundAt(RiddleProp prop, SoundEvent sound, float pitch) {
		level.playSound(null, prop.getX(), prop.getY() + 1.0, prop.getZ(), sound, SoundSource.BLOCKS, 1.2f, pitch);
	}

	final void tell(String key, ChatFormatting colour) {
		players().forEach(player -> player.sendSystemMessage(Component.translatable(key).withStyle(colour), true));
	}
}
