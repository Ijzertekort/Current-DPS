package com.currentdps.dps;

import com.currentdps.data.MonsterStats;
import com.currentdps.data.SpellDefinition;
import com.currentdps.model.AttackType;
import com.currentdps.model.CombatStance;
import com.currentdps.model.CombatStyleOption;
import com.currentdps.model.DpsResult;
import com.currentdps.model.DpsResult.ActiveBonus;
import com.currentdps.model.EquipmentCategory;
import com.currentdps.model.EquippedItem;
import com.currentdps.model.OffensivePrayer;
import com.currentdps.model.PlayerState;
import com.currentdps.model.RangedDamageType;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import javax.inject.Singleton;
import net.runelite.api.EquipmentInventorySlot;

@Singleton
public class DpsCalculator
{
	private static final double SECONDS_PER_TICK = 0.6;

	private static final Set<Integer> USES_DEF_FOR_MAGIC_DEF_IDS = new HashSet<>(Arrays.asList(
		7584, 7585, // Ice demon
		8369, 8370, 8371, 8372, 8373, 8374, 10830, 10831, 10832, 10833, 10834, 10835, 10847, 10848, 10849, 10850, 10851, 10852, // Verzik
		8917, 8918, 8919, 8920, // Fragment of Seren
		11709, 11712, // Baboon brawler
		9118 // Rabbit (Prifddinas)
	));

	private static final Set<Integer> TOA_MONSTER_IDS = new HashSet<>(Arrays.asList(
		11789, 11790, 11791, 11792, 11793, 11794, 11795, 11796, 11797, 11798, 11799, // Akkha
		11778, 11779, 11780, 11781, 11709, 11710, 11711, 11712, 11713, 11714, 11715, 11716, 11717, 11718, // Ba-Ba
		11719, 11721, 11724, 11725, 11726, // Kephri
		11730, 11732, 11733, // Zebak
		11750, 11751, 11752, 11753, 11754, 11755, 11756, 11757, 11758, 11761, 11762, 11763, 11764 // Wardens
	));

	private static final Set<Integer> IMMUNE_TO_MELEE_IDS = new HashSet<>(Arrays.asList(
		494, // Kraken
		7533, // Abyssal portal
		7706, 7708, // TzKal-Zuk, Jal-MejJak
		12214, 12215, 12219, // Leviathan
		2042, 2043, 2044 // Zulrah (except halberds)
	));

	private static final Set<Integer> IMMUNE_TO_RANGED_IDS = new HashSet<>(Arrays.asList(
		7540, 7543, 7544, 7545, // Tekton
		7851, 7854, 7855, 7882, 7883, 7886, 7887, 7888, 7889, // Dusk
		7568 // Glowing crystal
	));

	private static final Set<Integer> IMMUNE_TO_MAGIC_IDS = new HashSet<>(Arrays.asList(
		7851, 7854, 7855, 7882, 7883, 7886, 7887, 7888, 7889 // Dusk
	));

	public DpsResult calculate(
		PlayerState player,
		MonsterStats monster,
		String targetName,
		int npcId,
		int combatLevel,
		int npcSize,
		boolean exactMonsterIdMatch,
		boolean onSlayerTask)
	{
		List<ActiveBonus> bonuses = new ArrayList<>();
		if (player == null || monster == null || monster.getSkills() == null || monster.getDefensive() == null)
		{
			return DpsResult.builder()
				.targetName(targetName)
				.npcId(npcId)
				.combatLevel(combatLevel)
				.npcSize(npcSize)
				.monsterStats(monster)
				.exactMonsterIdMatch(exactMonsterIdMatch)
				.onSlayerTask(onSlayerTask)
				.playerState(player)
				.attackSpeedTicks(player != null ? player.getEffectiveAttackSpeed() : 4)
				.placeholder(true)
				.activeBonuses(bonuses)
				.build();
		}

		CombatStyleOption style = player.getCombatStyle();
		AttackType atkType = style != null ? style.getAttackType() : AttackType.CRUSH;
		CombatStance stance = style != null ? style.getStance() : CombatStance.ACCURATE;
		int effectiveSize = monster.getSize() > 0 ? monster.getSize() : Math.max(1, npcSize);
		int speedTicks = computeSpeedWithMonsterOverrides(player, monster);

		if (atkType == AttackType.NONE || checkImmunity(player, monster, atkType, bonuses))
		{
			return DpsResult.builder()
				.targetName(targetName)
				.npcId(npcId)
				.combatLevel(combatLevel)
				.npcSize(effectiveSize)
				.monsterStats(monster)
				.exactMonsterIdMatch(exactMonsterIdMatch)
				.onSlayerTask(onSlayerTask)
				.playerState(player)
				.maxAttackRoll(0)
				.npcDefenceRoll(computeNpcDefenceRoll(player, monster, atkType))
				.dps(0.0)
				.minHit(0)
				.maxHit(0)
				.expectedHit(0.0)
				.accuracy(0.0)
				.attackSpeedTicks(speedTicks)
				.expectedTtkSeconds(0.0)
				.immune(atkType != AttackType.NONE)
				.placeholder(false)
				.activeBonuses(bonuses)
				.build();
		}

		recordStanceAndLevelBoosts(player, atkType, stance, bonuses);
		recordTargetDefenceReductions(monster, bonuses);

		int npcDefRoll = computeNpcDefenceRoll(player, monster, atkType);
		int maxAttackRoll;
		int[] minMax;

		if (atkType.isMelee())
		{
			maxAttackRoll = computeMeleeAttackRoll(player, monster, atkType, stance, onSlayerTask, bonuses);
			minMax = computeMeleeMinMaxHit(player, monster, stance, effectiveSize, onSlayerTask, bonuses);
		}
		else if (atkType == AttackType.RANGED)
		{
			maxAttackRoll = computeRangedAttackRoll(player, monster, stance, onSlayerTask, bonuses);
			minMax = computeRangedMinMaxHit(player, monster, stance, onSlayerTask, bonuses);
		}
		else
		{
			maxAttackRoll = computeMagicAttackRoll(player, monster, stance, onSlayerTask, bonuses);
			minMax = computeMagicMinMaxHit(player, monster, stance, onSlayerTask, bonuses);
		}

		int minHit = Math.max(0, minMax[0]);
		int maxHit = Math.max(minHit, Math.max(0, minMax[1]));

		double accuracy = computeHitChance(player, monster, atkType, maxAttackRoll, npcDefRoll, bonuses);
		ExpectedDamageOutcome outcome = computeExpectedDamageAndDisplayMax(
			player,
			monster,
			atkType,
			effectiveSize,
			accuracy,
			minHit,
			maxHit,
			bonuses
		);

		double expectedDamage = outcome.expectedDamage;
		int displayMaxHit = outcome.displayMaxHit;

		double effectiveSpeedTicks = speedTicks;
		if (atkType.isMelee() && isWearingBloodMoonSet(player))
		{
			// Blood Moon set: 33% chance per accurate hitsplat (Dual macuahuitl hits twice, 2nd conditional on 1st) to reduce attack delay by 1t
			double procChance = (accuracy / 3.0) + (accuracy * accuracy * 2.0 / 9.0);
			effectiveSpeedTicks = Math.max(1.0, speedTicks - procChance);
			addUniqueBonus(bonuses, "Blood Moon Set", "33% chance per accurate hit for -1t attack delay");
		}

		double attackIntervalSec = effectiveSpeedTicks * SECONDS_PER_TICK;
		double dps = attackIntervalSec > 0 ? (expectedDamage / attackIntervalSec) : 0.0;
		int monsterHp = monster.getSkills().getHp();
		double ttk = (dps > 0.0 && monsterHp > 0) ? (monsterHp / dps) : 0.0;

		return DpsResult.builder()
			.targetName(targetName)
			.npcId(npcId)
			.combatLevel(combatLevel)
			.npcSize(effectiveSize)
			.monsterStats(monster)
			.exactMonsterIdMatch(exactMonsterIdMatch)
			.onSlayerTask(onSlayerTask)
			.playerState(player)
			.maxAttackRoll(maxAttackRoll)
			.npcDefenceRoll(npcDefRoll)
			.dps(dps)
			.minHit(minHit)
			.maxHit(displayMaxHit)
			.expectedHit(expectedDamage)
			.accuracy(accuracy)
			.attackSpeedTicks(speedTicks)
			.expectedTtkSeconds(ttk)
			.immune(false)
			.placeholder(false)
			.activeBonuses(bonuses)
			.build();
	}

	private static int computeSpeedWithMonsterOverrides(PlayerState player, MonsterStats monster)
	{
		CombatStance stance = player.getCombatStyle() != null ? player.getCombatStyle().getStance() : CombatStance.NONE;
		// Scurrius Giant rat (7223) 1-tick rat-bone weapons
		if (monster.getId() == 7223 && !stance.isAutocast() && isWearingAny(player, "Bone mace", "Bone shortbow", "Bone staff"))
		{
			return 1;
		}
		return Math.max(1, player.getEffectiveAttackSpeed());
	}

	public static int computeNpcDefenceRoll(PlayerState player, MonsterStats monster, AttackType atkType)
	{
		MonsterStats.Skills sk = monster.getSkills();
		MonsterStats.Defensive def = monster.getDefensive();

		int level = (atkType == AttackType.MAGIC && !USES_DEF_FOR_MAGIC_DEF_IDS.contains(monster.getId()))
			? sk.getMagic()
			: sk.getDef();
		int effectiveLevel = level + 9;

		int bonus;
		switch (atkType)
		{
			case STAB:
				bonus = def.getStab();
				break;
			case SLASH:
				bonus = def.getSlash();
				break;
			case CRUSH:
				bonus = def.getCrush();
				break;
			case MAGIC:
				bonus = def.getMagic();
				break;
			case RANGED:
				RangedDamageType rType = player != null ? player.getRangedDamageType() : RangedDamageType.STANDARD;
				if (rType == RangedDamageType.LIGHT)
				{
					bonus = def.getLight();
				}
				else if (rType == RangedDamageType.HEAVY)
				{
					bonus = def.getHeavy();
				}
				else if (rType == RangedDamageType.MIXED)
				{
					bonus = (def.getLight() + def.getStandard() + def.getHeavy()) / 3;
				}
				else
				{
					bonus = def.getStandard();
				}
				break;
			default:
				bonus = 0;
				break;
		}

		return effectiveLevel * (bonus + 64);
	}

	public static double getNormalAccuracyRoll(int atk, int def)
	{
		if (atk < 0)
		{
			atk = Math.min(0, atk + 2);
		}
		if (def < 0)
		{
			def = Math.min(0, def + 2);
		}

		if (atk >= 0 && def >= 0)
		{
			return stdRoll(atk, def);
		}
		if (atk >= 0)
		{
			return 1.0 - 1.0 / ((-def + 1.0) * (atk + 1.0));
		}
		if (def >= 0)
		{
			return 0.0;
		}
		return stdRoll(-def, -atk);
	}

