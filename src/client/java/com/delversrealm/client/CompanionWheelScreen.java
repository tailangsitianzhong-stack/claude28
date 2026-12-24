package com.delversrealm.client;

import com.delversrealm.companion.CompanionCommand;
import com.delversrealm.companion.CompanionCommands;
import com.delversrealm.network.CompanionCommandPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

/** Command wheel: one button per order, arranged in a ring around a label naming the target. */
public class CompanionWheelScreen extends Screen {
	private static final int RADIUS = 72;
	private static final int BUTTON_W = 84;
	private static final int BUTTON_H = 20;

	private final int target;
	private final Component targetName;

	/** @param target entity id of the companion under the crosshair, or {@link CompanionCommands#ALL} */
	public CompanionWheelScreen(int target, Component targetName) {
		super(Component.translatable("companion.delversrealm.wheel.title"));
		this.target = target;
		this.targetName = targetName;
	}

	@Override
	protected void init() {
		int cx = this.width / 2;
		int cy = this.height / 2;

		Button label = Button.builder(targetName, b -> {})
				.bounds(cx - BUTTON_W / 2 - 8, cy - BUTTON_H / 2, BUTTON_W + 16, BUTTON_H).build();
		label.active = false;
		this.addRenderableWidget(label);

		CompanionCommand[] commands = CompanionCommand.values();
		for (int i = 0; i < commands.length; i++) {
			CompanionCommand command = commands[i];
			double angle = -Math.PI / 2 + 2 * Math.PI * i / commands.length;
			int x = cx + (int) Math.round(Math.cos(angle) * (RADIUS + 20)) - BUTTON_W / 2;
			int y = cy + (int) Math.round(Math.sin(angle) * RADIUS) - BUTTON_H / 2;
			Component text = Component.literal((i + 1) + ". ").append(Component.translatable(command.translationKey()));
			this.addRenderableWidget(Button.builder(text, b -> send(command)).bounds(x, y, BUTTON_W, BUTTON_H).build());
		}
	}

	private void send(CompanionCommand command) {
		if (ClientPlayNetworking.canSend(CompanionCommandPayload.TYPE)) {
			ClientPlayNetworking.send(new CompanionCommandPayload(command.ordinal(), target));
		}
		this.onClose();
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		int key = event.key();
		if (key >= GLFW.GLFW_KEY_1 && key < GLFW.GLFW_KEY_1 + CompanionCommand.values().length) {
			send(CompanionCommand.values()[key - GLFW.GLFW_KEY_1]);
			return true;
		}
		if (DelversRealmClient.OPEN_COMPANION_WHEEL.matches(event)) { // the key that opened it, whatever it has been set to
			this.onClose();
			return true;
		}
		return super.keyPressed(event);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
