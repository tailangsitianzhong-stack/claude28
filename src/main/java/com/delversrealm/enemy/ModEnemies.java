package com.delversrealm.enemy;

import com.delversrealm.DelversRealm;
import com.delversrealm.dungeon.CannonBall;
import com.delversrealm.dungeon.ClockCannon;
import com.delversrealm.dungeon.CourseDevice;
import com.delversrealm.dungeon.FirePlace;
import com.delversrealm.dungeon.HolyFlame;
import com.delversrealm.dungeon.RiddleProp;
import com.delversrealm.dungeon.SealedGate;
import com.delversrealm.dungeon.SpiritLantern;
import com.delversrealm.dungeon.TimeCore;
import com.delversrealm.dungeon.VoidCannon;
import com.delversrealm.dungeon.VoidShell;
import com.delversrealm.dungeon.WaypointStele;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * The monsters made for this mod, and their spawn eggs. Which dungeon role each fills is set by the entity type tags.
 * The themes share what each role does; they differ in looks, sounds, the timing of their animations and where
 * their animations show the blow landing.
 */
public final class ModEnemies {
	private static final List<Item> EGGS = new ArrayList<>();

	// ---- mossy ruins ----
	public static final EntityType<Brawler> RUIN_SOLDIER = brawler("ruin_soldier", 0.7f, 1.3f, Brawler.soldier(),
			new Look(SoundEvents.DEEPSLATE_BRICKS_HIT, SoundEvents.DEEPSLATE_BRICKS_BREAK).of("stone"),
			new Brawler.Swing(14, 7, 24, 1.8, 60, 0.3, 0.0, false, SoundEvents.PLAYER_ATTACK_SWEEP, 0.6f, 1.2f));
	public static final EntityType<Archer> RUIN_ARCHER = archer("ruin_archer", 0.6f, 1.3f,
			new Look(SoundEvents.MOSS_HIT, SoundEvents.MOSS_BREAK).of("stone"), new Archer.Bow(18, 13, Archer.Missile.ARROW));
	public static final EntityType<Brawler> RUIN_GOLEM = brawler("ruin_golem", 1.1f, 1.5f, Brawler.golem(),
			new Look(SoundEvents.IRON_GOLEM_HURT, SoundEvents.IRON_GOLEM_DEATH).of("stone_big"),
			new Brawler.Swing(19, 11, 36, 2.2, 55, 0.9, 0.25, true, SoundEvents.ANVIL_LAND, 0.5f, 0.6f));
	public static final EntityType<Acolyte> RUIN_ACOLYTE = acolyte("ruin_acolyte", 0.7f, 1.5f,
			new Look(SoundEvents.AMETHYST_BLOCK_HIT, SoundEvents.AMETHYST_BLOCK_BREAK).of("stone"));
	public static final EntityType<Seraph> RUIN_SERAPH = seraph("ruin_seraph", 1.2f, 3.0f,
			new Look(SoundEvents.DEEPSLATE_TILES_HIT, SoundEvents.BEACON_DEACTIVATE).of("stone_big"),
			new Seraph.Blade(18, 9, 2.8, 80, 26, 16, 0.0, 2.5, ParticleTypes.HAPPY_VILLAGER, ParticleTypes.END_ROD));
	public static final EntityType<Boss> RUIN_KNIGHT_LORD = boss("ruin_knight_lord", 2.4f, 5.8f,
			new Look(SoundEvents.IRON_GOLEM_HURT, SoundEvents.WITHER_DEATH),
			new Boss.Style(new Boss.Sweep(40, 16, 4.0, 100),
					new Boss.Slam(52, 20, 0.0, 6.0, false, ParticleTypes.SOUL_FIRE_FLAME, ParticleTypes.POOF),
					new Boss.Call(52, 45, 2.5, 0.75, () -> ModEnemies.RUIN_SOLDIER, () -> ModEnemies.RUIN_ACOLYTE, ParticleTypes.SOUL_FIRE_FLAME),
					BossScene.KING, SoundEvents.BEACON_AMBIENT, 0.6f));

	// ---- crystal mausoleum ----
	public static final EntityType<Brawler> CRYSTAL_SOLDIER = brawler("crystal_soldier", 0.7f, 1.4f, Brawler.soldier(),
			new Look(SoundEvents.AMETHYST_CLUSTER_HIT, SoundEvents.AMETHYST_CLUSTER_BREAK).of("crystal"),
			new Brawler.Swing(14, 7, 24, 1.8, 60, 0.3, 0.0, false, SoundEvents.PLAYER_ATTACK_SWEEP, 0.6f, 1.4f));
	public static final EntityType<Archer> CRYSTAL_ARCHER = archer("crystal_archer", 0.6f, 1.35f,
			new Look(SoundEvents.AMETHYST_CLUSTER_HIT, SoundEvents.AMETHYST_CLUSTER_BREAK).of("crystal"), new Archer.Bow(26, 19, Archer.Missile.ARROW));
	public static final EntityType<Brawler> CRYSTAL_GOLEM = brawler("crystal_golem", 1.1f, 1.6f, Brawler.golem(),
			new Look(SoundEvents.AMETHYST_BLOCK_HIT, SoundEvents.IRON_GOLEM_DEATH).of("crystal_big"),
			new Brawler.Swing(19, 10, 36, 2.2, 55, 0.9, 0.25, true, SoundEvents.AMETHYST_BLOCK_BREAK, 1.2f, 0.5f));
	public static final EntityType<Acolyte> CRYSTAL_ACOLYTE = acolyte("crystal_mausoleum_acolyte", 0.7f, 1.6f,
			new Look(SoundEvents.AMETHYST_BLOCK_HIT, SoundEvents.AMETHYST_BLOCK_BREAK).of("crystal"));
	public static final EntityType<Seraph> CRYSTAL_SERAPH = seraph("crystal_mausoleum_seraph", 1.4f, 3.8f,
			new Look(SoundEvents.AMETHYST_BLOCK_HIT, SoundEvents.BEACON_DEACTIVATE).of("crystal_big"),
			new Seraph.Blade(18, 8, 2.6, 80, 28, 17, 3.0, 2.0, ParticleTypes.WITCH, ParticleTypes.END_ROD));
	public static final EntityType<Boss> CRYSTAL_COLOSSUS = boss("mausoleum_crystal_golem", 2.6f, 5.8f,
			new Look(SoundEvents.AMETHYST_BLOCK_HIT, SoundEvents.WITHER_DEATH),
			new Boss.Style(new Boss.Sweep(40, 16, 3.8, 100),
					new Boss.Slam(52, 20, 4.5, 2.6, false, ParticleTypes.WITCH, ParticleTypes.END_ROD),
					new Boss.Call(52, 21, 3.8, 1.0, () -> ModEnemies.CRYSTAL_SOLDIER, () -> ModEnemies.CRYSTAL_ACOLYTE, ParticleTypes.WITCH),
					BossScene.COLOSSUS, SoundEvents.AMETHYST_BLOCK_CHIME, 0.5f));