	private static double stdRoll(double attack, double defence)
	{
		if (attack > defence)
		{
			return 1.0 - ((defence + 2.0) / (2.0 * (attack + 1.0)));
		}
		return attack / (2.0 * (defence + 1.0));
	}

	public static double getFangAccuracyRoll(int atk, int def)
	{
		if (atk < 0)
		{
			atk = Math.min(0, atk + 2);
		}
		if (def < 0)
		{
			def = Math.min(0, def + 2);
		}

		double a = atk;
		double d = def;
		if (atk >= 0 && def >= 0)
		{
			if (a > d)
			{
				return 1.0 - (d + 2.0) * (2.0 * d + 3.0) / ((a + 1.0) * (a + 1.0) * 6.0);
			}
			return a * (4.0 * a + 5.0) / (6.0 * (a + 1.0) * (d + 1.0));
		}
		if (atk >= 0)
		{
			return 1.0 - 1.0 / ((-d + 1.0) * (a + 1.0));
		}
		if (def >= 0)
		{
			return 0.0;
		}
		double ra = -d;
		double rd = -a;
		if (ra < rd)
		{
			return ra * (rd * 6.0 - 2.0 * ra + 5.0) / (6.0 * (rd + 1.0) * (rd + 1.0));
		}
		return 1.0 - (rd + 2.0) * (2.0 * rd + 3.0) / (6.0 * (rd + 1.0) * (ra + 1.0));
	}

	private static double computeHitChance(
		PlayerState player,
		MonsterStats monster,
		AttackType atkType,
		int atkRoll,
		int defRoll,
		List<ActiveBonus> bonuses)
	{
		// Scurrius Giant rat guaranteed hit
		if (monster.getId() == 7223)
		{
			return 1.0;
		}

		double hitChance = getNormalAccuracyRoll(atkRoll, defRoll);

		if (atkType == AttackType.STAB && isWearingFang(player))
		{
			if (TOA_MONSTER_IDS.contains(monster.getId()))
			{
				hitChance = 1.0 - Math.pow(1.0 - hitChance, 2);
				addUniqueBonus(bonuses, "Osmumten's fang (ToA)", "True double accuracy reroll + 15-85% hit clamp");
			}
			else
			{
				hitChance = getFangAccuracyRoll(atkRoll, defRoll);
				addUniqueBonus(bonuses, "Osmumten's fang", "Double accuracy roll + 15-85% hit clamp");
			}
		}

		if (atkType == AttackType.MAGIC && isWearingAny(player, "Brimstone ring"))
		{
			double procChance = getNormalAccuracyRoll(atkRoll, (defRoll * 9) / 10);
			hitChance = 0.75 * hitChance + 0.25 * procChance;
			addUniqueBonus(bonuses, "Brimstone ring", "25% chance to ignore 10% target magic defence");
		}

		if (atkType == AttackType.MAGIC && isWearingAny(player, "Confliction gauntlets"))
		{
			EquippedItem weapon = player.getItem(EquipmentInventorySlot.WEAPON);
			if (weapon == null || !weapon.isTwoHanded())
			{
				double doubleRoll = getFangAccuracyRoll(atkRoll, defRoll);
				hitChance = doubleRoll / (1.0 + doubleRoll - hitChance);
				addUniqueBonus(bonuses, "Confliction gauntlets", "Enhanced double-roll Magic accuracy (1H weapon)");
			}
		}

		return Math.max(0.0, Math.min(1.0, hitChance));
	}

	// =========================================================================
	// MELEE
	// =========================================================================

	private static int computeMeleeAttackRoll(
		PlayerState player,
		MonsterStats monster,
		AttackType atkType,
		CombatStance stance,
		boolean onTask,
		List<ActiveBonus> bonuses)
	{
		int effectiveLevel = player.getBoostedAttack();
		for (OffensivePrayer p : player.getActivePrayers())
		{
			if (p.getMeleeAttackPercent() > 100)
			{
				effectiveLevel = (effectiveLevel * p.getMeleeAttackPercent()) / 100;
				addUniqueBonus(bonuses, "Prayer: " + p.getDisplayName(), p.getSummary());
			}
		}

		effectiveLevel += 8 + stance.getMeleeAttackBonus();

		if (isWearingMeleeVoid(player))
		{
			effectiveLevel = (effectiveLevel * 11) / 10;
			addUniqueBonus(bonuses, "Void Melee Set", "+10% Melee Accuracy & Damage");
		}

		int baseRoll = effectiveLevel * (player.getActiveStyleAttackBonus() + 64);
		int attackRoll = baseRoll;

		boolean slayerEligible = onTask && monster.isSlayerMonster();
		if (isWearingAny(player, "Amulet of avarice") && startsWithName(monster, "Revenant"))
		{
			attackRoll = (attackRoll * 24) / 20;
			addUniqueBonus(bonuses, "Amulet of avarice", "+20% Accuracy & Damage vs Revenants");
		}
		else if (isWearingSalveEnchanted(player) && monster.hasAttribute("undead"))
		{
			attackRoll = (attackRoll * 6) / 5;
			addUniqueBonus(bonuses, "Salve amulet (e)/(ei)", "+20% Accuracy & Damage vs Undead");
		}
		else if (isWearingSalveBase(player) && monster.hasAttribute("undead"))
		{
			attackRoll = (attackRoll * 7) / 6;
			addUniqueBonus(bonuses, "Salve amulet", "+16.67% Accuracy & Damage vs Undead");
		}
		else if (isWearingBlackMaskOrSlayerHelm(player) && slayerEligible)
		{
			attackRoll = (attackRoll * 7) / 6;
			addUniqueBonus(bonuses, "Slayer Helmet / Black Mask", "+16.67% Melee Accuracy & Damage (On Task)");
		}

		if (isWearingTzhaarMeleeWeapon(player) && isWearingObsidianArmour(player))
		{
			attackRoll += baseRoll / 10;
			addUniqueBonus(bonuses, "Obsidian Armour Set", "+10% Accuracy & Damage with TzHaar weapons");
		}

		if (isRevMeleeApplicable(player))
		{
			attackRoll = (attackRoll * 3) / 2;
			addUniqueBonus(bonuses, "Wilderness Chainmace", "+50% Accuracy & Damage in Wilderness");
		}

		if (monster.hasAttribute("demon"))
		{
			if (isWearingAny(player, "Arclight", "Emberlight"))
			{
				int pct = effectiveDemonbanePct(monster, 70);
				attackRoll += (attackRoll * pct) / 100;
				addUniqueBonus(bonuses, "Demonbane (" + player.getWeaponDisplayName() + ")", "+" + pct + "% Accuracy & Damage vs Demons");
			}
			else if (isWearingAny(player, "Silverlight", "Darklight"))
			{
				int pct = effectiveDemonbanePct(monster, 60);
				attackRoll += (attackRoll * pct) / 100;
				addUniqueBonus(bonuses, "Demonbane (" + player.getWeaponDisplayName() + ")", "+" + pct + "% Accuracy & Damage vs Demons");
			}
			else if (isWearingAny(player, "Bone claws", "Burning claws"))
			{
				int pct = effectiveDemonbanePct(monster, 5);
				attackRoll += (attackRoll * pct) / 100;
				addUniqueBonus(bonuses, "Demonbane Claws", "+" + pct + "% Accuracy & Damage vs Demons");
			}
		}

		if (monster.hasAttribute("dragon"))
		{
			if (isWearingAny(player, "Dragon hunter lance"))
			{
				attackRoll = (attackRoll * 6) / 5;
				addUniqueBonus(bonuses, "Dragon hunter lance", "+20% Accuracy & Damage vs Dragons");
			}
			else if (isWearingAny(player, "Dragon hunter wand"))
			{
				attackRoll = (attackRoll * 7) / 4;
				addUniqueBonus(bonuses, "Dragon hunter wand", "+75% Accuracy & +40% Damage vs Dragons");
			}
		}

		if (monster.hasAttribute("kalphite") && isWearingAny(player, "Keris partisan of breaching"))
		{
			attackRoll = (attackRoll * 133) / 100;
			addUniqueBonus(bonuses, "Keris partisan of breaching", "+33% Accuracy & +33% Damage vs Kalphites");
		}

		if (monster.isVampyre())
		{
			if (isWearingAny(player, "Blisterwood flail", "Blisterwood sickle"))
			{
				attackRoll = (attackRoll * 105) / 100;
			}
			else if (isWearingAny(player, "Hallowed flail", "Sunspear"))
			{
				attackRoll = (attackRoll * 125) / 100;
			}
		}

		if (monster.hasAttribute("golem") && isWearingAny(player, "Granite hammer"))
		{
			attackRoll = (attackRoll * 13) / 10;
			addUniqueBonus(bonuses, "Granite hammer (Golembane)", "+30% Accuracy & Damage vs Golems");
		}

		if (atkType == AttackType.CRUSH)
		{
			int inqPieces = countInquisitorBonusUnits(player);
			if (inqPieces > 0)
			{
				attackRoll = (attackRoll * (200 + inqPieces)) / 200;
				double pct = inqPieces * 0.5;
				addUniqueBonus(bonuses, "Inquisitor's Armour", "+" + pct + "% Crush Accuracy & Damage");
			}
		}

		return attackRoll;
	}

