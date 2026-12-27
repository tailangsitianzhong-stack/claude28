package com.delversrealm.dungeon;

import com.delversrealm.ally.Allies;
import com.delversrealm.block.CrystalGateBlock;
import com.delversrealm.block.ModBlocks;
import com.delversrealm.dungeon.DungeonData.Dungeon;
import com.delversrealm.dungeon.DungeonLayout.Room;
import com.delversrealm.dungeon.DungeonLayout.Type;
import com.delversrealm.enemy.VoidGiant;
import com.delversrealm.enemy.VoidKing;
import com.delversrealm.enemy.VoidLord;
import com.delversrealm.enemy.VoidMark;
import com.delversrealm.enemy.VoidTitan;
import com.delversrealm.item.ModItems;
import com.delversrealm.item.SealedKey;
import com.delversrealm.network.ShakePayload;
import com.delversrealm.sound.ModSounds;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * What the king of the abyss sat on: when he is beaten a sealed gate rises in the middle of his hall. The Key of the Sealed Throne
 * opens it, and behind it lies the {@link Hollow}. There is one for each dungeon opened at a castle.
 * <p>Whoever comes in first begins the fight; the gate lets others follow for a few seconds and then nobody. When all have fallen,
 * or have gone home, everything in there is as it was.
 */
final class SealedThrone {
	/** What a {@link Dungeon} remembers of it: nobody has opened the gate; it is being built; it is there; its floor is not whole. */
	static final int SHUT = 0;
	static final int BUILDING = 1;
	static final int READY = 2;
	static final int BROKEN = 3;

	/** How it goes on in there: whoever is late comes in, he looks out of his pit and is fought, he breaks the floor, all fall, there he stands on his feet, and what comes out of him in the end is fought where the dark leaves room. */
	enum Stage { EMPTY, GATHERING, CHAMBER, COLLAPSE, FALL, TITAN, LORD, CAVERN }

	private static final int GATHERING = 100;
	/** How long everybody waits before the first of them stirs. */
	private static final int STILL = 30;
	/** The three blows that break the floor, and from the last of them on how long it takes to be gone. */
	private static final List<Integer> BLOWS = List.of(28, 48, 68);
	private static final int GONE = 26;
	/** Nobody falls longer than that. */
	private static final int LONGEST_FALL = 240;
	/** The part of all their health that a fall into the pit costs, and how fast it throws them up again. */
	private static final float PIT_COSTS = 0.4f;
	private static final double THROWN = 1.05;
	/** So far one falls below the ground of the cavern. */
	private static final double DEEP = 9.0;
	/** So long the dark takes to close in, drawing all with it, and then he comes. */
	private static final int DARK = 50;
	/** Ticks after the king of the abyss is gone. */
	private static final int RISES_AFTER = 60;

	private static final Map<Integer, SealedThrone> ALL = new HashMap<>();

	private final ServerLevel level;
	private final Dungeon dungeon;
	private final Hollow hollow;
	private Hollow.Work work;
	private SealedGate gate;
	private int waits;
	private int cleared;
	private Stage stage = Stage.EMPTY;
	private int time;
	private VoidGiant giant;
	private VoidTitan titan;
	private VoidLord lord;
	private VoidMark dark;
	private final ServerBossEvent bar = new ServerBossEvent(UUID.randomUUID(), Component.empty(), BossEvent.BossBarColor.PURPLE, BossEvent.BossBarOverlay.NOTCHED_6);
	/** Who has come in since it was last empty. */
	private final Set<UUID> came = new HashSet<>();
	private final Set<UUID> landed = new HashSet<>();
	/** Whether he has been beaten and what he leaves handed out. */
	private boolean won;

	private SealedThrone(ServerLevel level, Dungeon dungeon) {
		this.level = level;
		this.dungeon = dungeon;
		this.hollow = new Hollow(level, dungeon.origin());
	}

