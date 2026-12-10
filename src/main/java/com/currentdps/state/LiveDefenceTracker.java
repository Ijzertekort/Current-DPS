package com.currentdps.state;

import com.currentdps.data.EquipmentDatabase;
import com.currentdps.model.DefenceReductions;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import javax.inject.Inject;
import javax.inject.Singleton;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.Actor;
import net.runelite.api.Client;
import net.runelite.api.EquipmentInventorySlot;
import net.runelite.api.GameState;
import net.runelite.api.Hitsplat;
import net.runelite.api.Item;
import net.runelite.api.ItemContainer;
import net.runelite.api.NPC;
import net.runelite.api.Player;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.events.HitsplatApplied;
import net.runelite.api.events.NpcDespawned;
import net.runelite.api.events.VarbitChanged;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.gameval.VarPlayerID;
import net.runelite.client.party.PartyMember;
import net.runelite.client.party.PartyService;
import net.runelite.client.plugins.specialcounter.SpecialCounterUpdate;
import net.runelite.client.plugins.specialcounter.SpecialWeapon;

/**
 * Tracks live per-NPC defence reductions from both local special attacks (solo)
 * and RuneLite Party {@link SpecialCounterUpdate} messages (teammates in raids/bosses).
 */
@Slf4j
@Singleton
public class LiveDefenceTracker
{
	private static final int LOCAL_SPEC_WINDOW_TICKS = 6;

	private final Client client;
	private final PartyService partyService;
	private final EquipmentDatabase equipmentDatabase;

	private final Map<Integer, DefenceReductions> reductionsByNpcIndex = new ConcurrentHashMap<>();
	private final Map<String, Integer> recentLocalSpecTicks = new ConcurrentHashMap<>();

	private int lastSpecEnergy = -1;
	private SpecialWeapon pendingLocalWeapon;
	private int pendingLocalNpcIndex = -1;
	private int pendingLocalTick = -1;

	@Inject
	public LiveDefenceTracker(Client client, PartyService partyService, EquipmentDatabase equipmentDatabase)
	{
		this.client = client;
		this.partyService = partyService;
		this.equipmentDatabase = equipmentDatabase;
	}

	public DefenceReductions getReductions(int npcIndex)
	{
		return reductionsByNpcIndex.getOrDefault(npcIndex, DefenceReductions.NONE);
	}

	public void clear()
	{
		reductionsByNpcIndex.clear();
		recentLocalSpecTicks.clear();
		lastSpecEnergy = -1;
		pendingLocalWeapon = null;
		pendingLocalNpcIndex = -1;
		pendingLocalTick = -1;
	}

	public boolean onGameStateChanged(GameStateChanged event)
	{
		GameState gs = event.getGameState();
		if (gs == GameState.LOGIN_SCREEN || gs == GameState.HOPPING || gs == GameState.LOADING)
		{
			boolean hadEntries = !reductionsByNpcIndex.isEmpty();
			clear();
			return hadEntries;
		}
		return false;
	}

	public boolean onNpcDespawned(NpcDespawned event)
	{
		NPC npc = event.getNpc();
		if (npc == null)
		{
			return false;
		}
		return reductionsByNpcIndex.remove(npc.getIndex()) != null;
	}

	public void onVarbitChanged(VarbitChanged event)
	{
		if (event.getVarpId() != VarPlayerID.SA_ENERGY)
		{
			return;
		}

		int currentEnergy = event.getValue();
		if (lastSpecEnergy >= 0 && currentEnergy < lastSpecEnergy)
		{
			SpecialWeapon specWeapon = detectEquippedSpecialWeapon();
			if (specWeapon != null)
			{
				Player local = client.getLocalPlayer();
				Actor interacting = local != null ? local.getInteracting() : null;
				if (interacting instanceof NPC)
				{
					pendingLocalWeapon = specWeapon;
					pendingLocalNpcIndex = ((NPC) interacting).getIndex();
					pendingLocalTick = client.getTickCount();
				}
			}
		}
		lastSpecEnergy = currentEnergy;
	}

