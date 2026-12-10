package com.currentdps.model;

import com.currentdps.data.MonsterStats;
import lombok.Builder;
import lombok.Value;

/**
 * Models all OSRS target defence and magic-defence reduction special attacks/spells,
 * following the exact integer truncation and application order of the OSRS Wiki DPS Calculator.
 */
@Value
@Builder(toBuilder = true)
public class DefenceReductions
{
	public static final DefenceReductions NONE = DefenceReductions.builder().build();

	boolean accursed;
	boolean vulnerability;
	int elderMaul;
	int dwh;
	int arclight;
	int emberlight;
	int tonalztic;
	int bgs;
	int boneDagger;
	int seercull;
	int ayak;

	public boolean isEmpty()
	{
		return !accursed
			&& !vulnerability
			&& elderMaul <= 0
			&& dwh <= 0
			&& arclight <= 0
			&& emberlight <= 0
			&& tonalztic <= 0
			&& bgs <= 0
			&& boneDagger <= 0
			&& seercull <= 0
			&& ayak <= 0;
	}

	/**
	 * Returns the minimum Defence level a monster can be drained to (0 if uncapped).
	 */
	public static int getDefenceFloor(MonsterStats monster)
	{
		if (monster == null || monster.getSkills() == null)
		{
			return 0;
		}

		String name = monster.getName() != null ? monster.getName().toLowerCase() : "";
		int baseDef = monster.getSkills().getDef();

		if (name.contains("verzik vitur") || name.contains("vardorvis"))
		{
			return baseDef;
		}
		if (name.contains("sotetseg"))
		{
			return 100;
		}
		if (name.contains("nightmare"))
		{
			return 120;
		}
		if (name.contains("akkha"))
		{
			return 70;
		}
		if (name.contains("ba-ba"))
		{
			return 60;
		}
		if (name.contains("kephri"))
		{
			return 60;
		}
		if (name.contains("zebak"))
		{
			return 50;
		}
		if (name.contains("warden") && (monster.getId() >= 11761 && monster.getId() <= 11764))
		{
			return 120;
		}
		if (name.contains("obelisk") && monster.getId() == 11751)
		{
			return 60;
		}
		if (name.equals("nex"))
		{
			return 250;
		}
		if (name.contains("araxxor"))
		{
			return 90;
		}
		if (name.contains("hueycoatl"))
		{
			return 120;
		}
		if (name.equals("yama"))
		{
			return 145;
		}

		return 0;
	}

