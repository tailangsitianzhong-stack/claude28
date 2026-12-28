package com.fastest;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.commands.Commands;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Who's the Fastest? /race course takes the player to the start of the course, /race steve shows who wins; /race stop takes them back. */
public class Fastest implements ModInitializer {
	public static final String ID = "fastest";
	public static final ResourceKey<Level> COURSE = ResourceKey.create(Registries.DIMENSION, id("course"));

	private static final ResourceKey<EntityType<?>> RUNNER_KEY = ResourceKey.create(Registries.ENTITY_TYPE, id("runner"));
	public static final EntityType<Runner> RUNNER = Registry.register(BuiltInRegistries.ENTITY_TYPE, RUNNER_KEY,
			EntityType.Builder.<Runner>of(Runner::new, MobCategory.MISC).noSave().noSummon().sized(0.6f, 1.8f).build(RUNNER_KEY));

	private record From(ResourceKey<Level> level, Vec3 at, float yaw, float pitch) {}

	private static final Map<UUID, From> FROM = new HashMap<>();

	/** Server to client: the scene begins after so many ticks. */
	public record Start(int in) implements CustomPacketPayload {
		public static final Type<Start> TYPE = new Type<>(id("start"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Start> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Start::in, Start::new);

		@Override
		public Type<Start> type() {
			return TYPE;
		}
	}

	/** Server to client: enough. */
	public record Stop() implements CustomPacketPayload {
		public static final Type<Stop> TYPE = new Type<>(id("stop"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Stop> CODEC = StreamCodec.unit(new Stop());

		@Override
		public Type<Stop> type() {
			return TYPE;
		}
	}

	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(ID, path);
	}

	/** Takes the player there; whether they have been there already. */
	private static boolean enter(ServerPlayer player, double x) {
		boolean there = player.level().dimension() == COURSE;
		if (!there) {
			FROM.put(player.getUUID(), new From(player.level().dimension(), player.position(), player.getYRot(), player.getXRot()));
		}
		player.teleportTo(player.level().getServer().getLevel(COURSE), x, Terrain.floor(x, 0.5, 70), 0.5, Set.of(), -90, 0, true);
		player.resetFallDistance();
		return there;
	}

	/** Back to where they came from. */
	private static boolean leave(ServerPlayer player) {
		From from = FROM.remove(player.getUUID());
		ServerLevel level = from == null ? null : player.level().getServer().getLevel(from.level());
		if (player.level().dimension() != COURSE || level == null) {
			return false;
		}
		player.teleportTo(level, from.at().x, from.at().y, from.at().z, Set.of(), from.yaw(), from.pitch(), true);
		player.resetFallDistance();
		return true;
	}

	@Override
	public void onInitialize() {
		Registry.register(BuiltInRegistries.CHUNK_GENERATOR, id("course"), CourseGenerator.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(Start.TYPE, Start.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(Stop.TYPE, Stop.CODEC);
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> FROM.clear());
		CommandRegistrationCallback.EVENT.register((dispatcher, access, environment) -> dispatcher.register(Commands.literal("race")
				.requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
				.then(Commands.literal("course").executes(context -> {
					enter(context.getSource().getPlayerOrException(), 0.5);
					return 1;
				}))
				.then(Commands.literal("steve").executes(context -> {
					ServerPlayer player = context.getSource().getPlayerOrException();
					boolean there = enter(player, 170.5); // in the middle of it, so that all of it is loaded
					ServerPlayNetworking.send(player, new Start(there ? 20 : 60));
					return 1;
				}))
				.then(Commands.literal("stop").executes(context -> {
					ServerPlayer player = context.getSource().getPlayerOrException();
					ServerPlayNetworking.send(player, new Stop());
					return leave(player) ? 1 : 0;
				}))));
	}
}
