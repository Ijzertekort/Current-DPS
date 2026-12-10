package com.currentdps.data;

import com.currentdps.state.PlayerLoadoutHelper;
import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.zip.GZIPInputStream;
import javax.inject.Inject;
import javax.inject.Singleton;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.EquipmentInventorySlot;

@Slf4j
@Singleton
public class EquipmentDatabase
{
	private static final String EQUIPMENT_RESOURCE = "/com/currentdps/equipment.json.gz";
	private static final String ALIASES_RESOURCE = "/com/currentdps/equipment_aliases.json";
	private static final String SPELLS_RESOURCE = "/com/currentdps/spells.json";

	private final Gson gson;
	private final Map<Integer, EquipmentDefinition> equipmentById = new HashMap<>();
	private final Map<EquipmentInventorySlot, List<EquipmentDefinition>> equipmentBySlot = new EnumMap<>(EquipmentInventorySlot.class);
	private final Map<Integer, Integer> variantToCanonicalId = new HashMap<>();
	private final Map<String, SpellDefinition> spellsByLowerName = new HashMap<>();
	private final List<SpellDefinition> allSpells = new ArrayList<>();

	@Getter
	private boolean loaded;

	@Inject
	public EquipmentDatabase(Gson gson)
	{
		this.gson = gson;
	}

	public synchronized void load()
	{
		if (loaded)
		{
			return;
		}

		loadAliases();
		loadEquipment();
		loadSpells();
		loaded = true;
		log.info(
			"Loaded {} equipment definitions, {} item aliases, and {} spells",
			equipmentById.size(),
			variantToCanonicalId.size(),
			spellsByLowerName.size()
		);
	}

	private void loadAliases()
	{
		try (InputStream raw = EquipmentDatabase.class.getResourceAsStream(ALIASES_RESOURCE))
		{
			if (raw == null)
			{
				log.error("Aliases resource {} not found", ALIASES_RESOURCE);
				return;
			}

			try (Reader reader = new InputStreamReader(raw, StandardCharsets.UTF_8))
			{
				Type mapType = new TypeToken<Map<String, List<Integer>>>()
				{
				}.getType();
				Map<String, List<Integer>> aliases = gson.fromJson(reader, mapType);
				if (aliases != null)
				{
					for (Map.Entry<String, List<Integer>> entry : aliases.entrySet())
					{
						int canonicalId = Integer.parseInt(entry.getKey());
						for (Integer variantId : entry.getValue())
						{
							if (variantId != null)
							{
								variantToCanonicalId.put(variantId, canonicalId);
							}
						}
					}
				}
			}
		}
		catch (Exception e)
		{
			log.error("Failed to load equipment aliases", e);
		}
	}

	private void loadEquipment()
	{
		try (InputStream raw = EquipmentDatabase.class.getResourceAsStream(EQUIPMENT_RESOURCE))
		{
			if (raw == null)
			{
				log.error("Equipment resource {} not found", EQUIPMENT_RESOURCE);
				return;
			}

			try (Reader reader = new InputStreamReader(new GZIPInputStream(raw), StandardCharsets.UTF_8))
			{
				Type listType = new TypeToken<List<EquipmentDefinition>>()
				{
				}.getType();
				List<EquipmentDefinition> items = gson.fromJson(reader, listType);
				if (items != null)
				{
					for (EquipmentDefinition item : items)
					{
						equipmentById.put(item.getId(), item);
						EquipmentInventorySlot slot = PlayerLoadoutHelper.mapJsonSlot(item.getSlot());
						if (slot != null && item.getName() != null && !item.getName().isEmpty())
						{
							equipmentBySlot.computeIfAbsent(slot, k -> new ArrayList<>()).add(item);
						}
					}
					for (List<EquipmentDefinition> slotList : equipmentBySlot.values())
					{
						slotList.sort(Comparator.comparing(
							(EquipmentDefinition e) -> e.getName().toLowerCase(Locale.ROOT)
						).thenComparing(e -> e.getVersion() != null ? e.getVersion() : ""));
					}
				}
			}
		}
		catch (Exception e)
		{
			log.error("Failed to load equipment definitions", e);
		}
	}

