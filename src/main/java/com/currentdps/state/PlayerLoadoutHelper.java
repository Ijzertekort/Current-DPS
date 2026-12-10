package com.currentdps.state;

import com.currentdps.data.EquipmentDefinition;
import com.currentdps.data.SpellDefinition;
import com.currentdps.model.AttackType;
import com.currentdps.model.CombatStance;
import com.currentdps.model.CombatStyleOption;
import com.currentdps.model.EquipmentCategory;
import com.currentdps.model.EquippedItem;
import com.currentdps.model.OffensivePrayer;
import com.currentdps.model.PlayerState;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import net.runelite.api.EquipmentInventorySlot;

public final class PlayerLoadoutHelper
{
	public static final int DEFAULT_UNARMED_SPEED = 4;
	// Default Blowpipe dart strength bonus when dart varbit isn't known (Amethyst dart = +28; Dragon = +35)
	private static final int DEFAULT_BLOWPIPE_DART_RANGED_STR = 28;

	private static final Set<Integer> BLOWPIPE_IDS = new HashSet<>(Arrays.asList(
		12926, // Toxic blowpipe (charged)
		28688  // Blazing blowpipe (charged)
	));

	public static final Set<Integer> SELF_AMMO_WEAPON_IDS = new HashSet<>(Arrays.asList(
		12924, 12926, 28688, // Toxic & Blazing blowpipe
		22547, 22550,        // Craw's bow
		27652, 27655,        // Webweaver bow
		23983, 23985, 24123, // Crystal bow
		25862, 25865, 25867, // Bow of faerdhinen & (c)
		23855, 23856, 23857, // Corrupted bow (CG)
		23901, 23902, 23903  // Crystal bow (Gauntlet)
	));

	private PlayerLoadoutHelper()
	{
	}

	public static EquipmentInventorySlot mapJsonSlot(String slotName)
	{
		if (slotName == null)
		{
			return null;
		}
		switch (slotName.trim().toLowerCase(Locale.ROOT))
		{
			case "head":
				return EquipmentInventorySlot.HEAD;
			case "cape":
				return EquipmentInventorySlot.CAPE;
			case "neck":
				return EquipmentInventorySlot.AMULET;
			case "ammo":
				return EquipmentInventorySlot.AMMO;
			case "weapon":
			case "2h":
				return EquipmentInventorySlot.WEAPON;
			case "body":
				return EquipmentInventorySlot.BODY;
			case "shield":
				return EquipmentInventorySlot.SHIELD;
			case "legs":
				return EquipmentInventorySlot.LEGS;
			case "hands":
				return EquipmentInventorySlot.GLOVES;
			case "feet":
				return EquipmentInventorySlot.BOOTS;
			case "ring":
				return EquipmentInventorySlot.RING;
			default:
				return null;
		}
	}

	public static EquippedItem fromDefinition(
		EquipmentInventorySlot slot,
		EquipmentDefinition eqDef,
		int rawItemId,
		int canonicalId,
		String displayNameOverride)
	{
		return fromDefinition(slot, eqDef, rawItemId, canonicalId, displayNameOverride, eqDef.getName());
	}

