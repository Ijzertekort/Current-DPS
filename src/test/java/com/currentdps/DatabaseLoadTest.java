package com.currentdps;

import com.currentdps.data.EquipmentDatabase;
import com.currentdps.data.EquipmentDefinition;
import com.currentdps.data.MonsterDatabase;
import com.currentdps.data.MonsterStats;
import com.currentdps.data.SpellDefinition;
import com.google.gson.Gson;
import org.junit.Assert;
import org.junit.Test;

public class DatabaseLoadTest
{
	@Test
	public void testMonsterDatabaseLoadsAndFindsMonsters()
	{
		MonsterDatabase db = new MonsterDatabase(new Gson());
		db.load();

		Assert.assertTrue("Expected > 1000 monsters loaded", db.size() > 1000);

		// Exact ID lookup: Abyssal demon (ID 415)
		MonsterStats abyssalDemon = db.findMonster(415, "Abyssal demon", 124);
		Assert.assertNotNull(abyssalDemon);
		Assert.assertEquals("Abyssal demon", abyssalDemon.getName());
		Assert.assertEquals(150, abyssalDemon.getSkills().getHp());
		Assert.assertTrue(abyssalDemon.hasAttribute("demon"));

		// Fallback by name + combat level when using an unknown variant NPC ID
		MonsterStats fallbackGoblin = db.findMonster(999999, "Goblin", 2);
		Assert.assertNotNull(fallbackGoblin);
		Assert.assertEquals("Goblin", fallbackGoblin.getName());
	}

	@Test
	public void testEquipmentDatabaseLoadsItemsAliasesAndSpells()
	{
		EquipmentDatabase db = new EquipmentDatabase(new Gson());
		db.load();

		// Abyssal whip (4151) and Volcanic whip alias (12773)
		EquipmentDefinition whip = db.getEquipment(4151);
		Assert.assertNotNull(whip);
		Assert.assertEquals("Whip", whip.getCategory());
		Assert.assertEquals(4, whip.getSpeed());

		Assert.assertEquals(4151, db.getCanonicalId(12773));
		EquipmentDefinition volcanicWhip = db.getEquipment(12773);
		Assert.assertNotNull(volcanicWhip);
		Assert.assertEquals("Whip", volcanicWhip.getCategory());

		// Black mask (i) Soul Wars / NMZ variant -> canonical 11774
		Assert.assertEquals(11774, db.getCanonicalId(25275));

		// Fire Surge spell lookup
		SpellDefinition fireSurge = db.getSpellByName("Fire Surge");
		Assert.assertNotNull(fireSurge);
		Assert.assertEquals(24, fireSurge.getMaxHit());
		Assert.assertEquals("fire", fireSurge.getElement());
	}
}
