package com.currentdps;

import com.currentdps.data.EquipmentDatabase;
import com.currentdps.data.EquipmentDefinition;
import com.currentdps.data.MonsterDatabase;
import com.currentdps.data.MonsterStats;
import com.currentdps.data.SpellDefinition;
import com.currentdps.dps.DpsCalculator;
import com.currentdps.model.AttackType;
import com.currentdps.model.CombatStance;
import com.currentdps.model.CombatStyleOption;
import com.currentdps.model.DefenceReductions;
import com.currentdps.model.DpsResult;
import com.currentdps.model.EquipmentCategory;
import com.currentdps.model.EquippedItem;
import com.currentdps.model.OffensivePrayer;
import com.currentdps.model.PlayerState;
import com.currentdps.state.LiveDefenceTracker;
import com.currentdps.state.PlayerLoadoutHelper;
import com.google.gson.Gson;
import java.util.Collections;
import java.util.List;
import net.runelite.api.EquipmentInventorySlot;
import net.runelite.client.plugins.specialcounter.SpecialWeapon;
import org.junit.Assert;
import org.junit.BeforeClass;
import org.junit.Test;

public class DpsCalculatorTest
{
	private static MonsterDatabase monsterDb;
	private static EquipmentDatabase equipmentDb;
	private static DpsCalculator calculator;

	@BeforeClass
	public static void setUpClass()
	{
		Gson gson = new Gson();
		monsterDb = new MonsterDatabase(gson);
		monsterDb.load();
		equipmentDb = new EquipmentDatabase(gson);
		equipmentDb.load();
		calculator = new DpsCalculator();
	}

	@Test
	public void testWikiReferenceBasicMeleeRangedMagicRolls()
	{
		MonsterStats abyssalDemon = monsterDb.findMonster(415, "Abyssal demon", 124);
		Assert.assertNotNull(abyssalDemon);

		// 1. Melee: Abyssal whip (4151) on Flick (Accurate) - matches weirdgloop/osrs-dps-calc BasicRolls.test.ts
		PlayerState whipLvl1 = buildSingleWeaponPlayer(4151, 1, new CombatStyleOption("Flick", AttackType.SLASH, CombatStance.ACCURATE));
		DpsResult rWhip1 = calculator.calculate(whipLvl1, abyssalDemon, "Abyssal demon", 415, 124, 1, true, false);
		Assert.assertEquals(1752, rWhip1.getMaxAttackRoll());
		Assert.assertEquals(2, rWhip1.getMaxHit());

		PlayerState whipLvl99 = buildSingleWeaponPlayer(4151, 99, new CombatStyleOption("Flick", AttackType.SLASH, CombatStance.ACCURATE));
		DpsResult rWhip99 = calculator.calculate(whipLvl99, abyssalDemon, "Abyssal demon", 415, 124, 1, true, false);
		Assert.assertEquals(16060, rWhip99.getMaxAttackRoll());
		Assert.assertEquals(24, rWhip99.getMaxHit());
		Assert.assertTrue(rWhip99.getDps() > 3.0);

		// 2. Ranged: Bow of Faerdhinen (c) (25867) on Accurate - matches BasicRolls.test.ts (2304, 3, 21120, 29)
		PlayerState bowfaLvl1 = buildSingleWeaponPlayer(25867, 1, new CombatStyleOption("Accurate", AttackType.RANGED, CombatStance.ACCURATE));
		DpsResult rBowfa1 = calculator.calculate(bowfaLvl1, abyssalDemon, "Abyssal demon", 415, 124, 1, true, false);
		Assert.assertEquals(2304, rBowfa1.getMaxAttackRoll());
		Assert.assertEquals(3, rBowfa1.getMaxHit());

		PlayerState bowfaLvl99 = buildSingleWeaponPlayer(25867, 99, new CombatStyleOption("Accurate", AttackType.RANGED, CombatStance.ACCURATE));
		DpsResult rBowfa99 = calculator.calculate(bowfaLvl99, abyssalDemon, "Abyssal demon", 415, 124, 1, true, false);
		Assert.assertEquals(21120, rBowfa99.getMaxAttackRoll());
		Assert.assertEquals(29, rBowfa99.getMaxHit());

		// 3. Magic: Trident of the seas (full) (11905) on Accurate - matches BasicRolls.test.ts (948, 1, 8690, 28)
		PlayerState tridentLvl1 = buildSingleWeaponPlayer(11905, 1, new CombatStyleOption("Accurate", AttackType.MAGIC, CombatStance.ACCURATE));
		DpsResult rTrident1 = calculator.calculate(tridentLvl1, abyssalDemon, "Abyssal demon", 415, 124, 1, true, false);
		Assert.assertEquals(948, rTrident1.getMaxAttackRoll());
		Assert.assertEquals(1, rTrident1.getMaxHit());

		PlayerState tridentLvl99 = buildSingleWeaponPlayer(11905, 99, new CombatStyleOption("Accurate", AttackType.MAGIC, CombatStance.ACCURATE));
		DpsResult rTrident99 = calculator.calculate(tridentLvl99, abyssalDemon, "Abyssal demon", 415, 124, 1, true, false);
		Assert.assertEquals(8690, rTrident99.getMaxAttackRoll());
		Assert.assertEquals(28, rTrident99.getMaxHit());
	}

