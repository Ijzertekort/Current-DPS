package com.currentdps.model;

import com.currentdps.data.MonsterStats;
import java.util.List;
import lombok.Builder;
import lombok.Value;

@Value
@Builder
public class DpsResult
{
	String targetName;
	int npcId;
	int combatLevel;
	int npcSize;
	MonsterStats monsterStats;
	boolean exactMonsterIdMatch;
	boolean onSlayerTask;
	PlayerState playerState;

	int maxAttackRoll;
	int npcDefenceRoll;
	double dps;
	int minHit;
	int maxHit;
	double expectedHit;
	double accuracy;
	int attackSpeedTicks;
	double expectedTtkSeconds;
	boolean immune;
	boolean placeholder;

	List<ActiveBonus> activeBonuses;

	@Value
	public static class ActiveBonus
	{
		String source;
		String effect;
	}
}
