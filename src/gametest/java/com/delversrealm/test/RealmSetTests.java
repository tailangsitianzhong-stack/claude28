package com.delversrealm.test;

import com.delversrealm.companion.CompanionEntity;
import com.delversrealm.companion.CompanionJob;
import com.delversrealm.item.ArmorEffects;
import com.delversrealm.item.ArmorSet;
import com.delversrealm.item.ModItems;
import com.delversrealm.item.Technique;
import com.delversrealm.item.Techniques;
import com.delversrealm.item.WeaponSwings;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.equipment.ArmorType;

/** Phase 12: the armour that goes with the weapons of the realms. */
public class RealmSetTests {
	private static final String APART = "delversrealm-test:apart";

	private static void wear(LivingEntity entity, ArmorSet set, int pieces) {
		int n = 0;
		for (ArmorType piece : set.pieces()) {
			entity.setItemSlot(piece.getSlot(), n++ < pieces ? new ItemStack(set.get(piece)) : ItemStack.EMPTY);
		}
	}

	private static ServerPlayer wearer(GameTestHelper ctx, int x, int z, ArmorSet set, int pieces) {
		ServerPlayer player = PerkTests.owner(ctx);
		place(ctx, player, x, z);
		wear(player, set, pieces);
		return player;
	}

	private static void place(GameTestHelper ctx, ServerPlayer player, int x, int z) {
		BlockPos at = ctx.absolutePos(new BlockPos(x, 1, z));
		player.snapTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0.0f, 0.0f);
	}

	/** What the target loses by a blow of the player's own of that strength. */
	private static float deals(ServerPlayer player, Mob target, float amount) {
		target.setHealth(target.getMaxHealth());
		target.invulnerableTime = 0;
		target.hurtServer(player.level(), player.level().damageSources().playerAttack(player), amount);
		return target.getMaxHealth() - target.getHealth();
	}

	/** What somebody at full health loses by magic, which no armour softens. */
	private static float magic(LivingEntity entity) {
		entity.setHealth(entity.getMaxHealth());
		entity.invulnerableTime = 0;
		entity.hurtServer((net.minecraft.server.level.ServerLevel) entity.level(), entity.level().damageSources().magic(), 10.0f);
		return entity.getMaxHealth() - entity.getHealth();
	}

	private static boolean near(double a, double b) {
		return Math.abs(a - b) < 0.05;
	}

	/** It kills, and companions of other tests nearby would learn from that: with a batch of its own. */
	@GameTest(maxTicks = 140, environment = "delversrealm-test:kills")
	public void theSandKingStrikesFromBehindAndIsLostSightOf(GameTestHelper ctx) {
		EquipmentTests.floor(ctx);
		ServerPlayer one = wearer(ctx, 6, 1, ArmorSet.SAND_KING, 1);
		ServerPlayer player = wearer(ctx, 3, 2, ArmorSet.SAND_KING, 4);
		double speed = one.getAttributeValue(Attributes.MOVEMENT_SPEED);
		Mob husk = PerkTests.husk(ctx, 3, 3, 100);
		Mob other = PerkTests.husk(ctx, 5, 5, 100);
		husk.setYRot(0.0f);
		husk.setYBodyRot(0.0f);
		one.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 100));
		player.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 100));
		ctx.assertTrue(one.hasEffect(MobEffects.SLOWNESS) && !player.hasEffect(MobEffects.SLOWNESS), "nothing slows two pieces");
		float behind = deals(player, husk, 10.0f);
		place(ctx, player, 3, 4);
		float before = deals(player, husk, 10.0f);
		ctx.assertTrue(behind > before * 1.2f, "harder from behind: " + behind + " and " + before);
		ctx.runAfterDelay(5, () -> {
			one.removeAllEffects();
			ctx.assertTrue(near(player.getAttributeValue(Attributes.MOVEMENT_SPEED), speed * (1.0 + ArmorEffects.SAND_SWIFT)), "faster");
			other.setTarget(player);
			ctx.assertTrue(other.getTarget() == player, "seen");
			husk.setHealth(1.0f);
			husk.invulnerableTime = 0;
			husk.hurtServer(ctx.getLevel(), ctx.getLevel().damageSources().playerAttack(player), 20.0f);
			ctx.assertTrue(!husk.isAlive() && other.getTarget() == null, "lost after a kill");
			other.setTarget(player);
			ctx.assertTrue(other.getTarget() == null, "and no new aim");
		});
		ctx.runAfterDelay(10 + ArmorEffects.HIDDEN, () -> {
			other.setTarget(player);
			ctx.assertTrue(other.getTarget() == player, "seen again");
			one.discard();
			player.discard();
			ctx.succeed();
		});
	}

	@GameTest(maxTicks = 60, environment = APART)
	public void theMistNeverFallsAndStrikesTheFar(GameTestHelper ctx) {
		EquipmentTests.floor(ctx);
		ServerPlayer one = wearer(ctx, 6, 1, ArmorSet.MIST, 1);
		ServerPlayer two = wearer(ctx, 1, 6, ArmorSet.MIST, 2);
		for (ServerPlayer player : new ServerPlayer[] {one, two}) {
			player.setHealth(player.getMaxHealth());
			player.invulnerableTime = 0;
			player.hurtServer(ctx.getLevel(), ctx.getLevel().damageSources().fall(), 8.0f);
		}
		ctx.assertTrue(one.getHealth() < one.getMaxHealth() && two.getHealth() == two.getMaxHealth(), "no fall harms two pieces");

		ServerPlayer player = wearer(ctx, 0, 0, ArmorSet.MIST, 4);
		Mob close = PerkTests.husk(ctx, 1, 1, 100);
		Mob far = PerkTests.husk(ctx, 7, 7, 100);
		float near = deals(player, close, 10.0f);
		float farther = deals(player, far, 10.0f);
		ctx.assertTrue(farther > near * 1.2f, "harder from afar: " + farther + " and " + near);
		player.invulnerableTime = 0;
		player.hurtServer(ctx.getLevel(), ctx.getLevel().damageSources().mobAttack(close), 4.0f);
		ctx.assertTrue(close.hasEffect(MobEffects.SLOWNESS) && !far.hasEffect(MobEffects.SLOWNESS), "the mist slows those near");
		close.removeEffect(MobEffects.SLOWNESS);
		player.invulnerableTime = 0;
		player.hurtServer(ctx.getLevel(), ctx.getLevel().damageSources().mobAttack(close), 4.0f);
		ctx.assertTrue(!close.hasEffect(MobEffects.SLOWNESS), "not again so soon");
		List.of(one, two, player).forEach(LivingEntity::discard);
		ctx.succeed();
	}

	@GameTest(maxTicks = 80, environment = APART)
	public void theWitheredKingGrowsWithHisFoes(GameTestHelper ctx) {
		EquipmentTests.floor(ctx);
		ServerPlayer player = wearer(ctx, 3, 3, ArmorSet.WITHERED_KING, 4);
		double attack = player.getAttributeValue(Attributes.ATTACK_DAMAGE);
		CompanionEntity companion = PerkTests.companion(ctx, player, CompanionJob.WARRIOR, 1, 1, 1);
		double health = companion.getMaxHealth();
		wear(companion, ArmorSet.WITHERED_KING, 4);
		List<Mob> husks = new ArrayList<>();
		ctx.runAfterDelay(10, () -> {
			ctx.assertTrue(player.getMaxHealth() == 28.0f, "four hearts more: " + player.getMaxHealth());
			ctx.assertTrue(companion.getMaxHealth() == health, "none for a companion");
			ctx.assertTrue(near(player.getAttributeValue(Attributes.ATTACK_DAMAGE), attack) && near(magic(player), 10.0), "nothing without foes");
			husks.add(PerkTests.husk(ctx, 4, 3, 20));
			husks.add(PerkTests.husk(ctx, 3, 4, 20));
		});
		ctx.runAfterDelay(20, () -> {
			ctx.assertTrue(near(player.getAttributeValue(Attributes.ATTACK_DAMAGE), attack * 1.2), "two foes strike: " + player.getAttributeValue(Attributes.ATTACK_DAMAGE));
			float taken = magic(player);
			ctx.assertTrue(near(taken, 10.0 * (1.0 - 2 * ArmorEffects.KING_GUARD)), "two foes guard: " + taken);
			for (int x = 2; x <= 6; x++) {
				husks.add(PerkTests.husk(ctx, x, 2, 20));
			}
		});
		ctx.runAfterDelay(30, () -> {
			ctx.assertTrue(near(player.getAttributeValue(Attributes.ATTACK_DAMAGE), attack * 1.5), "five at most: " + player.getAttributeValue(Attributes.ATTACK_DAMAGE));
			husks.forEach(LivingEntity::discard);
			wear(player, ArmorSet.WITHERED_KING, 1);
		});
		ctx.runAfterDelay(40, () -> {
			ctx.assertTrue(player.getMaxHealth() == 20.0f && player.getHealth() <= 20.0f, "gone with the pieces: " + player.getHealth());
			ctx.assertTrue(near(player.getAttributeValue(Attributes.ATTACK_DAMAGE), attack), "and the strength");
			player.discard();
			ctx.succeed();
		});
	}

	@GameTest(maxTicks = 100, environment = APART)
	public void theSoulfireTendsItsOwn(GameTestHelper ctx) {
		EquipmentTests.floor(ctx);
		ServerPlayer player = wearer(ctx, 3, 3, ArmorSet.SOULFIRE, 4);
		ServerPlayer friend = wearer(ctx, 5, 3, ArmorSet.SOULFIRE, 2);
		for (var effect : List.of(MobEffects.POISON, MobEffects.WITHER, MobEffects.WEAKNESS)) {
			friend.addEffect(new MobEffectInstance(effect, 100));
			ctx.assertTrue(!friend.hasEffect(effect), "two pieces keep off " + effect.getRegisteredName());
		}
		CompanionEntity companion = PerkTests.companion(ctx, player, CompanionJob.WARRIOR, 1, 1, 3);
		ctx.assertTrue(near(magic(friend), 7.0), "the others take less: " + magic(friend));
		ctx.assertTrue(near(magic(companion), 7.0), "companions too: " + magic(companion));
		ctx.assertTrue(near(magic(player), 10.0), "not the wearer");
		companion.setHealth(5.0f);
		player.setHealth(5.0f);
		friend.setHealth(5.0f);
		ctx.runAfterDelay(ArmorEffects.SOUL_EVERY + 5, () -> {
			ctx.assertTrue(player.getHealth() >= 7.0f && friend.getHealth() >= 7.0f && companion.getHealth() >= 7.0f,
					"healed: " + player.getHealth() + ", " + friend.getHealth() + ", " + companion.getHealth());
			wear(player, ArmorSet.SOULFIRE, 3);
			ctx.assertTrue(near(magic(friend), 10.0), "nothing with three pieces");
			player.discard();
			friend.discard();
			ctx.succeed();
		});
	}

	@GameTest(maxTicks = 40)
	public void theSetOfAWeaponShortensItsWaits(GameTestHelper ctx) {
		EquipmentTests.floor(ctx);
		waits(ctx, ArmorSet.SAND_KING, ModItems.SAND_KING_TWINBLADES, Technique.FRENZY, true);
		waits(ctx, ArmorSet.MIST, ModItems.MIST_LONGBOW, Technique.BACKSTEP, true);
		waits(ctx, ArmorSet.WITHERED_KING, ModItems.WITHERED_KING_AXE, Technique.ROOT_BIND, true);
		waits(ctx, ArmorSet.SOULFIRE, ModItems.SOULFIRE_STAFF, Technique.HEAL, true);
		waits(ctx, ArmorSet.MIST, ModItems.SOULFIRE_STAFF, Technique.HEAL, false);
		ctx.succeed();
	}

	private static void waits(GameTestHelper ctx, ArmorSet set, Item weapon, Technique technique, boolean matched) {
		ServerPlayer player = wearer(ctx, 3, 3, set, 4);
		player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(weapon));
		ctx.assertTrue(Techniques.press(player, technique.key), "starts: " + technique);
		int wait = matched ? Math.round(technique.cooldown * ArmorEffects.MATCHED_WAIT) : technique.cooldown;
		for (int i = 0; i < wait - 2; i++) {
			player.getCooldowns().tick();
		}
		ctx.assertTrue(technique.waiting(player, 0.0f) > 0.0f, "still waits: " + technique);
		for (int i = 0; i < 3; i++) {
			player.getCooldowns().tick();
		}
		ctx.assertTrue(technique.waiting(player, 0.0f) <= 0.0f, "ready after " + wait + ": " + technique + " " + technique.waiting(player, 0.0f));
		player.discard();
	}
}