	// ---- ember fortress ----
	public static final EntityType<Brawler> EMBER_SOLDIER = brawler("ember_soldier", 0.7f, 1.55f, Brawler.soldier(),
			new Look(SoundEvents.BLAZE_HURT, SoundEvents.BLAZE_DEATH, 1.8).of("flame"),
			new Brawler.Swing(16, 8, 24, 1.8, 60, 0.4, 0.0, false, SoundEvents.PLAYER_ATTACK_SWEEP, 0.6f, 0.9f));
	public static final EntityType<Archer> EMBER_ARCHER = archer("ember_archer", 0.6f, 1.3f,
			new Look(SoundEvents.BLAZE_HURT, SoundEvents.BLAZE_DEATH).of("flame"), new Archer.Bow(32, 15, Archer.Missile.BURNING_ARROW));
	public static final EntityType<Brawler> EMBER_GOLEM = brawler("ember_golem", 1.1f, 1.7f, Brawler.golem(),
			new Look(SoundEvents.IRON_GOLEM_HURT, SoundEvents.IRON_GOLEM_DEATH, 1.85).of("flame_big"),
			new Brawler.Swing(22, 11, 36, 2.2, 55, 0.9, 0.25, true, SoundEvents.ANVIL_LAND, 0.5f, 0.5f));
	public static final EntityType<Acolyte> EMBER_ACOLYTE = acolyte("ember_acolyte", 0.7f, 1.6f,
			new Look(SoundEvents.BLAZE_HURT, SoundEvents.BLAZE_DEATH, 1.8).of("flame"));
	public static final EntityType<SiegeBeast> EMBER_SIEGE_BEAST = register("ember_siege_beast",
			(type, level) -> new SiegeBeast(type, level, new Look(SoundEvents.RAVAGER_HURT, SoundEvents.RAVAGER_DEATH, 3.2).of("flame_big")),
			2.8f, 3.2f, SiegeBeast.attributes());
	public static final EntityType<Boss> EMBER_FORGE_MASTER = boss("ember_forge_master", 2.6f, 5.9f,
			new Look(SoundEvents.IRON_GOLEM_HURT, SoundEvents.WITHER_DEATH, 6.1),
			new Boss.Style(new Boss.Sweep(44, 18, 3.6, 100),
					new Boss.Slam(56, 22, 4.5, 2.6, true, ParticleTypes.FLAME, ParticleTypes.LAVA),
					new Boss.Call(56, 22, 3.9, 1.0, () -> ModEnemies.EMBER_SOLDIER, () -> ModEnemies.EMBER_ACOLYTE, ParticleTypes.FLAME),
					BossScene.FORGE, SoundEvents.BLAZE_AMBIENT, 0.5f));

	// ---- ocean droplet ----
	public static final EntityType<Brawler> OCEAN_SOLDIER = brawler("ocean_soldier", 1.4f, 1.8f, swims(Brawler.soldier()),
			new Look(SoundEvents.TURTLE_HURT, SoundEvents.TURTLE_DEATH).of("water"),
			new Brawler.Swing(16, 8, 24, 1.5, 60, 0.4, 0.0, false, SoundEvents.PLAYER_ATTACK_SWEEP, 0.6f, 1.0f));
	public static final EntityType<Archer> OCEAN_ARCHER = archer("ocean_archer", 1.2f, 2.2f, swims(Archer.attributes()),
			new Look(SoundEvents.SQUID_HURT, SoundEvents.SQUID_DEATH).of("water"), new Archer.Bow(24, 10, Archer.Missile.WATER));
	public static final EntityType<Brawler> OCEAN_GOLEM = brawler("ocean_golem", 1.6f, 2.4f, swims(Brawler.golem()),
			new Look(SoundEvents.IRON_GOLEM_HURT, SoundEvents.IRON_GOLEM_DEATH).of("water_big"),
			new Brawler.Swing(22, 11, 36, 1.95, 55, 0.9, 0.25, true, SoundEvents.ANVIL_LAND, 0.5f, 0.5f));
	public static final EntityType<Acolyte> OCEAN_ACOLYTE = acolyte("ocean_acolyte", 1.0f, 2.0f, swims(Acolyte.attributes()),
			new Look(SoundEvents.DROWNED_HURT_WATER, SoundEvents.DROWNED_DEATH_WATER).of("water"));
	/** Lower than it looks, or the lamps of the lowest rooms would be in its way. */
	public static final EntityType<Seraph> OCEAN_SERAPH = seraph("ocean_seraph", 1.6f, 3.9f, swims(Seraph.attributes()),
			new Look(SoundEvents.GUARDIAN_HURT_LAND, SoundEvents.GUARDIAN_DEATH_LAND).of("water_big"),
			new Seraph.Blade(DungeonMonster.Action.THRUST, DungeonMonster.Action.TIDE, SoundEvents.PLAYER_SPLASH_HIGH_SPEED, 19, 8, 3.7, 22,
					30, 17, 3.4, 2.0, ParticleTypes.GLOW, ParticleTypes.SPLASH, false));
	public static final EntityType<Boss> OCEAN_LEVIATHAN = boss("ocean_leviathan", 3.0f, 6.0f, swims(Boss.attributes()),
			new Look(SoundEvents.ELDER_GUARDIAN_HURT_LAND, SoundEvents.ELDER_GUARDIAN_DEATH_LAND),
			new Boss.Style(new Boss.Sweep(40, 18, 3.0, 100),
					new Boss.Slam(48, 22, 4.6, 2.6, false, ParticleTypes.GLOW, ParticleTypes.SPLASH, 8.6),
					new Boss.Call(52, 22, 4.1, 1.2, () -> ModEnemies.OCEAN_SOLDIER, () -> ModEnemies.OCEAN_ACOLYTE, ParticleTypes.GLOW),
					new Boss.Breath(48, 21, 35, 28.0, 3.8, 8.6, 0.7), BossScene.LEVIATHAN, SoundEvents.ELDER_GUARDIAN_AMBIENT_LAND, 0.5f));

	// ---- violet flash ----
	public static final EntityType<StormSoldier> STORM_SOLDIER = register("storm_soldier", (type, level) -> new StormSoldier(type, level,
			new Look(SoundEvents.COPPER_HIT, SoundEvents.COPPER_BREAK).of("storm"),
			new Brawler.Swing(16, 7, 20, 1.8, 60, 0.3, 0.0, false, SoundEvents.PLAYER_ATTACK_SWEEP, 0.6f, 1.6f)),
			0.8f, 1.7f, Brawler.soldier().add(Attributes.MOVEMENT_SPEED, 0.3));
	public static final EntityType<Archer> STORM_ARCHER = archer("storm_archer", 0.8f, 1.7f,
			new Look(SoundEvents.COPPER_HIT, SoundEvents.COPPER_BREAK).of("storm"), new Archer.Bow(32, 15, Archer.Missile.LIGHTNING));
	public static final EntityType<StormGolem> STORM_GOLEM = register("storm_golem", (type, level) -> new StormGolem(type, level,
			new Look(SoundEvents.IRON_GOLEM_HURT, SoundEvents.IRON_GOLEM_DEATH).of("storm_big"),
			new Brawler.Swing(24, 12, 40, 1.95, 55, 0.9, 0.25, true, SoundEvents.ANVIL_LAND, 0.5f, 0.7f)), 1.6f, 1.8f, Brawler.golem());
	public static final EntityType<Acolyte> STORM_ACOLYTE = register("storm_acolyte", (type, level) -> new Acolyte(type, level,
			new Look(SoundEvents.AMETHYST_BLOCK_HIT, SoundEvents.AMETHYST_BLOCK_BREAK).of("storm"), Acolyte.Gift.SPEED), 0.9f, 1.8f, Acolyte.attributes());
	public static final EntityType<Seraph> STORM_SERAPH = seraph("storm_seraph", 1.8f, 3.9f,
			new Look(SoundEvents.COPPER_HIT, SoundEvents.BEACON_DEACTIVATE).of("storm_big"),
			new Seraph.Blade(DungeonMonster.Action.THRUST, DungeonMonster.Action.JUDGMENT, SoundEvents.LIGHTNING_BOLT_IMPACT, 21, 9, 4.5, 22, 34, 18,
					4.5, 1.8, Sparks.VIOLET, ParticleTypes.ELECTRIC_SPARK, true));
	/** Its name is from before its model was there: it is a knight with a morning star. */
	public static final EntityType<Boss> STORM_SWORDMASTER = boss("storm_swordmaster", 3.0f, 5.6f,
			new Look(SoundEvents.IRON_GOLEM_HURT, SoundEvents.WITHER_DEATH),
			new Boss.Style(new Boss.Sweep(46, 19, 5.3, 100),
					new Boss.Slam(50, 22, 5.5, 2.6, false, Sparks.VIOLET, ParticleTypes.ELECTRIC_SPARK, 9.0),
					new Boss.Call(56, 24, 3.9, 1.0, () -> ModEnemies.STORM_SOLDIER, () -> ModEnemies.STORM_ACOLYTE, ParticleTypes.ELECTRIC_SPARK),
					null, new Boss.Flash(44, 30, 24, 9, 4, 14.0, 5.0), new Boss.Flurry(48, List.of(16, 23, 30), 4.6, 5.8, 75), BossScene.STORM_LORD, SoundEvents.BEACON_AMBIENT, 1.2f));

