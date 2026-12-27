package com.delversrealm.dungeon;

import java.util.Arrays;
import java.util.stream.Stream;
import com.delversrealm.ally.Allies;
import com.delversrealm.DelversRealm;
import com.delversrealm.enemy.DungeonMonster.Action;
import com.delversrealm.enemy.ModEnemies;
import com.delversrealm.item.ModItems;
import com.mojang.serialization.Codec;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Which bosses and guardians a player has met and beaten; the guide book tells about those only. Meeting one shows how it
 * looks and fights, beating it what it leaves behind. The client knows its own player's record.
 */
public final class Bestiary {
	/** One attack in the book; {@code action} is the animation that shows it, null if there is none. */
	public record Attack(String id, Action action) {}

	public enum Entry {
		RUIN_SERAPH(DungeonTheme.RUINS, false, () -> ModEnemies.RUIN_SERAPH, 80,
				() -> guardian(ModItems.MOSSY_SHARD, ModItems.MOSSY_CORE), Attacks.SERAPH),
		RUIN_KNIGHT_LORD(DungeonTheme.RUINS, true, () -> ModEnemies.RUIN_KNIGHT_LORD, 320,
				() -> boss(ModItems.CITADEL_CREST), Attacks.BOSS),
		CRYSTAL_SERAPH(DungeonTheme.CRYSTAL, false, () -> ModEnemies.CRYSTAL_SERAPH, 80,
				() -> guardian(ModItems.MAUSOLEUM_SHARD, ModItems.MAUSOLEUM_SOUL), Attacks.SERAPH),
		CRYSTAL_COLOSSUS(DungeonTheme.CRYSTAL, true, () -> ModEnemies.CRYSTAL_COLOSSUS, 320,
				() -> boss(ModItems.COLOSSUS_HEART), Attacks.BOSS),
		EMBER_SIEGE_BEAST(DungeonTheme.EMBER, false, () -> ModEnemies.EMBER_SIEGE_BEAST, 80,
				() -> guardian(ModItems.EMBER_IRON, ModItems.EMBER_CORE), Attacks.BEAST),
		EMBER_FORGE_MASTER(DungeonTheme.EMBER, true, () -> ModEnemies.EMBER_FORGE_MASTER, 320,
				() -> boss(ModItems.FORGE_SPARK), Attacks.BOSS),
		OCEAN_SERAPH(DungeonTheme.OCEAN, false, () -> ModEnemies.OCEAN_SERAPH, 80,
				() -> guardian(ModItems.OCEAN_SCALE, ModItems.TIDE_CORE), Attacks.OCEAN_SERAPH),
		OCEAN_LEVIATHAN(DungeonTheme.OCEAN, true, () -> ModEnemies.OCEAN_LEVIATHAN, 320,
				() -> boss(ModItems.LEVIATHAN_PEARL), Attacks.LEVIATHAN),
		STORM_SERAPH(DungeonTheme.STORM, false, () -> ModEnemies.STORM_SERAPH, 100,
				() -> guardian(ModItems.STORM_SHARD, ModItems.STORM_CORE), Attacks.STORM_SERAPH),
		STORM_SWORDMASTER(DungeonTheme.STORM, true, () -> ModEnemies.STORM_SWORDMASTER, 400,
				() -> boss(ModItems.STORM_CREST), Attacks.STORM_LORD),
		BLOOD_SERAPH(DungeonTheme.BLOOD, false, () -> ModEnemies.BLOOD_SERAPH, 100,
				() -> guardian(ModItems.BLOOD_SHARD, ModItems.BLOOD_CORE), Attacks.BLOOD_SERAPH),
		BLOOD_REAPER(DungeonTheme.BLOOD, true, () -> ModEnemies.BLOOD_REAPER, 400,
				() -> boss(ModItems.REAPER_SKULL), Attacks.REAPER),
		ABYSS_ROYAL_GUARD(DungeonTheme.ABYSS, false, () -> ModEnemies.ABYSS_ROYAL_GUARD, 100,
				() -> List.of(new ItemStack(ModItems.ABYSS_SHARD, 3), new ItemStack(Items.NETHERITE_SCRAP)), Attacks.ROYAL_GUARD),
		ABYSS_KING(DungeonTheme.ABYSS, true, () -> ModEnemies.ABYSS_KING, 450,
				() -> withCharter(new ItemStack(ModItems.DRILL_CORE, 2), new ItemStack(Items.NETHERITE_INGOT), new ItemStack(ModItems.ABYSS_CROWN)), Attacks.KING),
		// last, as the book has a chapter of its own for them
		BELL_WARDEN(DungeonTheme.CLOCKTOWER, false, () -> ModEnemies.BELL_WARDEN, 112,
				Bestiary::forgottenGuardian, Attacks.BELL_WARDEN),
		CLOCKWORK_REGENT(DungeonTheme.CLOCKTOWER, true, () -> ModEnemies.CLOCKWORK_REGENT, 476,
				Bestiary::forgottenBoss, Attacks.REGENT),
		JACKAL_EXECUTIONER(DungeonTheme.TOMB, false, () -> ModEnemies.JACKAL_EXECUTIONER, 112,
				Bestiary::forgottenGuardian, Attacks.EXECUTIONER),
		TRIAL_PHARAOH(DungeonTheme.TOMB, true, () -> ModEnemies.TRIAL_PHARAOH, 476,
				Bestiary::forgottenBoss, Attacks.PHARAOH),
		ANTLER_KEEPER(DungeonTheme.MIST, false, () -> ModEnemies.ANTLER_KEEPER, 112,
				Bestiary::forgottenGuardian, Attacks.KEEPER),
		MIST_SOVEREIGN(DungeonTheme.MIST, true, () -> ModEnemies.MIST_SOVEREIGN, 476,
				Bestiary::forgottenBoss, Attacks.SOVEREIGN),
		// and another for those below the seal towers
		GAOLER_KING(DungeonTheme.GAOL, true, () -> ModEnemies.GAOLER_KING, 576,
				Bestiary::deepBoss, Attacks.GAOLER),
		JUDGMENT_ARCHBISHOP(DungeonTheme.CATHEDRAL, true, () -> ModEnemies.JUDGMENT_ARCHBISHOP, 576,
				Bestiary::deepBoss, Attacks.ARCHBISHOP),
		LIGHT_EATER(DungeonTheme.PALACE, true, () -> ModEnemies.LIGHT_EATER, 480,
				Bestiary::deepBoss, Attacks.EATER),
		// behind the sealed gate, of no dungeon; the book says nothing of them before they are met
		VOID_GIANT(null, true, () -> ModEnemies.VOID_GIANT, 900, List::of, Attacks.VOID_GIANT),
		VOID_TITAN(null, true, () -> ModEnemies.VOID_TITAN, 900, List::of, Attacks.VOID_TITAN),
		VOID_LORD(null, true, () -> ModEnemies.VOID_LORD, 900, () -> List.of(new ItemStack(ModItems.THOUSAND_EYE_KEY)), Attacks.VOID_LORD);

