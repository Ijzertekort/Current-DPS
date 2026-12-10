package com.currentdps.data;

import com.google.gson.annotations.SerializedName;
import lombok.Data;

@Data
public class EquipmentDefinition
{
	private int id;
	private String name;
	private String version;
	private String slot;
	private int speed;
	private String category;
	private boolean isTwoHanded;
	private Bonuses bonuses;
	private CombatBonuses offensive;
	private CombatBonuses defensive;

	public String getDisplayLabel()
	{
		if (version != null && !version.isEmpty())
		{
			return name + " (" + version + ")";
		}
		return name != null ? name : ("Item " + id);
	}

	@Data
	public static class Bonuses
	{
		private int str;

		@SerializedName("ranged_str")
		private int rangedStr;

		@SerializedName("magic_str")
		private int magicStr;

		private int prayer;
	}

	@Data
	public static class CombatBonuses
	{
		private int stab;
		private int slash;
		private int crush;
		private int magic;
		private int ranged;
	}
}