	private static int[] computeMeleeMinMaxHit(
		PlayerState player,
		MonsterStats monster,
		CombatStance stance,
		int effectiveSize,
		boolean onTask,
		List<ActiveBonus> bonuses)
	{
		int baseLevel = player.getBoostedStrength();
		int effectiveLevel = baseLevel;
		for (OffensivePrayer p : player.getActivePrayers())
		{
			if (p.getMeleeStrengthPercent() > 100)
			{
				if (p == OffensivePrayer.BURST_OF_STRENGTH && effectiveLevel <= 20)
				{
					effectiveLevel += 1;
				}
				else
				{
					effectiveLevel = (effectiveLevel * p.getMeleeStrengthPercent()) / 100;
				}
				addUniqueBonus(bonuses, "Prayer: " + p.getDisplayName(), p.getSummary());
			}
		}

		if (isWearingAny(player, "Soulreaper axe", "Soulreaper axe (o)"))
		{
			int stacks = Math.max(0, Math.min(5, player.getSoulreaperStacks()));
			if (stacks > 0)
			{
				// +6% of boosted Strength per Soul Stack (up to +30% at 5 stacks), additive with prayer
				int pct = stacks * 6;
				int srBonus = (baseLevel * pct) / 100;
				effectiveLevel += srBonus;
				addUniqueBonus(bonuses, "Soulreaper axe (" + stacks + " stacks)", "+" + pct + "% Strength (+" + srBonus + " eff. Str)");
			}
		}

		effectiveLevel += 8 + stance.getMeleeStrengthBonus();

		if (isWearingMeleeVoid(player))
		{
			effectiveLevel = (effectiveLevel * 11) / 10;
		}

		int strBonus = player.getTotalMeleeStrength();
		if (player.getWeaponCategory() != null
			&& isWearingAny(player, "Keris partisan of amascut")
			&& !TOA_MONSTER_IDS.contains(monster.getId()))
		{
			strBonus -= 22;
		}

		int baseMax = maxHitFromEffective(effectiveLevel, strBonus + 64);
		int minHit = 0;
		int maxHit = baseMax;

		boolean slayerEligible = onTask && monster.isSlayerMonster();
		if (isWearingAny(player, "Amulet of avarice") && startsWithName(monster, "Revenant"))
		{
			maxHit = (maxHit * 24) / 20;
		}
		else if (isWearingSalveEnchanted(player) && monster.hasAttribute("undead"))
		{
			maxHit = (maxHit * 6) / 5;
		}
		else if (isWearingSalveBase(player) && monster.hasAttribute("undead"))
		{
			maxHit = (maxHit * 7) / 6;
		}
		else if (isWearingBlackMaskOrSlayerHelm(player) && slayerEligible)
		{
			maxHit = (maxHit * 7) / 6;
		}

		if (monster.hasAttribute("demon"))
		{
			if (isWearingAny(player, "Arclight", "Emberlight"))
			{
				maxHit += (maxHit * effectiveDemonbanePct(monster, 70)) / 100;
			}
			else if (isWearingAny(player, "Silverlight", "Darklight"))
			{
				maxHit += (maxHit * effectiveDemonbanePct(monster, 60)) / 100;
			}
			else if (isWearingAny(player, "Bone claws", "Burning claws"))
			{
				maxHit += (maxHit * effectiveDemonbanePct(monster, 5)) / 100;
			}
		}

		if (isWearingTzhaarMeleeWeapon(player) && isWearingObsidianArmour(player))
		{
			maxHit += baseMax / 10;
		}

		if (isRevMeleeApplicable(player))
		{
			maxHit = (maxHit * 3) / 2;
		}

		if (monster.hasAttribute("dragon"))
		{
			if (isWearingAny(player, "Dragon hunter lance"))
			{
				maxHit = (maxHit * 6) / 5;
			}
			else if (isWearingAny(player, "Dragon hunter wand"))
			{
				maxHit = (maxHit * 7) / 5;
			}
		}

		if (monster.hasAttribute("kalphite") && isWearingKeris(player))
		{
			int factor = isWearingAny(player, "Keris partisan of amascut") ? 115 : 133;
			maxHit = (maxHit * factor) / 100;
			addUniqueBonus(bonuses, "Keris (Kalphitebane)", "+" + (factor - 100) + "% Damage + 1/51 triple-damage proc");
		}

		if (monster.hasAttribute("leafy") && isWearingAny(player, "Leaf-bladed battleaxe"))
		{
			maxHit = (maxHit * 47) / 40;
			addUniqueBonus(bonuses, "Leaf-bladed battleaxe", "+17.5% Damage vs Leafy monsters");
		}

		if (monster.hasAttribute("golem") && isWearingAny(player, "Granite hammer"))
		{
			maxHit = (maxHit * 13) / 10;
		}

		if (monster.hasAttribute("rat") && isWearingAny(player, "Bone mace"))
		{
			maxHit += 10;
			addUniqueBonus(bonuses, "Bone mace (Ratbane)", "+10 Max Hit vs Rats");
		}

		AttackType atkType = player.getCombatStyle() != null ? player.getCombatStyle().getAttackType() : AttackType.SLASH;
		if (atkType == AttackType.CRUSH)
		{
			int inqPieces = countInquisitorBonusUnits(player);
			if (inqPieces > 0)
			{
				maxHit = (maxHit * (200 + inqPieces)) / 200;
			}
		}

		if (isWearingFang(player))
		{
			int shrink = (maxHit * 3) / 20;
			minHit = shrink;
			maxHit = maxHit - shrink;
		}

		if (isObligatorPassiveActive(player) && effectiveSize >= 2)
		{
			int sizeBonusPct = effectiveSize == 2 ? 20 : 40;
			maxHit = (maxHit * (100 + sizeBonusPct)) / 100;
		}

		return new int[]{minHit, maxHit};
	}

	// =========================================================================
	// RANGED
	// =========================================================================

	private static int computeRangedAttackRoll(
		PlayerState player,
		MonsterStats monster,
		CombatStance stance,
		boolean onTask,
		List<ActiveBonus> bonuses)
	{
		int effectiveLevel = player.getBoostedRanged();
		for (OffensivePrayer p : player.getActivePrayers())
		{
			if (p.getRangedAttackPercent() > 100)
			{
				effectiveLevel = (effectiveLevel * p.getRangedAttackPercent()) / 100;
				addUniqueBonus(bonuses, "Prayer: " + p.getDisplayName(), p.getSummary());
			}
		}

		effectiveLevel += 8 + stance.getRangedAttackBonus();

		if (isWearingRangedVoid(player))
		{
			effectiveLevel = (effectiveLevel * 11) / 10;
			String label = isWearingEliteVoidRobes(player) ? "Elite Void Ranged" : "Void Ranged";
			String desc = isWearingEliteVoidRobes(player) ? "+10% Ranged Acc, +12.5% Ranged Dmg" : "+10% Ranged Acc & Dmg";
			addUniqueBonus(bonuses, label, desc);
		}

		int attackRoll = effectiveLevel * (player.getTotalRangedAttack() + 64);

		if (isWearingCrystalBowOrBowfa(player))
		{
			int crystalUnits = countCrystalArmourUnits(player);
			if (crystalUnits > 0)
			{
				attackRoll = (attackRoll * (20 + crystalUnits)) / 20;
				addUniqueBonus(
					bonuses,
					"Crystal Armour",
					"+" + (crystalUnits * 5) + "% Accuracy & +" + (crystalUnits * 2.5) + "% Damage"
				);
			}
		}

		boolean slayerEligible = onTask && monster.isSlayerMonster();
		if (isWearingAny(player, "Amulet of avarice") && startsWithName(monster, "Revenant"))
		{
			attackRoll = (attackRoll * 24) / 20;
			addUniqueBonus(bonuses, "Amulet of avarice", "+20% Accuracy & Damage vs Revenants");
		}
		else if (isWearingAny(player, "Salve amulet(ei)") && monster.hasAttribute("undead"))
		{
			attackRoll = (attackRoll * 6) / 5;
			addUniqueBonus(bonuses, "Salve amulet(ei)", "+20% Ranged Accuracy & Damage vs Undead");
		}
		else if (isWearingAny(player, "Salve amulet(i)") && monster.hasAttribute("undead"))
		{
			attackRoll = (attackRoll * 7) / 6;
			addUniqueBonus(bonuses, "Salve amulet(i)", "+16.67% Ranged Accuracy & Damage vs Undead");
		}
		else if (isWearingImbuedSlayerHelm(player) && slayerEligible)
		{
			attackRoll = (attackRoll * 23) / 20;
			addUniqueBonus(bonuses, "Slayer Helmet (i) / Black Mask (i)", "+15% Ranged Accuracy & Damage (On Task)");
		}

		if (isWearingAny(player, "Twisted bow"))
		{
			int cap = monster.hasAttribute("xerician") ? 350 : 250;
			int monsterMag = Math.min(cap, Math.max(
				monster.getSkills().getMagic(),
				monster.getOffensive() != null ? monster.getOffensive().getMagic() : 0
			));
			attackRoll = tbowScaling(attackRoll, monsterMag, true);
			addUniqueBonus(bonuses, "Twisted bow", "Scales off target Magic (" + monsterMag + ")");
		}

		if (isRevRangedApplicable(player))
		{
			attackRoll = (attackRoll * 3) / 2;
			addUniqueBonus(bonuses, "Wilderness Bow", "+50% Accuracy & Damage in Wilderness");
		}

		if (monster.hasAttribute("dragon") && isWearingAny(player, "Dragon hunter crossbow", "Dragon hunter crossbow (b)", "Dragon hunter crossbow (t)"))
		{
			attackRoll = (attackRoll * 13) / 10;
			addUniqueBonus(bonuses, "Dragon hunter crossbow", "+30% Accuracy & +25% Damage vs Dragons");
		}

		if (monster.hasAttribute("demon") && isWearingAny(player, "Scorching bow"))
		{
			int pct = effectiveDemonbanePct(monster, 30);
			attackRoll += (attackRoll * pct) / 100;
			addUniqueBonus(bonuses, "Scorching bow (Demonbane)", "+" + pct + "% Accuracy & Damage vs Demons");
		}

		return attackRoll;
	}

