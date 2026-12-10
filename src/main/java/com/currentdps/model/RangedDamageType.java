package com.currentdps.model;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum RangedDamageType
{
	LIGHT("Light"),
	STANDARD("Standard"),
	HEAVY("Heavy"),
	MIXED("Mixed"),
	NONE("None");

	private final String displayName;
}
