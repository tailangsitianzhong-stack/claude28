package com.delversrealm.dungeon;

import com.delversrealm.dungeon.DungeonData.Dungeon;
import com.delversrealm.dungeon.DungeonLayout.Room;
import com.delversrealm.enemy.Boss;
import com.delversrealm.enemy.GaolerKing;
import com.delversrealm.enemy.JudgmentArchbishop;
import com.delversrealm.enemy.LightEater;
import com.delversrealm.enemy.WardedBoss;
import com.delversrealm.world.ModDimensions;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;

/**
 * The fight in the last chamber: one boss in three phases. At two thirds and at one third of its health it shakes
 * everyone off, cannot be hurt for a moment and calls helpers; from then on the floor attacks as well.
 * <p>A {@link WardedBoss} does so at three quarters and at 40%, and there it stands behind its barrier until an {@link Ordeal} is done.
 */
final class BossFight extends DungeonFight {
	private static final int PHASES = 3;
	private static final int SHIELD = 40;
	/** The room is won after that many ticks even if the boss, for some reason, is still falling. */
	private static final int LONGEST_FALL = 200;
	/** For the vanilla monsters that stand in until a theme has a boss of its own. */
	private static final double STAND_IN_HEALTH = 240.0;

	private final BossHazards hazards;
	/** What breaks the barrier of a {@link WardedBoss}, or null. */
	private final Ordeal ordeal;
	/** Ticks left for it, or 0 while it has not begun. */
	private int left;
	/** The last enemy of all: its floor attacks from the start. */
	private final boolean king;
	private Mob boss;
	/** The walls that a boss breaks who outgrows the room, or null. */
	private Breach breach;
	/** What burns in the hall of the light eater, or null. */
	private final HolyFires fires;
	private int phase = 1;
	private int shield;
	private boolean named;
	/** Ticks since it was beaten. */
	private int fallen;

	BossFight(ServerLevel level, Dungeon dungeon, Room room, List<ServerPlayer> players) {
		super(level, dungeon, room, players);
		this.hazards = new BossHazards(level, dungeon, room);
		this.ordeal = Ordeal.of(this);
		this.king = dungeon.layout().theme == DungeonTheme.ABYSS;
		this.fires = dungeon.layout().theme == DungeonTheme.PALACE ? new HolyFires(level, dungeon.origin().offset(room.floor()), room) : null;
		this.delay = 60;
		bar.setColor(BossEvent.BossBarColor.PURPLE);
	}

	@Override
	void begin(List<ServerPlayer> players) {
		Vec3 centre = Vec3.atBottomCenterOf(dungeon.origin().offset(room.floor()));
		EntityType<?> type = EnemyRole.BOSS.pick(dungeon.layout().theme, level.getRandom());
		boss = create(type, EnemyRole.BOSS, centre);
		if (boss == null) {
			boss = create(EnemyRole.BOSS.fallback, EnemyRole.BOSS, centre);
		}
		if (isVanilla(boss)) {
			set(boss, Attributes.MAX_HEALTH, STAND_IN_HEALTH);
			set(boss, Attributes.KNOCKBACK_RESISTANCE, 0.9);
			// The ravager is big and strong as it is.
			scale(boss, Attributes.SCALE, boss.getBbWidth() > 1.5f ? 1.3 : 1.7);
			scale(boss, Attributes.ATTACK_DAMAGE, boss.getBbWidth() > 1.5f ? 1.0 : 1.8);
			boss.setCustomName(Component.translatable("dungeon.delversrealm.boss." + dungeon.layout().theme.id).withStyle(ChatFormatting.LIGHT_PURPLE));
		}
		DungeonLayout layout = dungeon.layout();
		scale(boss, Attributes.MAX_HEALTH, (1.0 + 0.5 * (players.size() - 1) + 0.1 * companions()) * layout.toughness());
		scale(boss, Attributes.ATTACK_DAMAGE, layout.force());
		add(boss, players);
		if (!(boss instanceof Boss)) { // those have an entrance of their own
			level.sendParticles(ParticleTypes.EXPLOSION, centre.x, centre.y + 1.0, centre.z, 6, 1.0, 1.0, 1.0, 0.0);
		}
		if (!(boss instanceof Boss)) {
			announce(players);
			players.forEach(player -> level.playSound(null, player.blockPosition(), SoundEvents.WITHER_SPAWN, SoundSource.HOSTILE, 0.5f, 0.8f));
		}
		if (boss instanceof GaolerKing gaoler) {
			breach = new Breach(level, dungeon, room);
			gaoler.holds(breach);
		}
		if (boss instanceof JudgmentArchbishop archbishop) {
			archbishop.serves(new Chancel(level, dungeon.origin().offset(room.floor()), room));
		}
		if (boss instanceof LightEater eater && fires != null) {
			eater.haunts(fires);
		}
		if (boss instanceof DungeonBoss special) {
			special.onDungeonPhase(1);
		}
	}