	// ---- crimson soul: their blows mend them ----
	public static final EntityType<BloodSoldier> BLOOD_SOLDIER = register("blood_soldier", (type, level) -> new BloodSoldier(type, level,
			Look.thirsty(SoundEvents.AMETHYST_CLUSTER_HIT, SoundEvents.AMETHYST_CLUSTER_BREAK, 1.0f).of("blood"),
			new Brawler.Swing(25, 10, 32, 1.8, 180, 0.3, 0.0, false, SoundEvents.PLAYER_ATTACK_SWEEP, 0.6f, 0.8f)), 0.8f, 1.7f, Brawler.soldier());
	public static final EntityType<Archer> BLOOD_ARCHER = archer("blood_archer", 0.8f, 1.7f,
			new Look(SoundEvents.AMETHYST_CLUSTER_HIT, SoundEvents.AMETHYST_CLUSTER_BREAK).of("blood"), new Archer.Bow(27, 8, Archer.Missile.SPLINTERS));
	public static final EntityType<BloodGolem> BLOOD_GOLEM = register("blood_golem", (type, level) -> new BloodGolem(type, level,
			new Look(SoundEvents.AMETHYST_BLOCK_HIT, SoundEvents.IRON_GOLEM_DEATH).of("blood_big"),
			new Brawler.Swing(32, 17, 46, 1.6, 50, 0.3, 0.55, true, SoundEvents.AMETHYST_BLOCK_BREAK, 1.2f, 0.4f)), 1.6f, 1.9f, Brawler.golem());
	public static final EntityType<Acolyte> BLOOD_ACOLYTE = register("blood_acolyte", (type, level) -> new Acolyte(type, level,
			new Look(SoundEvents.AMETHYST_BLOCK_HIT, SoundEvents.AMETHYST_BLOCK_BREAK).of("blood"), Acolyte.Gift.BLOOD), 0.8f, 1.9f, Acolyte.attributes());
	public static final EntityType<BloodSeraph> BLOOD_SERAPH = register("blood_seraph", (type, level) -> new BloodSeraph(type, level,
			Look.thirsty(SoundEvents.AMETHYST_BLOCK_HIT, SoundEvents.BEACON_DEACTIVATE, 1.0f).of("blood_big")), 1.6f, 3.8f, Seraph.attributes());
	/** Its sweep, slam and call are other blows than those of the other bosses, see {@link Reaper}. */
	public static final EntityType<Boss> BLOOD_REAPER = register("blood_reaper", (type, level) -> new Reaper(type, level,
			Look.thirsty(SoundEvents.WITHER_SKELETON_HURT, SoundEvents.WITHER_DEATH, 0.8f),
			new Boss.Style(new Boss.Sweep(44, 20, 4.2, 55),
					new Boss.Slam(54, 21, 6.6, 2.1, false, Blood.RED, Blood.RED),
					new Boss.Call(60, 32, 2.9, 1.4, () -> ModEnemies.BLOOD_SOLDIER, () -> ModEnemies.BLOOD_ACOLYTE, Blood.RED),
					BossScene.REAPER, SoundEvents.SOUL_ESCAPE.value(), 0.5f)), 2.8f, 4.6f, Boss.attributes());

	// ---- the Forgotten Ruins: two for each region, in the open as well as in the great ruins, and one for the ruins alone ----
	public static final EntityType<Brawler> MOSS_SENTINEL = brawler("moss_sentinel", 0.9f, 1.95f, stats(28, 6, 0.24, 8).add(Attributes.KNOCKBACK_RESISTANCE, 0.4),
			new Look(SoundEvents.STONE_HIT, SoundEvents.DEEPSLATE_BRICKS_BREAK).of("stone"),
			new Brawler.Swing(14, 7, 26, 1.5, 55, 0.4, 0.0, false, SoundEvents.PLAYER_ATTACK_SWEEP, 0.7f, 0.8f));
	public static final EntityType<Archer> MOSS_ARBALIST = archer("moss_arbalist", 0.9f, 1.95f, stats(22, 4, 0.22, 4),
			new Look(SoundEvents.COPPER_HIT, SoundEvents.COPPER_BREAK).of("stone"), new Archer.Bow(30, 22, Archer.Missile.BOLT));
	public static final EntityType<Brawler> TOMB_WARRIOR = brawler("tomb_warrior", 0.8f, 1.95f, stats(26, 7, 0.25, 6),
			new Look(SoundEvents.HUSK_HURT, SoundEvents.HUSK_DEATH).of("sand"),
			new Brawler.Swing(18, 9, 30, 1.8, 60, 0.5, 0.0, false, SoundEvents.PLAYER_ATTACK_SWEEP, 0.8f, 0.7f));
	public static final EntityType<Archer> SAND_ARCHER = archer("sand_archer", 0.7f, 1.9f, stats(18, 4, 0.27, 0),
			new Look(SoundEvents.SAND_HIT, SoundEvents.SAND_BREAK).of("sand"), new Archer.Bow(26, 18, Archer.Missile.ARROW));
	public static final EntityType<Leaper> MIST_STALKER = register("mist_stalker", (type, level) -> new Leaper(type, level,
			new Look(SoundEvents.CREAKING_HEART_HURT, SoundEvents.CREAKING_DEATH).of("mist"),
			new Brawler.Swing(12, 6, 20, 1.5, 65, 0.2, 0.0, false, SoundEvents.PLAYER_ATTACK_SWEEP, 0.6f, 1.4f),
			new Leaper.Pounce(null, 0)), 0.8f, 1.9f, stats(22, 5, 0.31, 2));
	public static final EntityType<Archer> MIST_CALLER = archer("mist_caller", 0.7f, 1.95f, stats(20, 5, 0.24, 0),
			new Look(SoundEvents.ILLUSIONER_HURT, SoundEvents.ILLUSIONER_DEATH).of("mist"), new Archer.Bow(28, 18, Archer.Missile.MIST));
	/** Lower than it looks, so that it gets through the doors of the ruins. */
	public static final EntityType<RuinColossus> RUIN_COLOSSUS = register("ruin_colossus", (type, level) -> new RuinColossus(type, level,
			new Look(SoundEvents.IRON_GOLEM_HURT, SoundEvents.IRON_GOLEM_DEATH).of("stone_big"),
			new Brawler.Swing(24, 13, 40, 2.0, 75, 0.9, 0.2, false, SoundEvents.IRON_GOLEM_ATTACK, 1.0f, 0.6f)), 1.6f, 2.9f, RuinColossus.attributes());