	static void init() {
		PayloadTypeRegistry.clientboundPlay().register(ShakePayload.TYPE, ShakePayload.CODEC);
		// whatever makes one fall behind the gate, the fall itself hurts nobody
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> !source.is(DamageTypeTags.IS_FALL) || entity.level().dimension() != Dungeons.DUNGEON
				|| ALL.values().stream().noneMatch(throne -> throne.hollow.bounds().contains(entity.position())));
	}

	static void forget() {
		ALL.clear();
	}

	static SealedThrone of(ServerLevel level, Dungeon dungeon) {
		return ALL.computeIfAbsent(dungeon.id, id -> new SealedThrone(level, dungeon));
	}

	Hollow hollow() {
		return hollow;
	}

	Stage stage() {
		return stage;
	}

	// ---------------------------------------------------------------- the gate

	/** The room it stands in: the hall of the king, or the only one there is if a key has opened just the way to it. */
	private Room room() {
		return dungeon.direct ? dungeon.layout().entrance() : dungeon.layout().last();
	}

	/** Below the middle of the gate. */
	BlockPos place() {
		Room room = room();
		BlockPos middle = dungeon.origin().offset(room.floor());
		return room.type() == Type.ENTRANCE ? middle.relative(room.fromParent(), room.reach(room.fromParent()) - 2) : middle;
	}

	/** Where it looks. */
	Direction facing() {
		return room().fromParent().getOpposite();
	}

	/** Every tick while the dungeon is open. */
	static void tick(ServerLevel level, DungeonData data, Dungeon dungeon) {
		if (dungeon.castle && (dungeon.direct || dungeon.completed)) {
			of(level, dungeon).tick(data);
		}
	}

	private void tick(DungeonData data) {
		gate();
		if (dungeon.hollow == BUILDING) {
			work = work == null ? hollow.new Work() : work;
			if (work.step()) {
				work = null;
				remember(data, READY);
			}
		} else if (dungeon.hollow >= READY) {
			fight(data);
		}
	}

	private void remember(DungeonData data, int state) {
		if (dungeon.hollow != state) {
			dungeon.hollow = state;
			data.setDirty();
		}
	}

	private void gate() {
		if (waits++ < RISES_AFTER && dungeon.hollow == SHUT) {
			return;
		}
		Vec3 at = Vec3.atBottomCenterOf(place());
		if (gate == null || gate.isRemoved()) {
			if (level.getGameTime() % 10 != 0 || level.getNearestPlayer(at.x, at.y, at.z, 40.0, false) == null) {
				return;
			}
			gate = SealedGate.raise(level, this, at, facing());
			if (dungeon.hollow == SHUT) {
				play(at, "sealed_gate.rise", 2.0f);
				level.getPlayers(p -> p.position().closerThan(at, 24.0)).forEach(p -> tell(p, "rises", ChatFormatting.LIGHT_PURPLE));
			}
		}
		int age = gate.tickCount;
		if (dungeon.hollow == SHUT) {
			if (age < SealedGate.RISES) {
				rise(at, age);
			} else if (age == SealedGate.RISES) {
				panels(Blocks.BARRIER.defaultBlockState(), Blocks.BARRIER.defaultBlockState());
				play(at, "sealed_gate.stand", 2.0f);
				shake(at, 24.0, 1.4f, 12);
			}
			return;
		}
		if (gate.state() == SealedGate.State.SHUT) { // of a key at the altar, or after a restart
			panels(Blocks.BARRIER.defaultBlockState(), Blocks.BARRIER.defaultBlockState());
			gate.state(SealedGate.State.UNLOCKING);
		}
		if (gate.state() == SealedGate.State.UNLOCKING && dungeon.hollow >= READY && gate.ticks(0.0f) >= SealedGate.UNLOCKS) {
			gate.state(SealedGate.State.OPEN);
			play(at, "sealed_gate.open", 2.0f);
			shake(at, 24.0, 1.2f, 20);
		}
		if (gate.state() == SealedGate.State.OPEN && gate.ticks(0.0f) >= SealedGate.OPENS && !level.getBlockState(place().above()).is(ModBlocks.DUNGEON_GATE)) {
			panels(Blocks.BARRIER.defaultBlockState(), ModBlocks.DUNGEON_GATE.defaultBlockState().setValue(CrystalGateBlock.AXIS, facing().getClockWise().getAxis()));
		}
	}

	private void rise(Vec3 at, int age) {
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(3.2, 3.0, 3.2))) {
			Vec3 way = e.position().subtract(at).multiply(1.0, 0.0, 1.0);
			way = way.lengthSqr() < 0.01 ? Vec3.atLowerCornerOf(facing().getUnitVec3i()) : way.normalize();
			e.push(way.x * 0.12, 0.03, way.z * 0.12);
			e.hurtMarked = true;
		}
		if (age % 4 == 0) {
			level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, at.x, at.y + 0.2, at.z, 5, 1.8, 0.1, 1.8, 0.02);
			level.sendParticles(ParticleTypes.PORTAL, at.x, at.y + 1.0, at.z, 20, 1.6, 0.8, 1.6, 0.4);
		}
		if (age % 10 == 0) {
			shake(at, 24.0, 0.5f, 14);
		}
	}

	/** Fills the plane of the gate: its frame, and the opening of three by five in it. */
	private void panels(BlockState frame, BlockState opening) {
		Direction along = facing().getClockWise();
		for (int w = -2; w <= 2; w++) {
			for (int y = 0; y < 7; y++) {
				level.setBlock(place().relative(along, w).above(y), Math.abs(w) <= 1 && y < 5 ? opening : frame, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS);
			}
		}
	}

	/** Somebody has touched the gate, with that in their hand. */
	void touched(ServerPlayer player, ItemStack with) {
		if (dungeon.hollow != SHUT) {
			return;
		}
		if (!SealedKey.is(with)) {
			tell(player, "needs_key", ChatFormatting.LIGHT_PURPLE);
			play(gate.position(), "sealed_gate.locked", 1.0f);
			return;
		}
		level.getPlayers(p -> dungeon.players.contains(p.getUUID())).forEach(SealedKey::learn);
		remember(DungeonData.get(level.getServer()), BUILDING);
		gate.state(SealedGate.State.UNLOCKING);
		play(gate.position(), "sealed_gate.unlock", 2.0f);
		shake(gate.position(), 24.0, 0.8f, SealedGate.UNLOCKS);
		level.getPlayers(p -> dungeon.players.contains(p.getUUID())).forEach(p -> tell(p, "unlocked", ChatFormatting.LIGHT_PURPLE));
	}

	/** Whether that block of a dungeon gate is one of the sealed gate. */
	static boolean isGate(ServerLevel level, Dungeon dungeon, BlockPos entry) {
		return dungeon.castle && dungeon.hollow >= READY && of(level, dungeon).place().closerThan(entry, 7.0);
	}

	/** Where it leads; nowhere while others fight there. */
	static @Nullable TeleportTransition destination(ServerLevel level, Dungeon dungeon, Entity entity) {
		SealedThrone throne = of(level, dungeon);
		if (throne.stage.ordinal() > Stage.GATHERING.ordinal() || dungeon.hollow != READY || Allies.is(entity) && throne.stage == Stage.EMPTY) {
			if (entity instanceof ServerPlayer player) {
				tell(player, "fighting", ChatFormatting.GRAY);
			}
			return null;
		}
		return new TeleportTransition(level, throne.hollow.arrival(), Vec3.ZERO, 0.0f, 0.0f, TeleportTransition.PLAY_PORTAL_SOUND.then(e -> {
			if (e instanceof ServerPlayer player) { // only from one dimension to another do they come along by themselves
				Allies.bring(player, level, level);
			}
		}));
	}

	// ---------------------------------------------------------------- behind it

	private void stage(Stage next) {
		stage = next;
		time = 0;
	}

	private void fight(DungeonData data) {
		AABB inside = hollow.bounds();
		List<ServerPlayer> players = level.getPlayers(p -> inside.contains(p.position()));
		List.copyOf(bar.getPlayers()).stream().filter(p -> !players.contains(p)).forEach(bar::removePlayer);
		List<ServerPlayer> alive = players.stream().filter(p -> p.isAlive() && !p.isSpectator()).toList();
		if (alive.isEmpty()) {
			if (stage != Stage.EMPTY || dungeon.hollow == BROKEN) {
				reset(data);
			}
			return;
		}
		for (ServerPlayer player : alive) {
			if (came.add(player.getUUID())) {
				if (stage == Stage.EMPTY && dungeon.hollow == BROKEN) { // the game was closed in the middle of it
					reset(data);
					came.add(player.getUUID());
				}
				if (stage == Stage.EMPTY || !hollow.inChamber(player.position()) && stage.ordinal() < Stage.COLLAPSE.ordinal()) {
					Vec3 at = hollow.arrival();
					player.teleportTo(level, at.x, at.y, at.z, Set.of(), 0.0f, 0.0f, true);
				}
				DungeonRun.refresh(player, dungeon);
			}
		}
		if (stage == Stage.EMPTY) {
			stage(Stage.GATHERING);
			hollow.mend(); // rocks may lie there if the game was closed in the middle of it
			alive.forEach(p -> tell(p, "stirs", ChatFormatting.LIGHT_PURPLE));
		}
		time++;
		switch (stage) {
			case GATHERING -> {
				if (time >= GATHERING) {
					stage(Stage.CHAMBER);
				}
			}
			case CHAMBER -> chamber(alive);
			case COLLAPSE -> collapse(data, alive);
			case FALL -> fall(alive);
			case TITAN -> titan(alive);
			case LORD -> lord(alive);
			case CAVERN -> {
				if (time == 60) {
					hollow.openWayHome();
					alive.forEach(p -> tell(p, "asleep", ChatFormatting.GRAY));
				}
			}
			default -> {}
		}
		if (stage.ordinal() < Stage.COLLAPSE.ordinal()) {
			outOfThePit();
		} else if (stage.ordinal() >= Stage.TITAN.ordinal()) {
			hollow.heal();
			outOfTheHoles();
		}
	}

	/** He is fought where he looks out of the pit. */
	private void chamber(List<ServerPlayer> players) {
		if (time < STILL) {
			return;
		}
		if (time == STILL) {
			giant = VoidGiant.wake(level, hollow, tougher(players));
			bar.setName(Component.translatable("dungeon.delversrealm.sealed.bar1", giant.getDisplayName()));
		}
		bar.setProgress(Math.clamp(giant.getHealth() / giant.getMaxHealth(), 0.0f, 1.0f));
		bar.setColor(giant.isAngry() ? BossEvent.BossBarColor.RED : BossEvent.BossBarColor.PURPLE);
		if (!giant.isEmerging()) {
			players.forEach(bar::addPlayer);
			players.forEach(p -> Bestiary.meet(p, Bestiary.Entry.VOID_GIANT));
		}
		if (!giant.isAlive() || giant.isRemoved() || giant.isSpent() && !giant.busy()) {
			if (giant.isAlive() && !giant.isRemoved()) {
				giant.collapse();
			}
			bar.removeAllPlayers();
			players.forEach(p -> Bestiary.beat(p, Bestiary.Entry.VOID_GIANT));
			stage(Stage.COLLAPSE);
		}
	}

	/** The more there are the more he can take. */
	private double tougher(List<ServerPlayer> players) {
		return 1.0 + 0.5 * (players.size() - 1) + 0.1 * Allies.in(level, hollow.bounds(), ally -> true).size();
	}

	/** He has come down with them, as strong as ever. */
	private void titan(List<ServerPlayer> players) {
		if (time < STILL) {
			return;
		}
		if (time == STILL) {
			titan = VoidTitan.wake(level, hollow, tougher(players));
			bar.setName(Component.translatable("dungeon.delversrealm.sealed.bar2", titan.getDisplayName()));
		}
		bar.setProgress(Math.clamp(titan.getHealth() / titan.getMaxHealth(), 0.0f, 1.0f));
		bar.setColor(titan.isAngry() ? BossEvent.BossBarColor.RED : BossEvent.BossBarColor.PURPLE);
		if (!titan.isAlive() || titan.isRemoved()) {
			bar.removeAllPlayers();
			players.forEach(p -> Bestiary.beat(p, Bestiary.Entry.VOID_TITAN));
			hollow.healSoon();
			stage(Stage.LORD);
		} else if (!titan.isRising()) {
			players.forEach(bar::addPlayer);
			players.forEach(p -> Bestiary.meet(p, Bestiary.Entry.VOID_TITAN));
		}
	}

	/** What was inside of him, hardly larger than they are. */
	private void lord(List<ServerPlayer> players) {
		Vec3 middle = hollow.point(0.0, 0.0, 0.0);
		if (time == 1) {
			dark = VoidMark.wall(level, middle, Hollow.NARROW, DARK - 10);
			play(middle, "hollow.closes", 6.0f);
			players.forEach(p -> tell(p, "closes", ChatFormatting.LIGHT_PURPLE));
		}
		if (time <= DARK) {
			Vec3 from = titan.position().add(0.0, 23.0, -3.5);
			Vec3 at = from.lerp(VoidLord.comes(hollow).add(0.0, 3.0, 0.0), (double) time / DARK);
			VoidKing.spray(level, ParticleTypes.REVERSE_PORTAL, at.x, at.y, at.z, 30, 0.4, 0.4, 0.4, 0.1);
			VoidKing.spray(level, ParticleTypes.END_ROD, at.x, at.y, at.z, 4, 0.2, 0.2, 0.2, 0.02);
			drawIn(middle);
			if (time == DARK) {
				hollow.wall(true);
				lord = VoidLord.wake(level, hollow, tougher(players));
				bar.setName(Component.translatable("dungeon.delversrealm.sealed.bar3", lord.getDisplayName()));
			}
			return;
		}
		backInside(middle);
		// he begins with what the titan has kept
		bar.setProgress(Math.clamp(lord.getHealth() / lord.getMaxHealth() * VoidTitan.KEEPS, 0.0f, 1.0f));
		bar.setColor(lord.isAngry() ? BossEvent.BossBarColor.RED : BossEvent.BossBarColor.PURPLE);
		if (lord.isDeadOrDying()) {
			win();
		}
		if (lord.isRemoved()) {
			stage(Stage.CAVERN);
		} else if (!lord.isAlive()) {
			bar.removeAllPlayers();
			lightAgain();
		} else if (!lord.isEmerging()) {
			players.forEach(bar::addPlayer);
			players.forEach(p -> Bestiary.meet(p, Bestiary.Entry.VOID_LORD));
		}
	}

	/**
	 * The moment he falls, so that nothing that happens afterwards can take it away: everybody who fought and is still in the
	 * game gets the key he leaves, the fallen as well.
	 */
	private void win() {
		if (won) {
			return;
		}
		won = true;
		for (UUID who : came) {
			ServerPlayer player = level.getServer().getPlayerList().getPlayer(who);
			if (player == null) {
				continue;
			}
			Bestiary.meet(player, Bestiary.Entry.VOID_LORD);
			Bestiary.beat(player, Bestiary.Entry.VOID_LORD);
			if (!player.getInventory().contains(stack -> stack.is(ModItems.THOUSAND_EYE_KEY))) {
				ItemStack key = new ItemStack(ModItems.THOUSAND_EYE_KEY);
				if (!player.getInventory().add(key)) {
					player.drop(key, false);
				}
				tell(player, "reward", ChatFormatting.GOLD);
			}
		}
	}

	private void lightAgain() {
		if (dark != null) {
			dark.sink();
			dark = null;
			hollow.wall(false);
			play(hollow.point(0.0, 0.0, 0.0), "hollow.opens", 6.0f);
		}
	}

	private List<LivingEntity> visitors() {
		return level.getEntitiesOfClass(LivingEntity.class, hollow.bounds(), e -> (e instanceof Player p && !p.isSpectator() || Allies.is(e)) && e.isAlive());
	}

	/** Whoever is outside of the dark that closes in is pulled along by it. */
	private void drawIn(Vec3 middle) {
		for (LivingEntity e : visitors()) {
			Vec3 way = middle.subtract(e.position()).multiply(1.0, 0.0, 1.0);
			if (way.length() < Hollow.NARROW - 3.0) {
				continue;
			}
			e.stopRiding();
			if (time > 10) {
				Vec3 pull = way.normalize().scale(0.75);
				e.setDeltaMovement(pull.x, e.onGround() ? 0.12 : e.getDeltaMovement().y, pull.z);
				e.hurtMarked = true;
			}
		}
	}

	/** However somebody may have got out of it. */
	private void backInside(Vec3 middle) {
		if (dark == null) {
			return;
		}
		for (LivingEntity e : visitors()) {
			if (e.position().subtract(middle).horizontalDistance() > Hollow.NARROW + 0.2) {
				Vec3 at = hollow.within(e.position(), Hollow.NARROW - 3.0);
				e.teleportTo(level, at.x, at.y, at.z, Set.of(), e.getYRot(), e.getXRot(), true);
				e.resetFallDistance();
				level.sendParticles(ParticleTypes.REVERSE_PORTAL, at.x, at.y + 1.0, at.z, 40, 0.4, 0.8, 0.4, 0.1);
			}
		}
	}

	private void collapse(DungeonData data, List<ServerPlayer> players) {
		if (time == 1) {
			remember(data, BROKEN);
			players.forEach(p -> tell(p, "breaks", ChatFormatting.RED));
		}
		int blow = BLOWS.indexOf(time);
		if (blow >= 0) {
			hollow.crack(220 * (blow + 1));
			shake(null, 0.0, 1.6f + blow, blow == 2 ? 50 : 16);
			hear(players, "hollow.break");
		}
		int last = BLOWS.getLast();
		if (time > last) {
			hollow.breakFloor((double) (time - last) / GONE);
			if (time - last == 10) {
				hear(players, "hollow.break");
			}
		}
		if (time >= last + GONE) {
			landed.clear();
			stage(Stage.FALL);
		}
	}

	/** Until all are down. */
	private void fall(List<ServerPlayer> players) {
		if (time == 1) {
			hear(players, "hollow.fall");
		}
		for (ServerPlayer player : players) {
			boolean down = player.onGround() && !hollow.inChamber(player.position()) && player.getY() < hollow.point(0.0, 8.0, 0.0).y;
			if (down && landed.add(player.getUUID())) {
				level.sendParticles(ParticleTypes.POOF, player.getX(), player.getY() + 0.1, player.getZ(), 40, 0.8, 0.05, 0.8, 0.12);
				play(player.position(), "hollow.land", 1.0f);
				ServerPlayNetworking.send(player, new ShakePayload(2.0f, 12));
			}
		}
		if (players.stream().allMatch(p -> landed.contains(p.getUUID())) || time > LONGEST_FALL) {
			stage(Stage.TITAN);
		}
	}

	/** Whoever falls past the king is thrown up again. */
	private void outOfThePit() {
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, hollow.bounds(), e -> e instanceof Player || Allies.is(e))) {
			if (e.getY() < hollow.point(0.0, Hollow.CHAMBER - 7.0, 0.0).y && !e.isSpectator() && !(e instanceof Player p && p.getAbilities().flying)) {
				double x = Math.clamp(e.getX() - hollow.point(0.0, 0.0, 0.0).x, -Hollow.SIDE + 3.0, Hollow.SIDE - 3.0);
				throwUp(e, hollow.point(x, Hollow.CHAMBER, Hollow.PIT - 5.0));
			}
		}
	}

	/** The same for whoever falls through the ground of the cavern where his light has melted it. */
	private void outOfTheHoles() {
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, hollow.bounds(), e -> e instanceof Player || Allies.is(e))) {
			if (e.getY() < hollow.point(0.0, -DEEP, 0.0).y && e.isAlive() && !e.isSpectator() && !(e instanceof Player p && p.getAbilities().flying)) {
				throwUp(e, hollow.footing(e.position()));
			}
		}
	}

	private void throwUp(LivingEntity who, Vec3 at) {
		who.teleportTo(level, at.x, at.y, at.z, Set.of(), who.getYRot(), who.getXRot(), true);
		who.resetFallDistance();
		who.invulnerableTime = 0;
		if (!Allies.is(who)) {
			who.hurtServer(level, level.damageSources().generic(), who.getMaxHealth() * PIT_COSTS);
		}
		who.setDeltaMovement(0.0, THROWN, 0.0);
		who.hurtMarked = true;
		level.sendParticles(ParticleTypes.REVERSE_PORTAL, at.x, at.y + 0.3, at.z, 60, 0.6, 0.3, 0.6, 0.15);
		play(at, "hollow.thrown", 1.0f);
	}

	/** All as it was before anybody came; what they left lies at the altar. */
	private void reset(DungeonData data) {
		stage(Stage.EMPTY);
		came.clear();
		won = false;
		bar.removeAllPlayers();
		if (giant != null) {
			giant.discard();
			giant = null;
		}
		if (titan != null) {
			titan.discard();
			titan = null;
		}
		if (lord != null) {
			lord.discard();
			lord = null;
		}
		dark = null;
		hollow.mend();
		hollow.closeWayHome();
		for (Entity e : level.getEntities((Entity) null, hollow.bounds(), e -> !(e instanceof Player))) {
			Dungeons.takeOut(level.getServer(), dungeon, e);
		}
		remember(data, READY);
	}

	/** While the dungeon is taken down; true when nothing is left of it. */
	static boolean clear(ServerLevel level, Dungeon dungeon) {
		if (dungeon.hollow == SHUT) {
			ALL.remove(dungeon.id);
			return true;
		}
		SealedThrone throne = of(level, dungeon);
		if (throne.hollow.clear(throne.cleared++)) {
			return false;
		}
		ALL.remove(dungeon.id);
		return true;
	}

	// ---------------------------------------------------------------- what one notices

	/** The ground shakes for all within that distance, or for all behind the gate if no place is given. */
	private void shake(@Nullable Vec3 at, double within, float strength, int ticks) {
		AABB inside = hollow.bounds();
		for (ServerPlayer player : level.getPlayers(p -> at == null ? inside.contains(p.position()) : p.position().closerThan(at, within))) {
			ServerPlayNetworking.send(player, new ShakePayload(strength, ticks));
		}
	}

	private void play(Vec3 at, String sound, float volume) {
		level.playSound(null, at.x, at.y + 1.0, at.z, ModSounds.get("monster." + sound), SoundSource.BLOCKS, volume, 1.0f);
	}

	/** Something that is all around: each hears it at their own ears, and not that of the others as well. */
	private void hear(List<ServerPlayer> players, String sound) {
		Holder<SoundEvent> what = BuiltInRegistries.SOUND_EVENT.wrapAsHolder(ModSounds.get("monster." + sound));
		for (ServerPlayer p : players) {
			p.connection.send(new ClientboundSoundPacket(what, SoundSource.HOSTILE, p.getX(), p.getY() + 1.0, p.getZ(), 1.0f, 1.0f, level.getRandom().nextLong()));
		}
	}

	private static void tell(ServerPlayer player, String key, ChatFormatting colour) {
		player.sendSystemMessage(Component.translatable("dungeon.delversrealm.sealed." + key).withStyle(colour), true);
	}
}
