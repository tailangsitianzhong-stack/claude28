package com.delversrealm.test.client;

import static com.delversrealm.test.client.AbyssClientTest.kingdom;
import static com.delversrealm.test.client.DungeonClientTest.check;
import static com.delversrealm.test.client.DungeonClientTest.companions;
import static com.delversrealm.test.client.DungeonClientTest.dungeon;
import static com.delversrealm.test.client.DungeonClientTest.enter;
import static com.delversrealm.test.client.DungeonClientTest.player;
import static com.delversrealm.test.client.DungeonClientTest.waitUntil;

import com.delversrealm.dungeon.Bestiary;
import com.delversrealm.block.ModBlocks;
import com.delversrealm.companion.CompanionContracts;
import com.delversrealm.companion.CompanionJob;
import com.delversrealm.dungeon.DungeonAltars;
import com.delversrealm.dungeon.DungeonData;
import com.delversrealm.dungeon.Dungeons;
import com.delversrealm.dungeon.Hollow;
import com.delversrealm.dungeon.SealedGate;
import com.delversrealm.enemy.DungeonMonster;
import com.delversrealm.enemy.ModEnemies;
import com.delversrealm.enemy.VoidGiant;
import com.delversrealm.enemy.VoidTitan;
import com.delversrealm.item.ModItems;
import com.delversrealm.item.SealedKey;
import com.delversrealm.ruins.AbyssSites;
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
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** Under the throne: a key that knows the way, the gate, the chamber with its pit, the fall, the cavern, home, and all over again. */
public class HollowClientTest implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext context) {
		if (!CavernsClientTest.enabled("hollow")) {
			return;
		}
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			TestServerContext server = world.getServer();
			for (String cmd : new String[] {"gamerule spawn_mobs false", "difficulty normal", "gamemode creative @p"}) {
				server.runCommand(cmd);
			}
			AbyssSites.Site site = server.computeOnServer(s -> AbyssSites.castle(kingdom(s), 0, 0));
			BlockPos base = site.altar();
			Direction facing = site.facing();
			Ear ear = Ear.open(context);
			key(context, server, base, facing);
			chamber(context, server);
			collapse(context, server);
			cavern(context, world, server);
			home(context, server, base);
			again(context, server, base, facing);
			ear.close(context, "hollow", Set.of("monster.hollow.thrown", "monster.hollow.rock"), "monster.sealed_gate.open", "monster.hollow.", "monster.void_giant.collapse", "monster.void_titan.rise", "monster.void_titan.shrink");
		}
	}

	static Hollow hollow(MinecraftServer s) {
		return new Hollow(s.getLevel(Dungeons.DUNGEON), dungeon(s).origin());
	}

	private static SealedGate gate(MinecraftServer s) {
		return s.getLevel(Dungeons.DUNGEON).getEntities(ModEnemies.SEALED_GATE, e -> true).stream().findFirst().orElse(null);
	}

	private static boolean inside(MinecraftServer s) {
		return dungeon(s) != null && player(s).level().dimension() == Dungeons.DUNGEON && hollow(s).bounds().contains(player(s).position());
	}

	static void view(TestServerContext server, double x, double y, double z, float yaw, float pitch) {
		server.runOnServer(s -> {
			Vec3 at = hollow(s).point(x, y, z);
			player(s).teleportTo(player(s).level(), at.x, at.y, at.z, Set.of(), yaw, pitch, true);
		});
	}

	static void key(ClientGameTestContext context, TestServerContext server, BlockPos base, Direction facing) {
		BlockPos altar = DungeonAltars.altarBlock(base, facing);
		server.runOnServer(s -> {
			BlockPos spot = base.relative(facing, 2);
			player(s).teleportTo(kingdom(s), spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, Set.of(), facing.getOpposite().toYRot(), 0.0f, true);
		});
		context.waitFor(client -> client.level != null && client.level.dimension() == ModDimensions.ABYSSAL_KINGDOM && client.screen == null, 2400);
		server.runCommand("gamemode survival @p");
		context.waitTicks(20);
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			CompanionContracts.recruit(kingdom(s), p, base.relative(facing, 3).getBottomCenter(), CompanionJob.WARRIOR);
			p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.SEALED_KEY));
			var hit = new BlockHitResult(altar.getCenter(), Direction.UP, altar, false);
			p.gameMode.useItemOn(p, p.level(), p.getMainHandItem(), InteractionHand.MAIN_HAND, hit);
			check(dungeon(s) == null, "a key that has never opened the gate opens nothing here");
			SealedKey.learn(p);
			p.gameMode.useItemOn(p, p.level(), p.getMainHandItem(), InteractionHand.MAIN_HAND, hit);
			check(dungeon(s) != null && SealedKey.is(p.getMainHandItem()), "it opens the way and is kept");
			check(dungeon(s).layout().rooms.size() == 1, "nothing but the way there");
		});
		waitUntil(context, server, 400, "the altar's gate opens", s -> dungeon(s).phase() == DungeonData.Phase.OPEN);
		context.waitTicks(40);
		enter(context, server, base, facing);
		waitUntil(context, server, 600, "the sealed gate is open", s -> gate(s) != null && gate(s).state() == SealedGate.State.OPEN);
		server.runOnServer(s -> {
			player(s).lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, gate(s).position().add(0.0, 3.0, 0.0));
			check(companions(s.getLevel(Dungeons.DUNGEON)).size() == 1, "the companion is here too");
		});
		context.waitTicks(60);
		context.takeScreenshot("hollow_1_antechamber");
	}

	static void go(ClientGameTestContext context, TestServerContext server) {
		waitUntil(context, server, 60, "its doors are out of the way", s -> gate(s).ticks(0.0f) > SealedGate.OPENS + 2);
		context.waitTicks(20); // whoever has just come through a gate and stands in the next one stays there
		server.runOnServer(s -> {
			player(s).setHealth(7.0f);
			Vec3 at = gate(s).position();
			player(s).teleportTo(at.x, at.y, at.z);
		});
		waitUntil(context, server, 300, "going in", HollowClientTest::inside);
	}

	private static void chamber(ClientGameTestContext context, TestServerContext server) {
		go(context, server);
		context.waitTicks(10);
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			check(hollow(s).inChamber(p.position()) && p.getHealth() == p.getMaxHealth(), "in the chamber, as good as new: " + p.getHealth());
			check(companions(p.level()).stream().anyMatch(c -> hollow(s).bounds().contains(c.position())), "the companion has come along");
			check(p.level().getBiome(p.blockPosition()).is(Hollow.BIOME), "its own air");
		});
		context.waitTicks(30);
		context.takeScreenshot("hollow_2_chamber");
		view(server, 9.0, Hollow.CHAMBER, 9.0, 35.0f, 32.0f);
		context.waitTicks(20);
		context.takeScreenshot("hollow_3_pit");
		view(server, 0.0, Hollow.CHAMBER, 15.0, 0.0f, 20.0f);
		float before = server.computeOnServer(s -> player(s).getHealth());
		waitUntil(context, server, 100, "thrown out of the pit", s -> player(s).getHealth() < before);
		context.waitTicks(3);
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			check(Math.abs(before - p.getHealth() - 8.0f) < 1.1f, "two fifths of the health: " + p.getHealth());
			check(hollow(s).inChamber(p.position()) && p.getZ() < hollow(s).point(0.0, 0.0, Hollow.PIT).z, "back above, beside the pit");
			p.setHealth(p.getMaxHealth());
		});
		context.waitTicks(30);
		server.runOnServer(s -> check(player(s).onGround(), "standing again"));
	}

	static VoidGiant giant(MinecraftServer s) {
		return s.getLevel(Dungeons.DUNGEON).getEntities(ModEnemies.VOID_GIANT, e -> e.isAlive()).stream().findFirst().orElse(null);
	}

	/** Waits for him and takes from him what he can lose up there. */
	static void tire(ClientGameTestContext context, TestServerContext server) {
		waitUntil(context, server, 400, "he has climbed up", s -> giant(s) != null && !giant(s).isEmerging());
		server.runOnServer(s -> giant(s).setHealth(1.0f));
		waitUntil(context, server, 300, "he has had enough", s -> {
			player(s).setHealth(player(s).getMaxHealth());
			return giant(s) != null && giant(s).isDoing(DungeonMonster.Action.PIT_COLLAPSE);
		});
	}

	private static void collapse(ClientGameTestContext context, TestServerContext server) {
		view(server, 0.0, Hollow.CHAMBER, -14.0, 0.0f, 0.0f);
		tire(context, server);
		context.waitTicks(29);
		context.takeScreenshot("hollow_4_first_blow");
		view(server, 0.0, Hollow.CHAMBER, -14.0, 0.0f, 12.0f);
		waitUntil(context, server, 500, "the floor cracks", s -> hollow(s).point(0.0, Hollow.CHAMBER, 0.0).y > 0
				&& player(s).level().getBlockState(hollow(s).at(0, Hollow.CHAMBER - 1, Hollow.PIT - 1)).isAir());
		context.takeScreenshot("hollow_4_breaking");
		context.waitTicks(8);
		context.takeScreenshot("hollow_5_breaking");
		waitUntil(context, server, 100, "falling", s -> !hollow(s).inChamber(player(s).position()));
		server.runOnServer(s -> player(s).setHealth(player(s).getMaxHealth()));
		long start = System.nanoTime();
		context.waitTicks(30);
		context.takeScreenshot("hollow_6_falling");
		context.waitTicks(25);
		context.takeScreenshot("hollow_7_cavern_from_above");
		waitUntil(context, server, 200, "landing", s -> player(s).onGround() && Math.abs(player(s).getY() - hollow(s).point(0.0, 0.0, 0.0).y) < 0.1); // a tick before that he is said to be on the ground as well
		System.out.println("[hollow] fell for " + (System.nanoTime() - start) / 1_000_000 + " ms");
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			check(p.getHealth() == p.getMaxHealth(), "the fall costs nothing: " + p.getHealth());
		});
	}

	static VoidTitan titan(MinecraftServer s) {
		return s.getLevel(Dungeons.DUNGEON).getEntities(ModEnemies.VOID_TITAN, e -> e.isAlive()).stream().findFirst().orElse(null);
	}

	private static void cavern(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server) {
		waitUntil(context, server, 300, "he stands there", s -> titan(s) != null && !titan(s).isRising());
		server.runOnServer(s -> {
			player(s).setHealth(player(s).getMaxHealth());
			check(titan(s).getHealth() == titan(s).getMaxHealth(), "as strong as ever");
			titan(s).setHealth(1.0f);
			check(titan(s).isSpent() && Math.abs(titan(s).getHealth() * 2.0f - titan(s).getMaxHealth()) < 1.0f, "half of it he keeps");
		});
		waitUntil(context, server, 60, "he shrinks", s -> titan(s).isDoing(DungeonMonster.Action.SHRINK));
		context.waitTicks(40);
		context.takeScreenshot("hollow_7_shrink_40");
		context.waitTicks(38);
		context.takeScreenshot("hollow_7_shrink_78");
		waitUntil(context, server, 400, "what is left of him", s -> VoidLordClientTest.lord(s) != null && !VoidLordClientTest.lord(s).isEmerging());
		for (int t = 0; t < 100; t++) { // he would need no longer than that for somebody without armour
			server.runOnServer(s -> player(s).setHealth(player(s).getMaxHealth()));
			context.waitTick();
		}
		server.runOnServer(s -> {
			player(s).setHealth(player(s).getMaxHealth());
			var lord = VoidLordClientTest.lord(s);
			lord.hurtServer(player(s).level(), player(s).damageSources().genericKill(), 1.0E6f);
			check(!lord.isAlive(), "he is beaten");
		});
		waitUntil(context, server, 300, "the way home", s -> player(s).level().getBlockState(hollow(s).at(0, 1, -Hollow.RADIUS + 8)).is(ModBlocks.DUNGEON_GATE)
				|| player(s).level().getBlockState(hollow(s).at(1, 1, -Hollow.RADIUS + 8)).is(ModBlocks.DUNGEON_GATE));
		server.runOnServer(s -> check(companions(player(s).level()).stream().anyMatch(c -> c.isAlive() && hollow(s).bounds().contains(c.position())), "the companion is alive too"));
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			check(p.getInventory().countItem(ModItems.THOUSAND_EYE_KEY) == 1, "what he leaves: one key, " + p.getInventory().countItem(ModItems.THOUSAND_EYE_KEY));
			for (Bestiary.Entry entry : new Bestiary.Entry[] {Bestiary.Entry.VOID_GIANT, Bestiary.Entry.VOID_TITAN, Bestiary.Entry.VOID_LORD}) {
				check(Bestiary.hasBeaten(p, entry), "the guide knows: " + entry);
			}
		});
		view(server, 0.0, 0.0, -30.0, 0.0f, -8.0f);
		context.waitTicks(40);
		context.takeScreenshot("hollow_8_cavern");
		view(server, 0.0, 0.0, 10.0, 180.0f, -12.0f);
		context.waitTicks(20);
		context.takeScreenshot("hollow_9_way_home");
		server.runOnServer(s -> { // not as a spectator: then nobody would be in there, and all would begin anew
			player(s).setGameMode(GameType.CREATIVE);
			player(s).getAbilities().flying = true;
			player(s).onUpdateAbilities();
		});
		view(server, 0.0, 62.0, -4.0, 0.0f, 88.0f);
		context.waitTicks(30);
		context.takeScreenshot("hollow_10_ground");
		view(server, -34.0, 40.0, -20.0, -60.0f, 25.0f);
		context.waitTicks(20);
		context.takeScreenshot("hollow_11_above");
		view(server, 0.0, 0.0, -20.0, 0.0f, 0.0f);
		server.runOnServer(s -> player(s).setGameMode(GameType.SURVIVAL));
		context.waitTicks(20);
	}

	private static void home(ClientGameTestContext context, TestServerContext server, BlockPos base) {
		view(server, 0.0, 0.0, -Hollow.RADIUS + 8, 0.0f, 0.0f);
		waitUntil(context, server, 300, "home", s -> player(s).level().dimension() == ModDimensions.ABYSSAL_KINGDOM);
		context.waitFor(client -> client.level != null && client.level.dimension() == ModDimensions.ABYSSAL_KINGDOM && client.screen == null, 600);
		context.waitTicks(40);
		server.runOnServer(s -> {
			check(player(s).blockPosition().closerThan(base, 4.0), "at the altar");
			check(SealedKey.knowsTheWay(player(s).getMainHandItem()), "with the key");
			whole(s);
		});
	}

	/** All is as before the first visit. */
	private static void whole(MinecraftServer s) {
		ServerLevel level = s.getLevel(Dungeons.DUNGEON);
		Hollow hollow = hollow(s);
		for (int x = -Hollow.SIDE; x <= Hollow.SIDE; x++) {
			for (int z = Hollow.BACK; z <= Hollow.FRONT; z++) {
				boolean pit = Hollow.inPit(x, z);
				check(level.getBlockState(hollow.at(x, Hollow.CHAMBER - 1, z)).isAir() == pit, "the floor is whole again at " + x + " " + z);
			}
		}
		for (int x = -40; x <= 40; x++) {
			for (int z = -40; z <= 40; z++) {
				check(Math.hypot(x, z) > 40.0 || hollow.hasGround(x, z), "the ground is whole again at " + x + " " + z);
			}
		}
		check(level.getBlockState(hollow.at(0, 1, -Hollow.RADIUS + 8)).isAir(), "the gate home is gone");
		check(level.getEntities((Entity) null, hollow.bounds(), e -> !(e instanceof Player)).isEmpty(), "nothing is left in there");
	}

	/** Once more, but this time it ends badly; and then the altar is shut and nothing remains. */
	private static void again(ClientGameTestContext context, TestServerContext server, BlockPos base, Direction facing) {
		enter(context, server, base, facing);
		waitUntil(context, server, 200, "the gate is still open", s -> gate(s) != null && gate(s).state() == SealedGate.State.OPEN);
		go(context, server);
		tire(context, server);
		waitUntil(context, server, 300, "falling again", s -> !hollow(s).inChamber(player(s).position()));
		waitUntil(context, server, 500, "he stands there again", s -> titan(s) != null && !titan(s).isRising());
		context.waitTicks(20);
		server.runOnServer(s -> player(s).kill(player(s).level()));
		context.waitTicks(40);
		context.runOnClient(client -> {
			if (client.player != null && client.player.isDeadOrDying()) {
				client.player.respawn();
				client.setScreen(null);
			}
		});
		waitUntil(context, server, 400, "respawned", s -> player(s).isAlive() && !inside(s));
		context.waitTicks(40);
		server.runOnServer(s -> {
			check(player(s).getInventory().hasAnyMatching(SealedKey::knowsTheWay), "the key is kept after a defeat");
			whole(s);
			Dungeons.startClosing(kingdom(s), DungeonData.get(s), dungeon(s));
		});
		BlockPos origin = server.computeOnServer(s -> dungeon(s).origin());
		waitUntil(context, server, 1500, "all is taken down", s -> dungeon(s) == null);
		server.runOnServer(s -> {
			ServerLevel level = s.getLevel(Dungeons.DUNGEON);
			Hollow hollow = new Hollow(level, origin);
			for (int x = -47; x <= 47; x += 2) {
				for (int z = -47; z <= 47; z += 2) {
					for (int y = -3; y <= Hollow.CHAMBER + Hollow.HEIGHT + 1; y++) {
						check(level.getBlockState(hollow.at(x, y, z)).isAir(), "something is left at " + x + " " + y + " " + z);
					}
				}
			}
		});
		System.out.println("[hollow] done");
	}
}
