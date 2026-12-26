package com.delversrealm.test.client;

import static com.delversrealm.test.client.AbyssClientTest.kingdom;
import static com.delversrealm.test.client.DeepClientTest.hold;
import static com.delversrealm.test.client.DeepClientTest.use;
import static com.delversrealm.test.client.DungeonClientTest.check;
import static com.delversrealm.test.client.DungeonClientTest.dungeon;
import static com.delversrealm.test.client.DungeonClientTest.enter;
import static com.delversrealm.test.client.DungeonClientTest.enterRoom;
import static com.delversrealm.test.client.DungeonClientTest.monsters;
import static com.delversrealm.test.client.DungeonClientTest.player;
import static com.delversrealm.test.client.DungeonClientTest.waitUntil;

import com.delversrealm.block.ModBlocks;
import com.delversrealm.client.InfusionScreen;
import com.delversrealm.dungeon.AbyssAltars;
import com.delversrealm.dungeon.DungeonAltars;
import com.delversrealm.dungeon.DungeonData;
import com.delversrealm.dungeon.DungeonData.Altar;
import com.delversrealm.dungeon.DungeonLayout.Room;
import com.delversrealm.dungeon.DungeonTheme;
import com.delversrealm.dungeon.Dungeons;
import com.delversrealm.enemy.Boss;
import com.delversrealm.enemy.DungeonMonster;
import com.delversrealm.enemy.DungeonMonster.Action;
import com.delversrealm.enemy.GaolerKing;
import com.delversrealm.enemy.ModEnemies;
import com.delversrealm.enemy.ShadowHand;
import com.delversrealm.item.ArmorSet;
import com.delversrealm.item.InfusedKey;
import com.delversrealm.item.Infusion;
import com.delversrealm.item.InfusionMenu;
import com.delversrealm.item.ModItems;
import com.delversrealm.ruins.AbyssSites;
import com.delversrealm.storage.ModComponents;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.equipment.ArmorType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.phys.Vec3;