	public static EquippedItem fromDefinition(
		EquipmentInventorySlot slot,
		EquipmentDefinition eqDef,
		int rawItemId,
		int canonicalId,
		String displayNameOverride,
		String canonicalNameOverride)
	{
		EquipmentDefinition.CombatBonuses off = eqDef.getOffensive();
		EquipmentDefinition.CombatBonuses def = eqDef.getDefensive();
		EquipmentDefinition.Bonuses bon = eqDef.getBonuses();
		String resolvedCanonicalName = (canonicalNameOverride != null && !canonicalNameOverride.isEmpty())
			? canonicalNameOverride
			: eqDef.getName();

		return EquippedItem.builder()
			.slot(slot)
			.itemId(rawItemId)
			.canonicalId(canonicalId)
			.name(displayNameOverride != null ? displayNameOverride : eqDef.getName())
			.canonicalName(resolvedCanonicalName)
			.version(eqDef.getVersion() != null ? eqDef.getVersion() : "")
			.category(eqDef.getCategory() != null ? eqDef.getCategory() : "")
			.twoHanded(eqDef.isTwoHanded())
			.astab(off != null ? off.getStab() : 0)
			.aslash(off != null ? off.getSlash() : 0)
			.acrush(off != null ? off.getCrush() : 0)
			.amagic(off != null ? off.getMagic() : 0)
			.arange(off != null ? off.getRanged() : 0)
			.dstab(def != null ? def.getStab() : 0)
			.dslash(def != null ? def.getSlash() : 0)
			.dcrush(def != null ? def.getCrush() : 0)
			.dmagic(def != null ? def.getMagic() : 0)
			.drange(def != null ? def.getRanged() : 0)
			.meleeStrength(bon != null ? bon.getStr() : 0)
			.rangedStrength(bon != null ? bon.getRangedStr() : 0)
			.magicDamageTenths(bon != null ? bon.getMagicStr() : 0)
			.prayer(bon != null ? bon.getPrayer() : 0)
			.baseSpeed(eqDef.getSpeed())
			.build();
	}

	public static CombatStyleOption getDefaultStyleForCategory(EquipmentCategory category)
	{
		List<CombatStyleOption> styles = category.getCombatStyles();
		if (styles.isEmpty())
		{
			return new CombatStyleOption("Punch", AttackType.CRUSH, CombatStance.ACCURATE);
		}
		for (CombatStyleOption s : styles)
		{
			if (s.getStance() == CombatStance.RAPID)
			{
				return s;
			}
		}
		for (CombatStyleOption s : styles)
		{
			if (s.getStance() == CombatStance.AGGRESSIVE)
			{
				return s;
			}
		}
		return styles.get(0);
	}

	public static PlayerState withUpdatedEquipmentSlot(
		PlayerState base,
		EquipmentInventorySlot slot,
		EquippedItem newItem)
	{
		Map<EquipmentInventorySlot, EquippedItem> newEq = new EnumMap<>(EquipmentInventorySlot.class);
		if (base.getEquipment() != null)
		{
			newEq.putAll(base.getEquipment());
		}

		if (newItem == null)
		{
			newEq.remove(slot);
		}
		else
		{
			newEq.put(slot, newItem);
			if (slot == EquipmentInventorySlot.WEAPON && newItem.isTwoHanded())
			{
				newEq.remove(EquipmentInventorySlot.SHIELD);
			}
			else if (slot == EquipmentInventorySlot.SHIELD)
			{
				EquippedItem currentWeapon = newEq.get(EquipmentInventorySlot.WEAPON);
				if (currentWeapon != null && currentWeapon.isTwoHanded())
				{
					newEq.remove(EquipmentInventorySlot.WEAPON);
				}
			}
		}

		EquippedItem updatedWeapon = newEq.get(EquipmentInventorySlot.WEAPON);
		EquipmentCategory newCategory = updatedWeapon == null
			? EquipmentCategory.UNARMED
			: EquipmentCategory.fromNameOrVarbit(updatedWeapon.getCategory(), 0);

		CombatStyleOption chosenStyle = base.getCombatStyle();
		if (newCategory != base.getWeaponCategory() || chosenStyle == null || !isStyleValidForCategory(chosenStyle, newCategory))
		{
			chosenStyle = getDefaultStyleForCategory(newCategory);
		}

		return buildPlayerState(
			newEq,
			base.getBaseAttack(), base.getBoostedAttack(),
			base.getBaseStrength(), base.getBoostedStrength(),
			base.getBaseDefence(), base.getBoostedDefence(),
			base.getBaseRanged(), base.getBoostedRanged(),
			base.getBaseMagic(), base.getBoostedMagic(),
			base.getBaseHitpoints(), base.getBoostedHitpoints(),
			base.getBasePrayer(), base.getBoostedPrayer(),
			newCategory,
			chosenStyle,
			base.getAutocastSpell(),
			base.isChargeSpellActive(),
			base.isMarkOfDarknessActive(),
			base.getActivePrayers(),
			base.isHasSlayerTask(),
			base.getSlayerTaskName(),
			base.getSlayerRemaining(),
			base.isInWilderness(),
			base.isKandarinHardDiary(),
			base.getSoulreaperStacks()
		);
	}