		public final String id = name().toLowerCase(Locale.ROOT);
		/** Of which dungeon; null for the hidden boss behind the sealed gate. */
		public final DungeonTheme theme;
		/** The master of a dungeon, or else the guardian before its door. */
		public final boolean boss;
		private final Supplier<EntityType<? extends LivingEntity>> type;
		/** With one player. */
		public final int health;
		private final Supplier<List<ItemStack>> drops;
		public final List<Attack> attacks;

		Entry(DungeonTheme theme, boolean boss, Supplier<EntityType<? extends LivingEntity>> type, int health, Supplier<List<ItemStack>> drops, List<Attack> attacks) {
			this.theme = theme;
			this.boss = boss;
			this.type = type;
			this.health = health;
			this.drops = drops;
			this.attacks = attacks;
		}

		public EntityType<? extends LivingEntity> type() {
			return type.get();
		}

		/** What it, or the chest that appears when it falls, leaves. */
		public List<ItemStack> drops() {
			return drops.get();
		}

		/** The three forms of the hidden boss go by the same name in the world, so the book tells them apart. */
		public Component title() {
			return theme == null ? Component.translatable("guide.delversrealm.boss.name." + id) : type().getDescription();
		}

		private static Entry of(LivingEntity mob) {
			for (Entry entry : values()) {
				if (entry.type() == mob.getType()) {
					return entry;
				}
			}
			return null;
		}
	}

