package com.budgetelytra;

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
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

/** /budget start takes the player to a village under a mountain and plays the scene; when it is over, or with /budget stop, they are back where they were. */
public final class BudgetElytra implements ModInitializer {
	public static final String ID = "budgetelytra";

	private static final ResourceKey<EntityType<?>> PERSON_KEY = ResourceKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath(ID, "person"));
	public static final EntityType<Person> PERSON = Registry.register(BuiltInRegistries.ENTITY_TYPE, PERSON_KEY,
			EntityType.Builder.<Person>of(Person::new, MobCategory.MISC).noSave().noSummon().sized(0.6f, 1.8f).build(PERSON_KEY));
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
		PayloadTypeRegistry.clientboundPlay().register(Start.TYPE, Start.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(Stop.TYPE, Stop.CODEC);
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> Highland.clear());
		CommandRegistrationCallback.EVENT.register((dispatcher, access, environment) -> dispatcher.register(Commands.literal("budget")
				.requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
				.then(Commands.literal("start").executes(context -> {
					ServerPlayer player = context.getSource().getPlayerOrException();
					boolean there = Highland.enter(player);
					ServerPlayNetworking.send(player, new Start(there ? 20 : 160)); // all of it has to be drawn first
					return 1;
				}))
				.then(Commands.literal("stop").executes(context -> {
					ServerPlayer player = context.getSource().getPlayerOrException();
					ServerPlayNetworking.send(player, new Stop());
					return Highland.leave(player) ? 1 : 0;
				}))));
	}
}