	// ---- the Abyssal Kingdom: the castle, whose soldiers hold the seal towers and patrol outside as well ----
	public static final EntityType<Brawler> ABYSS_SOLDIER = brawler("abyss_soldier", 0.8f, 1.95f, stats(24, 5, 0.28, 6),
			new Look(SoundEvents.WITHER_SKELETON_HURT, SoundEvents.WITHER_SKELETON_DEATH).of("armour"),
			new Brawler.Swing(14, 7, 24, 1.6, 60, 0.4, 0.0, false, SoundEvents.PLAYER_ATTACK_SWEEP, 0.7f, 1.0f));
	public static final EntityType<Archer> SOULFIRE_ARCHER = archer("soulfire_archer", 0.7f, 2.1f, stats(19, 5, 0.26, 2),
			new Look(SoundEvents.WITHER_SKELETON_HURT, SoundEvents.SOUL_ESCAPE.value()).of("armour"), new Archer.Bow(26, 18, Archer.Missile.SOUL));
	public static final EntityType<AbyssKnight> ABYSS_KNIGHT = register("abyss_knight", (type, level) -> new AbyssKnight(type, level,
			new Look(SoundEvents.IRON_GOLEM_HURT, SoundEvents.IRON_GOLEM_DEATH).of("armour_big"),
			new Brawler.Swing(24, 13, 38, 2.0, 55, 0.9, 0.25, true, SoundEvents.ANVIL_LAND, 0.5f, 0.5f)), 1.0f, 2.2f,
			stats(36, 8, 0.23, 8).add(Attributes.KNOCKBACK_RESISTANCE, 0.6));
	public static final EntityType<AbyssPriest> ABYSS_PRIEST = register("abyss_priest", (type, level) -> new AbyssPriest(type, level,
			new Look(SoundEvents.WITHER_SKELETON_HURT, SoundEvents.SOUL_ESCAPE.value()).of("abyss")), 0.7f, 2.1f, stats(22, 5, 0.25, 2));
	public static final EntityType<RoyalGuard> ABYSS_ROYAL_GUARD = register("abyss_royal_guard", (type, level) -> new RoyalGuard(type, level,
			new Look(SoundEvents.IRON_GOLEM_HURT, SoundEvents.BEACON_DEACTIVATE).of("armour_big")), 1.8f, 3.5f, RoyalGuard.attributes());
	/** What only he does is in {@link AbyssKing}. */
	public static final EntityType<Boss> ABYSS_KING = register("abyss_king", (type, level) -> new AbyssKing(type, level,
			new Look(SoundEvents.WITHER_SKELETON_HURT, SoundEvents.WITHER_DEATH),
			new Boss.Style(new Boss.Sweep(40, 16, 3.1, 100),
					new Boss.Slam(48, 22, 0.0, 4.5, false, SoulFire.BLUE, ParticleTypes.SOUL_FIRE_FLAME),
					new Boss.Call(48, 22, 3.2, 1.0, () -> ModEnemies.ABYSS_SOLDIER, () -> ModEnemies.ABYSS_PRIEST, ParticleTypes.SOUL_FIRE_FLAME),
					null, null, new Boss.Flurry(56, List.of(18, 27, 38), 3.1, 4.0, 80), BossScene.ABYSS_KING, SoundEvents.SOUL_ESCAPE.value(), 0.5f)),
			2.6f, 5.8f, Boss.attributes().add(Attributes.MAX_HEALTH, 360.0));

	// ---- the Abyssal Kingdom: one for each region ----
	public static final EntityType<Brawler> ASH_REVENANT = brawler("ash_revenant", 1.0f, 2.0f, stats(34, 8, 0.31, 4),
			new Look(SoundEvents.PHANTOM_HURT, SoundEvents.PHANTOM_DEATH).of("abyss"),
			new Brawler.Swing(16, 8, 24, 1.4, 55, 0.4, 0.0, false, SoundEvents.PHANTOM_BITE, 1.0f, 0.7f));
	public static final EntityType<WitheredWalker> WITHERED_WALKER = register("withered_walker", (type, level) -> new WitheredWalker(type, level,
			new Look(SoundEvents.CREAKING_HEART_HURT, SoundEvents.CREAKING_DEATH).of("plant_big"),
			new Brawler.Swing(20, 11, 34, 1.7, 65, 0.7, 0.2, false, SoundEvents.CREAKING_ATTACK, 1.0f, 0.7f)), 1.1f, 2.9f,
			stats(46, 9, 0.2, 6).add(Attributes.KNOCKBACK_RESISTANCE, 0.6));
	public static final EntityType<Leaper> MIRE_CRAWLER = register("mire_crawler", (type, level) -> new Leaper(type, level,
			new Look(SoundEvents.SPIDER_HURT, SoundEvents.SPIDER_DEATH).of("insect"),
			new Brawler.Swing(12, 6, 22, 1.4, 60, 0.3, 0.0, false, SoundEvents.SPIDER_HURT, 0.8f, 0.6f),
			new Leaper.Pounce(MobEffects.POISON, 80)), 1.5f, 1.2f, stats(30, 6, 0.3, 4));

	// ---- the heavy ones of the three dungeons under the Forgotten Ruins ----
	public static final EntityType<Bulwark> PISTON_BRUTE = bulwark("piston_brute", SoundEvents.COPPER_HIT, SoundEvents.COPPER_BREAK, "machine_big",
			20, 11, Bulwark.Art.RAM);
	public static final EntityType<Bulwark> COFFIN_GUARD = bulwark("coffin_guard", SoundEvents.HUSK_HURT, SoundEvents.HUSK_DEATH, "sand_big",
			20, 11, Bulwark.Art.SLAM);
	public static final EntityType<Bulwark> RESIN_HULK = bulwark("resin_hulk", SoundEvents.CREAKING_HEART_HURT, SoundEvents.CREAKING_DEATH, "plant_big",
			22, 12, Bulwark.Art.SPLASH);

