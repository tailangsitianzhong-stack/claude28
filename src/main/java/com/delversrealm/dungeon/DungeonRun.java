package com.delversrealm.dungeon;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.Item;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Mob;
import com.delversrealm.ally.Allies;
import com.delversrealm.DelversRealm;
import com.delversrealm.dungeon.DungeonData.Dungeon;
import com.delversrealm.dungeon.DungeonLayout.Room;
import com.delversrealm.item.ModItems;
import com.delversrealm.item.InfusedKey;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.BiPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.gamerules.GameRules;

/**
 * One player's stay in one dungeon: how much healing is left and what they brought in.
 * <ul>
 * <li>Nothing heals by itself in a dungeon, and all other healing together restores at most {@link #HEALING} health.
 * Every campfire in a resting room restores everything, once.</li>
 * <li>In the dungeons of the Forgotten Ruins whoever falls into a chasm is back at the last checkpoint (see {@link Courses}).</li>
 * <li>Whoever falls keeps what they brought, but loses everything found inside. Loot is safe once carried out.</li>
 * </ul>
 */
public record DungeonRun(int dungeon, float healing, List<Integer> rested, List<ItemStack> brought, int checkpoint) {
	/** Three full health bars. */
	public static final float HEALING = 60.0f;
	/** In the dungeons of the Forgotten Ruins and below the seal towers of the Abyssal Kingdom. */
	public static final float FORGOTTEN_HEALING = 50.0f;
	/** In those opened with a sunlit or an abyssal key. */
	public static final float INFUSED_HEALING = 30.0f;
	/** No checkpoint reached yet; otherwise the index of its room. */
	public static final int NOWHERE = -1;