	@Test
	public void testDemonbaneSlayerHelmAndTwoHandedSlotSwap()
	{
		MonsterStats abyssalDemon = monsterDb.findMonster(415, "Abyssal demon", 124);
		Assert.assertNotNull(abyssalDemon);

		// Start with Whip + Dragon defender + Slayer helmet (i)
		PlayerState base = buildSingleWeaponPlayer(4151, 99, new CombatStyleOption("Flick", AttackType.SLASH, CombatStance.ACCURATE));
		base = equipSlot(base, EquipmentInventorySlot.SHIELD, 12954); // Dragon defender
		base = equipSlot(base, EquipmentInventorySlot.HEAD, 11865);   // Slayer helmet (i)

		DpsResult offTask = calculator.calculate(base, abyssalDemon, "Abyssal demon", 415, 124, 1, true, false);
		DpsResult onTask = calculator.calculate(base, abyssalDemon, "Abyssal demon", 415, 124, 1, true, true);
		Assert.assertTrue("Slayer helm (i) must increase DPS on task", onTask.getDps() > offTask.getDps());
		Assert.assertTrue("Slayer helm (i) must increase Max Hit on task", onTask.getMaxHit() > offTask.getMaxHit());

		// Equip standard melee strength gear so Emberlight's +70% multiplier scales off gear strength (Emberlight itself only has +13 base str)
		PlayerState gearedWhip = equipSlot(base, EquipmentInventorySlot.CAPE, 6570);     // Fire cape
		gearedWhip = equipSlot(gearedWhip, EquipmentInventorySlot.AMULET, 19553);        // Amulet of torture
		gearedWhip = equipSlot(gearedWhip, EquipmentInventorySlot.GLOVES, 7462);         // Barrows gloves
		gearedWhip = equipSlot(gearedWhip, EquipmentInventorySlot.BODY, 11832);          // Bandos chestplate
		gearedWhip = equipSlot(gearedWhip, EquipmentInventorySlot.LEGS, 11834);          // Bandos tassets
		gearedWhip = equipSlot(gearedWhip, EquipmentInventorySlot.BOOTS, 13239);         // Primordial boots
		gearedWhip = equipSlot(gearedWhip, EquipmentInventorySlot.RING, 11773);          // Berserker ring (i)

		DpsResult gearedWhipDps = calculator.calculate(gearedWhip, abyssalDemon, "Abyssal demon", 415, 124, 1, true, true);

		// Swap Whip -> Emberlight (29589) and verify Demonbane boost beats geared Whip
		PlayerState emberlightState = equipSlot(gearedWhip, EquipmentInventorySlot.WEAPON, 29589);
		DpsResult emberlightDps = calculator.calculate(emberlightState, abyssalDemon, "Abyssal demon", 415, 124, 1, true, true);
		Assert.assertTrue(
			"Emberlight Demonbane with strength gear must beat Whip on Abyssal demon (" + emberlightDps.getDps() + " vs " + gearedWhipDps.getDps() + ")",
			emberlightDps.getDps() > gearedWhipDps.getDps() * 1.15
		);

		// Swap Weapon -> 2H Bow of Faerdhinen (c) (25867): must automatically unequip Dragon defender!
		PlayerState bowfaState = equipSlot(emberlightState, EquipmentInventorySlot.WEAPON, 25867);
		Assert.assertNull("Equipping a 2H weapon must clear the SHIELD slot", bowfaState.getItem(EquipmentInventorySlot.SHIELD));
		Assert.assertEquals(EquipmentCategory.BOW, bowfaState.getWeaponCategory());
		Assert.assertEquals(4, bowfaState.getEffectiveAttackSpeed()); // 5 base - 1 Rapid default
	}

