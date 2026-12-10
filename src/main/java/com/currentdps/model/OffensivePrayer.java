package com.currentdps.model;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import net.runelite.api.Prayer;

@Getter
@RequiredArgsConstructor
public enum OffensivePrayer
{
	// Melee offensive prayers
	BURST_OF_STRENGTH(Prayer.BURST_OF_STRENGTH, 116, "Burst of Strength", "+5% Melee Strength", 100, 105, 100, 100, 100, 0),
	CLARITY_OF_THOUGHT(Prayer.CLARITY_OF_THOUGHT, 117, "Clarity of Thought", "+5% Melee Attack", 105, 100, 100, 100, 100, 0),
	SUPERHUMAN_STRENGTH(Prayer.SUPERHUMAN_STRENGTH, 119, "Superhuman Strength", "+10% Melee Strength", 100, 110, 100, 100, 100, 0),
	IMPROVED_REFLEXES(Prayer.IMPROVED_REFLEXES, 120, "Improved Reflexes", "+10% Melee Attack", 110, 100, 100, 100, 100, 0),
	ULTIMATE_STRENGTH(Prayer.ULTIMATE_STRENGTH, 125, "Ultimate Strength", "+15% Melee Strength", 100, 115, 100, 100, 100, 0),
	INCREDIBLE_REFLEXES(Prayer.INCREDIBLE_REFLEXES, 126, "Incredible Reflexes", "+15% Melee Attack", 115, 100, 100, 100, 100, 0),
	CHIVALRY(Prayer.CHIVALRY, 945, "Chivalry", "+15% Melee Atk, +18% Melee Str", 115, 118, 100, 100, 100, 0),
	PIETY(Prayer.PIETY, 946, "Piety", "+20% Melee Atk, +23% Melee Str", 120, 123, 100, 100, 100, 0),
	ZEAL(Prayer.ZEAL, 8595, "Zeal", "+25% Melee Atk, +28% Melee Str", 125, 128, 100, 100, 100, 0),

	// Ranged offensive prayers
	SHARP_EYE(Prayer.SHARP_EYE, 133, "Sharp Eye", "+5% Ranged Atk & Str", 100, 100, 105, 105, 100, 0),
	HAWK_EYE(Prayer.HAWK_EYE, 502, "Hawk Eye", "+10% Ranged Atk & Str", 100, 100, 110, 110, 100, 0),
	EAGLE_EYE(Prayer.EAGLE_EYE, 504, "Eagle Eye", "+15% Ranged Atk & Str", 100, 100, 115, 115, 100, 0),
	DEADEYE(Prayer.DEADEYE, 1422, "Deadeye", "+18% Ranged Atk & Str", 100, 100, 118, 118, 100, 0),
	RIGOUR(Prayer.RIGOUR, 1420, "Rigour", "+20% Ranged Atk, +23% Ranged Str", 100, 100, 120, 123, 100, 0),

	// Magic offensive prayers (post-Project Rebalance magic damage in tenths of %)
	MYSTIC_WILL(Prayer.MYSTIC_WILL, 134, "Mystic Will", "+5% Magic Attack", 100, 100, 100, 100, 105, 0),
	MYSTIC_LORE(Prayer.MYSTIC_LORE, 503, "Mystic Lore", "+10% Magic Atk, +1% Magic Dmg", 100, 100, 100, 100, 110, 10),
	MYSTIC_MIGHT(Prayer.MYSTIC_MIGHT, 505, "Mystic Might", "+15% Magic Atk, +2% Magic Dmg", 100, 100, 100, 100, 115, 20),
	MYSTIC_VIGOUR(Prayer.MYSTIC_VIGOUR, 1423, "Mystic Vigour", "+18% Magic Atk, +3% Magic Dmg", 100, 100, 100, 100, 118, 30),
	AUGURY(Prayer.AUGURY, 1421, "Augury", "+25% Magic Atk, +4% Magic Dmg", 100, 100, 100, 100, 125, 40);

	private final Prayer runelitePrayer;
	private final int spriteId;
	private final String displayName;
	private final String summary;
	private final int meleeAttackPercent;
	private final int meleeStrengthPercent;
	private final int rangedAttackPercent;
	private final int rangedStrengthPercent;
	private final int magicAttackPercent;
	private final int magicDamageTenths;
}