	public static PlayerState withCombatStyleAndSpell(
		PlayerState base,
		CombatStyleOption newStyle,
		SpellDefinition newSpell)
	{
		return buildPlayerState(
			base.getEquipment(),
			base.getBaseAttack(), base.getBoostedAttack(),
			base.getBaseStrength(), base.getBoostedStrength(),
			base.getBaseDefence(), base.getBoostedDefence(),
			base.getBaseRanged(), base.getBoostedRanged(),
			base.getBaseMagic(), base.getBoostedMagic(),
			base.getBaseHitpoints(), base.getBoostedHitpoints(),
			base.getBasePrayer(), base.getBoostedPrayer(),
			base.getWeaponCategory(),
			newStyle != null ? newStyle : base.getCombatStyle(),
			newSpell,
			base.isChargeSpellActive(),
			base.isMarkOfDarknessActive(),
			base.getActivePrayers(),
			base.isHasSlayerTask(),
			base.getSlayerTaskName(),
			base.getSlayerRemaining(),
			base.isInWilderness(),
			base.isKandarinHardDiary(),
			base.getSoulreaperStacks()
		);
	}

	public static PlayerState withUpdatedStats(
		PlayerState base,
		int baseAttack, int boostedAttack,
		int baseStrength, int boostedStrength,
		int baseDefence, int boostedDefence,
		int baseRanged, int boostedRanged,
		int baseMagic, int boostedMagic,
		int baseHitpoints, int boostedHitpoints)
	{
		return buildPlayerState(
			base.getEquipment(),
			baseAttack, boostedAttack,
			baseStrength, boostedStrength,
			baseDefence, boostedDefence,
			baseRanged, boostedRanged,
			baseMagic, boostedMagic,
			baseHitpoints, boostedHitpoints,
			base.getBasePrayer(), base.getBoostedPrayer(),
			base.getWeaponCategory(),
			base.getCombatStyle(),
			base.getAutocastSpell(),
			base.isChargeSpellActive(),
			base.isMarkOfDarknessActive(),
			base.getActivePrayers(),
			base.isHasSlayerTask(),
			base.getSlayerTaskName(),
			base.getSlayerRemaining(),
			base.isInWilderness(),
			base.isKandarinHardDiary(),
			base.getSoulreaperStacks()
		);
	}

	public static PlayerState withToggledPrayer(
		PlayerState base,
		OffensivePrayer target,
		boolean enabled)
	{
		List<OffensivePrayer> updated = new ArrayList<>();
		if (base.getActivePrayers() != null)
		{
			updated.addAll(base.getActivePrayers());
		}

		updated.remove(target);
		if (enabled)
		{
			updated.removeIf(existing -> prayersConflict(existing, target));
			updated.add(target);
		}

		return buildPlayerState(
			base.getEquipment(),
			base.getBaseAttack(), base.getBoostedAttack(),
			base.getBaseStrength(), base.getBoostedStrength(),
			base.getBaseDefence(), base.getBoostedDefence(),
			base.getBaseRanged(), base.getBoostedRanged(),
			base.getBaseMagic(), base.getBoostedMagic(),
			base.getBaseHitpoints(), base.getBoostedHitpoints(),
			base.getBasePrayer(), base.getBoostedPrayer(),
			base.getWeaponCategory(),
			base.getCombatStyle(),
			base.getAutocastSpell(),
			base.isChargeSpellActive(),
			base.isMarkOfDarknessActive(),
			updated,
			base.isHasSlayerTask(),
			base.getSlayerTaskName(),
			base.getSlayerRemaining(),
			base.isInWilderness(),
			base.isKandarinHardDiary(),
			base.getSoulreaperStacks()
		);
	}

