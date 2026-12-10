package com.currentdps.model;

import lombok.Value;

@Value
public class CombatStyleOption
{
	String name;
	AttackType attackType;
	CombatStance stance;

	public String getFormattedSummary()
	{
		if (attackType == AttackType.NONE)
		{
			return name;
		}
		return name + " (" + attackType.getDisplayName() + " - " + stance.getDisplayName() + ")";
	}
}
