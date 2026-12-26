package com.delversrealm.dungeon;

import com.delversrealm.DelversRealm;
import com.delversrealm.dungeon.DungeonData.Dungeon;
import com.delversrealm.dungeon.DungeonData.Phase;
import com.delversrealm.dungeon.DungeonLayout.Room;
import com.delversrealm.dungeon.DungeonLayout.Type;
import com.delversrealm.network.CannonPayload;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.fabricmc.fabric.api.entity.event.v1.EntityElytraEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.PositionMoveRotation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * The rules of the dungeons of the Forgotten Ruins. Falling into a chasm hurts and leads back to the last checkpoint, and
 * nothing gets anybody over one but their own legs: no technique that moves its user, no wings, no light feet.
 */
public final class Courses {
	/** So far below the doors somebody has fallen, well above the ground of the chasm. */
	public static final int FALLEN = 5;
	/** From so far outside a room one can look into it, and it has to be at work. */
	private static final double SEEN = 14.0;
	/** Two hearts, whatever one wears. */
	public static final float HURT = 4.0f;
	public static final ResourceKey<DamageType> DAMAGE = ResourceKey.create(Registries.DAMAGE_TYPE, DelversRealm.id("chasm"));
	private static final List<Holder<MobEffect>> LIGHT_FEET = List.of(MobEffects.JUMP_BOOST, MobEffects.SLOW_FALLING, MobEffects.LEVITATION);

	private Courses() {}