	public static PlayerState withUpdatedExtras(
		PlayerState base,
		boolean inWilderness,
		boolean chargeSpellActive,
		boolean markOfDarknessActive,
		boolean kandarinHardDiary,
		int soulreaperStacks)
	{
		return buildPlayerState(
			base.getEquipment(),
			base.getBaseAttack(), base.getBoostedAttack(),
			base.getBaseStrength(), base.getBoostedStrength(),
			base.getBaseDefence(), base.getBoostedDefence(),
			base.getBaseRanged(), base.getBoostedRanged(),
			base.getBaseMagic(), base.getBoostedMagic(),
			base.getBaseHitpoints(), base.getBoostedHitpoints(),
			base.getBasePrayer(), base.getBoostedPrayer(),
			base.getWeaponCategory(),
			base.getCombatStyle(),
			base.getAutocastSpell(),
			chargeSpellActive,
			markOfDarknessActive,
			base.getActivePrayers(),
			base.isHasSlayerTask(),
			base.getSlayerTaskName(),
			base.getSlayerRemaining(),
			inWilderness,
			kandarinHardDiary,
			Math.max(0, Math.min(5, soulreaperStacks))
		);
	}

	private static boolean prayersConflict(OffensivePrayer a, OffensivePrayer b)
	{
		if (a == b)
		{
			return true;
		}
		boolean aAtkOnly = a.getMeleeAttackPercent() > 100 && a.getMeleeStrengthPercent() == 100;
		boolean bAtkOnly = b.getMeleeAttackPercent() > 100 && b.getMeleeStrengthPercent() == 100;
		boolean aStrOnly = a.getMeleeStrengthPercent() > 100 && a.getMeleeAttackPercent() == 100;
		boolean bStrOnly = b.getMeleeStrengthPercent() > 100 && b.getMeleeAttackPercent() == 100;

		// Standalone melee Attack + standalone melee Strength can coexist (e.g. Incredible Reflexes + Ultimate Strength)
		if ((aAtkOnly && bStrOnly) || (aStrOnly && bAtkOnly))
		{
			return false;
		}
		// All other offensive prayer combinations in OSRS are mutually exclusive
		return true;
	}

	private static boolean isStyleValidForCategory(CombatStyleOption style, EquipmentCategory category)
	{
		for (CombatStyleOption opt : category.getCombatStyles())
		{
			if (opt.equals(style))
			{
				return true;
			}
		}
		return false;
	}

	public static PlayerState buildPlayerState(
		Map<EquipmentInventorySlot, EquippedItem> equipped,
		int baseAttack, int boostedAttack,
		int baseStrength, int boostedStrength,
		int baseDefence, int boostedDefence,
		int baseRanged, int boostedRanged,
		int baseMagic, int boostedMagic,
		int baseHitpoints, int boostedHitpoints,
		int basePrayer, int boostedPrayer,
		EquipmentCategory weaponCategory,
		CombatStyleOption combatStyle,
		SpellDefinition autocastSpell,
		boolean chargeSpellActive,
		boolean markOfDarknessActive,
		List<OffensivePrayer> activePrayers,
		boolean hasSlayerTask,
		String slayerTaskName,
		int slayerRemaining,
		boolean inWilderness,
		boolean kandarinHardDiary)
	{
		return buildPlayerState(
			equipped,
			baseAttack, boostedAttack,
			baseStrength, boostedStrength,
			baseDefence, boostedDefence,
			baseRanged, boostedRanged,
			baseMagic, boostedMagic,
			baseHitpoints, boostedHitpoints,
			basePrayer, boostedPrayer,
			weaponCategory,
			combatStyle,
			autocastSpell,
			chargeSpellActive,
			markOfDarknessActive,
			activePrayers,
			hasSlayerTask,
			slayerTaskName,
			slayerRemaining,
			inWilderness,
			kandarinHardDiary,
			0
		);
	}