	@Test
	public void testElementalWeaknessAndDatabaseSearch()
	{
		// Monster ID 15165 ("A corpse") has 50% fire weakness
		MonsterStats fireWeakTarget = monsterDb.findMonster(15165, "A corpse", 103);
		Assert.assertNotNull(fireWeakTarget);

		SpellDefinition windSurge = equipmentDb.getSpellByName("Wind Surge");
		SpellDefinition fireSurge = equipmentDb.getSpellByName("Fire Surge");
		Assert.assertNotNull(windSurge);
		Assert.assertNotNull(fireSurge);

		PlayerState staffBase = buildSingleWeaponPlayer(1387, 99, new CombatStyleOption("Spell", AttackType.MAGIC, CombatStance.AUTOCAST)); // Staff of fire
		PlayerState windSetup = PlayerLoadoutHelper.withCombatStyleAndSpell(staffBase, staffBase.getCombatStyle(), windSurge);
		PlayerState fireSetup = PlayerLoadoutHelper.withCombatStyleAndSpell(staffBase, staffBase.getCombatStyle(), fireSurge);

		DpsResult windRes = calculator.calculate(windSetup, fireWeakTarget, "A corpse", 15165, 103, 1, true, false);
		DpsResult fireRes = calculator.calculate(fireSetup, fireWeakTarget, "A corpse", 15165, 103, 1, true, false);

		// Post-Project Rebalance: Wind Surge at 99 Magic scales to base 24, while Fire Surge gets +50% (+12) -> 36!
		Assert.assertEquals(24, windRes.getMaxHit());
		Assert.assertEquals(36, fireRes.getMaxHit());
		Assert.assertTrue(fireRes.getAccuracy() > windRes.getAccuracy());

		// Verify monster & slot searches work for the sidebar picker
		List<MonsterStats> vorkathResults = monsterDb.searchMonsters("vorkath", 10);
		Assert.assertFalse(vorkathResults.isEmpty());

		List<EquipmentDefinition> weapons = equipmentDb.searchBySlot(EquipmentInventorySlot.WEAPON, "fang", 10);
		Assert.assertFalse(weapons.isEmpty());

		// Verify empty non-EnumMap (unarmed / naked character) builds cleanly without EnumMap exception
		PlayerState unarmed = PlayerLoadoutHelper.buildPlayerState(
			Collections.emptyMap(),
			99, 99, 99, 99, 99, 99, 99, 99, 99, 99, 99, 99, 99, 99,
			EquipmentCategory.UNARMED,
			PlayerLoadoutHelper.getDefaultStyleForCategory(EquipmentCategory.UNARMED),
			null, false, false, Collections.emptyList(), false, null, 0, false, true
		);
		DpsResult unarmedRes = calculator.calculate(unarmed, fireWeakTarget, "A corpse", 15165, 103, 1, true, false);
		Assert.assertEquals(11, unarmedRes.getMaxHit());
	}

