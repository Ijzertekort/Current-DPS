package com.currentdps.model;

import com.currentdps.data.SpellDefinition;
import java.util.List;
import java.util.Map;
import lombok.Builder;
import lombok.Value;
import net.runelite.api.EquipmentInventorySlot;

@Value
@Builder
public class PlayerState
{
	Map<EquipmentInventorySlot, EquippedItem> equipment;

	int baseAttack;
	int boostedAttack;
	int baseStrength;
	int boostedStrength;
	int baseDefence;
	int boostedDefence;
	int baseRanged;
	int boostedRanged;
	int baseMagic;
	int boostedMagic;
	int baseHitpoints;
	int boostedHitpoints;
	int basePrayer;
	int boostedPrayer;

	int totalStabAttack;
	int totalSlashAttack;
	int totalCrushAttack;
	int totalMagicAttack;
	int totalRangedAttack;

	int totalStabDefence;
	int totalSlashDefence;
	int totalCrushDefence;
	int totalMagicDefence;
	int totalRangedDefence;

	int totalMeleeStrength;
	int totalRangedStrength;
	int totalMagicDamageTenths;
	int totalPrayerBonus;

	EquipmentCategory weaponCategory;
	CombatStyleOption combatStyle;
	RangedDamageType rangedDamageType;
	int baseWeaponSpeed;
	int effectiveAttackSpeed;

	SpellDefinition autocastSpell;
	boolean chargeSpellActive;
	boolean markOfDarknessActive;

	List<OffensivePrayer> activePrayers;

	boolean hasSlayerTask;
	String slayerTaskName;
	int slayerRemaining;
	boolean inWilderness;
	boolean kandarinHardDiary;
	int soulreaperStacks;

	public EquippedItem getItem(EquipmentInventorySlot slot)
	{
		return equipment != null ? equipment.get(slot) : null;
	}

	public String getWeaponDisplayName()
	{
		EquippedItem weapon = getItem(EquipmentInventorySlot.WEAPON);
		return weapon != null ? weapon.getName() : "Unarmed";
	}

	public int getActiveStyleAttackBonus()
	{
		if (combatStyle == null)
		{
			return 0;
		}
		switch (combatStyle.getAttackType())
		{
			case STAB:
				return totalStabAttack;
			case SLASH:
				return totalSlashAttack;
			case CRUSH:
				return totalCrushAttack;
			case RANGED:
				return totalRangedAttack;
			case MAGIC:
				return totalMagicAttack;
			default:
				return 0;
		}
	}
}