	public static PlayerState buildPlayerState(
		Map<EquipmentInventorySlot, EquippedItem> equipped,
		int baseAttack, int boostedAttack,
		int baseStrength, int boostedStrength,
		int baseDefence, int boostedDefence,
		int baseRanged, int boostedRanged,
		int baseMagic, int boostedMagic,
		int baseHitpoints, int boostedHitpoints,
		int basePrayer, int boostedPrayer,
		EquipmentCategory weaponCategory,
		CombatStyleOption combatStyle,
		SpellDefinition autocastSpell,
		boolean chargeSpellActive,
		boolean markOfDarknessActive,
		List<OffensivePrayer> activePrayers,
		boolean hasSlayerTask,
		String slayerTaskName,
		int slayerRemaining,
		boolean inWilderness,
		boolean kandarinHardDiary,
		int soulreaperStacks)
	{
		Map<EquipmentInventorySlot, EquippedItem> safeEq = new EnumMap<>(EquipmentInventorySlot.class);
		if (equipped != null && !equipped.isEmpty())
		{
			safeEq.putAll(equipped);
		}
		EquippedItem weapon = safeEq.get(EquipmentInventorySlot.WEAPON);

		int totalAstab = 0;
		int totalAslash = 0;
		int totalAcrush = 0;
		int totalAmagic = 0;
		int totalArange = 0;

		int totalDstab = 0;
		int totalDslash = 0;
		int totalDcrush = 0;
		int totalDmagic = 0;
		int totalDrange = 0;

		int totalMeleeStr = 0;
		int totalRangedStr = 0;
		int totalMagicDmgTenths = 0;
		int totalPrayer = 0;

		boolean applyAmmoSlotRangedStats = shouldIncludeAmmoRangedStats(weapon, weaponCategory);

		for (Map.Entry<EquipmentInventorySlot, EquippedItem> entry : safeEq.entrySet())
		{
			EquipmentInventorySlot slot = entry.getKey();
			EquippedItem item = entry.getValue();
			boolean includeRanged = slot != EquipmentInventorySlot.AMMO || applyAmmoSlotRangedStats;

			totalAstab += item.getAstab();
			totalAslash += item.getAslash();
			totalAcrush += item.getAcrush();
			totalAmagic += item.getAmagic();
			if (includeRanged)
			{
				totalArange += item.getArange();
				totalRangedStr += item.getRangedStrength();
			}

			totalDstab += item.getDstab();
			totalDslash += item.getDslash();
			totalDcrush += item.getDcrush();
			totalDmagic += item.getDmagic();
			totalDrange += item.getDrange();

			totalMeleeStr += item.getMeleeStrength();
			totalMagicDmgTenths += item.getMagicDamageTenths();
			totalPrayer += item.getPrayer();
		}

		// Blowpipe loaded dart ranged strength fallback
		if (weapon != null && (BLOWPIPE_IDS.contains(weapon.getCanonicalId()) || BLOWPIPE_IDS.contains(weapon.getItemId())))
		{
			totalRangedStr += DEFAULT_BLOWPIPE_DART_RANGED_STR;
		}

		// Charged Dizana's quiver bonus (+10 ranged atk, +1 ranged str for arrow/bolt bows & crossbows)
		EquippedItem cape = safeEq.get(EquipmentInventorySlot.CAPE);
		EquippedItem ammo = safeEq.get(EquipmentInventorySlot.AMMO);
		if (isChargedQuiver(cape) && applyAmmoSlotRangedStats && ammo != null && isQuiverCompatibleWeapon(weapon, weaponCategory))
		{
			totalArange += 10;
			totalRangedStr += 1;
		}

		// Dinh's bulwark defensive-to-strength bonus
		if (weapon != null && (matchesItemName(weapon, "Dinh's bulwark") || matchesItemName(weapon, "Dinh's blazing bulwark")))
		{
			int defSum = totalDstab + totalDslash + totalDcrush + totalDrange;
			totalMeleeStr += Math.max(0, (defSum - 800) / 12 - 38);
		}

		// Elite Void Mage visible +5.0% magic damage bonus
		EquippedItem head = safeEq.get(EquipmentInventorySlot.HEAD);
		EquippedItem body = safeEq.get(EquipmentInventorySlot.BODY);
		EquippedItem legs = safeEq.get(EquipmentInventorySlot.LEGS);
		EquippedItem hands = safeEq.get(EquipmentInventorySlot.GLOVES);
		if (hasNamePrefix(head, "Void mage helm")
			&& hasNamePrefix(body, "Elite void top")
			&& hasNamePrefix(legs, "Elite void robe")
			&& hasNamePrefix(hands, "Void knight gloves"))
		{
			totalMagicDmgTenths += 50;
		}

		// Virtus robes +3.0% per piece when autocasting Ancient Magicks
		if (combatStyle != null && combatStyle.getStance().isAutocast()
			&& autocastSpell != null && "ancient".equalsIgnoreCase(autocastSpell.getSpellbook()))
		{
			int virtusPieces = (containsName(head, "Virtus") ? 1 : 0)
				+ (containsName(body, "Virtus") ? 1 : 0)
				+ (containsName(legs, "Virtus") ? 1 : 0);
			totalMagicDmgTenths += 30 * virtusPieces;
		}

		int baseWeaponSpeed = weapon != null && weapon.getBaseSpeed() > 0
			? weapon.getBaseSpeed()
			: DEFAULT_UNARMED_SPEED;
		int effectiveSpeed = computeEffectiveAttackSpeed(weapon, combatStyle, autocastSpell, baseWeaponSpeed);

		return PlayerState.builder()
			.equipment(safeEq)
			.baseAttack(baseAttack)
			.boostedAttack(boostedAttack)
			.baseStrength(baseStrength)
			.boostedStrength(boostedStrength)
			.baseDefence(baseDefence)
			.boostedDefence(boostedDefence)
			.baseRanged(baseRanged)
			.boostedRanged(boostedRanged)
			.baseMagic(baseMagic)
			.boostedMagic(boostedMagic)
			.baseHitpoints(baseHitpoints)
			.boostedHitpoints(boostedHitpoints)
			.basePrayer(basePrayer)
			.boostedPrayer(boostedPrayer)
			.totalStabAttack(totalAstab)
			.totalSlashAttack(totalAslash)
			.totalCrushAttack(totalAcrush)
			.totalMagicAttack(totalAmagic)
			.totalRangedAttack(totalArange)
			.totalStabDefence(totalDstab)
			.totalSlashDefence(totalDslash)
			.totalCrushDefence(totalDcrush)
			.totalMagicDefence(totalDmagic)
			.totalRangedDefence(totalDrange)
			.totalMeleeStrength(totalMeleeStr)
			.totalRangedStrength(totalRangedStr)
			.totalMagicDamageTenths(totalMagicDmgTenths)
			.totalPrayerBonus(totalPrayer)
			.weaponCategory(weaponCategory)
			.combatStyle(combatStyle)
			.rangedDamageType(weaponCategory.getRangedDamageType())
			.baseWeaponSpeed(baseWeaponSpeed)
			.effectiveAttackSpeed(effectiveSpeed)
			.autocastSpell(autocastSpell)
			.chargeSpellActive(chargeSpellActive)
			.markOfDarknessActive(markOfDarknessActive)
			.activePrayers(activePrayers)
			.hasSlayerTask(hasSlayerTask)
			.slayerTaskName(slayerTaskName)
			.slayerRemaining(slayerRemaining)
			.inWilderness(inWilderness)
			.kandarinHardDiary(kandarinHardDiary)
			.soulreaperStacks(Math.max(0, Math.min(5, soulreaperStacks)))
			.build();
	}

