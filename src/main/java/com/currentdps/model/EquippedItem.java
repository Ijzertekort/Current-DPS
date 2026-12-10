package com.currentdps.model;

import lombok.Builder;
import lombok.Value;
import net.runelite.api.EquipmentInventorySlot;

@Value
@Builder
public class EquippedItem
{
	EquipmentInventorySlot slot;
	int itemId;
	int canonicalId;
	String name;
	String canonicalName;
	String version;
	String category;
	boolean twoHanded;
	int astab;
	int aslash;
	int acrush;
	int amagic;
	int arange;
	int dstab;
	int dslash;
	int dcrush;
	int dmagic;
	int drange;
	int meleeStrength;
	int rangedStrength;
	int magicDamageTenths;
	int prayer;
	int baseSpeed;
}