	@Test
	public void testPietyAndZealOffensivePrayers()
	{
		MonsterStats tzhaarKet = monsterDb.findMonster(7679, "TzHaar-Ket", 221);
		Assert.assertNotNull(tzhaarKet);

		// Blade of saeldor (c) (24551) on Slash (Aggressive), 115/99 Atk & Str
		EquipmentDefinition saeldor = equipmentDb.getEquipment(24551);
		Assert.assertNotNull(saeldor);
		EquippedItem weapon = PlayerLoadoutHelper.fromDefinition(
			EquipmentInventorySlot.WEAPON,
			saeldor,
			24551,
			equipmentDb.getCanonicalId(24551),
			null
		);
		CombatStyleOption slashAgg = new CombatStyleOption("Slash", AttackType.SLASH, CombatStance.AGGRESSIVE);

		PlayerState noPrayer = PlayerLoadoutHelper.buildPlayerState(
			Collections.singletonMap(EquipmentInventorySlot.WEAPON, weapon),
			99, 115, 99, 115, 99, 99, 99, 99, 99, 99, 99, 99, 99, 99,
			EquipmentCategory.SLASH_SWORD, slashAgg, null, false, false,
			Collections.emptyList(), false, null, 0, false, true
		);
		PlayerState withPiety = PlayerLoadoutHelper.buildPlayerState(
			Collections.singletonMap(EquipmentInventorySlot.WEAPON, weapon),
			99, 115, 99, 115, 99, 99, 99, 99, 99, 99, 99, 99, 99, 99,
			EquipmentCategory.SLASH_SWORD, slashAgg, null, false, false,
			prayer(OffensivePrayer.PIETY), false, null, 0, false, true
		);
		PlayerState withZeal = PlayerLoadoutHelper.buildPlayerState(
			Collections.singletonMap(EquipmentInventorySlot.WEAPON, weapon),
			99, 115, 99, 115, 99, 99, 99, 99, 99, 99, 99, 99, 99, 99,
			EquipmentCategory.SLASH_SWORD, slashAgg, null, false, false,
			prayer(OffensivePrayer.ZEAL), false, null, 0, false, true
		);

		DpsResult rNone = calculator.calculate(noPrayer, tzhaarKet, "TzHaar-Ket", 7679, 221, 1, true, false);
		DpsResult rPiety = calculator.calculate(withPiety, tzhaarKet, "TzHaar-Ket", 7679, 221, 1, true, false);
		DpsResult rZeal = calculator.calculate(withZeal, tzhaarKet, "TzHaar-Ket", 7679, 221, 1, true, false);

		Assert.assertTrue("Piety must increase max hit over no prayer", rPiety.getMaxHit() > rNone.getMaxHit());
		Assert.assertTrue("Zeal must increase max hit over Piety", rZeal.getMaxHit() > rPiety.getMaxHit());
		Assert.assertTrue("Zeal must increase DPS over Piety", rZeal.getDps() > rPiety.getDps());
		Assert.assertTrue(
			"Active bonuses must include Prayer: Zeal",
			rZeal.getActiveBonuses().stream().anyMatch(b -> "Prayer: Zeal".equals(b.getSource()))
		);

		// Verify prayer mutual-exclusivity and monster attribute/defence-drain overrides
		PlayerState toggledPiety = PlayerLoadoutHelper.withToggledPrayer(withZeal, OffensivePrayer.PIETY, true);
		Assert.assertEquals(Collections.singletonList(OffensivePrayer.PIETY), toggledPiety.getActivePrayers());

		MonsterStats abyssalDemon = monsterDb.findMonster(415, "Abyssal demon", 124);
		Assert.assertTrue(abyssalDemon.hasAttribute("demon"));
		MonsterStats nonDemonOverride = abyssalDemon.withOverrides(
			Collections.singleton("demon"),
			false,
			DefenceReductions.builder().boneDagger(40).build()
		);
		Assert.assertFalse(nonDemonOverride.hasAttribute("demon"));
		Assert.assertEquals(abyssalDemon.getSkills().getDef() - 40, nonDemonOverride.getSkills().getDef());
	}