	private static int[] computeRangedMinMaxHit(
		PlayerState player,
		MonsterStats monster,
		CombatStance stance,
		boolean onTask,
		List<ActiveBonus> bonuses)
	{
		boolean scalesWithStr = isWearingAny(player, "Eclipse atlatl", "Hunter's spear");
		int effectiveLevel = scalesWithStr ? player.getBoostedStrength() : player.getBoostedRanged();
		if (scalesWithStr)
		{
			addUniqueBonus(bonuses, "Eclipse atlatl", "Ranged damage scales with Melee Strength");
		}

		for (OffensivePrayer p : player.getActivePrayers())
		{
			int pct = scalesWithStr ? p.getMeleeStrengthPercent() : p.getRangedStrengthPercent();
			if (pct > 100)
			{
				if (p == OffensivePrayer.SHARP_EYE && !scalesWithStr && effectiveLevel <= 20)
				{
					effectiveLevel += 1;
				}
				else
				{
					effectiveLevel = (effectiveLevel * pct) / 100;
				}
				addUniqueBonus(bonuses, "Prayer: " + p.getDisplayName(), p.getSummary());
			}
		}

		effectiveLevel += 8 + stance.getRangedAttackBonus();

		if (isWearingRangedVoid(player))
		{
			effectiveLevel = isWearingEliteVoidRobes(player)
				? (effectiveLevel * 9) / 8
				: (effectiveLevel * 11) / 10;
		}

		int strBonus = scalesWithStr ? player.getTotalMeleeStrength() : player.getTotalRangedStrength();
		int maxHit = maxHitFromEffective(effectiveLevel, strBonus + 64);

		if (isWearingCrystalBowOrBowfa(player))
		{
			int crystalUnits = countCrystalArmourUnits(player);
			if (crystalUnits > 0)
			{
				maxHit = (maxHit * (40 + crystalUnits)) / 40;
			}
		}

		boolean needRev = isRevRangedApplicable(player);
		boolean needDragonbane = monster.hasAttribute("dragon") && isWearingAny(player, "Dragon hunter crossbow");
		boolean needDemonbane = monster.hasAttribute("demon") && isWearingAny(player, "Scorching bow");
		boolean slayerEligible = onTask && monster.isSlayerMonster();

		if (isWearingAny(player, "Amulet of avarice") && startsWithName(monster, "Revenant"))
		{
			maxHit = (maxHit * 24) / 20;
		}
		else if ((isWearingAny(player, "Salve amulet(ei)") || (scalesWithStr && isWearingSalveEnchanted(player)))
			&& monster.hasAttribute("undead"))
		{
			maxHit = (maxHit * 6) / 5;
		}
		else if ((isWearingAny(player, "Salve amulet(i)") || (scalesWithStr && isWearingSalveBase(player)))
			&& monster.hasAttribute("undead"))
		{
			maxHit = (maxHit * 7) / 6;
		}
		else if (scalesWithStr && isWearingBlackMaskOrSlayerHelm(player) && slayerEligible)
		{
			maxHit = (maxHit * 7) / 6;
		}
		else if (isWearingImbuedSlayerHelm(player) && slayerEligible)
		{
			int numerator = 23;
			if (needRev)
			{
				needRev = false;
				numerator += 10;
			}
			if (needDragonbane)
			{
				needDragonbane = false;
				numerator += 5;
			}
			if (needDemonbane)
			{
				needDemonbane = false;
				numerator += 6;
			}
			maxHit = (maxHit * numerator) / 20;
		}

		if (isWearingAny(player, "Twisted bow"))
		{
			int cap = monster.hasAttribute("xerician") ? 350 : 250;
			int monsterMag = Math.min(cap, Math.max(
				monster.getSkills().getMagic(),
				monster.getOffensive() != null ? monster.getOffensive().getMagic() : 0
			));
			maxHit = tbowScaling(maxHit, monsterMag, false);
		}

		if (needRev)
		{
			maxHit = (maxHit * 3) / 2;
		}
		if (needDragonbane)
		{
			maxHit = (maxHit * 5) / 4;
		}
		if (needDemonbane)
		{
			maxHit += (maxHit * effectiveDemonbanePct(monster, 30)) / 100;
		}

		if (monster.hasAttribute("rat") && isWearingAny(player, "Bone shortbow"))
		{
			maxHit += 10;
			addUniqueBonus(bonuses, "Bone shortbow (Ratbane)", "+10 Max Hit vs Rats");
		}

		if (isWearingAny(player, "Tonalztics of Ralos"))
		{
			maxHit -= maxHit / 4;
		}

		return new int[]{0, maxHit};
	}

	// =========================================================================
	// MAGIC
	// =========================================================================

	private static int computeMagicAttackRoll(
		PlayerState player,
		MonsterStats monster,
		CombatStance stance,
		boolean onTask,
		List<ActiveBonus> bonuses)
	{
		int effectiveLevel = player.getBoostedMagic();
		for (OffensivePrayer p : player.getActivePrayers())
		{
			if (p.getMagicAttackPercent() > 100)
			{
				effectiveLevel = (effectiveLevel * p.getMagicAttackPercent()) / 100;
				addUniqueBonus(bonuses, "Prayer: " + p.getDisplayName(), p.getSummary());
			}
		}

		if (stance == CombatStance.ACCURATE)
		{
			effectiveLevel += 2;
		}
		effectiveLevel += 9;

		if (isWearingMagicVoid(player))
		{
			effectiveLevel = (effectiveLevel * 29) / 20;
			String label = isWearingEliteVoidRobes(player) ? "Elite Void Magic" : "Void Magic";
			String desc = isWearingEliteVoidRobes(player) ? "+45% Magic Acc, +5% Magic Dmg" : "+45% Magic Accuracy";
			addUniqueBonus(bonuses, label, desc);
		}

		int magicAtkBonus = player.getTotalMagicAttack();
		if (isTumekensShadowActive(player, stance))
		{
			int factor = TOA_MONSTER_IDS.contains(monster.getId()) ? 4 : 3;
			magicAtkBonus *= factor;
			addUniqueBonus(bonuses, "Tumeken's shadow", factor + "x Magic Accuracy & Magic Damage (max 100%)");
		}

		int baseRoll = effectiveLevel * (magicAtkBonus + 64);
		int attackRoll = baseRoll;

		SpellDefinition spell = stance.isAutocast() ? player.getAutocastSpell() : null;
		boolean slayerEligible = onTask && monster.isSlayerMonster();

		int additivePct = 0;
		boolean blackMaskBonus = false;
		if (isWearingAny(player, "Amulet of avarice") && startsWithName(monster, "Revenant"))
		{
			additivePct += 20;
			addUniqueBonus(bonuses, "Amulet of avarice", "+20% Magic Accuracy & Damage vs Revenants");
		}
		else if (isWearingAny(player, "Salve amulet(ei)") && monster.hasAttribute("undead"))
		{
			additivePct += 20;
			addUniqueBonus(bonuses, "Salve amulet(ei)", "+20% Magic Accuracy & Damage vs Undead");
		}
		else if (isWearingAny(player, "Salve amulet(i)") && monster.hasAttribute("undead"))
		{
			additivePct += 15;
			addUniqueBonus(bonuses, "Salve amulet(i)", "+15% Magic Accuracy & Damage vs Undead");
		}
		else if (isWearingImbuedSlayerHelm(player) && slayerEligible)
		{
			blackMaskBonus = true;
			addUniqueBonus(bonuses, "Slayer Helmet (i) / Black Mask (i)", "+15% Magic Accuracy & Damage (On Task)");
		}

		if (spell != null && "standard".equalsIgnoreCase(spell.getSpellbook())
			&& isWearingAny(player, "Smoke battlestaff", "Mystic smoke staff", "Twinflame staff"))
		{
			additivePct += 10;
			addUniqueBonus(bonuses, player.getWeaponDisplayName(), "+10% Accuracy & Damage on Standard spells");
		}

		if (additivePct != 0)
		{
			attackRoll = (attackRoll * (100 + additivePct)) / 100;
		}

		if (monster.hasAttribute("dragon"))
		{
			if (isWearingAny(player, "Dragon hunter wand"))
			{
				attackRoll = (attackRoll * 7) / 4;
				addUniqueBonus(bonuses, "Dragon hunter wand", "+75% Magic Accuracy & +40% Magic Damage vs Dragons");
			}
			else if (isWearingAny(player, "Dragon hunter lance"))
			{
				attackRoll = (attackRoll * 6) / 5;
			}
			else if (isWearingAny(player, "Dragon hunter crossbow", "Dragon hunter crossbow (b)", "Dragon hunter crossbow (t)"))
			{
				attackRoll = (attackRoll * 13) / 10;
			}
		}

		if (blackMaskBonus)
		{
			attackRoll = (attackRoll * 23) / 20;
		}

		if (spell != null && spell.getName() != null && spell.getName().contains("Demonbane") && monster.hasAttribute("demon"))
		{
			int dbPct = player.isMarkOfDarknessActive() ? 40 : 20;
			if (isWearingAny(player, "Purging staff"))
			{
				dbPct *= 2;
				addUniqueBonus(bonuses, "Purging staff", "Doubles Demonbane spell bonuses");
			}
			int effPct = effectiveDemonbanePct(monster, dbPct);
			attackRoll += (attackRoll * effPct) / 100;
			addUniqueBonus(bonuses, spell.getName(), "+" + effPct + "% Magic Accuracy vs Demons");
		}

		if (isRevMagicApplicable(player))
		{
			attackRoll = (attackRoll * 3) / 2;
			addUniqueBonus(bonuses, "Wilderness Sceptre", "+50% Magic Accuracy & Damage in Wilderness");
		}

		if (spell != null && "water".equalsIgnoreCase(spell.getElement()) && isChargedTome(player, "Tome of water"))
		{
			attackRoll = (attackRoll * 6) / 5;
		}

		if (spell != null && spell.getElement() != null
			&& monster.getWeakness() != null
			&& spell.getElement().equalsIgnoreCase(monster.getWeakness().getElement())
			&& monster.getWeakness().getSeverity() > 0)
		{
			int sev = monster.getWeakness().getSeverity();
			attackRoll += (baseRoll * sev) / 100;
			addUniqueBonus(
				bonuses,
				"Elemental Weakness (" + spell.getName() + ")",
				"+" + sev + "% Magic Accuracy & Base Spell Damage"
			);
		}

		return attackRoll;
	}

