package com.currentdps;

import com.currentdps.data.EquipmentDatabase;
import com.currentdps.data.EquipmentDefinition;
import com.currentdps.data.MonsterDatabase;
import com.currentdps.data.MonsterStats;
import com.currentdps.data.SpellDefinition;
import com.currentdps.dps.DpsCalculator;
import com.currentdps.model.CombatStyleOption;
import com.currentdps.model.DefenceReductions;
import com.currentdps.model.DpsResult;
import com.currentdps.model.EquipmentCategory;
import com.currentdps.model.EquippedItem;
import com.currentdps.model.OffensivePrayer;
import com.currentdps.model.PlayerState;
import com.currentdps.state.LiveDefenceTracker;
import com.currentdps.state.PlayerLoadoutHelper;
import com.currentdps.state.PlayerStateExtractor;
import com.currentdps.ui.CurrentDpsOverlay;
import com.currentdps.ui.CurrentDpsPanel;
import com.currentdps.ui.PluginIconFactory;
import com.google.inject.Provides;
import java.awt.event.KeyEvent;
import java.lang.ref.WeakReference;
import java.util.Collections;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import javax.inject.Inject;
import javax.swing.SwingUtilities;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.Actor;
import net.runelite.api.Client;
import net.runelite.api.EquipmentInventorySlot;
import net.runelite.api.GameState;
import net.runelite.api.MenuAction;
import net.runelite.api.NPC;
import net.runelite.api.NPCComposition;
import net.runelite.api.Player;
import net.runelite.api.events.FocusChanged;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.events.GameTick;
import net.runelite.api.events.HitsplatApplied;
import net.runelite.api.events.ItemContainerChanged;
import net.runelite.api.events.MenuEntryAdded;
import net.runelite.api.events.NpcDespawned;
import net.runelite.api.events.StatChanged;
import net.runelite.api.events.VarbitChanged;
import net.runelite.api.gameval.InventoryID;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.config.Keybind;
import net.runelite.client.eventbus.EventBus;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.events.ConfigChanged;
import net.runelite.client.events.OverlayMenuClicked;
import net.runelite.client.game.ItemManager;
import net.runelite.client.game.SpriteManager;
import net.runelite.client.input.KeyListener;
import net.runelite.client.input.KeyManager;
import net.runelite.client.party.WSClient;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDependency;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.plugins.slayer.SlayerPlugin;
import net.runelite.client.plugins.specialcounter.SpecialCounterUpdate;
import net.runelite.client.ui.ClientToolbar;
import net.runelite.client.ui.NavigationButton;
import net.runelite.client.ui.overlay.OverlayManager;
import net.runelite.client.ui.overlay.OverlayMenuEntry;
import net.runelite.client.util.Text;

@Slf4j
@PluginDependency(SlayerPlugin.class)
@PluginDescriptor(
	name = "Current DPS",
	description = "Shows your current DPS in a mouse tooltip and interactive sidebar calculator when hovering or right-clicking monsters",
	tags = {"combat", "dps", "damage", "calculator", "pvm", "tooltip"}
)
public class CurrentDpsPlugin extends Plugin
{
	private static final String VIEW_DPS_OPTION = "View DPS";

	@Inject
	private Client client;

	@Inject
	private EventBus eventBus;

	@Inject
	private ClientThread clientThread;

	@Inject
	private CurrentDpsConfig config;

	@Inject
	private OverlayManager overlayManager;

	@Inject
	private KeyManager keyManager;

	@Inject
	private CurrentDpsOverlay overlay;

	@Inject
	private ClientToolbar clientToolbar;

	@Inject
	private ItemManager itemManager;

	@Inject
	private SpriteManager spriteManager;

	@Inject
	private MonsterDatabase monsterDatabase;

	@Inject
	private EquipmentDatabase equipmentDatabase;

	@Inject
	private PlayerStateExtractor playerStateExtractor;

	@Inject
	private LiveDefenceTracker liveDefenceTracker;

	@Inject
	private WSClient wsClient;

	@Inject
	private DpsCalculator dpsCalculator;

	private CurrentDpsPanel panel;
	private NavigationButton navButton;