	/** Its name across the screen: for a boss with an entrance only at the end of it, so that it does not cover that. */
	private void announce(List<ServerPlayer> players) {
		named = true;
		for (ServerPlayer player : players) {
			ModDimensions.showTitle(player, boss.getDisplayName(), Component.translatable(king ? "dungeon.delversrealm.boss.subtitle.abyss" : "dungeon.delversrealm.boss.subtitle").withStyle(ChatFormatting.GRAY));
		}
	}

	@Override
	Result tick() {
		if (boss != null && !boss.isDeadOrDying() && boss.getRemovalReason() != null && boss.getRemovalReason().shouldSave()) {
			return Result.ABANDONED; // everybody is so far away that its chunk was unloaded; that does not beat it
		}
		return boss != null && !boss.isAlive() ? falling() : super.tick();
	}

	/** The boss is beaten: its helpers and the floor give up at once, and when it is gone the room is won, whoever is still there. */
	private Result falling() {
		if (fallen == 0) {
			hazards.end();
			if (fires != null) {
				fires.won();
			}
			endOrdeal();
			bar.setProgress(0.0f);
			for (Mob helper : monsters()) {
				level.sendParticles(ParticleTypes.POOF, helper.getX(), helper.getY() + helper.getBbHeight() / 2.0, helper.getZ(), 12, 0.3, 0.4, 0.3, 0.02);
				helper.discard();
			}
		}
		fallen += INTERVAL;
		return boss.isRemoved() || fallen > LONGEST_FALL ? Result.WON : Result.RUNNING;
	}

	@Override
	Result round(List<ServerPlayer> players, List<Mob> monsters) {
		if (!inside.inflate(1.0).contains(boss.position())) {
			Vec3 centre = Vec3.atBottomCenterOf(dungeon.origin().offset(room.floor()));
			boss.teleportTo(centre.x, centre.y, centre.z);
		}
		float health = boss.getHealth() / boss.getMaxHealth();
		bar.setName(Component.translatable("dungeon.delversrealm.boss.bar", boss.getDisplayName(), phase, PHASES));
		bar.setProgress(Math.clamp(health, 0.0f, 1.0f));
		if (boss instanceof DungeonBoss special && special.barText() != null) {
			bar.setName(special.barText());
			bar.setProgress(Math.clamp(special.barLeft(), 0.0f, 1.0f));
			bar.setColor(special.barColour());
		} else if (ordeal == null) {
			colour();
		}
		if (!named && (!(boss instanceof Boss own) || own.appeared() >= 0.8f)) {
			announce(players);
		}
		if (boss instanceof Boss own && own.isAppearing()) {
			bar.setProgress(own.appeared());
			return Result.RUNNING;
		}
		if (ordeal != null && boss instanceof WardedBoss warded) {
			if (warded.isWarded()) {
				ordeal(players, warded);
				return Result.RUNNING;
			}
			if (phase < PHASES && health <= warded.phaseEnds() + 0.001f) {
				nextBarrier(players, warded);
				return Result.RUNNING;
			}
		} else if (shield > 0) {
			shield -= INTERVAL;
			level.sendParticles(ParticleTypes.WITCH, boss.getX(), boss.getY() + boss.getBbHeight() / 2.0, boss.getZ(), 25, boss.getBbWidth() * 0.7, boss.getBbHeight() * 0.4, boss.getBbWidth() * 0.7, 0.1);
			if (shield <= 0) {
				boss.setInvulnerable(false);
			}
		} else if (phase < PHASES && health <= (boss instanceof DungeonBoss special ? special.phaseEnds(phase) : 1.0f - (float) phase / PHASES) + 0.0001f) {
			nextPhase(players, monsters.size());
		}
		if ((phase > 1 || king) && (!(boss instanceof DungeonBoss special) || special.usesRoomHazards())) {
			hazards.tick(players, phase, boss);
			hazards.crystals(players, phase, boss);
			if (boss instanceof DungeonBoss special) {
				special.onWave(hazards.hasWave());
			}
		}
		return Result.RUNNING;
	}

