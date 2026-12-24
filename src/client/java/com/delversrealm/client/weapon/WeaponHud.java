package com.delversrealm.client.weapon;

import com.delversrealm.DelversRealm;
import com.delversrealm.client.DelversRealmClient;
import com.delversrealm.item.HammerThrow;
import com.delversrealm.item.HammerWave;
import com.delversrealm.item.MistBow;
import com.delversrealm.item.ModItems;
import com.delversrealm.item.SandDance;
import com.delversrealm.item.SunBreak;
import com.delversrealm.item.SunCombo;
import com.delversrealm.item.Targets;
import com.delversrealm.item.Technique;
import com.delversrealm.item.Techniques;
import com.delversrealm.item.ThunderDash;
import com.delversrealm.item.TridentRush;
import com.delversrealm.item.UmbralStorm;
import com.delversrealm.item.WeaponSwings;
import com.delversrealm.item.WeaponSwings.Style;
import com.delversrealm.item.WhipPull;
import com.delversrealm.item.WhipThorns;
import com.delversrealm.network.WeaponSkillPayload;
import java.util.List;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/**
 * Under the crosshair while one of the weapons of the realms is held: how to use it, for a while after it was taken up, and a bar:
 * the wait for the next dash or cut, or the gauge, the flames and the force of the slam of the greatsword. The trident, the whip and the
 * hammer have two, one for each technique, the twin blades, the bow, the axe and the staff four, the others three.
 */
public final class WeaponHud {
	private static final int PART = 7;
	private static final int WIDTH = SunCombo.CHARGE_FULL * PART - 1;
	/** Below the game's own sign for a fully wound up attack. */
	private static final int TOP = 27;
	/** The controls are shown for so many ticks, the last of them fading. */
	private static final int SHOWN = 160;
	private static final int FADING = 20;

	private static final int DARK = 0x90000000;
	private static final int THUNDER = 0xFF7FE8FF;
	private static final int THUNDER_DIM = 0xFF2C7A94;
	private static final int SUN = 0xFFE0451C;
	private static final int SUN_BRIGHT = 0xFFFFE39A;
	private static final int SUN_DIM = 0xFF4A1006;
	private static final int UMBRAL = 0xFFB98CFF;
	private static final int UMBRAL_DIM = 0xFF5B3A8C;

	private static final int OCEAN = 0xFF7DF0E6;
	private static final int OCEAN_DIM = 0xFF2A6F86;
	private static final int RUSH = 0xFF5AA8FF;
	private static final int RUSH_DIM = 0xFF27487A;

	private static final int WHIP = 0xFF8DE86A;
	private static final int WHIP_DIM = 0xFF2F6B33;
	private static final int THORNS = 0xFFE0C860;
	private static final int THORNS_DIM = 0xFF6B5A24;

	private static final int FLURRY = 0xFF6FE0C0;
	private static final int FLURRY_DIM = 0xFF24604F;

	private static final int STORM = 0xFF9FB4FF;
	private static final int SURGE = 0xFFFFF27A;
	private static final int SURGING = 0xFFFFFFFF;
	private static final int LAVA = 0xFFFF8A2B;
	private static final int BREAK = 0xFFFFD04A;
	private static final int WHIRL = 0xFFFF5A78;
	private static final int REAP = 0xFFE03050;

	private static final int PRISM = 0xFFC79BFF;
	private static final int PRISM_BRIGHT = 0xFFFFC2EE;
	private static final int PRISM_DIM = 0xFF5F4488;
	private static final int THROW = 0xFFFF8FD0;
	private static final int THROW_DIM = 0xFF7A3A63;

	private static final int VEIL = 0xFFF2D27A;
	private static final int FRENZY = 0xFFFFB03A;
	private static final int CLOUD = 0xFFCDB58A;
	private static final int BLADES = 0xFFFFE9B0;

	private static final int DRAWN = 0xFFA9E4EC;
	private static final int DRAWN_FULL = 0xFFF4FFFF;
	private static final int RAIN = 0xFF7FC8F0;
	private static final int BACKSTEP = 0xFFB8D0E0;
	private static final int MIST = 0xFF6FD8C8;

	private static final int SPIN = 0xFFB07CFF;
	private static final int ROOT = 0xFFC2A078;
	private static final int GUARD = 0xFFD8D8E0;
	private static final int AXE = 0xFF6FF0DC;

	private static final int PILLAR = 0xFF2FD8D0;
	private static final int HEAL = 0xFFA8FFC8;
	private static final int MIGHT = 0xFFB58CFF;
	private static final int FLAMES = 0xFFD6FFFA;

	private static Style held;
	private static int since;
	/** Whether somebody is where the dash would go. */
	private static boolean aimed;

