package com.babyoil.test;

import com.babyoil.BabyOil;
import com.babyoil.OilGolem;
import com.babyoil.Turned;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.level.block.Block;

/** All that the mod does, one after the other, with a picture of each. PARTS=oil,night does only these; PARTS=real takes a village that the game has made. */
public class Story implements FabricClientGameTest {
	private ClientGameTestContext context;
	private TestSingleplayerContext world;
	private final List<String> wrong = new ArrayList<>();

	private interface Part {
		void run();
	}

	private void part(String name, Part part) {
		String only = System.getenv("PARTS");
		if (only != null && !List.of(only.split(",")).contains(name)) {
			return;
		}
		for (String order : List.of("babyoil stop", "babyoil speed 1", "time set 6000", "weather clear", "gamemode creative @p", "item replace entity @p weapon.mainhand with air", "effect clear @p", "fill -40 -60 -40 40 -57 40 air", "fill -40 -56 -40 40 -53 40 air", "fill -40 -61 -40 40 -61 40 grass_block", "difficulty normal", "tp @p 0.5 -60 0.5 0 0")) {
			order(order);
		}
		on(l -> {
			away(l);
			return 0;
		});
		context.runOnClient(c -> c.options.setCameraType(CameraType.FIRST_PERSON));
		context.waitTicks(10);
		part.run();
	}

	private void order(String order) {
		world.getServer().runCommand(order);
	}

	private <T> T on(Function<ServerLevel, T> what) {
		return world.getServer().computeOnServer(s -> what.apply(s.overworld()));
	}

	private void must(boolean is, String what) {
		System.out.println((is ? "STORY ok: " : "STORY WRONG: ") + what);
		if (!is) {
			wrong.add(what);
		}
	}

	private void picture(String name) {
		context.takeScreenshot(name);
	}

	private static void away(ServerLevel level) {
		List<Entity> all = new ArrayList<>();
		level.getAllEntities().forEach(all::add);
		all.stream().filter(e -> !(e instanceof ServerPlayer)).forEach(Entity::discard);
	}

	private static ServerPlayer player(ServerLevel level) {
		return level.players().getFirst();
	}

	private static <T extends Entity> List<T> all(ServerLevel level, Class<T> kind) {
		List<T> all = new ArrayList<>();
		level.getAllEntities().forEach(e -> {
			if (kind.isInstance(e)) {
				all.add(kind.cast(e));
			}
		});
		return all;
	}

	private static boolean turned(LivingEntity one) {
		return Turned.of(one).babyoil$state().turned;
	}

	private static int blocks(ServerLevel level, Block block, int r) {
		int all = 0;
		for (BlockPos pos : BlockPos.betweenClosed(-r, -62, -r, r, -50, r)) {
			all += level.getBlockState(pos).is(block) ? 1 : 0;
		}
		return all;
	}