	private static final Codec<DungeonRun> CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.INT.fieldOf("dungeon").forGetter(DungeonRun::dungeon),
			Codec.FLOAT.fieldOf("healing").forGetter(DungeonRun::healing),
			Codec.INT.listOf().optionalFieldOf("rested_rooms", List.of()).forGetter(DungeonRun::rested),
			ItemStack.CODEC.listOf().fieldOf("brought").forGetter(DungeonRun::brought),
			Codec.INT.optionalFieldOf("checkpoint", NOWHERE).forGetter(DungeonRun::checkpoint)
	).apply(i, DungeonRun::new));
	private static final AttachmentType<DungeonRun> TYPE = AttachmentRegistry.<DungeonRun>builder()
			.persistent(CODEC).copyOnDeath().buildAndRegister(DelversRealm.id("dungeon_run"));

	private static final Map<UUID, ServerBossEvent> BARS = new HashMap<>();

	static void init() {
		UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
			if (level.dimension() != Dungeons.DUNGEON || hand != InteractionHand.MAIN_HAND || !level.getBlockState(hit.getBlockPos()).is(Blocks.CAMPFIRE)) {
				return InteractionResult.PASS;
			}
			if (player instanceof ServerPlayer serverPlayer) {
				rest(serverPlayer, hit.getBlockPos());
			}
			return InteractionResult.SUCCESS;
		});
		// Dying in a dungeon leaves the kept items in the old player's inventory (see fall); hand them on.
		ServerPlayerEvents.COPY_FROM.register((oldPlayer, newPlayer, alive) -> {
			if (!alive && oldPlayer.level().dimension() == Dungeons.DUNGEON && !keepsInventory(oldPlayer) && of(oldPlayer).isPresent()) {
				newPlayer.getInventory().replaceWith(oldPlayer.getInventory());
			}
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> BARS.clear());
	}

	public static Optional<DungeonRun> of(ServerPlayer player) {
		return Optional.ofNullable(player.getAttached(TYPE));
	}

	/** The run the player is on right now; empty outside dungeons. */
	private static Optional<DungeonRun> current(ServerPlayer player) {
		return player.level().dimension() == Dungeons.DUNGEON ? of(player) : Optional.empty();
	}

	/** Called when a player comes in. Coming back to the same dungeon does not restore the healing. */
	static void enter(ServerPlayer player, Dungeon dungeon) {
		List<ItemStack> brought = new ArrayList<>();
		for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
			ItemStack stack = player.getInventory().getItem(slot);
			if (!stack.isEmpty()) {
				brought.add(stack.copy());
			}
		}
		DungeonRun before = of(player).filter(r -> r.dungeon == dungeon.id).orElse(new DungeonRun(dungeon.id, healingIn(dungeon), List.of(), List.of(), NOWHERE));
		player.setAttached(TYPE, new DungeonRun(dungeon.id, before.healing, before.rested, brought, before.checkpoint));
	}

	/** Before the last fight of all everybody is as if they had just come, however much the way there has cost. */
	static void refresh(ServerPlayer player, Dungeon dungeon) {
		current(player).ifPresent(run -> player.setAttached(TYPE, new DungeonRun(run.dungeon, healingIn(dungeon), run.rested, run.brought, run.checkpoint)));
		player.setHealth(player.getMaxHealth());
		player.clearFire();
	}

	/** How much healing a dungeon allows at first, and again after every rest. */
	private static float healingIn(Dungeon dungeon) {
		return dungeon.layout().infusion != null ? INFUSED_HEALING : dungeon.layout().theme.isForgotten() || dungeon.layout().theme.isDeep() ? FORGOTTEN_HEALING : HEALING;
	}

	/** Notes the last place the player comes back to after a fall. */
	static void setCheckpoint(ServerPlayer player, int room) {
		current(player).ifPresent(run -> player.setAttached(TYPE, new DungeonRun(run.dungeon, run.healing, run.rested, run.brought, room)));
	}

	private static boolean keepsInventory(ServerPlayer player) {
		return player.level().getGameRules().get(GameRules.KEEP_INVENTORY);
	}

	// ---------------------------------------------------------------- healing

	public static boolean blocksNaturalHealing(ServerPlayer player) {
		return player.level().dimension() == Dungeons.DUNGEON;
	}

	/** How much of {@code amount} the player may still be healed by; that much is used up. */
	public static float limitHealing(ServerPlayer player, float amount) {
		DungeonRun run = current(player).orElse(null);
		if (run == null || amount <= 0.0f) {
			return amount;
		}
		float useful = Math.min(amount, player.getMaxHealth() - player.getHealth());
		if (useful <= 0.0f) {
			return 0.0f;
		}
		float allowed = Math.min(useful, run.healing);
		player.setAttached(TYPE, new DungeonRun(run.dungeon, run.healing - allowed, run.rested, run.brought, run.checkpoint));
		if (allowed < useful) {
			player.sendSystemMessage(Component.translatable("dungeon.delversrealm.healing_spent").withStyle(ChatFormatting.RED), true);
		}
		return allowed;
	}

	/** How much healing is left for the player in this dungeon; no end of it anywhere else. */
	public static float healingLeft(ServerPlayer player) {
		return current(player).map(DungeonRun::healing).orElse(Float.MAX_VALUE);
	}

	/** The campfire of a resting room: full health and healing for the player and their companions, once per fire. */
	private static void rest(ServerPlayer player, BlockPos fire) {
		DungeonRun run = current(player).orElse(null);
		if (run == null) {
			return;
		}
		Optional<Dungeon> dungeon = DungeonData.get(player.level().getServer()).at(fire);
		int room = dungeon.flatMap(d -> d.layout().rooms.stream()
				.filter(r -> d.origin().offset(r.floor()).equals(fire)).findFirst()).map(Room::index).orElse(-1);
		if (run.rested.contains(room)) {
			player.sendSystemMessage(Component.translatable("dungeon.delversrealm.rested_already"), true);
			return;
		}
		List<Integer> rested = new ArrayList<>(run.rested);
		rested.add(room);
		player.setAttached(TYPE, new DungeonRun(run.dungeon, dungeon.map(DungeonRun::healingIn).orElse(HEALING), List.copyOf(rested), run.brought, run.checkpoint));
		player.setHealth(player.getMaxHealth());
		player.clearFire();
		ServerLevel level = player.level();
		for (Mob c : Allies.in(level, player.getBoundingBox().inflate(24.0), c -> Allies.isOwnedBy(c, player))) {
			c.setHealth(c.getMaxHealth());
			level.sendParticles(ParticleTypes.HEART, c.getX(), c.getY() + 1.8, c.getZ(), 4, 0.3, 0.2, 0.3, 0.0);
		}
		level.sendParticles(ParticleTypes.HEART, player.getX(), player.getY() + 2.0, player.getZ(), 6, 0.4, 0.3, 0.4, 0.0);
		level.playSound(null, player.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.7f, 0.6f);
		player.sendSystemMessage(Component.translatable("dungeon.delversrealm.rested").withStyle(ChatFormatting.GREEN), true);
	}

	/** Shows the healing that is left while the player is inside. */
	static void updateBar(ServerPlayer player) {
		current(player).ifPresentOrElse(run -> {
			ServerBossEvent bar = BARS.computeIfAbsent(player.getUUID(), id -> new ServerBossEvent(UUID.randomUUID(), Component.empty(),
					BossEvent.BossBarColor.GREEN, BossEvent.BossBarOverlay.NOTCHED_6));
			float all = DungeonData.get(player.level().getServer()).at(player.blockPosition()).map(DungeonRun::healingIn).orElse(HEALING);
			bar.setName(Component.translatable("dungeon.delversrealm.healing", (int) Math.ceil(run.healing), (int) all));
			bar.setProgress(Math.clamp(run.healing / all, 0.0f, 1.0f));
			if (!bar.getPlayers().contains(player)) {
				bar.removeAllPlayers(); // the same player's earlier body or connection
				bar.addPlayer(player);
			}
		}, () -> hideBar(player.getUUID()));
	}

	static void hideBar(UUID player) {
		ServerBossEvent bar = BARS.remove(player);
		if (bar != null) {
			bar.removeAllPlayers();
		}
	}

	// ---------------------------------------------------------------- falling

	/** Called instead of dropping everything. Removes the loot and leaves the rest; false when normal rules apply. */
	public static boolean fall(ServerPlayer player) {
		DungeonRun run = current(player).orElse(null);
		if (run == null || keepsInventory(player)) {
			return false;
		}
		int lost = removeLoot(player.getInventory(), run.brought);
		if (lost > 0) {
			player.sendSystemMessage(Component.translatable("dungeon.delversrealm.loot_lost", lost).withStyle(ChatFormatting.RED));
		}
		return true;
	}

	/** What is never loot, such as what is earned only once. Other mods may add to it. */
	private static final TagKey<Item> KEPT = TagKey.create(Registries.ITEM, DelversRealm.id("kept_from_dungeons"));

	/** Removes everything from {@code inventory} that is not among {@code brought}. Returns the number of items removed. */
	public static int removeLoot(Container inventory, List<ItemStack> brought) {
		List<ItemStack> open = brought.stream().map(ItemStack::copy).toList();
		int[] keep = new int[inventory.getContainerSize()];
		match(inventory, open, keep, ItemStack::isSameItemSameComponents);
		match(inventory, open, keep, (now, then) -> ItemStack.isSameItemSameComponents(unused(now), unused(then)));
		match(inventory, open, keep, (now, then) -> ItemStack.isSameItem(now, then) && isContainer(now));
		int lost = 0;
		for (int slot = 0; slot < keep.length; slot++) {
			ItemStack stack = inventory.getItem(slot);
			// The crown is earned only once; a sunlit or abyssal key is no longer the one brought in when it has learned a dungeon.
			if (stack.isEmpty() || stack.is(KEPT) || InfusedKey.is(stack) || keep[slot] == stack.getCount()) {
				continue;
			}
			lost += stack.getCount() - keep[slot];
			inventory.setItem(slot, keep[slot] == 0 ? ItemStack.EMPTY : stack.copyWithCount(keep[slot]));
		}
		return lost;
	}

	private static void match(Container inventory, List<ItemStack> open, int[] keep, BiPredicate<ItemStack, ItemStack> same) {
		for (int slot = 0; slot < keep.length; slot++) {
			ItemStack now = inventory.getItem(slot);
			for (ItemStack then : open) {
				int n = Math.min(now.getCount() - keep[slot], then.getCount());
				if (n > 0 && same.test(now, then)) {
					keep[slot] += n;
					then.shrink(n);
				}
			}
		}
	}

	/** The item without the traces that using it leaves. */
	private static ItemStack unused(ItemStack stack) {
		ItemStack copy = stack.copy();
		copy.remove(DataComponents.DAMAGE);
		copy.remove(DataComponents.CHARGED_PROJECTILES);
		return copy;
	}

	/** Bags and boxes are the same bag, whatever is inside by now. */
	private static boolean isContainer(ItemStack stack) {
		return stack.is(ModItems.PORTABLE_STORAGE) || stack.has(DataComponents.CONTAINER) || stack.has(DataComponents.BUNDLE_CONTENTS);
	}
}