	// ---- the clock tower under the Forgotten Ruins ----
	public static final EntityType<Brawler> GEAR_FOOTMAN = brawler("gear_footman", 0.8f, 1.7f, stats(28, 6, 0.25, 7).add(Attributes.KNOCKBACK_RESISTANCE, 0.3),
			new Look(SoundEvents.COPPER_HIT, SoundEvents.COPPER_BREAK).of("machine"),
			new Brawler.Swing(14, 7, 26, 1.4, 55, 1.0, 0.15, false, SoundEvents.PLAYER_ATTACK_KNOCKBACK, 0.9f, 0.7f));
	public static final EntityType<Archer> CLOCK_GUNNER = archer("clock_gunner", 0.8f, 1.7f, stats(22, 6, 0.22, 4),
			new Look(SoundEvents.COPPER_HIT, SoundEvents.COPPER_BREAK).of("machine"), new Archer.Bow(32, 22, Archer.Missile.BALL));
	public static final EntityType<Acolyte> WINDING_MENDER = acolyte("winding_mender", 0.7f, 1.6f, stats(22, 2, 0.25, 0),
			new Look(SoundEvents.COPPER_HIT, SoundEvents.COPPER_BREAK).of("machine"));
	/** Flies over the chasms, not in the fights. */
	public static final EntityType<CogMoth> COG_MOTH = register("cog_moth", (type, level) -> new CogMoth(type, level,
			new Look(SoundEvents.COPPER_HIT, SoundEvents.COPPER_BULB_BREAK).of("machine")), 0.8f, 0.8f, stats(8, 2, 0.25, 0));
	public static final EntityType<BellWarden> BELL_WARDEN = register("bell_warden", (type, level) -> new BellWarden(type, level,
			new Look(SoundEvents.IRON_GOLEM_HURT, SoundEvents.IRON_GOLEM_DEATH).of("machine_big"),
			new Brawler.Swing(24, 13, 40, 2.1, 75, 0.9, 0.2, true, SoundEvents.IRON_GOLEM_ATTACK, 1.0f, 0.6f)), 1.5f, 3.0f, BellWarden.attributes());
	/** What only he does is in {@link ClockworkRegent}, how he stands behind his barrier in {@link WardedBoss}. */
	public static final EntityType<Boss> CLOCKWORK_REGENT = register("clockwork_regent", (type, level) -> new ClockworkRegent(type, level,
			new Look(SoundEvents.IRON_GOLEM_HURT, SoundEvents.WITHER_DEATH).of("warded"),
			new Boss.Style(new Boss.Sweep(28, 14, 3.5, 80), null, null, BossScene.REGENT, SoundEvents.COPPER_BULB_TURN_ON, 0.5f)),
			2.0f, 4.6f, Boss.attributes().add(Attributes.MAX_HEALTH, 340.0));
	// ---------------------------------------------------------------- the trial corridor, under the tomb of the sand
	public static final EntityType<TombBlade> TOMB_BLADE = register("tomb_blade", (type, level) -> new TombBlade(type, level,
			new Look(SoundEvents.HUSK_HURT, SoundEvents.HUSK_DEATH).of("sand"),
			new Brawler.Swing(18, 7, 30, 1.8, 65, 0.3, 0.0, false, SoundEvents.PLAYER_ATTACK_SWEEP, 0.8f, 1.3f)), 0.8f, 1.7f, stats(24, 5, 0.3, 4));
	public static final EntityType<Archer> SPEAR_WARDEN = archer("spear_warden", 0.8f, 1.75f, stats(22, 6, 0.23, 5),
			new Look(SoundEvents.SKELETON_HURT, SoundEvents.SKELETON_DEATH).of("sand"), new Archer.Bow(28, 19, Archer.Missile.SPEAR));
	public static final EntityType<WrapPriest> WRAP_PRIEST = register("wrap_priest", (type, level) -> new WrapPriest(type, level,
			new Look(SoundEvents.HUSK_HURT, SoundEvents.HUSK_DEATH).of("sand")), 0.7f, 1.7f, stats(22, 4, 0.25, 2));
	/** Waits on the stones over the chasms, not in the fights. */
	public static final EntityType<TombScarab> TOMB_SCARAB = register("tomb_scarab", (type, level) -> new TombScarab(type, level,
			new Look(SoundEvents.SILVERFISH_HURT, SoundEvents.SILVERFISH_DEATH).of("insect")), 0.9f, 0.6f, stats(10, 3, 0.25, 2));
	public static final EntityType<Executioner> JACKAL_EXECUTIONER = register("jackal_executioner", (type, level) -> new Executioner(type, level,
			new Look(SoundEvents.RAVAGER_HURT, SoundEvents.RAVAGER_DEATH).of("sand_big")), 1.4f, 3.0f,
			stats(80, 9, 0.24, 8).add(Attributes.KNOCKBACK_RESISTANCE, 0.8));
	/** What only he does is in {@link TrialPharaoh}. */
	public static final EntityType<Boss> TRIAL_PHARAOH = register("trial_pharaoh", (type, level) -> new TrialPharaoh(type, level,
			new Look(SoundEvents.HUSK_HURT, SoundEvents.WITHER_DEATH).of("warded"),
			new Boss.Style(new Boss.Sweep(26, 13, 3.0, 85),
					new Boss.Slam(36, 20, 2.2, 2.6, false, sandDust(), ParticleTypes.POOF, 9.0),
					new Boss.Call(48, 22, 3.5, 1.0, () -> ModEnemies.TOMB_BLADE, () -> ModEnemies.WRAP_PRIEST, ParticleTypes.WAX_ON),
					BossScene.PHARAOH, SoundEvents.ILLUSIONER_PREPARE_BLINDNESS, 0.5f)),
			2.0f, 4.6f, Boss.attributes().add(Attributes.MAX_HEALTH, 340.0));
	// ---------------------------------------------------------------- the mist corridor, under the silent mistwood
	public static final EntityType<MistDancer> MIST_DANCER = register("mist_dancer", (type, level) -> new MistDancer(type, level,
			new Look(SoundEvents.ILLUSIONER_HURT, SoundEvents.ILLUSIONER_DEATH).of("mist")), 0.7f, 1.7f, stats(22, 5, 0.32, 3));
	public static final EntityType<Archer> LAMP_ARCHER = archer("lamp_archer", 0.7f, 1.7f, stats(20, 5, 0.24, 3),
			new Look(SoundEvents.SKELETON_HURT, SoundEvents.SKELETON_DEATH).of("mist"), new Archer.Bow(26, 18, Archer.Missile.BURNING_ARROW));
	public static final EntityType<ResinWeaver> RESIN_WEAVER = register("resin_weaver", (type, level) -> new ResinWeaver(type, level,
			new Look(SoundEvents.ILLUSIONER_HURT, SoundEvents.ILLUSIONER_DEATH).of("insect")), 0.8f, 1.7f, stats(22, 4, 0.25, 2));
	/** Drifts over the chasms, not in the fights. */
	public static final EntityType<Strayfire> STRAYFIRE = register("strayfire", (type, level) -> new Strayfire(type, level,
			new Look(SoundEvents.BLAZE_HURT, SoundEvents.FIRE_EXTINGUISH).of("mist")), 0.8f, 0.9f, stats(8, 3, 0.25, 0));
	public static final EntityType<AntlerKeeper> ANTLER_KEEPER = register("antler_keeper", (type, level) -> new AntlerKeeper(type, level,
			new Look(SoundEvents.RAVAGER_HURT, SoundEvents.RAVAGER_DEATH).of("plant_big")), 1.4f, 3.0f,
			stats(80, 9, 0.23, 8).add(Attributes.KNOCKBACK_RESISTANCE, 0.8));
	/** What only it does is in {@link MistSovereign}. */
	public static final EntityType<Boss> MIST_SOVEREIGN = register("mist_sovereign", (type, level) -> new MistSovereign(type, level,
			new Look(SoundEvents.ILLUSIONER_HURT, SoundEvents.WITHER_DEATH).of("warded"),
			new Boss.Style(new Boss.Sweep(24, 12, 3.2, 80), null, null, BossScene.SOVEREIGN, SoundEvents.ILLUSIONER_PREPARE_MIRROR, 0.6f)),
			1.9f, 4.4f, Boss.attributes().add(Attributes.MAX_HEALTH, 340.0));
	/** The empty shapes behind the lanterns. */
	public static final EntityType<MistMirage> MIST_MIRAGE = shape("mist_mirage", (type, level) -> new MistMirage(type, level,
			new Look(SoundEvents.ILLUSIONER_HURT, SoundEvents.ILLUSIONER_DEATH).of("mist")), 1.9f, 4.4f);
	// ---------------------------------------------------------------- the abyssal gaol, below a seal tower
	/** What only he does is in {@link GaolerKing}. */
	public static final EntityType<Boss> GAOLER_KING = register("gaoler_king", (type, level) -> new GaolerKing(type, level,
			new Look(SoundEvents.IRON_GOLEM_HURT, SoundEvents.WITHER_DEATH),
			new Boss.Style(new Boss.Sweep(26, 14, 3.6, 40),
					new Boss.Slam(36, 22, 1.4, 2.6, false, SoulFire.BLUE, ParticleTypes.SOUL_FIRE_FLAME, 9.0),
					null, BossScene.GAOLER, SoundEvents.BEACON_AMBIENT, 0.5f)),
			2.0f, 4.5f, Boss.attributes().add(Attributes.MAX_HEALTH, 360.0));
	public static final EntityType<GaolerHand> GAOLER_HAND_RIGHT = part("gaoler_hand_right", (type, level) -> new GaolerHand(type, level,
			new Look(SoundEvents.IRON_GOLEM_HURT, SoundEvents.IRON_GOLEM_DEATH), true), 5.0f, 1.8f);
	public static final EntityType<GaolerHand> GAOLER_HAND_LEFT = part("gaoler_hand_left", (type, level) -> new GaolerHand(type, level,
			new Look(SoundEvents.IRON_GOLEM_HURT, SoundEvents.IRON_GOLEM_DEATH), false), 5.0f, 1.8f);
	public static final EntityType<GaolEye> GAOL_EYE = part("gaol_eye", (type, level) -> new GaolEye(type, level,
			new Look(SoundEvents.IRON_GOLEM_HURT, SoundEvents.IRON_GOLEM_DEATH)), 3.6f, 3.1f);
	// ---------------------------------------------------------------- the cathedral of coloured light, below another
	/** What only he does is in {@link JudgmentArchbishop}. */
	public static final EntityType<Boss> JUDGMENT_ARCHBISHOP = register("judgment_archbishop", (type, level) -> new JudgmentArchbishop(type, level,
			new Look(SoundEvents.ILLUSIONER_HURT, SoundEvents.WITHER_DEATH).of("warded"),
			new Boss.Style(new Boss.Sweep(26, 14, 3.7, 36), new Boss.Slam(36, 22, 1.2, 2.4, false, ParticleTypes.END_ROD, ParticleTypes.END_ROD),
					null, BossScene.ARCHBISHOP, SoundEvents.ILLUSIONER_PREPARE_MIRROR, 0.5f)),
			1.8f, 4.3f, Boss.attributes().add(Attributes.MAX_HEALTH, 360.0));
	// ---------------------------------------------------------------- the palace without lights, below the third
	/** What only he does is in {@link LightEater}. */
	public static final EntityType<Boss> LIGHT_EATER = register("light_eater", (type, level) -> new LightEater(type, level,
			new Look(SoundEvents.WARDEN_HURT, SoundEvents.WITHER_DEATH),
			new Boss.Style(new Boss.Sweep(24, 13, 3.8, 70), new Boss.Slam(36, 22, 2.4, 2.4, false, ParticleTypes.SOUL_FIRE_FLAME, ParticleTypes.LARGE_SMOKE, 9.0),
					null, BossScene.LIGHT_EATER, SoundEvents.BEACON_AMBIENT, 0.4f)),
			1.9f, 4.1f, Boss.attributes().add(Attributes.MAX_HEALTH, 300.0).add(Attributes.MOVEMENT_SPEED, 0.26));
	public static final EntityType<ShadeThrall> SHADE_THRALL = register("shade_thrall", (type, level) -> new ShadeThrall(type, level,
			new Look(SoundEvents.PHANTOM_HURT, SoundEvents.PHANTOM_DEATH).of("mist"),
			new Brawler.Swing(14, 7, 24, 1.3, 60, 0.3, 0.0, false, SoundEvents.PLAYER_ATTACK_SWEEP, 0.8f, 1.3f)), 0.8f, 0.8f, stats(14, 4, 0.3, 0));
	// ---------------------------------------------------------------- those of the abyssal gaol
	public static final EntityType<Brawler> GAOL_WARDER = brawler("gaol_warder", 0.8f, 1.75f, stats(26, 5, 0.26, 7).add(Attributes.KNOCKBACK_RESISTANCE, 0.3),
			deep("iron"), new Brawler.Swing(16, 8, 26, 1.8, 60, 0.6, 0.0, false, SoundEvents.PLAYER_ATTACK_KNOCKBACK, 0.8f, 0.7f));
	public static final EntityType<Archer> GAOL_ARBALIST = archer("gaol_arbalist", 0.8f, 1.75f, stats(20, 6, 0.23, 5),
			deep("iron"), new Archer.Bow(28, 20, Archer.Missile.BOLT, new Vec3(1.19, 0.87, 0.5)));
	public static final EntityType<Acolyte> GAOL_CHAPLAIN = acolyte("gaol_chaplain", 0.8f, 1.9f, stats(22, 4, 0.25, 2), deep("iron"));
	public static final EntityType<Bulwark> GAOL_BRUTE = abyssHeavy("gaol_brute", "iron_big", 1.2f, 2.2f, Bulwark.Art.QUAKE);
	public static final EntityType<Overseer> GAOL_CAPTAIN = overseer("gaol_captain", "iron_big", 1.4f, 3.0f, Overseer.Art.CHAIN, 2.8, 100);
	// ---------------------------------------------------------------- those of the cathedral of coloured light
	public static final EntityType<Brawler> GLASS_TEMPLAR = brawler("glass_templar", 0.8f, 1.75f, stats(24, 5, 0.27, 9),
			deep("glass"), new Brawler.Swing(16, 8, 24, 1.8, 60, 0.4, 0.0, false, SoundEvents.PLAYER_ATTACK_SWEEP, 0.7f, 1.2f));
	public static final EntityType<Archer> PRISM_CANTOR = archer("prism_cantor", 0.8f, 1.75f, stats(19, 5, 0.25, 2),
			deep("glass"), new Archer.Bow(28, 20, Archer.Missile.SHARD, new Vec3(0.87, 1.0, -0.31)));
	public static final EntityType<Acolyte> CANDLE_DEACON = acolyte("candle_deacon", 0.7f, 1.7f, stats(22, 4, 0.25, 2), deep("glass"));
	public static final EntityType<Bulwark> ROSE_COLOSSUS = abyssHeavy("rose_colossus", "glass_big", 1.3f, 2.3f, Bulwark.Art.ROSE);
	public static final EntityType<Overseer> CENSER_CANON = overseer("censer_canon", "glass_big", 1.4f, 3.0f, Overseer.Art.INCENSE, 2.8, 100);
	// ---------------------------------------------------------------- those of the palace without lights
	public static final EntityType<Brawler> MASKED_DUELIST = brawler("masked_duelist", 0.7f, 1.8f, stats(20, 5, 0.31, 3),
			deep("shade"), new Brawler.Swing(16, 8, 22, 2.1, 45, 0.3, 0.0, false, SoundEvents.PLAYER_ATTACK_SWEEP, 0.7f, 1.5f));
	public static final EntityType<Archer> SILHOUETTE_ARCHER = archer("silhouette_archer", 0.7f, 1.75f, stats(18, 5, 0.27, 1),
			deep("shade"), new Archer.Bow(28, 20, Archer.Missile.ARROW, new Vec3(0.3, 1.06, -0.06)));
	public static final EntityType<Acolyte> DIRGE_FIDDLER = acolyte("dirge_fiddler", 0.7f, 1.75f, stats(22, 4, 0.25, 2), deep("shade"));
	public static final EntityType<Bulwark> FALLEN_CHANDELIER = abyssHeavy("fallen_chandelier", "shade_big", 1.4f, 2.3f, Bulwark.Art.CRASH);
	/** She spins as she cuts, and so hits all around her. */
	public static final EntityType<Overseer> MIRROR_MARCHIONESS = overseer("mirror_marchioness", "shade_big", 1.5f, 3.0f, Overseer.Art.REFLECT, 2.9, 180);
	public static final EntityType<GlassShard> PRISM_SHARD = missile("prism_shard", GlassShard::new, 0.4f);
	public static final EntityType<GlassShard> MIRROR_SHARD = missile("mirror_shard", GlassShard::new, 0.4f);
	/** Those that turn up in the open, see the biomes. */
	private static final List<EntityType<? extends DungeonMonster>> WILD = List.of(MOSS_SENTINEL, MOSS_ARBALIST, TOMB_WARRIOR, SAND_ARCHER, MIST_STALKER, MIST_CALLER,
			ABYSS_SOLDIER, SOULFIRE_ARCHER, ASH_REVENANT, WITHERED_WALKER, MIRE_CRAWLER);