	private static final class Attacks {
		static final List<Attack> SERAPH = List.of(new Attack("slash", Action.SLASH), new Attack("judgment", Action.JUDGMENT));
		static final List<Attack> BEAST = List.of(new Attack("gore", Action.GORE), new Attack("stomp", Action.STOMP), new Attack("cannon", Action.CANNON));
		static final List<Attack> BOSS = List.of(new Attack("sweep", Action.SLASH), new Attack("slam", Action.SLAM), new Attack("call", Action.SUMMON),
				new Attack("floor", null));
		static final List<Attack> OCEAN_SERAPH = List.of(new Attack("thrust", Action.THRUST), new Attack("tide", Action.TIDE));
		static final List<Attack> LEVIATHAN = List.of(new Attack("sweep", Action.SLASH), new Attack("slam", Action.SLAM), new Attack("breath", Action.BREATH),
				new Attack("call", Action.SUMMON), new Attack("floor", null));
		static final List<Attack> STORM_SERAPH = List.of(new Attack("thrust", Action.THRUST), new Attack("judgment", Action.JUDGMENT));
		static final List<Attack> STORM_LORD = List.of(new Attack("sweep", Action.SLASH), new Attack("flurry", Action.FLURRY), new Attack("slam", Action.SLAM),
				new Attack("flash", Action.DASH), new Attack("call", Action.SUMMON), new Attack("floor", null));
		static final List<Attack> BLOOD_SERAPH = List.of(new Attack("bloom", Action.BLOOM), new Attack("reap", Action.REAP));
		static final List<Attack> REAPER = List.of(new Attack("sweep", Action.SLASH), new Attack("hurl", Action.SLAM), new Attack("shatter", Action.SUMMON),
				new Attack("crystals", null), new Attack("floor", null));
		static final List<Attack> KING = List.of(new Attack("sword", Action.SLASH), new Attack("flurry", Action.FLURRY), new Attack("slam", Action.SLAM),
				new Attack("wave", Action.WAVE), new Attack("floor", Action.CAST), new Attack("call", Action.SUMMON));
		static final List<Attack> ROYAL_GUARD = List.of(new Attack("slash", Action.SLASH), new Attack("thrust", Action.THRUST));
		static final List<Attack> BELL_WARDEN = List.of(new Attack("strike", Action.SWING), new Attack("toll", Action.TOLL));
		static final List<Attack> REGENT = List.of(new Attack("sweep", Action.SLASH), new Attack("thrust", Action.THRUST), new Attack("gears", Action.GEARS),
				new Attack("ordeal", Action.GUARD));
		static final List<Attack> EXECUTIONER = List.of(new Attack("chop", Action.ATTACK), new Attack("axe", Action.SHOOT));
		static final List<Attack> PHARAOH = List.of(new Attack("sweep", Action.SLASH), new Attack("slam", Action.SLAM), new Attack("call", Action.SUMMON),
				new Attack("sandstorm", Action.SANDSTORM), new Attack("ordeal", Action.GUARD));
		static final List<Attack> GAOLER = List.of(new Attack("hammer", Action.ATTACK), new Attack("slam", Action.SLAM), new Attack("chain", Action.CHAIN),
				new Attack("grow", Action.TRANSFORM), new Attack("hands", null), new Attack("eyes", null));
		static final List<Attack> ARCHBISHOP = List.of(new Attack("crosier", Action.ATTACK), new Attack("pillars", Action.SLAM), new Attack("rays", Action.RAYS),
				new Attack("colours", Action.JUDGE_CALL));
		static final List<Attack> EATER = List.of(new Attack("shroud", Action.EXPOSED), new Attack("claws", Action.ATTACK), new Attack("slam", Action.SLAM),
				new Attack("lunge", Action.LUNGE), new Attack("devour", Action.DEVOUR), new Attack("vanish", Action.APPEAR), new Attack("thralls", null));
		static final List<Attack> VOID_GIANT = List.of(new Attack("slam", Action.PIT_SLAM_RIGHT), new Attack("sweep", Action.PIT_SWEEP_RIGHT),
				new Attack("clap", Action.PIT_CLAP), new Attack("pit_beam", Action.PIT_LASER), new Attack("boulder", Action.PIT_THROW),
				new Attack("rubble", Action.PIT_RUBBLE));
		static final List<Attack> VOID_TITAN = List.of(new Attack("half", Action.SWEEP_RIGHT), new Attack("stomp", Action.TREAD),
				new Attack("quake", Action.QUAKE), new Attack("rain", Action.RAIN), new Attack("void_eyes", Action.KNEEL_IDLE),
				new Attack("doom", Action.BEAM_AIM));
		static final List<Attack> VOID_LORD = List.of(new Attack("blades", Action.DELAY_SLASH), new Attack("charge", Action.DASH),
				new Attack("backstab", Action.BACKSTAB), new Attack("split", Action.SPLIT), new Attack("counter", Action.COUNTER),
				new Attack("storm", Action.STORM_RISE));
		static final List<Attack> KEEPER = List.of(new Attack("chop", Action.ATTACK), new Attack("charge", Action.CHARGE));
		static final List<Attack> SOVEREIGN = List.of(new Attack("sweep", Action.SLASH), new Attack("volley", Action.VOLLEY), new Attack("blink", Action.BLINK),
				new Attack("ordeal", Action.GUARD));
	}

	private static List<ItemStack> withCharter(ItemStack... own) {
		return Stream.concat(Arrays.stream(own), Stream.of(Allies.charter()).filter(charter -> !charter.isEmpty())).toList();
	}

