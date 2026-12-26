package com.delversrealm.companion;

import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.item.enchantment.Enchantments;

/** What the effects of {@link CompanionPerk} do. Everything here runs on the server. */
public final class CompanionPerks {
	/** Taunt: how often, and how far it is heard. */
	public static final int TAUNT_INTERVAL = 60;
	public static final double TAUNT_RANGE = 8.0;
	/** Sweep: share of her damage that the others around the target take. */
	public static final float SWEEP_SHARE = 0.5f;
	/** Unyielding: at or below this share of her health only this share of the damage gets through. */
	public static final float UNYIELDING_BELOW = 0.3f;
	public static final float UNYIELDING_DAMAGE = 0.5f;
	/** The level 20 effects of warrior and priest need this long before they work again. */
	public static final int REST = 20 * 60 * 10;
	public static final double SACRIFICE_RANGE = 16.0;
	/** Share of the health the owner is left with. */
	public static final float SACRIFICE_HEALTH = 0.3f;
	/** Ticks during which nothing hurts the owner after that. */
	public static final int SACRIFICE_GRACE = 40;
	/** Vein dig: ores broken along with the first one. */
	public static final int VEIN_BLOCKS = 16;
	/** Circle: share of the healing that everybody but the most hurt gets. */
	public static final float CIRCLE_SHARE = 0.5f;
	/** Blessing: how often, and how long the extra hearts last. */
	public static final int BLESSING_INTERVAL = 20 * 30;
	public static final int BLESSING_TICKS = 20 * 15;

	private CompanionPerks() {}

	public static void init() {
		ServerLivingEntityEvents.ALLOW_DEATH.register((entity, source, amount) ->
				!(entity instanceof ServerPlayer player && sacrifice(player, source)));
	}

	// ---------------------------------------------------------------- warrior

	/** Draws monsters that are after the rest of the party to herself. Bosses do not listen. */
	static void taunt(CompanionEntity c, ServerLevel level) {
		int drawn = 0;
		for (Mob mob : level.getEntitiesOfClass(Mob.class, c.getBoundingBox().inflate(TAUNT_RANGE),
				m -> m instanceof Enemy && m.isAlive() && m.getMaxHealth() < CompanionExperience.BOSS_HEALTH)) {
			LivingEntity target = mob.getTarget();
			boolean afterParty = target != null && (target == c.getOwner()
					|| c.isPartyMember(target) && ((CompanionEntity) target).getJob() != CompanionJob.WARRIOR);
			if (!afterParty || !mob.canAttack(c) || !mob.hasLineOfSight(c)) {
				continue;
			}
			mob.setTarget(c);
			if (mob.getBrain().hasMemoryValue(MemoryModuleType.ATTACK_TARGET)) {
				mob.getBrain().setMemory(MemoryModuleType.ATTACK_TARGET, c);
			}
			level.sendParticles(ParticleTypes.ANGRY_VILLAGER, mob.getX(), mob.getEyeY() + 0.4, mob.getZ(), 1, 0.0, 0.0, 0.0, 0.0);
			drawn++;
		}
		if (drawn > 0) {
			c.playSound(SoundEvents.SHIELD_BLOCK.value(), 0.7f, 0.8f);
		}
	}