	public static final EntityType<CrystalSpike> CRYSTAL_SPIKE = register("crystal_spike",
			EntityType.Builder.<CrystalSpike>of(CrystalSpike::new, MobCategory.MISC).noSave().sized(0.5f, 1.5f).clientTrackingRange(8).updateInterval(20));
	/** Parts of the ways over the chasms under the Forgotten Ruins, there only while somebody is near. */
	public static final EntityType<CourseDevice> COURSE_DEVICE = register("course_device",
			EntityType.Builder.<CourseDevice>of(CourseDevice::new, MobCategory.MISC).noSave().noSummon().sized(0.5f, 0.5f).clientTrackingRange(6).updateInterval(100));
	public static final EntityType<WaypointStele> WAYPOINT_STELE = register("waypoint_stele",
			EntityType.Builder.<WaypointStele>of(WaypointStele::new, MobCategory.MISC).noSave().noSummon().sized(0.9f, 1.5f).clientTrackingRange(6).updateInterval(100));
	public static final EntityType<BloodArrow> BLOOD_ARROW = register("blood_arrow",
			EntityType.Builder.<BloodArrow>of(BloodArrow::new, MobCategory.MISC).noSave().sized(0.5f, 0.5f).eyeHeight(0.13f).clientTrackingRange(4).updateInterval(20));
	public static final EntityType<EmberShell> EMBER_SHELL = missile("ember_shell", EmberShell::new, 0.6f);
	public static final EntityType<WaterBolt> WATER_BOLT = missile("water_bolt", WaterBolt::new, 0.4f);
	public static final EntityType<MistOrb> MIST_ORB = missile("mist_orb", MistOrb::new, 0.5f);
	public static final EntityType<GunBall> GUN_BALL = missile("gun_ball", GunBall::new, 0.4f);
	public static final EntityType<SoulOrb> SOUL_ORB = missile("soul_orb", SoulOrb::new, 0.5f);
	public static final EntityType<SpearShot> SPEAR_SHOT = missile("spear_shot", SpearShot::new, 0.5f);
	public static final EntityType<HurledAxe> HURLED_AXE = missile("hurled_axe", HurledAxe::new, 1.4f);
	public static final EntityType<LampOrb> LAMP_ORB = missile("lamp_orb", LampOrb::new, 0.5f);
	public static final EntityType<SpiritLantern> SPIRIT_LANTERN = register("spirit_lantern",
			EntityType.Builder.<SpiritLantern>of(SpiritLantern::new, MobCategory.MISC).noSave().noSummon().sized(0.9f, 1.5f).clientTrackingRange(8));
	/** The things in the riddle rooms below the seal towers. */
	public static final EntityType<SealedGate> SEALED_GATE = register("sealed_gate",
			EntityType.Builder.<SealedGate>of(SealedGate::new, MobCategory.MISC).noSave().noSummon().sized(3.4f, 7.0f).clientTrackingRange(6).updateInterval(100));
	public static final EntityType<RiddleProp> RIDDLE_PROP = register("riddle_prop",
			EntityType.Builder.<RiddleProp>of(RiddleProp::new, MobCategory.MISC).noSave().noSummon().sized(1.0f, 2.5f).clientTrackingRange(8).updateInterval(20));
	/** What the archbishop does to his church, there only while he is. */
	public static final EntityType<Judgment> JUDGMENT = register("judgment",
			EntityType.Builder.<Judgment>of(Judgment::new, MobCategory.MISC).noSave().noSummon().sized(1.0f, 1.0f).clientTrackingRange(10).updateInterval(Integer.MAX_VALUE));
	public static final EntityType<LightPillar> LIGHT_PILLAR = register("light_pillar",
			EntityType.Builder.<LightPillar>of(LightPillar::new, MobCategory.MISC).noSave().noSummon().sized(1.0f, 1.0f).clientTrackingRange(8).updateInterval(Integer.MAX_VALUE));
	/** What only the abyssal gaoler king and light eater bring up through the floor. */
	/** What lies under the throne of the king of the abyss; it is there only while somebody fights it. He is larger than the box of any entity: what can be hit are his face and hands. */
	public static final EntityType<VoidGiant> VOID_GIANT = register("void_giant",
			EntityType.Builder.<VoidGiant>of(VoidGiant::new, MobCategory.MISC).noSave().noSummon().sized(1.0f, 1.0f).eyeHeight(0.5f).fireImmune().clientTrackingRange(10).updateInterval(1));
	public static final EntityType<VoidPart> VOID_FACE = part("void_face", VoidPart::new, 9.0f, 8.0f);
	public static final EntityType<VoidPart> VOID_HAND = part("void_hand", VoidPart::new, 7.0f, 3.6f);
	/** The same on his feet, in the cavern below. */
	public static final EntityType<VoidTitan> VOID_TITAN = register("void_titan",
			EntityType.Builder.<VoidTitan>of(VoidTitan::new, MobCategory.MISC).noSave().noSummon().sized(1.0f, 1.0f).eyeHeight(0.5f).fireImmune().clientTrackingRange(10).updateInterval(1));
	/** What comes out of him in the end, and shapes that look like that. */
	public static final EntityType<VoidLord> VOID_LORD = register("void_king",
			EntityType.Builder.<VoidLord>of(VoidLord::new, MobCategory.MISC).noSave().noSummon().sized(0.9f, 2.8f).eyeHeight(2.5f).fireImmune().clientTrackingRange(10).updateInterval(1));
	public static final EntityType<VoidShade> VOID_SHADE = register("void_shade",
			EntityType.Builder.<VoidShade>of(VoidShade::new, MobCategory.MISC).noSave().noSummon().sized(0.9f, 2.8f).eyeHeight(2.5f).fireImmune().clientTrackingRange(10).updateInterval(1));
	public static final EntityType<VoidPart> VOID_PALM = part("void_palm", VoidPart::new, 7.0f, 7.0f);
	public static final EntityType<VoidCannon> VOID_CANNON = register("void_cannon",
			EntityType.Builder.<VoidCannon>of(VoidCannon::new, MobCategory.MISC).noSummon().sized(1.8f, 1.5f).clientTrackingRange(10).updateInterval(3));
	public static final EntityType<VoidShell> VOID_SHELL = register("void_shell",
			EntityType.Builder.<VoidShell>of(VoidShell::new, MobCategory.MISC).noSave().noSummon().sized(0.6f, 0.6f).clientTrackingRange(10).updateInterval(1));
	public static final EntityType<VoidBoulder> VOID_BOULDER = register("void_boulder",
			EntityType.Builder.<VoidBoulder>of(VoidBoulder::new, MobCategory.MISC).noSave().noSummon().sized(3.0f, 3.0f).clientTrackingRange(10).updateInterval(Integer.MAX_VALUE));
	public static final EntityType<VoidMark> VOID_MARK = register("void_mark",
			EntityType.Builder.<VoidMark>of(VoidMark::new, MobCategory.MISC).noSave().noSummon().sized(1.0f, 1.0f).clientTrackingRange(10).updateInterval(Integer.MAX_VALUE));
	public static final EntityType<ChainLattice> CHAIN_LATTICE = register("chain_lattice",
			EntityType.Builder.<ChainLattice>of(ChainLattice::new, MobCategory.MISC).noSave().noSummon().sized(1.0f, 1.0f).clientTrackingRange(10).updateInterval(Integer.MAX_VALUE));
	public static final EntityType<ShadowHand> SHADOW_HAND = register("shadow_hand",
			EntityType.Builder.<ShadowHand>of(ShadowHand::new, MobCategory.MISC).noSave().noSummon().sized(1.4f, 1.8f).clientTrackingRange(8).updateInterval(Integer.MAX_VALUE));
	/** The fires in the last hall of the palace, there only while somebody fights for them. */
	public static final EntityType<FirePlace> HOLY_BRAZIER = register("holy_brazier",
			EntityType.Builder.<FirePlace>of(FirePlace::new, MobCategory.MISC).noSave().noSummon().sized(1.5f, 2.2f).clientTrackingRange(8).updateInterval(20));
	public static final EntityType<FirePlace> LIGHT_STAND = register("light_stand",
			EntityType.Builder.<FirePlace>of(FirePlace::new, MobCategory.MISC).noSave().noSummon().sized(1.0f, 2.1f).clientTrackingRange(8).updateInterval(20));
	public static final EntityType<HolyFlame> HOLY_FLAME = register("holy_flame",
			EntityType.Builder.<HolyFlame>of(HolyFlame::new, MobCategory.MISC).noSave().noSummon().sized(0.7f, 0.9f).clientTrackingRange(8).updateInterval(Integer.MAX_VALUE));
	public static final EntityType<GearDisc> GEAR_DISC = missile("gear_disc", GearDisc::new, 0.8f);
	/** What the players need to break the barrier of the regent, there only while he stands behind it. */
	public static final EntityType<ClockCannon> CLOCK_CANNON = register("clock_cannon",
			EntityType.Builder.<ClockCannon>of(ClockCannon::new, MobCategory.MISC).noSummon().sized(1.7f, 1.6f).clientTrackingRange(8).updateInterval(20));
	public static final EntityType<TimeCore> TIME_CORE = register("time_core",
			EntityType.Builder.<TimeCore>of(TimeCore::new, MobCategory.MISC).noSave().noSummon().sized(1.25f, 1.25f).clientTrackingRange(8).updateInterval(Integer.MAX_VALUE));
	public static final EntityType<CannonBall> CANNON_BALL = register("cannon_ball",
			EntityType.Builder.<CannonBall>of(CannonBall::new, MobCategory.MISC).noSave().noSummon().sized(0.5f, 0.5f).clientTrackingRange(8).updateInterval(Integer.MAX_VALUE));