	// Live in-game player state (updated on ClientThread)
	private volatile PlayerState livePlayerState;
	private volatile boolean tooltipHotkeyHeld;
	private volatile boolean tooltipToggledOn;
	private boolean refreshScheduled;

	private final KeyListener tooltipHotkeyListener = new KeyListener()
	{
		@Override
		public void keyTyped(KeyEvent e)
		{
		}

		@Override
		public void keyPressed(KeyEvent e)
		{
			if (!config.requireHotkey())
			{
				return;
			}

			Keybind keybind = config.tooltipHotkey();
			if (keybind == null || Keybind.NOT_SET.equals(keybind))
			{
				return;
			}

			if (keybind.matches(e))
			{
				if (!tooltipHotkeyHeld)
				{
					tooltipHotkeyHeld = true;
					if (config.toggleTooltipHotkey())
					{
						tooltipToggledOn = !tooltipToggledOn;
					}
				}
			}
		}

		@Override
		public void keyReleased(KeyEvent e)
		{
			if (!tooltipHotkeyHeld)
			{
				return;
			}

			Keybind keybind = config.tooltipHotkey();
			if (keybind == null || Keybind.NOT_SET.equals(keybind))
			{
				tooltipHotkeyHeld = false;
				return;
			}

			if (isReleaseOfKeybind(keybind, e))
			{
				tooltipHotkeyHeld = false;
			}
		}
	};

	private static boolean isReleaseOfKeybind(Keybind keybind, KeyEvent e)
	{
		if (keybind.matches(e))
		{
			return true;
		}
		int releasedCode = e.getExtendedKeyCode();
		if (keybind.getKeyCode() != KeyEvent.VK_UNDEFINED && releasedCode == keybind.getKeyCode())
		{
			return true;
		}
		Integer releasedModifier = Keybind.getModifierForKeyCode(releasedCode);
		return releasedModifier != null && (keybind.getModifiers() & releasedModifier) != 0;
	}

	// Fast hover tooltip cache (only recomputes when hovered NPC, livePlayerState, or live defence reductions change)
	private int cachedHoverNpcIndex = -1;
	private int cachedHoverNpcId = -1;
	private boolean cachedHoverOnTask;
	private PlayerState cachedHoverPlayerRef;
	private DefenceReductions cachedHoverReductions;
	private DpsResult cachedHoverResult;

	// Sidebar interactive calculator state (empty by default until View DPS, Sync, or manual edit)
	private volatile boolean sidebarInitialized;
	private volatile PlayerState sidebarLoadout;
	private volatile MonsterStats sidebarMonster;
	private volatile String sidebarTargetName;
	private volatile int sidebarNpcId = -1;
	private volatile int sidebarCombatLevel;
	private volatile int sidebarNpcSize = 1;
	private volatile boolean sidebarExactIdMatch;
	private volatile boolean sidebarOnSlayerTask;
	private volatile boolean sidebarCustomMode;
	private final Set<String> sidebarDisabledAttributes = ConcurrentHashMap.newKeySet();
	private volatile boolean sidebarWeaknessDisabled;
	private volatile DefenceReductions sidebarDefenceReductions = DefenceReductions.NONE;
	private WeakReference<NPC> pinnedNpcRef = new WeakReference<>(null);

	@Override
	protected void startUp() throws Exception
	{
		monsterDatabase.load();
		equipmentDatabase.load();

		sidebarInitialized = false;
		sidebarMonster = null;
		sidebarLoadout = null;
		sidebarTargetName = null;
		sidebarNpcId = -1;
		sidebarDisabledAttributes.clear();
		sidebarWeaknessDisabled = false;
		sidebarDefenceReductions = DefenceReductions.NONE;

		overlayManager.add(overlay);
		keyManager.registerKeyListener(tooltipHotkeyListener);
		wsClient.registerMessage(SpecialCounterUpdate.class);
		liveDefenceTracker.clear();

		panel = new CurrentDpsPanel(
			itemManager,
			spriteManager,
			monsterDatabase,
			equipmentDatabase,
			createSidebarListener()
		);

		navButton = NavigationButton.builder()
			.tooltip("Current DPS")
			.icon(PluginIconFactory.createSidebarIcon())
			.priority(6)
			.panel(panel)
			.build();

		clientToolbar.addNavigation(navButton);
		panel.showEmptyState();

		clientThread.invokeLater(() ->
		{
			if (client.getGameState() == GameState.LOGGED_IN)
			{
				refreshLivePlayerState();
			}
		});

		log.info("Current DPS plugin started");
	}