	@Test
	public void testOsrsDefenceReductionFormulas()
	{
		// 1. Multiplicative Elder Maul (35%) + DWH (30%) + flat BGS + Bone Dagger
		MonsterStats tzhaar = monsterDb.findMonster(7679, "TzHaar-Ket", 221); // Def 190, Mag 40
		Assert.assertNotNull(tzhaar);
		DefenceReductions combo = DefenceReductions.builder()
			.elderMaul(1)   // 190 - floor(190*35/100) = 190 - 66 = 124
			.dwh(1)         // 124 - floor(124*3/10) = 124 - 37 = 87
			.tonalztic(2)   // each hit drains floor(40/8) = 5 -> 87 - 10 = 77
			.boneDagger(12) // 77 - 12 = 65
			.bgs(25)        // 65 - 25 = 40
			.build();
		MonsterStats reduced = combo.apply(tzhaar);
		Assert.assertEquals(40, reduced.getSkills().getDef());

		// 2. Eye of Ayak reduces Magic Defence bonus, clamped at 0
		MonsterStats vorkath = monsterDb.findMonster(8061, "Vorkath", 732); // Magic Def +240
		Assert.assertNotNull(vorkath);
		int baseMagDef = vorkath.getDefensive().getMagic();
		Assert.assertTrue(baseMagDef > 50);
		MonsterStats ayakPartial = DefenceReductions.builder().ayak(50).build().apply(vorkath);
		Assert.assertEquals(baseMagDef - 50, ayakPartial.getDefensive().getMagic());
		MonsterStats ayakClamped = DefenceReductions.builder().ayak(999).build().apply(vorkath);
		Assert.assertEquals(0, ayakClamped.getDefensive().getMagic());

		// 3. Accursed sceptre (-15% Def & Mag) + Seercull (flat Magic level)
		MonsterStats accursed = DefenceReductions.builder().accursed(true).seercull(10).build().apply(tzhaar);
		Assert.assertEquals((190 * 17) / 20, accursed.getSkills().getDef());
		Assert.assertEquals((40 * 17) / 20 - 10, accursed.getSkills().getMagic());

		// 4. Emberlight vs Demon (15% + 1 of base Def per hit)
		MonsterStats abyssalDemon = monsterDb.findMonster(415, "Abyssal demon", 124); // Def 135, Demon
		int expectedEmberDrain = (3 * abyssalDemon.getSkills().getDef()) / 20 + 1;
		MonsterStats ember = DefenceReductions.builder().emberlight(1).build().apply(abyssalDemon);
		Assert.assertEquals(abyssalDemon.getSkills().getDef() - expectedEmberDrain, ember.getSkills().getDef());
		Assert.assertEquals(expectedEmberDrain, ember.getDrainedDef());

		// 5. LiveDefenceTracker.accumulate maps Party SpecialWeapon events cleanly
		DefenceReductions tracked = DefenceReductions.NONE;
		tracked = LiveDefenceTracker.accumulate(tracked, SpecialWeapon.ELDER_MAUL, 42);
		tracked = LiveDefenceTracker.accumulate(tracked, SpecialWeapon.BANDOS_GODSWORD, 55);
		tracked = LiveDefenceTracker.accumulate(tracked, SpecialWeapon.EYE_OF_AYAK, 30);
		Assert.assertEquals(1, tracked.getElderMaul());
		Assert.assertEquals(55, tracked.getBgs());
		Assert.assertEquals(30, tracked.getAyak());
	}

