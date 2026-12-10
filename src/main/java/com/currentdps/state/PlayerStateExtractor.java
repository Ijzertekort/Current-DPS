package com.currentdps.state;

import com.currentdps.data.EquipmentDatabase;
import com.currentdps.data.EquipmentDefinition;
import com.currentdps.data.MonsterStats;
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
import javax.inject.Inject;
import javax.inject.Singleton;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.Client;
import net.runelite.api.EnumComposition;
import net.runelite.api.EnumID;
import net.runelite.api.EquipmentInventorySlot;
import net.runelite.api.Item;
import net.runelite.api.ItemComposition;
import net.runelite.api.ItemContainer;
import net.runelite.api.NPC;
import net.runelite.api.ParamID;
import net.runelite.api.Skill;
import net.runelite.api.StructComposition;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.gameval.VarPlayerID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.client.game.ItemEquipmentStats;
import net.runelite.client.game.ItemManager;
import net.runelite.client.game.ItemStats;
import net.runelite.client.plugins.slayer.SlayerPluginService;
import net.runelite.client.util.Text;

@Slf4j
@Singleton
public class PlayerStateExtractor
{
	private static final int AUTOCAST_SPELLS_ENUM_ID = 1986;
	private static final int DBTABLE_SLAYER_TASK = 113;
	private static final int DBTABLE_SLAYER_BOSS_SUBLIST = 116;
	private static final int BOSS_SLAYER_TASK_ID = 98;

	private final Client client;
	private final ItemManager itemManager;
	private final EquipmentDatabase equipmentDatabase;

	@com.google.inject.Inject(optional = true)
	private SlayerPluginService slayerPluginService;

	// Cache Slayer DBTable task name lookup so it doesn't query DBTables every game tick
	private int cachedSlayerTaskId = -1;
	private int cachedSlayerBossId = -1;
	private String cachedSlayerTaskName;

	@Inject
	public PlayerStateExtractor(
		Client client,
		ItemManager itemManager,
		EquipmentDatabase equipmentDatabase)
	{
		this.client = client;
		this.itemManager = itemManager;
		this.equipmentDatabase = equipmentDatabase;
	}

	public PlayerState extract()
	{
		Map<EquipmentInventorySlot, EquippedItem> equipped = extractEquipment();
		EquippedItem weapon = equipped.get(EquipmentInventorySlot.WEAPON);

		int weaponTypeVarbit = client.getVarbitValue(VarbitID.COMBAT_WEAPON_CATEGORY);
		int attackStyleVarp = client.getVarpValue(VarPlayerID.COM_MODE);
		int defensiveCastVarbit = client.getVarbitValue(VarbitID.AUTOCAST_DEFMODE);

		EquipmentCategory weaponCategory = weapon == null
			? EquipmentCategory.UNARMED
			: EquipmentCategory.fromNameOrVarbit(weapon.getCategory(), weaponTypeVarbit);

		CombatStyleOption combatStyle = resolveCombatStyle(
			weaponCategory,
			weaponTypeVarbit,
			attackStyleVarp,
			defensiveCastVarbit
		);

		SpellDefinition autocastSpell = resolveAutocastSpell();
		List<OffensivePrayer> activePrayers = extractActiveOffensivePrayers();

		int slayerCount = client.getVarpValue(VarPlayerID.SLAYER_COUNT);
		String taskName = resolveSlayerTaskName(slayerCount);
		boolean hasSlayerTask = slayerCount > 0 || (taskName != null && !taskName.isEmpty());
		int remaining = slayerCount > 0
			? slayerCount
			: (slayerPluginService != null ? slayerPluginService.getRemainingAmount() : 0);

		return PlayerLoadoutHelper.buildPlayerState(
			equipped,
			client.getRealSkillLevel(Skill.ATTACK),
			client.getBoostedSkillLevel(Skill.ATTACK),
			client.getRealSkillLevel(Skill.STRENGTH),
			client.getBoostedSkillLevel(Skill.STRENGTH),
			client.getRealSkillLevel(Skill.DEFENCE),
			client.getBoostedSkillLevel(Skill.DEFENCE),
			client.getRealSkillLevel(Skill.RANGED),
			client.getBoostedSkillLevel(Skill.RANGED),
			client.getRealSkillLevel(Skill.MAGIC),
			client.getBoostedSkillLevel(Skill.MAGIC),
			client.getRealSkillLevel(Skill.HITPOINTS),
			client.getBoostedSkillLevel(Skill.HITPOINTS),
			client.getRealSkillLevel(Skill.PRAYER),
			client.getBoostedSkillLevel(Skill.PRAYER),
			weaponCategory,
			combatStyle,
			autocastSpell,
			client.getVarpValue(VarPlayerID.MAGEARENA_CHARGE) > 0,
			client.getVarbitValue(VarbitID.DARKNESS_LEVEL) > 0,
			activePrayers,
			hasSlayerTask,
			taskName,
			remaining,
			client.getVarbitValue(VarbitID.INSIDE_WILDERNESS) == 1,
			client.getVarbitValue(VarbitID.KANDARIN_DIARY_HARD_COMPLETE) == 1,
			Math.max(0, Math.min(5, client.getVarpValue(VarPlayerID.SOULREAPER_STACKS)))
		);
	}