	@Override
	protected void shutDown() throws Exception
	{
		keyManager.unregisterKeyListener(tooltipHotkeyListener);
		tooltipHotkeyHeld = false;
		tooltipToggledOn = false;
		overlayManager.remove(overlay);
		if (navButton != null)
		{
			clientToolbar.removeNavigation(navButton);
			navButton = null;
		}
		panel = null;
		livePlayerState = null;
		cachedHoverResult = null;
		liveDefenceTracker.clear();
		pinnedNpcRef = new WeakReference<>(null);
		log.info("Current DPS plugin stopped");
	}

	@Subscribe
	public void onConfigChanged(ConfigChanged event)
	{
		if (!"currentdps".equals(event.getGroup()))
		{
			return;
		}
		String key = event.getKey();
		if ("requireHotkey".equals(key) || "toggleTooltipHotkey".equals(key) || "tooltipHotkey".equals(key))
		{
			tooltipHotkeyHeld = false;
			tooltipToggledOn = false;
		}
	}

	@Subscribe
	public void onFocusChanged(FocusChanged event)
	{
		if (!event.isFocused())
		{
			tooltipHotkeyHeld = false;
		}
	}

	public boolean isTooltipHotkeyActive()
	{
		return config.toggleTooltipHotkey() ? tooltipToggledOn : tooltipHotkeyHeld;
	}

	@Subscribe
	public void onGameStateChanged(GameStateChanged event)
	{
		if (liveDefenceTracker.onGameStateChanged(event))
		{
			onLiveDefenceReductionsChanged();
		}
		if (event.getGameState() == GameState.LOGGED_IN)
		{
			refreshLivePlayerState();
		}
		else if (event.getGameState() == GameState.LOGIN_SCREEN)
		{
			livePlayerState = null;
			cachedHoverResult = null;
		}
	}

	@Subscribe
	public void onNpcDespawned(NpcDespawned event)
	{
		if (liveDefenceTracker.onNpcDespawned(event))
		{
			onLiveDefenceReductionsChanged();
		}
	}

	@Subscribe
	public void onHitsplatApplied(HitsplatApplied event)
	{
		if (liveDefenceTracker.onHitsplatApplied(event))
		{
			onLiveDefenceReductionsChanged();
		}
	}

	@Subscribe
	public void onSpecialCounterUpdate(SpecialCounterUpdate event)
	{
		if (liveDefenceTracker.onSpecialCounterUpdate(event))
		{
			onLiveDefenceReductionsChanged();
		}
	}

	private void onLiveDefenceReductionsChanged()
	{
		cachedHoverResult = null;
		if (sidebarInitialized && !sidebarCustomMode)
		{
			NPC livePinned = pinnedNpcRef.get();
			if (livePinned != null)
			{
				sidebarDefenceReductions = liveDefenceTracker.getReductions(livePinned.getIndex());
				recalculateAndRenderSidebar();
			}
		}
	}

	@Subscribe
	public void onItemContainerChanged(ItemContainerChanged event)
	{
		if (event.getContainerId() == InventoryID.WORN)
		{
			scheduleLiveRefresh();
		}
	}

	@Subscribe
	public void onStatChanged(StatChanged event)
	{
		scheduleLiveRefresh();
	}

	@Subscribe
	public void onGameTick(GameTick event)
	{
		if (client.getGameState() == GameState.LOGGED_IN)
		{
			refreshLivePlayerState();
		}
	}

	@Subscribe
	public void onVarbitChanged(VarbitChanged event)
	{
		liveDefenceTracker.onVarbitChanged(event);
		if (client.getGameState() == GameState.LOGGED_IN)
		{
			scheduleLiveRefresh();
		}
	}