	private static int[] computeMagicMinMaxHit(
		PlayerState player,
		MonsterStats monster,
		CombatStance stance,
		boolean onTask,
		List<ActiveBonus> bonuses)
	{
		int magicLevel = player.getBoostedMagic();
		SpellDefinition spell = stance.isAutocast() ? player.getAutocastSpell() : null;
		boolean slayerEligible = onTask && monster.isSlayerMonster();

		int maxHit = 0;
		if (stance.isAutocast())
		{
			if (spell == null)
			{
				return new int[]{0, 0};
			}
			if ("Magic Dart".equalsIgnoreCase(spell.getName()))
			{
				if (isWearingAny(player, "Slayer's staff (e)") && slayerEligible)
				{
					maxHit = 13 + magicLevel / 6;
					addUniqueBonus(bonuses, "Slayer's staff (e)", "Boosted Magic Dart on Slayer task");
				}
				else
				{
					maxHit = 10 + magicLevel / 10;
				}
			}
			else
			{
				maxHit = getScaledSpellBaseMaxHit(spell, player.getBaseMagic());
			}
		}
		else
		{
			maxHit = getPoweredWeaponBaseMaxHit(player, magicLevel);
		}

		if (maxHit <= 0)
		{
			return new int[]{0, 0};
		}

		if (spell != null && spell.getName() != null
			&& spell.getName().toLowerCase(Locale.ROOT).contains("bolt")
			&& isWearingAny(player, "Chaos gauntlets"))
		{
			maxHit += 3;
			addUniqueBonus(bonuses, "Chaos gauntlets", "+3 Base Max Hit on Bolt spells");
		}

		if (spell != null && isGodSpellChargeApplicable(player, spell))
		{
			maxHit += 10;
			addUniqueBonus(bonuses, "Charge + God Cape", "+10 Base Max Hit on " + spell.getName());
		}

		int baseSpellMax = maxHit;
		int magicDmgTenths = player.getTotalMagicDamageTenths();
		if (isTumekensShadowActive(player, stance))
		{
			int factor = TOA_MONSTER_IDS.contains(monster.getId()) ? 4 : 3;
			magicDmgTenths = Math.min(1000, magicDmgTenths * factor);
		}

		if (spell != null && "standard".equalsIgnoreCase(spell.getSpellbook())
			&& isWearingAny(player, "Smoke battlestaff", "Mystic smoke staff", "Twinflame staff"))
		{
			magicDmgTenths += 100;
		}

		boolean blackMaskBonus = false;
		if (isWearingAny(player, "Salve amulet(ei)") && monster.hasAttribute("undead"))
		{
			magicDmgTenths += 200;
		}
		else if (isWearingAny(player, "Salve amulet(i)") && monster.hasAttribute("undead"))
		{
			magicDmgTenths += 150;
		}
		else if (isWearingAny(player, "Amulet of avarice") && startsWithName(monster, "Revenant"))
		{
			magicDmgTenths += 200;
		}
		else if (isWearingImbuedSlayerHelm(player) && slayerEligible)
		{
			blackMaskBonus = true;
		}

		for (OffensivePrayer p : player.getActivePrayers())
		{
			if (p.getMagicDamageTenths() > 0)
			{
				magicDmgTenths += p.getMagicDamageTenths();
				addUniqueBonus(bonuses, "Prayer: " + p.getDisplayName(), p.getSummary());
			}
		}

		maxHit += (maxHit * magicDmgTenths) / 1000;

		if (blackMaskBonus)
		{
			maxHit = (maxHit * 23) / 20;
		}

		if (monster.hasAttribute("dragon"))
		{
			if (isWearingAny(player, "Dragon hunter wand"))
			{
				maxHit = (maxHit * 7) / 5;
			}
			else if (isWearingAny(player, "Dragon hunter lance"))
			{
				maxHit = (maxHit * 6) / 5;
			}
			else if (isWearingAny(player, "Dragon hunter crossbow", "Dragon hunter crossbow (b)", "Dragon hunter crossbow (t)"))
			{
				maxHit = (maxHit * 5) / 4;
			}
		}

		if (isRevMagicApplicable(player))
		{
			maxHit = (maxHit * 3) / 2;
		}

		if (spell != null && spell.getElement() != null
			&& monster.getWeakness() != null
			&& spell.getElement().equalsIgnoreCase(monster.getWeakness().getElement())
			&& monster.getWeakness().getSeverity() > 0)
		{
			maxHit += (baseSpellMax * monster.getWeakness().getSeverity()) / 100;
		}

		if (spell != null && spell.getElement() != null)
		{
			String el = spell.getElement().toLowerCase(Locale.ROOT);
			if (("fire".equals(el) && isChargedTome(player, "Tome of fire"))
				|| ("water".equals(el) && isChargedTome(player, "Tome of water"))
				|| ("earth".equals(el) && isChargedTome(player, "Tome of earth")))
			{
				maxHit = (maxHit * 11) / 10;
				addUniqueBonus(bonuses, "Elemental Tome", "+10% Elemental Spell Damage");
			}
		}

		return new int[]{0, maxHit};
	}

	private static int getScaledSpellBaseMaxHit(SpellDefinition spell, int baseMagicLevel)
	{
		if (spell.getElement() == null || spell.getName() == null)
		{
			return spell.getMaxHit();
		}

		String[] parts = spell.getName().split(" ");
		if (parts.length < 2)
		{
			return spell.getMaxHit();
		}

		switch (parts[1])
		{
			case "Strike":
				if (baseMagicLevel >= 13) return 8;
				if (baseMagicLevel >= 9) return 6;
				if (baseMagicLevel >= 5) return 4;
				return 2;
			case "Bolt":
				if (baseMagicLevel >= 35) return 12;
				if (baseMagicLevel >= 29) return 11;
				if (baseMagicLevel >= 23) return 10;
				return 9;
			case "Blast":
				if (baseMagicLevel >= 59) return 16;
				if (baseMagicLevel >= 53) return 15;
				if (baseMagicLevel >= 47) return 14;
				return 13;
			case "Wave":
				if (baseMagicLevel >= 75) return 20;
				if (baseMagicLevel >= 70) return 19;
				if (baseMagicLevel >= 65) return 18;
				return 17;
			case "Surge":
				if (baseMagicLevel >= 95) return 24;
				if (baseMagicLevel >= 90) return 23;
				if (baseMagicLevel >= 85) return 22;
				return 21;
			default:
				return spell.getMaxHit();
		}
	}

	private static int getPoweredWeaponBaseMaxHit(PlayerState player, int magicLevel)
	{
		if (isWearingAny(player, "Tumeken's shadow"))
		{
			return Math.max(1, magicLevel / 3 + 1);
		}
		if (isWearingAny(player, "Sanguinesti staff", "Holy sanguinesti staff"))
		{
			return Math.max(1, magicLevel / 3);
		}
		if (isWearingAny(player, "Trident of the swamp", "Trident of the swamp (e)", "Dawnbringer"))
		{
			return Math.max(1, magicLevel / 3 - 2);
		}
		if (isWearingAny(player, "Trident of the seas", "Trident of the seas (e)", "Trident of the seas (full)"))
		{
			return Math.max(1, magicLevel / 3 - 5);
		}
		if (isWearingAny(player, "Accursed sceptre", "Eye of Ayak"))
		{
			return Math.max(1, magicLevel / 3 - 6);
		}
		if (isWearingAny(player, "Zorya's tome"))
		{
			return Math.max(1, magicLevel / 3 - 10);
		}
		if (isWearingAny(player, "Thammaron's sceptre"))
		{
			return Math.max(1, magicLevel / 3 - 8);
		}
		if (isWearingAny(player, "Warped sceptre"))
		{
			return Math.max(1, (8 * magicLevel + 96) / 37);
		}
		if (isWearingAny(player, "Bone staff"))
		{
			return Math.max(1, magicLevel / 3 - 5) + 10;
		}
		if (isWearingAny(player, "Starter staff"))
		{
			return 8;
		}
		if (isWearingAny(player, "Crystal staff (basic)", "Corrupted staff (basic)"))
		{
			return 23;
		}
		if (isWearingAny(player, "Crystal staff (attuned)", "Corrupted staff (attuned)"))
		{
			return 31;
		}
		if (isWearingAny(player, "Crystal staff (perfected)", "Corrupted staff (perfected)"))
		{
			return 39;
		}
		if (isWearingAny(player, "Swamp lizard"))
		{
			return maxHitFromEffective(magicLevel, 56 + 64);
		}
		if (isWearingAny(player, "Orange salamander"))
		{
			return maxHitFromEffective(magicLevel, 59 + 64);
		}
		if (isWearingAny(player, "Red salamander"))
		{
			return maxHitFromEffective(magicLevel, 77 + 64);
		}
		if (isWearingAny(player, "Black salamander"))
		{
			return maxHitFromEffective(magicLevel, 92 + 64);
		}
		if (isWearingAny(player, "Tecu salamander"))
		{
			return maxHitFromEffective(magicLevel, 104 + 64);
		}
		return 0;
	}

	// =========================================================================
	// EXPECTED HIT DISTRIBUTION & POST-ROLL MODIFIERS
	// =========================================================================

	private static final class ExpectedDamageOutcome
	{
		final double expectedDamage;
		final int displayMaxHit;

		ExpectedDamageOutcome(double expectedDamage, int displayMaxHit)
		{
			this.expectedDamage = expectedDamage;
			this.displayMaxHit = displayMaxHit;
		}
	}