	static void init() {
		EntityElytraEvents.ALLOW.register(entity -> !(entity instanceof ServerPlayer player) || !isForgotten(player));
		PayloadTypeRegistry.serverboundPlay().register(CannonPayload.TYPE, CannonPayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(CannonPayload.TYPE, (payload, context) -> {
			if (context.player().getVehicle() instanceof ClockCannon cannon) {
				cannon.fire(context.player());
			}
		});
		// the hands of a gunner are on the cannon
		UseItemCallback.EVENT.register((player, level, hand) -> player.getVehicle() instanceof ClockCannon ? InteractionResult.FAIL : InteractionResult.PASS);
		UseBlockCallback.EVENT.register((player, level, hand, hit) -> player.getVehicle() instanceof ClockCannon ? InteractionResult.FAIL : InteractionResult.PASS);
		UseEntityCallback.EVENT.register((player, level, hand, entity, hit) -> player.getVehicle() instanceof ClockCannon ? InteractionResult.FAIL : InteractionResult.PASS);
	}

	// ---------------------------------------------------------------- where somebody is

	private static Optional<Dungeon> dungeon(ServerPlayer player) {
		return player.level().dimension() != Dungeons.DUNGEON ? Optional.empty()
				: DungeonData.get(player.level().getServer()).at(player.blockPosition()).filter(d -> d.layout().theme.isForgotten());
	}

	/** Whether the player is in a dungeon of the Forgotten Ruins. */
	public static boolean isForgotten(Player player) {
		return player instanceof ServerPlayer serverPlayer && dungeon(serverPlayer).isPresent();
	}

	/** The room whose floor, or whose chasm, is at that column. */
	private static Optional<Room> room(Dungeon dungeon, BlockPos pos) {
		return dungeon.layout().rooms.stream().filter(r -> {
			BlockPos centre = dungeon.origin().offset(r.floor());
			return r.contains(pos.getX() - centre.getX(), pos.getZ() - centre.getZ());
		}).findFirst();
	}

	/** Whether the player has to do without the techniques that move them; tells them so. Only where there are monsters may they be used. */
	public static boolean refuses(ServerPlayer player) {
		if (player.getAbilities().instabuild || dungeon(player).filter(d -> room(d, player.blockPosition()).filter(Room::isFight).isEmpty()).isEmpty()) {
			return false;
		}
		player.sendSystemMessage(Component.translatable("dungeon.delversrealm.no_shortcut").withStyle(ChatFormatting.YELLOW), true);
		return true;
	}

	// ---------------------------------------------------------------- falling

	/** Every tick, as somebody who falls is soon at the bottom. */
	static void tick(ServerLevel level) {
		Map<Dungeon, Set<Room>> near = new HashMap<>();
		for (ServerPlayer player : level.players()) {
			dungeon(player).filter(d -> d.phase == Phase.OPEN).ifPresent(d -> d.layout().rooms.stream()
					.filter(r -> r.type() == Type.COURSE && r.inside(d.origin()).inflate(SEEN, r.pit(), SEEN).contains(player.position()))
					.forEach(near.computeIfAbsent(d, k -> new HashSet<>())::add));
		}
		near.forEach((dungeon, rooms) -> rooms.forEach(room -> CourseWorks.tick(level, dungeon, room,
				level.players().stream().anyMatch(p -> dungeon(p).filter(d -> d == dungeon).isPresent() && checkpoint(p, dungeon) >= room.index()))));
		CourseWorks.tidy(level);
		for (ServerPlayer player : List.copyOf(level.players())) {
			if (!player.isAlive() || player.isSpectator() || player.getAbilities().flying) {
				continue;
			}
			Dungeon dungeon = dungeon(player).filter(d -> d.phase == Phase.OPEN).orElse(null);
			Room room = dungeon == null ? null : room(dungeon, player.blockPosition()).filter(r -> r.type() == Type.COURSE).orElse(null);
			if (room == null) {
				continue;
			}
			LIGHT_FEET.forEach(player::removeEffect);
			player.resetFallDistance(); // what lies three blocks lower is still part of the way
			BlockPos centre = dungeon.origin().offset(room.floor());
			if (player.getY() < centre.getY() - FALLEN) {
				comeBack(player, dungeon, room);
			} else if (player.onGround() && dungeon.layout().isCheckpoint(room)
					&& Course.of(dungeon.layout(), room).entry.contains(player.getBlockX() - centre.getX(), player.getBlockZ() - centre.getZ())) {
				reach(player, dungeon, room);
			}
		}
	}

	private static void reach(ServerPlayer player, Dungeon dungeon, Room room) {
		if (checkpoint(player, dungeon) == room.index()) {
			return;
		}
		DungeonRun.setCheckpoint(player, room.index());
		ServerLevel level = player.level();
		for (BlockPos stele : DungeonBuilder.steles(dungeon.origin(), room)) {
			level.sendParticles(ParticleTypes.END_ROD, stele.getX() + 0.5, stele.getY() + 2.2, stele.getZ() + 0.5, 25, 0.2, 0.5, 0.2, 0.04);
		}
		level.playSound(null, player.blockPosition(), SoundEvents.RESPAWN_ANCHOR_CHARGE, SoundSource.BLOCKS, 0.8f, 1.4f);
		player.sendSystemMessage(Component.translatable("dungeon.delversrealm.checkpoint").withStyle(ChatFormatting.AQUA), true);
	}

	private static int checkpoint(ServerPlayer player, Dungeon dungeon) {
		return DungeonRun.of(player).filter(run -> run.dungeon() == dungeon.id).map(DungeonRun::checkpoint).orElse(DungeonRun.NOWHERE);
	}

	/** The last checkpoint the player has reached in this dungeon, if any. */
	static Optional<Room> last(ServerPlayer player, Dungeon dungeon) {
		int index = checkpoint(player, dungeon);
		return dungeon.layout().rooms.stream().filter(r -> r.index() == index && dungeon.layout().isCheckpoint(r)).findFirst();
	}

	/** Where somebody is put who comes back to that checkpoint. */
	static Vec3 arrival(Dungeon dungeon, Room room) {
		Direction in = room.fromParent();
		return Vec3.atBottomCenterOf(dungeon.origin().offset(room.floor()).relative(in, 1 - room.reach(in)));
	}

	private static void comeBack(ServerPlayer player, Dungeon dungeon, Room fallen) {
		Room room = last(player, dungeon).orElse(fallen);
		ServerLevel level = player.level();
		Vec3 to = arrival(dungeon, room);
		player.stopRiding();
		player.connection.teleport(new PositionMoveRotation(to, Vec3.ZERO, room.fromParent().toYRot(), 0.0f), Set.of());
		player.resetFallDistance();
		level.playSound(null, player.blockPosition(), SoundEvents.PLAYER_TELEPORT, SoundSource.PLAYERS, 0.8f, 0.7f);
		player.sendSystemMessage(Component.translatable("dungeon.delversrealm.fallen").withStyle(ChatFormatting.RED), true);
		player.hurtServer(level, new DamageSource(level.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(DAMAGE)), HURT);
	}
}