	private WeaponHud() {}

	public static void init() {
		HudElementRegistry.addLast(DelversRealm.id("weapon_hud"), WeaponHud::draw);
		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			Style now = client.player == null ? null : Style.of(client.player.getMainHandItem());
			if (now != held) {
				held = now;
				since = WeaponMotions.ticks();
			}
			aimed = now == Style.TWIN ? SandDance.target(client.player) != null : (now == Style.THUNDER || now == Style.WHIP) && Targets.aimedAt(client.player, now == Style.WHIP ? WhipPull.RANGE : ThunderDash.RANGE) != null;
		});
	}

	/** The key for the skill of the greatsword, the trident, the whip, the hammer, the twin blades, the bow, the axe or the staff: asks the server for it, or says why nothing happens. */
	public static void skill(Minecraft client) {
		LocalPlayer player = client.player;
		if (player == null || client.screen != null || !ClientPlayNetworking.canSend(WeaponSkillPayload.TYPE)) {
			return;
		}
		if (four(Style.of(player.getMainHandItem()))) {
			WeaponMotions.press(client, player, WeaponSwings.SKILL);
			return;
		}
		if (player.getMainHandItem().is(ModItems.POSEIDON_TRIDENT) || player.getMainHandItem().is(ModItems.VERDANT_WHIP)
				|| player.getMainHandItem().is(ModItems.PRISM_HAMMER)) {
			ClientPlayNetworking.send(new WeaponSkillPayload()); // the bar shows whether it is time
			return;
		}
		if (!player.getMainHandItem().is(ModItems.SUN_GREATSWORD)) {
			return;
		}
		ItemStack sword = player.getMainHandItem();
		if (SunCombo.ready(sword, player.level().getGameTime())) {
			ClientPlayNetworking.send(new WeaponSkillPayload());
		} else if (SunCombo.sinceIgnited(sword, player.level().getGameTime()) < 0) {
			client.gui.setOverlayMessage(Component.translatable("hud.delversrealm.sun_not_ready", SunCombo.charge(sword), SunCombo.CHARGE_FULL), false);
		}
	}

	private static void draw(GuiGraphicsExtractor graphics, DeltaTracker delta) {
		Minecraft client = Minecraft.getInstance();
		LocalPlayer player = client.player;
		if (player == null || client.options.hideGui || player.isSpectator()) {
			return;
		}
		ItemStack stack = player.getMainHandItem();
		Style style = Style.of(stack);
		if (style == null) {
			return;
		}
		int left = graphics.guiWidth() / 2 - WIDTH / 2;
		int top = graphics.guiHeight() / 2 + TOP;
		graphics.fill(left - 1, top - 1, left + WIDTH + 1, top + (style == Style.TRIDENT || style == Style.HAMMER ? 8 : four(style) ? 16 : 12), DARK);
		float ready = 1.0f - player.getCooldowns().getCooldownPercent(stack, delta.getGameTimeDeltaPartialTick(false));
		switch (style) {
			// bright when a click would do something
			case THUNDER -> bar(graphics, left, top, ready, ready >= 1.0f && aimed ? THUNDER : THUNDER_DIM);
			case SCYTHE -> bar(graphics, left, top, ready, ready >= 1.0f ? UMBRAL : UMBRAL_DIM);
			case TRIDENT -> {
				bar(graphics, left, top, ready, ready >= 1.0f ? OCEAN : OCEAN_DIM);
				float rush = 1.0f - TridentRush.waiting(player, delta.getGameTimeDeltaPartialTick(false));
				bar(graphics, left, top + 4, rush, rush >= 1.0f ? RUSH : RUSH_DIM);
			}
			case WHIP -> {
				bar(graphics, left, top, ready, ready >= 1.0f && aimed ? WHIP : WHIP_DIM);
				float thorns = 1.0f - WhipThorns.waiting(player, delta.getGameTimeDeltaPartialTick(false));
				bar(graphics, left, top + 4, thorns, thorns >= 1.0f ? THORNS : THORNS_DIM);
				float flurry = 1.0f - WeaponSwings.waiting(player, delta.getGameTimeDeltaPartialTick(false));
				bar(graphics, left, top + 8, flurry, flurry >= 1.0f ? FLURRY : FLURRY_DIM);
			}
			case HAMMER -> {
				int raised = WeaponMotions.raisedFor(player);
				boolean full = raised >= HammerWave.FULL;
				if (raised >= 0) {
					bar(graphics, left, top, raised / (float) HammerWave.FULL, full ? PRISM_BRIGHT : PRISM);
					centred(client, graphics, Component.translatable(full ? "hud.delversrealm.wave_full" : "hud.delversrealm.wave"), top + 11, PRISM_BRIGHT);
				} else {
					bar(graphics, left, top, ready, ready >= 1.0f ? PRISM : PRISM_DIM);
				}
				float away = 1.0f - HammerThrow.waiting(player, delta.getGameTimeDeltaPartialTick(false));
				bar(graphics, left, top + 4, away, away >= 1.0f ? THROW : THROW_DIM);
			}
			case TWIN -> {
				float partialTick = delta.getGameTimeDeltaPartialTick(false);
				wait(graphics, left, top, Technique.VANISH.waiting(player, partialTick), aimed, VEIL);
				wait(graphics, left, top + 4, Technique.FRENZY.waiting(player, partialTick), true, FRENZY);
				wait(graphics, left, top + 8, Technique.SANDSTORM.waiting(player, partialTick), true, CLOUD);
				wait(graphics, left, top + 12, Technique.BLADES.waiting(player, partialTick), true, BLADES);
			}
			case BOW -> {
				float partialTick = delta.getGameTimeDeltaPartialTick(false);
				int drawn = WeaponMotions.raisedFor(player);
				if (drawn >= 0) {
					bar(graphics, left, top, drawn / (float) MistBow.FULL, drawn >= MistBow.FULL ? DRAWN_FULL : DRAWN);
				} else {
					wait(graphics, left, top, 1.0f - ready, true, DRAWN);
				}
				wait(graphics, left, top + 4, Technique.ARROW_RAIN.waiting(player, partialTick), true, RAIN);
				wait(graphics, left, top + 8, Technique.BACKSTEP.waiting(player, partialTick), true, BACKSTEP);
				wait(graphics, left, top + 12, Technique.MIST.waiting(player, partialTick), true, MIST);
			}
			case AXE -> {
				float partialTick = delta.getGameTimeDeltaPartialTick(false);
				wait(graphics, left, top, Technique.SPIN.waiting(player, partialTick), true, SPIN);
				wait(graphics, left, top + 4, Technique.ROOT_BIND.waiting(player, partialTick), true, ROOT);
				wait(graphics, left, top + 8, Technique.GUARD_BREAK.waiting(player, partialTick), true, GUARD);
				wait(graphics, left, top + 12, Technique.AXE_THROW.waiting(player, partialTick), true, AXE);
			}
			case STAFF -> {
				float partialTick = delta.getGameTimeDeltaPartialTick(false);
				wait(graphics, left, top, Technique.PILLAR.waiting(player, partialTick), true, PILLAR);
				wait(graphics, left, top + 4, Technique.HEAL.waiting(player, partialTick), true, HEAL);
				wait(graphics, left, top + 8, Technique.EMPOWER.waiting(player, partialTick), true, MIGHT);
				wait(graphics, left, top + 12, Technique.FLAME_RING.waiting(player, partialTick), true, FLAMES);
			}
			case SUN -> sun(client, player, stack, graphics, left, top);
		}
		if (style == Style.THUNDER || style == Style.SCYTHE || style == Style.SUN) {
			techniques(client, player, style, delta.getGameTimeDeltaPartialTick(false), graphics, left, top);
		}
		int age = WeaponMotions.ticks() - since;
		if (style == held && age < SHOWN && WeaponMotions.gatheredFor(player) < 0) {
			int alpha = Math.clamp((SHOWN - age) * 255 / FADING, 8, 255);
			int line = top + (four(style) ? 22 : 18);
			for (Component text : controls(style, client.options)) {
				centred(client, graphics, text, line, alpha << 24 | 0xFFFFFF);
				line += 10;
			}
		}
	}

	/** The second and third bar: the waits of the two techniques, for as long as it lasts the time left to blink, or the force gathered. */
	private static void techniques(Minecraft client, LocalPlayer player, Style style, float partialTick, GuiGraphicsExtractor graphics, int left, int top) {
		int second = style == Style.THUNDER ? STORM : style == Style.SUN ? LAVA : WHIRL;
		int third = style == Style.THUNDER ? SURGE : style == Style.SUN ? BREAK : REAP;
		float ready = 1.0f - Technique.of(style, WeaponSwings.SECOND).waiting(player, partialTick);
		bar(graphics, left, top + 4, ready, ready >= 1.0f ? second : dim(second));
		float surging = style == Style.THUNDER ? Techniques.surging(player, partialTick) : 0.0f;
		int gathered = WeaponMotions.gatheredFor(player);
		if (surging > 0.0f) {
			bar(graphics, left, top + 8, surging, SURGING);
		} else if (gathered >= 0) {
			int full = style == Style.SUN ? SunBreak.FULL : UmbralStorm.FULL;
			bar(graphics, left, top + 8, gathered / (float) full, gathered >= full ? SURGING : third);
			String key = "hud.delversrealm." + (style == Style.SUN ? "sun_break" : "great_reap");
			centred(client, graphics, Component.translatable(gathered >= full ? key + "_full" : key), top + 15, SUN_BRIGHT);
		} else {
			ready = 1.0f - Technique.of(style, WeaponSwings.THIRD).waiting(player, partialTick);
			bar(graphics, left, top + 8, ready, ready >= 1.0f ? third : dim(third));
		}
	}

	/** Whether it has four bars, and a technique with the key for the skill. */
	private static boolean four(Style style) {
		return style == Style.TWIN || style == Style.BOW || style == Style.AXE || style == Style.STAFF;
	}

	private static int dim(int colour) {
		return 0xFF000000 | colour >> 1 & 0x7F7F7F;
	}

	private static List<Component> controls(Style style, Options options) {
		Component attack = options.keyAttack.getTranslatedKeyMessage();
		Component use = options.keyUse.getTranslatedKeyMessage();
		String key = "hud.delversrealm.controls." + style.name().toLowerCase(java.util.Locale.ROOT);
		Component swings = style == Style.WHIP || style == Style.HAMMER
				? Component.translatable(key + ".strokes", attack, DelversRealmClient.WEAPON_SECOND.getTranslatedKeyMessage(), DelversRealmClient.WEAPON_THIRD.getTranslatedKeyMessage())
				: Component.translatable("hud.delversrealm.controls.attack", attack);
		Component skill = DelversRealmClient.WEAPON_SKILL.getTranslatedKeyMessage();
		return style == Style.TRIDENT || style == Style.WHIP || style == Style.HAMMER
				? List.of(swings, Component.translatable(key, use), Component.translatable(key + ".skill", skill))
				: List.of(swings, Component.translatable(key, use, skill),
						Component.translatable(key + ".techniques", DelversRealmClient.WEAPON_SECOND.getTranslatedKeyMessage(), DelversRealmClient.WEAPON_THIRD.getTranslatedKeyMessage()));
	}

	private static void sun(Minecraft client, LocalPlayer player, ItemStack stack, GuiGraphicsExtractor graphics, int left, int top) {
		int raised = WeaponMotions.raisedFor(player);
		if (raised >= 0) {
			float power = SunCombo.power(raised);
			bar(graphics, left, top, Math.min(1.0f, raised / (float) SunCombo.SLAM_FULL), power >= 1.0f ? SUN_BRIGHT : SUN);
			centred(client, graphics, Component.translatable(power >= 1.0f ? "hud.delversrealm.slam_full" : "hud.delversrealm.slam"), top + 15, SUN_BRIGHT);
			return;
		}
		long burning = SunCombo.sinceIgnited(stack, player.level().getGameTime());
		if (burning >= 0) {
			bar(graphics, left, top, (SunCombo.FLAME_AT + SunCombo.FLAME_TICKS - burning) / (float) SunCombo.FLAME_TICKS, SUN_BRIGHT);
			return;
		}
		int charge = SunCombo.charge(stack);
		boolean full = charge >= SunCombo.CHARGE_FULL;
		int lit = full && WeaponMotions.ticks() / 5 % 2 == 0 ? SUN_BRIGHT : SUN; // the full gauge pulses
		for (int i = 0; i < SunCombo.CHARGE_FULL; i++) {
			graphics.fill(left + i * PART, top, left + i * PART + PART - 1, top + 3, i < charge ? lit : SUN_DIM);
		}
		if (full) {
			centred(client, graphics, Component.translatable("hud.delversrealm.sun_ready", DelversRealmClient.WEAPON_SKILL.getTranslatedKeyMessage()), top - 12, SUN_BRIGHT);
		}
	}

	private static void bar(GuiGraphicsExtractor graphics, int left, int top, float share, int colour) {
		graphics.fill(left, top, left + Math.round(WIDTH * Math.clamp(share, 0.0f, 1.0f)), top + 3, colour);
	}

	/** The bar of something with {@code left} of its wait still to go, bright when the key would do something. */
	private static void wait(GuiGraphicsExtractor graphics, int left, int top, float waiting, boolean possible, int colour) {
		bar(graphics, left, top, 1.0f - waiting, waiting <= 0.0f && possible ? colour : dim(colour));
	}

	private static void centred(Minecraft client, GuiGraphicsExtractor graphics, Component text, int y, int colour) {
		graphics.text(client.font, text, graphics.guiWidth() / 2 - client.font.width(text) / 2, y, colour);
	}
}
