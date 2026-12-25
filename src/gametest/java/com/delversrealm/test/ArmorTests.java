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
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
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
import net.minecraft.world.level.block.Blocks;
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
			ctx.assertTrue(near(royal.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE), 0.2), "half as steady as netherite: " + royal.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE));
			ctx.assertTrue(royal.getAttributeValue(Attributes.ARMOR_TOUGHNESS) == 10.0, "toughness: " + royal.getAttributeValue(Attributes.ARMOR_TOUGHNESS));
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
		wear(player, ArmorSet.VERDANT_KING, pieces);
	}

	private static void wear(ServerPlayer player, ArmorSet set, int pieces) {
		int n = 0;
		for (ArmorType piece : set.pieces()) {
			player.setItemSlot(piece.getSlot(), n++ < pieces ? new ItemStack(set.get(piece)) : ItemStack.EMPTY);
		}
	}

	private static ServerPlayer wearer(GameTestHelper ctx, int x, int z, ArmorSet set, int pieces) {
		ServerPlayer player = wearer(ctx, x, z, 0);
		wear(player, set, pieces);
		return player;
	}

	/** What a player at full health loses by it. */
	private static float loses(ServerPlayer player, DamageSource source, float amount) {
		player.setHealth(player.getMaxHealth());
		player.invulnerableTime = 0;
		player.hurtServer(player.level(), source, amount);
		return lost(player);
	}

	private static boolean near(double a, double b) {
		return Math.abs(a - b) < 0.05;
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

	/** Every set in the same way, each of what its own dungeon or realm leaves, the first of which also repairs it. */
	@GameTest
	public void everySetIsMadeOfWhatItsDungeonLeaves(GameTestHelper ctx) {
		Item[][] materials = {
				{ModItems.MOSSY_SHARD, ModItems.MOSSY_CORE, ModItems.CITADEL_CREST},
				{ModItems.EMBER_IRON, ModItems.EMBER_CORE, ModItems.FORGE_SPARK},
				{ModItems.MAUSOLEUM_SHARD, ModItems.MAUSOLEUM_SOUL, ModItems.COLOSSUS_HEART},
				{ModItems.OCEAN_SCALE, ModItems.TIDE_CORE, ModItems.LEVIATHAN_PEARL},
				{ModItems.STORM_SHARD, ModItems.STORM_CORE, ModItems.STORM_CREST},
				{ModItems.BLOOD_SHARD, ModItems.BLOOD_CORE, ModItems.REAPER_SKULL},
				{ModItems.TOMB_STEEL, ModItems.SENTINEL_GEAR, ModItems.WARDEN_CORE},
				{ModItems.MIST_THREAD, ModItems.SENTINEL_GEAR, ModItems.WARDEN_CORE},
				{ModItems.ASH_EMBER, ModItems.PALE_HEARTWOOD, ModItems.ROYAL_CREST},
				{ModItems.SOUL_IRON, ModItems.MIRE_FANG, ModItems.ROYAL_CREST}};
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
				ctx.assertTrue(new ItemStack(piece).has(DataComponents.DAMAGE_RESISTANT) == (set == ArmorSet.SUN_IRON || set.compareTo(ArmorSet.SAND_KING) >= 0),
						"sun iron and those of the realms do not burn: " + piece);
			}
		}
		ctx.succeed();
	}

	/** The dungeons give as much armour as diamond, the hard two as tough as netherite; the realms give netherite's, and the abyss more than that. */
	@GameTest(maxTicks = 40)
	public void theHardDungeonsGiveTheToughestArmor(GameTestHelper ctx) {
		EquipmentTests.floor(ctx);
		Mob[] wearers = new Mob[ArmorSet.values().length];
		for (ArmorSet set : ArmorSet.values()) {
			Mob mob = PerkTests.husk(ctx, 1 + set.ordinal() % 6, 2 + 2 * (set.ordinal() / 6), 20);
			set.pieces().forEach(piece -> mob.setItemSlot(piece.getSlot(), new ItemStack(set.get(piece))));
			wearers[set.ordinal()] = mob;
		}
		ctx.runAfterDelay(5, () -> {
			for (ArmorSet set : ArmorSet.values()) {
				Mob mob = wearers[set.ordinal()];
				boolean abyss = set == ArmorSet.WITHERED_KING || set == ArmorSet.SOULFIRE;
				boolean netherite = set == ArmorSet.THUNDER || set == ArmorSet.UMBRAL || set == ArmorSet.SAND_KING || set == ArmorSet.MIST;
				double toughness = abyss ? 20.0 : netherite ? 12.0 : 10.0;
				double steady = abyss ? 0.5 : set.compareTo(ArmorSet.SAND_KING) >= 0 ? 0.4 : 0.2;
				ctx.assertTrue(mob.getArmorValue() == (abyss ? 28 : 22), "2 of its own and that of " + set + ": " + mob.getArmorValue());
				ctx.assertTrue(Math.abs(mob.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE) - steady) < 0.001,
						"hold against knockback of " + set + ": " + mob.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE));
				ctx.assertTrue(mob.getAttributeValue(Attributes.ARMOR_TOUGHNESS) == toughness, "toughness of " + set + ": " + mob.getAttributeValue(Attributes.ARMOR_TOUGHNESS));
			}
			ctx.succeed();
		});
	}

	@GameTest(maxTicks = 60)
	public void twoPiecesBluntTheTraps(GameTestHelper ctx) {
		EquipmentTests.floor(ctx);
		ServerPlayer one = wearer(ctx, 2, 2, 1);
		ServerPlayer two = wearer(ctx, 5, 5, 2);
		for (int at : new int[] {2, 5}) { // about to come out
			ctx.setBlock(at, 0, at, ModBlocks.SPIKE_TRAP.defaultBlockState().setValue(DungeonTrapBlock.ARMED, true).setValue(DungeonTrapBlock.PHASE, 1));
			ctx.getLevel().scheduleTick(ctx.absolutePos(new BlockPos(at, 0, at)), ModBlocks.SPIKE_TRAP, 2);
		}
		ctx.runAfterDelay(6, () -> {
			ctx.assertTrue(lost(one) > 1.0f && Math.abs(lost(two) - lost(one) * ArmorEffects.TRAP_SHARE) < 0.05f, "a quarter with two pieces: " + lost(two) + " of " + lost(one));
			for (ServerPlayer player : new ServerPlayer[] {one, two}) {
				player.setHealth(player.getMaxHealth());
				player.invulnerableTime = 0;
				Arrow arrow = new Arrow(ctx.getLevel(), player.getX(), player.getY() + 1.0, player.getZ(), new ItemStack(Items.ARROW), null);
				arrow.addTag(ArmorEffects.TRAP_ARROW);
				player.hurtServer(ctx.getLevel(), ctx.getLevel().damageSources().arrow(arrow, null), 6.0f);
			}
			ctx.assertTrue(lost(one) > 1.0f && Math.abs(lost(two) - lost(one) * ArmorEffects.TRAP_SHARE) < 0.05f, "also of arrows: " + lost(two) + " of " + lost(one));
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
		ctx.runAfterDelay(ArmorEffects.SNARE + 10, () -> {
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

	@GameTest(maxTicks = 40)
	public void sunIronBearsFireAndGivesItBack(GameTestHelper ctx) {
		EquipmentTests.floor(ctx);
		var sources = ctx.getLevel().damageSources();
		ServerPlayer one = wearer(ctx, 1, 1, ArmorSet.SUN_IRON, 1);
		ServerPlayer two = wearer(ctx, 6, 6, ArmorSet.SUN_IRON, 2);
		float full = loses(one, sources.inFire(), 6.0f);
		ctx.assertTrue(full > 1.0f && loses(two, sources.inFire(), 6.0f) == 0.0f, "no damage of fire: " + lost(two) + " of " + full);
		ctx.assertTrue(loses(two, sources.lava(), 6.0f) == 0.0f, "nor of lava: " + lost(two));
		ctx.assertTrue(near(loses(two, sources.generic(), 3.0f), loses(one, sources.generic(), 3.0f)), "of nothing else");
		Mob husk = PerkTests.husk(ctx, 1, 2, 100);
		wear(one, ArmorSet.SUN_IRON, 3);
		one.invulnerableTime = 0;
		husk.doHurtTarget(ctx.getLevel(), one);
		ctx.assertTrue(!husk.isOnFire(), "nothing with three pieces");
		wear(one, ArmorSet.SUN_IRON, 4);
		one.invulnerableTime = 0;
		husk.doHurtTarget(ctx.getLevel(), one);
		ctx.assertTrue(husk.getRemainingFireTicks() == (int) (ArmorEffects.BURN_SECONDS * 20), "burns: " + husk.getRemainingFireTicks());
		Mob dry = PerkTests.husk(ctx, 4, 1, 100);
		Mob lit = PerkTests.husk(ctx, 5, 1, 100);
		lit.igniteForSeconds(5.0f);
		dry.hurtServer(ctx.getLevel(), sources.playerAttack(one), 10.0f);
		lit.hurtServer(ctx.getLevel(), sources.playerAttack(one), 10.0f);
		ctx.assertTrue(lost(lit) > lost(dry) * 1.15f, "harder on who burns: " + lost(lit) + " against " + lost(dry));
		ctx.runAfterDelay(3, () -> {
			two.clearFire();
			two.igniteForTicks(100);
			ctx.assertTrue(two.getRemainingFireTicks() <= 0, "does not burn: " + two.getRemainingFireTicks());
			wear(two, ArmorSet.SUN_IRON, 1);
		});
		ctx.runAfterDelay(6, () -> {
			two.clearFire();
			two.igniteForTicks(100);
			ctx.assertTrue(two.getRemainingFireTicks() == 100, "no longer when it is taken off: " + two.getRemainingFireTicks());
			one.discard();
			two.discard();
			ctx.succeed();
		});
	}

	@GameTest(maxTicks = 260)
	public void theCrystalOfThePrismBreaksInsteadAndGrowsAgain(GameTestHelper ctx) {
		EquipmentTests.floor(ctx);
		var generic = ctx.getLevel().damageSources().generic();
		ServerPlayer player = wearer(ctx, 2, 2, ArmorSet.PRISM, 3);
		ctx.assertTrue(near(loses(player, generic, 10.0f), 10.0), "nothing with three pieces: " + lost(player));
		wear(player, ArmorSet.PRISM, 4);
		ctx.assertTrue(near(loses(player, generic, 3.0f), 3.0), "not for a light blow: " + lost(player));
		ctx.assertTrue(near(loses(player, generic, 10.0f), 10.0 * ArmorEffects.CRYSTAL_SHARE), "takes most of a heavy one: " + lost(player));
		ctx.assertTrue(near(loses(player, generic, 10.0f), 10.0), "then it is gone: " + lost(player));
		ctx.runAfterDelay(3, () -> ctx.assertTrue(player.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE) == ArmorEffects.STEADY, "stands firm"));
		ctx.runAfterDelay(ArmorEffects.CRYSTAL_COOLDOWN - 10, () -> ctx.assertTrue(near(loses(player, generic, 10.0f), 10.0), "still gone: " + lost(player)));
		ctx.runAfterDelay(ArmorEffects.CRYSTAL_COOLDOWN + 5, () -> {
			ctx.assertTrue(near(loses(player, generic, 10.0f), 10.0 * ArmorEffects.CRYSTAL_SHARE), "grown again: " + lost(player));
			player.discard();
			ctx.succeed();
		});
	}

	@GameTest(maxTicks = 40)
	public void theSeaKingIsAtHomeInWater(GameTestHelper ctx) {
		EquipmentTests.floor(ctx);
		ServerPlayer one = wearer(ctx, 1, 1, ArmorSet.SEA_KING, 1);
		ServerPlayer two = wearer(ctx, 6, 1, ArmorSet.SEA_KING, 2);
		ServerPlayer dry = wearer(ctx, 1, 6, ArmorSet.SEA_KING, 4);
		ServerPlayer wet = wearer(ctx, 5, 5, ArmorSet.SEA_KING, 4);
		ctx.assertTrue(one.isPushedByFluid() && !two.isPushedByFluid(), "streams");
		ctx.assertTrue(ArmorEffects.drift(one) == 1.0 && ArmorEffects.drift(two) == ArmorEffects.DRIFT, "and the current of the traps");
		ctx.setBlock(5, 1, 5, Blocks.WATER);
		double force = dry.getAttributeValue(Attributes.ATTACK_DAMAGE);
		one.setAirSupply(10);
		two.setAirSupply(10);
		ctx.runAfterDelay(3, wet::doTick);
		ctx.runAfterDelay(6, () -> {
			ctx.assertTrue(one.getAirSupply() < one.getMaxAirSupply() && two.getAirSupply() == two.getMaxAirSupply(), "breath: " + one.getAirSupply() + ", " + two.getAirSupply());
			ctx.assertTrue(two.getAttributeValue(Attributes.WATER_MOVEMENT_EFFICIENCY) == 0.0 && dry.getAttributeValue(Attributes.WATER_MOVEMENT_EFFICIENCY) == 1.0, "speed in water");
			ctx.assertTrue(wet.isInWater() && !dry.isInWater(), "one of them stands in water");
			ctx.assertTrue(near(dry.getAttributeValue(Attributes.ATTACK_DAMAGE), force * (1.0 + ArmorEffects.LAND_FORCE)) && near(wet.getAttributeValue(Attributes.ATTACK_DAMAGE), force * (1.0 + ArmorEffects.WATER_FORCE)),
					"strikes harder in water: " + wet.getAttributeValue(Attributes.ATTACK_DAMAGE) + ", " + dry.getAttributeValue(Attributes.ATTACK_DAMAGE));
			java.util.List.of(one, two, dry, wet).forEach(LivingEntity::discard);
			ctx.succeed();
		});
	}

	@GameTest(maxTicks = 120)
	public void lightningComesWithTheBlowAfterARun(GameTestHelper ctx) {
		EquipmentTests.floor(ctx);
		ServerPlayer player = wearer(ctx, 2, 2, ArmorSet.THUNDER, 4);
		Mob husk = PerkTests.husk(ctx, 2, 3, 100);
		Mob other = PerkTests.husk(ctx, 4, 3, 100);
		double speed = player.getAttributeValue(Attributes.MOVEMENT_SPEED);
		var blow = ctx.getLevel().damageSources().playerAttack(player);
		husk.hurtServer(ctx.getLevel(), blow, 2.0f);
		float light = lost(husk);
		ctx.runAfterDelay(5, () -> {
			ctx.assertTrue(near(player.getAttributeValue(Attributes.MOVEMENT_SPEED), speed * (1.0 + ArmorEffects.SWIFT)) && player.getAttributeValue(Attributes.MOVEMENT_SPEED) > speed, "faster");
			ctx.assertTrue(lost(husk) == light && lost(other) == 0.0f, "no lightning without a run");
			player.setSprinting(true);
		});
		ctx.runAfterDelay(ArmorEffects.RUN + 10, () -> {
			player.setSprinting(false);
			husk.setHealth(husk.getMaxHealth());
			husk.invulnerableTime = 0;
			husk.hurtServer(ctx.getLevel(), blow, 2.0f);
		});
		float[] after = {0.0f, 0.0f};
		ctx.runAfterDelay(ArmorEffects.RUN + 14, () -> {
			after[0] = lost(husk);
			after[1] = lost(other);
			ctx.assertTrue(after[0] > light + 3.0f && after[1] > 1.0f && after[1] < after[0] - light, "struck: " + after[0] + ", the other " + after[1]);
			husk.invulnerableTime = 0;
			husk.hurtServer(ctx.getLevel(), blow, 2.0f);
		});
		ctx.runAfterDelay(ArmorEffects.RUN + 18, () -> {
			ctx.assertTrue(near(lost(husk), after[0] + light) && lost(other) == after[1], "only once: " + lost(husk) + ", " + lost(other));
			player.discard();
			ctx.succeed();
		});
	}

	@GameTest(maxTicks = 40)
	public void someSetsKeepPoisonOrWitheringOff(GameTestHelper ctx) {
		EquipmentTests.floor(ctx);
		ServerPlayer verdant = wearer(ctx, 1, 1, ArmorSet.VERDANT_KING, 2);
		ServerPlayer umbral = wearer(ctx, 5, 5, ArmorSet.UMBRAL, 2);
		ServerPlayer one = wearer(ctx, 3, 3, ArmorSet.VERDANT_KING, 1);
		for (ServerPlayer player : new ServerPlayer[] {verdant, umbral, one}) {
			player.addEffect(new MobEffectInstance(MobEffects.POISON, 100));
			player.addEffect(new MobEffectInstance(MobEffects.WITHER, 100));
		}
		ctx.assertTrue(!verdant.hasEffect(MobEffects.POISON) && verdant.hasEffect(MobEffects.WITHER), "no poison for the verdant king");
		ctx.assertTrue(umbral.hasEffect(MobEffects.POISON) && !umbral.hasEffect(MobEffects.WITHER), "no withering for the umbral");
		ctx.assertTrue(one.hasEffect(MobEffects.POISON) && one.hasEffect(MobEffects.WITHER), "both with one piece");
		wear(one, ArmorSet.VERDANT_KING, 2);
		ctx.runAfterDelay(3, () -> {
			ctx.assertTrue(!one.hasEffect(MobEffects.POISON), "the poison goes when the second piece is put on");
			java.util.List.of(verdant, umbral, one).forEach(LivingEntity::discard);
			ctx.succeed();
		});
	}

	@GameTest(maxTicks = 100)
	public void theUmbralSetDrinksAndCannotBeDrunkFrom(GameTestHelper ctx) {
		EquipmentTests.floor(ctx);
		ServerPlayer one = wearer(ctx, 2, 5, ArmorSet.UMBRAL, 1);
		ServerPlayer two = wearer(ctx, 5, 5, ArmorSet.UMBRAL, 2);
		ServerPlayer full = wearer(ctx, 1, 1, ArmorSet.UMBRAL, 4);
		Mob husk = PerkTests.husk(ctx, 1, 2, 100);
		full.setHealth(10.0f);
		husk.hurtServer(ctx.getLevel(), ctx.getLevel().damageSources().playerAttack(full), 30.0f);
		ctx.assertTrue(lost(husk) > 20.0f && near(full.getHealth(), 10.0 + lost(husk) * ArmorEffects.THIRST), "a fifth: " + full.getHealth() + " after " + lost(husk));
		float before = full.getHealth();
		wear(full, ArmorSet.UMBRAL, 3);
		husk.invulnerableTime = 0;
		husk.hurtServer(ctx.getLevel(), ctx.getLevel().damageSources().playerAttack(full), 10.0f);
		ctx.assertTrue(full.getHealth() == before, "nothing with three pieces");
		full.discard();
		husk.discard();
		ctx.setBlock(3, 1, 3, ModBlocks.LEECH_CRYSTAL);
		ctx.runAfterDelay(DungeonTrapBlock.Leech.CYCLE + 10, () -> {
			ctx.assertTrue(lost(one) > 1.0f && lost(two) == 0.0f, "nothing drinks from two pieces: " + lost(two) + " of " + lost(one));
			one.discard();
			two.discard();
			ctx.succeed();
		});
	}
}
