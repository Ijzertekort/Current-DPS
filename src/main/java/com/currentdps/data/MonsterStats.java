package com.currentdps.data;

import com.currentdps.model.DefenceReductions;
import com.google.gson.annotations.SerializedName;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import lombok.Data;

@Data
public class MonsterStats
{
	private int id;
	private String name;
	private String version;
	private int level;
	private int speed;
	private List<String> style;
	private int size;

	@SerializedName("max_hit")
	private String maxHit;

	private Skills skills;
	private Offensive offensive;
	private Defensive defensive;
	private List<String> attributes;

	@SerializedName("is_slayer_monster")
	private boolean slayerMonster;

	private Weakness weakness;

	// Transient live/simulated drain tracking (populated by DefenceReductions.apply)
	private transient int drainedDef;
	private transient int drainedMagic;
	private transient int drainedMagicDef;

	public List<String> getAttributesSafe()
	{
		return attributes != null ? attributes : Collections.emptyList();
	}

	public boolean hasAttribute(String attribute)
	{
		if (attributes == null || attribute == null)
		{
			return false;
		}
		for (String attr : attributes)
		{
			if (attribute.equalsIgnoreCase(attr))
			{
				return true;
			}
		}
		return false;
	}

	public boolean isVampyre()
	{
		return hasAttribute("vampyre1") || hasAttribute("vampyre2") || hasAttribute("vampyre3");
	}

	public String getDisplayLabel()
	{
		StringBuilder sb = new StringBuilder();
		sb.append(name != null ? name : "Unknown");
		if (version != null && !version.isEmpty())
		{
			sb.append(" (").append(version).append(")");
		}
		sb.append(" [Lvl ").append(level).append("]");
		return sb.toString();
	}

	public MonsterStats withOverrides(Set<String> disabledAttributes, boolean weaknessDisabled, DefenceReductions reductions)
	{
		boolean hasAttrFilter = disabledAttributes != null && !disabledAttributes.isEmpty();
		boolean hasReductions = reductions != null && !reductions.isEmpty();
		if (!hasAttrFilter && !weaknessDisabled && !hasReductions)
		{
			return this;
		}

		MonsterStats copy = this;
		if (hasAttrFilter || weaknessDisabled)
		{
			MonsterStats filteredCopy = new MonsterStats();
			filteredCopy.setId(this.id);
			filteredCopy.setName(this.name);
			filteredCopy.setVersion(this.version);
			filteredCopy.setLevel(this.level);
			filteredCopy.setSpeed(this.speed);
			filteredCopy.setStyle(this.style);
			filteredCopy.setSize(this.size);
			filteredCopy.setMaxHit(this.maxHit);
			filteredCopy.setSkills(this.skills);
			filteredCopy.setOffensive(this.offensive);
			filteredCopy.setDefensive(this.defensive);
			filteredCopy.setSlayerMonster(this.slayerMonster);

			if (this.attributes != null)
			{
				List<String> filtered = new ArrayList<>();
				for (String attr : this.attributes)
				{
					if (attr != null && (!hasAttrFilter || !disabledAttributes.contains(attr.toLowerCase(Locale.ROOT))))
					{
						filtered.add(attr);
					}
				}
				filteredCopy.setAttributes(filtered);
			}

			filteredCopy.setWeakness(weaknessDisabled ? null : this.weakness);
			copy = filteredCopy;
		}

		if (hasReductions)
		{
			copy = reductions.apply(copy);
		}
		return copy;
	}

	@Data
	public static class Skills
	{
		private int atk;
		private int def;
		private int hp;
		private int magic;
		private int ranged;
		private int str;
	}

	@Data
	public static class Offensive
	{
		private int atk;
		private int magic;

		@SerializedName("magic_str")
		private int magicStr;

		private int ranged;

		@SerializedName("ranged_str")
		private int rangedStr;

		private int str;
	}

	@Data
	public static class Defensive
	{
		@SerializedName("flat_armour")
		private int flatArmour;

		private int stab;
		private int slash;
		private int crush;
		private int magic;
		private int light;
		private int standard;
		private int heavy;
	}

	@Data
	public static class Weakness
	{
		private String element;
		private int severity;
	}
}
