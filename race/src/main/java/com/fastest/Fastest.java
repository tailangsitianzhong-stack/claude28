package com.fastest;

import java.util.Set;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.Commands;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;

/** Who's the Fastest? /race course takes the player to the start of the course, to have a look. */
public class Fastest implements ModInitializer {
	public static final String ID = "fastest";
	public static final ResourceKey<Level> COURSE = ResourceKey.create(Registries.DIMENSION, id("course"));

	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(ID, path);
	}

	@Override
	public void onInitialize() {
		Registry.register(BuiltInRegistries.CHUNK_GENERATOR, id("course"), CourseGenerator.CODEC);
		CommandRegistrationCallback.EVENT.register((dispatcher, access, environment) -> dispatcher.register(Commands.literal("race")
				.requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
				.then(Commands.literal("course").executes(context -> {
					ServerPlayer player = context.getSource().getPlayerOrException();
					player.teleportTo(player.level().getServer().getLevel(COURSE), 0.5, Terrain.floor(0.5, 0.5, 70), 0.5, Set.of(), -90, 0, true);
					player.resetFallDistance();
					return 1;
				}))));
	}
}
