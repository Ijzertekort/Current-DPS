package com.currentdps.model;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import lombok.Getter;

@Getter
public enum EquipmentCategory
{
	UNARMED("Unarmed", RangedDamageType.NONE, Arrays.asList(
		new CombatStyleOption("Punch", AttackType.CRUSH, CombatStance.ACCURATE),
		new CombatStyleOption("Kick", AttackType.CRUSH, CombatStance.AGGRESSIVE),
		new CombatStyleOption("Block", AttackType.CRUSH, CombatStance.DEFENSIVE)
	)),
	TWO_HANDED_SWORD("2h Sword", RangedDamageType.NONE, Arrays.asList(
		new CombatStyleOption("Chop", AttackType.SLASH, CombatStance.ACCURATE),
		new CombatStyleOption("Slash", AttackType.SLASH, CombatStance.AGGRESSIVE),
		new CombatStyleOption("Smash", AttackType.CRUSH, CombatStance.AGGRESSIVE),
		new CombatStyleOption("Block", AttackType.SLASH, CombatStance.DEFENSIVE)
	)),
	AXE("Axe", RangedDamageType.NONE, Arrays.asList(
		new CombatStyleOption("Chop", AttackType.SLASH, CombatStance.ACCURATE),
		new CombatStyleOption("Hack", AttackType.SLASH, CombatStance.AGGRESSIVE),
		new CombatStyleOption("Smash", AttackType.CRUSH, CombatStance.AGGRESSIVE),
		new CombatStyleOption("Block", AttackType.SLASH, CombatStance.DEFENSIVE)
	)),
	BANNER("Banner", RangedDamageType.NONE, Arrays.asList(
		new CombatStyleOption("Lunge", AttackType.STAB, CombatStance.ACCURATE),
		new CombatStyleOption("Swipe", AttackType.SLASH, CombatStance.AGGRESSIVE),
		new CombatStyleOption("Pound", AttackType.CRUSH, CombatStance.CONTROLLED),
		new CombatStyleOption("Block", AttackType.STAB, CombatStance.DEFENSIVE)
	)),
	BLADED_STAFF("Bladed Staff", RangedDamageType.NONE, Arrays.asList(
		new CombatStyleOption("Jab", AttackType.STAB, CombatStance.ACCURATE),
		new CombatStyleOption("Swipe", AttackType.SLASH, CombatStance.AGGRESSIVE),
		new CombatStyleOption("Fend", AttackType.CRUSH, CombatStance.DEFENSIVE),
		new CombatStyleOption("Spell", AttackType.MAGIC, CombatStance.DEFENSIVE_AUTOCAST),
		new CombatStyleOption("Spell", AttackType.MAGIC, CombatStance.AUTOCAST)
	)),
	BLASTER("Blaster", RangedDamageType.NONE, Collections.emptyList()),
	BLUDGEON("Bludgeon", RangedDamageType.NONE, Arrays.asList(
		new CombatStyleOption("Pound", AttackType.CRUSH, CombatStance.AGGRESSIVE),
		new CombatStyleOption("Pummel", AttackType.CRUSH, CombatStance.AGGRESSIVE),
		new CombatStyleOption("Smash", AttackType.CRUSH, CombatStance.AGGRESSIVE)
	)),
	BLUNT("Blunt", RangedDamageType.NONE, Arrays.asList(
		new CombatStyleOption("Pound", AttackType.CRUSH, CombatStance.ACCURATE),
		new CombatStyleOption("Pummel", AttackType.CRUSH, CombatStance.AGGRESSIVE),
		new CombatStyleOption("Block", AttackType.CRUSH, CombatStance.DEFENSIVE)
	)),
	BOW("Bow", RangedDamageType.STANDARD, Arrays.asList(
		new CombatStyleOption("Accurate", AttackType.RANGED, CombatStance.ACCURATE),
		new CombatStyleOption("Rapid", AttackType.RANGED, CombatStance.RAPID),
		new CombatStyleOption("Longrange", AttackType.RANGED, CombatStance.LONGRANGE)
	)),
	BULWARK("Bulwark", RangedDamageType.NONE, Arrays.asList(
		new CombatStyleOption("Pummel", AttackType.CRUSH, CombatStance.ACCURATE),
		new CombatStyleOption("Block", AttackType.NONE, CombatStance.NONE)
	)),
	CHINCHOMPA("Chinchompas", RangedDamageType.HEAVY, Arrays.asList(
		new CombatStyleOption("Short fuse", AttackType.RANGED, CombatStance.ACCURATE),
		new CombatStyleOption("Medium fuse", AttackType.RANGED, CombatStance.RAPID),
		new CombatStyleOption("Long fuse", AttackType.RANGED, CombatStance.LONGRANGE)
	)),
	CLAW("Claw", RangedDamageType.NONE, Arrays.asList(
		new CombatStyleOption("Chop", AttackType.SLASH, CombatStance.ACCURATE),
		new CombatStyleOption("Slash", AttackType.SLASH, CombatStance.AGGRESSIVE),
		new CombatStyleOption("Lunge", AttackType.STAB, CombatStance.CONTROLLED),
		new CombatStyleOption("Block", AttackType.SLASH, CombatStance.DEFENSIVE)
	)),
	CROSSBOW("Crossbow", RangedDamageType.HEAVY, Arrays.asList(
		new CombatStyleOption("Accurate", AttackType.RANGED, CombatStance.ACCURATE),
		new CombatStyleOption("Rapid", AttackType.RANGED, CombatStance.RAPID),
		new CombatStyleOption("Longrange", AttackType.RANGED, CombatStance.LONGRANGE)
	)),
	CHAIN_MACE("Extending Chain Mace", RangedDamageType.NONE, Arrays.asList(
		new CombatStyleOption("Thrust", AttackType.CRUSH, CombatStance.ACCURATE),
		new CombatStyleOption("Thrust", AttackType.CRUSH, CombatStance.AGGRESSIVE),
		new CombatStyleOption("Smash", AttackType.CRUSH, CombatStance.AGGRESSIVE)
	)),
	FLAIL("Flail", RangedDamageType.NONE, Arrays.asList(
		new CombatStyleOption("Chop", AttackType.SLASH, CombatStance.ACCURATE),
		new CombatStyleOption("Slash", AttackType.SLASH, CombatStance.AGGRESSIVE),
		new CombatStyleOption("Block", AttackType.SLASH, CombatStance.DEFENSIVE)
	)),
	GUN("Gun", RangedDamageType.NONE, Collections.singletonList(
		new CombatStyleOption("Kick", AttackType.CRUSH, CombatStance.AGGRESSIVE)
	)),
	MULTI_MELEE("Multi-Melee", RangedDamageType.NONE, Arrays.asList(
		new CombatStyleOption("Poke", AttackType.STAB, CombatStance.ACCURATE),
		new CombatStyleOption("Slash", AttackType.SLASH, CombatStance.AGGRESSIVE),
		new CombatStyleOption("Pound", AttackType.CRUSH, CombatStance.AGGRESSIVE),
		new CombatStyleOption("Block", AttackType.SLASH, CombatStance.DEFENSIVE)
	)),
	PARTISAN("Partisan", RangedDamageType.NONE, Arrays.asList(
		new CombatStyleOption("Stab", AttackType.STAB, CombatStance.ACCURATE),
		new CombatStyleOption("Lunge", AttackType.STAB, CombatStance.AGGRESSIVE),
		new CombatStyleOption("Pound", AttackType.CRUSH, CombatStance.AGGRESSIVE),
		new CombatStyleOption("Block", AttackType.STAB, CombatStance.DEFENSIVE)
	)),
	PICKAXE("Pickaxe", RangedDamageType.NONE, Arrays.asList(
		new CombatStyleOption("Spike", AttackType.STAB, CombatStance.ACCURATE),
		new CombatStyleOption("Impale", AttackType.STAB, CombatStance.AGGRESSIVE),
		new CombatStyleOption("Smash", AttackType.CRUSH, CombatStance.AGGRESSIVE),
		new CombatStyleOption("Block", AttackType.STAB, CombatStance.DEFENSIVE)
	)),
	POLEARM("Polearm", RangedDamageType.NONE, Arrays.asList(
		new CombatStyleOption("Jab", AttackType.STAB, CombatStance.CONTROLLED),
		new CombatStyleOption("Swipe", AttackType.SLASH, CombatStance.AGGRESSIVE),
		new CombatStyleOption("Fend", AttackType.STAB, CombatStance.DEFENSIVE)
	)),
	POLESTAFF("Polestaff", RangedDamageType.NONE, Arrays.asList(
		new CombatStyleOption("Bash", AttackType.CRUSH, CombatStance.ACCURATE),
		new CombatStyleOption("Pound", AttackType.CRUSH, CombatStance.AGGRESSIVE),
		new CombatStyleOption("Block", AttackType.CRUSH, CombatStance.DEFENSIVE)
	)),
	POWERED_BOOK("Powered Book", RangedDamageType.NONE, Arrays.asList(
		new CombatStyleOption("Accurate", AttackType.MAGIC, CombatStance.ACCURATE),
		new CombatStyleOption("Accurate", AttackType.MAGIC, CombatStance.ACCURATE),
		new CombatStyleOption("Longrange", AttackType.MAGIC, CombatStance.LONGRANGE)
	)),
	POWERED_STAFF("Powered Staff", RangedDamageType.NONE, Arrays.asList(
		new CombatStyleOption("Accurate", AttackType.MAGIC, CombatStance.ACCURATE),
		new CombatStyleOption("Accurate", AttackType.MAGIC, CombatStance.ACCURATE),
		new CombatStyleOption("Longrange", AttackType.MAGIC, CombatStance.LONGRANGE)
	)),
	POWERED_WAND("Powered Wand", RangedDamageType.NONE, Arrays.asList(
		new CombatStyleOption("Accurate", AttackType.MAGIC, CombatStance.ACCURATE),
		new CombatStyleOption("Accurate", AttackType.MAGIC, CombatStance.ACCURATE),
		new CombatStyleOption("Longrange", AttackType.MAGIC, CombatStance.LONGRANGE)
	)),
	SALAMANDER("Salamander", RangedDamageType.MIXED, Arrays.asList(
		new CombatStyleOption("Scorch", AttackType.SLASH, CombatStance.AGGRESSIVE),
		new CombatStyleOption("Flare", AttackType.RANGED, CombatStance.RAPID),
		new CombatStyleOption("Blaze", AttackType.MAGIC, CombatStance.DEFENSIVE)
	)),
	SCYTHE("Scythe", RangedDamageType.NONE, Arrays.asList(
		new CombatStyleOption("Reap", AttackType.SLASH, CombatStance.ACCURATE),
		new CombatStyleOption("Chop", AttackType.SLASH, CombatStance.AGGRESSIVE),
		new CombatStyleOption("Jab", AttackType.CRUSH, CombatStance.AGGRESSIVE),
		new CombatStyleOption("Block", AttackType.SLASH, CombatStance.DEFENSIVE)
	)),
	SLASH_SWORD("Slash Sword", RangedDamageType.NONE, Arrays.asList(
		new CombatStyleOption("Chop", AttackType.SLASH, CombatStance.ACCURATE),
		new CombatStyleOption("Slash", AttackType.SLASH, CombatStance.AGGRESSIVE),
		new CombatStyleOption("Lunge", AttackType.STAB, CombatStance.CONTROLLED),
		new CombatStyleOption("Block", AttackType.SLASH, CombatStance.DEFENSIVE)
	)),
	SPEAR("Spear", RangedDamageType.NONE, Arrays.asList(
		new CombatStyleOption("Lunge", AttackType.STAB, CombatStance.CONTROLLED),
		new CombatStyleOption("Swipe", AttackType.SLASH, CombatStance.CONTROLLED),
		new CombatStyleOption("Pound", AttackType.CRUSH, CombatStance.CONTROLLED),
		new CombatStyleOption("Block", AttackType.STAB, CombatStance.DEFENSIVE)
	)),
	SPIKED("Spiked", RangedDamageType.NONE, Arrays.asList(
		new CombatStyleOption("Pound", AttackType.CRUSH, CombatStance.ACCURATE),
		new CombatStyleOption("Pummel", AttackType.CRUSH, CombatStance.AGGRESSIVE),
		new CombatStyleOption("Spike", AttackType.STAB, CombatStance.CONTROLLED),
		new CombatStyleOption("Block", AttackType.CRUSH, CombatStance.DEFENSIVE)
	)),
	STAB_SWORD("Stab Sword", RangedDamageType.NONE, Arrays.asList(
		new CombatStyleOption("Stab", AttackType.STAB, CombatStance.ACCURATE),
		new CombatStyleOption("Lunge", AttackType.STAB, CombatStance.AGGRESSIVE),
		new CombatStyleOption("Slash", AttackType.SLASH, CombatStance.AGGRESSIVE),
		new CombatStyleOption("Block", AttackType.STAB, CombatStance.DEFENSIVE)
	)),
	STAFF("Staff", RangedDamageType.NONE, Arrays.asList(
		new CombatStyleOption("Bash", AttackType.CRUSH, CombatStance.ACCURATE),
		new CombatStyleOption("Pound", AttackType.CRUSH, CombatStance.AGGRESSIVE),
		new CombatStyleOption("Focus", AttackType.CRUSH, CombatStance.DEFENSIVE),
		new CombatStyleOption("Spell", AttackType.MAGIC, CombatStance.DEFENSIVE_AUTOCAST),
		new CombatStyleOption("Spell", AttackType.MAGIC, CombatStance.AUTOCAST)
	)),
	THROWN("Thrown", RangedDamageType.LIGHT, Arrays.asList(
		new CombatStyleOption("Accurate", AttackType.RANGED, CombatStance.ACCURATE),
		new CombatStyleOption("Rapid", AttackType.RANGED, CombatStance.RAPID),
		new CombatStyleOption("Longrange", AttackType.RANGED, CombatStance.LONGRANGE)
	)),
	WHIP("Whip", RangedDamageType.NONE, Arrays.asList(
		new CombatStyleOption("Flick", AttackType.SLASH, CombatStance.ACCURATE),
		new CombatStyleOption("Lash", AttackType.SLASH, CombatStance.CONTROLLED),
		new CombatStyleOption("Deflect", AttackType.SLASH, CombatStance.DEFENSIVE)
	));