	public static boolean shouldIncludeAmmoRangedStats(EquippedItem weapon, EquipmentCategory category)
	{
		if (weapon == null)
		{
			return false;
		}
		if (SELF_AMMO_WEAPON_IDS.contains(weapon.getCanonicalId()) || SELF_AMMO_WEAPON_IDS.contains(weapon.getItemId()))
		{
			return false;
		}
		return category == EquipmentCategory.BOW
			|| category == EquipmentCategory.CROSSBOW
			|| category == EquipmentCategory.SALAMANDER;
	}

	public static boolean isChargedQuiver(EquippedItem cape)
	{
		if (cape == null)
		{
			return false;
		}
		return matchesItemName(cape, "Blessed Dizana's quiver")
			|| matchesItemName(cape, "Dizana's max cape")
			|| (matchesItemName(cape, "Dizana's quiver") && "Charged".equalsIgnoreCase(cape.getVersion()));
	}

	public static boolean isQuiverCompatibleWeapon(EquippedItem weapon, EquipmentCategory category)
	{
		if (weapon == null || (category != EquipmentCategory.BOW && category != EquipmentCategory.CROSSBOW))
		{
			return false;
		}
		return !matchesItemName(weapon, "Heavy ballista")
			&& !matchesItemName(weapon, "Light ballista")
			&& !matchesItemName(weapon, "Eclipse atlatl");
	}