	private void scheduleLiveRefresh()
	{
		if (refreshScheduled || client.getGameState() != GameState.LOGGED_IN)
		{
			return;
		}
		refreshScheduled = true;
		clientThread.invokeLater(() ->
		{
			refreshScheduled = false;
			if (client.getGameState() == GameState.LOGGED_IN)
			{
				refreshLivePlayerState();
			}
		});
	}

	@Subscribe
	public void onMenuEntryAdded(MenuEntryAdded event)
	{
		if (!config.showRightClickOption())
		{
			return;
		}

		if (event.getType() != MenuAction.EXAMINE_NPC.getId())
		{
			return;
		}

		NPC npc = event.getMenuEntry().getNpc();
		if (npc == null || !isAttackableNpc(npc))
		{
			return;
		}

		client.getMenu().createMenuEntry(-1)
			.setOption(VIEW_DPS_OPTION)
			.setTarget(event.getTarget())
			.setType(MenuAction.RUNELITE)
			.setIdentifier(event.getIdentifier())
			.setParam0(event.getActionParam0())
			.setParam1(event.getActionParam1())
			.onClick(e -> openNpcInSidebar(npc));
	}

	public boolean isAttackableNpc(NPC npc)
	{
		NPCComposition comp = getEffectiveComposition(npc);
		if (comp == null || comp.getActions() == null)
		{
			return false;
		}

		for (String action : comp.getActions())
		{
			if ("Attack".equalsIgnoreCase(action))
			{
				return true;
			}
		}

		return false;
	}

	/**
	 * Always calculates live DPS for the hovered in-game NPC using your actual worn gear, stats, and prayers.
	 */
	public DpsResult calculateLiveDpsForHoveredNpc(NPC npc)
	{
		NPCComposition comp = getEffectiveComposition(npc);
		if (comp == null)
		{
			return null;
		}

		PlayerState player = livePlayerState;
		if (player == null && client.isClientThread() && client.getGameState() == GameState.LOGGED_IN)
		{
			player = playerStateExtractor.extract();
			livePlayerState = player;
		}
		if (player == null)
		{
			return null;
		}

		int npcIndex = npc.getIndex();
		int npcId = comp.getId();
		String cleanName = comp.getName() != null ? Text.removeTags(comp.getName()) : "Unknown";
		MonsterStats baseMonster = monsterDatabase.findMonster(npcId, cleanName, comp.getCombatLevel());
		boolean onTask = playerStateExtractor.isNpcOnSlayerTask(npc, baseMonster, player);
		DefenceReductions liveDrains = liveDefenceTracker.getReductions(npcIndex);

		if (cachedHoverResult != null
			&& cachedHoverNpcIndex == npcIndex
			&& cachedHoverNpcId == npcId
			&& cachedHoverOnTask == onTask
			&& cachedHoverPlayerRef == player
			&& liveDrains.equals(cachedHoverReductions))
		{
			return cachedHoverResult;
		}

		MonsterStats effectiveMonster = (baseMonster != null && !liveDrains.isEmpty())
			? liveDrains.apply(baseMonster)
			: baseMonster;

		DpsResult computed = dpsCalculator.calculate(
			player,
			effectiveMonster,
			cleanName,
			npcId,
			comp.getCombatLevel(),
			Math.max(1, comp.getSize()),
			monsterDatabase.isExactIdMatch(npcId),
			onTask
		);

		cachedHoverNpcIndex = npcIndex;
		cachedHoverNpcId = npcId;
		cachedHoverOnTask = onTask;
		cachedHoverPlayerRef = player;
		cachedHoverReductions = liveDrains;
		cachedHoverResult = computed;
		return computed;
	}

	private void refreshLivePlayerState()
	{
		if (!client.isClientThread())
		{
			return;
		}

		PlayerState extracted = playerStateExtractor.extract();
		if (extracted.equals(livePlayerState))
		{
			return;
		}

		livePlayerState = extracted;
		cachedHoverResult = null;

		if (!sidebarInitialized)
		{
			return;
		}

		if (!sidebarCustomMode)
		{
			sidebarLoadout = extracted;
			NPC livePinned = pinnedNpcRef.get();
			if (livePinned != null)
			{
				sidebarOnSlayerTask = playerStateExtractor.isNpcOnSlayerTask(livePinned, sidebarMonster, extracted);
				sidebarDefenceReductions = liveDefenceTracker.getReductions(livePinned.getIndex());
			}
		}

		recalculateAndRenderSidebar();
	}

