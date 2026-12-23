package com.delversrealm.client.guide;

import com.delversrealm.client.monster.MonsterRenderState;
import com.delversrealm.dungeon.Bestiary;
import com.delversrealm.item.ModItems;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.ArmedEntityRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.util.Util;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** A boss on a page of the guide book: it turns slowly, and shows an attack when asked to. It is not in the world. */
final class BossPortrait {
	private static final int FULL_LIGHT = 0xF000F0;
	/** Milliseconds for one turn. */
	private static final long TURN = 14000;
	/** Milliseconds it stands still, facing the reader, to show an attack. */
	private static final long SHOWING = 3000;
	/** Ticks a swing of a vanilla monster takes. */
	private static final float SWING = 12.0f;

	private final Bestiary.Entry entry;
	private final LivingEntity model;
	private final long since = Util.getMillis();
	/** From when on it turns, starting with its front. */
	private long turnsFrom = since;
	private Bestiary.Attack attack;
	private long attackSince;

	BossPortrait(Bestiary.Entry entry, Minecraft minecraft) {
		this.entry = entry;
		this.model = entry.type().create(minecraft.level, EntitySpawnReason.LOAD);
		if (entry == Bestiary.Entry.ABYSS_KING) {
			model.setItemSlot(EquipmentSlot.HEAD, new ItemStack(ModItems.ABYSS_CROWN));
			model.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.NETHERITE_SWORD));
		}
	}

	void show(Bestiary.Attack what) {
		attack = what;
		attackSince = Util.getMillis();
		turnsFrom = attackSince + SHOWING;
	}

	void draw(GuiGraphicsExtractor graphics, int x0, int y0, int x1, int y1) {
		EntityRenderer<? super LivingEntity, ?> renderer = Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(model);
		LivingEntityRenderState state = (LivingEntityRenderState) renderer.createRenderState(model, 1.0f);
		long now = Util.getMillis();
		state.shadowPieces.clear();
		state.outlineColor = 0;
		state.nameTag = null;
		state.lightCoords = FULL_LIGHT;
		state.ageInTicks = (now - since) / 50.0f;
		state.bodyRot = 150.0f + Math.max(0, now - turnsFrom) % TURN * 360.0f / TURN;
		state.yRot = 0.0f;
		state.xRot = 0.0f;
		float ticks = (now - attackSince) / 50.0f;
		if (attack != null && attack.action() != null) {
			if (state instanceof MonsterRenderState monster) {
				monster.action = attack.action();
				monster.actionTime = ticks;
			} else if (state instanceof ArmedEntityRenderState armed) {
				armed.attackTime = ticks < SWING ? ticks / SWING : 0.0f;
			}
		}
		// wings reach beyond the hitbox, raised hammers and fists farther, and the beast is longer than it is high
		float room = entry == Bestiary.Entry.EMBER_SIEGE_BEAST ? 2.1f : entry == Bestiary.Entry.OCEAN_SERAPH || entry == Bestiary.Entry.STORM_SERAPH || entry == Bestiary.Entry.BLOOD_SERAPH ? 1.9f : entry.boss && entry != Bestiary.Entry.ABYSS_KING ? 1.85f : 1.45f;
		float scale = (y1 - y0) / (state.boundingBoxHeight * room);
		graphics.entity(state, scale, new Vector3f(0.0f, state.boundingBoxHeight / 2.0f + 0.0625f, 0.0f),
				new Quaternionf().rotateZ((float) Math.PI).rotateX(0.12f), null, x0, y0, x1, y1);
	}
}