	private static ExpectedDamageOutcome computeExpectedDamageAndDisplayMax(
		PlayerState player,
		MonsterStats monster,
		AttackType atkType,
		int monsterSize,
		double accuracy,
		int minHit,
		int maxHit,
		List<ActiveBonus> bonuses)
	{
		if (maxHit <= 0 || accuracy <= 0.0)
		{
			return new ExpectedDamageOutcome(0.0, 0);
		}

		// Build list of hitsplat [min, max] ranges for this attack
		List<int[]> splats = new ArrayList<>();
		boolean dualMacuahuitlDependent = false;

		if (atkType.isMelee() && isWearingScythe(player))
		{
			int hits = Math.min(3, Math.max(1, monsterSize));
			for (int i = 0; i < hits; i++)
			{
				int splatMax = maxHit / (1 << i);
				splats.add(new int[]{minHit, Math.max(minHit, splatMax)});
			}
			addUniqueBonus(bonuses, "Scythe of vitur", hits + " hitsplat(s) vs " + monsterSize + "x" + monsterSize + " target");
		}
		else if (atkType.isMelee() && isWearingAny(player, "Dual macuahuitl"))
		{
			int first = maxHit / 2;
			int second = maxHit - first;
			splats.add(new int[]{minHit, Math.max(minHit, first)});
			splats.add(new int[]{minHit, Math.max(minHit, second)});
			dualMacuahuitlDependent = true;
			addUniqueBonus(bonuses, "Dual macuahuitl", "Two-hit attack (2nd hit requires 1st to land)");
		}
		else if (atkType.isMelee() && isWearingAny(player, "Torag's hammers", "Sulphur blades", "Glacial temotli", "Earthbound tecpatl"))
		{
			int first = maxHit / 2;
			int second = maxHit - first;
			splats.add(new int[]{minHit, Math.max(minHit, first)});
			splats.add(new int[]{minHit, Math.max(minHit, second)});
			addUniqueBonus(bonuses, player.getWeaponDisplayName(), "Independent two-hit melee attack");
		}
		else if (atkType == AttackType.RANGED && isWearingAny(player, "Dark bow"))
		{
			splats.add(new int[]{minHit, maxHit});
			splats.add(new int[]{minHit, maxHit});
			addUniqueBonus(bonuses, "Dark bow", "Fires 2 arrows per attack");
		}
		else if (atkType == AttackType.RANGED && isWearingAny(player, "Tonalztics of Ralos")
			&& isWeaponCharged(player))
		{
			splats.add(new int[]{minHit, maxHit});
			splats.add(new int[]{minHit, maxHit});
			addUniqueBonus(bonuses, "Tonalztics of Ralos", "2 hitsplats at 75% max hit each");
		}
		else
		{
			splats.add(new int[]{minHit, maxHit});
		}

		boolean dharok = atkType.isMelee() && isWearingDharok(player);
		if (dharok)
		{
			int missing = Math.max(0, player.getBaseHitpoints() - player.getBoostedHitpoints());
			double mult = 1.0 + (missing * player.getBaseHitpoints()) / 10000.0;
			addUniqueBonus(bonuses, "Dharok's Set", String.format(Locale.ROOT, "%.2fx Melee Damage (%d/%d HP)", mult, player.getBoostedHitpoints(), player.getBaseHitpoints()));
		}

		boolean bneckObsidian = atkType.isMelee() && isWearingBerserkerNecklace(player) && isWearingTzhaarMeleeWeapon(player);
		if (bneckObsidian)
		{
			addUniqueBonus(bonuses, "Berserker necklace", "+20% Damage with TzHaar melee weapons");
		}

		boolean kerisProc = atkType.isMelee() && monster.hasAttribute("kalphite") && isWearingKeris(player);
		SpellDefinition spell = player.getCombatStyle() != null && player.getCombatStyle().getStance().isAutocast()
			? player.getAutocastSpell()
			: null;
		boolean markDemonbane = atkType == AttackType.MAGIC
			&& player.isMarkOfDarknessActive()
			&& spell != null && spell.getName() != null && spell.getName().contains("Demonbane")
			&& monster.hasAttribute("demon");
		int markDemonbanePct = isWearingAny(player, "Purging staff") ? 50 : 25;
		if (markDemonbane)
		{
			int eff = (markDemonbanePct * demonbaneVulnerability(monster)) / 100;
			addUniqueBonus(bonuses, "Mark of Darkness", "+" + eff + "% Demonbane Spell Damage");
		}

		boolean twinflameEcho = atkType == AttackType.MAGIC
			&& spell != null
			&& "standard".equalsIgnoreCase(spell.getSpellbook())
			&& isWearingAny(player, "Twinflame staff")
			&& (spell.getName().contains("Bolt") || spell.getName().contains("Blast") || spell.getName().contains("Wave"));
		if (twinflameEcho)
		{
			addUniqueBonus(bonuses, "Twinflame staff", "40% echo second hitsplat on Bolt/Blast/Wave");
		}

		boolean corpHalf = "Corporeal Beast".equalsIgnoreCase(monster.getName()) && !isCorpbane(player, atkType);
		if (corpHalf)
		{
			addUniqueBonus(bonuses, "Corporeal Beast Reduction", "50% damage penalty (non-Corpbane weapon)");
		}

		boolean zulrahCap = "Zulrah".equalsIgnoreCase(monster.getName());
		int flatArmour = (atkType != AttackType.MAGIC && monster.getDefensive() != null)
			? monster.getDefensive().getFlatArmour()
			: 0;
		if (flatArmour != 0)
		{
			String sign = flatArmour > 0 ? ("-" + flatArmour) : ("+" + (-flatArmour));
			addUniqueBonus(bonuses, "Target Flat Armour", sign + " damage per accurate hitsplat");
		}

		boolean obligatorPassive = atkType.isMelee() && isObligatorPassiveActive(player);
		int obligatorRolls = 1;
		if (obligatorPassive)
		{
			MonsterStats.Defensive mDef = monster.getDefensive();
			obligatorRolls = 2
				+ (mDef != null && mDef.getStab() > mDef.getCrush() ? 1 : 0)
				+ (mDef != null && mDef.getSlash() > mDef.getCrush() ? 1 : 0);
			String sizeNote = monsterSize >= 3 ? "+40% Max Hit (3x3+), " : (monsterSize == 2 ? "+20% Max Hit (2x2), " : "");
			addUniqueBonus(bonuses, "Obligator (Thrust)", sizeNote + "best of " + obligatorRolls + " damage rolls");
		}

		boolean veracsSet = atkType.isMelee() && isWearingVeracs(player);
		if (veracsSet)
		{
			addUniqueBonus(bonuses, "Verac's Set", "25% chance to ignore defence and deal +1 damage");
		}

		boolean karilsDamned = atkType == AttackType.RANGED && isWearingKarilsWithDamned(player);
		if (karilsDamned)
		{
			addUniqueBonus(bonuses, "Karil's + Amulet of the Damned", "25% chance for an extra 50% damage hit");
		}

		boolean ahrimsDamned = atkType == AttackType.MAGIC && isWearingAhrimsWithDamned(player);
		if (ahrimsDamned)
		{
			addUniqueBonus(bonuses, "Ahrim's + Amulet of the Damned", "25% chance for +30% Magic damage");
		}

		double totalExpected = 0.0;
		int totalDisplayMax = 0;

		for (int sIdx = 0; sIdx < splats.size(); sIdx++)
		{
			int sMin = splats.get(sIdx)[0];
			int sMax = splats.get(sIdx)[1];
			int count = sMax - sMin + 1;
			double splatAcc = (dualMacuahuitlDependent && sIdx == 1) ? (accuracy * accuracy) : accuracy;

			double sumGivenHit = 0.0;
			double sumVeracProc = 0.0;
			int splatDisplayMax = 0;

			for (int roll = sMin; roll <= sMax; roll++)
			{
				double weight;
				if (obligatorPassive && obligatorRolls > 1 && sMin == 0 && sMax >= 0)
				{
					// Exact PMF of max of k independent uniform rolls on [0..sMax]
					double pHi = Math.pow((roll + 1.0) / count, obligatorRolls);
					double pLo = Math.pow((double) roll / count, obligatorRolls);
					weight = pHi - pLo;
				}
				else
				{
					weight = 1.0 / count;
				}

				if (kerisProc)
				{
					double normal = transformSingleRoll(roll, dharok, player, bneckObsidian, markDemonbane, markDemonbanePct, monster, twinflameEcho, corpHalf, zulrahCap, flatArmour);
					double triple = transformSingleRoll(roll * 3, dharok, player, bneckObsidian, markDemonbane, markDemonbanePct, monster, twinflameEcho, corpHalf, zulrahCap, flatArmour);
					sumGivenHit += weight * ((50.0 / 51.0) * normal + (1.0 / 51.0) * triple);
					splatDisplayMax = Math.max(splatDisplayMax, maxSingleRoll(roll, dharok, player, bneckObsidian, markDemonbane, markDemonbanePct, monster, twinflameEcho, corpHalf, zulrahCap, flatArmour));
				}
				else
				{
					double baseDmg = transformSingleRoll(roll, dharok, player, bneckObsidian, markDemonbane, markDemonbanePct, monster, twinflameEcho, corpHalf, zulrahCap, flatArmour);
					if (karilsDamned)
					{
						double extraHit = transformSingleRoll(roll / 2, false, player, false, false, 0, monster, false, corpHalf, zulrahCap, flatArmour);
						sumGivenHit += weight * (baseDmg + 0.25 * extraHit);
					}
					else if (ahrimsDamned)
					{
						double boostedDmg = transformSingleRoll((roll * 13) / 10, false, player, false, markDemonbane, markDemonbanePct, monster, twinflameEcho, corpHalf, zulrahCap, flatArmour);
						sumGivenHit += weight * (0.75 * baseDmg + 0.25 * boostedDmg);
					}
					else
					{
						sumGivenHit += weight * baseDmg;
					}
					splatDisplayMax = Math.max(splatDisplayMax, maxSingleRoll(roll, dharok, player, bneckObsidian, markDemonbane, markDemonbanePct, monster, twinflameEcho, corpHalf, zulrahCap, flatArmour));
				}

				if (veracsSet)
				{
					double veracHit = applyNpcPostModifiers(Math.max(1, roll + 1), corpHalf, zulrahCap, flatArmour);
					sumVeracProc += weight * veracHit;
					splatDisplayMax = Math.max(splatDisplayMax, maxNpcPostModifiers(Math.max(1, roll + 1), corpHalf, zulrahCap, flatArmour));
				}
			}

			if (veracsSet)
			{
				totalExpected += 0.25 * sumVeracProc + 0.75 * splatAcc * sumGivenHit;
			}
			else
			{
				totalExpected += splatAcc * sumGivenHit;
			}
			totalDisplayMax += splatDisplayMax;
		}

		return new ExpectedDamageOutcome(totalExpected, totalDisplayMax);
	}

	private static double transformSingleRoll(
		int rawRoll,
		boolean dharok,
		PlayerState player,
		boolean bneckObsidian,
		boolean markDemonbane,
		int markPct,
		MonsterStats monster,
		boolean twinflameEcho,
		boolean corpHalf,
		boolean zulrahCap,
		int flatArmour)
	{
		int d = applyPreClampRollModifiers(rawRoll, dharok, player, bneckObsidian, markDemonbane, markPct, monster);
		// Accurate 0 -> 1 clamp
		d = Math.max(1, d);

		if (twinflameEcho)
		{
			int echo = (d * 4) / 10;
			return applyNpcPostModifiers(d, corpHalf, zulrahCap, flatArmour)
				+ applyNpcPostModifiers(echo, corpHalf, zulrahCap, flatArmour);
		}

		return applyNpcPostModifiers(d, corpHalf, zulrahCap, flatArmour);
	}

	private static int maxSingleRoll(
		int rawRoll,
		boolean dharok,
		PlayerState player,
		boolean bneckObsidian,
		boolean markDemonbane,
		int markPct,
		MonsterStats monster,
		boolean twinflameEcho,
		boolean corpHalf,
		boolean zulrahCap,
		int flatArmour)
	{
		int d = applyPreClampRollModifiers(rawRoll, dharok, player, bneckObsidian, markDemonbane, markPct, monster);
		d = Math.max(1, d);
		int first = maxNpcPostModifiers(d, corpHalf, zulrahCap, flatArmour);
		if (twinflameEcho)
		{
			int echo = maxNpcPostModifiers((d * 4) / 10, corpHalf, zulrahCap, flatArmour);
			return first + echo;
		}
		return first;
	}

	private static int applyPreClampRollModifiers(
		int d,
		boolean dharok,
		PlayerState player,
		boolean bneckObsidian,
		boolean markDemonbane,
		int markPct,
		MonsterStats monster)
	{
		if (markDemonbane)
		{
			int inner = (d * markPct) / 100;
			d += (inner * demonbaneVulnerability(monster)) / 100;
		}
		if (dharok)
		{
			int maxHp = player.getBaseHitpoints();
			int curHp = Math.min(maxHp, player.getBoostedHitpoints());
			d = (d * (10000 + (maxHp - curHp) * maxHp)) / 10000;
		}
		if (bneckObsidian)
		{
			d = (d * 6) / 5;
		}
		return d;
	}

	private static double applyNpcPostModifiers(int d, boolean corpHalf, boolean zulrahCap, int flatArmour)
	{
		if (corpHalf)
		{
			d = d / 2;
		}
		if (zulrahCap && d > 50)
		{
			// Rerolls uniformly into 45..50 (expected = 47.5 before flat armour)
			double sum = 0.0;
			for (int r = 45; r <= 50; r++)
			{
				sum += Math.max(0, r - flatArmour);
			}
			return sum / 6.0;
		}
		return Math.max(0, d - flatArmour);
	}

	private static int maxNpcPostModifiers(int d, boolean corpHalf, boolean zulrahCap, int flatArmour)
	{
		if (corpHalf)
		{
			d = d / 2;
		}
		if (zulrahCap && d > 50)
		{
			d = 50;
		}
		return Math.max(0, d - flatArmour);
	}

	// =========================================================================
	// IMMUNITY & HELPER CHECKS
	// =========================================================================