	private void openNpcInSidebar(NPC npc)
	{
		NPCComposition comp = getEffectiveComposition(npc);
		if (comp == null || panel == null || navButton == null)
		{
			return;
		}

		PlayerState extracted = playerStateExtractor.extract();
		livePlayerState = extracted;

		int npcId = comp.getId();
		String cleanName = comp.getName() != null ? Text.removeTags(comp.getName()) : "Unknown";
		int combatLvl = comp.getCombatLevel();
		int size = Math.max(1, comp.getSize());
		MonsterStats foundMonster = monsterDatabase.findMonster(npcId, cleanName, combatLvl);

		pinnedNpcRef = new WeakReference<>(npc);
		sidebarInitialized = true;
		sidebarLoadout = extracted;
		sidebarMonster = foundMonster;
		sidebarTargetName = cleanName;
		sidebarNpcId = npcId;
		sidebarCombatLevel = combatLvl;
		sidebarNpcSize = size;
		sidebarExactIdMatch = monsterDatabase.isExactIdMatch(npcId);
		sidebarOnSlayerTask = playerStateExtractor.isNpcOnSlayerTask(npc, foundMonster, extracted);
		sidebarCustomMode = false;
		sidebarDisabledAttributes.clear();
		sidebarWeaknessDisabled = false;
		sidebarDefenceReductions = liveDefenceTracker.getReductions(npc.getIndex());

		recalculateAndRenderSidebar();
		SwingUtilities.invokeLater(() ->
		{
			if (navButton != null)
			{
				clientToolbar.openPanel(navButton);
			}
		});
	}

	// =========================================================================
	// SIDEBAR INTERACTIVE CALCULATOR CALLBACKS
	// =========================================================================

	private CurrentDpsPanel.Listener createSidebarListener()
	{
		return new CurrentDpsPanel.Listener()
		{
			@Override
			public void onOpenSettings()
			{
				handleOpenSettingsClicked();
			}

			@Override
			public void onSyncFromCharacter()
			{
				handleSyncCharacterClicked();
			}

			@Override
			public void onMonsterSelected(MonsterStats monster)
			{
				handleSidebarMonsterSelected(monster);
			}

			@Override
			public void onSlayerTaskToggled(boolean onTask)
			{
				handleSidebarSlayerToggled(onTask);
			}

			@Override
			public void onMonsterAttributeToggled(String attributeKey, boolean enabled)
			{
				handleSidebarAttributeToggled(attributeKey, enabled);
			}

			@Override
			public void onMonsterWeaknessToggled(boolean enabled)
			{
				handleSidebarWeaknessToggled(enabled);
			}

			@Override
			public void onEquipmentSlotEdited(EquipmentInventorySlot slot, EquipmentDefinition selected)
			{
				handleSidebarEquipmentEdited(slot, selected);
			}

			@Override
			public void onCombatStyleSelected(CombatStyleOption style)
			{
				handleSidebarStyleSelected(style);
			}

			@Override
			public void onSpellSelected(SpellDefinition spell)
			{
				handleSidebarSpellSelected(spell);
			}

			@Override
			public void onStatsUpdated(
				int baseAttack, int boostedAttack,
				int baseStrength, int boostedStrength,
				int baseDefence, int boostedDefence,
				int baseRanged, int boostedRanged,
				int baseMagic, int boostedMagic,
				int baseHitpoints, int boostedHitpoints)
			{
				handleSidebarStatsUpdated(
					baseAttack, boostedAttack,
					baseStrength, boostedStrength,
					baseDefence, boostedDefence,
					baseRanged, boostedRanged,
					baseMagic, boostedMagic,
					baseHitpoints, boostedHitpoints
				);
			}

			@Override
			public void onPrayerToggled(OffensivePrayer prayer, boolean enabled)
			{
				handleSidebarPrayerToggled(prayer, enabled);
			}

			@Override
			public void onExtrasUpdated(
				boolean inWilderness,
				boolean chargeSpellActive,
				boolean markOfDarknessActive,
				boolean kandarinHardDiary,
				int soulreaperStacks,
				DefenceReductions defenceReductions)
			{
				handleSidebarExtrasUpdated(
					inWilderness,
					chargeSpellActive,
					markOfDarknessActive,
					kandarinHardDiary,
					soulreaperStacks,
					defenceReductions
				);
			}
		};
	}