	@Override
	public void runTest(ClientGameTestContext context) {
		this.context = context;
		context.getInput().resizeWindow(854, 480);
		context.runOnClient(c -> c.options.pauseOnLostFocus = false);
		if ("real".equals(System.getenv("PARTS"))) {
			real();
			return;
		}
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			this.world = world;
			for (String rule : List.of("spawn_mobs false", "advance_time false", "advance_weather false", "mob_griefing false", "immediate_respawn true", "fall_damage false")) {
				order("gamerule minecraft:" + rule);
			}
			order("difficulty normal");
			part("begin", this::begin);
			part("spread", this::spread);
			part("oil", this::oil);
			part("village", this::village);
			part("night", this::night);
			part("rain", this::rain);
			part("golem", this::golem);
		}
		if (!wrong.isEmpty()) {
			throw new AssertionError("wrong: " + wrong);
		}
	}

	/** A village as the game makes it, and nothing but one cow. */
	private void real() {
		try (TestSingleplayerContext world = context.worldBuilder().setUseConsistentSettings(false).adjustSettings(c -> {
			c.setSeed("7");
			c.setGameMode(net.minecraft.client.gui.screens.worldselection.WorldCreationUiState.SelectedGameMode.CREATIVE);
		}).create()) {
			this.world = world;
			order("gamerule minecraft:advance_time false");
			order("time set 3000");
			order("gamemode spectator @p");
			BlockPos village = on(l -> l.findNearestMapStructure(net.minecraft.tags.StructureTags.VILLAGE, player(l).blockPosition(), 100, false));
			int top = on(l -> {
				l.getChunk(village.getX() >> 4, village.getZ() >> 4);
				return l.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, village.getX(), village.getZ());
			});
			order("tp @p " + (village.getX() + 8) + " " + (top + 14) + " " + (village.getZ() - 26) + " 0 28");
			world.getClientLevel().waitForChunksRender();
			// SLOW=1: as fast as it is by itself, a minute at a time
			boolean slow = System.getenv("SLOW") != null;
			order("babyoil speed " + (slow ? 1 : 8));
			if (slow) {
				context.getInput().resizeWindow(160, 90);
				order("execute as @p at @s run tp @s ~ ~ ~ 0 -90");
			}
			order("babyoil start");
			int most = 0;
			for (int i = 0; i < 9; i++) {
				context.waitTicks(slow ? 1200 : 200);
				int now = on(l -> (int) all(l, Mob.class).stream().filter(Story::turned).count());
				double ms = on(l -> l.getServer().getAverageTickTimeNanos() / 1e6);
				System.out.println("STORY after " + (i + 1) * (slow ? 60 : 10) + " s: " + now + " of " + on(l -> all(l, Mob.class).size()) + ", ms a tick: " + ms);
				most = Math.max(most, now);
				if (now == 0) {
					break;
				}
				if (i == 4) {
					order("gamerule minecraft:spawn_mobs false");
				}
				if (i % 4 == 0) {
					picture("real_" + i);
				}
			}
			must(most > 8, "it goes through a village: " + most);
			BlockPos bed = on(l -> all(l, Villager.class).stream().filter(Story::turned).map(v -> v.getBrain().getMemory(net.minecraft.world.entity.ai.memory.MemoryModuleType.HOME)).filter(java.util.Optional::isPresent).map(h -> h.get().pos()).findFirst().orElse(null));
			if (bed != null) {
				order("tp @p " + bed.getX() + " " + (bed.getY() + 1) + " " + bed.getZ() + " 30 30");
				context.waitTicks(40);
				picture("real_house");
			}
			order("gamemode creative @p");
			order("tp @p " + village.getX() + " " + top + " " + village.getZ() + " 0 0");
			context.waitTicks(20);
			order("babyoil golem");
			context.waitTicks(70);
			picture("real_golem");
		}
		if (!wrong.isEmpty()) {
			throw new AssertionError("wrong: " + wrong);
		}
	}

	private void begin() {
		order("summon cow 0 -60 -12");
		order("summon pig 0 -60 -6");
		order("summon cow 0 -60 -9 {Age:-24000}");
		world.getServer().runOnServer(s -> {
			try { // as in a new world, half a day later
				var data = com.babyoil.PlagueData.class.getDeclaredMethod("of", ServerLevel.class);
				data.setAccessible(true);
				var natural = com.babyoil.PlagueData.class.getDeclaredField("natural");
				natural.setAccessible(true);
				natural.set(data.invoke(null, s.overworld()), true);
			} catch (ReflectiveOperationException e) {
				throw new AssertionError(e);
			}
			((net.minecraft.world.level.storage.ServerLevelData) s.overworld().getLevelData()).setGameTime(13000);
		});
		context.waitTicks(150);
		must(on(l -> all(l, Mob.class).stream().filter(Story::turned).map(m -> m.getType().toShortString()).toList()).equals(List.of("cow")), "it begins with one cow behind him");
		must(on(l -> net.minecraft.advancements.criterion.NbtPredicate.getEntityTagToCompare(all(l, Mob.class).stream().filter(Story::turned).findFirst().orElseThrow()).getBooleanOr("babyoil", false)), "it is written down");
		order("summon sheep 5 -60 5 {babyoil:1b}");
		context.waitTicks(3);
		must(on(l -> all(l, net.minecraft.world.entity.animal.sheep.Sheep.class).stream().allMatch(Story::turned)), "and read");
	}

	private void spread() {
		order("fill -5 -60 5 5 -60 13 oak_fence hollow");
		order("fill -4 -60 6 4 -60 12 air");
		for (String one : List.of("cow -2 -60 8 {Tags:[\"first\"]}", "cow 2 -60 9", "pig 0 -60 9", "sheep 1 -60 11", "chicken -1 -60 7", "villager 3 -60 7", "iron_golem -3 -60 11", "cow 0 -60 7 {Age:-24000}", "villager 2 -60 11 {Age:-24000}")) {
			order("summon " + one);
		}
		order("tp @p 0.5 -58 1.5 0 20");
		context.waitTicks(20);
		order("babyoil turn @e[tag=first]");
		context.waitTicks(16);
		picture("spread_1_turning");
		context.waitTicks(8);
		picture("spread_2_skull");
		context.waitTicks(10);
		order("babyoil speed 6");
		for (int i = 0; i < 40 && on(l -> all(l, Mob.class).stream().filter(Story::turned).count()) < 7; i++) {
			context.waitTicks(20);
		}
		context.waitTicks(40);
		picture("spread_3_all");
		must(on(l -> all(l, Mob.class).stream().filter(m -> !m.isBaby()).allMatch(Story::turned)), "all grown ones have turned");
		must(on(l -> all(l, Mob.class).stream().filter(Mob::isBaby).noneMatch(Story::turned)), "no young one has turned");
		order("babyoil stare");
		context.waitTicks(30);
		picture("spread_4_stare");
	}

	private double slides(String floor) {
		order("fill -2 -60 -2 2 -60 38 " + floor);
		order("tp @p 0.5 -60 0.5 0 0");
		context.waitTicks(5);
		context.getInput().holdKey(o -> o.keyUp);
		context.waitTicks(25);
		context.getInput().releaseKey(o -> o.keyUp);
		double from = on(l -> player(l).getZ());
		context.waitTicks(40);
		return on(l -> player(l).getZ()) - from;
	}

	private void oil() {
		double bare = slides("air"), oil = slides("babyoil:puddle");
		must(oil > bare + 3, "one slides on oil: " + bare + " and " + oil);
		order("fill -5 -60 -5 5 -60 38 air");
		order("setblock -1 -60 4 babyoil:baby_oil[facing=north]");
		order("setblock 0 -60 5 babyoil:baby_oil[facing=west]");
		order("setblock 1 -60 4 babyoil:baby_oil[facing=east]");
		order("setblock 2 -60 4 babyoil:baby_oil[facing=south]");
		order("tp @p 0.5 -60 0.5 0 25");
		order("give @p babyoil:baby_oil 16");
		context.waitTicks(10);
		picture("oil_1_bottles");
		order("fill -5 -60 -5 5 -60 38 air");
		order("summon pig 1 -60 6");
		order("summon cow 0 -60 7 {Age:-24000}");
		context.waitTicks(3);
		order("tp @p 0.5 -60 0.5 0 5");
		context.waitTicks(3);
		world.getServer().runOnServer(s -> {
			ServerPlayer p = player(s.overworld());
			p.getMainHandItem().use(s.overworld(), p, InteractionHand.MAIN_HAND);
		});
		context.waitTicks(5);
		picture("oil_2_thrown");
		context.waitTicks(40);
		must(on(l -> blocks(l, BabyOil.PUDDLE, 16)) > 10, "a thrown bottle makes a puddle");
		must(on(l -> all(l, Mob.class).stream().anyMatch(Story::turned)), "it turns whom it hits");
		must(on(l -> all(l, Mob.class).stream().filter(Mob::isBaby).noneMatch(Story::turned)), "but not a calf");
		order("tp @p 0.5 -58 2.5 0 40");
		context.waitTicks(5);
		picture("oil_3_puddle");
		order("item replace entity @p weapon.mainhand with babyoil:soap 16");
		context.waitTicks(5);
		world.getServer().runOnServer(s -> {
			Mob pig = all(s.overworld(), Mob.class).stream().filter(Story::turned).findFirst().orElseThrow();
			ServerPlayer p = player(s.overworld());
			p.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, pig.position());
			p.getMainHandItem().use(s.overworld(), p, InteractionHand.MAIN_HAND);
		});
		context.waitTicks(9);
		picture("oil_4_soap");
		context.waitTicks(40);
		must(on(l -> all(l, Mob.class).stream().noneMatch(Story::turned)), "soap cures");
		picture("oil_5_clean");
		order("give @p babyoil:baby_oil 2");
		must(on(l -> l.getServer().getRecipeManager().getRecipes().stream().anyMatch(r -> r.id().identifier().equals(BabyOil.id("soap")))), "there is the recipe of soap");
		context.runOnClient(c -> c.setScreen(new net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen(c.player, c.player.connection.enabledFeatures(), true)));
		context.waitTicks(5);
		must(context.computeOnClient(c -> net.minecraft.core.registries.BuiltInRegistries.CREATIVE_MODE_TAB.stream().anyMatch(t -> t.getDisplayItems().stream().anyMatch(i -> i.is(BabyOil.SOAP)))), "it is in the creative menu");
		context.runOnClient(c -> c.setScreen(null));
	}

	private void village() {
		order("fill -5 -60 6 5 -56 14 oak_planks hollow");
		order("fill -4 -60 6 4 -57 6 air");
		order("setblock 0 -60 12 red_bed[facing=south,part=foot]");
		order("setblock 0 -60 13 red_bed[facing=south,part=head]");
		order("setblock -3 -57 10 wall_torch[facing=east]");
		order("setblock 3 -57 10 wall_torch[facing=west]");
		order("summon villager 1 -60 10 {VillagerData:{profession:\"minecraft:farmer\",level:2,type:\"minecraft:plains\"}}");
		order("summon iron_golem -3 -60 4");
		context.waitTicks(100);
		String before = on(l -> all(l, Villager.class).getFirst().getOffers().stream().map(o -> o.getResult().toString()).toList().toString());
		must(!before.contains("babyoil"), "a farmer sells: " + before);
		order("babyoil stage 2");
		order("babyoil speed 20");
		order("babyoil turn @e[type=!player]");
		context.waitTicks(700);
		order("tp @p 0.5 -59 2.5 0 15");
		context.waitTicks(10);
		picture("village_1_house");
		must(on(l -> blocks(l, BabyOil.BOTTLE, 16)) > 15, "there are bottles in the house: " + on(l -> blocks(l, BabyOil.BOTTLE, 16)));
		must(on(l -> all(l, Villager.class).getFirst().getOffers().stream().allMatch(o -> o.getResult().is(BabyOil.OIL) || o.getCostA().is(BabyOil.OIL))), "it sells nothing but oil");
		world.getServer().runOnServer(s -> {
			Villager villager = all(s.overworld(), Villager.class).getFirst();
			villager.snapTo(0.5, -60, 5.5, 180, 0);
			player(s.overworld()).interactOn(villager, InteractionHand.MAIN_HAND, villager.position());
		});
		context.waitTicks(10);
		picture("village_2_trade");
		world.getServer().runOnServer(s -> player(s.overworld()).closeContainer());
		order("babyoil speed 0");
		order("kill @e[type=item]");
		world.getServer().runOnServer(s -> {
			IronGolem golem = all(s.overworld(), IronGolem.class).getFirst();
			golem.snapTo(0.5, -60, 5.5, 180, 0);
			ServerPlayer p = player(s.overworld());
			p.teleportTo(0.5, -60, 0.5);
			p.setYRot(0);
		});
		order("fill -6 -60 1 6 -56 14 air");
		order("tp @p 0.5 -60 0.5 0 -5");
		world.getServer().runOnServer(s -> {
			IronGolem golem = all(s.overworld(), IronGolem.class).getFirst();
			com.babyoil.Village.holdsOut(golem, Turned.of(golem).babyoil$state());
		});
		context.waitTicks(30);
		picture("village_3_golem");
		context.waitTicks(100);
		must(on(l -> !all(l, net.minecraft.world.entity.item.ItemEntity.class).isEmpty() || player(l).getInventory().contains(new net.minecraft.world.item.ItemStack(BabyOil.OIL))), "the golem gives a bottle");
		order("babyoil cure");
		context.waitTicks(40);
		String after = on(l -> all(l, Villager.class).getFirst().getOffers().stream().map(o -> o.getResult().toString()).toList().toString());
		must(after.equals(before), "cured, it sells what it did: " + after);
	}

	private void night() {
		order("gamemode survival @p");
		order("effect give @p resistance infinite 2 true");
		order("babyoil speed 0");
		order("babyoil stage 2");
		for (String one : List.of("cow 0 -60 22", "villager 4 -60 24", "pig -4 -60 23", "iron_golem -7 -60 27", "sheep 7 -60 26", "zombie 2 -60 28 {IsBaby:0b}")) {
			order("summon " + one);
		}
		order("babyoil turn @e[type=!player]");
		context.waitTicks(40);
		order("tp @p 0.5 -60 0.5 0 0");
		order("time set 15000");
		context.waitTicks(20);
		for (int look = 1; look <= 4; look++) {
			List<Double> far = on(l -> all(l, Mob.class).stream().map(m -> m.getZ()).toList());
			context.waitTicks(25);
			List<Double> still = on(l -> all(l, Mob.class).stream().map(m -> m.getZ()).toList());
			must(java.util.stream.IntStream.range(0, far.size()).allMatch(i -> far.get(i) < 2 || far.get(i).equals(still.get(i))), "looked at, they stand: " + far + still);
			context.waitTicks(5);
			picture("night_" + look);
			order("tp @p 0.5 -60 0.5 180 0");
			context.waitTicks(look == 4 ? 60 : 22);
			if (look < 4) {
				order("tp @p 0.5 -60 0.5 0 0");
				context.waitTicks(5);
				List<Double> nearer = on(l -> all(l, Mob.class).stream().map(m -> m.getZ()).toList());
				must(nearer.stream().mapToDouble(d -> d).sum() < still.stream().mapToDouble(d -> d).sum() - 6, "not looked at, they come: " + nearer);
			}
		}
		must(on(l -> player(l).getHealth() < 20), "and then it hurts: " + on(l -> player(l).getHealth()));
		// one who was locked in
		on(l -> {
			away(l);
			return 0;
		});
		order("fill -3 -61 8 3 -56 14 oak_planks hollow");
		order("setblock 0 -60 8 oak_door[facing=north,half=lower]");
		order("setblock 0 -59 8 oak_door[facing=north,half=upper]");
		order("summon villager 0 -60 12");
		order("babyoil turn @e[type=villager]");
		order("tp @p 0.5 -60 0.5 180 0");
		context.waitTicks(130);
		order("tp @p 0.5 -60 0.5 0 0");
		context.waitTicks(6);
		picture("night_5_door");
		must(on(l -> all(l, Villager.class).getFirst().getZ()) < 7, "it opens the door");
	}

	private void rain() {
		order("fill -12 -61 8 12 -61 14 water");
		order("babyoil stage 3");
		order("weather rain");
		order("summon cow 3 -60 6");
		order("babyoil turn @e[type=cow]");
		order("tp @p 0.5 -59 -2.5 0 12");
		context.waitTicks(900);
		picture("rain_1");
		must(on(l -> blocks(l, BabyOil.POOL, 16)) > 20, "the river turns: " + on(l -> blocks(l, BabyOil.POOL, 16)));
		must(on(l -> blocks(l, BabyOil.PUDDLE, 24)) > 20, "it rains oil: " + on(l -> blocks(l, BabyOil.PUDDLE, 24)));
		order("weather clear");
		context.waitTicks(100);
		order("tp @p 0.5 -58 2.5 0 30");
		context.waitTicks(5);
		picture("rain_2_river");
	}

	private void golem() {
		order("gamemode survival @p");
		order("effect give @p resistance infinite 2 true");
		for (int i = 0; i < 8; i++) {
			order("summon " + List.of("cow", "pig", "sheep", "villager").get(i % 4) + " " + (i * 3 - 10) + " -60 " + (18 + i % 3 * 2));
		}
		order("babyoil stage 3");
		order("babyoil turn @e[type=!player]");
		order("fill 6 -60 4 8 -60 6 babyoil:baby_oil");
		context.waitTicks(40);
		order("babyoil golem");
		context.waitTicks(20);
		world.getServer().runOnServer(s -> {
			ServerPlayer p = player(s.overworld());
			p.connection.teleport(p.getX(), p.getY(), p.getZ(), yaw(p, all(s.overworld(), OilGolem.class).getFirst()), -8);
		});
		context.waitTicks(3);
		picture("golem_1_rises");
		context.waitTicks(45);
		picture("golem_2_stands");
		int thrown = 0;
		boolean strikes = false, throwing = false;
		for (int i = 0; i < 500 && !(strikes && throwing); i++) {
			context.waitTicks(1);
			if (i % 5 == 0) {
				world.getServer().runOnServer(s -> {
					ServerPlayer p = player(s.overworld());
					p.connection.teleport(p.getX(), p.getY(), p.getZ(), yaw(p, all(s.overworld(), OilGolem.class).getFirst()), -8);
				});
			}
			if (!throwing && !on(l -> all(l, com.babyoil.Thrown.Oil.class).isEmpty())) {
				throwing = true;
				context.waitTicks(3);
				picture("golem_3_throws");
			}
			if (!strikes && on(l -> all(l, OilGolem.class).getFirst().strike(0) > 0)) {
				strikes = true;
				context.waitTicks(5);
				picture("golem_4_lifts");
				context.waitTicks(10);
				picture("golem_5_strikes");
			}
		}
		must(strikes && throwing, "it strikes and throws");
		must(on(l -> player(l).getHealth() < 20), "that hurts: " + on(l -> player(l).getHealth()));
		order("gamemode creative @p");
		order("item replace entity @p weapon.mainhand with babyoil:soap 64");
		int soaps = 0;
		while (on(l -> !all(l, OilGolem.class).isEmpty()) && soaps++ < 30) {
			if (soaps == 9) {
				order("tp @p 0.5 -59 -8.5 0 0");
			}
			world.getServer().runOnServer(s -> {
				ServerPlayer p = player(s.overworld());
				OilGolem golem = all(s.overworld(), OilGolem.class).getFirst();
				p.connection.teleport(p.getX(), p.getY(), p.getZ(), yaw(p, golem), -8);
				p.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, golem.position().add(0, 3, 0));
				p.getMainHandItem().use(s.overworld(), p, InteractionHand.MAIN_HAND);
			});
			context.waitTicks(soaps == 1 ? 12 : 20);
			if (soaps == 1) {
				picture("golem_6_soap");
			}
		}
		must(soaps <= 20, "so many soaps: " + soaps);
		picture("golem_7_bursts");
		context.waitTicks(20);
		picture("golem_8_wave");
		context.waitTicks(150);
		must(on(l -> all(l, Mob.class).stream().noneMatch(Story::turned)), "all are cured");
		must(on(l -> blocks(l, BabyOil.BOTTLE, 30) + blocks(l, BabyOil.PUDDLE, 30)) == 0, "there is no oil left");
		context.waitTicks(200);
		picture("golem_9_hand");
		context.runOnClient(c -> c.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
		context.waitTicks(10);
		picture("golem_10_me");
		must(on(l -> turned(player(l))), "he has it himself");
	}

	private static float yaw(Entity from, Entity to) {
		return (float) Math.toDegrees(Math.atan2(to.getZ() - from.getZ(), to.getX() - from.getX())) - 90;
	}
}