	private static boolean checkImmunity(
		PlayerState player,
		MonsterStats monster,
		AttackType atkType,
		List<ActiveBonus> bonuses)
	{
		int id = monster.getId();
		if (atkType == AttackType.MAGIC && IMMUNE_TO_MAGIC_IDS.contains(id))
		{
			bonuses.add(new ActiveBonus("Target Immunity", "Immune to Magic attacks"));
			return true;
		}
		if (atkType == AttackType.RANGED && IMMUNE_TO_RANGED_IDS.contains(id))
		{
			bonuses.add(new ActiveBonus("Target Immunity", "Immune to Ranged attacks"));
			return true;
		}
		if (atkType.isMelee() && IMMUNE_TO_MELEE_IDS.contains(id))
		{
			boolean zulrahHalberd = (id == 2042 || id == 2043 || id == 2044)
				&& player.getWeaponCategory() == EquipmentCategory.POLEARM;
			if (!zulrahHalberd)
			{
				bonuses.add(new ActiveBonus("Target Immunity", "Immune to Melee (out of reach)"));
				return true;
			}
		}
		if (monster.hasAttribute("leafy") && !isLeafBladedCapable(player, atkType))
		{
			bonuses.add(new ActiveBonus("Target Immunity", "Requires Leaf-bladed weapon, Broad ammo, or Magic Dart"));
			return true;
		}
		if (monster.hasAttribute("vampyre3") && !isWearingAny(player, "Blisterwood flail", "Hallowed flail", "Blisterwood sickle", "Blisterwood stake", "Sunspear"))
		{
			bonuses.add(new ActiveBonus("Target Immunity", "Tier-3 Vampyre requires Blisterwood / Sunspear"));
			return true;
		}
		if (!monster.hasAttribute("rat") && isWearingAny(player, "Bone mace", "Bone shortbow", "Bone staff"))
		{
			bonuses.add(new ActiveBonus("Weapon Restriction", "Rat-bone weapons only deal damage to Rats"));
			return true;
		}
		return false;
	}

	private static void recordStanceAndLevelBoosts(
		PlayerState player,
		AttackType atkType,
		CombatStance stance,
		List<ActiveBonus> bonuses)
	{
		if (atkType.isMelee())
		{
			if (stance == CombatStance.ACCURATE)
			{
				addUniqueBonus(bonuses, "Style: Accurate", "+3 Effective Attack");
			}
			else if (stance == CombatStance.AGGRESSIVE)
			{
				addUniqueBonus(bonuses, "Style: Aggressive", "+3 Effective Strength");
			}
			else if (stance == CombatStance.CONTROLLED)
			{
				addUniqueBonus(bonuses, "Style: Controlled", "+1 Effective Attack & Strength");
			}
			addStatDelta(bonuses, "Attack Boost", player.getBoostedAttack(), player.getBaseAttack());
			addStatDelta(bonuses, "Strength Boost", player.getBoostedStrength(), player.getBaseStrength());
		}
		else if (atkType == AttackType.RANGED)
		{
			if (stance == CombatStance.ACCURATE)
			{
				addUniqueBonus(bonuses, "Style: Accurate", "+3 Effective Ranged");
			}
			else if (stance == CombatStance.RAPID)
			{
				addUniqueBonus(bonuses, "Style: Rapid", "-1 tick Attack Speed");
			}
			addStatDelta(bonuses, "Ranged Boost", player.getBoostedRanged(), player.getBaseRanged());
		}
		else if (atkType == AttackType.MAGIC)
		{
			if (stance == CombatStance.ACCURATE)
			{
				addUniqueBonus(bonuses, "Style: Accurate", "+2 Effective Magic Accuracy");
			}
			else if (stance.isAutocast() && player.getAutocastSpell() != null)
			{
				String modeLabel = stance == CombatStance.DEFENSIVE_AUTOCAST ? "Defensive Autocast" : "Autocast";
				addUniqueBonus(bonuses, "Spell: " + player.getAutocastSpell().getName(), modeLabel);
			}
			addStatDelta(bonuses, "Magic Boost", player.getBoostedMagic(), player.getBaseMagic());
		}
	}

	private static void recordTargetDefenceReductions(MonsterStats monster, List<ActiveBonus> bonuses)
	{
		if (monster == null || monster.getSkills() == null)
		{
			return;
		}
		if (monster.getDrainedDef() > 0)
		{
			int effDef = monster.getSkills().getDef();
			int baseDef = effDef + monster.getDrainedDef();
			addUniqueBonus(bonuses, "Target Def Drained", "-" + monster.getDrainedDef() + " (" + effDef + "/" + baseDef + ")");
		}
		if (monster.getDrainedMagic() > 0)
		{
			int effMag = monster.getSkills().getMagic();
			int baseMag = effMag + monster.getDrainedMagic();
			addUniqueBonus(bonuses, "Target Mag Drained", "-" + monster.getDrainedMagic() + " (" + effMag + "/" + baseMag + ")");
		}
		if (monster.getDrainedMagicDef() > 0 && monster.getDefensive() != null)
		{
			int effMagDef = monster.getDefensive().getMagic();
			int baseMagDef = effMagDef + monster.getDrainedMagicDef();
			addUniqueBonus(bonuses, "Target Mag Def Drained", "-" + monster.getDrainedMagicDef() + " (" + effMagDef + "/" + baseMagDef + ")");
		}
	}

	private static void addStatDelta(List<ActiveBonus> bonuses, String name, int boosted, int base)
	{
		int delta = boosted - base;
		if (delta > 0)
		{
			addUniqueBonus(bonuses, name, "+" + delta + " (" + boosted + "/" + base + ")");
		}
		else if (delta < 0)
		{
			addUniqueBonus(bonuses, name.replace("Boost", "Drain"), delta + " (" + boosted + "/" + base + ")");
		}
	}

	private static void addUniqueBonus(List<ActiveBonus> bonuses, String source, String effect)
	{
		for (ActiveBonus existing : bonuses)
		{
			if (existing.getSource().equals(source))
			{
				return;
			}
		}
		bonuses.add(new ActiveBonus(source, effect));
	}

	private static int maxHitFromEffective(int effectiveLevel, int gearBonusPlus64)
	{
		return (effectiveLevel * gearBonusPlus64 + 320) / 640;
	}

	private static int tbowScaling(int current, int magic, boolean accuracyMode)
	{
		int factor = accuracyMode ? 10 : 14;
		int base = accuracyMode ? 140 : 250;
		int clamp = accuracyMode ? 140 : 250;

		int t2 = (3 * magic - factor) / 100;
		int diff = (3 * magic) / 10 - (10 * factor);
		int t3 = (diff * diff) / 100;
		int bonus = Math.max(0, Math.min(clamp, base + t2 - t3));
		return (current * bonus) / 100;
	}

	private static int demonbaneVulnerability(MonsterStats monster)
	{
		String name = monster.getName() != null ? monster.getName() : "";
		if ("Duke Sucellus".equalsIgnoreCase(name))
		{
			return 70;
		}
		if (monster.getId() == 7584 || monster.getId() == 7585)
		{
			return 115;
		}
		if (monster.getId() == 14179)
		{
			return 200;
		}
		if ("Yama".equalsIgnoreCase(name))
		{
			return 120;
		}
		return 100;
	}

	private static int effectiveDemonbanePct(MonsterStats monster, int weaponPct)
	{
		return (weaponPct * demonbaneVulnerability(monster)) / 100;
	}

	private static boolean isWearingAny(PlayerState player, String... names)
	{
		if (player == null || player.getEquipment() == null)
		{
			return false;
		}
		for (EquippedItem item : player.getEquipment().values())
		{
			if (item == null)
			{
				continue;
			}
			String raw = item.getName();
			String canonical = item.getCanonicalName();
			for (String target : names)
			{
				if ((canonical != null && canonical.equalsIgnoreCase(target))
					|| (raw != null && raw.equalsIgnoreCase(target)))
				{
					return true;
				}
			}
		}
		return false;
	}

	private static boolean isWearingVoidRobes(PlayerState player)
	{
		return isWearingAny(player, "Void knight top", "Void knight top (or)", "Elite void top", "Elite void top (or)")
			&& isWearingAny(player, "Void knight robe", "Void knight robe (or)", "Elite void robe", "Elite void robe (or)")
			&& isWearingAny(player, "Void knight gloves");
	}

	private static boolean isWearingEliteVoidRobes(PlayerState player)
	{
		return isWearingAny(player, "Elite void top", "Elite void top (or)")
			&& isWearingAny(player, "Elite void robe", "Elite void robe (or)")
			&& isWearingAny(player, "Void knight gloves");
	}

	private static boolean isWearingMeleeVoid(PlayerState player)
	{
		return isWearingVoidRobes(player) && isWearingAny(player, "Void melee helm", "Void melee helm (or)");
	}

	private static boolean isWearingRangedVoid(PlayerState player)
	{
		return isWearingVoidRobes(player) && isWearingAny(player, "Void ranger helm", "Void ranger helm (or)");
	}

	private static boolean isWearingMagicVoid(PlayerState player)
	{
		return isWearingVoidRobes(player) && isWearingAny(player, "Void mage helm", "Void mage helm (or)");
	}

	private static boolean isWearingImbuedSlayerHelm(PlayerState player)
	{
		EquippedItem head = player.getItem(EquipmentInventorySlot.HEAD);
		if (head == null)
		{
			return false;
		}
		return matchesImbuedSlayerName(head.getCanonicalName()) || matchesImbuedSlayerName(head.getName());
	}

	private static boolean matchesImbuedSlayerName(String name)
	{
		if (name == null)
		{
			return false;
		}
		String lower = name.toLowerCase(Locale.ROOT);
		return (lower.contains("slayer helmet") && lower.contains("(i)"))
			|| (lower.contains("black mask") && lower.contains("(i)"));
	}

	private static boolean isWearingBlackMaskOrSlayerHelm(PlayerState player)
	{
		if (isWearingImbuedSlayerHelm(player))
		{
			return true;
		}
		EquippedItem head = player.getItem(EquipmentInventorySlot.HEAD);
		if (head == null)
		{
			return false;
		}
		return matchesSlayerName(head.getCanonicalName()) || matchesSlayerName(head.getName());
	}

	private static boolean matchesSlayerName(String name)
	{
		if (name == null)
		{
			return false;
		}
		String lower = name.toLowerCase(Locale.ROOT);
		return lower.contains("slayer helmet") || lower.contains("black mask");
	}

	private static boolean isWearingSalveEnchanted(PlayerState player)
	{
		return isWearingAny(player, "Salve amulet (e)", "Salve amulet(ei)", "Salve amulet (ei)");
	}

	private static boolean isWearingSalveBase(PlayerState player)
	{
		return isWearingAny(player, "Salve amulet", "Salve amulet(i)", "Salve amulet (i)");
	}

	private static boolean isWearingTzhaarMeleeWeapon(PlayerState player)
	{
		return isWearingAny(player, "Tzhaar-ket-em", "Tzhaar-ket-om", "Tzhaar-ket-om (t)", "Toktz-xil-ak", "Toktz-xil-ek", "Toktz-mej-tal");
	}