	private void handleOpenSettingsClicked()
	{
		eventBus.post(new OverlayMenuClicked(
			new OverlayMenuEntry(MenuAction.RUNELITE_OVERLAY_CONFIG, OverlayManager.OPTION_CONFIGURE, "Current DPS"),
			overlay
		));
	}

	private PlayerState ensureSidebarBaseLoadout()
	{
		if (sidebarLoadout != null)
		{
			return sidebarLoadout;
		}
		if (livePlayerState != null)
		{
			return livePlayerState;
		}
		return createDefaultFallbackPlayerState();
	}

	private void handleSyncCharacterClicked()
	{
		clientThread.invokeLater(() ->
		{
			if (client.getGameState() == GameState.LOGGED_IN)
			{
				PlayerState extracted = playerStateExtractor.extract();
				livePlayerState = extracted;
				sidebarLoadout = extracted;

				Player localPlayer = client.getLocalPlayer();
				Actor interacting = localPlayer != null ? localPlayer.getInteracting() : null;
				if (interacting instanceof NPC && isAttackableNpc((NPC) interacting))
				{
					NPC targetNpc = (NPC) interacting;
					NPCComposition comp = getEffectiveComposition(targetNpc);
					if (comp != null)
					{
						int npcId = comp.getId();
						String cleanName = comp.getName() != null ? Text.removeTags(comp.getName()) : "Unknown";
						int combatLvl = comp.getCombatLevel();
						int size = Math.max(1, comp.getSize());
						MonsterStats foundMonster = monsterDatabase.findMonster(npcId, cleanName, combatLvl);

						pinnedNpcRef = new WeakReference<>(targetNpc);
						sidebarMonster = foundMonster;
						sidebarTargetName = cleanName;
						sidebarNpcId = npcId;
						sidebarCombatLevel = combatLvl;
						sidebarNpcSize = size;
						sidebarExactIdMatch = monsterDatabase.isExactIdMatch(npcId);
						sidebarOnSlayerTask = playerStateExtractor.isNpcOnSlayerTask(targetNpc, foundMonster, extracted);
						sidebarDefenceReductions = liveDefenceTracker.getReductions(targetNpc.getIndex());
					}
				}
				else
				{
					NPC pinned = pinnedNpcRef.get();
					if (pinned != null)
					{
						sidebarOnSlayerTask = playerStateExtractor.isNpcOnSlayerTask(pinned, sidebarMonster, extracted);
						sidebarDefenceReductions = liveDefenceTracker.getReductions(pinned.getIndex());
					}
					else
					{
						sidebarDefenceReductions = DefenceReductions.NONE;
					}
				}
			}
			else if (livePlayerState != null)
			{
				sidebarLoadout = livePlayerState;
				sidebarDefenceReductions = DefenceReductions.NONE;
			}
			else
			{
				sidebarLoadout = createDefaultFallbackPlayerState();
				sidebarDefenceReductions = DefenceReductions.NONE;
			}

			sidebarInitialized = true;
			sidebarCustomMode = false;
			sidebarDisabledAttributes.clear();
			sidebarWeaknessDisabled = false;
			recalculateAndRenderSidebar();
		});
	}

