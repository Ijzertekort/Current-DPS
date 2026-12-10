package com.currentdps.model;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum AttackType
{
	STAB("Stab", true),
	SLASH("Slash", true),
	CRUSH("Crush", true),
	RANGED("Ranged", false),
	MAGIC("Magic", false),
	NONE("None", false);

	private final String displayName;
	private final boolean melee;
}