	public boolean isNpcOnSlayerTask(NPC npc, MonsterStats monster, PlayerState state)
	{
		if (state == null || !state.isHasSlayerTask() || npc == null)
		{
			return false;
		}

		// Primary check: RuneLite's built-in SlayerPluginService maintains the exact list of active target NPCs
		if (slayerPluginService != null)
		{
			List<NPC> targets = slayerPluginService.getTargets();
			if (targets != null && targets.contains(npc))
			{
				return true;
			}
		}

		// Fallback check if the user has RuneLite's Slayer plugin disabled
		String taskName = state.getSlayerTaskName();
		if (taskName == null || taskName.isEmpty())
		{
			return false;
		}

		String normTask = normalizeSingular(taskName);
		String npcName = npc.getName() != null ? normalizeSingular(Text.removeTags(npc.getName())) : "";
		if (!npcName.isEmpty() && (npcName.contains(normTask) || normTask.contains(npcName)))
		{
			return true;
		}

		if (monster != null)
		{
			String monsterName = monster.getName() != null ? normalizeSingular(monster.getName()) : "";
			if (!monsterName.isEmpty() && (monsterName.contains(normTask) || normTask.contains(monsterName)))
			{
				return true;
			}
			for (String attr : monster.getAttributesSafe())
			{
				if (normTask.equals(normalizeSingular(attr)))
				{
					return true;
				}
			}
		}

		return false;
	}

	private Map<EquipmentInventorySlot, EquippedItem> extractEquipment()
	{
		Map<EquipmentInventorySlot, EquippedItem> result = new EnumMap<>(EquipmentInventorySlot.class);
		ItemContainer container = client.getItemContainer(InventoryID.WORN);
		if (container == null)
		{
			return result;
		}

		for (EquipmentInventorySlot slot : EquipmentInventorySlot.values())
		{
			Item item = container.getItem(slot.getSlotIdx());
			if (item == null || item.getId() <= 0)
			{
				continue;
			}

			int itemId = item.getId();
			int canonicalId = equipmentDatabase.getCanonicalId(itemId);
			EquipmentDefinition eqDef = equipmentDatabase.getEquipment(itemId);
			ItemComposition comp = client.getItemDefinition(itemId);
			String clientName = comp != null && comp.getName() != null && !"null".equalsIgnoreCase(comp.getName())
				? Text.removeTags(comp.getName())
				: null;

			if (eqDef != null)
			{
				String canonicalName = equipmentDatabase.getCanonicalName(itemId);
				result.put(slot, PlayerLoadoutHelper.fromDefinition(slot, eqDef, itemId, canonicalId, clientName, canonicalName));
			}
			else
			{
				// Fallback to RuneLite's ItemManager stats for newly released items
				ItemStats rlStats = itemManager.getItemStats(itemId);
				ItemEquipmentStats ie = rlStats != null ? rlStats.getEquipment() : null;
				String fallbackName = clientName != null ? clientName : ("Item " + itemId);
				result.put(slot, EquippedItem.builder()
					.slot(slot)
					.itemId(itemId)
					.canonicalId(canonicalId)
					.name(fallbackName)
					.canonicalName(fallbackName)
					.version("")
					.category("")
					.twoHanded(ie != null && ie.isTwoHanded())
					.astab(ie != null ? ie.getAstab() : 0)
					.aslash(ie != null ? ie.getAslash() : 0)
					.acrush(ie != null ? ie.getAcrush() : 0)
					.amagic(ie != null ? ie.getAmagic() : 0)
					.arange(ie != null ? ie.getArange() : 0)
					.dstab(ie != null ? ie.getDstab() : 0)
					.dslash(ie != null ? ie.getDslash() : 0)
					.dcrush(ie != null ? ie.getDcrush() : 0)
					.dmagic(ie != null ? ie.getDmagic() : 0)
					.drange(ie != null ? ie.getDrange() : 0)
					.meleeStrength(ie != null ? ie.getStr() : 0)
					.rangedStrength(ie != null ? ie.getRstr() : 0)
					.magicDamageTenths(ie != null ? Math.round(ie.getMdmg() * 10f) : 0)
					.prayer(ie != null ? ie.getPrayer() : 0)
					.baseSpeed(ie != null ? ie.getAspeed() : 0)
					.build());
			}
		}

		return result;
	}

