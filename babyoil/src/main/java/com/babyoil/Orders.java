package com.babyoil;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

/** /babyoil: nobody needs it to play; it is for making videos. */
public final class Orders {
	private interface Order {
		boolean run(ServerLevel level, PlagueData data, CommandSourceStack source) throws CommandSyntaxException;
	}

	private Orders() {
	}

	public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
		dispatcher.register(Commands.literal("babyoil").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
				.then(order("start", (level, data, source) -> {
					data.over = false;
					return Plague.begin(level, who(level, source), false);
				}))
				.then(order("stop", (level, data, source) -> {
					data.on = data.boss = data.natural = false;
					data.stage = data.cured = 0;
					data.bossComes = -1;
					data.wave = null;
					data.last = null;
					OilGolem.all(level).forEach(Entity::discard);
					cure(level);
					return true;
				}))
				.then(order("cure", (level, data, source) -> {
					cure(level);
					return true;
				}))
				.then(order("stare", (level, data, source) -> {
					Plague.stare(level, data, who(level, source), 100);
					return true;
				}))
				.then(order("golem", (level, data, source) -> {
					data.over = false;
					data.boss = Plague.golem(level, who(level, source));
					return data.boss;
				}))
				.then(Commands.literal("turn").then(Commands.argument("who", EntityArgument.entities()).executes(c -> {
					int all = 0;
					for (Entity one : EntityArgument.getEntities(c, "who")) {
						all += one instanceof LivingEntity living && Plague.turn(living) ? 1 : 0;
					}
					return all;
				})))
				.then(Commands.literal("stage").then(Commands.argument("stage", IntegerArgumentType.integer(0, 3)).executes(c -> {
					PlagueData data = PlagueData.of(c.getSource().getLevel());
					data.stage = IntegerArgumentType.getInteger(c, "stage");
					data.on = data.stage > 0;
					data.over = false;
					data.setDirty();
					return 1;
				})))
				// 0: nobody turns anybody, nothing comes by itself; 1: as it is; 10: a village in a minute
				.then(Commands.literal("speed").then(Commands.argument("speed", DoubleArgumentType.doubleArg(0, 100)).executes(c -> {
					PlagueData data = PlagueData.of(c.getSource().getLevel());
					data.speed = DoubleArgumentType.getDouble(c, "speed");
					data.setDirty();
					return 1;
				}))));
	}

	private static LiteralArgumentBuilder<CommandSourceStack> order(String name, Order order) {
		return Commands.literal(name).executes(c -> {
			ServerLevel level = c.getSource().getLevel();
			PlagueData data = PlagueData.of(level);
			boolean done = order.run(level, data, c.getSource());
			data.setDirty();
			if (!done) {
				c.getSource().sendFailure(Component.translatable("commands.babyoil.nobody"));
			}
			return done ? 1 : 0;
		});
	}

	/** From the console or a command block: whoever is there. */
	private static ServerPlayer who(ServerLevel level, CommandSourceStack source) throws CommandSyntaxException {
		return source.getPlayer() == null && !level.players().isEmpty() ? level.players().getFirst() : source.getPlayerOrException();
	}

	private static void cure(ServerLevel level) {
		java.util.List<LivingEntity> all = new java.util.ArrayList<>();
		level.getAllEntities().forEach(e -> {
			if (e instanceof LivingEntity one) {
				all.add(one);
			}
		});
		all.forEach(Plague::cure);
	}
}