	private void handleSidebarMonsterSelected(MonsterStats selectedMonster)
	{
		if (selectedMonster == null)
		{
			return;
		}
		pinnedNpcRef = new WeakReference<>(null);
		sidebarInitialized = true;
		sidebarLoadout = ensureSidebarBaseLoadout();
		sidebarMonster = selectedMonster;
		sidebarTargetName = selectedMonster.getName();
		sidebarNpcId = selectedMonster.getId();
		sidebarCombatLevel = selectedMonster.getLevel();
		sidebarNpcSize = Math.max(1, selectedMonster.getSize());
		sidebarExactIdMatch = true;
		sidebarDisabledAttributes.clear();
		sidebarWeaknessDisabled = false;
		sidebarDefenceReductions = DefenceReductions.NONE;
		sidebarCustomMode = true;
		recalculateAndRenderSidebar();
	}

	private void handleSidebarSlayerToggled(boolean onTask)
	{
		sidebarInitialized = true;
		sidebarLoadout = ensureSidebarBaseLoadout();
		sidebarOnSlayerTask = onTask;
		sidebarCustomMode = true;
		recalculateAndRenderSidebar();
	}

	private void handleSidebarAttributeToggled(String attributeKey, boolean enabled)
	{
		if (attributeKey == null || attributeKey.isEmpty())
		{
			return;
		}
		sidebarInitialized = true;
		sidebarLoadout = ensureSidebarBaseLoadout();
		String norm = attributeKey.toLowerCase(Locale.ROOT);
		if (enabled)
		{
			sidebarDisabledAttributes.remove(norm);
		}
		else
		{
			sidebarDisabledAttributes.add(norm);
		}
		sidebarCustomMode = true;
		recalculateAndRenderSidebar();
	}

	private void handleSidebarWeaknessToggled(boolean enabled)
	{
		sidebarInitialized = true;
		sidebarLoadout = ensureSidebarBaseLoadout();
		sidebarWeaknessDisabled = !enabled;
		sidebarCustomMode = true;
		recalculateAndRenderSidebar();
	}

	private void handleSidebarEquipmentEdited(EquipmentInventorySlot slot, EquipmentDefinition selectedDef)
	{
		PlayerState base = ensureSidebarBaseLoadout();
		EquippedItem newItem = null;
		if (selectedDef != null)
		{
			int canonicalId = equipmentDatabase.getCanonicalId(selectedDef.getId());
			String canonicalName = equipmentDatabase.getCanonicalName(selectedDef.getId());
			newItem = PlayerLoadoutHelper.fromDefinition(slot, selectedDef, selectedDef.getId(), canonicalId, null, canonicalName);
		}
		sidebarInitialized = true;
		sidebarLoadout = PlayerLoadoutHelper.withUpdatedEquipmentSlot(base, slot, newItem);
		sidebarCustomMode = true;
		recalculateAndRenderSidebar();
	}

	private void handleSidebarStyleSelected(CombatStyleOption style)
	{
		PlayerState base = ensureSidebarBaseLoadout();
		SpellDefinition spell = base.getAutocastSpell();
		if (style != null && style.getStance().isAutocast() && spell == null)
		{
			spell = equipmentDatabase.getSpellByName("Fire Surge");
		}
		sidebarInitialized = true;
		sidebarLoadout = PlayerLoadoutHelper.withCombatStyleAndSpell(base, style, spell);
		sidebarCustomMode = true;
		recalculateAndRenderSidebar();
	}

	private void handleSidebarSpellSelected(SpellDefinition spell)
	{
		PlayerState base = ensureSidebarBaseLoadout();
		sidebarInitialized = true;
		sidebarLoadout = PlayerLoadoutHelper.withCombatStyleAndSpell(base, base.getCombatStyle(), spell);
		sidebarCustomMode = true;
		recalculateAndRenderSidebar();
	}

	private void handleSidebarStatsUpdated(
		int baseAttack, int boostedAttack,
		int baseStrength, int boostedStrength,
		int baseDefence, int boostedDefence,
		int baseRanged, int boostedRanged,
		int baseMagic, int boostedMagic,
		int baseHitpoints, int boostedHitpoints)
	{
		PlayerState base = ensureSidebarBaseLoadout();
		sidebarInitialized = true;
		sidebarLoadout = PlayerLoadoutHelper.withUpdatedStats(
			base,
			baseAttack, boostedAttack,
			baseStrength, boostedStrength,
			baseDefence, boostedDefence,
			baseRanged, boostedRanged,
			baseMagic, boostedMagic,
			baseHitpoints, boostedHitpoints
		);
		sidebarCustomMode = true;
		recalculateAndRenderSidebar();
	}