	/** It has lost so much that it goes behind its barrier. */
	private void nextBarrier(List<ServerPlayer> players, WardedBoss warded) {
		shakeOff(players);
		hazards.stop();
		warded.onDungeonPhase(phase);
		warded.withdraw(Vec3.atBottomCenterOf(dungeon.origin().offset(room.floor())), inside);
		tell(players, "start");
	}

	/** While it is there: the floor attacks now and then, and there is something to be done before the time is over. */
	private void ordeal(List<ServerPlayer> players, WardedBoss warded) {
		if (!warded.isGuarding()) {
			return;
		}
		if (left <= 0) {
			ordeal.begin(players, phase - 1);
			left = ordeal.limit();
			bar.setColor(BossEvent.BossBarColor.BLUE);
		} else if (ordeal.tick(players)) {
			endOrdeal();
			warded.shatter();
			tell(players, "done");
			return;
		} else if ((left -= INTERVAL) <= 0) {
			ordeal.fail();
			hazards.stop();
			warded.unleash();
			colour();
			tell(players, "failed");
			return;
		}
		hazards.tick(players, 1, boss);
		bar.setName(Component.translatable("dungeon.delversrealm.ordeal.bar", boss.getDisplayName(), ordeal.goal(), (left + 19) / 20));
		bar.setProgress((float) left / ordeal.limit());
		if (left <= 200 && left % 20 == 0) {
			players.forEach(player -> level.playSound(null, player.blockPosition(), SoundEvents.NOTE_BLOCK_HAT.value(), SoundSource.HOSTILE, 1.0f, left <= 100 ? 1.4f : 1.0f));
		}
	}

	private void endOrdeal() {
		if (ordeal != null) {
			ordeal.end();
			left = 0;
			colour();
		}
	}

	private void tell(List<ServerPlayer> players, String what) {
		Component text = Component.translatable("dungeon.delversrealm.ordeal." + dungeon.layout().theme.id + "." + what)
				.withStyle(what.equals("done") ? ChatFormatting.GOLD : ChatFormatting.RED);
		players.forEach(player -> player.sendSystemMessage(text, true));
	}

	private void colour() {
		bar.setColor(phase == PHASES ? BossEvent.BossBarColor.RED : phase == 2 ? BossEvent.BossBarColor.YELLOW : BossEvent.BossBarColor.PURPLE);
	}

	/** The next phase begins, and whoever is near is thrown back. */
	private void shakeOff(List<ServerPlayer> players) {
		phase++;
		colour();
		level.sendParticles(fires == null ? ParticleTypes.EXPLOSION : ParticleTypes.LARGE_SMOKE, boss.getX(), boss.getY() + 1.0, boss.getZ(), 10, 1.5, 0.8, 1.5, 0.0);
		for (ServerPlayer player : players) {
			Vec3 away = player.position().subtract(boss.position()).multiply(1.0, 0.0, 1.0);
			if (away.lengthSqr() < 64.0) {
				Vec3 push = (away.lengthSqr() < 0.01 ? new Vec3(1.0, 0.0, 0.0) : away.normalize()).scale(1.1);
				player.push(push.x, 0.4, push.z);
				player.hurtMarked = true;
			}
			if (!(boss instanceof Boss)) { // those roar with their own voice
				level.playSound(null, player.blockPosition(), SoundEvents.RAVAGER_ROAR, SoundSource.HOSTILE, 1.0f, 0.6f);
			}
		}
	}

	private void nextPhase(List<ServerPlayer> players, int present) {
		shield = SHIELD;
		boss.setInvulnerable(true);
		shakeOff(players);
		for (ServerPlayer player : players) {
			player.sendSystemMessage(Component.translatable(boss instanceof DungeonBoss special ? special.phaseText(phase) : "dungeon.delversrealm.boss.phase" + phase).withStyle(ChatFormatting.RED), true);
		}
		if (boss instanceof DungeonBoss special) {
			special.onDungeonPhase(phase);
			if (!special.usesRoomHelpers()) {
				return;
			}
		}
		int helpers = Math.min(MAX_MOBS - present, phase + players.size() + companions() / 2);
		for (int i = 0; i < helpers; i++) {
			// The healer of the last phase mends the boss, too.
			spawn(i == 0 && phase == PHASES ? EnemyRole.SUPPORT : i % 3 == 1 ? EnemyRole.RANGED : EnemyRole.FRONT, players);
		}
	}

	@Override
	void stop() {
		super.stop();
		hazards.end();
		endOrdeal();
		if (breach != null) {
			breach.mend();
		}
		if (fires != null) {
			fires.end();
		}
	}
}
