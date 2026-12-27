package com.delversrealm.client;

import com.delversrealm.DelversRealm;
import com.delversrealm.client.guide.GuideScreen;
import com.delversrealm.client.monster.ArchbishopRenderer;
import com.delversrealm.client.monster.BloodArrowRenderer;
import com.delversrealm.client.monster.ChainLatticeRenderer;
import com.delversrealm.client.monster.CrystalSpikeRenderer;
import com.delversrealm.client.monster.GaolerKingRenderer;
import com.delversrealm.client.monster.GearDiscRenderer;
import com.delversrealm.client.monster.LightEaterRenderer;
import com.delversrealm.client.monster.MonsterRenderer;
import com.delversrealm.client.monster.ThrownPartRenderer;
import com.delversrealm.client.monster.VoidBladeRenderer;
import com.delversrealm.client.monster.VoidBoulderRenderer;
import com.delversrealm.client.monster.VoidKingRenderer;
import com.delversrealm.client.monster.VoidMarkRenderer;
import com.delversrealm.client.weapon.WeaponEffects;
import com.delversrealm.client.weapon.WeaponHud;
import com.delversrealm.client.weapon.WeaponMotions;
import com.delversrealm.enemy.DungeonMonster;
import com.delversrealm.enemy.GaolEye;
import com.delversrealm.enemy.GaolerHand;
import com.delversrealm.enemy.GaolerKing;
import com.delversrealm.enemy.ModEnemies;
import com.delversrealm.enemy.VoidGiant;
import com.delversrealm.item.GuideBookItem;
import com.delversrealm.item.InfusionMenu;
import com.delversrealm.item.WeaponSwings;
import com.delversrealm.network.ToggleVeinMinePayload;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.renderer.entity.NoopRenderer;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;
import net.minecraft.world.entity.EntityType;
import org.lwjgl.glfw.GLFW;

public class DelversRealmClient implements ClientModInitializer {
	private static final KeyMapping.Category CATEGORY = KeyMapping.Category.register(DelversRealm.id("main"));
	private static final KeyMapping TOGGLE_VEIN_MINE =
			new KeyMapping("key.delversrealm.toggle_vein_mine", GLFW.GLFW_KEY_V, CATEGORY);

	/** The second skill of a weapon: the flames of the sun greatsword, the rush of the trident. */
	public static final KeyMapping WEAPON_SKILL = new KeyMapping("key.delversrealm.weapon_skill", GLFW.GLFW_KEY_R, CATEGORY);

	/** Further strokes and techniques of a weapon: whatever it does with these keys, see WeaponSwings.Style and Technique. */
	public static final KeyMapping WEAPON_SECOND = new KeyMapping("key.delversrealm.weapon_second", GLFW.GLFW_KEY_Z, CATEGORY);
	public static final KeyMapping WEAPON_THIRD = new KeyMapping("key.delversrealm.weapon_third", GLFW.GLFW_KEY_B, CATEGORY);

	private static boolean veinMineEnabled = false;

	private static <E extends DungeonMonster> void monster(EntityType<E> type, String name, float shadow, double overhang) {
		EntityRendererRegistry.register(type, context -> new MonsterRenderer<E>(context, name, shadow, overhang));
	}

	/** The models of the open realms are made larger than the game needs them. */
	private static <E extends DungeonMonster> void wildMonster(EntityType<E> type, String name, float shadow, double overhang, float size) {
		EntityRendererRegistry.register(type, context -> MonsterRenderer.<E>wild(context, name, shadow, overhang, size));
	}

