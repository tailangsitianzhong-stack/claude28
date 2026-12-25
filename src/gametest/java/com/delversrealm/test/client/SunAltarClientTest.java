package com.delversrealm.test.client;

import com.delversrealm.block.ModBlocks;
import com.delversrealm.client.SunAltarScreen;
import com.delversrealm.item.ModItems;
import com.delversrealm.item.SunAltarMenu;
import com.delversrealm.item.SunUpgrade;
import com.delversrealm.storage.ModComponents;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import org.lwjgl.glfw.GLFW;

/**
 * Stands at a sun altar, pours shards into the two weapons with the mouse, one click and held down, and looks at what comes of
 * it.
 *
 *   DR_CLIENT_TEST=altar xvfb-run -a ./gradlew runClientGameTest
 */
public class SunAltarClientTest implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext context) {
		if (!CavernsClientTest.enabled("altar")) {
			return;
		}
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			world.getClientLevel().waitForChunksRender();
			BlockPos at = world.getServer().computeOnServer(s -> {
				ServerPlayer player = s.getPlayerList().getPlayers().get(0);
				BlockPos feet = player.blockPosition();
				for (int x = -3; x <= 3; x++) {
					for (int z = -2; z <= 5; z++) {
						player.level().setBlockAndUpdate(feet.offset(x, -1, z), Blocks.SMOOTH_STONE.defaultBlockState());
						for (int y = 0; y < 4; y++) {
							player.level().setBlockAndUpdate(feet.offset(x, y, z), Blocks.AIR.defaultBlockState());
						}
					}
				}
				player.level().setBlockAndUpdate(feet.south(2), ModBlocks.SUN_ALTAR.defaultBlockState());
				player.getInventory().clearContent();
				player.getInventory().setItem(1, new ItemStack(ModItems.SAND_KING_TWINBLADES));
				player.getInventory().setItem(2, new ItemStack(ModItems.MIST_LONGBOW));
				player.getInventory().setItem(3, new ItemStack(ModItems.SUN_SHARD, 20));
				player.teleportTo(feet.getX() + 0.5, feet.getY(), feet.getZ() + 0.5);
				return feet.south(2);
			});
			context.runOnClient(client -> {
				client.player.setYRot(0.0f);
				client.player.setXRot(35.0f);
			});
			context.waitTicks(20);
			context.takeScreenshot("altar_block");

			context.getInput().pressKey(options -> options.keyUse);
			context.waitFor(client -> client.screen instanceof SunAltarScreen);
			context.waitTicks(3);
			context.takeScreenshot("altar_empty");

			// the blades on it, then one click for one shard
			put(context, 1);
			click(context);
			context.waitFor(client -> SunUpgrade.power(piece(client.player.containerMenu)) == 1);
			context.waitTicks(15);
			check(context.computeOnClient(client -> SunUpgrade.power(piece(client.player.containerMenu))) == 1, "one click, one shard");
			context.takeScreenshot("altar_one");

			// held down it goes on until the thing is full, and no further
			press(context);
			context.getInput().holdMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
			context.waitFor(client -> SunUpgrade.power(piece(client.player.containerMenu)) >= 5, 100);
			context.getInput().releaseMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
			context.waitTicks(10);
			int stopped = context.computeOnClient(client -> SunUpgrade.power(piece(client.player.containerMenu)));
			context.waitTicks(15);
			check(context.computeOnClient(client -> SunUpgrade.power(piece(client.player.containerMenu))) == stopped && stopped < 8, "let go, it stops: " + stopped);
			context.takeScreenshot("altar_part");
			context.getInput().holdMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
			context.waitFor(client -> piece(client.player.containerMenu).has(ModComponents.SUNLIT), 100);
			context.waitTicks(10);
			context.getInput().releaseMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
			check(context.computeOnClient(client -> SunAltarMenu.shards(client.player)) == 12, "eight shards were taken");
			context.takeScreenshot("altar_full");
			context.getInput().pressKey(options -> options.keyInventory);
			context.waitFor(client -> client.screen == null);
			// it still shines: its mirrors turned, light in the bowl; later it settles
			context.runOnClient(client -> client.options.hideGui = true);
			context.takeScreenshot("altar_shining");
			context.waitTicks(40);
			context.takeScreenshot("altar_shining_later");
			context.waitTicks(200);
			context.takeScreenshot("altar_settled");
			context.runOnClient(client -> client.options.hideGui = false);