	public boolean onHitsplatApplied(HitsplatApplied event)
	{
		if (pendingLocalWeapon == null || pendingLocalNpcIndex < 0)
		{
			return false;
		}

		int nowTick = client.getTickCount();
		if (nowTick - pendingLocalTick > LOCAL_SPEC_WINDOW_TICKS)
		{
			pendingLocalWeapon = null;
			pendingLocalNpcIndex = -1;
			return false;
		}

		Actor actor = event.getActor();
		Hitsplat hitsplat = event.getHitsplat();
		if (!(actor instanceof NPC) || hitsplat == null || !hitsplat.isMine())
		{
			return false;
		}

		NPC npc = (NPC) actor;
		if (npc.getIndex() != pendingLocalNpcIndex)
		{
			return false;
		}

		int damage = hitsplat.getAmount();
		SpecialWeapon weapon = pendingLocalWeapon;

		// Tonalztics of Ralos hits twice per spec; keep pending open briefly for its 2nd hit
		if (weapon != SpecialWeapon.TONALZTICS_OF_RALOS)
		{
			pendingLocalWeapon = null;
			pendingLocalNpcIndex = -1;
		}

		if (damage <= 0)
		{
			return false;
		}

		String dedupKey = npc.getIndex() + ":" + weapon.name();
		recentLocalSpecTicks.put(dedupKey, nowTick);
		return applyReduction(npc.getIndex(), weapon, damage);
	}

	public boolean onSpecialCounterUpdate(SpecialCounterUpdate event)
	{
		if (event == null || event.getWeapon() == null || event.getHit() <= 0)
		{
			return false;
		}
		if (event.getWorld() != client.getWorld())
		{
			return false;
		}

		int npcIndex = event.getNpcIndex();
		SpecialWeapon weapon = event.getWeapon();

		// Deduplicate our own echoed party message if we already tracked it locally via HitsplatApplied
		if (isLocalPartyMember(event))
		{
			String dedupKey = npcIndex + ":" + weapon.name();
			Integer localTick = recentLocalSpecTicks.get(dedupKey);
			if (localTick != null && Math.abs(client.getTickCount() - localTick) <= LOCAL_SPEC_WINDOW_TICKS)
			{
				recentLocalSpecTicks.remove(dedupKey);
				return false;
			}
		}

		return applyReduction(npcIndex, weapon, event.getHit());
	}

	private boolean isLocalPartyMember(SpecialCounterUpdate event)
	{
		if (partyService == null)
		{
			return false;
		}
		PartyMember local = partyService.getLocalMember();
		return local != null && local.getMemberId() == event.getMemberId();
	}

	private boolean applyReduction(int npcIndex, SpecialWeapon weapon, int hit)
	{
		DefenceReductions current = reductionsByNpcIndex.getOrDefault(npcIndex, DefenceReductions.NONE);
		DefenceReductions updated = accumulate(current, weapon, hit);
		if (updated.equals(current))
		{
			return false;
		}
		reductionsByNpcIndex.put(npcIndex, updated);
		log.debug("Applied live {} (hit={}) to NPC index {} -> {}", weapon, hit, npcIndex, updated);
		return true;
	}

	public static DefenceReductions accumulate(DefenceReductions base, SpecialWeapon weapon, int hit)
	{
		if (weapon == null || hit <= 0)
		{
			return base;
		}
		DefenceReductions.DefenceReductionsBuilder b = base.toBuilder();
		switch (weapon)
		{
			case ELDER_MAUL:
				b.elderMaul(base.getElderMaul() + 1);
				break;
			case DRAGON_WARHAMMER:
				b.dwh(base.getDwh() + 1);
				break;
			case BANDOS_GODSWORD:
				b.bgs(base.getBgs() + hit);
				break;
			case BONE_DAGGER:
			case DORGESHUUN_CROSSBOW:
				b.boneDagger(base.getBoneDagger() + hit);
				break;
			case ARCLIGHT:
			case DARKLIGHT:
				b.arclight(base.getArclight() + 1);
				break;
			case EMBERLIGHT:
				b.emberlight(base.getEmberlight() + 1);
				break;
			case TONALZTICS_OF_RALOS:
				b.tonalztic(base.getTonalztic() + 1);
				break;
			case ACCURSED_SCEPTRE:
				b.accursed(true);
				break;
			case SEERCULL:
				b.seercull(base.getSeercull() + hit);
				break;
			case EYE_OF_AYAK:
				b.ayak(base.getAyak() + hit);
				break;
			default:
				return base;
		}
		return b.build();
	}

	private SpecialWeapon detectEquippedSpecialWeapon()
	{
		ItemContainer worn = client.getItemContainer(InventoryID.WORN);
		if (worn == null)
		{
			return null;
		}
		Item weaponItem = worn.getItem(EquipmentInventorySlot.WEAPON.getSlotIdx());
		if (weaponItem == null || weaponItem.getId() <= 0)
		{
			return null;
		}
		int id = weaponItem.getId();
		int canonicalId = equipmentDatabase.getCanonicalId(id);
		for (SpecialWeapon sw : SpecialWeapon.values())
		{
			for (int swId : sw.getItemID())
			{
				if (swId == id || swId == canonicalId)
				{
					return sw;
				}
			}
		}
		return null;
	}
}