	@Test
	public void testElvargDragonAttributeSoulreaperStacksAndObligator()
	{
		// 1. Elvarg must have 'dragon' attribute patched
		MonsterStats elvarg = monsterDb.findMonster(817, "Elvarg", 83);
		Assert.assertNotNull(elvarg);
		Assert.assertTrue("Elvarg must have dragon attribute", elvarg.hasAttribute("dragon"));

		// 2. Soulreaper axe scales with live soul stacks (0 vs 3 vs 5)
		EquipmentDefinition srDef = equipmentDb.getEquipment(28338); // Soulreaper axe
		Assert.assertNotNull(srDef);
		EquippedItem srItem = PlayerLoadoutHelper.fromDefinition(EquipmentInventorySlot.WEAPON, srDef, 28338, 28338, null);
		CombatStyleOption slashAgg = new CombatStyleOption("Hack", AttackType.SLASH, CombatStance.AGGRESSIVE);
		PlayerState sr0 = PlayerLoadoutHelper.buildPlayerState(
			Collections.singletonMap(EquipmentInventorySlot.WEAPON, srItem),
			99, 118, 99, 118, 99, 99, 99, 99, 99, 99, 99, 99, 99, 99,
			EquipmentCategory.AXE, slashAgg, null, false, false,
			Collections.emptyList(), false, null, 0, false, true, 0
		);
		PlayerState sr3 = PlayerLoadoutHelper.withUpdatedExtras(sr0, false, false, false, true, 3);
		PlayerState sr5 = PlayerLoadoutHelper.withUpdatedExtras(sr0, false, false, false, true, 5);
		DpsResult r0 = calculator.calculate(sr0, elvarg, "Elvarg", 817, 83, 3, true, false);
		DpsResult r3 = calculator.calculate(sr3, elvarg, "Elvarg", 817, 83, 3, true, false);
		DpsResult r5 = calculator.calculate(sr5, elvarg, "Elvarg", 817, 83, 3, true, false);
		Assert.assertTrue("3 soul stacks must beat 0 stacks", r3.getMaxHit() > r0.getMaxHit());
		Assert.assertTrue("5 soul stacks must beat 3 stacks", r5.getMaxHit() > r3.getMaxHit());

		// 3. Obligator on Thrust gets size max-hit scaling + 2-4x best-of-rolls damage, Smash is 3 ticks
		EquipmentDefinition obDef = equipmentDb.getEquipment(34715); // Obligator (Charged)
		Assert.assertNotNull(obDef);
		EquippedItem obItem = PlayerLoadoutHelper.fromDefinition(EquipmentInventorySlot.WEAPON, obDef, 34715, 34715, null);
		CombatStyleOption thrust = new CombatStyleOption("Thrust", AttackType.CRUSH, CombatStance.AGGRESSIVE);
		CombatStyleOption smash = new CombatStyleOption("Smash", AttackType.CRUSH, CombatStance.AGGRESSIVE);
		PlayerState obThrust = PlayerLoadoutHelper.buildPlayerState(
			Collections.singletonMap(EquipmentInventorySlot.WEAPON, obItem),
			99, 118, 99, 118, 99, 99, 99, 99, 99, 99, 99, 99, 99, 99,
			EquipmentCategory.CHAIN_MACE, thrust, null, false, false,
			Collections.emptyList(), false, null, 0, false, true, 0
		);
		PlayerState obSmash = PlayerLoadoutHelper.withCombatStyleAndSpell(obThrust, smash, null);
		Assert.assertEquals(3, obSmash.getEffectiveAttackSpeed());

		// Against a 3x3 boss (Vorkath) with stab/slash def > crush def or size 3+, Thrust gets +40% max hit & multi-roll
		MonsterStats nightmare = monsterDb.findMonster(9425, "The Nightmare", 814);
		Assert.assertNotNull(nightmare);
		DpsResult obThrustRes = calculator.calculate(obThrust, nightmare, "The Nightmare", 9425, 814, 5, true, false);
		DpsResult obSmashRes = calculator.calculate(obSmash, nightmare, "The Nightmare", 9425, 814, 5, true, false);
		Assert.assertTrue("Obligator Thrust on 3x3+ boss must have higher max hit (+40%) than Smash",
			obThrustRes.getMaxHit() > obSmashRes.getMaxHit());
		Assert.assertTrue("Obligator Thrust active bonuses must list Obligator (Thrust)",
			obThrustRes.getActiveBonuses().stream().anyMatch(b -> "Obligator (Thrust)".equals(b.getSource())));

		// 4. Target Def Drained appears in Active Bonuses
		MonsterStats drainedNightmare = DefenceReductions.builder().elderMaul(1).build().apply(nightmare);
		DpsResult drainedRes = calculator.calculate(obThrust, drainedNightmare, "The Nightmare", 9425, 814, 5, true, false);
		Assert.assertTrue("Drained target must show Target Def Drained in active bonuses",
			drainedRes.getActiveBonuses().stream().anyMatch(b -> "Target Def Drained".equals(b.getSource())));

		// 5. Ornament kits, Bounty Hunter, Clue & League variants resolve to canonical names
		Assert.assertEquals("Soulreaper axe", equipmentDb.getCanonicalName(33335)); // Soulreaper axe (o)
		Assert.assertEquals("Abyssal whip", equipmentDb.getCanonicalName(26482));   // Abyssal whip (or)
		Assert.assertEquals("Abyssal whip", equipmentDb.getCanonicalName(12774));   // Frozen abyssal whip
		Assert.assertEquals("Dragon hunter crossbow", equipmentDb.getCanonicalName(25916)); // DHCB (t)
	}

