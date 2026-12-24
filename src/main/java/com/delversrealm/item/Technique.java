package com.delversrealm.item;

import com.delversrealm.DelversRealm;
import com.delversrealm.item.WeaponSwings.Style;
import java.util.Locale;
import java.util.Optional;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.UseCooldown;

/** The techniques of the weapons with keys of their own, and the waits between them. Both sides know all of this. */
public enum Technique {
	/** Thunder sword: five cuts from all sides three blocks ahead, then down from above. */
	STORM(Style.THUNDER, WeaponSwings.SECOND, 200, false),
	/** Thunder sword: for a while each press of the key blinks ahead and cuts. */
	SURGE(Style.THUNDER, WeaponSwings.THIRD, 900, false),
	/** Sun greatsword: a crack full of lava runs ahead. */
	FISSURE(Style.SUN, WeaponSwings.SECOND, 200, false),
	/** Sun greatsword: a huge flying cut, for which force is gathered. */
	SUN_BREAK(Style.SUN, WeaponSwings.THIRD, 240, true),
	/** Umbral scythe: whirled around for as long as the key is held, then thrown. */
	WHIRL(Style.SCYTHE, WeaponSwings.SECOND, 240, true),
	/** Umbral scythe: a great flying cut, for which force is gathered, and which breaks into five. */
	GREAT_REAP(Style.SCYTHE, WeaponSwings.THIRD, 240, true),
	/** Twin blades: gone, and behind the enemy aimed at; with the use key. */
	VANISH(Style.TWIN, WeaponSwings.USE, 100, false),
	/** Twin blades: eight cuts, faster and faster, and one with both. */
	FRENZY(Style.TWIN, WeaponSwings.SKILL, 200, false),
	/** Twin blades: a cloud of sand in which enemies lose sight of everybody. */
	SANDSTORM(Style.TWIN, WeaponSwings.SECOND, 300, false),
	/** Twin blades: both are thrown and come back. */
	BLADES(Style.TWIN, WeaponSwings.THIRD, 160, false),
	/** Mist longbow: an arrow goes up, and many come down where the player looks. */
	ARROW_RAIN(Style.BOW, WeaponSwings.SKILL, 240, false),
	/** Mist longbow: a leap back, with a shot in the middle of it. */
	BACKSTEP(Style.BOW, WeaponSwings.SECOND, 100, false),
	/** Mist longbow: an arrow that leaves a mist where it ends, in which enemies are slow. */
	MIST(Style.BOW, WeaponSwings.THIRD, 300, false),
	/** Axe of the withered king: swung around for as long as the use key is held; the wait begins when it is let go. */
	SPIN(Style.AXE, WeaponSwings.USE, 80, true),
	/** Axe of the withered king: a root runs ahead and holds everybody in its way. */
	ROOT_BIND(Style.AXE, WeaponSwings.SKILL, 200, false),
	/** Axe of the withered king: a blow that takes shields and armour out of use. */
	GUARD_BREAK(Style.AXE, WeaponSwings.SECOND, 160, false),
	/** Axe of the withered king: thrown over the head, it comes back. */
	AXE_THROW(Style.AXE, WeaponSwings.THIRD, 160, false),
	/** Soulfire staff: a pillar of fire where the player looks; with the use key. */
	PILLAR(Style.STAFF, WeaponSwings.USE, 120, false),
	/** Soulfire staff: a ring that heals the player and those on their side. */
	HEAL(Style.STAFF, WeaponSwings.SKILL, 400, false),
	/** Soulfire staff: makes the player and those on their side stronger for a while. */
	EMPOWER(Style.STAFF, WeaponSwings.SECOND, 500, false),
	/** Soulfire staff: a ring of fire that spreads all around. */
	FLAME_RING(Style.STAFF, WeaponSwings.THIRD, 240, false);

	public final Style style;
	/** Which of the keys, and how long it is until the next one, in ticks. */
	public final int key;
	public final int cooldown;
	/** Whether it goes on until the key is let go. */
	public final boolean held;
	final Identifier id = DelversRealm.id("technique/" + name().toLowerCase(Locale.ROOT));
	/** Only there to ask the game how long the wait still is. */
	private ItemStack timer;

	/** Whether it takes its user somewhere else, or keeps them in the air. */
	public boolean travels() {
		return this == STORM || this == SURGE || this == VANISH || this == BACKSTEP;
	}

	Technique(Style style, int key, int cooldown, boolean held) {
		this.style = style;
		this.key = key;
		this.cooldown = cooldown;
		this.held = held;
	}

	/** Null if weapons of that style do something else with that key, or nothing. */
	public static Technique of(Style style, int key) {
		for (Technique technique : values()) {
			if (technique.style == style && technique.key == key) {
				return technique;
			}
		}
		return null;
	}

	static ItemStack timer(Identifier group) {
		ItemStack timer = new ItemStack(Items.CLOCK);
		timer.set(DataComponents.USE_COOLDOWN, new UseCooldown(1.0f, Optional.of(group)));
		return timer;
	}

	/** The part of the wait that is left, from 1 to 0. */
	public float waiting(Player player, float partialTick) {
		if (timer == null) {
			timer = timer(id);
		}
		return player.getCooldowns().getCooldownPercent(timer, partialTick);
	}

	/** Whether pressing the key would do something. */
	public boolean ready(Player player) {
		return waiting(player, 0.0f) <= 0.0f || this == SURGE && Techniques.surging(player, 0.0f) > 0.0f;
	}
}
