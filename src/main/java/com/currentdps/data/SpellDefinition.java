package com.currentdps.data;

import com.google.gson.annotations.SerializedName;
import lombok.Data;

@Data
public class SpellDefinition
{
	private String name;

	@SerializedName("max_hit")
	private int maxHit;

	private String spellbook;
	private String element;
}
