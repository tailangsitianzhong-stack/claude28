package com.delversrealm.test;

import com.delversrealm.block.DungeonTrapBlock;
import com.delversrealm.block.ModBlocks;
import com.delversrealm.companion.CompanionEntity;
import com.delversrealm.companion.CompanionJob;
import com.delversrealm.item.ArmorEffects;
import com.delversrealm.item.ArmorSet;
import com.delversrealm.item.ModItems;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.equipment.ArmorType;
import net.minecraft.world.item.equipment.trim.ArmorTrim;
import net.minecraft.world.item.equipment.trim.TrimMaterials;
import net.minecraft.world.item.equipment.trim.TrimPatterns;
import net.minecraft.core.registries.Registries;

/** Phase 8: the armour of the dungeons. */
public class ArmorTests {
	@GameTest(maxTicks = 40)
	public void theVerdantSetProtectsLikeDiamond(GameTestHelper ctx) {
		EquipmentTests.floor(ctx);
		Mob royal = PerkTests.husk(ctx, 2, 2, 20);
		Mob diamond = PerkTests.husk(ctx, 5, 5, 20);
		for (ArmorType piece : ArmorSet.VERDANT_KING.pieces()) {
			royal.setItemSlot(piece.getSlot(), new ItemStack(ArmorSet.VERDANT_KING.get(piece)));
		}
		diamond.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.DIAMOND_HELMET));
		diamond.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.DIAMOND_CHESTPLATE));
		diamond.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.DIAMOND_LEGGINGS));
		diamond.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.DIAMOND_BOOTS));
		ctx.runAfterDelay(5, () -> {
			ctx.assertTrue(royal.getArmorValue() == 22, "2 of its own and 20: " + royal.getArmorValue());
			ctx.assertTrue(royal.getArmorValue() == diamond.getArmorValue(), "armour of diamond: " + diamond.getArmorValue());
			ctx.assertTrue(royal.getAttributeValue(Attributes.ARMOR_TOUGHNESS) == 8.0, "toughness: " + royal.getAttributeValue(Attributes.ARMOR_TOUGHNESS));
			ctx.succeed();
		});
	}

	@GameTest
	public void everyPieceFitsItsPlaceAndCanBeEnchantedAndRepaired(GameTestHelper ctx) {
		var enchantments = ctx.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
		for (ArmorSet set : ArmorSet.values()) {
			ctx.assertTrue(set.items().size() == 4, "four pieces of " + set);
			for (ArmorType piece : set.pieces()) {
				ItemStack stack = new ItemStack(set.get(piece));
				ctx.assertTrue(ArmorSet.of(stack) == set, "belongs to " + set);
				for (var enchantment : java.util.List.of(Enchantments.PROTECTION, Enchantments.UNBREAKING, Enchantments.MENDING, Enchantments.BINDING_CURSE)) {
					ctx.assertTrue(enchantments.getOrThrow(enchantment).value().canEnchant(stack), enchantment + " on " + stack);
				}
				ctx.assertTrue(enchantments.getOrThrow(Enchantments.FEATHER_FALLING).value().canEnchant(stack) == (piece == ArmorType.BOOTS), "feather falling on boots only");
				ctx.assertTrue(!stack.is(ItemTags.TRIMMABLE_ARMOR), "a trim would not be seen");
			}
		}
		ctx.assertTrue(new ItemStack(ArmorSet.VERDANT_KING.get(ArmorType.BOOTS)).isValidRepairItem(new ItemStack(ModItems.MOSSY_SHARD)), "repaired with what the ruins leave");
		ctx.assertTrue(ArmorSet.of(ItemStack.EMPTY) == null, "nothing is no armour");
		ctx.succeed();
	}

	@GameTest(maxTicks = 40)
	public void companionsMayWearIt(GameTestHelper ctx) {
		EquipmentTests.floor(ctx);
		ServerPlayer player = EquipmentTests.owner(ctx);
		CompanionEntity companion = PerkTests.companion(ctx, player, CompanionJob.WARRIOR, 1, 3, 3);
		double before = companion.getArmorValue();
		ItemStack chest = new ItemStack(ArmorSet.VERDANT_KING.get(ArmorType.CHESTPLATE));
		ctx.assertTrue(companion.canWear(EquipmentSlot.CHEST, chest) && !companion.canWear(EquipmentSlot.HEAD, chest), "in its place alone");
		companion.setItemSlot(EquipmentSlot.CHEST, chest);
		ctx.runAfterDelay(5, () -> {
			ctx.assertTrue(companion.getArmorValue() == before + 8, "it protects her: " + companion.getArmorValue());
			player.discard();
			ctx.succeed();
		});
	}

	private static void wear(ServerPlayer player, int pieces) {
		int n = 0;
		for (ArmorType piece : ArmorSet.VERDANT_KING.pieces()) {
			player.setItemSlot(piece.getSlot(), n++ < pieces ? new ItemStack(ArmorSet.VERDANT_KING.get(piece)) : ItemStack.EMPTY);
		}
	}

	private static float lost(LivingEntity entity) {
		return entity.getMaxHealth() - entity.getHealth();
	}

	/** A player who can be hurt and wears so many pieces. */
	private static ServerPlayer wearer(GameTestHelper ctx, int x, int z, int pieces) {
		ServerPlayer player = PerkTests.owner(ctx);
		BlockPos abs = ctx.absolutePos(new BlockPos(x, 1, z));
		player.snapTo(abs.getX() + 0.5, abs.getY(), abs.getZ() + 0.5, 0.0f, 0.0f);
		wear(player, pieces);
		return player;
	}

	@GameTest
	public void diamondIsStrengthenedAndKeepsWhatItHad(GameTestHelper ctx) {
		ItemStack s = new ItemStack(ModItems.MOSSY_SHARD);
		ItemStack c = new ItemStack(ModItems.MOSSY_CORE);
		ItemStack b = new ItemStack(ModItems.CITADEL_CREST);
		ItemStack o = ItemStack.EMPTY;
		ItemStack chest = new ItemStack(Items.DIAMOND_CHESTPLATE);
		var protection = ctx.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.PROTECTION);
		chest.enchant(protection, 4);
		chest.setDamageValue(100);
		chest.set(DataComponents.CUSTOM_NAME, Component.literal("Old Friend"));
		var trims = ctx.getLevel().registryAccess();
		chest.set(DataComponents.TRIM, new ArmorTrim(trims.lookupOrThrow(Registries.TRIM_MATERIAL).getOrThrow(TrimMaterials.GOLD),
				trims.lookupOrThrow(Registries.TRIM_PATTERN).getOrThrow(TrimPatterns.COAST)));
		ItemStack made = craft(ctx, s, c, s, s, chest, s, s, b, s);
		ctx.assertTrue(made.is(ArmorSet.VERDANT_KING.get(ArmorType.CHESTPLATE)), "the chestplate: " + made);
		ctx.assertTrue(made.getEnchantments().getLevel(protection) == 4 && made.getDamageValue() == 100 && made.getHoverName().getString().equals("Old Friend"), "keeps what it had");
		ctx.assertTrue(!made.has(DataComponents.TRIM), "but no trim, it could not be seen");
		ctx.assertTrue(made.getMaxDamage() > chest.getMaxDamage(), "lasts longer: " + made.getMaxDamage());
		ctx.assertTrue(chest.has(DataComponents.TRIM) && chest.is(Items.DIAMOND_CHESTPLATE), "what lies there stays as it is");
		ctx.assertTrue(craft(ctx, o, c, o, s, new ItemStack(Items.DIAMOND_HELMET), s, o, s, o).is(ArmorSet.VERDANT_KING.get(ArmorType.HELMET)), "the helmet");
		ctx.assertTrue(craft(ctx, s, c, s, s, new ItemStack(Items.DIAMOND_LEGGINGS), s, o, o, o).is(ArmorSet.VERDANT_KING.get(ArmorType.LEGGINGS)), "the leggings");
		ctx.assertTrue(craft(ctx, o, c, o, s, new ItemStack(Items.DIAMOND_BOOTS), s, o, s, o).is(ArmorSet.VERDANT_KING.get(ArmorType.BOOTS)), "the boots");
		ctx.assertTrue(craft(ctx, s, c, s, s, new ItemStack(Items.IRON_CHESTPLATE), s, s, b, s).isEmpty(), "not from iron");
		ctx.succeed();
	}

	private static ItemStack craft(GameTestHelper ctx, ItemStack... items) {
		CraftingInput input = CraftingInput.of(3, 3, java.util.List.of(items));
		return ctx.getLevel().recipeAccess().getRecipeFor(RecipeType.CRAFTING, input, ctx.getLevel()).map(r -> r.value().assemble(input)).orElse(ItemStack.EMPTY);
	}

	/** Every set in the same way, each of what its own dungeon leaves, which also repairs it. */
	@GameTest
	public void everySetIsMadeOfWhatItsDungeonLeaves(GameTestHelper ctx) {
		Item[][] materials = {
				{ModItems.MOSSY_SHARD, ModItems.MOSSY_CORE, ModItems.CITADEL_CREST},
				{ModItems.EMBER_IRON, ModItems.EMBER_CORE, ModItems.FORGE_SPARK},
				{ModItems.MAUSOLEUM_SHARD, ModItems.MAUSOLEUM_SOUL, ModItems.COLOSSUS_HEART},
				{ModItems.OCEAN_SCALE, ModItems.TIDE_CORE, ModItems.LEVIATHAN_PEARL},
				{ModItems.STORM_SHARD, ModItems.STORM_CORE, ModItems.STORM_CREST},
				{ModItems.BLOOD_SHARD, ModItems.BLOOD_CORE, ModItems.REAPER_SKULL}};
		ctx.assertTrue(materials.length == ArmorSet.values().length, "as many as there are sets");
		ItemStack o = ItemStack.EMPTY;
		for (ArmorSet set : ArmorSet.values()) {
			ItemStack s = new ItemStack(materials[set.ordinal()][0]);
			ItemStack c = new ItemStack(materials[set.ordinal()][1]);
			ItemStack b = new ItemStack(materials[set.ordinal()][2]);
			ctx.assertTrue(craft(ctx, o, c, o, s, new ItemStack(Items.DIAMOND_HELMET), s, o, s, o).is(set.get(ArmorType.HELMET)), "helmet of " + set);
			ctx.assertTrue(craft(ctx, s, c, s, s, new ItemStack(Items.DIAMOND_CHESTPLATE), s, s, b, s).is(set.get(ArmorType.CHESTPLATE)), "chestplate of " + set);
			ctx.assertTrue(craft(ctx, s, c, s, s, new ItemStack(Items.DIAMOND_LEGGINGS), s, o, o, o).is(set.get(ArmorType.LEGGINGS)), "leggings of " + set);
			ctx.assertTrue(craft(ctx, o, c, o, s, new ItemStack(Items.DIAMOND_BOOTS), s, o, s, o).is(set.get(ArmorType.BOOTS)), "boots of " + set);
			for (Item piece : set.items()) {
				ctx.assertTrue(new ItemStack(piece).isValidRepairItem(s), "repaired with its shards: " + piece);
				ctx.assertTrue(new ItemStack(piece).has(DataComponents.DAMAGE_RESISTANT) == (set == ArmorSet.SUN_IRON), "only sun iron does not burn: " + piece);
			}
		}
		ctx.succeed();
	}

	/** All as good as diamond, but those of the two hard dungeons are as tough as netherite. */
	@GameTest(maxTicks = 40)
	public void theHardDungeonsGiveTheToughestArmor(GameTestHelper ctx) {
		EquipmentTests.floor(ctx);
		Mob[] wearers = new Mob[ArmorSet.values().length];
		for (ArmorSet set : ArmorSet.values()) {
			Mob mob = PerkTests.husk(ctx, 1 + set.ordinal(), 3, 20);
			set.pieces().forEach(piece -> mob.setItemSlot(piece.getSlot(), new ItemStack(set.get(piece))));
			wearers[set.ordinal()] = mob;
		}
		ctx.runAfterDelay(5, () -> {
			for (ArmorSet set : ArmorSet.values()) {
				Mob mob = wearers[set.ordinal()];
				double toughness = set == ArmorSet.THUNDER || set == ArmorSet.UMBRAL ? 12.0 : 8.0;
				ctx.assertTrue(mob.getArmorValue() == 22, "2 of its own and 20 with " + set + ": " + mob.getArmorValue());
				ctx.assertTrue(mob.getAttributeValue(Attributes.ARMOR_TOUGHNESS) == toughness, "toughness of " + set + ": " + mob.getAttributeValue(Attributes.ARMOR_TOUGHNESS));
			}
			ctx.succeed();
		});
	}

	@GameTest(maxTicks = 60)
	public void twoPiecesHalveTheDamageOfTraps(GameTestHelper ctx) {
		EquipmentTests.floor(ctx);
		ServerPlayer one = wearer(ctx, 2, 2, 1);
		ServerPlayer two = wearer(ctx, 5, 5, 2);
		for (int at : new int[] {2, 5}) { // about to come out
			ctx.setBlock(at, 0, at, ModBlocks.SPIKE_TRAP.defaultBlockState().setValue(DungeonTrapBlock.ARMED, true).setValue(DungeonTrapBlock.PHASE, 1));
			ctx.getLevel().scheduleTick(ctx.absolutePos(new BlockPos(at, 0, at)), ModBlocks.SPIKE_TRAP, 2);
		}
		ctx.runAfterDelay(6, () -> {
			ctx.assertTrue(lost(one) > 1.0f && Math.abs(lost(two) - lost(one) / 2.0f) < 0.05f, "half with two pieces: " + lost(two) + " of " + lost(one));
			for (ServerPlayer player : new ServerPlayer[] {one, two}) {
				player.setHealth(player.getMaxHealth());
				player.invulnerableTime = 0;
				Arrow arrow = new Arrow(ctx.getLevel(), player.getX(), player.getY() + 1.0, player.getZ(), new ItemStack(Items.ARROW), null);
				arrow.addTag(ArmorEffects.TRAP_ARROW);
				player.hurtServer(ctx.getLevel(), ctx.getLevel().damageSources().arrow(arrow, null), 6.0f);
			}
			ctx.assertTrue(lost(one) > 1.0f && Math.abs(lost(two) - lost(one) / 2.0f) < 0.05f, "also of arrows: " + lost(two) + " of " + lost(one));
			two.setHealth(two.getMaxHealth());
			two.invulnerableTime = 0;
			DungeonTrapBlock.strike(ctx.getLevel(), two, DungeonTrapBlock.trapDamage(ctx.getLevel()), 4.0f);
			ctx.assertTrue(lost(two) > 3.9f, "bosses are no traps: " + lost(two));
			one.discard();
			two.discard();
			ctx.succeed();
		});
	}

	@GameTest(maxTicks = 260)
	public void theWholeSetHoldsWhoeverStrikes(GameTestHelper ctx) {
		EquipmentTests.floor(ctx);
		ServerPlayer player = wearer(ctx, 2, 2, 3);
		Mob husk = PerkTests.husk(ctx, 2, 3, 100);
		Mob other = PerkTests.husk(ctx, 3, 2, 100);
		Mob far = PerkTests.husk(ctx, 7, 7, 100);
		ServerLevel level = ctx.getLevel();
		husk.doHurtTarget(level, player);
		ctx.assertTrue(lost(player) > 0 && lost(husk) == 0, "nothing with three pieces");
		wear(player, 4);
		Runnable ready = () -> {
			player.setHealth(player.getMaxHealth());
			player.invulnerableTime = 0;
		};
		ready.run();
		player.hurtServer(level, level.damageSources().mobAttack(far), 1.0f);
		ctx.assertTrue(lost(player) > 0 && lost(far) == 0, "too far off for a blow");
		ready.run();
		husk.doHurtTarget(level, player);
		ctx.assertTrue(lost(husk) > 0, "pricked: " + lost(husk));
		ready.run();
		other.doHurtTarget(level, player);
		ctx.assertTrue(lost(other) == 0, "one at a time");
		husk.setNoAi(false);
		husk.removeFreeWill();
		double z = husk.getZ();
		ctx.onEachTick(() -> {
			if (ctx.getTick() > 1) {
				husk.setDeltaMovement(0.0, husk.getDeltaMovement().y, 0.2); // wants to get away
			}
		});
		ctx.runAfterDelay(ArmorEffects.SNARE - 5, () -> ctx.assertTrue(Math.abs(husk.getZ() - z) < 0.3, "held: " + (husk.getZ() - z)));
		ctx.runAfterDelay(ArmorEffects.SNARE + 20, () -> {
			ctx.assertTrue(husk.getZ() - z > 1.0, "and free again: " + (husk.getZ() - z));
			ready.run();
			other.doHurtTarget(level, player);
			ctx.assertTrue(lost(other) == 0, "they take time to grow again");
		});
		ctx.runAfterDelay(ArmorEffects.SNARE_COOLDOWN + 10, () -> {
			ready.run();
			other.doHurtTarget(level, player);
			ctx.assertTrue(lost(other) > 0, "then they hold the next one");
			player.discard();
			ctx.succeed();
		});
	}

	@GameTest(maxTicks = 40)
	public void thornsAnswerABlowOnTheShieldToo(GameTestHelper ctx) {
		EquipmentTests.floor(ctx);
		ServerPlayer player = wearer(ctx, 2, 2, 4);
		Mob husk = PerkTests.husk(ctx, 2, 4, 100);
		player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.SHIELD));
		player.gameMode.useItem(player, ctx.getLevel(), player.getOffhandItem(), InteractionHand.OFF_HAND);
		for (int i = 0; i < 10; i++) {
			player.doTick();
		}
		ctx.assertTrue(player.isBlocking(), "holds up the shield");
		float before = lost(player);
		husk.doHurtTarget(ctx.getLevel(), player);
		ctx.assertTrue(lost(player) == before, "blocked: " + lost(player));
		ctx.assertTrue(lost(husk) > 0, "pricked all the same");
		player.discard();
		ctx.succeed();
	}
}