	private void loadSpells()
	{
		try (InputStream raw = EquipmentDatabase.class.getResourceAsStream(SPELLS_RESOURCE))
		{
			if (raw == null)
			{
				log.error("Spells resource {} not found", SPELLS_RESOURCE);
				return;
			}

			try (Reader reader = new InputStreamReader(raw, StandardCharsets.UTF_8))
			{
				Type listType = new TypeToken<List<SpellDefinition>>()
				{
				}.getType();
				List<SpellDefinition> spells = gson.fromJson(reader, listType);
				if (spells != null)
				{
					for (SpellDefinition spell : spells)
					{
						if (spell.getName() != null)
						{
							spellsByLowerName.put(spell.getName().trim().toLowerCase(Locale.ROOT), spell);
							allSpells.add(spell);
						}
					}
					allSpells.sort(Comparator.comparing(
						(SpellDefinition s) -> s.getSpellbook() != null ? s.getSpellbook() : ""
					).thenComparing(SpellDefinition::getName));
				}
			}
		}
		catch (Exception e)
		{
			log.error("Failed to load spell definitions", e);
		}
	}

	public int getCanonicalId(int itemId)
	{
		if (!loaded)
		{
			load();
		}
		return variantToCanonicalId.getOrDefault(itemId, itemId);
	}

	public String getCanonicalName(int itemId)
	{
		int canonicalId = getCanonicalId(itemId);
		EquipmentDefinition canonicalDef = equipmentById.get(canonicalId);
		if (canonicalDef != null && canonicalDef.getName() != null)
		{
			return canonicalDef.getName();
		}
		EquipmentDefinition rawDef = equipmentById.get(itemId);
		return rawDef != null ? rawDef.getName() : null;
	}

	public EquipmentDefinition getEquipment(int itemId)
	{
		if (!loaded)
		{
			load();
		}
		EquipmentDefinition direct = equipmentById.get(itemId);
		if (direct != null)
		{
			return direct;
		}
		int canonical = variantToCanonicalId.getOrDefault(itemId, itemId);
		return equipmentById.get(canonical);
	}

	public SpellDefinition getSpellByName(String spellName)
	{
		if (!loaded)
		{
			load();
		}
		if (spellName == null || spellName.isEmpty())
		{
			return null;
		}
		return spellsByLowerName.get(spellName.trim().toLowerCase(Locale.ROOT));
	}

	public List<SpellDefinition> getAllSpells()
	{
		if (!loaded)
		{
			load();
		}
		return Collections.unmodifiableList(allSpells);
	}

	public List<EquipmentDefinition> searchBySlot(EquipmentInventorySlot slot, String query, int limit)
	{
		if (!loaded)
		{
			load();
		}
		List<EquipmentDefinition> candidates = equipmentBySlot.getOrDefault(slot, Collections.emptyList());
		String q = query != null ? query.trim().toLowerCase(Locale.ROOT) : "";

		List<EquipmentDefinition> prefixMatches = new ArrayList<>();
		List<EquipmentDefinition> substringMatches = new ArrayList<>();

		for (EquipmentDefinition def : candidates)
		{
			if (q.isEmpty())
			{
				prefixMatches.add(def);
				if (prefixMatches.size() >= limit)
				{
					break;
				}
				continue;
			}

			String lowerName = def.getName().toLowerCase(Locale.ROOT);
			String lowerLabel = def.getDisplayLabel().toLowerCase(Locale.ROOT);
			if (lowerName.startsWith(q))
			{
				prefixMatches.add(def);
			}
			else if (lowerLabel.contains(q))
			{
				substringMatches.add(def);
			}
		}

		List<EquipmentDefinition> combined = new ArrayList<>(Math.min(limit, prefixMatches.size() + substringMatches.size()));
		for (EquipmentDefinition def : prefixMatches)
		{
			if (combined.size() >= limit)
			{
				return combined;
			}
			combined.add(def);
		}
		for (EquipmentDefinition def : substringMatches)
		{
			if (combined.size() >= limit)
			{
				return combined;
			}
			combined.add(def);
		}
		return combined;
	}
}