	/**
	 * Applies all configured reductions to a copy of {@code monster} in OSRS Wiki order.
	 */
	public MonsterStats apply(MonsterStats monster)
	{
		if (monster == null || monster.getSkills() == null || isEmpty())
		{
			return monster;
		}

		int baseAtk = monster.getSkills().getAtk();
		int baseStr = monster.getSkills().getStr();
		int baseDef = monster.getSkills().getDef();
		int baseMag = monster.getSkills().getMagic();
		int baseRng = monster.getSkills().getRanged();
		int defFloor = getDefenceFloor(monster);

		int atk = baseAtk;
		int str = baseStr;
		int def = baseDef;
		int mag = baseMag;
		int rng = baseRng;

		// 1. Accursed sceptre (-15% Def & Magic) or Vulnerability (-10% Def)
		if (accursed)
		{
			def = Math.max(defFloor, (def * 17) / 20);
			mag = Math.max(0, (mag * 17) / 20);
		}
		else if (vulnerability)
		{
			def = Math.max(defFloor, (def * 9) / 10);
		}

		// 2. Elder maul (-35% current Def per hit, multiplicative)
		for (int i = 0; i < elderMaul; i++)
		{
			def = Math.max(defFloor, def - (def * 35) / 100);
		}

		// 3. Dragon warhammer (-30% current Def per hit, multiplicative)
		for (int i = 0; i < dwh; i++)
		{
			def = Math.max(defFloor, def - (def * 3) / 10);
		}

		// 4. Arclight (additive off base stats: 10% + 1 vs demons, 5% + 1 vs non-demons)
		boolean isDemon = monster.hasAttribute("demon");
		if (arclight > 0)
		{
			int num = isDemon ? 2 : 1;
			atk = Math.max(0, atk - arclight * ((num * baseAtk) / 20 + 1));
			str = Math.max(0, str - arclight * ((num * baseStr) / 20 + 1));
			def = Math.max(defFloor, def - arclight * ((num * baseDef) / 20 + 1));
		}

		// 5. Emberlight (additive off base stats: 15% + 1 vs demons, 5% + 1 vs non-demons)
		if (emberlight > 0)
		{
			int num = isDemon ? 3 : 1;
			atk = Math.max(0, atk - emberlight * ((num * baseAtk) / 20 + 1));
			str = Math.max(0, str - emberlight * ((num * baseStr) / 20 + 1));
			def = Math.max(defFloor, def - emberlight * ((num * baseDef) / 20 + 1));
		}

		// 6. Tonalztics of Ralos (each successful hit drains floor(current Magic / 8) = 12.5% of Magic level)
		for (int i = 0; i < tonalztic; i++)
		{
			def = Math.max(defFloor, def - (mag / 8));
		}

		// 7. Bone dagger (flat Defence drain equal to damage dealt, does not spill over)
		if (boneDagger > 0)
		{
			def = Math.max(defFloor, def - boneDagger);
		}

		// 8. Seercull (flat Magic level drain equal to damage dealt)
		if (seercull > 0)
		{
			mag = Math.max(0, mag - seercull);
		}

		// 9. Bandos godsword (flat drain cascading Def -> Str -> Atk -> Magic -> Ranged)
		int bgsRem = bgs;
		if (bgsRem > 0)
		{
			int startDef = def;
			def = Math.max(defFloor, def - bgsRem);
			bgsRem = def > 0 ? 0 : (bgsRem - startDef);

			if (bgsRem > 0)
			{
				int startStr = str;
				str = Math.max(0, str - bgsRem);
				bgsRem = str > 0 ? 0 : (bgsRem - startStr);
			}
			if (bgsRem > 0)
			{
				int startAtk = atk;
				atk = Math.max(0, atk - bgsRem);
				bgsRem = atk > 0 ? 0 : (bgsRem - startAtk);
			}
			if (bgsRem > 0)
			{
				int startMag = mag;
				mag = Math.max(0, mag - bgsRem);
				bgsRem = mag > 0 ? 0 : (bgsRem - startMag);
			}
			if (bgsRem > 0)
			{
				rng = Math.max(0, rng - bgsRem);
			}
		}

		// 10. Eye of Ayak (Soul Rend: reduces Magic Defence bonus by damage dealt, clamped at 0)
		MonsterStats.Defensive newDefStats = monster.getDefensive();
		if (ayak > 0 && newDefStats != null && newDefStats.getMagic() > 0)
		{
			MonsterStats.Defensive defCopy = new MonsterStats.Defensive();
			defCopy.setFlatArmour(newDefStats.getFlatArmour());
			defCopy.setStab(newDefStats.getStab());
			defCopy.setSlash(newDefStats.getSlash());
			defCopy.setCrush(newDefStats.getCrush());
			defCopy.setMagic(Math.max(0, newDefStats.getMagic() - ayak));
			defCopy.setLight(newDefStats.getLight());
			defCopy.setStandard(newDefStats.getStandard());
			defCopy.setHeavy(newDefStats.getHeavy());
			newDefStats = defCopy;
		}

		MonsterStats copy = new MonsterStats();
		copy.setId(monster.getId());
		copy.setName(monster.getName());
		copy.setVersion(monster.getVersion());
		copy.setLevel(monster.getLevel());
		copy.setSpeed(monster.getSpeed());
		copy.setStyle(monster.getStyle());
		copy.setSize(monster.getSize());
		copy.setMaxHit(monster.getMaxHit());
		copy.setOffensive(monster.getOffensive());
		copy.setDefensive(newDefStats);
		copy.setAttributes(monster.getAttributes());
		copy.setSlayerMonster(monster.isSlayerMonster());
		copy.setWeakness(monster.getWeakness());

		MonsterStats.Skills skCopy = new MonsterStats.Skills();
		skCopy.setAtk(atk);
		skCopy.setStr(str);
		skCopy.setDef(def);
		skCopy.setHp(monster.getSkills().getHp());
		skCopy.setMagic(mag);
		skCopy.setRanged(rng);
		copy.setSkills(skCopy);

		copy.setDrainedDef(Math.max(0, baseDef - def));
		copy.setDrainedMagic(Math.max(0, baseMag - mag));
		int baseMagDef = monster.getDefensive() != null ? monster.getDefensive().getMagic() : 0;
		int newMagDef = newDefStats != null ? newDefStats.getMagic() : 0;
		copy.setDrainedMagicDef(Math.max(0, baseMagDef - newMagDef));
		return copy;
	}
}