	private void handleSidebarPrayerToggled(OffensivePrayer prayer, boolean enabled)
	{
		if (prayer == null)
		{
			return;
		}
		PlayerState base = ensureSidebarBaseLoadout();
		sidebarInitialized = true;
		sidebarLoadout = PlayerLoadoutHelper.withToggledPrayer(base, prayer, enabled);
		sidebarCustomMode = true;
		recalculateAndRenderSidebar();
	}

	private void handleSidebarExtrasUpdated(
		boolean inWilderness,
		boolean chargeSpellActive,
		boolean markOfDarknessActive,
		boolean kandarinHardDiary,
		int soulreaperStacks,
		DefenceReductions defenceReductions)
	{
		PlayerState base = ensureSidebarBaseLoadout();
		sidebarInitialized = true;
		sidebarLoadout = PlayerLoadoutHelper.withUpdatedExtras(
			base,
			inWilderness,
			chargeSpellActive,
			markOfDarknessActive,
			kandarinHardDiary,
			soulreaperStacks
		);
		sidebarDefenceReductions = defenceReductions != null ? defenceReductions : DefenceReductions.NONE;
		sidebarCustomMode = true;
		recalculateAndRenderSidebar();
	}

	private void recalculateAndRenderSidebar()
	{
		if (panel == null)
		{
			return;
		}

		if (!sidebarInitialized)
		{
			SwingUtilities.invokeLater(() ->
			{
				if (panel != null)
				{
					panel.showEmptyState();
				}
			});
			return;
		}

		PlayerState calcPlayer = ensureSidebarBaseLoadout();
		PlayerState liveBaseline = livePlayerState;
		MonsterStats baseMonster = sidebarMonster;
		Set<String> disabledAttrsSnapshot = new HashSet<>(sidebarDisabledAttributes);
		boolean weaknessDisabledSnapshot = sidebarWeaknessDisabled;
		DefenceReductions reductionsSnapshot = sidebarDefenceReductions;
		MonsterStats effectiveMonster = baseMonster != null
			? baseMonster.withOverrides(disabledAttrsSnapshot, weaknessDisabledSnapshot, reductionsSnapshot)
			: null;
		boolean custom = sidebarCustomMode;

		DpsResult primaryResult = dpsCalculator.calculate(
			calcPlayer,
			effectiveMonster,
			sidebarTargetName != null ? sidebarTargetName : "",
			sidebarNpcId,
			sidebarCombatLevel,
			sidebarNpcSize,
			sidebarExactIdMatch,
			sidebarOnSlayerTask
		);

		final DpsResult finalResult = primaryResult;
		SwingUtilities.invokeLater(() ->
		{
			if (panel != null)
			{
				panel.updateCalculatorView(
					finalResult,
					baseMonster,
					liveBaseline,
					custom,
					disabledAttrsSnapshot,
					weaknessDisabledSnapshot,
					reductionsSnapshot
				);
			}
		});
	}

	private static PlayerState createDefaultFallbackPlayerState()
	{
		return PlayerLoadoutHelper.buildPlayerState(
			Collections.emptyMap(),
			99, 99,
			99, 99,
			99, 99,
			99, 99,
			99, 99,
			99, 99,
			99, 99,
			EquipmentCategory.UNARMED,
			PlayerLoadoutHelper.getDefaultStyleForCategory(EquipmentCategory.UNARMED),
			null,
			false,
			false,
			Collections.emptyList(),
			false,
			null,
			0,
			false,
			true
		);
	}

	private static NPCComposition getEffectiveComposition(NPC npc)
	{
		if (npc == null)
		{
			return null;
		}
		NPCComposition transformed = npc.getTransformedComposition();
		return transformed != null ? transformed : npc.getComposition();
	}

	@Provides
	CurrentDpsConfig provideConfig(ConfigManager configManager)
	{
		return configManager.getConfig(CurrentDpsConfig.class);
	}
}