			// the blades came back; the bow is filled on the server, to see both in the hand
			world.getServer().runOnServer(s -> {
				ServerPlayer player = s.getPlayerList().getPlayers().get(0);
				ItemStack bow = player.getInventory().getItem(2);
				while (SunUpgrade.pour(bow)) {
				}
				int blades = player.getInventory().findSlotMatchingItem(new ItemStack(ModItems.SAND_KING_TWINBLADES));
				for (int i = 0; i < 9; i++) {
					if (player.getInventory().getItem(i).has(ModComponents.SUNLIT) && player.getInventory().getItem(i).is(ModItems.SAND_KING_TWINBLADES)) {
						blades = i;
					}
				}
				check(blades >= 0, "the blades are back");
				player.getInventory().setItem(5, new ItemStack(ModItems.SAND_KING_TWINBLADES));
				player.getInventory().setItem(6, new ItemStack(ModItems.MIST_LONGBOW));
				player.getInventory().setItem(7, new ItemStack(ModBlocks.SUN_ALTAR));
				// behind the altar is now behind the player, out of the way of the camera in front
				player.teleportTo(at.getX() + 0.5, at.getY(), at.getZ() + 1.0 + 0.5);
			});
			context.runOnClient(client -> client.player.setXRot(10.0f));
			context.waitTicks(5);
			context.getInput().pressKey(options -> options.keyInventory);
			context.waitTicks(5);
			context.takeScreenshot("altar_icons");
			context.getInput().pressKey(options -> options.keyInventory);
			context.waitFor(client -> client.screen == null);
			int blades = context.computeOnClient(client -> slotOf(client.player.getInventory(), ModItems.SAND_KING_TWINBLADES, true));
			for (int[] shown : new int[][] {{blades, 0}, {5, 0}, {2, 1}, {6, 1}}) {
				String name = (shown[1] == 0 ? "blades" : "bow") + (shown[0] >= 5 ? "_plain" : "_sunlit");
				context.getInput().pressKey(GLFW.GLFW_KEY_1 + shown[0]);
				for (CameraType camera : new CameraType[] {CameraType.FIRST_PERSON, CameraType.THIRD_PERSON_FRONT}) {
					context.runOnClient(client -> client.options.setCameraType(camera));
					context.runOnClient(client -> client.options.hideGui = camera == CameraType.THIRD_PERSON_FRONT);
					context.waitTicks(20);
					context.takeScreenshot("altar_" + name + (camera == CameraType.FIRST_PERSON ? "_own" : "_front"));
				}
				context.runOnClient(client -> {
					client.options.setCameraType(CameraType.FIRST_PERSON);
					client.options.hideGui = false;
				});
			}
			context.getInput().pressKey(GLFW.GLFW_KEY_8);
			context.waitTicks(10);
			context.takeScreenshot("altar_in_hand");
		}
	}

	private static int slotOf(net.minecraft.world.entity.player.Inventory inventory, net.minecraft.world.item.Item item, boolean sunlit) {
		for (int i = 0; i < 9; i++) {
			if (inventory.getItem(i).is(item) && inventory.getItem(i).has(ModComponents.SUNLIT) == sunlit) {
				return i;
			}
		}
		throw new AssertionError("no " + item + " in the hotbar");
	}

	private static ItemStack piece(net.minecraft.world.inventory.AbstractContainerMenu menu) {
		return ((SunAltarMenu) menu).piece();
	}

	/** Shift-clicks the hotbar slot onto the altar. */
	private static void put(ClientGameTestContext context, int hotbar) {
		context.runOnClient(client -> client.gameMode.handleContainerInput(client.player.containerMenu.containerId,
				client.player.containerMenu.slots.size() - 9 + hotbar, 0, ContainerInput.QUICK_MOVE, client.player));
		context.waitFor(client -> !piece(client.player.containerMenu).isEmpty());
		context.waitTicks(3);
	}

	/** Moves the mouse onto the button. */
	private static void press(ClientGameTestContext context) {
		double[] at = context.computeOnClient(client -> new double[] {
				((client.getWindow().getGuiScaledWidth() - SunAltarMenu.WIDTH) / 2 + 71) * (double) client.getWindow().getGuiScale(),
				((client.getWindow().getGuiScaledHeight() - SunAltarMenu.HEIGHT) / 2 + 50) * (double) client.getWindow().getGuiScale()});
		context.getInput().setCursorPos(at[0], at[1]);
		context.waitTicks(2);
	}

	private static void click(ClientGameTestContext context) {
		press(context);
		context.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
		context.waitTicks(2);
	}

	private static void check(boolean ok, String message) {
		if (!ok) {
			throw new AssertionError(message);
		}
	}
}
