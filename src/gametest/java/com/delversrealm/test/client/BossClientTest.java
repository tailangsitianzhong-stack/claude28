package com.delversrealm.test.client;

import static com.delversrealm.test.client.DungeonClientTest.check;
import static com.delversrealm.test.client.DungeonClientTest.dungeon;
import static com.delversrealm.test.client.DungeonClientTest.enter;
import static com.delversrealm.test.client.DungeonClientTest.enterRoom;
import static com.delversrealm.test.client.DungeonClientTest.monsters;
import static com.delversrealm.test.client.DungeonClientTest.player;
import static com.delversrealm.test.client.DungeonClientTest.waitUntil;

import com.delversrealm.companion.CompanionItems;
import com.delversrealm.dungeon.Bestiary;
import com.delversrealm.block.DungeonTrapBlock;
import com.delversrealm.dungeon.DungeonBuilder;
import com.delversrealm.dungeon.DungeonData;
import com.delversrealm.dungeon.DungeonData.Dungeon;
import com.delversrealm.dungeon.DungeonLayout;
import com.delversrealm.dungeon.DungeonLayout.Room;
import com.delversrealm.block.ModBlocks;
import net.minecraft.world.phys.Vec3;
import com.delversrealm.dungeon.DungeonTheme;
import com.delversrealm.dungeon.Tide;
import com.delversrealm.dungeon.Dungeons;
import com.delversrealm.dungeon.EnemyRole;
import com.delversrealm.enemy.Boss;
import com.delversrealm.item.ModItems;
import com.delversrealm.world.ModDimensions;
import java.util.Set;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Fights the boss of every theme: phases, helpers, the attacking floor, running away, and the reward. */
public class BossClientTest implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext context) {
		if (!CavernsClientTest.enabled("boss")) {
			return;
		}
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			TestServerContext server = world.getServer();
			for (String cmd : new String[] {"gamerule spawn_mobs false", "difficulty normal"}) {
				server.runCommand(cmd);
			}
			BlockPos altar = DungeonClientTest.findAltar(context, world, server);
			BlockPos base = server.computeOnServer(s -> DungeonData.get(s).altars().get(0).base().orElseThrow());
			Direction facing = server.computeOnServer(s -> DungeonData.get(s).altars().get(0).facing());
			server.runCommand("gamemode survival @p");
			server.runCommand("effect give @p minecraft:resistance infinite 4 true");
			server.runCommand("effect give @p minecraft:fire_resistance infinite 0 true");
			for (DungeonTheme theme : DungeonTheme.ORDINARY) {
				boss(context, world, server, altar, base, facing, theme);
			}
			server.runOnServer(s -> check(player(s).getInventory().countItem(CompanionItems.PARTY_CHARTER) == DungeonTheme.ORDINARY.size(), "a charter for each boss"));
		}
	}

	private static Room tidal(DungeonLayout plan) {
		return plan.rooms.stream().filter(r -> Tide.comesTo(plan, r) && r.depth() > 2).findFirst().orElse(null);
	}

	private static long seed(DungeonTheme theme) {
		long seed = 500;
		while (DungeonLayout.generate(seed).theme != theme || theme == DungeonTheme.OCEAN && tidal(DungeonLayout.generate(seed)) == null) {
			seed++;
		}
		return seed;
	}

	private static Room last(MinecraftServer s) {
		return dungeon(s).layout().last();
	}

	static Mob boss(MinecraftServer s) {
		return monsters(s).stream().filter(EnemyRole.BOSS::isRoleOf).findFirst().orElse(null);
	}

	/** The crystals that drain life. */
	private static java.util.List<BlockPos> leeches(MinecraftServer s) {
		java.util.List<BlockPos> found = new java.util.ArrayList<>();
		for (BlockPos pos : BlockPos.betweenClosed(last(s).inside(dungeon(s).origin()))) {
			if (s.getLevel(Dungeons.DUNGEON).getBlockState(pos).is(ModBlocks.LEECH_CRYSTAL)) {
				found.add(pos.immutable());
			}
		}
		return found;
	}

	/** Blocks of the floor that are attacking (or about to) with at least this phase. */
	static int attacking(MinecraftServer s, int phase) {
		BlockPos c = dungeon(s).origin().offset(last(s).floor());
		int n = 0;
		for (BlockPos pos : BlockPos.betweenClosed(c.offset(-last(s).hx(), -1, -last(s).hz()), c.offset(last(s).hx(), -1, last(s).hz()))) {
			BlockState state = s.getLevel(Dungeons.DUNGEON).getBlockState(pos);
			n += state.getBlock() instanceof DungeonTrapBlock && state.getValue(DungeonTrapBlock.PHASE) >= phase ? 1 : 0;
		}
		return n;
	}

	/** The player, who moves on the client, is carried along as well; less while sneaking. */
	private static void current(ClientGameTestContext context, TestServerContext server) {
		double[] carried = new double[2];
		for (int sneaking = 0; sneaking < 2; sneaking++) {
			boolean sneak = sneaking == 1;
			context.runOnClient(client -> client.options.keyShift.setDown(sneak));
			waitUntil(context, server, 300, "between two flows", s -> Math.floorMod(s.getLevel(Dungeons.DUNGEON).getGameTime(), DungeonTrapBlock.Current.CYCLE) < 10);
			Vec3 start = server.computeOnServer(s -> {
				BlockPos c = dungeon(s).origin().offset(dungeon(s).layout().entrance().floor());
				for (BlockPos pos : BlockPos.betweenClosed(c.offset(-1, -1, -3), c.offset(1, -1, 3))) {
					s.getLevel(Dungeons.DUNGEON).setBlock(pos, ModBlocks.CURRENT_VENT.defaultBlockState().setValue(DungeonTrapBlock.THEME, 4)
							.setValue(DungeonTrapBlock.Current.FACING, Direction.SOUTH), 3);
				}
				player(s).teleportTo(player(s).level(), c.getX() + 0.5, c.getY(), c.getZ() - 2.5, Set.of(), 0.0f, 35.0f, true);
				return new Vec3(c.getX() + 0.5, c.getY(), c.getZ() - 2.5);
			});
			waitUntil(context, server, 200, "it flows", s -> Math.floorMod(s.getLevel(Dungeons.DUNGEON).getGameTime(), DungeonTrapBlock.Current.CYCLE) >= 70);
			context.waitTicks(10);
			if (!sneak) {
				context.takeScreenshot("ocean_current");
			}
			context.waitTicks(20);
			carried[sneaking] = server.computeOnServer(s -> player(s).getZ() - start.z);
		}
		context.runOnClient(client -> client.options.keyShift.setDown(false));
		System.out.println("[boss] the current carried the player " + carried[0] + ", sneaking " + carried[1]);
		check(carried[0] > 3.0 && carried[1] < carried[0] / 2.0, "carried along: " + carried[0] + ", sneaking " + carried[1]);
	}

	/** In a room with a tide the water comes, monsters still find a place in it, and in the end the floor is dry. */
	private static void tide(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server) {
		int index = server.computeOnServer(s -> tidal(dungeon(s).layout()).index());
		server.runOnServer(s -> enterRoom(s, dungeon(s).layout().rooms.get(index)));
		waitUntil(context, server, 300, "monsters", s -> !monsters(s).isEmpty());
		context.takeScreenshot("ocean_tide_low");
		waitUntil(context, server, 400, "high tide", s -> wet(s, index) > 50);
		context.waitTicks(20);
		world.getClientLevel().waitForChunksRender();
		context.takeScreenshot("ocean_tide_high");
		server.runOnServer(s -> monsters(s).forEach(Mob::discard));
		context.waitTicks(60);
		server.runOnServer(s -> {
			check(wet(s, index) > 50 && !monsters(s).isEmpty(), "the next wave appears in the water");
			s.getCommands().performPrefixedCommand(s.createCommandSourceStack(), "gamemode spectator @p");
			Room room = dungeon(s).layout().rooms.get(index);
			BlockPos c = dungeon(s).origin().offset(room.floor()).offset(-room.hx() + 2, room.height() - 2, -room.hz() + 2);
			player(s).teleportTo(player(s).level(), c.getX(), c.getY(), c.getZ(), Set.of(), -45.0f, 30.0f, true);
		});
		context.waitTicks(10);
		context.takeScreenshot("ocean_tide_overview");
		server.runCommand("gamemode survival @p");
		server.runOnServer(s -> enterRoom(s, dungeon(s).layout().rooms.get(index)));
		for (int i = 0; i < 40 && !server.computeOnServer(s -> dungeon(s).cleared(index)); i++) {
			server.runOnServer(s -> monsters(s).forEach(Mob::discard));
			context.waitTicks(10);
		}
		server.runOnServer(s -> check(dungeon(s).cleared(index) && wet(s, index) == 0, "dry after the fight: " + wet(s, index)));
	}

	/** Puts a pig {@code up} blocks above the first of the glowing blocks of the floor. */
	private static BlockPos victim(MinecraftServer s, double up, String tag) {
		BlockPos c = dungeon(s).origin().offset(last(s).floor());
		for (BlockPos pos : BlockPos.betweenClosed(c.offset(-11, -1, -11), c.offset(11, -1, 11))) {
			if (DungeonTrapBlock.isArmed(s.getLevel(Dungeons.DUNGEON).getBlockState(pos))) {
				Mob pig = EntityType.PIG.create(s.getLevel(Dungeons.DUNGEON), EntitySpawnReason.TRIGGERED);
				pig.snapTo(pos.getX() + 0.5, pos.getY() + 1.0 + up, pos.getZ() + 0.5);
				pig.setNoAi(true);
				pig.addTag(tag);
				s.getLevel(Dungeons.DUNGEON).addFreshEntity(pig);
				return pos.immutable();
			}
		}
		throw new AssertionError("nothing glows");
	}

	private static long unhurt(MinecraftServer s, String tag) {
		return s.getLevel(Dungeons.DUNGEON).getEntitiesOfClass(Mob.class, last(s).inside(dungeon(s).origin()),
				m -> m.entityTags().contains(tag) && m.getHealth() == m.getMaxHealth()).size();
	}

	private static int wet(MinecraftServer s, int index) {
		Room room = dungeon(s).layout().rooms.get(index);
		BlockPos c = dungeon(s).origin().offset(room.floor());
		int n = 0;
		for (BlockPos pos : BlockPos.betweenClosed(c.offset(-room.hx(), 0, -room.hz()), c.offset(room.hx(), 0, room.hz()))) {
			n += s.getLevel(Dungeons.DUNGEON).getBlockState(pos).is(Blocks.WATER) ? 1 : 0;
		}
		return n;
	}

	private static void boss(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server, BlockPos altar, BlockPos base,
			Direction facing, DungeonTheme theme) {
		server.runOnServer(s -> {
			BlockPos front = base.relative(facing, 3);
			player(s).teleportTo(s.getLevel(ModDimensions.CRYSTAL_CAVERNS), front.getX() + 0.5, front.getY(), front.getZ() + 0.5, Set.of(), 0.0f, 0.0f, true);
			check(Dungeons.open(s.getLevel(ModDimensions.CRYSTAL_CAVERNS), altar, seed(theme)).isEmpty(), "opens");
		});
		waitUntil(context, server, 400, "the gate opens", s -> dungeon(s).phase() == DungeonData.Phase.OPEN);
		enter(context, server, base, facing);
		if (theme == DungeonTheme.OCEAN) {
			current(context, server);
			tide(context, world, server);
		}
		int index = server.computeOnServer(s -> last(s).index());
		server.runOnServer(s -> enterRoom(s, last(s)));
		waitUntil(context, server, 300, "the boss of " + theme, s -> boss(s) != null);
		context.waitTicks(10);
		world.getClientLevel().waitForChunksRender();
		context.takeScreenshot("boss_" + theme.id + "_0_appearing");
		server.runOnServer(s -> {
			float before = boss(s).getHealth();
			check(((Boss) boss(s)).isAppearing(), "it takes its time to appear");
			boss(s).hurtServer(player(s).level(), player(s).damageSources().playerAttack(player(s)), 50.0f);
			check(boss(s).getHealth() == before, "cannot be hurt until it stands there");
		});
		waitUntil(context, server, 120, "it has appeared", s -> !((Boss) boss(s)).isAppearing());
		context.takeScreenshot("boss_" + theme.id + "_1");
		server.runOnServer(s -> {
			Mob boss = boss(s);
			System.out.println("[boss] " + theme.id + ": " + boss.getType() + " health " + boss.getMaxHealth() + " size " + boss.getBbWidth() + " x " + boss.getBbHeight());
			check(boss.getHealth() == boss.getMaxHealth() && boss.getMaxHealth() >= 200, "a lot of health");
			check(attacking(s, 0) == 0, "the floor is quiet at first");
			boss.setHealth(boss.getMaxHealth() * 0.6f);
		});

		waitUntil(context, server, 20, "a shield", s -> boss(s).isInvulnerable());
		server.runOnServer(s -> {
			float before = boss(s).getHealth();
			boss(s).hurtServer(player(s).level(), player(s).damageSources().playerAttack(player(s)), 50.0f);
			check(boss(s).getHealth() == before, "cannot be hurt right now");
		});
		// at once from the room, or after its call when the boss brings its own
		waitUntil(context, server, 100, "helpers come", s -> monsters(s).size() >= 3);
		waitUntil(context, server, 80, "the shield ends", s -> !boss(s).isInvulnerable());
		if (theme == DungeonTheme.BLOOD) {
			waitUntil(context, server, 60, "crystals grow", s -> leeches(s).size() == 2);
			context.takeScreenshot("boss_blood_1_crystals");
			server.runOnServer(s -> check(DungeonTrapBlock.disarm(s.getLevel(Dungeons.DUNGEON), leeches(s).get(0)), "it breaks"));
			waitUntil(context, server, 40, "the broken one is gone", s -> leeches(s).size() == 1);
		}

		waitUntil(context, server, 300, "the floor lights up", s -> attacking(s, 1) > 0);
		// somebody who stays where it glows
		BlockPos glowing = server.computeOnServer(s -> victim(s, 0.0, "victim"));
		context.waitTicks(4);
		context.takeScreenshot("boss_" + theme.id + "_2_warning");
		waitUntil(context, server, 60, "the floor attacks", s -> attacking(s, 2) > 0);
		server.runOnServer(s -> check(s.getLevel(Dungeons.DUNGEON).getEntitiesOfClass(Mob.class, last(s).inside(dungeon(s).origin()),
				m -> m.entityTags().contains("victim") && m.getHealth() == m.getMaxHealth()).isEmpty(), "it hurts at " + glowing));
		context.waitTicks(3);
		context.takeScreenshot("boss_" + theme.id + "_3_strike");
		waitUntil(context, server, 60, "the floor calms down", s -> attacking(s, 0) == 0);

		if (theme == DungeonTheme.RUINS) {
			// running away while the floor attacks: everything starts over
			waitUntil(context, server, 300, "the floor lights up again", s -> attacking(s, 1) > 0);
			server.runOnServer(s -> {
				BlockPos out = DungeonBuilder.arrival(dungeon(s).origin(), dungeon(s).layout().entrance());
				player(s).teleportTo(out.getX() + 0.5, out.getY(), out.getZ() + 0.5);
			});
			waitUntil(context, server, 200, "the room resets", s -> dungeon(s).state(index) == Dungeon.WAITING);
			server.runOnServer(s -> {
				check(attacking(s, 0) == 0, "the floor is put back");
				enterRoom(s, last(s));
			});
			// the one from before may still be there for a moment, until the new fight notices it
			waitUntil(context, server, 300, "the boss is back", s -> boss(s) instanceof Boss again && again.isAppearing());
			server.runOnServer(s -> {
				check(boss(s).getHealth() == boss(s).getMaxHealth(), "in full health");
				check(monsters(s).size() == 1, "and nobody else is left from before: " + monsters(s));
			});
		}

		// the last phase, reached from wherever it is: one phase at a time
		server.runOnServer(s -> boss(s).setHealth(boss(s).getMaxHealth() * 0.2f));
		int half = 23 * 23 / 2;
		waitUntil(context, server, 1000, "strips across the room", s -> attacking(s, 1) > 100);
		int cells = server.computeOnServer(s -> attacking(s, 1));
		// the great wave of the sea leaves only two lanes, but it takes its time
		check(cells < (theme == DungeonTheme.OCEAN ? 23 * 23 * 3 / 4 : half + 40), "part of the floor stays safe: " + cells);
		context.waitTicks(4);
		context.takeScreenshot("boss_" + theme.id + "_4_strips");
		if (theme == DungeonTheme.STORM) {
			waitUntil(context, server, 60, "lightning on half of the floor", s -> attacking(s, 2) > 100);
			// where it does not glow now, it will in a moment
			server.runOnServer(s -> {
				BlockPos c = dungeon(s).origin().offset(last(s).floor());
				ServerLevel level = s.getLevel(Dungeons.DUNGEON);
				for (BlockPos pos : BlockPos.betweenClosed(c.offset(-7, -1, -7), c.offset(7, -1, 7))) {
					if (!(level.getBlockState(pos).getBlock() instanceof DungeonTrapBlock) && level.getBlockState(pos).isSolidRender() && level.getBlockState(pos.above()).isAir()) {
						Mob pig = EntityType.PIG.create(level, EntitySpawnReason.TRIGGERED);
						pig.snapTo(pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5);
						pig.setNoAi(true);
						pig.addTag("answered");
						level.addFreshEntity(pig);
						return;
					}
				}
				throw new AssertionError("no safe square");
			});
			context.takeScreenshot("boss_storm_4_lightning");
			waitUntil(context, server, 40, "the other squares", s -> attacking(s, 0) > 100 && attacking(s, 2) == 0);
			server.runOnServer(s -> check(unhurt(s, "answered") == 1, "safe the first time"));
			context.waitTicks(4);
			context.takeScreenshot("boss_storm_4_others");
			waitUntil(context, server, 60, "they are struck", s -> attacking(s, 2) > 100);
			server.runOnServer(s -> check(unhurt(s, "answered") == 0, "but not the second"));
			waitUntil(context, server, 60, "the floor calms down", s -> attacking(s, 0) == 0);
		}
		if (theme == DungeonTheme.OCEAN) {
			server.runOnServer(s -> {
				victim(s, 0.0, "stands");
				victim(s, 0.6, "jumps");
			});
			waitUntil(context, server, 60, "the wave comes", s -> attacking(s, 2) > 0);
			context.waitTicks(20);
			int crest = server.computeOnServer(s -> attacking(s, 2));
			check(crest > 0 && crest < 70, "only a few rows at a time: " + crest);
			// while nobody is there for a moment, everything stands still for the picture
			server.runOnServer(s -> {
				s.getCommands().performPrefixedCommand(s.createCommandSourceStack(), "gamemode spectator @p");
				BlockPos c = dungeon(s).origin().offset(last(s).floor());
				player(s).teleportTo(player(s).level(), c.getX() - 8, c.getY() + 12, c.getZ() - 8, Set.of(), -45.0f, 45.0f, true);
			});
			context.waitTicks(12);
			context.takeScreenshot("boss_ocean_4_wave");
			server.runCommand("gamemode survival @p");
			server.runOnServer(s -> enterRoom(s, last(s)));
			waitUntil(context, server, 100, "it has passed", s -> attacking(s, 0) == 0);
			server.runOnServer(s -> {
				check(unhurt(s, "stands") == 0, "it hits who stands in its way");
				check(unhurt(s, "jumps") == 1, "and rolls away below who jumps");
			});
		}
		waitUntil(context, server, 200, "a healer comes", s -> monsters(s).stream().anyMatch(EnemyRole.SUPPORT::isRoleOf));
		server.runOnServer(s -> {
			boss(s).setInvulnerable(false);
			boss(s).kill(s.getLevel(Dungeons.DUNGEON));
		});
		context.waitTicks(10);
		server.runOnServer(s -> {
			check(!dungeon(s).cleared(index), "it is still falling");
			check(monsters(s).stream().noneMatch(Mob::isAlive) && attacking(s, 0) == 0 && leeches(s).isEmpty(), "its helpers and the floor gave up");
		});
		context.waitTicks(45);
		context.takeScreenshot("boss_" + theme.id + "_5_falling");
		waitUntil(context, server, 100, "victory", s -> dungeon(s).cleared(index) && dungeon(s).completed());
		server.runOnServer(s -> {
			ServerLevel level = s.getLevel(Dungeons.DUNGEON);
			ServerPlayer p = player(s);
			check(attacking(s, 0) == 0, "the floor is safe");
			check(level.getEntitiesOfClass(Mob.class, last(s).inside(dungeon(s).origin()).inflate(3.0), m -> m instanceof Enemy && m.isAlive()).isEmpty(), "no enemies are left");
			int cores = 0;
			for (BlockPos pos : BlockPos.betweenClosed(last(s).inside(dungeon(s).origin()))) {
				if (level.getBlockState(pos).is(Blocks.CHEST) && level.getBlockEntity(pos) instanceof RandomizableContainerBlockEntity chest) {
					cores += chest.countItem(ModItems.DRILL_CORE);
				}
			}
			check(cores >= 1, "drill cores in the chest");
			check(p.getInventory().countItem(CompanionItems.PARTY_CHARTER) == DungeonTheme.ORDINARY.indexOf(theme) + 1, "a charter for the first victory");
			check(java.util.Arrays.stream(Bestiary.Entry.values()).filter(e -> e.boss && e.theme == theme).allMatch(e -> Bestiary.hasBeaten(p, e)), "the guide knows it is beaten");
			System.out.println("[boss] " + theme.id + " beaten, cores " + cores);
		});
		context.waitTicks(10);
		context.takeScreenshot("boss_" + theme.id + "_6_reward");
		server.runOnServer(s -> {
			BlockPos front = base.relative(facing, 3);
			player(s).teleportTo(s.getLevel(ModDimensions.CRYSTAL_CAVERNS), front.getX() + 0.5, front.getY(), front.getZ() + 0.5, Set.of(), 0.0f, 0.0f, true);
			Dungeons.startClosing(s.getLevel(ModDimensions.CRYSTAL_CAVERNS), DungeonData.get(s), dungeon(s));
		});
		waitUntil(context, server, 800, "the dungeon is taken down", s -> dungeon(s) == null);
		context.waitFor(client -> client.level != null && client.level.dimension() == ModDimensions.CRYSTAL_CAVERNS && client.screen == null, 600);
	}
}
