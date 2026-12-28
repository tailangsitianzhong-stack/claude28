package com.laserdodge;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import java.util.Locale;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;

/** /laser start, endless and stop, /laser steve for the sketch, /laser arena and remove for the stage, and /laser test with a kind for a single one. */
public final class LaserDodge implements ModInitializer {
	public static final String ID = "laserdodge";

	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(ID, path);
	}

	@Override
	public void onInitialize() {
		Payloads.init();
		ServerPlayNetworking.registerGlobalReceiver(Payloads.Hit.TYPE, (payload, context) -> LaserGame.hit(context.player(), payload.wave()));
		ServerPlayNetworking.registerGlobalReceiver(Payloads.Again.TYPE, (payload, context) -> LaserGame.again(context.player()));
		ServerTickEvents.END_SERVER_TICK.register(LaserGame::tickAll);
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> LaserGame.gone(handler.getPlayer()));
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			LaserGame.clear();
			Arena.clear();
		});
		CommandRegistrationCallback.EVENT.register((dispatcher, access, environment) -> {
			LiteralArgumentBuilder<CommandSourceStack> test = Commands.literal("test");
			for (Wave.Kind kind : Wave.Kind.values()) {
				test.then(Commands.literal(kind.name().toLowerCase(Locale.ROOT)).executes(context -> {
					LaserGame.practice(context.getSource().getPlayerOrException(), kind);
					return 1;
				}));
			}
			dispatcher.register(Commands.literal("laser")
					.then(Commands.literal("start").executes(context -> {
						LaserGame.start(context.getSource().getPlayerOrException(), Mode.GAME);
						return 1;
					}))
					.then(Commands.literal("endless").executes(context -> {
						LaserGame.start(context.getSource().getPlayerOrException(), Mode.ENDLESS);
						return 1;
					}))
					.then(Commands.literal("steve").executes(context -> {
						LaserGame.start(context.getSource().getPlayerOrException(), Mode.STEVE);
						return 1;
					}).then(Commands.literal("self").executes(context -> {
						LaserGame.start(context.getSource().getPlayerOrException(), Mode.STEVE_SELF);
						return 1;
					})).then(Commands.literal("back").executes(context -> {
						LaserGame.start(context.getSource().getPlayerOrException(), Mode.STEVE_BACK);
						return 1;
					}).then(Commands.literal("self").executes(context -> {
						LaserGame.start(context.getSource().getPlayerOrException(), Mode.STEVE_BACK_SELF);
						return 1;
					}))))
					.then(Commands.literal("stop").executes(context -> {
						ServerPlayer player = context.getSource().getPlayerOrException();
						LaserGame game = LaserGame.of(player);
						if (!LaserGame.stop(player)) {
							context.getSource().sendFailure(Component.translatable("laserdodge.not_running"));
							return 0;
						}
						context.getSource().sendSuccess(() -> Component.translatable("laserdodge.stopped", game.dodged()), false);
						return 1;
					}))
					.then(Commands.literal("arena").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS)).executes(context -> {
						ServerPlayer player = context.getSource().getPlayerOrException();
						LaserGame.stop(player);
						if (!Arena.build(player)) {
							context.getSource().sendFailure(Component.translatable("laserdodge.arena.no_room"));
							return 0;
						}
						context.getSource().sendSuccess(() -> Component.translatable("laserdodge.arena.built"), false);
						return 1;
					}))
					.then(Commands.literal("remove").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS)).executes(context -> {
						ServerPlayer player = context.getSource().getPlayerOrException();
						LaserGame.stop(player);
						if (!Arena.remove(player)) {
							context.getSource().sendFailure(Component.translatable("laserdodge.arena.none"));
							return 0;
						}
						context.getSource().sendSuccess(() -> Component.translatable("laserdodge.arena.removed"), false);
						return 1;
					}))
					.then(test));
		});
	}
}
