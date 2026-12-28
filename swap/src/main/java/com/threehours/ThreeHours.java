package com.threehours;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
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
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;

/** /sleepy start takes the player to the village and plays the scene; when it is over, or with /sleepy stop, they are back where they were. */
public final class ThreeHours implements ModInitializer {
	public static final String ID = "threehours";

	private static final ResourceKey<EntityType<?>> BEING_KEY = ResourceKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath(ID, "being"));
	public static final EntityType<Being> BEING = Registry.register(BuiltInRegistries.ENTITY_TYPE, BEING_KEY,
			EntityType.Builder.<Being>of(Being::new, MobCategory.MISC).noSave().noSummon().sized(0.8f, 1.6f).build(BEING_KEY));
	private static final ResourceKey<EntityType<?>> THING_KEY = ResourceKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath(ID, "thing"));
	public static final EntityType<Thing> THING = Registry.register(BuiltInRegistries.ENTITY_TYPE, THING_KEY,
			EntityType.Builder.<Thing>of(Thing::new, MobCategory.MISC).noSave().noSummon().sized(0.8f, 0.8f).build(THING_KEY));

	/** Server to client: the scene begins after so many ticks. */
	public record Start(int in) implements CustomPacketPayload {
		public static final Type<Start> TYPE = new Type<>(Identifier.fromNamespaceAndPath(ID, "start"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Start> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Start::in, Start::new);

		@Override
		public Type<Start> type() {
			return TYPE;
		}
	}

	/** Server to client: enough. */
	public record Stop() implements CustomPacketPayload {
		public static final Type<Stop> TYPE = new Type<>(Identifier.fromNamespaceAndPath(ID, "stop"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Stop> CODEC = StreamCodec.unit(new Stop());

		@Override
		public Type<Stop> type() {
			return TYPE;
		}
	}

	@Override
	public void onInitialize() {
		FabricDefaultAttributeRegistry.register(BEING, Mob.createMobAttributes());
		PayloadTypeRegistry.clientboundPlay().register(Start.TYPE, Start.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(Stop.TYPE, Stop.CODEC);
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> Morning.clear());
		CommandRegistrationCallback.EVENT.register((dispatcher, access, environment) -> dispatcher.register(Commands.literal("sleepy")
				.requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
				.then(Commands.literal("start").executes(context -> {
					ServerPlayer player = context.getSource().getPlayerOrException();
					boolean there = Morning.enter(player);
					ServerPlayNetworking.send(player, new Start(there ? 20 : 120)); // all of it has to be drawn first
					return 1;
				}))
				.then(Commands.literal("stop").executes(context -> {
					ServerPlayer player = context.getSource().getPlayerOrException();
					ServerPlayNetworking.send(player, new Stop());
					return Morning.leave(player) ? 1 : 0;
				}))));
	}
}