	/** The blow that hit {@code target} goes on into the monsters around it. */
	static void sweep(CompanionEntity c, ServerLevel level, LivingEntity target) {
		float damage = (float) c.getJob().attack(c.getCompanionLevel()) * SWEEP_SHARE;
		boolean any = false;
		for (LivingEntity other : level.getEntitiesOfClass(LivingEntity.class, target.getBoundingBox().inflate(1.5, 0.5, 1.5),
				e -> e instanceof Enemy && e != target && e.isAlive() && c.wantsToAttack(e, c.getOwner()))) {
			any |= other.hurtServer(level, level.damageSources().mobAttack(c), damage);
		}
		if (any) {
			level.sendParticles(ParticleTypes.SWEEP_ATTACK, target.getX(), target.getY(0.5), target.getZ(), 1, 0.0, 0.0, 0.0, 0.0);
			c.playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 0.8f, 1.0f);
		}
	}

	/** What is left of {@code damage} for a warrior who does not give in. */
	static float toughen(CompanionEntity c, DamageSource source, float damage) {
		if (!c.has(CompanionPerk.UNYIELDING) || c.getHealth() > c.getMaxHealth() * UNYIELDING_BELOW
				|| source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
			return damage;
		}
		return damage * UNYIELDING_DAMAGE;
	}

	/** A warrior nearby takes the blow that would have killed her owner. Totems the owner holds go first. */
	private static boolean sacrifice(ServerPlayer owner, DamageSource source) {
		if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
			return false;
		}
		for (InteractionHand hand : InteractionHand.values()) {
			if (owner.getItemInHand(hand).has(DataComponents.DEATH_PROTECTION)) {
				return false;
			}
		}
		ServerLevel level = owner.level();
		for (CompanionEntity c : level.getEntitiesOfClass(CompanionEntity.class, owner.getBoundingBox().inflate(SACRIFICE_RANGE),
				w -> w.isAlive() && w.isOwnedBy(owner) && w.has(CompanionPerk.SACRIFICE) && w.perkRestSeconds() == 0)) {
			c.restPerk(REST);
			c.setHealth(1.0f);
			owner.setHealth(Math.max(1.0f, owner.getMaxHealth() * SACRIFICE_HEALTH));
			owner.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, SACRIFICE_GRACE, 4, false, false, true));
			level.playSound(null, owner.blockPosition(), SoundEvents.TOTEM_USE, SoundSource.PLAYERS, 0.8f, 0.9f);
			level.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, owner.getX(), owner.getY() + 1.0, owner.getZ(), 40, 0.4, 0.6, 0.4, 0.3);
			level.sendParticles(ParticleTypes.DAMAGE_INDICATOR, c.getX(), c.getY() + 0.8, c.getZ(), 8, 0.3, 0.3, 0.3, 0.1);
			owner.sendSystemMessage(Component.translatable("perk.delversrealm.sacrifice.used", c.getDisplayName()).withStyle(ChatFormatting.GOLD));
			return true;
		}
		return false;
	}

	// ---------------------------------------------------------------- miner

	/** The pickaxe that decides what an ore yields. */
	public static ItemStack harvestTool(CompanionEntity c, ServerLevel level) {
		ItemStack tool = c.tool().copy();
		if (c.has(CompanionPerk.FORTUNE)) {
			tool.enchant(level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.FORTUNE), 1);
		}
		return tool;
	}

	/** {@code drop} as a furnace would give it back, or as it was if nothing comes of heating it. */
	public static List<ItemStack> smelt(CompanionEntity c, ServerLevel level, ItemStack drop) {
		if (!c.has(CompanionPerk.SMELTING) || drop.isEmpty()) {
			return List.of(drop);
		}
		SingleRecipeInput input = new SingleRecipeInput(drop);
		ItemStack result = level.recipeAccess().getRecipeFor(RecipeType.SMELTING, input, level)
				.map(recipe -> recipe.value().assemble(input)).orElse(ItemStack.EMPTY);
		if (result.isEmpty()) {
			return List.of(drop);
		}
		List<ItemStack> stacks = new ArrayList<>();
		for (int left = result.getCount() * drop.getCount(); left > 0; left -= result.getMaxStackSize()) {
			stacks.add(result.copyWithCount(Math.min(left, result.getMaxStackSize())));
		}
		return stacks;
	}

	// ---------------------------------------------------------------- priest

	/** Takes away poison, wither, weakness and hunger. */
	static boolean purify(LivingEntity entity) {
		boolean cured = entity.removeEffect(MobEffects.POISON);
		cured |= entity.removeEffect(MobEffects.WITHER);
		cured |= entity.removeEffect(MobEffects.WEAKNESS);
		cured |= entity.removeEffect(MobEffects.HUNGER);
		return cured;
	}

	static void bless(LivingEntity entity) {
		entity.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, BLESSING_TICKS, 0));
	}

	/** Brings back one knocked out companion of the party without a feather. */
	static void resurrect(CompanionEntity priest, ServerLevel level) {
		if (priest.perkRestSeconds() > 0) {
			return;
		}
		for (CompanionEntity fallen : level.getEntitiesOfClass(CompanionEntity.class, priest.getBoundingBox().inflate(CompanionEntity.HEAL_RANGE),
				c -> c.isAlive() && c.isDowned() && priest.isPartyMember(c))) {
			priest.restPerk(REST);
			fallen.revive();
			priest.showHealing(level);
			return;
		}
	}
}