	private ModEnemies() {}

	private static ParticleOptions sandDust() {
		return new DustParticleOptions(0xD8B46A, 1.4f);
	}

	private static EntityType<Brawler> brawler(String name, float width, float height, AttributeSupplier.Builder attributes, Look look,
			Brawler.Swing swing) {
		return register(name, (type, level) -> new Brawler(type, level, look, swing), width, height, attributes);
	}

	private static EntityType<Bulwark> bulwark(String name, SoundEvent hurt, SoundEvent death, String family, int length, int blow, Bulwark.Art art) {
		Brawler.Swing swing = new Brawler.Swing(length, blow, 38, art == Bulwark.Art.SPLASH ? 2.4 : 2.2, 55, 0.9, 0.25, true,
				SoundEvents.ANVIL_LAND, 0.5f, 0.6f);
		return register(name, (type, level) -> new Bulwark(type, level, new Look(hurt, death).of(family), swing, art), 1.1f, 2.1f,
				stats(38, 8, 0.22, 8).add(Attributes.KNOCKBACK_RESISTANCE, 0.7));
	}

	private static EntityType<Archer> archer(String name, float width, float height, Look look, Archer.Bow bow) {
		return archer(name, width, height, Archer.attributes(), look, bow);
	}

	private static EntityType<Archer> archer(String name, float width, float height, AttributeSupplier.Builder attributes, Look look, Archer.Bow bow) {
		return register(name, (type, level) -> new Archer(type, level, look, bow), width, height, attributes);
	}