	private static PlayerState buildSingleWeaponPlayer(int weaponId, int combatSkillLevel, CombatStyleOption style)
	{
		EquipmentDefinition def = equipmentDb.getEquipment(weaponId);
		Assert.assertNotNull("Missing weapon definition for ID " + weaponId, def);
		int canonical = equipmentDb.getCanonicalId(weaponId);
		EquippedItem weapon = PlayerLoadoutHelper.fromDefinition(EquipmentInventorySlot.WEAPON, def, weaponId, canonical, null);
		EquipmentCategory cat = EquipmentCategory.fromNameOrVarbit(weapon.getCategory(), 0);

		return PlayerLoadoutHelper.buildPlayerState(
			Collections.singletonMap(EquipmentInventorySlot.WEAPON, weapon),
			combatSkillLevel, combatSkillLevel,
			combatSkillLevel, combatSkillLevel,
			combatSkillLevel, combatSkillLevel,
			combatSkillLevel, combatSkillLevel,
			combatSkillLevel, combatSkillLevel,
			99, 99,
			99, 99,
			cat,
			style,
			null,
			false,
			false,
			Collections.emptyList(),
			false,
			null,
			0,
			false,
			true
		);
	}

	private static PlayerState equipSlot(PlayerState state, EquipmentInventorySlot slot, int itemId)
	{
		EquipmentDefinition def = equipmentDb.getEquipment(itemId);
		Assert.assertNotNull("Missing item definition for ID " + itemId, def);
		int canonical = equipmentDb.getCanonicalId(itemId);
		EquippedItem item = PlayerLoadoutHelper.fromDefinition(slot, def, itemId, canonical, null);
		return PlayerLoadoutHelper.withUpdatedEquipmentSlot(state, slot, item);
	}

	@SuppressWarnings("unused")
	private static List<OffensivePrayer> prayer(OffensivePrayer p)
	{
		return Collections.singletonList(p);
	}
}