	private static final Map<String, EquipmentCategory> BY_NAME = new HashMap<>();

	static
	{
		for (EquipmentCategory cat : values())
		{
			BY_NAME.put(cat.displayName.toLowerCase(Locale.ROOT), cat);
		}
		BY_NAME.put("", UNARMED);
		BY_NAME.put("dagger", STAB_SWORD);
	}

	private final String displayName;
	private final RangedDamageType rangedDamageType;
	private final List<CombatStyleOption> combatStyles;

	EquipmentCategory(String displayName, RangedDamageType rangedDamageType, List<CombatStyleOption> combatStyles)
	{
		this.displayName = displayName;
		this.rangedDamageType = rangedDamageType;
		this.combatStyles = combatStyles;
	}

	public boolean isPoweredMagicWeapon()
	{
		return this == POWERED_STAFF || this == POWERED_WAND || this == POWERED_BOOK;
	}

	public static EquipmentCategory fromNameOrVarbit(String categoryName, int weaponTypeVarbit)
	{
		if (categoryName != null && !categoryName.isEmpty())
		{
			EquipmentCategory found = BY_NAME.get(categoryName.trim().toLowerCase(Locale.ROOT));
			if (found != null)
			{
				return found;
			}
		}

		// Fallback mapping for OSRS Varbit 357 (COMBAT_WEAPON_CATEGORY)
		switch (weaponTypeVarbit)
		{
			case 0:
				return UNARMED;
			case 1:
				return AXE;
			case 2:
				return BLUNT;
			case 3:
				return BOW;
			case 4:
				return CLAW;
			case 5:
				return CROSSBOW;
			case 6:
				return SALAMANDER;
			case 7:
				return CHINCHOMPA;
			case 8:
				return GUN;
			case 9:
				return SLASH_SWORD;
			case 10:
				return TWO_HANDED_SWORD;
			case 11:
				return PICKAXE;
			case 12:
				return POLEARM;
			case 13:
				return POLESTAFF;
			case 14:
				return SCYTHE;
			case 15:
				return SPEAR;
			case 16:
				return SPIKED;
			case 17:
				return STAB_SWORD;
			case 18:
				return STAFF;
			case 19:
				return THROWN;
			case 20:
				return WHIP;
			case 21:
			case 22:
				return BLADED_STAFF;
			case 23:
				return POWERED_STAFF;
			case 24:
				return BANNER;
			case 25:
				return BLASTER;
			case 26:
				return BLUDGEON;
			case 27:
				return BULWARK;
			case 28:
				return POWERED_WAND;
			case 29:
				return PARTISAN;
			default:
				return UNARMED;
		}
	}
}
