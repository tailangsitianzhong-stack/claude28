package com.arrowchain;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/** /chain start plays the scene, building the stage first if there is none, and /chain stop ends it. /chain arena builds the stage (a cave, two portals and a piece of nether), /chain remove takes it away again. */
public final class ArrowChain implements ModInitializer {
	public static final String ID = "arrowchain";

	@Override
	public void onInitialize() {
		Payloads.init();
		ServerTickEvents.END_SERVER_TICK.register(Gates::tick);
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			Gates.clear();
			Arena.clear();
		});
		CommandRegistrationCallback.EVENT.register((dispatcher, access, environment) -> dispatcher.register(Commands.literal("chain")
				.requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
				.then(Commands.literal("start").executes(context -> {
					ServerPlayer player = context.getSource().getPlayerOrException();
					boolean there = Arena.find(player).isPresent();
					if (!Arena.build(player)) {
						context.getSource().sendFailure(Component.translatable("arrowchain.arena.no_room"));
						return 0;
					}
					Arena.Stage stage = Arena.find(player).orElseThrow();
					ServerPlayNetworking.send(player, new Payloads.Start(stage.middle(), stage.facing(), there ? 20 : 100)); // a new one has to be seen first
					return 1;
				}))
				.then(Commands.literal("stop").executes(context -> {
					ServerPlayNetworking.send(context.getSource().getPlayerOrException(), new Payloads.Stop());
					return 1;
				}))
				.then(Commands.literal("arena").executes(context -> {
					ServerPlayer player = context.getSource().getPlayerOrException();
					if (!Arena.build(player)) {
						context.getSource().sendFailure(Component.translatable("arrowchain.arena.no_room"));
						return 0;
					}
					context.getSource().sendSuccess(() -> Component.translatable("arrowchain.arena.built"), false);
					return 1;
				}))
				.then(Commands.literal("remove").executes(context -> {
					ServerPlayer player = context.getSource().getPlayerOrException();
					ServerPlayNetworking.send(player, new Payloads.Stop());
					if (!Arena.remove(player)) {
						context.getSource().sendFailure(Component.translatable("arrowchain.arena.none"));
						return 0;
					}
					context.getSource().sendSuccess(() -> Component.translatable("arrowchain.arena.removed"), false);
					return 1;
				}))));
	}
}