	private static EntityType<Acolyte> acolyte(String name, float width, float height, Look look) {
		return acolyte(name, width, height, Acolyte.attributes(), look);
	}

	private static EntityType<Acolyte> acolyte(String name, float width, float height, AttributeSupplier.Builder attributes, Look look) {
		return register(name, (type, level) -> new Acolyte(type, level, look, Acolyte.Gift.NONE), width, height, attributes);
	}

	private static EntityType<Seraph> seraph(String name, float width, float height, Look look, Seraph.Blade blade) {
		return seraph(name, width, height, Seraph.attributes(), look, blade);
	}

	private static EntityType<Seraph> seraph(String name, float width, float height, AttributeSupplier.Builder attributes, Look look, Seraph.Blade blade) {
		return register(name, (type, level) -> new Seraph(type, level, look, blade), width, height, attributes);
	}

	private static EntityType<Boss> boss(String name, float width, float height, Look look, Boss.Style style) {
		return boss(name, width, height, Boss.attributes(), look, style);
	}

	private static EntityType<Boss> boss(String name, float width, float height, AttributeSupplier.Builder attributes, Look look, Boss.Style style) {
		return register(name, (type, level) -> new Boss(type, level, look, style), width, height, attributes);
	}

	private static AttributeSupplier.Builder stats(double health, double damage, double speed, double armor) {
		return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, health).add(Attributes.ATTACK_DAMAGE, damage)
				.add(Attributes.MOVEMENT_SPEED, speed).add(Attributes.ARMOR, armor);
	}

	/** Water does not slow it down. */
	private static AttributeSupplier.Builder swims(AttributeSupplier.Builder attributes) {
		return attributes.add(Attributes.WATER_MOVEMENT_EFFICIENCY, 1.0);
	}

	/** How those of the abyssal dungeons sound where they have nothing of their own: iron, glass or shadow. */
	private static Look deep(String family) {
		return new Look(SoundEvents.WITHER_SKELETON_HURT, SoundEvents.WITHER_SKELETON_DEATH).of(family);
	}

	private static EntityType<Bulwark> abyssHeavy(String name, String family, float width, float height, Bulwark.Art art) {
		Brawler.Swing swing = new Brawler.Swing(22, 12, 38, 1.9, 55, 0.9, 0.25, true, SoundEvents.ANVIL_LAND, 0.5f, 0.6f);
		return register(name, (type, level) -> new Bulwark(type, level, deep(family), swing, art), width, height,
				stats(38, 8, 0.22, 8).add(Attributes.KNOCKBACK_RESISTANCE, 0.7));
	}

	private static EntityType<Overseer> overseer(String name, String family, float width, float height, Overseer.Art art, double reach, double arc) {
		return register(name, (type, level) -> new Overseer(type, level, deep(family), art, reach, arc), width, height,
				stats(90, 9, 0.25, 8).add(Attributes.KNOCKBACK_RESISTANCE, 0.8).add(Attributes.STEP_HEIGHT, 1.0));
	}

	private static <T extends DungeonMonster> EntityType<T> register(String name, EntityType.EntityFactory<T> factory, float width, float height,
			AttributeSupplier.Builder attributes) {
		ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, DelversRealm.id(name));
		EntityType<T> type = Registry.register(BuiltInRegistries.ENTITY_TYPE, key,
				EntityType.Builder.of(factory, MobCategory.MONSTER).sized(width, height).eyeHeight(height * 0.75f).clientTrackingRange(10).build(key));
		FabricDefaultAttributeRegistry.register(type, attributes);
		ResourceKey<Item> egg = ResourceKey.create(Registries.ITEM, DelversRealm.id(name + "_spawn_egg"));
		EGGS.add(Registry.register(BuiltInRegistries.ITEM, egg, new SpawnEggItem(new Item.Properties().setId(egg).spawnEgg(type))));
		return type;
	}

	/** Looks like a monster and is none: nobody can place one, and it is never saved. */
	private static <T extends DungeonMonster> EntityType<T> shape(String name, EntityType.EntityFactory<T> factory, float width, float height) {
		EntityType<T> type = register(name, EntityType.Builder.of(factory, MobCategory.MISC).noSummon().sized(width, height).clientTrackingRange(10));
		FabricDefaultAttributeRegistry.register(type, stats(1, 0, 0.0, 0));
		return type;
	}

	/** What reaches through the walls of a master who has outgrown his room: its place is told every tick, as it moves fast. (Nobody could be held by a type that is not saved, see {@link BossPart#shouldBeSaved}.) */
	private static <T extends BossPart> EntityType<T> part(String name, EntityType.EntityFactory<T> factory, float width, float height) {
		EntityType<T> type = register(name, EntityType.Builder.of(factory, MobCategory.MISC).noSummon().sized(width, height).clientTrackingRange(10).updateInterval(1));
		FabricDefaultAttributeRegistry.register(type, stats(1000, 0, 0.0, 0));
		return type;
	}

	private static <T extends Entity> EntityType<T> missile(String name, EntityType.EntityFactory<T> factory, float size) {
		return register(name, EntityType.Builder.of(factory, MobCategory.MISC).sized(size, size).clientTrackingRange(8).updateInterval(2));
	}

	private static <T extends Entity> EntityType<T> register(String name, EntityType.Builder<T> builder) {
		ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, DelversRealm.id(name));
		return Registry.register(BuiltInRegistries.ENTITY_TYPE, key, builder.build(key));
	}

	public static void init() {
		FabricDefaultAttributeRegistry.register(VOID_GIANT, VoidGiant.attributes());
		FabricDefaultAttributeRegistry.register(VOID_TITAN, VoidTitan.attributes());
		FabricDefaultAttributeRegistry.register(VOID_LORD, VoidBlade.attributes());
		FabricDefaultAttributeRegistry.register(VOID_SHADE, VoidBlade.attributes());
		for (EntityType<? extends DungeonMonster> type : WILD) {
			SpawnPlacements.register(type, SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Monster::checkMonsterSpawnRules);
		}
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.SPAWN_EGGS).register(output -> EGGS.forEach(output::accept));
	}
}