	public static int computeEffectiveAttackSpeed(
		EquippedItem weapon,
		CombatStyleOption style,
		SpellDefinition spell,
		int baseSpeed)
	{
		if (style == null)
		{
			return Math.max(1, baseSpeed);
		}
		int speed = baseSpeed;

		if (matchesItemName(weapon, "Obligator") && "Smash".equalsIgnoreCase(style.getName()))
		{
			speed = 3;
		}
		else if (style.getAttackType() == AttackType.RANGED && style.getStance() == CombatStance.RAPID)
		{
			speed -= 1;
		}
		else if (style.getStance().isAutocast())
		{
			if (matchesItemName(weapon, "Harmonised Nightmare staff")
				&& spell != null
				&& "standard".equalsIgnoreCase(spell.getSpellbook()))
			{
				speed = 4;
			}
			else if (matchesItemName(weapon, "Twinflame staff"))
			{
				speed = 6;
			}
			else
			{
				speed = 5;
			}
		}

		return Math.max(1, speed);
	}

	private static boolean matchesItemName(EquippedItem item, String target)
	{
		if (item == null || target == null)
		{
			return false;
		}
		return (item.getCanonicalName() != null && item.getCanonicalName().equalsIgnoreCase(target))
			|| (item.getName() != null && item.getName().equalsIgnoreCase(target));
	}

	private static boolean hasNamePrefix(EquippedItem item, String prefix)
	{
		if (item == null || prefix == null)
		{
			return false;
		}
		String lp = prefix.toLowerCase(Locale.ROOT);
		return (item.getCanonicalName() != null && item.getCanonicalName().toLowerCase(Locale.ROOT).startsWith(lp))
			|| (item.getName() != null && item.getName().toLowerCase(Locale.ROOT).startsWith(lp));
	}

	private static boolean containsName(EquippedItem item, String substring)
	{
		if (item == null || substring == null)
		{
			return false;
		}
		String ls = substring.toLowerCase(Locale.ROOT);
		return (item.getCanonicalName() != null && item.getCanonicalName().toLowerCase(Locale.ROOT).contains(ls))
			|| (item.getName() != null && item.getName().toLowerCase(Locale.ROOT).contains(ls));
	}
}