	@Override
	public void onInitializeClient() {
		KeyMappingHelper.registerKeyMapping(TOGGLE_VEIN_MINE);
		KeyMappingHelper.registerKeyMapping(WEAPON_SKILL);
		KeyMappingHelper.registerKeyMapping(WEAPON_SECOND);
		KeyMappingHelper.registerKeyMapping(WEAPON_THIRD);
		monster(ModEnemies.RUIN_SOLDIER, "ruin_soldier", 0.4f, 1.0);
		monster(ModEnemies.RUIN_ARCHER, "ruin_archer", 0.35f, 1.0);
		monster(ModEnemies.RUIN_GOLEM, "ruin_golem", 0.6f, 1.0);
		monster(ModEnemies.RUIN_ACOLYTE, "ruin_acolyte", 0.4f, 1.0);
		monster(ModEnemies.RUIN_SERAPH, "ruin_seraph", 0.8f, 2.5);
		monster(ModEnemies.RUIN_KNIGHT_LORD, "ruin_knight_lord", 1.6f, 7.0);
		monster(ModEnemies.CRYSTAL_SOLDIER, "crystal_soldier", 0.4f, 1.0);
		monster(ModEnemies.CRYSTAL_ARCHER, "crystal_archer", 0.35f, 1.0);
		monster(ModEnemies.CRYSTAL_GOLEM, "crystal_golem", 0.6f, 1.0);
		monster(ModEnemies.CRYSTAL_ACOLYTE, "crystal_mausoleum_acolyte", 0.4f, 1.0);
		monster(ModEnemies.CRYSTAL_SERAPH, "crystal_mausoleum_seraph", 0.9f, 4.0);
		monster(ModEnemies.CRYSTAL_COLOSSUS, "mausoleum_crystal_golem", 1.6f, 7.0);
		monster(ModEnemies.EMBER_SOLDIER, "ember_soldier", 0.4f, 1.0);
		monster(ModEnemies.EMBER_ARCHER, "ember_archer", 0.35f, 1.0);
		monster(ModEnemies.EMBER_GOLEM, "ember_golem", 0.6f, 1.0);
		monster(ModEnemies.EMBER_ACOLYTE, "ember_acolyte", 0.4f, 1.0);
		monster(ModEnemies.EMBER_SIEGE_BEAST, "ember_siege_beast", 1.8f, 5.0);
		monster(ModEnemies.EMBER_FORGE_MASTER, "ember_forge_master", 1.6f, 7.0);
		monster(ModEnemies.OCEAN_SOLDIER, "ocean_soldier", 0.7f, 1.5);
		monster(ModEnemies.OCEAN_ARCHER, "ocean_archer", 0.5f, 1.0);
		monster(ModEnemies.OCEAN_GOLEM, "ocean_golem", 0.9f, 1.0);
		monster(ModEnemies.OCEAN_ACOLYTE, "ocean_acolyte", 0.5f, 1.0);
		monster(ModEnemies.OCEAN_SERAPH, "ocean_seraph", 0.9f, 5.0);
		monster(ModEnemies.OCEAN_LEVIATHAN, "ocean_leviathan", 1.8f, 8.0);
		monster(ModEnemies.STORM_SOLDIER, "storm_soldier", 0.4f, 1.5);
		monster(ModEnemies.STORM_ARCHER, "storm_archer", 0.4f, 1.0);
		monster(ModEnemies.STORM_GOLEM, "storm_golem", 0.8f, 2.5);
		monster(ModEnemies.STORM_ACOLYTE, "storm_acolyte", 0.45f, 1.0);
		monster(ModEnemies.STORM_SERAPH, "storm_seraph", 1.0f, 6.0);
		monster(ModEnemies.STORM_SWORDMASTER, "storm_swordmaster", 1.7f, 9.0);
		monster(ModEnemies.BLOOD_SOLDIER, "blood_soldier", 0.4f, 2.5);
		monster(ModEnemies.BLOOD_ARCHER, "blood_archer", 0.4f, 1.0);
		monster(ModEnemies.BLOOD_GOLEM, "blood_golem", 0.8f, 2.5);
		monster(ModEnemies.BLOOD_ACOLYTE, "blood_acolyte", 0.45f, 1.5);
		monster(ModEnemies.BLOOD_SERAPH, "blood_seraph", 1.0f, 8.5);
		monster(ModEnemies.BLOOD_REAPER, "blood_reaper", 1.7f, 9.5);
		wildMonster(ModEnemies.MOSS_SENTINEL, "moss_sentinel", 0.55f, 1.5, 0.8f);
		wildMonster(ModEnemies.MOSS_ARBALIST, "moss_arbalist", 0.55f, 1.0, 0.8f);
		wildMonster(ModEnemies.TOMB_WARRIOR, "tomb_warrior", 0.5f, 1.8, 0.8f);
		wildMonster(ModEnemies.SAND_ARCHER, "sand_archer", 0.4f, 1.0, 0.8f);
		wildMonster(ModEnemies.MIST_STALKER, "mist_stalker", 0.5f, 1.6, 0.8f);
		wildMonster(ModEnemies.MIST_CALLER, "mist_caller", 0.4f, 1.8, 0.8f);
		wildMonster(ModEnemies.RUIN_COLOSSUS, "ruin_colossus", 1.1f, 2.8, 0.8f);
		wildMonster(ModEnemies.ABYSS_SOLDIER, "abyss_soldier", 0.45f, 1.5, 0.75f);
		wildMonster(ModEnemies.SOULFIRE_ARCHER, "soulfire_archer", 0.4f, 1.2, 0.75f);
		wildMonster(ModEnemies.ABYSS_KNIGHT, "abyss_knight", 0.6f, 2.8, 0.8f);
		wildMonster(ModEnemies.ABYSS_PRIEST, "abyss_priest", 0.4f, 1.5, 0.75f);
		wildMonster(ModEnemies.ABYSS_ROYAL_GUARD, "abyss_royal_guard", 1.1f, 4.5, 0.9f);
		EntityRendererRegistry.register(ModEnemies.ABYSS_KING, context -> new MonsterRenderer<>(context, "abyss_king", 1.7f, 9.0, 0.9f));
		wildMonster(ModEnemies.ASH_REVENANT, "ash_revenant", 0.7f, 2.5, 0.65f);
		wildMonster(ModEnemies.WITHERED_WALKER, "withered_walker", 0.8f, 2.5, 0.8f);
		wildMonster(ModEnemies.MIRE_CRAWLER, "mire_crawler", 0.9f, 2.5, 0.65f);
		wildMonster(ModEnemies.PISTON_BRUTE, "piston_brute", 0.8f, 4.5, 1.0f);
		wildMonster(ModEnemies.COFFIN_GUARD, "coffin_guard", 0.8f, 2.0, 1.0f);
		wildMonster(ModEnemies.RESIN_HULK, "resin_hulk", 0.8f, 2.5, 1.0f);
		wildMonster(ModEnemies.GEAR_FOOTMAN, "gear_footman", 0.45f, 1.5, 1.0f);
		wildMonster(ModEnemies.CLOCK_GUNNER, "clock_gunner", 0.45f, 1.2, 1.0f);
		wildMonster(ModEnemies.WINDING_MENDER, "winding_mender", 0.4f, 1.5, 1.0f);
		wildMonster(ModEnemies.COG_MOTH, "cog_moth", 0.35f, 1.0, 1.0f);
		wildMonster(ModEnemies.BELL_WARDEN, "bell_warden", 0.9f, 3.0, 1.0f);
		wildMonster(ModEnemies.CLOCKWORK_REGENT, "clockwork_regent", 1.3f, 9.0, 1.0f);
		wildMonster(ModEnemies.TOMB_BLADE, "tomb_blade", 0.45f, 1.5, 1.0f);
		wildMonster(ModEnemies.SPEAR_WARDEN, "spear_warden", 0.45f, 1.5, 1.0f);
		wildMonster(ModEnemies.WRAP_PRIEST, "wrap_priest", 0.4f, 1.5, 1.0f);
		wildMonster(ModEnemies.TOMB_SCARAB, "tomb_scarab", 0.5f, 1.0, 1.0f);
		wildMonster(ModEnemies.JACKAL_EXECUTIONER, "jackal_executioner", 0.9f, 3.5, 1.0f);
		wildMonster(ModEnemies.TRIAL_PHARAOH, "trial_pharaoh", 1.4f, 9.0, 1.0f);
		EntityRendererRegistry.register(ModEnemies.SPEAR_SHOT, context -> new ThrownPartRenderer<>(context, "spear_warden", "spear", 1.0f, 0.21f, 0.0f, 0.0f));
		EntityRendererRegistry.register(ModEnemies.HURLED_AXE, context -> new ThrownPartRenderer<>(context, "jackal_executioner", "axe", 0.7f, 1.22f, 0.11f, 40.0f));
		wildMonster(ModEnemies.MIST_DANCER, "mist_dancer", 0.45f, 2.0, 1.0f);
		wildMonster(ModEnemies.LAMP_ARCHER, "lamp_archer", 0.45f, 1.5, 1.0f);
		wildMonster(ModEnemies.RESIN_WEAVER, "resin_weaver", 0.45f, 2.0, 1.0f);
		wildMonster(ModEnemies.STRAYFIRE, "strayfire", 0.3f, 1.0, 1.0f);
		wildMonster(ModEnemies.ANTLER_KEEPER, "antler_keeper", 0.9f, 3.0, 1.0f);
		wildMonster(ModEnemies.MIST_SOVEREIGN, "mist_sovereign", 1.2f, 9.0, 1.0f);
		wildMonster(ModEnemies.MIST_MIRAGE, "mist_sovereign", 1.2f, 4.0, 1.0f);
		EntityRendererRegistry.register(ModEnemies.GAOLER_KING, GaolerKingRenderer::new);
		EntityRendererRegistry.register(ModEnemies.GAOLER_HAND_RIGHT, context -> MonsterRenderer.<GaolerHand>wild(context, "gaoler_hand_right", 0.0f, 10.0, GaolerKing.GIANT).from(GaolerHand.AHEAD, 0.0));
		EntityRendererRegistry.register(ModEnemies.GAOLER_HAND_LEFT, context -> MonsterRenderer.<GaolerHand>wild(context, "gaoler_hand_left", 0.0f, 10.0, GaolerKing.GIANT).from(GaolerHand.AHEAD, 0.0));
		wildMonster(ModEnemies.GAOL_WARDER, "gaol_warder", 0.45f, 1.0, 1.0f);
		wildMonster(ModEnemies.GAOL_ARBALIST, "gaol_arbalist", 0.45f, 1.0, 1.0f);
		wildMonster(ModEnemies.GAOL_CHAPLAIN, "gaol_chaplain", 0.45f, 1.0, 1.0f);
		wildMonster(ModEnemies.GAOL_BRUTE, "gaol_brute", 0.8f, 3.0, 1.0f);
		wildMonster(ModEnemies.GAOL_CAPTAIN, "gaol_captain", 1.0f, 4.0, 1.0f);
		wildMonster(ModEnemies.GLASS_TEMPLAR, "glass_templar", 0.45f, 1.0, 1.0f);
		wildMonster(ModEnemies.PRISM_CANTOR, "prism_cantor", 0.45f, 1.0, 1.0f);
		wildMonster(ModEnemies.CANDLE_DEACON, "candle_deacon", 0.45f, 1.0, 1.0f);
		wildMonster(ModEnemies.ROSE_COLOSSUS, "rose_colossus", 0.8f, 3.0, 1.0f);
		wildMonster(ModEnemies.CENSER_CANON, "censer_canon", 1.0f, 4.0, 1.0f);
		wildMonster(ModEnemies.MASKED_DUELIST, "masked_duelist", 0.4f, 1.5, 1.0f);
		wildMonster(ModEnemies.SILHOUETTE_ARCHER, "silhouette_archer", 0.4f, 1.0, 1.0f);
		wildMonster(ModEnemies.DIRGE_FIDDLER, "dirge_fiddler", 0.45f, 1.0, 1.0f);
		wildMonster(ModEnemies.FALLEN_CHANDELIER, "fallen_chandelier", 0.9f, 3.0, 1.0f);
		wildMonster(ModEnemies.MIRROR_MARCHIONESS, "mirror_marchioness", 1.0f, 4.0, 1.0f);
		EntityRendererRegistry.register(ModEnemies.PRISM_SHARD, context -> new ThrownPartRenderer<>(context, "prism_cantor", "shard_1", 1.0f, 0.0f, 0.0f, 0.0f));
		EntityRendererRegistry.register(ModEnemies.MIRROR_SHARD, context -> new ThrownPartRenderer<>(context, "mirror_marchioness", "glass", 0.45f, 0.0f, 0.0f, 25.0f));
		EntityRendererRegistry.register(ModEnemies.GAOL_EYE, context -> MonsterRenderer.<GaolEye>wild(context, "gaol_eye", 0.0f, 40.0, GaolEye.SCALE).from(0.0, ModEnemies.GAOL_EYE.getHeight() / 2.0));
		EntityRendererRegistry.register(ModEnemies.JUDGMENT_ARCHBISHOP, ArchbishopRenderer::new);
		EntityRendererRegistry.register(ModEnemies.JUDGMENT, JudgmentRenderer::new);
		EntityRendererRegistry.register(ModEnemies.LIGHT_PILLAR, LightPillarRenderer::new);
		EntityRendererRegistry.register(ModEnemies.CHAIN_LATTICE, ChainLatticeRenderer::new);
		EntityRendererRegistry.register(ModEnemies.SHADOW_HAND, ShadowHandRenderer::new);
		EntityRendererRegistry.register(ModEnemies.LIGHT_EATER, LightEaterRenderer::new);
		wildMonster(ModEnemies.SHADE_THRALL, "shade_thrall", 0.3f, 1.5, 1.0f);
		EntityRendererRegistry.register(ModEnemies.HOLY_BRAZIER, context -> new FirePlaceRenderer(context, "holy_brazier"));
		EntityRendererRegistry.register(ModEnemies.LIGHT_STAND, context -> new FirePlaceRenderer(context, "light_stand"));
		EntityRendererRegistry.register(ModEnemies.HOLY_FLAME, HolyFlameRenderer::new);
		EntityRendererRegistry.register(ModEnemies.LAMP_ORB, context -> new ThrownPartRenderer<>(context, "mist_sovereign", "orb_1", 1.0f, -0.25f, 0.0f, ThrownPartRenderer.UPRIGHT));
		EntityRendererRegistry.register(ModEnemies.SPIRIT_LANTERN, SpiritLanternRenderer::new);
		EntityRendererRegistry.register(ModEnemies.RIDDLE_PROP, RiddlePropRenderer::new);
		EntityRendererRegistry.register(ModEnemies.SEALED_GATE, SealedGateRenderer::new);
		EntityRendererRegistry.register(ModEnemies.VOID_GIANT, context -> new VoidKingRenderer<>(context, "pit_", VoidGiant.PIT_FLOOR));
		EntityRendererRegistry.register(ModEnemies.VOID_TITAN, context -> new VoidKingRenderer<>(context, "", 0.0));
		EntityRendererRegistry.register(ModEnemies.VOID_LORD, context -> new VoidBladeRenderer<>(context));
		EntityRendererRegistry.register(ModEnemies.VOID_SHADE, context -> new VoidBladeRenderer<>(context));
		EntityRendererRegistry.register(ModEnemies.VOID_PALM, NoopRenderer::new);
		EntityRendererRegistry.register(ModEnemies.VOID_CANNON, context -> new ClockCannonRenderer(context, "void_cannon"));
		EntityRendererRegistry.register(ModEnemies.VOID_SHELL, VoidShellRenderer::new);
		EntityRendererRegistry.register(ModEnemies.VOID_FACE, NoopRenderer::new);
		EntityRendererRegistry.register(ModEnemies.VOID_HAND, NoopRenderer::new);
		EntityRendererRegistry.register(ModEnemies.VOID_BOULDER, VoidBoulderRenderer::new);
		EntityRendererRegistry.register(ModEnemies.VOID_MARK, VoidMarkRenderer::new);
		EntityRendererRegistry.register(ModEnemies.GEAR_DISC, GearDiscRenderer::new);
		EntityRendererRegistry.register(ModEnemies.CLOCK_CANNON, context -> new ClockCannonRenderer(context, "clock_cannon"));
		EntityRendererRegistry.register(ModEnemies.TIME_CORE, TimeCoreRenderer::new);
		EntityRendererRegistry.register(ModEnemies.CANNON_BALL, CannonBallRenderer::new);
		EntityRendererRegistry.register(ModEnemies.MIST_ORB, context -> new ThrownItemRenderer<>(context, 1.4f, true));
		EntityRendererRegistry.register(ModEnemies.SOUL_ORB, context -> new ThrownItemRenderer<>(context, 1.1f, true));
		EntityRendererRegistry.register(ModEnemies.GUN_BALL, context -> new ThrownItemRenderer<>(context, 0.9f, false));
		EntityRendererRegistry.register(ModEnemies.COURSE_DEVICE, CourseDeviceRenderer::new);
		EntityRendererRegistry.register(ModEnemies.WAYPOINT_STELE, WaypointSteleRenderer::new);
		EntityRendererRegistry.register(ModEnemies.CRYSTAL_SPIKE, CrystalSpikeRenderer::new);
		EntityRendererRegistry.register(ModEnemies.BLOOD_ARROW, BloodArrowRenderer::new);
		EntityRendererRegistry.register(ModEnemies.WATER_BOLT, context -> new ThrownItemRenderer<>(context, 1.2f, true));
		EntityRendererRegistry.register(ModEnemies.EMBER_SHELL, context -> new ThrownItemRenderer<>(context, 1.8f, true));
		MenuScreens.register(InfusionMenu.SUN, InfusionScreen::new);
		MenuScreens.register(InfusionMenu.ABYSS, InfusionScreen::new);
		InfusionAltarRenderer.init();
		RealmArmorRenderer.init();
		ArmorTooltip.init();
		DarkHall.init();
		SkyView.init(); // before everything else that is done with the attack key
		ScreenShake.init();
		CannonControl.init(); // before the weapons: whoever sits on a cannon does not swing one
		WeaponMotions.init();
		WeaponEffects.init();
		WeaponHud.init();
		GuideBookItem.open = () -> Minecraft.getInstance().setScreen(new GuideScreen());

		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			while (TOGGLE_VEIN_MINE.consumeClick()) {
				if (client.player == null || !ClientPlayNetworking.canSend(ToggleVeinMinePayload.TYPE)) {
					continue;
				}
				veinMineEnabled = !veinMineEnabled;
				ClientPlayNetworking.send(new ToggleVeinMinePayload(veinMineEnabled));
			}
			while (WEAPON_SKILL.consumeClick()) {
				WeaponHud.skill(client);
			}
			WeaponMotions.stroke(client, WEAPON_SECOND, WeaponSwings.SECOND);
			WeaponMotions.stroke(client, WEAPON_THIRD, WeaponSwings.THIRD);
		});

		// The server forgets the toggle on disconnect, so start from "off" on every join.
		ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> veinMineEnabled = false);
	}
}