/** What the souls of the abyss are for: "abyss_altar" looks at their altar and what lies on it, "abyssal_look" at the two sets, plain and full, "hard_gaol", "hard_cathedral" and "hard_palace" open each a dungeon with an abyssal key and look at what only its master does there. */
public class AbyssalClientTest implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext context) {
		for (String suite : new String[] {"abyss_altar", "abyssal_look", "hard_gaol", "hard_cathedral", "hard_palace"}) {
			if (!CavernsClientTest.enabled(suite)) {
				continue;
			}
			try (TestSingleplayerContext world = context.worldBuilder().create()) {
				TestServerContext server = world.getServer();
				for (String cmd : new String[] {"gamerule spawn_mobs false", "difficulty normal", "gamemode creative @p"}) {
					server.runCommand(cmd);
				}
				if (suite.equals("abyss_altar")) {
					altar(context, world, server);
				} else if (suite.equals("abyssal_look")) {
					look(context, server);
				} else {
					through(context, server, suite.equals("hard_gaol") ? DungeonTheme.GAOL : suite.equals("hard_palace") ? DungeonTheme.PALACE : DungeonTheme.CATHEDRAL);
				}
			}
		}
	}

	static ItemStack filled(ItemStack stack) {
		while (Infusion.pour(stack)) {
		}
		return stack;
	}

	// ---------------------------------------------------------------- the altar

	private static void altar(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server) {
		server.runCommand("gamemode survival @p");
		world.getClientLevel().waitForChunksRender();
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			BlockPos feet = p.blockPosition();
			for (BlockPos pos : BlockPos.betweenClosed(feet.offset(-4, -1, -3), feet.offset(4, 4, 6))) {
				p.level().setBlockAndUpdate(pos, pos.getY() < feet.getY() ? Blocks.SMOOTH_STONE.defaultBlockState() : Blocks.AIR.defaultBlockState());
			}
			p.level().setBlockAndUpdate(feet.south(2), ModBlocks.ABYSS_ALTAR.defaultBlockState());
			p.getInventory().clearContent();
			ItemStack[] shown = {new ItemStack(ModItems.WITHERED_KING_AXE), new ItemStack(ModItems.SOULFIRE_STAFF), new ItemStack(ModItems.ABYSS_DUNGEON_KEY), new ItemStack(ModItems.ABYSS_SOUL, 40),
					filled(new ItemStack(ModItems.WITHERED_KING_AXE)), filled(new ItemStack(ModItems.SOULFIRE_STAFF)), filled(new ItemStack(ModItems.ABYSS_DUNGEON_KEY)), new ItemStack(ModItems.SEALED_KEY), new ItemStack(ModBlocks.ABYSS_ALTAR)};
			for (int i = 0; i < shown.length; i++) {
				p.getInventory().setItem(i, shown[i]);
			}
			ArmorType[] pieces = {ArmorType.HELMET, ArmorType.CHESTPLATE, ArmorType.LEGGINGS, ArmorType.BOOTS};
			for (int i = 0; i < 4; i++) {
				p.getInventory().setItem(9 + i, filled(new ItemStack(ArmorSet.WITHERED_KING.get(pieces[i]))));
				p.getInventory().setItem(18 + i, filled(new ItemStack(ArmorSet.SOULFIRE.get(pieces[i]))));
			}
			p.teleportTo(feet.getX() + 0.5, feet.getY(), feet.getZ() + 0.5);
		});
		context.runOnClient(client -> {
			client.player.setYRot(0.0f);
			client.player.setXRot(35.0f);
		});
		context.waitTicks(20);
		context.takeScreenshot("abyss_altar_block");
		context.getInput().pressKey(options -> options.keyUse);
		context.waitFor(client -> client.screen instanceof InfusionScreen);
		context.waitTicks(3);
		context.takeScreenshot("abyss_altar_empty");
		pour(context, server, 0, 3);
		context.takeScreenshot("abyss_altar_axe_part");
		pour(context, server, -1, 5);
		context.waitTicks(4);
		context.takeScreenshot("abyss_altar_axe_full");
		check(context.computeOnClient(client -> Infusion.ABYSS.carried(client.player)) == 32, "eight souls were taken");
		pour(context, server, 2, 5);
		context.waitTicks(4);
		context.takeScreenshot("abyss_altar_key_full");
		check(context.computeOnClient(client -> Infusion.ABYSS.carried(client.player)) == 27, "five souls were taken");
		context.getInput().pressKey(options -> options.keyInventory);
		context.waitFor(client -> client.screen == null);
		context.waitTicks(5);
		context.takeScreenshot("abyss_altar_shining");
		context.getInput().pressKey(options -> options.keyInventory);
		context.waitTicks(5);
		context.takeScreenshot("abyss_altar_icons");
		context.runOnClient(client -> {
			for (int slot : new int[] {4, 6, 7, 9, 3}) {
				System.out.println("[abyssal] " + client.player.getInventory().getItem(slot).getTooltipLines(net.minecraft.world.item.Item.TooltipContext.of(client.level), client.player, net.minecraft.world.item.TooltipFlag.NORMAL).stream().map(net.minecraft.network.chat.Component::getString).toList());
			}
		});
	}

	/** The thing in that slot of the inventory comes on the altar (or stays there, for -1) and gets so many souls. */
	private static void pour(ClientGameTestContext context, TestServerContext server, int slot, int souls) {
		server.runOnServer(s -> {
			InfusionMenu menu = (InfusionMenu) player(s).containerMenu;
			if (slot >= 0) {
				ItemStack was = menu.getSlot(0).getItem();
				menu.getSlot(0).set(player(s).getInventory().getItem(slot));
				player(s).getInventory().setItem(slot, was);
			}
			for (int i = 0; i < souls; i++) {
				check(menu.clickMenuButton(player(s), InfusionMenu.POUR), "takes a soul");
			}
			menu.broadcastChanges();
		});
		context.waitTicks(5);
	}

	// ---------------------------------------------------------------- what is worn

	private static ItemStack piece(ArmorSet set, ArmorType type, boolean full) {
		ItemStack stack = new ItemStack(set.get(type));
		return full ? filled(stack) : stack;
	}

	/** Both sets, plain and full, side by side on stands, by day and by night, and then on the player. */
	private static void look(ClientGameTestContext context, TestServerContext server) {
		server.runCommand("fill -14 -61 -4 14 -61 22 minecraft:smooth_stone");
		server.runCommand("tp @p 0.0 -60 0.0 0 8");
		server.runCommand("time set noon");
		server.runOnServer(s -> {
			int i = 0;
			for (ArmorSet set : new ArmorSet[] {ArmorSet.WITHERED_KING, ArmorSet.SOULFIRE}) {
				for (boolean full : new boolean[] {false, true}) {
					for (int side = 0; side < 2; side++) { // their fronts, and further to the side their backs
						ArmorStand stand = new ArmorStand(player(s).level(), 5.6 - i * 1.6 - side * 6.4, -60.0, 5.0);
						stand.setYRot(side == 0 ? 180.0f : 0.0f);
						set.pieces().forEach(piece -> stand.setItemSlot(piece.getSlot(), piece(set, piece, full)));
						player(s).level().addFreshEntity(stand);
					}
					i++;
				}
			}
		});
		context.runOnClient(client -> client.options.hideGui = true);
		context.waitTicks(40);
		context.takeScreenshot("abyssal_armour_day");
		server.runCommand("time set midnight");
		context.waitTicks(30);
		context.takeScreenshot("abyssal_armour_night");
		server.runCommand("time set noon");
		server.runCommand("kill @e[type=armor_stand]");
		// the hand of shadow by itself, from its palm, from the side and from behind
		context.runOnClient(client -> {
			for (int i = 0; i < 3; i++) {
				ShadowHand shadow = ModEnemies.SHADOW_HAND.create(client.level, EntitySpawnReason.TRIGGERED);
				shadow.setId(950_000 + i);
				shadow.snapTo(3.0 - i * 3.0, -60.0, 5.0, 180.0f + i * 90.0f, 0.0f);
				client.level.addEntity(shadow);
			}
		});
		int waited = 0;
		for (int at : new int[] {10, 16, 19, 22, 28, 35}) {
			context.waitTicks(at - waited);
			waited = at;
			context.takeScreenshot("abyssal_hand_" + at);
		}
		context.runOnClient(client -> {
			for (int i = 0; i < 3; i++) {
				client.level.removeEntity(950_000 + i, Entity.RemovalReason.DISCARDED);
			}
		});
		for (ArmorSet set : new ArmorSet[] {ArmorSet.WITHERED_KING, ArmorSet.SOULFIRE}) {
			server.runOnServer(s -> {
				set.pieces().forEach(piece -> player(s).setItemSlot(piece.getSlot(), piece(set, piece, true)));
				hold(player(s), filled(new ItemStack(set == ArmorSet.WITHERED_KING ? ModItems.WITHERED_KING_AXE : ModItems.SOULFIRE_STAFF)));
			});
			for (CameraType camera : CameraType.values()) {
				context.runOnClient(client -> client.options.setCameraType(camera));
				context.waitTicks(25);
				context.takeScreenshot("abyssal_worn_" + set.id + "_" + camera.name().toLowerCase(java.util.Locale.ROOT));
			}
		}
	}

	// ---------------------------------------------------------------- the dungeons

	private static Boss boss(MinecraftServer s) {
		return (Boss) player(s).level().getEntitiesOfClass(Boss.class, player(s).getBoundingBox().inflate(80.0)).getFirst();
	}

	private static void well(MinecraftServer s, int resistance) {
		ServerPlayer p = player(s);
		p.removeAllEffects();
		if (resistance > 0) {
			p.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 12000, resistance - 1, false, false));
		}
		p.setHealth(p.getMaxHealth());
		p.invulnerableTime = 0;
		p.setDeltaMovement(Vec3.ZERO);
	}

	/** To a place in the last room: from its middle towards the far end, and to the right of that; looking to another. */
	private static void stand(ClientGameTestContext context, TestServerContext server, double ahead, double right, double toAhead, double toRight, double toUp) {
		server.runOnServer(s -> {
			Vec3 from = at(s, ahead, right, 0.0);
			Vec3 way = at(s, toAhead, toRight, toUp).subtract(from.add(0.0, 1.62, 0.0));
			player(s).stopRiding();
			player(s).teleportTo(player(s).level(), from.x, from.y, from.z, Set.of(), (float) Math.toDegrees(Math.atan2(-way.x, way.z)),
					(float) -Math.toDegrees(Math.atan2(way.y, way.horizontalDistance())), true);
		});
		context.waitTicks(2);
	}

	private static Vec3 at(MinecraftServer s, double ahead, double right, double up) {
		Room last = dungeon(s).layout().last();
		Direction f = last.fromParent();
		Direction r = f.getClockWise();
		return Vec3.atBottomCenterOf(dungeon(s).origin().offset(last.floor())).add(f.getStepX() * ahead + r.getStepX() * right, up, f.getStepZ() * ahead + r.getStepZ() * right);
	}

	private static void through(ClientGameTestContext context, TestServerContext server, DungeonTheme theme) {
		Altar altar = null;
		for (int cell = 0; altar == null; cell++) {
			for (int tower = 0; tower < AbyssSites.TOWERS && altar == null; tower++) {
				altar = AbyssAltars.theme(cell, 0, tower) == theme ? DeepClientTest.go(context, server, cell, 0, tower) : null;
				altar = altar == null || altar.base().isEmpty() ? null : altar;
			}
		}
		BlockPos base = altar.base().orElseThrow();
		Direction facing = altar.facing();
		BlockPos block = DungeonAltars.altarBlock(base, facing);
		server.runCommand("gamemode survival @p");
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			BlockPos spot = base.relative(facing, 2);
			p.teleportTo(kingdom(s), spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, Set.of(), facing.getOpposite().toYRot(), 0.0f, true);
			ItemStack key = filled(new ItemStack(ModItems.ABYSS_DUNGEON_KEY));
			ItemStack spent = key.copy();
			spent.set(ModComponents.CONQUERED, List.of(theme.id));
			hold(p, spent);
			use(s, block);
			check(dungeon(s) == null, "not where that key has been already");
			key.set(ModComponents.CONQUERED, DungeonTheme.DEEP.stream().filter(other -> other != theme).map(other -> other.id).toList());
			hold(p, key);
			use(s, block);
			check(dungeon(s) != null && dungeon(s).layout().infusion == Infusion.ABYSS && dungeon(s).layout().theme == theme, "the harder dungeon of this tower");
			check(InfusedKey.is(p.getMainHandItem()), "the key stays");
		});
		context.waitTicks(3);
		context.takeScreenshot("hard_1_opens");
		waitUntil(context, server, 400, "the gate opens", s -> dungeon(s).phase() == DungeonData.Phase.OPEN);
		context.waitTicks(20);
		enter(context, server, base, facing);
		context.waitTicks(30);
		context.takeScreenshot("hard_2_inside");
		Room last = server.computeOnServer(s -> dungeon(s).layout().last());

		// some of those on the way
		Room fight = server.computeOnServer(s -> dungeon(s).layout().rooms.stream().filter(room -> room.type() == com.delversrealm.dungeon.DungeonLayout.Type.COMBAT).findFirst().orElseThrow());
		server.runOnServer(s -> {
			well(s, 5);
			enterRoom(s, fight);
		});
		waitUntil(context, server, 300, "monsters", s -> !monsters(s).isEmpty());
		context.waitTicks(40);
		context.takeScreenshot("hard_3_monsters");
		server.runOnServer(s -> check(monsters(s).stream().filter(DungeonMonster.class::isInstance).allMatch(m -> ((DungeonMonster) m).infusion() == Infusion.ABYSS), "all of them abyssal"));

		server.runOnServer(s -> {
			enterRoom(s, last);
			player(s).setInvulnerable(true);
		});
		waitUntil(context, server, 300, "the master", s -> !player(s).level().getEntitiesOfClass(Boss.class, player(s).getBoundingBox().inflate(80.0)).isEmpty());
		waitUntil(context, server, 300, "he is there", s -> !boss(s).isAppearing());
		server.runOnServer(s -> {
			player(s).setInvulnerable(false);
			well(s, 5);
			check(boss(s).infusion() == Infusion.ABYSS, "abyssal");
			System.out.println("[abyssal] " + boss(s).getDisplayName().getString() + " with " + boss(s).getMaxHealth());
		});
		Action own = theme == DungeonTheme.GAOL ? Action.LATTICE : theme == DungeonTheme.PALACE ? Action.GRASP : Action.CROSS;
		// by himself, beside him and away from him
		int waited = 0;
		for (; !server.computeOnServer(s -> boss(s).isDoing(own)); waited += 5) {
			check(waited < 700, "he never does it");
			if (waited % 40 == 0) {
				stand(context, server, waited % 80 == 0 ? -4.0 : -7.0, 0.0, 0.0, 0.0, 1.5);
				server.runOnServer(s -> well(s, 5));
			}
			context.waitTicks(5);
		}
		System.out.println("[abyssal] " + own + " by himself after " + waited + " ticks");
		waitUntil(context, server, 200, "done with that", s -> !boss(s).busy());
		shown(context, server, theme, own, "4_attack");
		if (theme == DungeonTheme.GAOL) { // and from outside
			server.runOnServer(s -> {
				boss(s).invulnerableTime = 0;
				boss(s).hurtServer(player(s).level(), player(s).damageSources().playerAttack(player(s)), 100_000.0f);
			});
			waitUntil(context, server, 600, "looks in", s -> ((GaolerKing) boss(s)).isGiant());
			server.runOnServer(s -> well(s, 5));
			waitUntil(context, server, 900, "he does it from there as well", s -> boss(s).isDoing(own));
			waitUntil(context, server, 200, "done with that", s -> !boss(s).busy());
			shown(context, server, theme, own, "5_giant");
		}
		for (int i = 0; server.computeOnServer(s -> player(s).level().getEntitiesOfClass(Boss.class, player(s).getBoundingBox().inflate(80.0)).stream().anyMatch(Boss::isAlive)); i++) {
			check(i < 60, "he does not fall");
			server.runOnServer(s -> {
				well(s, 5);
				boss(s).invulnerableTime = 0;
				boss(s).hurtServer(player(s).level(), player(s).damageSources().genericKill(), 100_000.0f);
			});
			context.waitTicks(10);
		}
		waitUntil(context, server, 400, "victory", s -> dungeon(s).completed());
		context.waitTicks(20);
		context.takeScreenshot("hard_6_victory");
		server.runOnServer(s -> {
			int souls = 0;
			for (BlockPos pos : BlockPos.betweenClosed(last.inside(dungeon(s).origin()))) {
				if (player(s).level().getBlockState(pos).is(Blocks.CHEST) && player(s).level().getBlockEntity(pos) instanceof RandomizableContainerBlockEntity chest) {
					souls += chest.countItem(ModItems.ABYSS_SOUL);
				}
			}
			System.out.println("[abyssal] " + souls + " souls");
			check(souls >= 9, "more of a reward: " + souls);
			check(player(s).getInventory().countItem(ModItems.ABYSS_DUNGEON_KEY) == 0 && player(s).getInventory().countItem(ModItems.SEALED_KEY) == 1, "with the third conquest the key is another");
		});
		System.out.println("[abyssal] done");
	}

	/** Lets him do it with somebody at the edge of the room, and takes pictures. */
	private static void shown(ClientGameTestContext context, TestServerContext server, DungeonTheme theme, Action own, String name) {
		stand(context, server, -9.0, 1.0, 0.0, 0.0, 0.5);
		server.runOnServer(s -> {
			well(s, 5);
			boss(s).setTarget(player(s));
			boss(s).infusedAttack();
		});
		int[] moments = theme == DungeonTheme.GAOL ? new int[] {14, 29, 33, 37, 48, 58, 64} : theme == DungeonTheme.PALACE ? new int[] {12, 24, 33, 39, 46, 58} : new int[] {18, 26, 40, 56, 70, 86};
		for (int at : moments) {
			waitUntil(context, server, 60, "goes on", s -> !boss(s).isDoing(own) || boss(s).actionTicks() >= at);
			context.takeScreenshot("hard_" + name + "_" + at);
		}
		waitUntil(context, server, 100, "over", s -> !boss(s).busy() || !boss(s).isDoing(own));
	}
}