	private CombatStyleOption resolveCombatStyle(
		EquipmentCategory category,
		int weaponTypeVarbit,
		int attackStyleVarp,
		int defensiveCastVarbit)
	{
		if (attackStyleVarp == 4)
		{
			CombatStance stance = defensiveCastVarbit == 1
				? CombatStance.DEFENSIVE_AUTOCAST
				: CombatStance.AUTOCAST;
			return new CombatStyleOption("Spell", AttackType.MAGIC, stance);
		}

		List<CombatStyleOption> nonAutocastStyles = new ArrayList<>();
		for (CombatStyleOption opt : category.getCombatStyles())
		{
			if (!opt.getStance().isAutocast())
			{
				nonAutocastStyles.add(opt);
			}
		}

		if (nonAutocastStyles.isEmpty())
		{
			return new CombatStyleOption("Attack", AttackType.CRUSH, CombatStance.ACCURATE);
		}

		int compactIndex = computeCompactStyleIndex(weaponTypeVarbit, attackStyleVarp);
		int clampedIndex = Math.max(0, Math.min(compactIndex, nonAutocastStyles.size() - 1));
		return nonAutocastStyles.get(clampedIndex);
	}

	/**
	 * Converts OSRS Varp 43 (button slot 0..3) into a 0-based index among active buttons
	 * by skipping any "Other" placeholder slots in EnumID.WEAPON_STYLES (3908).
	 */
	private int computeCompactStyleIndex(int weaponTypeVarbit, int attackStyleVarp)
	{
		try
		{
			EnumComposition weaponStylesEnum = client.getEnum(EnumID.WEAPON_STYLES);
			int styleEnumId = weaponStylesEnum != null ? weaponStylesEnum.getIntValue(weaponTypeVarbit) : -1;
			if (styleEnumId == -1)
			{
				// Weapon type 22 (Blue moon spear / bladed staff variant) skips slot 2
				if (weaponTypeVarbit == 22 && attackStyleVarp == 3)
				{
					return 2;
				}
				return Math.max(0, attackStyleVarp);
			}

			EnumComposition styleStructs = client.getEnum(styleEnumId);
			if (styleStructs == null)
			{
				return Math.max(0, attackStyleVarp);
			}

			int[] structIds = styleStructs.getIntVals();
			int compactIdx = 0;
			for (int i = 0; i < structIds.length && i < attackStyleVarp; i++)
			{
				StructComposition sc = client.getStructComposition(structIds[i]);
				String styleName = sc != null ? sc.getStringValue(ParamID.ATTACK_STYLE_NAME) : null;
				if (styleName != null && !"Other".equalsIgnoreCase(styleName))
				{
					compactIdx++;
				}
			}
			return compactIdx;
		}
		catch (Exception e)
		{
			return Math.max(0, attackStyleVarp);
		}
	}

	private SpellDefinition resolveAutocastSpell()
	{
		int autocastSpellId = client.getVarbitValue(VarbitID.AUTOCAST_SPELL);
		if (autocastSpellId <= 0)
		{
			return null;
		}

		try
		{
			EnumComposition autocastEnum = client.getEnum(AUTOCAST_SPELLS_ENUM_ID);
			if (autocastEnum == null)
			{
				return null;
			}

			int spellItemId = autocastEnum.getIntValue(autocastSpellId);
			if (spellItemId <= 0)
			{
				return null;
			}

			ItemComposition spellComp = client.getItemDefinition(spellItemId);
			String rawName = spellComp != null ? spellComp.getStringValue(ParamID.SPELL_NAME) : null;
			if (rawName == null || rawName.isEmpty())
			{
				return null;
			}

			String cleanName = Text.removeTags(rawName).trim();
			SpellDefinition found = equipmentDatabase.getSpellByName(cleanName);
			if (found != null)
			{
				return found;
			}

			SpellDefinition fallback = new SpellDefinition();
			fallback.setName(cleanName);
			fallback.setMaxHit(0);
			return fallback;
		}
		catch (Exception e)
		{
			log.debug("Could not resolve autocast spell for varbit {}", autocastSpellId, e);
			return null;
		}
	}