	private static List<ItemStack> deepBoss() {
		return withCharter(new ItemStack(ModItems.ABYSS_SOUL, 4), new ItemStack(ModItems.ABYSS_SHARD, 4), new ItemStack(ModItems.DRILL_CORE, 2));
	}

	private static List<ItemStack> guardian(Item soldiers, Item golems) {
		return List.of(new ItemStack(soldiers, 3), new ItemStack(golems, 2));
	}

	private static List<ItemStack> boss(Item own) {
		return withCharter(new ItemStack(own), new ItemStack(ModItems.DRILL_CORE), new ItemStack(ModItems.FORGOTTEN_TABLET));
	}

	private static List<ItemStack> forgottenGuardian() {
		return List.of(new ItemStack(ModItems.ANCIENT_SHARD, 2), new ItemStack(ModItems.WARDEN_CORE), new ItemStack(ModItems.SUN_SHARD, 2));
	}

	private static List<ItemStack> forgottenBoss() {
		return withCharter(new ItemStack(ModItems.SUN_SHARD, 5), new ItemStack(ModItems.ANCIENT_SHARD, 6), new ItemStack(ModItems.DRILL_CORE),
				new ItemStack(ModItems.FORGOTTEN_TABLET));
	}

	/** Who sees it from no farther away than this has met it. */
	private static final double SIGHT = 24.0;
	/** Who has met it and is no farther away than this when it falls has beaten it. */
	private static final double FIGHT = 48.0;

	/** The entries met; true: beaten as well. */
	private static final AttachmentType<Map<String, Boolean>> RECORD = AttachmentRegistry.<Map<String, Boolean>>builder()
			.persistent(Codec.unboundedMap(Codec.STRING, Codec.BOOL)).copyOnDeath()
			.syncWith(ByteBufCodecs.map(HashMap::new, ByteBufCodecs.STRING_UTF8, ByteBufCodecs.BOOL), AttachmentSyncPredicate.targetOnly())
			.buildAndRegister(DelversRealm.id("bestiary"));

	private Bestiary() {}

	static void init() {
		ServerLivingEntityEvents.AFTER_DEATH.register((mob, source) -> {
			Entry entry = Entry.of(mob);
			if (entry != null && mob.level() instanceof ServerLevel level) {
				level.getPlayers(p -> !p.isSpectator() && has(p, entry) && p.distanceTo(mob) <= FIGHT).forEach(p -> beat(p, entry));
			}
		});
		// who conquered a dungeon before there was this record has beaten both its guardian and its boss
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> remember(handler.getPlayer()));
	}

	/** Fills in what is known from the dungeons conquered. */
	public static void remember(ServerPlayer player) {
		List<String> conquered = DungeonRecord.of(player);
		for (Entry entry : Entry.values()) {
			if (entry.theme != null && conquered.contains(entry.theme.id) && !hasBeaten(player, entry)) {
				note(player, entry, true);
			}
		}
	}

	/** Called now and then for every monster of the mod: whoever sees it here has met it. */
	public static void show(LivingEntity mob) {
		Entry entry = Entry.of(mob);
		if (entry != null && mob.level() instanceof ServerLevel level) {
			level.getPlayers(p -> p.isAlive() && !p.isSpectator() && !has(p, entry) && p.distanceTo(mob) <= SIGHT && mob.hasLineOfSight(p))
					.forEach(p -> meet(p, entry));
		}
	}

	public static boolean has(Player player, Entry entry) {
		return player.getAttachedOrElse(RECORD, Map.of()).containsKey(entry.id);
	}

	public static boolean hasBeaten(Player player, Entry entry) {
		return player.getAttachedOrElse(RECORD, Map.of()).getOrDefault(entry.id, false);
	}

	public static void meet(ServerPlayer player, Entry entry) {
		if (!has(player, entry)) {
			note(player, entry, false);
			player.sendSystemMessage(Component.translatable("guide.delversrealm.met", entry.title()).withStyle(ChatFormatting.GRAY));
		}
	}

	public static void beat(ServerPlayer player, Entry entry) {
		if (!hasBeaten(player, entry)) {
			note(player, entry, true);
			player.sendSystemMessage(Component.translatable("guide.delversrealm.beaten", entry.title()).withStyle(ChatFormatting.GRAY));
		}
	}

	private static void note(ServerPlayer player, Entry entry, boolean beaten) {
		Map<String, Boolean> record = new HashMap<>(player.getAttachedOrElse(RECORD, Map.of()));
		record.put(entry.id, beaten);
		player.setAttached(RECORD, Map.copyOf(record));
	}
}
