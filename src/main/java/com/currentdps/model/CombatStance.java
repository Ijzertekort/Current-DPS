package com.currentdps.model;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum CombatStance
{
	ACCURATE("Accurate"),
	AGGRESSIVE("Aggressive"),
	CONTROLLED("Controlled"),
	DEFENSIVE("Defensive"),
	RAPID("Rapid"),
	LONGRANGE("Longrange"),
	AUTOCAST("Autocast"),
	DEFENSIVE_AUTOCAST("Defensive Autocast"),
	NONE("None");

	private final String displayName;

	public boolean isAutocast()
	{
		return this == AUTOCAST || this == DEFENSIVE_AUTOCAST;
	}

	public int getMeleeAttackBonus()
	{
		if (this == ACCURATE)
		{
			return 3;
		}
		if (this == CONTROLLED)
		{
			return 1;
		}
		return 0;
	}

	public int getMeleeStrengthBonus()
	{
		if (this == AGGRESSIVE)
		{
			return 3;
		}
		if (this == CONTROLLED)
		{
			return 1;
		}
		return 0;
	}

	public int getRangedAttackBonus()
	{
		return this == ACCURATE ? 3 : 0;
	}
}