	private List<OffensivePrayer> extractActiveOffensivePrayers()
	{
		List<OffensivePrayer> active = new ArrayList<>();
		for (OffensivePrayer prayer : OffensivePrayer.values())
		{
			if (client.getServerVarbitValue(prayer.getRunelitePrayer().getVarbit()) == 1)
			{
				// Safety net: never allow two mutually exclusive offensive prayers simultaneously
				active.removeIf(existing -> arePrayersMutuallyExclusive(existing, prayer));
				active.add(prayer);
			}
		}
		return active;
	}

	private static boolean arePrayersMutuallyExclusive(OffensivePrayer a, OffensivePrayer b)
	{
		if (a == b)
		{
			return true;
		}
		boolean aAtkOnly = a.getMeleeAttackPercent() > 100 && a.getMeleeStrengthPercent() == 100;
		boolean bAtkOnly = b.getMeleeAttackPercent() > 100 && b.getMeleeStrengthPercent() == 100;
		boolean aStrOnly = a.getMeleeStrengthPercent() > 100 && a.getMeleeAttackPercent() == 100;
		boolean bStrOnly = b.getMeleeStrengthPercent() > 100 && b.getMeleeAttackPercent() == 100;
		return !((aAtkOnly && bStrOnly) || (aStrOnly && bAtkOnly));
	}

	private String resolveSlayerTaskName(int slayerCount)
	{
		if (slayerCount <= 0)
		{
			cachedSlayerTaskId = -1;
			cachedSlayerBossId = -1;
			cachedSlayerTaskName = null;
			return null;
		}

		// Primary: read directly from OSRS DBTables (113 & 116), matching RuneLite 1.13+ SlayerPlugin
		try
		{
			int taskId = client.getVarpValue(VarPlayerID.SLAYER_TARGET);
			int bossId = taskId == BOSS_SLAYER_TASK_ID
				? client.getVarbitValue(VarbitID.SLAYER_TARGET_BOSSID)
				: -1;

			if (taskId > 0 && taskId == cachedSlayerTaskId && bossId == cachedSlayerBossId && cachedSlayerTaskName != null)
			{
				return cachedSlayerTaskName;
			}

			if (taskId > 0)
			{
				int taskRow = -1;
				if (taskId == BOSS_SLAYER_TASK_ID)
				{
					List<Integer> bossRows = client.getDBRowsByValue(DBTABLE_SLAYER_BOSS_SUBLIST, 1, 0, bossId);
					if (bossRows != null && !bossRows.isEmpty())
					{
						Object[] field = client.getDBTableField(bossRows.get(0), 4, 0);
						if (field != null && field.length > 0 && field[0] instanceof Integer)
						{
							taskRow = (Integer) field[0];
						}
					}
				}
				else
				{
					List<Integer> taskRows = client.getDBRowsByValue(DBTABLE_SLAYER_TASK, 0, 0, taskId);
					if (taskRows != null && !taskRows.isEmpty())
					{
						taskRow = taskRows.get(0);
					}
				}

				if (taskRow >= 0)
				{
					Object[] nameField = client.getDBTableField(taskRow, 10, 0);
					if (nameField != null && nameField.length > 0 && nameField[0] instanceof String)
					{
						String dbTaskName = (String) nameField[0];
						if (!dbTaskName.isEmpty())
						{
							cachedSlayerTaskId = taskId;
							cachedSlayerBossId = bossId;
							cachedSlayerTaskName = dbTaskName;
							return dbTaskName;
						}
					}
				}
			}
		}
		catch (Exception e)
		{
			log.debug("DBTable Slayer task lookup failed, falling back to SlayerPluginService", e);
		}

		if (slayerPluginService != null)
		{
			String task = slayerPluginService.getTask();
			if (task != null && !task.isEmpty())
			{
				return task;
			}
		}

		return null;
	}

	private static String normalizeSingular(String value)
	{
		String s = value.trim().toLowerCase(Locale.ROOT);
		if (s.endsWith("ves") && s.length() > 4)
		{
			return s.substring(0, s.length() - 3) + "f";
		}
		if (s.endsWith("ies") && s.length() > 4)
		{
			return s.substring(0, s.length() - 3) + "y";
		}
		if (s.endsWith("s") && s.length() > 3)
		{
			return s.substring(0, s.length() - 1);
		}
		return s;
	}
}