	private static boolean isWearingObsidianArmour(PlayerState player)
	{
		return isWearingAny(player, "Obsidian helmet")
			&& isWearingAny(player, "Obsidian platebody")
			&& isWearingAny(player, "Obsidian platelegs");
	}

	private static boolean isWearingBerserkerNecklace(PlayerState player)
	{
		return isWearingAny(player, "Berserker necklace", "Berserker necklace (or)");
	}

	private static boolean isWearingFang(PlayerState player)
	{
		return isWearingAny(player, "Osmumten's fang", "Osmumten's fang (or)");
	}

	private static boolean isWearingScythe(PlayerState player)
	{
		return containsItemName(player.getItem(EquipmentInventorySlot.WEAPON), "of vitur");
	}

	private static boolean isWearingKeris(PlayerState player)
	{
		return containsItemName(player.getItem(EquipmentInventorySlot.WEAPON), "keris");
	}

	private static boolean isObligatorPassiveActive(PlayerState player)
	{
		EquippedItem wep = player.getItem(EquipmentInventorySlot.WEAPON);
		if (wep == null || !isWearingAny(player, "Obligator"))
		{
			return false;
		}
		if ("Uncharged".equalsIgnoreCase(wep.getVersion()))
		{
			return false;
		}
		CombatStyleOption style = player.getCombatStyle();
		return style != null && "Thrust".equalsIgnoreCase(style.getName());
	}

	private static boolean isWearingBloodMoonSet(PlayerState player)
	{
		return hasPrefix(player.getItem(EquipmentInventorySlot.HEAD), "Blood moon helm")
			&& hasPrefix(player.getItem(EquipmentInventorySlot.BODY), "Blood moon chestplate")
			&& hasPrefix(player.getItem(EquipmentInventorySlot.LEGS), "Blood moon tassets")
			&& hasPrefix(player.getItem(EquipmentInventorySlot.WEAPON), "Dual macuahuitl");
	}

	private static boolean isWearingVeracs(PlayerState player)
	{
		return hasPrefix(player.getItem(EquipmentInventorySlot.HEAD), "Verac's helm")
			&& hasPrefix(player.getItem(EquipmentInventorySlot.BODY), "Verac's brassard")
			&& hasPrefix(player.getItem(EquipmentInventorySlot.LEGS), "Verac's plateskirt")
			&& hasPrefix(player.getItem(EquipmentInventorySlot.WEAPON), "Verac's flail");
	}

	private static boolean isWearingKarilsWithDamned(PlayerState player)
	{
		return hasPrefix(player.getItem(EquipmentInventorySlot.HEAD), "Karil's coif")
			&& hasPrefix(player.getItem(EquipmentInventorySlot.BODY), "Karil's leathertop")
			&& hasPrefix(player.getItem(EquipmentInventorySlot.LEGS), "Karil's leatherskirt")
			&& hasPrefix(player.getItem(EquipmentInventorySlot.WEAPON), "Karil's crossbow")
			&& hasPrefix(player.getItem(EquipmentInventorySlot.AMULET), "Amulet of the damned");
	}

	private static boolean isWearingAhrimsWithDamned(PlayerState player)
	{
		return hasPrefix(player.getItem(EquipmentInventorySlot.HEAD), "Ahrim's hood")
			&& hasPrefix(player.getItem(EquipmentInventorySlot.BODY), "Ahrim's robetop")
			&& hasPrefix(player.getItem(EquipmentInventorySlot.LEGS), "Ahrim's robeskirt")
			&& hasPrefix(player.getItem(EquipmentInventorySlot.WEAPON), "Ahrim's staff")
			&& hasPrefix(player.getItem(EquipmentInventorySlot.AMULET), "Amulet of the damned");
	}

	private static boolean isWearingDharok(PlayerState player)
	{
		EquippedItem head = player.getItem(EquipmentInventorySlot.HEAD);
		EquippedItem body = player.getItem(EquipmentInventorySlot.BODY);
		EquippedItem legs = player.getItem(EquipmentInventorySlot.LEGS);
		EquippedItem wep = player.getItem(EquipmentInventorySlot.WEAPON);
		return hasPrefix(head, "Dharok's helm")
			&& hasPrefix(body, "Dharok's platebody")
			&& hasPrefix(legs, "Dharok's platelegs")
			&& hasPrefix(wep, "Dharok's greataxe");
	}

	private static boolean isWearingCrystalBowOrBowfa(PlayerState player)
	{
		EquippedItem w = player.getItem(EquipmentInventorySlot.WEAPON);
		return containsItemName(w, "crystal bow") || containsItemName(w, "bow of faerdhinen");
	}

	private static int countCrystalArmourUnits(PlayerState player)
	{
		int units = 0;
		if (hasPrefix(player.getItem(EquipmentInventorySlot.HEAD), "Crystal helm"))
		{
			units += 1;
		}
		if (hasPrefix(player.getItem(EquipmentInventorySlot.LEGS), "Crystal legs"))
		{
			units += 2;
		}
		if (hasPrefix(player.getItem(EquipmentInventorySlot.BODY), "Crystal body"))
		{
			units += 3;
		}
		return units;
	}

	private static int countInquisitorBonusUnits(PlayerState player)
	{
		int pieces = 0;
		int units = 0;
		if (isWearingAny(player, "Inquisitor's great helm"))
		{
			pieces++;
			units += 1;
		}
		if (isWearingAny(player, "Inquisitor's hauberk"))
		{
			pieces++;
			units += 2;
		}
		if (isWearingAny(player, "Inquisitor's plateskirt"))
		{
			pieces++;
			units += 2;
		}
		// Post-Project Rebalance: wielding Inquisitor's mace gives 2.5% (5 units out of 200) per piece!
		if (pieces > 0 && isWearingAny(player, "Inquisitor's mace"))
		{
			return pieces * 5;
		}
		return units;
	}

	private static boolean isTumekensShadowActive(PlayerState player, CombatStance stance)
	{
		return !stance.isAutocast() && isWearingAny(player, "Tumeken's shadow");
	}

	private static boolean isWeaponCharged(PlayerState player)
	{
		EquippedItem w = player.getItem(EquipmentInventorySlot.WEAPON);
		return w != null && ("Charged".equalsIgnoreCase(w.getVersion()) || w.getVersion() == null || w.getVersion().isEmpty());
	}

	private static boolean isRevMeleeApplicable(PlayerState player)
	{
		return player.isInWilderness() && isWeaponCharged(player)
			&& isWearingAny(player, "Ursine chainmace", "Viggora's chainmace");
	}

	private static boolean isRevRangedApplicable(PlayerState player)
	{
		return player.isInWilderness() && isWeaponCharged(player)
			&& isWearingAny(player, "Craw's bow", "Webweaver bow");
	}

	private static boolean isRevMagicApplicable(PlayerState player)
	{
		return player.isInWilderness() && isWeaponCharged(player)
			&& isWearingAny(player, "Accursed sceptre", "Accursed sceptre (a)", "Thammaron's sceptre", "Thammaron's sceptre (a)");
	}

	private static boolean isChargedTome(PlayerState player, String tomeName)
	{
		EquippedItem shield = player.getItem(EquipmentInventorySlot.SHIELD);
		if (shield == null || "Uncharged".equalsIgnoreCase(shield.getVersion()))
		{
			return false;
		}
		return (shield.getCanonicalName() != null && shield.getCanonicalName().equalsIgnoreCase(tomeName))
			|| (shield.getName() != null && shield.getName().equalsIgnoreCase(tomeName));
	}

	private static boolean isGodSpellChargeApplicable(PlayerState player, SpellDefinition spell)
	{
		if (!player.isChargeSpellActive() || spell.getName() == null)
		{
			return false;
		}
		switch (spell.getName())
		{
			case "Saradomin Strike":
				return isWearingAny(player, "Saradomin cape", "Imbued saradomin cape", "Saradomin max cape", "Imbued saradomin max cape");
			case "Claws of Guthix":
				return isWearingAny(player, "Guthix cape", "Imbued guthix cape", "Guthix max cape", "Imbued guthix max cape");
			case "Flames of Zamorak":
				return isWearingAny(player, "Zamorak cape", "Imbued zamorak cape", "Zamorak max cape", "Imbued zamorak max cape");
			default:
				return false;
		}
	}

	private static boolean isLeafBladedCapable(PlayerState player, AttackType atkType)
	{
		if (atkType.isMelee() && isWearingAny(player, "Leaf-bladed battleaxe", "Leaf-bladed spear", "Leaf-bladed sword"))
		{
			return true;
		}
		if (atkType == AttackType.MAGIC && player.getAutocastSpell() != null
			&& "Magic Dart".equalsIgnoreCase(player.getAutocastSpell().getName()))
		{
			return true;
		}
		return atkType == AttackType.RANGED
			&& isWearingAny(player, "Broad arrows", "Broad bolts", "Amethyst broad bolts", "Seeking broad arrows");
	}

	private static boolean isCorpbane(PlayerState player, AttackType atkType)
	{
		if (atkType == AttackType.MAGIC)
		{
			return true;
		}
		if (atkType != AttackType.STAB)
		{
			return false;
		}
		if (isWearingFang(player))
		{
			return true;
		}
		EquippedItem w = player.getItem(EquipmentInventorySlot.WEAPON);
		if (w == null)
		{
			return false;
		}
		String check = w.getCanonicalName() != null ? w.getCanonicalName() : w.getName();
		if (check == null)
		{
			return false;
		}
		String lower = check.toLowerCase(Locale.ROOT);
		return lower.endsWith("halberd") || (lower.contains("spear") && !lower.equals("blue moon spear"));
	}

	private static boolean containsItemName(EquippedItem item, String substring)
	{
		if (item == null || substring == null)
		{
			return false;
		}
		String ls = substring.toLowerCase(Locale.ROOT);
		return (item.getCanonicalName() != null && item.getCanonicalName().toLowerCase(Locale.ROOT).contains(ls))
			|| (item.getName() != null && item.getName().toLowerCase(Locale.ROOT).contains(ls));
	}

	private static boolean startsWithName(MonsterStats monster, String prefix)
	{
		return monster != null && monster.getName() != null
			&& monster.getName().toLowerCase(Locale.ROOT).startsWith(prefix.toLowerCase(Locale.ROOT));
	}

	private static boolean hasPrefix(EquippedItem item, String prefix)
	{
		if (item == null)
		{
			return false;
		}
		String lowerPrefix = prefix.toLowerCase(Locale.ROOT);
		return (item.getCanonicalName() != null && item.getCanonicalName().toLowerCase(Locale.ROOT).startsWith(lowerPrefix))
			|| (item.getName() != null && item.getName().toLowerCase(Locale.ROOT).startsWith(lowerPrefix));
	}
}
