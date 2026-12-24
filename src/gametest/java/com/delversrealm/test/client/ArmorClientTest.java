package com.delversrealm.test.client;

import com.delversrealm.client.CompanionGeometry;
import com.delversrealm.item.ArmorSet;
import com.delversrealm.item.ModItems;
import com.mojang.authlib.GameProfile;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.util.UUID;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.equipment.ArmorType;

/**
 * How the armour of the dungeons looks when it is worn, by whom and doing what; the pictures have to be looked at.
 *   DR_CLIENT_TEST=armor xvfb-run -a ./gradlew runClientGameTest
 */
public class ArmorClientTest implements FabricClientGameTest {
	private static final int FIRST_ID = 910_000;
	private static final float[] YAWS = {180.0f, 90.0f, -90.0f, 0.0f};

	@Override
	public void runTest(ClientGameTestContext context) {
		if (!CavernsClientTest.enabled("armor")) {
			return;
		}
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			TestServerContext server = world.getServer();
			world.getClientLevel().waitForChunksRender();
			for (String cmd : new String[] {"gamerule spawn_mobs false", "time set noon", "gamerule advance_time false", "gamemode creative @p", "difficulty normal",
					"fill -12 -61 -12 12 -61 12 minecraft:smooth_stone"}) {
				server.runCommand(cmd);
			}
			together(context, server);
			for (ArmorSet set : seen()) {
				others(context, server, set);
				anybody(context, server, set);
				own(context, server, set);
				cost(context, set);
			}
		}
	}

	/** The sets whose models have arrived: the others are worn unseen. */
	private static java.util.List<ArmorSet> seen() {
		return java.util.Arrays.stream(ArmorSet.values()).filter(com.delversrealm.client.RealmArmorRenderer::hasModel).toList();
	}

	/** All sets next to each other: from the front and from behind, then as items with what they tell. */
	private static void together(ClientGameTestContext context, TestServerContext server) {
		java.util.List<ArmorSet> sets = seen();
		server.runCommand("tp @p 0.0 -60 -7.0 0 6");
		context.runOnClient(client -> {
			client.options.hideGui = true;
			for (int i = 0; i < sets.size(); i++) {
				RemotePlayer other = new RemotePlayer(client.level, new GameProfile(UUID.randomUUID(), "set" + i));
				other.setId(FIRST_ID + i);
				other.snapTo((sets.size() - 1) * 1.1 - i * 2.2, -60.0, 0.0, 180.0f, 0.0f);
				wear(other, sets.get(i));
				client.level.addEntity(other);
			}
		});
		for (float yaw : new float[] {160.0f, -20.0f}) {
			everyone(context, other -> {
				other.setYRot(yaw);
				other.setYBodyRot(yaw);
				other.setYHeadRot(yaw);
			});
			context.waitTicks(20);
			context.takeScreenshot("armor_all_" + (yaw > 0 ? "front" : "back"));
		}
		context.runOnClient(client -> {
			for (int i = 0; i < sets.size(); i++) {
				client.level.removeEntity(FIRST_ID + i, Entity.RemovalReason.DISCARDED);
			}
		});
		server.runCommand("gamemode survival @p");
		for (int i = 0; i < sets.size(); i++) {
			int column = i;
			ArmorType[] pieces = sets.get(i).pieces().toArray(ArmorType[]::new);
			for (int row = 0; row < 3; row++) {
				server.runCommand("item replace entity @p inventory." + (row * 9 + column) + " with delversrealm:" + sets.get(i).id + "_" + pieces[row].getName());
			}
			server.runCommand("item replace entity @p hotbar." + column + " with delversrealm:" + sets.get(i).id + "_" + pieces[3].getName());
		}
		context.runOnClient(client -> client.setScreen(new InventoryScreen(client.player)));
		for (String language : new String[] {"en_us", "ja_jp"}) {
			GuideClientTest.language(context, language);
			for (int i = 0; i < sets.size(); i++) {
				context.getInput().setCursorPos(281 + i * 36, 256); // the first row of the inventory
				context.waitTicks(3);
				context.takeScreenshot("armor_all_tip_" + language + "_" + sets.get(i).id);
			}
		}
		context.runOnClient(client -> client.setScreen(null));
		GuideClientTest.language(context, "en_us");
		server.runCommand("clear @p");
		effects(context, server);
		server.runCommand("clear @p");
		server.runCommand("gamemode creative @p");
	}

	/** What the whole sets do when one strikes or is struck, seen from behind the player. */
	private static void effects(ClientGameTestContext context, TestServerContext server) {
		context.runOnClient(client -> client.options.setCameraType(CameraType.THIRD_PERSON_BACK));
		for (ArmorSet set : new ArmorSet[] {ArmorSet.SUN_IRON, ArmorSet.PRISM, ArmorSet.THUNDER, ArmorSet.UMBRAL}) {
			server.runCommand("tp @p 0.0 -60 -4.0 -25 15");
			server.runCommand("summon minecraft:husk 0.0 -60 -1.6 {NoAI:true,PersistenceRequired:true,Rotation:[180f,0f]}");
			server.runCommand("summon minecraft:husk 2.6 -60 -0.6 {NoAI:true,PersistenceRequired:true,Rotation:[180f,0f]}");
			server.runOnServer(s -> {
				var player = s.getPlayerList().getPlayers().getFirst();
				wear(player, set);
				player.setHealth(12.0f);
			});
			context.waitTicks(15);
			if (set == ArmorSet.THUNDER) { // the run
				context.getInput().holdKey(options -> options.keyUp);
				context.getInput().holdKey(options -> options.keySprint);
				server.runCommand("tp @p 0.0 -60 -11.0 0 15");
				context.waitTicks(40);
				context.getInput().releaseKey(options -> options.keyUp);
				context.getInput().releaseKey(options -> options.keySprint);
				server.runCommand("tp @p 0.0 -60 -4.0 -25 15");
				context.waitTicks(3);
			}
			server.runOnServer(s -> {
				var player = s.getPlayerList().getPlayers().getFirst();
				var husk = player.level().getEntitiesOfClass(net.minecraft.world.entity.monster.zombie.Husk.class, player.getBoundingBox().inflate(6.0)).stream()
						.min(java.util.Comparator.comparingDouble(player::distanceToSqr)).orElseThrow();
				if (set == ArmorSet.SUN_IRON || set == ArmorSet.PRISM) {
					player.hurtServer(player.level(), player.level().damageSources().mobAttack(husk), 6.0f);
				} else {
					husk.hurtServer(player.level(), player.level().damageSources().playerAttack(player), 6.0f);
				}
			});
			context.waitTicks(3);
			context.takeScreenshot("armor_effect_" + set.id);
			server.runCommand("kill @e[type=!player]");
			context.waitTicks(25);
		}
		context.runOnClient(client -> client.options.setCameraType(CameraType.FIRST_PERSON));
	}

	private static void wear(LivingEntity who, ArmorSet set) {
		set.pieces().forEach(piece -> who.setItemSlot(piece.getSlot(), new ItemStack(set.get(piece))));
	}

	private static void everyone(ClientGameTestContext context, Consumer<RemotePlayer> action) {
		context.runOnClient(client -> client.level.players().stream().filter(RemotePlayer.class::isInstance).forEach(p -> action.accept((RemotePlayer) p)));
	}

	/** Players who exist on this client only: from the front, from their right and left, and from behind. */
	private static void others(ClientGameTestContext context, TestServerContext server, ArmorSet set) {
		server.runCommand("tp @p 0.0 -60 -4.6 0 6");
		context.runOnClient(client -> {
			client.options.hideGui = true;
			for (int i = 0; i < YAWS.length; i++) {
				RemotePlayer other = new RemotePlayer(client.level, new GameProfile(UUID.randomUUID(), "wearer" + i));
				other.setId(FIRST_ID + i);
				other.snapTo(3.3 - i * 2.2, -60.0, 0.0, YAWS[i], 0.0f);
				other.setYBodyRot(YAWS[i]);
				other.setYHeadRot(YAWS[i]);
				wear(other, set);
				client.level.addEntity(other);
			}
		});
		String name = "armor_" + set.id + "_";
		context.waitTicks(20);
		context.takeScreenshot(name + "standing");
		context.waitTicks(40); // what floats has moved on
		context.takeScreenshot(name + "floating");

		everyone(context, other -> {
			other.setPose(Pose.CROUCHING);
			other.setShiftKeyDown(true);
		});
		context.waitTicks(5);
		context.takeScreenshot(name + "crouching");
		everyone(context, other -> {
			other.setPose(Pose.STANDING);
			other.setShiftKeyDown(false);
			other.walkAnimation.setSpeed(1.0f);
			other.setXRot(-35.0f);
		});
		context.waitTicks(1);
		everyone(context, other -> other.walkAnimation.setSpeed(1.0f));
		context.takeScreenshot(name + "walking");
		context.waitTicks(10);

		for (Item weapon : new Item[] {ModItems.THUNDER_SWORD, ModItems.PRISM_HAMMER, ModItems.VERDANT_WHIP}) {
			everyone(context, other -> {
				other.setXRot(0.0f);
				other.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(weapon));
			});
			context.waitTicks(15);
			everyone(context, other -> other.swing(InteractionHand.MAIN_HAND));
			context.waitTicks(4);
			context.takeScreenshot(name + "with_" + net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(weapon).getPath());
			context.waitTicks(10);
		}

		// each piece by itself
		everyone(context, other -> {
			other.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
			ArmorType kept = java.util.List.copyOf(set.pieces()).get(other.getId() - FIRST_ID);
			set.pieces().stream().filter(p -> p != kept).forEach(p -> other.setItemSlot(p.getSlot(), ItemStack.EMPTY));
			other.setYRot(160.0f);
			other.setYBodyRot(160.0f);
			other.setYHeadRot(160.0f);
		});
		context.waitTicks(10);
		context.takeScreenshot(name + "pieces");

		server.runCommand("time set midnight");
		context.runOnClient(client -> {
			var protection = client.level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.PROTECTION);
			for (int i = 0; i < YAWS.length; i++) {
				RemotePlayer other = (RemotePlayer) client.level.getEntity(FIRST_ID + i);
				wear(other, set);
				other.setYRot(YAWS[i]);
				other.setYBodyRot(YAWS[i]);
				other.setYHeadRot(YAWS[i]);
				if (i % 2 == 1) {
					set.pieces().forEach(p -> other.getItemBySlot(p.getSlot()).enchant(protection, 4));
				}
			}
		});
		context.waitTicks(20);
		context.takeScreenshot(name + "night");
		server.runCommand("time set noon");
		context.runOnClient(client -> { // enchanted diamond beside it, to compare
			var protection = client.level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.PROTECTION);
			RemotePlayer other = (RemotePlayer) client.level.getEntity(FIRST_ID + 2);
			other.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.DIAMOND_HELMET));
			other.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.DIAMOND_CHESTPLATE));
			set.pieces().forEach(p -> other.getItemBySlot(p.getSlot()).enchant(protection, 4));
		});
		server.runCommand("tp @p 0.0 -60 -3 0 6");
		context.waitTicks(20);
		context.takeScreenshot(name + "enchanted");
		context.runOnClient(client -> {
			for (int i = 0; i < YAWS.length; i++) {
				client.level.removeEntity(FIRST_ID + i, Entity.RemovalReason.DISCARDED);
			}
		});
	}

	/** An armour stand that holds its arms up, a zombie, and a companion, whose look must not change. */
	private static void anybody(ClientGameTestContext context, TestServerContext server, ArmorSet set) {
		String gear = "equipment:{head:{id:\"delversrealm:%1$s_helmet\"},chest:{id:\"delversrealm:%1$s_chestplate\"},legs:{id:\"delversrealm:%1$s_leggings\"},feet:{id:\"delversrealm:%1$s_boots\"}}"
				.formatted(set.id);
		server.runCommand("summon minecraft:armor_stand 2.6 -60 0 {ShowArms:true,Rotation:[180f,0f],Pose:{RightArm:[-100f,20f,0f],Head:[15f,30f,0f],LeftLeg:[-30f,0f,0f]}," + gear + "}");
		server.runCommand("summon minecraft:zombie 0 -60 0 {NoAI:true,PersistenceRequired:true,Rotation:[180f,0f]," + gear + "}");
		server.runCommand("summon delversrealm:companion -2.6 -60 0 {NoAI:true,Rotation:[180f,0f]," + gear + "}");
		context.waitTicks(20);
		context.takeScreenshot("armor_" + set.id + "_anybody");
		server.runCommand("kill @e[type=!player]");
		context.waitTicks(25);
	}

	private static void own(ClientGameTestContext context, TestServerContext server, ArmorSet set) {
		String name = "armor_" + set.id + "_own_";
		for (var slot : new String[][] {{"head", "helmet"}, {"chest", "chestplate"}, {"legs", "leggings"}, {"feet", "boots"}}) {
			server.runCommand("item replace entity @p armor." + slot[0] + " with delversrealm:" + set.id + "_" + slot[1]);
		}
		server.runCommand("item replace entity @p weapon.mainhand with delversrealm:verdant_whip");
		server.runCommand("gamemode survival @p");
		context.runOnClient(client -> client.options.hideGui = false);
		context.waitTicks(10);
		context.takeScreenshot(name + "first_person");
		for (CameraType camera : new CameraType[] {CameraType.THIRD_PERSON_BACK, CameraType.THIRD_PERSON_FRONT}) {
			context.runOnClient(client -> client.options.setCameraType(camera));
			context.waitTicks(5);
			context.takeScreenshot(name + camera.name().toLowerCase(java.util.Locale.ROOT));
		}
		context.runOnClient(client -> client.setScreen(new InventoryScreen(client.player)));
		context.waitTicks(5);
		context.takeScreenshot(name + "inventory");
		if (set == ArmorSet.VERDANT_KING) { // what is green and what is grey is the same for all
			for (String language : new String[] {"en_us", "ja_jp"}) {
				GuideClientTest.language(context, language);
				context.getInput().setCursorPos(281, 142); // the chestplate
				context.waitTicks(3);
				context.takeScreenshot(name + "tooltip_" + language);
			}
			server.runCommand("item replace entity @p armor.head with minecraft:air"); // half of what it does is asleep
			context.waitTicks(5);
			context.takeScreenshot(name + "tooltip_three_pieces");
			server.runCommand("item replace entity @p armor.head with delversrealm:" + set.id + "_helmet");
			GuideClientTest.language(context, "en_us");
		}
		context.runOnClient(client -> {
			client.setScreen(null);
			client.options.setCameraType(CameraType.FIRST_PERSON);
		});
		if (set == ArmorSet.VERDANT_KING) { // the others are in effects()
			struck(context, server, set);
		}
		server.runCommand("clear @p");
		server.runCommand("gamemode creative @p");
	}

	/** What the whole set does to somebody who strikes: small and big, when it begins and a little later. */
	private static void struck(ClientGameTestContext context, TestServerContext server, ArmorSet set) {
		context.runOnClient(client -> client.options.hideGui = true);
		for (String enemy : new String[] {"minecraft:husk", "delversrealm:ruin_soldier", "delversrealm:ruin_golem"}) {
			server.runCommand("summon " + enemy + " 0.0 -60 -1.6 {NoAI:true,PersistenceRequired:true,Rotation:[180f,0f]}");
			context.waitTicks(200); // until it can happen again
			server.runCommand("tp @p 0.0 -60 -4.6 0 25"); // the last blow has pushed the player away
			context.waitTicks(5);
			server.runCommand("damage @p 1 minecraft:mob_attack by @e[type=" + enemy + ",limit=1]");
			context.waitTicks(4);
			String name = "armor_" + set.id + "_struck_" + enemy.substring(enemy.indexOf(':') + 1);
			context.takeScreenshot(name);
			context.waitTicks(20);
			context.takeScreenshot(name + "_later");
			server.runCommand("kill @e[type=!player]");
			context.waitTicks(25);
		}
	}

	/** Prints how long it takes to hand a whole set to the graphics card; that is done once for each wearer and frame. */
	private static void cost(ClientGameTestContext context, ArmorSet set) {
		context.runOnClient(client -> {
			CompanionGeometry[] models = set.pieces().stream().flatMap(p -> java.util.stream.Stream.of(true, false).map(glowing -> CompanionGeometry.armor(set.id + "_" + p.getName(), glowing)))
					.toArray(CompanionGeometry[]::new);
			long time = 0;
			int vertices = 0;
			try (ByteBufferBuilder memory = new ByteBufferBuilder(8_000_000)) {
				for (int i = 0; i < 600; i++) {
					BufferBuilder buffer = new BufferBuilder(memory, VertexFormat.Mode.QUADS, DefaultVertexFormat.ENTITY);
					long start = System.nanoTime();
					for (CompanionGeometry model : models) {
						model.root().render(new PoseStack(), buffer, 0xF000F0, 0);
					}
					if (i >= 300) { // warmed up
						time += System.nanoTime() - start;
					}
					try (var mesh = buffer.buildOrThrow()) {
						vertices = mesh.drawState().vertexCount();
					}
				}
			}
			System.out.printf("[armor] %s: %d vertices, %.2f ms for one wearer%n", set.id, vertices, time / 300 / 1e6);
		});
	}
}
