package com.currentdps.data;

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
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.zip.GZIPInputStream;
import javax.inject.Inject;
import javax.inject.Singleton;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Singleton
public class MonsterDatabase
{
	private static final String MONSTERS_RESOURCE = "/com/currentdps/monsters.json.gz";

	private final Gson gson;
	private final Map<Integer, MonsterStats> byId = new HashMap<>();
	private final Map<String, List<MonsterStats>> byName = new HashMap<>();
	private final List<MonsterStats> uniqueSearchableMonsters = new ArrayList<>();

	@Getter
	private boolean loaded;

	@Inject
	public MonsterDatabase(Gson gson)
	{
		this.gson = gson;
	}

	public synchronized void load()
	{
		if (loaded)
		{
			return;
		}

		try (InputStream raw = MonsterDatabase.class.getResourceAsStream(MONSTERS_RESOURCE))
		{
			if (raw == null)
			{
				log.error("Monster resource {} not found on classpath", MONSTERS_RESOURCE);
				return;
			}

			try (Reader reader = new InputStreamReader(new GZIPInputStream(raw), StandardCharsets.UTF_8))
			{
				Type listType = new TypeToken<List<MonsterStats>>()
				{
				}.getType();
				List<MonsterStats> monsters = gson.fromJson(reader, listType);
				Map<String, MonsterStats> deduped = new LinkedHashMap<>();
				if (monsters != null)
				{
					for (MonsterStats monster : monsters)
					{
						patchMissingAttributes(monster);
						byId.putIfAbsent(monster.getId(), monster);
						if (monster.getName() != null && !monster.getName().isEmpty())
						{
							String key = normalizeName(monster.getName());
							byName.computeIfAbsent(key, k -> new ArrayList<>()).add(monster);

							int hp = monster.getSkills() != null ? monster.getSkills().getHp() : 0;
							String dedupKey = key + "|"
								+ (monster.getVersion() != null ? monster.getVersion().toLowerCase(Locale.ROOT) : "")
								+ "|" + monster.getLevel() + "|" + hp;
							deduped.putIfAbsent(dedupKey, monster);
						}
					}
				}
				uniqueSearchableMonsters.addAll(deduped.values());
				uniqueSearchableMonsters.sort(Comparator.comparing(
					(MonsterStats m) -> m.getName().toLowerCase(Locale.ROOT)
				).thenComparingInt(MonsterStats::getLevel));
				loaded = true;
				log.info("Loaded {} monster definitions ({} unique names)", byId.size(), byName.size());
			}
		}
		catch (Exception e)
		{
			log.error("Failed to load monster database", e);
		}
	}

	public MonsterStats findMonster(int npcId, String cleanName, int combatLevel)
	{
		if (!loaded)
		{
			load();
		}

		MonsterStats exact = byId.get(npcId);
		if (exact != null)
		{
			return exact;
		}

		if (cleanName == null || cleanName.isEmpty())
		{
			return null;
		}

		List<MonsterStats> candidates = byName.getOrDefault(normalizeName(cleanName), Collections.emptyList());
		if (candidates.isEmpty())
		{
			return null;
		}

		MonsterStats best = null;
		int bestDiff = Integer.MAX_VALUE;
		for (MonsterStats candidate : candidates)
		{
			int diff = Math.abs(candidate.getLevel() - combatLevel);
			if (diff < bestDiff)
			{
				bestDiff = diff;
				best = candidate;
				if (diff == 0)
				{
					break;
				}
			}
		}
		return best;
	}

	public boolean isExactIdMatch(int npcId)
	{
		if (!loaded)
		{
			load();
		}
		return byId.containsKey(npcId);
	}

	public int size()
	{
		if (!loaded)
		{
			load();
		}
		return byId.size();
	}

	public List<MonsterStats> searchMonsters(String query, int limit)
	{
		if (!loaded)
		{
			load();
		}

		String q = query != null ? normalizeName(query) : "";
		List<MonsterStats> prefixMatches = new ArrayList<>();
		List<MonsterStats> substringMatches = new ArrayList<>();

		for (MonsterStats m : uniqueSearchableMonsters)
		{
			if (q.isEmpty())
			{
				prefixMatches.add(m);
				if (prefixMatches.size() >= limit)
				{
					break;
				}
				continue;
			}

			String lowerName = normalizeName(m.getName());
			String lowerLabel = normalizeName(m.getDisplayLabel());
			if (lowerName.startsWith(q))
			{
				prefixMatches.add(m);
			}
			else if (lowerLabel.contains(q))
			{
				substringMatches.add(m);
			}
		}

		List<MonsterStats> combined = new ArrayList<>(Math.min(limit, prefixMatches.size() + substringMatches.size()));
		for (MonsterStats m : prefixMatches)
		{
			if (combined.size() >= limit)
			{
				return combined;
			}
			combined.add(m);
		}
		for (MonsterStats m : substringMatches)
		{
			if (combined.size() >= limit)
			{
				return combined;
			}
			combined.add(m);
		}
		return combined;
	}

	private static void patchMissingAttributes(MonsterStats monster)
	{
		if (monster == null || monster.getName() == null)
		{
			return;
		}
		String lower = monster.getName().toLowerCase(Locale.ROOT);
		// Elvarg, Corrupted/Crystalline Dragon, Revenant dragon are missing the 'dragon' attribute in upstream JSON
		boolean isKnownDragon = lower.startsWith("elvarg")
			|| lower.equals("corrupted dragon")
			|| lower.equals("crystalline dragon")
			|| lower.equals("revenant dragon");
		if (isKnownDragon && !monster.hasAttribute("dragon"))
		{
			List<String> attrs = new ArrayList<>(monster.getAttributesSafe());
			attrs.add("dragon");
			monster.setAttributes(attrs);
		}
	}

	private static String normalizeName(String name)
	{
		return name.trim().toLowerCase(Locale.ROOT);
	}
}
