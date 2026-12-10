package com.currentdps.ui;

import com.currentdps.data.EquipmentDatabase;
import com.currentdps.data.EquipmentDefinition;
import com.currentdps.data.MonsterDatabase;
import com.currentdps.data.MonsterStats;
import com.currentdps.data.SpellDefinition;
import com.currentdps.model.AttackType;
import com.currentdps.model.CombatStance;
import com.currentdps.model.CombatStyleOption;
import com.currentdps.model.DefenceReductions;
import com.currentdps.model.DpsResult;
import com.currentdps.model.DpsResult.ActiveBonus;
import com.currentdps.model.EquipmentCategory;
import com.currentdps.model.OffensivePrayer;
import com.currentdps.model.PlayerState;
import com.currentdps.model.RangedDamageType;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Image;
import java.awt.Insets;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.text.DecimalFormat;
import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JToggleButton;
import javax.swing.ScrollPaneConstants;
import javax.swing.SpinnerNumberModel;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.border.EmptyBorder;
import net.runelite.api.EquipmentInventorySlot;
import net.runelite.client.game.ItemManager;
import net.runelite.client.game.SpriteManager;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.FontManager;
import net.runelite.client.ui.PluginPanel;

public class CurrentDpsPanel extends PluginPanel
{
	public interface Listener
	{
		void onOpenSettings();

		void onSyncFromCharacter();

		void onMonsterSelected(MonsterStats monster);

		void onSlayerTaskToggled(boolean onTask);

		void onMonsterAttributeToggled(String attributeKey, boolean enabled);

		void onMonsterWeaknessToggled(boolean enabled);

		void onEquipmentSlotEdited(EquipmentInventorySlot slot, EquipmentDefinition selected);

		void onCombatStyleSelected(CombatStyleOption style);

		void onSpellSelected(SpellDefinition spell);

		void onStatsUpdated(
			int baseAttack, int boostedAttack,
			int baseStrength, int boostedStrength,
			int baseDefence, int boostedDefence,
			int baseRanged, int boostedRanged,
			int baseMagic, int boostedMagic,
			int baseHitpoints, int boostedHitpoints
		);

		void onPrayerToggled(OffensivePrayer prayer, boolean enabled);

		void onExtrasUpdated(
			boolean inWilderness,
			boolean chargeSpellActive,
			boolean markOfDarknessActive,
			boolean kandarinHardDiary,
			int soulreaperStacks,
			DefenceReductions defenceReductions
		);
	}

	private static final DecimalFormat DPS_FORMAT = new DecimalFormat("0.000");
	private static final DecimalFormat ACC_FORMAT = new DecimalFormat("0.00%");
	private static final DecimalFormat SEC_FORMAT = new DecimalFormat("0.0s");
	private static final DecimalFormat PCT_ONE_DEC = new DecimalFormat("0.0");

	private static final Color POSITIVE_GREEN = new Color(105, 225, 105);
	private static final Color NEGATIVE_RED = new Color(240, 95, 95);
	private static final Color TAG_ACTIVE_GREEN_BG = new Color(36, 78, 44);
	private static final Color TAG_ACTIVE_AMBER_BG = new Color(92, 62, 24);
	private static final Color TAG_ACTIVE_BLUE_BG = new Color(34, 62, 98);
	private static final Color TAG_INACTIVE_BG = new Color(46, 46, 46);
	private static final Color TAG_INACTIVE_FG = new Color(135, 135, 135);
	private static final Color PRAYER_BG_INACTIVE = new Color(46, 42, 35);
	private static final Color PRAYER_BG_ACTIVE = new Color(118, 92, 30);
	private static final Color PRAYER_BORDER_INACTIVE = new Color(78, 70, 58);
	private static final Color STYLE_BG_INACTIVE = new Color(56, 46, 38);
	private static final Color STYLE_BG_ACTIVE = new Color(128, 38, 30);
	private static final Color STYLE_BORDER_ACTIVE = new Color(220, 95, 55);

	private static final int SPRITE_SKILL_ATTACK = 197;
	private static final int SPRITE_SKILL_STRENGTH = 198;
	private static final int SPRITE_SKILL_DEFENCE = 199;
	private static final int SPRITE_SKILL_RANGED = 200;
	private static final int SPRITE_SKILL_MAGIC = 202;
	private static final int SPRITE_SKILL_HITPOINTS = 203;

	private static final String TAB_GEAR = "Gear";
	private static final String TAB_STYLE = "Style";
	private static final String TAB_STATS = "Stats";
	private static final String TAB_PRAYERS = "Prayers";
	private static final String TAB_DEF_DRAIN = "Def Drain";
	private static final String TAB_EXTRA = "Extra";

	private final SpriteManager spriteManager;
	private final MonsterDatabase monsterDatabase;
	private final EquipmentDatabase equipmentDatabase;
	private final Listener listener;

	// Header
	private final JLabel syncBadgeLabel = new JLabel("");
	private final JButton syncButton = new JButton("Sync");
	private final JButton settingsButton = new JButton();

	// Target monster card
	private final JButton monsterPickerButton = new JButton("Select Monster...  ▾");
	private final JLabel targetMetaLabel = new JLabel("Right-click a monster -> View DPS");
	private final JLabel targetSkillsLabel = new JLabel("or select a monster / click Sync");
	private final JLabel targetDefBonusLabel = new JLabel("");
	private final JPanel monsterTagsPanel = new JPanel();

	// DPS metrics card
	private final JLabel dpsValueLabel = new JLabel("-");
	private final JLabel maxHitValueLabel = new JLabel("-");
	private final JLabel accuracyValueLabel = new JLabel("-");
	private final JLabel speedValueLabel = new JLabel("-");
	private final JLabel ttkValueLabel = new JLabel("-");

	// Tabbed loadout editor
	private final Map<String, JButton> tabButtons = new LinkedHashMap<>();
	private final Map<String, Component> tabCards = new LinkedHashMap<>();
	private final CardLayout tabCardLayout = new CardLayout();
	private final JPanel tabContentPanel = new JPanel(tabCardLayout)
	{
		@Override
		public Dimension getPreferredSize()
		{
			Component active = tabCards.get(activeTabKey);
			if (active != null)
			{
				return active.getPreferredSize();
			}
			return super.getPreferredSize();
		}
	};
	private String activeTabKey = TAB_GEAR;

	// Gear tab
	private final WornEquipmentGridPanel equipmentGridPanel;
	private final JLabel gearBonusValueLabel = new JLabel("Equip gear or click Sync");

	// Style tab (OSRS 2-column combat style icon buttons)
	private final JPanel styleButtonsGrid = new JPanel(new GridLayout(0, 2, 5, 5));
	private final JButton spellPickerButton = new JButton("Select Autocast Spell...  ▾");
	private final JLabel styleEffectLabel = new JLabel(" ");

	// Stats tab
	private final JComboBox<String> boostPresetCombo = new JComboBox<>(new String[]{
		"Boost Preset...",
		"Reset Boosts to Base",
		"Super Combat Potion",
		"Ranging Potion",
		"Imbued Heart",
		"Saturated Heart",
		"Smelling Salts",
		"Overload (+)"
	});
	private final JSpinner baseAtkSpinner = createStatSpinner(99, 1, 99);
	private final JSpinner boostAtkSpinner = createStatSpinner(99, 1, 150);
	private final JSpinner baseStrSpinner = createStatSpinner(99, 1, 99);
	private final JSpinner boostStrSpinner = createStatSpinner(99, 1, 150);
	private final JSpinner baseDefSpinner = createStatSpinner(99, 1, 99);
	private final JSpinner boostDefSpinner = createStatSpinner(99, 1, 150);
	private final JSpinner baseRngSpinner = createStatSpinner(99, 1, 99);
	private final JSpinner boostRngSpinner = createStatSpinner(99, 1, 150);
	private final JSpinner baseMagSpinner = createStatSpinner(99, 1, 99);
	private final JSpinner boostMagSpinner = createStatSpinner(99, 1, 150);
	private final JSpinner baseHpSpinner = createStatSpinner(99, 1, 99);
	private final JSpinner boostHpSpinner = createStatSpinner(99, 1, 150);

	// Prayers tab
	private final Map<OffensivePrayer, JToggleButton> prayerButtons = new EnumMap<>(OffensivePrayer.class);

	// Extra tab
	private final JCheckBox wildernessCheckBox = createSmallCheckBox("In Wilderness (Rev weapons +50%)");
	private final JCheckBox chargeSpellCheckBox = createSmallCheckBox("Charge Spell (+10 God spells)");
	private final JCheckBox markOfDarknessCheckBox = createSmallCheckBox("Mark of Darkness (Demonbane)");
	private final JCheckBox kandarinHardCheckBox = createSmallCheckBox("Kandarin Hard Diary (Bolts)");
	private final JSpinner soulreaperStacksSpinner = createStatSpinner(0, 0, 5);
	private final JLabel defDrainSummaryLabel = new JLabel("Def Drained: 0 (0.0%)");
	private final JSpinner elderMaulSpinner = createStatSpinner(0, 0, 20);
	private final JSpinner dwhSpinner = createStatSpinner(0, 0, 20);
	private final JSpinner bgsSpinner = createStatSpinner(0, 0, 500);
	private final JSpinner boneDaggerSpinner = createStatSpinner(0, 0, 200);
	private final JSpinner tonalzticSpinner = createStatSpinner(0, 0, 20);
	private final JSpinner ayakSpinner = createStatSpinner(0, 0, 500);
	private final JSpinner arclightSpinner = createStatSpinner(0, 0, 20);
	private final JSpinner emberlightSpinner = createStatSpinner(0, 0, 20);
	private final JSpinner seercullSpinner = createStatSpinner(0, 0, 200);
	private final JCheckBox accursedCheckBox = createSmallCheckBox("Accursed Sceptre (-15% Def & Mag)");
	private final JCheckBox vulnerabilityCheckBox = createSmallCheckBox("Vulnerability (-10% Def)");

	// Active bonuses card
	private final JPanel bonusesContainer = new JPanel();

	private boolean suppressControlEvents;
	private MonsterStats lastBaseMonster;
	private EquipmentCategory lastRenderedStyleCategory;
	private CombatStyleOption lastRenderedActiveStyle;

	public CurrentDpsPanel(
		ItemManager itemManager,
		SpriteManager spriteManager,
		MonsterDatabase monsterDatabase,
		EquipmentDatabase equipmentDatabase,
		Listener listener)
	{
		super(true);
		this.spriteManager = spriteManager;
		this.monsterDatabase = monsterDatabase;
		this.equipmentDatabase = equipmentDatabase;
		this.listener = listener;
		this.equipmentGridPanel = new WornEquipmentGridPanel(itemManager, equipmentDatabase, listener::onEquipmentSlotEdited);

		setBackground(ColorScheme.DARK_GRAY_COLOR);
		setLayout(new BorderLayout(0, 8));
		setBorder(new EmptyBorder(10, 10, 10, 10));

		JPanel mainContent = new JPanel();
		mainContent.setBackground(ColorScheme.DARK_GRAY_COLOR);
		mainContent.setLayout(new BoxLayout(mainContent, BoxLayout.Y_AXIS));

		mainContent.add(createHeaderSection());
		mainContent.add(Box.createVerticalStrut(8));
		mainContent.add(createTargetCard());
		mainContent.add(Box.createVerticalStrut(8));
		mainContent.add(createMetricsCard());
		mainContent.add(Box.createVerticalStrut(8));
		mainContent.add(createLoadoutEditorCard());
		mainContent.add(Box.createVerticalStrut(8));
		mainContent.add(createBonusesCard());

		add(mainContent, BorderLayout.NORTH);
		showEmptyState();
	}

	private JPanel createHeaderSection()
	{
		JPanel header = new JPanel(new BorderLayout(4, 0));
		header.setBackground(ColorScheme.DARK_GRAY_COLOR);

		JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
		left.setBackground(ColorScheme.DARK_GRAY_COLOR);
		left.setBorder(new EmptyBorder(0, 0, 0, 0));

		JLabel title = new JLabel("Current DPS");
		title.setFont(FontManager.getRunescapeBoldFont());
		title.setForeground(ColorScheme.BRAND_ORANGE);

		syncBadgeLabel.setFont(FontManager.getRunescapeSmallFont());
		syncBadgeLabel.setForeground(POSITIVE_GREEN);

		left.add(title);
		left.add(syncBadgeLabel);

		JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 4, 0));
		right.setBackground(ColorScheme.DARK_GRAY_COLOR);

		syncButton.setFont(FontManager.getRunescapeSmallFont());
		syncButton.setFocusPainted(false);
		syncButton.setMargin(new Insets(2, 6, 2, 6));
		syncButton.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		syncButton.setToolTipText("Sync gear, stats, prayers, and style from your in-game character");
		syncButton.addActionListener(e -> listener.onSyncFromCharacter());

		ImageIcon gearNormal = new ImageIcon(PluginIconFactory.createSettingsGearIcon(ColorScheme.LIGHT_GRAY_COLOR));
		ImageIcon gearHover = new ImageIcon(PluginIconFactory.createSettingsGearIcon(Color.WHITE));
		settingsButton.setIcon(gearNormal);
		settingsButton.setRolloverIcon(gearHover);
		settingsButton.setContentAreaFilled(false);
		settingsButton.setBorderPainted(false);
		settingsButton.setFocusPainted(false);
		settingsButton.setBorder(new EmptyBorder(2, 3, 2, 2));
		settingsButton.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		settingsButton.setToolTipText("Open Current DPS settings");
		settingsButton.addActionListener(e -> listener.onOpenSettings());

		right.add(syncButton);
		right.add(settingsButton);

		header.add(left, BorderLayout.WEST);
		header.add(right, BorderLayout.EAST);
		return header;
	}

	private JPanel createTargetCard()
	{
		JPanel card = createCardPanel();
		card.setLayout(new BorderLayout(0, 5));

		styleDropdownButton(monsterPickerButton, "Click to search and select any OSRS monster");
		monsterPickerButton.addActionListener(e ->
			SearchPopupFactory.showMonsterPicker(monsterPickerButton, monsterDatabase, listener::onMonsterSelected)
		);

		JPanel info = new JPanel();
		info.setBackground(ColorScheme.DARKER_GRAY_COLOR);
		info.setLayout(new BoxLayout(info, BoxLayout.Y_AXIS));

		styleSmallLabel(targetMetaLabel, ColorScheme.LIGHT_GRAY_COLOR);
		styleSmallLabel(targetSkillsLabel, Color.WHITE);
		styleSmallLabel(targetDefBonusLabel, new Color(180, 210, 255));

		monsterTagsPanel.setBackground(ColorScheme.DARKER_GRAY_COLOR);
		monsterTagsPanel.setLayout(new WrapFlowLayout(FlowLayout.LEFT, 4, 4));
		monsterTagsPanel.setAlignmentX(Component.LEFT_ALIGNMENT);

		targetMetaLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
		targetSkillsLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
		targetDefBonusLabel.setAlignmentX(Component.LEFT_ALIGNMENT);

		info.add(targetMetaLabel);
		info.add(Box.createVerticalStrut(3));
		info.add(targetSkillsLabel);
		info.add(Box.createVerticalStrut(2));
		info.add(targetDefBonusLabel);
		info.add(Box.createVerticalStrut(5));
		info.add(monsterTagsPanel);

		card.add(monsterPickerButton, BorderLayout.NORTH);
		card.add(info, BorderLayout.CENTER);
		return card;
	}

	private JPanel createMetricsCard()
	{
		JPanel card = createCardPanel();
		card.setLayout(new GridLayout(5, 2, 4, 5));

		addMetricRow(card, "DPS", dpsValueLabel, ColorScheme.BRAND_ORANGE, true);
		addMetricRow(card, "Max Hit", maxHitValueLabel, Color.WHITE, true);
		addMetricRow(card, "Accuracy", accuracyValueLabel, Color.WHITE, true);
		addMetricRow(card, "Attack Speed", speedValueLabel, ColorScheme.LIGHT_GRAY_COLOR, false);
		addMetricRow(card, "Expected TTK", ttkValueLabel, ColorScheme.LIGHT_GRAY_COLOR, false);

		return card;
	}

	private JPanel createLoadoutEditorCard()
	{
		JPanel card = createCardPanel();
		card.setLayout(new BorderLayout(0, 8));

		JPanel tabBar = new JPanel(new GridLayout(2, 3, 2, 2));
		tabBar.setBackground(ColorScheme.DARKER_GRAY_COLOR);
		for (String key : new String[]{TAB_GEAR, TAB_STYLE, TAB_STATS, TAB_PRAYERS, TAB_DEF_DRAIN, TAB_EXTRA})
		{
			JButton btn = new JButton(key);
			btn.setFont(FontManager.getRunescapeSmallFont());
			btn.setFocusPainted(false);
			btn.setMargin(new Insets(3, 2, 3, 2));
			btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
			if (TAB_DEF_DRAIN.equals(key))
			{
				btn.setToolTipText("Target Defence Reductions (Elder Maul, DWH, BGS, Bone Dagger, Ralos, Ayak, ...)");
			}
			btn.addActionListener(e -> selectTab(key));
			tabButtons.put(key, btn);
			tabBar.add(btn);
		}

		tabContentPanel.setBackground(ColorScheme.DARKER_GRAY_COLOR);
		addTabCard(TAB_GEAR, createGearTab());
		addTabCard(TAB_STYLE, createStyleTab());
		addTabCard(TAB_STATS, createStatsTab());
		addTabCard(TAB_PRAYERS, createPrayersTab());
		addTabCard(TAB_DEF_DRAIN, createDefDrainTab());
		addTabCard(TAB_EXTRA, createExtraTab());

		selectTab(TAB_GEAR);

		card.add(tabBar, BorderLayout.NORTH);
		card.add(tabContentPanel, BorderLayout.CENTER);
		return card;
	}

	private void addTabCard(String key, Component content)
	{
		tabCards.put(key, content);
		tabContentPanel.add(content, key);
	}

	private JPanel createGearTab()
	{
		JPanel panel = new JPanel(new BorderLayout(0, 6));
		panel.setBackground(ColorScheme.DARKER_GRAY_COLOR);

		styleSmallLabel(gearBonusValueLabel, new Color(180, 210, 255));
		gearBonusValueLabel.setHorizontalAlignment(SwingConstants.CENTER);
		gearBonusValueLabel.setBorder(new EmptyBorder(2, 0, 0, 0));

		panel.add(equipmentGridPanel, BorderLayout.CENTER);
		panel.add(gearBonusValueLabel, BorderLayout.SOUTH);
		return panel;
	}

	private JPanel createStyleTab()
	{
		JPanel panel = new JPanel();
		panel.setBackground(ColorScheme.DARKER_GRAY_COLOR);
		panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));

		styleButtonsGrid.setBackground(ColorScheme.DARKER_GRAY_COLOR);
		styleButtonsGrid.setAlignmentX(Component.LEFT_ALIGNMENT);

		styleDropdownButton(spellPickerButton, "Click to select Autocast spell");
		spellPickerButton.setMaximumSize(new Dimension(Integer.MAX_VALUE, 28));
		spellPickerButton.setAlignmentX(Component.LEFT_ALIGNMENT);
		spellPickerButton.setVisible(false);
		spellPickerButton.addActionListener(e ->
			SearchPopupFactory.showSpellPicker(spellPickerButton, equipmentDatabase, listener::onSpellSelected)
		);

		styleSmallLabel(styleEffectLabel, POSITIVE_GREEN);
		styleEffectLabel.setAlignmentX(Component.LEFT_ALIGNMENT);

		panel.add(styleButtonsGrid);
		panel.add(Box.createVerticalStrut(6));
		panel.add(spellPickerButton);
		panel.add(Box.createVerticalStrut(4));
		panel.add(styleEffectLabel);
		return panel;
	}

	private JPanel createStatsTab()
	{
		JPanel panel = new JPanel();
		panel.setBackground(ColorScheme.DARKER_GRAY_COLOR);
		panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));

		boostPresetCombo.setFont(FontManager.getRunescapeSmallFont());
		boostPresetCombo.setBackground(ColorScheme.DARK_GRAY_COLOR);
		boostPresetCombo.setForeground(Color.WHITE);
		boostPresetCombo.setMaximumSize(new Dimension(Integer.MAX_VALUE, 24));
		boostPresetCombo.setAlignmentX(Component.LEFT_ALIGNMENT);
		boostPresetCombo.addActionListener(e ->
		{
			if (suppressControlEvents)
			{
				return;
			}
			int idx = boostPresetCombo.getSelectedIndex();
			if (idx <= 0)
			{
				return;
			}
			applyBoostPreset(idx);
			suppressControlEvents = true;
			boostPresetCombo.setSelectedIndex(0);
			suppressControlEvents = false;
		});

		JPanel grid = new JPanel(new GridBagLayout());
		grid.setBackground(ColorScheme.DARKER_GRAY_COLOR);
		grid.setAlignmentX(Component.LEFT_ALIGNMENT);

		GridBagConstraints c = new GridBagConstraints();
		c.insets = new Insets(2, 2, 2, 2);
		c.fill = GridBagConstraints.HORIZONTAL;

		c.gridy = 0;
		c.gridx = 0;
		c.weightx = 0.4;
		grid.add(createHeaderMiniLabel("Stat"), c);
		c.gridx = 1;
		c.weightx = 0.3;
		grid.add(createHeaderMiniLabel("Base"), c);
		c.gridx = 2;
		c.weightx = 0.3;
		grid.add(createHeaderMiniLabel("Boost"), c);

		addStatSpinnerRow(grid, 1, "Attack", SPRITE_SKILL_ATTACK, baseAtkSpinner, boostAtkSpinner);
		addStatSpinnerRow(grid, 2, "Strength", SPRITE_SKILL_STRENGTH, baseStrSpinner, boostStrSpinner);
		addStatSpinnerRow(grid, 3, "Defence", SPRITE_SKILL_DEFENCE, baseDefSpinner, boostDefSpinner);
		addStatSpinnerRow(grid, 4, "Ranged", SPRITE_SKILL_RANGED, baseRngSpinner, boostRngSpinner);
		addStatSpinnerRow(grid, 5, "Magic", SPRITE_SKILL_MAGIC, baseMagSpinner, boostMagSpinner);
		addStatSpinnerRow(grid, 6, "Hitpoints", SPRITE_SKILL_HITPOINTS, baseHpSpinner, boostHpSpinner);

		panel.add(boostPresetCombo);
		panel.add(Box.createVerticalStrut(6));
		panel.add(grid);
		return panel;
	}

	private Component createPrayersTab()
	{
		JPanel content = new JPanel();
		content.setBackground(ColorScheme.DARKER_GRAY_COLOR);
		content.setLayout(new BoxLayout(content, BoxLayout.Y_AXIS));

		addPrayerIconGroup(content, "Melee", new OffensivePrayer[]{
			OffensivePrayer.BURST_OF_STRENGTH,
			OffensivePrayer.CLARITY_OF_THOUGHT,
			OffensivePrayer.SUPERHUMAN_STRENGTH,
			OffensivePrayer.IMPROVED_REFLEXES,
			OffensivePrayer.ULTIMATE_STRENGTH,
			OffensivePrayer.INCREDIBLE_REFLEXES,
			OffensivePrayer.CHIVALRY,
			OffensivePrayer.PIETY,
			OffensivePrayer.ZEAL
		});
		content.add(Box.createVerticalStrut(6));
		addPrayerIconGroup(content, "Ranged", new OffensivePrayer[]{
			OffensivePrayer.SHARP_EYE,
			OffensivePrayer.HAWK_EYE,
			OffensivePrayer.EAGLE_EYE,
			OffensivePrayer.DEADEYE,
			OffensivePrayer.RIGOUR
		});
		content.add(Box.createVerticalStrut(6));
		addPrayerIconGroup(content, "Magic", new OffensivePrayer[]{
			OffensivePrayer.MYSTIC_WILL,
			OffensivePrayer.MYSTIC_LORE,
			OffensivePrayer.MYSTIC_MIGHT,
			OffensivePrayer.MYSTIC_VIGOUR,
			OffensivePrayer.AUGURY
		});

		JScrollPane scrollPane = new JScrollPane(
			content,
			ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED,
			ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER
		);
		scrollPane.setBorder(null);
		scrollPane.setBackground(ColorScheme.DARKER_GRAY_COLOR);
		scrollPane.getViewport().setBackground(ColorScheme.DARKER_GRAY_COLOR);
		scrollPane.getVerticalScrollBar().setUnitIncrement(12);
		scrollPane.setPreferredSize(new Dimension(200, 260));
		return scrollPane;
	}

	private void addPrayerIconGroup(JPanel parent, String title, OffensivePrayer[] prayers)
	{
		JLabel header = new JLabel(title);
		header.setFont(FontManager.getRunescapeSmallFont());
		header.setForeground(ColorScheme.BRAND_ORANGE);
		header.setAlignmentX(Component.LEFT_ALIGNMENT);
		parent.add(header);
		parent.add(Box.createVerticalStrut(3));

		JPanel grid = new JPanel(new WrapFlowLayout(FlowLayout.LEFT, 4, 4));
		grid.setBackground(ColorScheme.DARKER_GRAY_COLOR);
		grid.setAlignmentX(Component.LEFT_ALIGNMENT);

		for (OffensivePrayer prayer : prayers)
		{
			JToggleButton btn = new JToggleButton();
			btn.setPreferredSize(new Dimension(34, 34));
			btn.setMinimumSize(new Dimension(34, 34));
			btn.setMaximumSize(new Dimension(34, 34));
			btn.setFocusPainted(false);
			btn.setContentAreaFilled(true);
			btn.setOpaque(true);
			btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
			btn.setToolTipText("<html><b>" + prayer.getDisplayName() + "</b><br>" + prayer.getSummary() + "</html>");
			stylePrayerButton(btn, false);

			if (spriteManager != null && prayer.getSpriteId() > 0)
			{
				spriteManager.getSpriteAsync(prayer.getSpriteId(), 0, img ->
				{
					if (img != null)
					{
						ImageIcon icon = createScaledPrayerIcon(img, 24);
						SwingUtilities.invokeLater(() -> btn.setIcon(icon));
					}
				});
			}
			else
			{
				btn.setText(prayer.getDisplayName().substring(0, Math.min(2, prayer.getDisplayName().length())));
				btn.setFont(FontManager.getRunescapeSmallFont());
				btn.setForeground(Color.WHITE);
			}

			btn.addActionListener(e ->
			{
				if (!suppressControlEvents)
				{
					stylePrayerButton(btn, btn.isSelected());
					listener.onPrayerToggled(prayer, btn.isSelected());
				}
			});

			prayerButtons.put(prayer, btn);
			grid.add(btn);
		}

		parent.add(grid);
	}

	private static void stylePrayerButton(JToggleButton btn, boolean active)
	{
		btn.setBackground(active ? PRAYER_BG_ACTIVE : PRAYER_BG_INACTIVE);
		btn.setBorder(BorderFactory.createLineBorder(
			active ? ColorScheme.BRAND_ORANGE : PRAYER_BORDER_INACTIVE,
			active ? 2 : 1
		));
	}

	private static ImageIcon createScaledPrayerIcon(BufferedImage src, int maxDim)
	{
		int w = src.getWidth();
		int h = src.getHeight();
		if (w <= maxDim && h <= maxDim)
		{
			return new ImageIcon(src);
		}
		double scale = Math.min((double) maxDim / w, (double) maxDim / h);
		int nw = Math.max(1, (int) Math.round(w * scale));
		int nh = Math.max(1, (int) Math.round(h * scale));
		Image scaled = src.getScaledInstance(nw, nh, Image.SCALE_SMOOTH);
		return new ImageIcon(scaled);
	}

	private Component createDefDrainTab()
	{
		JPanel panel = new JPanel();
		panel.setBackground(ColorScheme.DARKER_GRAY_COLOR);
		panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));

		JPanel defHeaderRow = new JPanel(new BorderLayout(4, 0));
		defHeaderRow.setBackground(ColorScheme.DARKER_GRAY_COLOR);
		defHeaderRow.setAlignmentX(Component.LEFT_ALIGNMENT);
		defHeaderRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 22));

		JLabel defTitle = new JLabel("Target Defence Reductions");
		defTitle.setFont(FontManager.getRunescapeBoldFont());
		defTitle.setForeground(ColorScheme.BRAND_ORANGE);

		JButton resetBtn = createMiniActionButton("Reset", "Reset all target defence reductions");
		resetBtn.addActionListener(e -> resetAllDefenceReductions());

		defHeaderRow.add(defTitle, BorderLayout.WEST);
		defHeaderRow.add(resetBtn, BorderLayout.EAST);
		panel.add(defHeaderRow);
		panel.add(Box.createVerticalStrut(3));

		styleSmallLabel(defDrainSummaryLabel, new Color(180, 210, 255));
		defDrainSummaryLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
		panel.add(defDrainSummaryLabel);
		panel.add(Box.createVerticalStrut(5));

		JPanel grid = new JPanel(new GridBagLayout());
		grid.setBackground(ColorScheme.DARKER_GRAY_COLOR);
		grid.setAlignmentX(Component.LEFT_ALIGNMENT);

		addDrainSpinnerRow(grid, 0, "Elder Maul (hits)", elderMaulSpinner, "-35% current Defence per hit (multiplicative)");
		addDrainSpinnerRow(grid, 1, "DWH (hits)", dwhSpinner, "-30% current Defence per hit (multiplicative)");
		addDrainSpinnerRow(grid, 2, "BGS (dmg)", bgsSpinner, "Flat drain cascading Def -> Str -> Atk -> Mag -> Rng");
		addDrainSpinnerRow(grid, 3, "Bone Dagger (dmg)", boneDaggerSpinner, "Flat Defence drain equal to damage dealt");
		addDrainSpinnerRow(grid, 4, "Tonalztics (hits)", tonalzticSpinner, "-floor(Magic / 8) (12.5% of Magic lvl) per hit");
		addDrainSpinnerRow(grid, 5, "Eye of Ayak (dmg)", ayakSpinner, "Reduces Magic Defence bonus by damage dealt (min 0)");
		addDrainSpinnerRow(grid, 6, "Arclight (hits)", arclightSpinner, "-10%+1 base Def/Atk/Str vs Demons (-5%+1 others)");
		addDrainSpinnerRow(grid, 7, "Emberlight (hits)", emberlightSpinner, "-15%+1 base Def/Atk/Str vs Demons (-5%+1 others)");
		addDrainSpinnerRow(grid, 8, "Seercull (dmg)", seercullSpinner, "Reduces target Magic level by damage dealt");

		panel.add(grid);
		panel.add(Box.createVerticalStrut(4));

		accursedCheckBox.setToolTipText("Accursed sceptre spec: -15% Defence & -15% Magic level");
		accursedCheckBox.addActionListener(e ->
		{
			if (!suppressControlEvents)
			{
				if (accursedCheckBox.isSelected())
				{
					suppressControlEvents = true;
					vulnerabilityCheckBox.setSelected(false);
					suppressControlEvents = false;
				}
				fireExtrasUpdated();
			}
		});

		vulnerabilityCheckBox.setToolTipText("Vulnerability spell: -10% Defence level (does not stack with Accursed)");
		vulnerabilityCheckBox.addActionListener(e ->
		{
			if (!suppressControlEvents)
			{
				if (vulnerabilityCheckBox.isSelected())
				{
					suppressControlEvents = true;
					accursedCheckBox.setSelected(false);
					suppressControlEvents = false;
				}
				fireExtrasUpdated();
			}
		});

		panel.add(accursedCheckBox);
		panel.add(vulnerabilityCheckBox);

		JScrollPane scrollPane = new JScrollPane(
			panel,
			ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED,
			ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER
		);
		scrollPane.setBorder(null);
		scrollPane.setBackground(ColorScheme.DARKER_GRAY_COLOR);
		scrollPane.getViewport().setBackground(ColorScheme.DARKER_GRAY_COLOR);
		scrollPane.getVerticalScrollBar().setUnitIncrement(14);
		scrollPane.setPreferredSize(new Dimension(200, 275));
		return scrollPane;
	}

	private JPanel createExtraTab()
	{
		JPanel panel = new JPanel();
		panel.setBackground(ColorScheme.DARKER_GRAY_COLOR);
		panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));

		wildernessCheckBox.addActionListener(e -> fireExtrasUpdated());
		chargeSpellCheckBox.addActionListener(e -> fireExtrasUpdated());
		markOfDarknessCheckBox.addActionListener(e -> fireExtrasUpdated());
		kandarinHardCheckBox.addActionListener(e -> fireExtrasUpdated());

		panel.add(wildernessCheckBox);
		panel.add(Box.createVerticalStrut(2));
		panel.add(chargeSpellCheckBox);
		panel.add(Box.createVerticalStrut(2));
		panel.add(markOfDarknessCheckBox);
		panel.add(Box.createVerticalStrut(2));
		panel.add(kandarinHardCheckBox);
		panel.add(Box.createVerticalStrut(6));

		JPanel srRow = new JPanel(new BorderLayout(6, 0));
		srRow.setBackground(ColorScheme.DARKER_GRAY_COLOR);
		srRow.setAlignmentX(Component.LEFT_ALIGNMENT);
		srRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 24));
		JLabel srLabel = new JLabel("Soulreaper Stacks (0-5):");
		styleSmallLabel(srLabel, Color.WHITE);
		soulreaperStacksSpinner.setToolTipText("Active Soulreaper axe soul stacks (+6% Strength per stack)");
		soulreaperStacksSpinner.addChangeListener(e -> fireExtrasUpdated());
		srRow.add(srLabel, BorderLayout.WEST);
		srRow.add(soulreaperStacksSpinner, BorderLayout.EAST);
		panel.add(srRow);
		return panel;
	}

	private void addDrainSpinnerRow(JPanel grid, int row, String labelText, JSpinner spinner, String tooltip)
	{
		GridBagConstraints c = new GridBagConstraints();
		c.gridy = row;
		c.insets = new Insets(2, 1, 2, 1);
		c.fill = GridBagConstraints.HORIZONTAL;

		JLabel label = new JLabel(labelText);
		styleSmallLabel(label, Color.WHITE);
		label.setToolTipText(tooltip);
		spinner.setToolTipText(tooltip);
		spinner.addChangeListener(e -> fireExtrasUpdated());

		c.gridx = 0;
		c.weightx = 0.65;
		grid.add(label, c);
		c.gridx = 1;
		c.weightx = 0.35;
		grid.add(spinner, c);
	}

	private void resetAllDefenceReductions()
	{
		suppressControlEvents = true;
		try
		{
			elderMaulSpinner.setValue(0);
			dwhSpinner.setValue(0);
			bgsSpinner.setValue(0);
			boneDaggerSpinner.setValue(0);
			tonalzticSpinner.setValue(0);
			ayakSpinner.setValue(0);
			arclightSpinner.setValue(0);
			emberlightSpinner.setValue(0);
			seercullSpinner.setValue(0);
			accursedCheckBox.setSelected(false);
			vulnerabilityCheckBox.setSelected(false);
		}
		finally
		{
			suppressControlEvents = false;
		}
		fireExtrasUpdated();
	}

	private DefenceReductions readDefenceReductionsFromControls()
	{
		return DefenceReductions.builder()
			.accursed(accursedCheckBox.isSelected())
			.vulnerability(vulnerabilityCheckBox.isSelected())
			.elderMaul((Integer) elderMaulSpinner.getValue())
			.dwh((Integer) dwhSpinner.getValue())
			.bgs((Integer) bgsSpinner.getValue())
			.boneDagger((Integer) boneDaggerSpinner.getValue())
			.tonalztic((Integer) tonalzticSpinner.getValue())
			.ayak((Integer) ayakSpinner.getValue())
			.arclight((Integer) arclightSpinner.getValue())
			.emberlight((Integer) emberlightSpinner.getValue())
			.seercull((Integer) seercullSpinner.getValue())
			.build();
	}

	private void updateDrainSummaryLabel(MonsterStats baseMonster, MonsterStats effectiveMonster)
	{
		if (baseMonster == null || baseMonster.getSkills() == null || effectiveMonster == null || effectiveMonster.getSkills() == null)
		{
			defDrainSummaryLabel.setText("Def Drained: 0 (0.0%)");
			return;
		}

		int baseDef = baseMonster.getSkills().getDef();
		int effDef = effectiveMonster.getSkills().getDef();
		int defDrained = Math.max(0, baseDef - effDef);
		double defPct = baseDef > 0 ? (defDrained * 100.0) / baseDef : 0.0;
		int floor = DefenceReductions.getDefenceFloor(baseMonster);

		StringBuilder sb = new StringBuilder("<html>");
		sb.append("Def: ").append(effDef).append("/").append(baseDef)
			.append(" (-").append(defDrained).append(", ").append(PCT_ONE_DEC.format(defPct)).append("%)");
		if (floor > 0 && effDef <= floor && defDrained > 0)
		{
			sb.append(" <font color='#ff981f'>[Cap]</font>");
		}

		int baseMag = baseMonster.getSkills().getMagic();
		int effMag = effectiveMonster.getSkills().getMagic();
		if (effMag < baseMag)
		{
			sb.append("<br>Mag Lvl: ").append(effMag).append("/").append(baseMag)
				.append(" (-").append(baseMag - effMag).append(")");
		}

		if (baseMonster.getDefensive() != null && effectiveMonster.getDefensive() != null)
		{
			int baseMagDef = baseMonster.getDefensive().getMagic();
			int effMagDef = effectiveMonster.getDefensive().getMagic();
			if (effMagDef < baseMagDef)
			{
				sb.append("<br>Mag Def: ").append(signed(effMagDef))
					.append(" (-").append(baseMagDef - effMagDef).append(")");
			}
		}

		sb.append("</html>");
		defDrainSummaryLabel.setText(sb.toString());
	}

	private void selectTab(String key)
	{
		activeTabKey = key;
		tabCardLayout.show(tabContentPanel, key);
		for (Map.Entry<String, JButton> entry : tabButtons.entrySet())
		{
			boolean active = entry.getKey().equals(key);
			JButton btn = entry.getValue();
			btn.setBackground(active ? ColorScheme.DARK_GRAY_COLOR : ColorScheme.DARKER_GRAY_COLOR);
			btn.setForeground(active ? ColorScheme.BRAND_ORANGE : ColorScheme.LIGHT_GRAY_COLOR);
			btn.setBorder(BorderFactory.createMatteBorder(
				0, 0, 2, 0,
				active ? ColorScheme.BRAND_ORANGE : ColorScheme.MEDIUM_GRAY_COLOR
			));
		}
		tabContentPanel.revalidate();
		tabContentPanel.repaint();
		revalidate();
		repaint();
	}

	private void addStatSpinnerRow(JPanel grid, int row, String name, int spriteId, JSpinner baseSp, JSpinner boostSp)
	{
		GridBagConstraints c = new GridBagConstraints();
		c.gridy = row;
		c.insets = new Insets(2, 2, 2, 2);
		c.fill = GridBagConstraints.HORIZONTAL;

		JLabel label = new JLabel(name);
		styleSmallLabel(label, Color.WHITE);
		label.setIconTextGap(5);
		if (spriteManager != null && spriteId > 0)
		{
			spriteManager.getSpriteAsync(spriteId, 0, img ->
			{
				if (img != null)
				{
					ImageIcon icon = createScaledPrayerIcon(img, 16);
					SwingUtilities.invokeLater(() -> label.setIcon(icon));
				}
			});
		}

		baseSp.addChangeListener(e -> fireStatsUpdated());
		boostSp.addChangeListener(e -> fireStatsUpdated());

		c.gridx = 0;
		c.weightx = 0.44;
		grid.add(label, c);
		c.gridx = 1;
		c.weightx = 0.28;
		grid.add(baseSp, c);
		c.gridx = 2;
		c.weightx = 0.28;
		grid.add(boostSp, c);
	}

	private void applyBoostPreset(int idx)
	{
		int atk = (Integer) baseAtkSpinner.getValue();
		int str = (Integer) baseStrSpinner.getValue();
		int def = (Integer) baseDefSpinner.getValue();
		int rng = (Integer) baseRngSpinner.getValue();
		int mag = (Integer) baseMagSpinner.getValue();
		int hp = (Integer) baseHpSpinner.getValue();

		int bAtk = (Integer) boostAtkSpinner.getValue();
		int bStr = (Integer) boostStrSpinner.getValue();
		int bDef = (Integer) boostDefSpinner.getValue();
		int bRng = (Integer) boostRngSpinner.getValue();
		int bMag = (Integer) boostMagSpinner.getValue();
		int bHp = (Integer) boostHpSpinner.getValue();

		switch (idx)
		{
			case 1: // Reset to base
				bAtk = atk;
				bStr = str;
				bDef = def;
				bRng = rng;
				bMag = mag;
				bHp = hp;
				break;
			case 2: // Super Combat (+5 + 15%)
				bAtk = atk + 5 + (atk * 15) / 100;
				bStr = str + 5 + (str * 15) / 100;
				bDef = def + 5 + (def * 15) / 100;
				break;
			case 3: // Ranging Potion (+4 + 10%)
				bRng = rng + 4 + (rng * 10) / 100;
				break;
			case 4: // Imbued Heart (+1 + 10%)
				bMag = mag + 1 + (mag * 10) / 100;
				break;
			case 5: // Saturated Heart (+4 + 10%)
				bMag = mag + 4 + (mag * 10) / 100;
				break;
			case 6: // Smelling Salts (+11 + 16%)
				bAtk = atk + 11 + (atk * 16) / 100;
				bStr = str + 11 + (str * 16) / 100;
				bDef = def + 11 + (def * 16) / 100;
				bRng = rng + 11 + (rng * 16) / 100;
				bMag = mag + 11 + (mag * 16) / 100;
				break;
			case 7: // Overload (+) (+6 + 16%)
				bAtk = atk + 6 + (atk * 16) / 100;
				bStr = str + 6 + (str * 16) / 100;
				bDef = def + 6 + (def * 16) / 100;
				bRng = rng + 6 + (rng * 16) / 100;
				bMag = mag + 6 + (mag * 16) / 100;
				break;
			default:
				return;
		}

		suppressControlEvents = true;
		try
		{
			boostAtkSpinner.setValue(bAtk);
			boostStrSpinner.setValue(bStr);
			boostDefSpinner.setValue(bDef);
			boostRngSpinner.setValue(bRng);
			boostMagSpinner.setValue(bMag);
			boostHpSpinner.setValue(bHp);
		}
		finally
		{
			suppressControlEvents = false;
		}

		listener.onStatsUpdated(atk, bAtk, str, bStr, def, bDef, rng, bRng, mag, bMag, hp, bHp);
	}

	private void fireStatsUpdated()
	{
		if (suppressControlEvents)
		{
			return;
		}
		listener.onStatsUpdated(
			(Integer) baseAtkSpinner.getValue(),
			(Integer) boostAtkSpinner.getValue(),
			(Integer) baseStrSpinner.getValue(),
			(Integer) boostStrSpinner.getValue(),
			(Integer) baseDefSpinner.getValue(),
			(Integer) boostDefSpinner.getValue(),
			(Integer) baseRngSpinner.getValue(),
			(Integer) boostRngSpinner.getValue(),
			(Integer) baseMagSpinner.getValue(),
			(Integer) boostMagSpinner.getValue(),
			(Integer) baseHpSpinner.getValue(),
			(Integer) boostHpSpinner.getValue()
		);
	}

	private void fireExtrasUpdated()
	{
		if (suppressControlEvents)
		{
			return;
		}
		listener.onExtrasUpdated(
			wildernessCheckBox.isSelected(),
			chargeSpellCheckBox.isSelected(),
			markOfDarknessCheckBox.isSelected(),
			kandarinHardCheckBox.isSelected(),
			(Integer) soulreaperStacksSpinner.getValue(),
			readDefenceReductionsFromControls()
		);
	}

	private void addMetricRow(JPanel parent, String labelText, JLabel valueLabel, Color valueColor, boolean bold)
	{
		JLabel keyLabel = new JLabel(labelText);
		keyLabel.setFont(FontManager.getRunescapeSmallFont());
		keyLabel.setForeground(ColorScheme.LIGHT_GRAY_COLOR);

		valueLabel.setFont(bold ? FontManager.getRunescapeBoldFont() : FontManager.getRunescapeSmallFont());
		valueLabel.setForeground(valueColor);
		valueLabel.setHorizontalAlignment(SwingConstants.RIGHT);

		parent.add(keyLabel);
		parent.add(valueLabel);
	}

	private JPanel createBonusesCard()
	{
		JPanel wrapper = createCardPanel();
		wrapper.setLayout(new BorderLayout(0, 6));

		JLabel sectionTitle = new JLabel("Active Bonuses & Modifiers");
		sectionTitle.setFont(FontManager.getRunescapeBoldFont());
		sectionTitle.setForeground(ColorScheme.BRAND_ORANGE);

		bonusesContainer.setBackground(ColorScheme.DARKER_GRAY_COLOR);
		bonusesContainer.setLayout(new BoxLayout(bonusesContainer, BoxLayout.Y_AXIS));

		wrapper.add(sectionTitle, BorderLayout.NORTH);
		wrapper.add(bonusesContainer, BorderLayout.CENTER);
		return wrapper;
	}

	private JPanel createCardPanel()
	{
		JPanel card = new JPanel();
		card.setBackground(ColorScheme.DARKER_GRAY_COLOR);
		card.setBorder(new EmptyBorder(8, 8, 8, 8));
		return card;
	}

	public void showEmptyState()
	{
		suppressControlEvents = true;
		try
		{
			lastBaseMonster = null;
			syncBadgeLabel.setText("");

			monsterPickerButton.setText("Select Monster...  ▾");
			targetMetaLabel.setText("Right-click a monster -> View DPS");
			targetSkillsLabel.setText("or select a monster / click Sync");
			targetDefBonusLabel.setText("");
			targetDefBonusLabel.setVisible(false);
			monsterTagsPanel.removeAll();
			monsterTagsPanel.setVisible(false);

			dpsValueLabel.setText("-");
			dpsValueLabel.setForeground(ColorScheme.BRAND_ORANGE);
			maxHitValueLabel.setText("-");
			maxHitValueLabel.setForeground(Color.WHITE);
			accuracyValueLabel.setText("-");
			accuracyValueLabel.setForeground(Color.WHITE);
			speedValueLabel.setText("-");
			ttkValueLabel.setText("-");

			equipmentGridPanel.updateEquipment(null, null);
			gearBonusValueLabel.setText("No loadout loaded");

			styleButtonsGrid.removeAll();
			styleButtonsGrid.revalidate();
			styleButtonsGrid.repaint();
			lastRenderedStyleCategory = null;
			lastRenderedActiveStyle = null;
			spellPickerButton.setVisible(false);
			styleEffectLabel.setText(" ");

			for (JToggleButton btn : prayerButtons.values())
			{
				btn.setSelected(false);
				stylePrayerButton(btn, false);
			}

			wildernessCheckBox.setSelected(false);
			chargeSpellCheckBox.setSelected(false);
			markOfDarknessCheckBox.setSelected(false);
			kandarinHardCheckBox.setSelected(false);
			soulreaperStacksSpinner.setValue(0);
			elderMaulSpinner.setValue(0);
			dwhSpinner.setValue(0);
			bgsSpinner.setValue(0);
			boneDaggerSpinner.setValue(0);
			tonalzticSpinner.setValue(0);
			ayakSpinner.setValue(0);
			arclightSpinner.setValue(0);
			emberlightSpinner.setValue(0);
			seercullSpinner.setValue(0);
			accursedCheckBox.setSelected(false);
			vulnerabilityCheckBox.setSelected(false);
			defDrainSummaryLabel.setText("Def Drained: 0 (0.0%)");

			bonusesContainer.removeAll();
			renderEmptyBonuses("No target selected");
			bonusesContainer.revalidate();
			bonusesContainer.repaint();
		}
		finally
		{
			suppressControlEvents = false;
		}
	}

	public void updateCalculatorView(
		DpsResult result,
		MonsterStats baseMonster,
		PlayerState liveBaseline,
		boolean customMode,
		Set<String> disabledAttributes,
		boolean weaknessDisabled,
		DefenceReductions defenceReductions)
	{
		if (result == null)
		{
			showEmptyState();
			return;
		}

		suppressControlEvents = true;
		try
		{
			lastBaseMonster = baseMonster;
			syncBadgeLabel.setText(customMode ? "[Custom]" : "[Live]");
			syncBadgeLabel.setForeground(customMode ? ColorScheme.BRAND_ORANGE : POSITIVE_GREEN);

			updateTargetSection(result, baseMonster, disabledAttributes, weaknessDisabled);
			updateMetricsSection(result, customMode);
			updateLoadoutTabs(result, baseMonster, liveBaseline, defenceReductions);
			updateBonusesSection(result.getActiveBonuses());
		}
		finally
		{
			suppressControlEvents = false;
		}
	}

	private void updateTargetSection(
		DpsResult result,
		MonsterStats baseMonster,
		Set<String> disabledAttributes,
		boolean weaknessDisabled)
	{
		MonsterStats effectiveMs = result.getMonsterStats();
		MonsterStats displayMs = baseMonster != null ? baseMonster : effectiveMs;

		if (displayMs != null)
		{
			monsterPickerButton.setText(displayMs.getDisplayLabel() + "  ▾");
		}
		else if (result.getTargetName() != null && !result.getTargetName().isEmpty())
		{
			monsterPickerButton.setText(result.getTargetName() + " [Lvl " + result.getCombatLevel() + "]  ▾");
		}
		else
		{
			monsterPickerButton.setText("Select Monster...  ▾");
		}

		if (displayMs == null && (result.getTargetName() == null || result.getTargetName().isEmpty()))
		{
			targetMetaLabel.setText("Select a monster above or View DPS");
			targetSkillsLabel.setText("Your character loadout is loaded below");
			targetDefBonusLabel.setText("");
			targetDefBonusLabel.setVisible(false);
			monsterTagsPanel.removeAll();
			monsterTagsPanel.setVisible(false);
			return;
		}

		int size = displayMs != null && displayMs.getSize() > 0 ? displayMs.getSize() : result.getNpcSize();
		String matchTag = displayMs == null
			? "No DB entry"
			: (result.isExactMonsterIdMatch() ? "ID " + result.getNpcId() : "Name match");
		targetMetaLabel.setText("Size " + size + "x" + size + "  |  " + matchTag);

		if (effectiveMs != null && effectiveMs.getSkills() != null)
		{
			MonsterStats.Skills sk = effectiveMs.getSkills();
			MonsterStats.Skills baseSk = displayMs != null ? displayMs.getSkills() : null;
			int defDiff = baseSk != null ? Math.max(0, baseSk.getDef() - sk.getDef()) : 0;
			int magDiff = baseSk != null ? Math.max(0, baseSk.getMagic() - sk.getMagic()) : 0;
			String defText = defDiff > 0 ? (sk.getDef() + " (-" + defDiff + ")") : String.valueOf(sk.getDef());
			String magText = magDiff > 0 ? (sk.getMagic() + " (-" + magDiff + ")") : String.valueOf(sk.getMagic());
			targetSkillsLabel.setText(
				"HP: " + sk.getHp()
					+ "  |  Def: " + defText
					+ "  |  Mag: " + magText
					+ "  |  Rng: " + sk.getRanged()
			);
		}
		else
		{
			targetSkillsLabel.setText("HP: ?  |  Def: ?  |  Mag: ?  |  Rng: ?");
		}

		targetDefBonusLabel.setVisible(true);
		targetDefBonusLabel.setText(formatTargetDefenceLine(effectiveMs, displayMs, result.getPlayerState()));

		rebuildMonsterTags(displayMs, result.isOnSlayerTask(), disabledAttributes, weaknessDisabled);
	}

	private void rebuildMonsterTags(
		MonsterStats baseMonster,
		boolean onSlayerTask,
		Set<String> disabledAttributes,
		boolean weaknessDisabled)
	{
		monsterTagsPanel.removeAll();
		if (baseMonster == null)
		{
			monsterTagsPanel.setVisible(false);
			return;
		}

		// 1. On Slayer Task clickable tag
		boolean canSlayer = baseMonster.isSlayerMonster();
		String slayerText = canSlayer ? "On Task" : "Non-Slayer";
		JLabel slayerChip = createTagChip(
			slayerText,
			onSlayerTask && canSlayer,
			TAG_ACTIVE_GREEN_BG,
			POSITIVE_GREEN,
			canSlayer ? "Click to toggle Slayer task bonus" : "This NPC cannot be assigned as a Slayer task"
		);
		if (canSlayer)
		{
			slayerChip.addMouseListener(new MouseAdapter()
			{
				@Override
				public void mousePressed(MouseEvent e)
				{
					listener.onSlayerTaskToggled(!onSlayerTask);
				}
			});
		}
		monsterTagsPanel.add(slayerChip);

		// 2. Elemental weakness clickable tag (if monster has one)
		MonsterStats.Weakness wk = baseMonster.getWeakness();
		if (wk != null && wk.getElement() != null && wk.getSeverity() > 0)
		{
			boolean wkActive = !weaknessDisabled;
			String wkLabel = wk.getSeverity() + "% " + capitalize(wk.getElement()) + " weak";
			JLabel wkChip = createTagChip(
				wkLabel,
				wkActive,
				TAG_ACTIVE_BLUE_BG,
				new Color(145, 205, 255),
				"Click to toggle elemental weakness effect"
			);
			wkChip.addMouseListener(new MouseAdapter()
			{
				@Override
				public void mousePressed(MouseEvent e)
				{
					listener.onMonsterWeaknessToggled(!wkActive);
				}
			});
			monsterTagsPanel.add(wkChip);
		}

		// 3. Monster attribute tags (Demon, Undead, Dragon, Kalphite, Fiery, etc.)
		Set<String> disabledSet = disabledAttributes != null ? disabledAttributes : Collections.emptySet();
		for (String attr : baseMonster.getAttributesSafe())
		{
			if (attr == null || attr.trim().isEmpty())
			{
				continue;
			}
			String attrKey = attr.trim().toLowerCase(Locale.ROOT);
			boolean attrActive = !disabledSet.contains(attrKey);
			JLabel attrChip = createTagChip(
				formatAttributeLabel(attr),
				attrActive,
				TAG_ACTIVE_AMBER_BG,
				new Color(255, 205, 115),
				"Click to toggle '" + formatAttributeLabel(attr) + "' property"
			);
			attrChip.addMouseListener(new MouseAdapter()
			{
				@Override
				public void mousePressed(MouseEvent e)
				{
					listener.onMonsterAttributeToggled(attrKey, !attrActive);
				}
			});
			monsterTagsPanel.add(attrChip);
		}

		monsterTagsPanel.setVisible(true);
		monsterTagsPanel.revalidate();
		monsterTagsPanel.repaint();
	}

	private static JLabel createTagChip(String text, boolean active, Color activeBg, Color activeFg, String tooltip)
	{
		JLabel chip = new JLabel(text);
		chip.setFont(FontManager.getRunescapeSmallFont());
		chip.setOpaque(true);
		chip.setBackground(active ? activeBg : TAG_INACTIVE_BG);
		chip.setForeground(active ? activeFg : TAG_INACTIVE_FG);
		chip.setBorder(BorderFactory.createCompoundBorder(
			BorderFactory.createLineBorder(active ? activeFg : ColorScheme.MEDIUM_GRAY_COLOR),
			new EmptyBorder(1, 5, 1, 5)
		));
		chip.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		chip.setToolTipText(tooltip);
		return chip;
	}

	private void updateMetricsSection(DpsResult result, boolean customMode)
	{
		if (result.isPlaceholder())
		{
			dpsValueLabel.setText("-");
			dpsValueLabel.setForeground(ColorScheme.BRAND_ORANGE);
			maxHitValueLabel.setText("-");
			maxHitValueLabel.setForeground(Color.WHITE);
			accuracyValueLabel.setText("-");
			accuracyValueLabel.setForeground(Color.WHITE);
			ttkValueLabel.setText("-");
		}
		else if (result.isImmune())
		{
			dpsValueLabel.setText("IMMUNE (0.000)");
			dpsValueLabel.setForeground(NEGATIVE_RED);
			maxHitValueLabel.setText("0");
			maxHitValueLabel.setForeground(NEGATIVE_RED);
			accuracyValueLabel.setText("0.00%");
			accuracyValueLabel.setForeground(NEGATIVE_RED);
			ttkValueLabel.setText("∞");
		}
		else
		{
			dpsValueLabel.setText(DPS_FORMAT.format(result.getDps()));
			dpsValueLabel.setForeground(ColorScheme.BRAND_ORANGE);

			String maxText = result.getMinHit() > 0
				? (result.getMinHit() + "-" + result.getMaxHit())
				: String.valueOf(result.getMaxHit());
			maxHitValueLabel.setText(maxText);
			maxHitValueLabel.setForeground(Color.WHITE);

			accuracyValueLabel.setText(ACC_FORMAT.format(result.getAccuracy()));
			accuracyValueLabel.setForeground(Color.WHITE);

			ttkValueLabel.setText(result.getExpectedTtkSeconds() > 0
				? formatDuration(result.getExpectedTtkSeconds())
				: "-");
		}

		if (result.getPlayerState() != null)
		{
			double seconds = result.getAttackSpeedTicks() * 0.6;
			speedValueLabel.setText(result.getAttackSpeedTicks() + "t (" + SEC_FORMAT.format(seconds) + ")");
		}
		else
		{
			speedValueLabel.setText("-");
		}
	}

	private void updateLoadoutTabs(DpsResult result, MonsterStats baseMonster, PlayerState liveBaseline, DefenceReductions defenceReductions)
	{
		PlayerState ps = result.getPlayerState();
		equipmentGridPanel.updateEquipment(ps, liveBaseline);

		if (ps == null)
		{
			gearBonusValueLabel.setText("No loadout loaded");
			styleButtonsGrid.removeAll();
			styleButtonsGrid.revalidate();
			styleButtonsGrid.repaint();
			lastRenderedStyleCategory = null;
			lastRenderedActiveStyle = null;
			spellPickerButton.setVisible(false);
			styleEffectLabel.setText(" ");
			return;
		}

		// 1. Gear tab: weapon-relevant total attack & strength/damage bonuses only
		CombatStyleOption activeStyle = ps.getCombatStyle();
		AttackType atkType = activeStyle != null ? activeStyle.getAttackType() : AttackType.SLASH;
		if (atkType.isMelee())
		{
			gearBonusValueLabel.setText(
				atkType.getDisplayName() + " Atk: " + signed(ps.getActiveStyleAttackBonus())
					+ "  |  Melee Str: " + signed(ps.getTotalMeleeStrength())
			);
		}
		else if (atkType == AttackType.RANGED)
		{
			String rType = ps.getRangedDamageType() != RangedDamageType.NONE
				? (" [" + ps.getRangedDamageType().getDisplayName() + "]")
				: "";
			gearBonusValueLabel.setText(
				"Rng Atk: " + signed(ps.getTotalRangedAttack())
					+ "  |  Rng Str: " + signed(ps.getTotalRangedStrength()) + rType
			);
		}
		else if (atkType == AttackType.MAGIC)
		{
			String mdmg = PCT_ONE_DEC.format(ps.getTotalMagicDamageTenths() / 10.0) + "%";
			gearBonusValueLabel.setText(
				"Mag Atk: " + signed(ps.getTotalMagicAttack())
					+ "  |  Mag Dmg: +" + mdmg
			);
		}
		else
		{
			gearBonusValueLabel.setText("Non-attacking style");
		}

		// 2. Style tab (authentic OSRS 2-column combat style buttons with sprites)
		rebuildStyleButtons(ps.getWeaponCategory(), activeStyle);

		boolean isAutocast = activeStyle != null && activeStyle.getStance().isAutocast();
		spellPickerButton.setVisible(isAutocast);
		if (isAutocast)
		{
			SpellDefinition spell = ps.getAutocastSpell();
			spellPickerButton.setText(
				(spell != null ? ("Spell: " + spell.getName() + " (Max " + spell.getMaxHit() + ")") : "Select Autocast Spell...")
					+ "  ▾"
			);
		}
		styleEffectLabel.setText(describeCombatStyleEffect(activeStyle, ps.getAutocastSpell()));

		// 3. Stats tab
		baseAtkSpinner.setValue(clamp(ps.getBaseAttack(), 1, 99));
		boostAtkSpinner.setValue(clamp(ps.getBoostedAttack(), 1, 150));
		baseStrSpinner.setValue(clamp(ps.getBaseStrength(), 1, 99));
		boostStrSpinner.setValue(clamp(ps.getBoostedStrength(), 1, 150));
		baseDefSpinner.setValue(clamp(ps.getBaseDefence(), 1, 99));
		boostDefSpinner.setValue(clamp(ps.getBoostedDefence(), 1, 150));
		baseRngSpinner.setValue(clamp(ps.getBaseRanged(), 1, 99));
		boostRngSpinner.setValue(clamp(ps.getBoostedRanged(), 1, 150));
		baseMagSpinner.setValue(clamp(ps.getBaseMagic(), 1, 99));
		boostMagSpinner.setValue(clamp(ps.getBoostedMagic(), 1, 150));
		baseHpSpinner.setValue(clamp(ps.getBaseHitpoints(), 1, 99));
		boostHpSpinner.setValue(clamp(ps.getBoostedHitpoints(), 1, 150));

		// 4. Prayers tab
		List<OffensivePrayer> activePrayers = ps.getActivePrayers() != null
			? ps.getActivePrayers()
			: Collections.emptyList();
		for (Map.Entry<OffensivePrayer, JToggleButton> entry : prayerButtons.entrySet())
		{
			boolean on = activePrayers.contains(entry.getKey());
			entry.getValue().setSelected(on);
			stylePrayerButton(entry.getValue(), on);
		}

		// 5. Extra tab
		wildernessCheckBox.setSelected(ps.isInWilderness());
		chargeSpellCheckBox.setSelected(ps.isChargeSpellActive());
		markOfDarknessCheckBox.setSelected(ps.isMarkOfDarknessActive());
		kandarinHardCheckBox.setSelected(ps.isKandarinHardDiary());
		soulreaperStacksSpinner.setValue(clamp(ps.getSoulreaperStacks(), 0, 5));
		DefenceReductions dr = defenceReductions != null ? defenceReductions : DefenceReductions.NONE;
		elderMaulSpinner.setValue(clamp(dr.getElderMaul(), 0, 20));
		dwhSpinner.setValue(clamp(dr.getDwh(), 0, 20));
		bgsSpinner.setValue(clamp(dr.getBgs(), 0, 500));
		boneDaggerSpinner.setValue(clamp(dr.getBoneDagger(), 0, 200));
		tonalzticSpinner.setValue(clamp(dr.getTonalztic(), 0, 20));
		ayakSpinner.setValue(clamp(dr.getAyak(), 0, 500));
		arclightSpinner.setValue(clamp(dr.getArclight(), 0, 20));
		emberlightSpinner.setValue(clamp(dr.getEmberlight(), 0, 20));
		seercullSpinner.setValue(clamp(dr.getSeercull(), 0, 200));
		accursedCheckBox.setSelected(dr.isAccursed());
		vulnerabilityCheckBox.setSelected(dr.isVulnerability());
		updateDrainSummaryLabel(baseMonster, result.getMonsterStats());
	}

	private void rebuildStyleButtons(EquipmentCategory category, CombatStyleOption activeStyle)
	{
		if (category == lastRenderedStyleCategory
			&& (activeStyle == null ? lastRenderedActiveStyle == null : activeStyle.equals(lastRenderedActiveStyle)))
		{
			return;
		}
		lastRenderedStyleCategory = category;
		lastRenderedActiveStyle = activeStyle;

		styleButtonsGrid.removeAll();
		if (category == null)
		{
			styleButtonsGrid.revalidate();
			styleButtonsGrid.repaint();
			return;
		}

		List<CombatStyleOption> styles = category.getCombatStyles();
		for (CombatStyleOption opt : styles)
		{
			boolean selected = opt.equals(activeStyle);
			JButton btn = new JButton("<html><center>" + opt.getName() + "<br><font size='2' color='#cccccc'>"
				+ opt.getAttackType().getDisplayName() + "</font></center></html>");
			btn.setFont(FontManager.getRunescapeSmallFont());
			btn.setHorizontalTextPosition(SwingConstants.CENTER);
			btn.setVerticalTextPosition(SwingConstants.BOTTOM);
			btn.setIconTextGap(2);
			btn.setFocusPainted(false);
			btn.setOpaque(true);
			btn.setForeground(selected ? Color.WHITE : ColorScheme.LIGHT_GRAY_COLOR);
			btn.setBackground(selected ? STYLE_BG_ACTIVE : STYLE_BG_INACTIVE);
			btn.setBorder(BorderFactory.createCompoundBorder(
				BorderFactory.createLineBorder(selected ? STYLE_BORDER_ACTIVE : PRAYER_BORDER_INACTIVE, selected ? 2 : 1),
				new EmptyBorder(4, 3, 4, 3)
			));
			btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
			btn.setToolTipText("<html><b>" + opt.getName() + "</b><br>"
				+ opt.getAttackType().getDisplayName() + " • " + opt.getStance().getDisplayName() + "</html>");

			int spriteId = resolveCombatStyleSpriteId(category, opt);
			if (spriteManager != null && spriteId > 0)
			{
				spriteManager.getSpriteAsync(spriteId, 0, img ->
				{
					if (img != null)
					{
						ImageIcon icon = createScaledPrayerIcon(img, 24);
						SwingUtilities.invokeLater(() -> btn.setIcon(icon));
					}
				});
			}

			btn.addActionListener(e ->
			{
				if (!suppressControlEvents)
				{
					listener.onCombatStyleSelected(opt);
				}
			});

			styleButtonsGrid.add(btn);
		}

		styleButtonsGrid.revalidate();
		styleButtonsGrid.repaint();
	}

	private static int resolveCombatStyleSpriteId(EquipmentCategory cat, CombatStyleOption opt)
	{
		String name = opt.getName() != null ? opt.getName().toLowerCase(Locale.ROOT) : "";
		CombatStance stance = opt.getStance();
		AttackType type = opt.getAttackType();

		// Magic & Autocast
		if (stance == CombatStance.DEFENSIVE_AUTOCAST)
		{
			return 760; // COMBAT_STYLE_DEFENSIVE_CASTING_SHIELD
		}
		if (stance == CombatStance.AUTOCAST)
		{
			return 264; // COMBAT_STYLE_MAGIC_RAPID (spellbook/cast icon)
		}
		if (type == AttackType.MAGIC)
		{
			if (stance == CombatStance.LONGRANGE)
			{
				return 265; // COMBAT_STYLE_MAGIC_LONGRANGE
			}
			return 263; // COMBAT_STYLE_MAGIC_ACCURATE
		}

		// Ranged
		if (type == AttackType.RANGED)
		{
			if (cat == EquipmentCategory.CROSSBOW)
			{
				if (stance == CombatStance.RAPID)
				{
					return 259;
				}
				if (stance == CombatStance.LONGRANGE)
				{
					return 260;
				}
				return 258;
			}
			if (cat == EquipmentCategory.CHINCHOMPA)
			{
				if (name.contains("short"))
				{
					return 288;
				}
				if (name.contains("medium"))
				{
					return 282;
				}
				return 281;
			}
			if (cat == EquipmentCategory.SALAMANDER)
			{
				return 290;
			}
			// Bow / Thrown / Powered ranged
			if (stance == CombatStance.RAPID)
			{
				return 269;
			}
			if (stance == CombatStance.LONGRANGE)
			{
				return 270;
			}
			return 268;
		}

		// Melee by category & style name
		if (cat == EquipmentCategory.UNARMED)
		{
			if (name.contains("kick"))
			{
				return 248;
			}
			if (name.contains("block"))
			{
				return 249;
			}
			return 247;
		}
		if (cat == EquipmentCategory.AXE || cat == EquipmentCategory.TWO_HANDED_SWORD && name.contains("smash"))
		{
			if (name.contains("chop"))
			{
				return 234;
			}
			if (name.contains("hack"))
			{
				return 235;
			}
			if (name.contains("smash"))
			{
				return 236;
			}
			return 233;
		}
		if (cat == EquipmentCategory.WHIP)
		{
			if (name.contains("flick"))
			{
				return 286;
			}
			if (name.contains("lash"))
			{
				return 287;
			}
			return 237;
		}
		if (cat == EquipmentCategory.SCYTHE)
		{
			if (name.contains("reap"))
			{
				return 272;
			}
			if (name.contains("chop"))
			{
				return 262;
			}
			if (name.contains("jab"))
			{
				return 271;
			}
			return 261;
		}
		if (cat == EquipmentCategory.CLAW)
		{
			if (name.contains("chop"))
			{
				return 279;
			}
			if (name.contains("slash"))
			{
				return 278;
			}
			if (name.contains("lunge"))
			{
				return 277;
			}
			return 280;
		}
		if (cat == EquipmentCategory.PICKAXE)
		{
			if (name.contains("spike"))
			{
				return 274;
			}
			if (name.contains("impale"))
			{
				return 276;
			}
			if (name.contains("smash"))
			{
				return 275;
			}
			return 273;
		}
		if (cat == EquipmentCategory.POLEARM)
		{
			if (name.contains("jab"))
			{
				return 284;
			}
			if (name.contains("swipe"))
			{
				return 285;
			}
			return 283;
		}
		if (cat == EquipmentCategory.SPEAR || cat == EquipmentCategory.PARTISAN)
		{
			if (name.contains("lunge"))
			{
				return 241;
			}
			if (name.contains("swipe"))
			{
				return 251;
			}
			if (name.contains("pound"))
			{
				return 242;
			}
			return 250;
		}
		if (cat == EquipmentCategory.SPIKED || cat == EquipmentCategory.BLUNT || cat == EquipmentCategory.BLUDGEON)
		{
			if (name.contains("pound"))
			{
				return 246;
			}
			if (name.contains("pummel"))
			{
				return 244;
			}
			if (name.contains("spike"))
			{
				return 245;
			}
			return 243;
		}
		if (cat == EquipmentCategory.STAFF || cat == EquipmentCategory.BLADED_STAFF)
		{
			if (name.contains("bash"))
			{
				return 266;
			}
			if (name.contains("pound"))
			{
				return 267;
			}
			return 252;
		}

		// Default sword icons (Slash sword, Stab sword, 2H sword, Bulwark, etc.)
		if (name.contains("stab") || name.contains("lunge") || type == AttackType.STAB)
		{
			return 240;
		}
		if (name.contains("chop"))
		{
			return 239;
		}
		if (name.contains("block") || name.contains("deflect") || stance == CombatStance.DEFENSIVE)
		{
			return 237;
		}
		return 238; // COMBAT_STYLE_SWORD_SLASH
	}

	private void updateBonusesSection(List<ActiveBonus> bonuses)
	{
		bonusesContainer.removeAll();
		if (bonuses == null || bonuses.isEmpty())
		{
			renderEmptyBonuses("No special bonuses active");
		}
		else
		{
			for (ActiveBonus bonus : bonuses)
			{
				JPanel row = new JPanel(new BorderLayout(4, 1));
				row.setBackground(ColorScheme.DARKER_GRAY_COLOR);
				row.setBorder(new EmptyBorder(2, 0, 3, 0));

				JLabel source = new JLabel(bonus.getSource());
				source.setFont(FontManager.getRunescapeSmallFont());
				source.setForeground(Color.WHITE);

				boolean isDrain = bonus.getSource() != null && bonus.getSource().endsWith(" Drain");
				JLabel effect = new JLabel(bonus.getEffect());
				effect.setFont(FontManager.getRunescapeSmallFont());
				effect.setForeground(isDrain ? NEGATIVE_RED : POSITIVE_GREEN);

				row.add(source, BorderLayout.NORTH);
				row.add(effect, BorderLayout.SOUTH);
				bonusesContainer.add(row);
			}
		}

		bonusesContainer.revalidate();
		bonusesContainer.repaint();
	}

	private void renderEmptyBonuses(String message)
	{
		JLabel empty = new JLabel(message);
		empty.setFont(FontManager.getRunescapeSmallFont());
		empty.setForeground(ColorScheme.MEDIUM_GRAY_COLOR);
		bonusesContainer.add(empty);
	}

	private static String describeCombatStyleEffect(CombatStyleOption style, SpellDefinition spell)
	{
		if (style == null)
		{
			return " ";
		}
		AttackType type = style.getAttackType();
		CombatStance stance = style.getStance();
		if (type.isMelee())
		{
			if (stance == CombatStance.ACCURATE)
			{
				return "Effect: +3 Effective Attack";
			}
			if (stance == CombatStance.AGGRESSIVE)
			{
				return "Effect: +3 Effective Strength";
			}
			if (stance == CombatStance.CONTROLLED)
			{
				return "Effect: +1 Effective Attack & Strength";
			}
			return "Effect: Defensive (no offensive bonus)";
		}
		if (type == AttackType.RANGED)
		{
			if (stance == CombatStance.ACCURATE)
			{
				return "Effect: +3 Effective Ranged";
			}
			if (stance == CombatStance.RAPID)
			{
				return "Effect: -1 tick Attack Speed";
			}
			return "Effect: Longrange (no offensive bonus)";
		}
		if (type == AttackType.MAGIC)
		{
			if (stance == CombatStance.ACCURATE)
			{
				return "Effect: +2 Effective Magic Accuracy";
			}
			if (stance.isAutocast())
			{
				return spell != null ? ("Autocasting: " + spell.getName()) : "Select an autocast spell above";
			}
			return "Effect: Longrange (no offensive bonus)";
		}
		return " ";
	}

	private static String formatTargetDefenceLine(MonsterStats ms, MonsterStats baseMs, PlayerState ps)
	{
		if (ms == null || ms.getDefensive() == null)
		{
			return "Target Def Bonus: Unknown";
		}

		MonsterStats.Defensive def = ms.getDefensive();
		AttackType attackType = ps != null && ps.getCombatStyle() != null
			? ps.getCombatStyle().getAttackType()
			: AttackType.SLASH;

		String defPart;
		switch (attackType)
		{
			case STAB:
				defPart = "Stab Def: " + signed(def.getStab());
				break;
			case SLASH:
				defPart = "Slash Def: " + signed(def.getSlash());
				break;
			case CRUSH:
				defPart = "Crush Def: " + signed(def.getCrush());
				break;
			case MAGIC:
				int baseMagDef = (baseMs != null && baseMs.getDefensive() != null)
					? baseMs.getDefensive().getMagic()
					: def.getMagic();
				int magDefDiff = Math.max(0, baseMagDef - def.getMagic());
				defPart = "Magic Def: " + signed(def.getMagic()) + (magDefDiff > 0 ? (" (-" + magDefDiff + ")") : "");
				break;
			case RANGED:
				RangedDamageType rType = ps != null ? ps.getRangedDamageType() : RangedDamageType.STANDARD;
				if (rType == RangedDamageType.LIGHT)
				{
					defPart = "Light Rng Def: " + signed(def.getLight());
				}
				else if (rType == RangedDamageType.HEAVY)
				{
					defPart = "Heavy Rng Def: " + signed(def.getHeavy());
				}
				else if (rType == RangedDamageType.MIXED)
				{
					int mixed = (def.getLight() + def.getStandard() + def.getHeavy()) / 3;
					defPart = "Mixed Rng Def: " + signed(mixed);
				}
				else
				{
					defPart = "Std Rng Def: " + signed(def.getStandard());
				}
				break;
			default:
				defPart = "Def Bonus: 0";
				break;
		}

		return defPart + "  |  Flat Armour: " + def.getFlatArmour();
	}

	private static JSpinner createStatSpinner(int initial, int min, int max)
	{
		JSpinner spinner = new JSpinner(new SpinnerNumberModel(initial, min, max, 1));
		spinner.setFont(FontManager.getRunescapeSmallFont());
		spinner.setPreferredSize(new Dimension(50, 22));
		return spinner;
	}

	private static JCheckBox createSmallCheckBox(String text)
	{
		JCheckBox cb = new JCheckBox(text);
		cb.setFont(FontManager.getRunescapeSmallFont());
		cb.setBackground(ColorScheme.DARKER_GRAY_COLOR);
		cb.setForeground(Color.WHITE);
		cb.setFocusPainted(false);
		cb.setAlignmentX(Component.LEFT_ALIGNMENT);
		return cb;
	}

	private static JLabel createHeaderMiniLabel(String text)
	{
		JLabel l = new JLabel(text);
		l.setFont(FontManager.getRunescapeSmallFont());
		l.setForeground(ColorScheme.LIGHT_GRAY_COLOR);
		return l;
	}

	private static JButton createMiniActionButton(String text, String tooltip)
	{
		JButton btn = new JButton(text);
		btn.setFont(FontManager.getRunescapeSmallFont());
		btn.setFocusPainted(false);
		btn.setMargin(new Insets(1, 2, 1, 2));
		btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		btn.setToolTipText(tooltip);
		return btn;
	}

	private static void styleDropdownButton(JButton btn, String tooltip)
	{
		btn.setFont(FontManager.getRunescapeBoldFont());
		btn.setBackground(ColorScheme.DARK_GRAY_COLOR);
		btn.setForeground(Color.WHITE);
		btn.setFocusPainted(false);
		btn.setHorizontalAlignment(SwingConstants.LEFT);
		btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		btn.setBorder(BorderFactory.createCompoundBorder(
			BorderFactory.createLineBorder(ColorScheme.MEDIUM_GRAY_COLOR),
			new EmptyBorder(5, 7, 5, 7)
		));
		btn.setToolTipText(tooltip);
	}

	private static void styleSmallLabel(JLabel label, Color color)
	{
		label.setFont(FontManager.getRunescapeSmallFont());
		label.setForeground(color);
	}

	private static String formatAttributeLabel(String attr)
	{
		if (attr == null || attr.isEmpty())
		{
			return "";
		}
		String lower = attr.trim().toLowerCase(Locale.ROOT);
		if ("vampyre1".equals(lower))
		{
			return "Vampyre T1";
		}
		if ("vampyre2".equals(lower))
		{
			return "Vampyre T2";
		}
		if ("vampyre3".equals(lower))
		{
			return "Vampyre T3";
		}
		return capitalize(lower);
	}

	private static String formatDuration(double seconds)
	{
		if (seconds < 60.0)
		{
			return SEC_FORMAT.format(seconds);
		}
		int mins = (int) (seconds / 60.0);
		int secs = (int) Math.round(seconds - mins * 60);
		return mins + "m " + secs + "s";
	}

	private static String signed(int value)
	{
		return value >= 0 ? ("+" + value) : String.valueOf(value);
	}

	private static String capitalize(String value)
	{
		if (value == null || value.isEmpty())
		{
			return "";
		}
		return Character.toUpperCase(value.charAt(0)) + value.substring(1);
	}

	private static int clamp(int value, int min, int max)
	{
		return Math.max(min, Math.min(max, value));
	}

	/**
	 * FlowLayout that properly computes wrapped preferred height inside vertical BoxLayout containers.
	 */
	private static final class WrapFlowLayout extends FlowLayout
	{
		WrapFlowLayout(int align, int hgap, int vgap)
		{
			super(align, hgap, vgap);
		}

		@Override
		public Dimension preferredLayoutSize(java.awt.Container target)
		{
			return layoutSize(target, true);
		}

		@Override
		public Dimension minimumLayoutSize(java.awt.Container target)
		{
			Dimension min = layoutSize(target, false);
			min.width -= (getHgap() + 1);
			return min;
		}

		private Dimension layoutSize(java.awt.Container target, boolean preferred)
		{
			synchronized (target.getTreeLock())
			{
				int targetWidth = target.getWidth();
				if (targetWidth <= 0)
				{
					targetWidth = 200;
				}
				Insets insets = target.getInsets();
				int maxWidth = targetWidth - (insets.left + insets.right + getHgap() * 2);
				int rowWidth = 0;
				int rowHeight = 0;
				int totalHeight = insets.top + insets.bottom + getVgap() * 2;
				int maxRowWidth = 0;

				int count = target.getComponentCount();
				for (int i = 0; i < count; i++)
				{
					Component m = target.getComponent(i);
					if (!m.isVisible())
					{
						continue;
					}
					Dimension d = preferred ? m.getPreferredSize() : m.getMinimumSize();
					if (rowWidth > 0 && rowWidth + getHgap() + d.width > maxWidth)
					{
						maxRowWidth = Math.max(maxRowWidth, rowWidth);
						totalHeight += rowHeight + getVgap();
						rowWidth = d.width;
						rowHeight = d.height;
					}
					else
					{
						if (rowWidth > 0)
						{
							rowWidth += getHgap();
						}
						rowWidth += d.width;
						rowHeight = Math.max(rowHeight, d.height);
					}
				}
				maxRowWidth = Math.max(maxRowWidth, rowWidth);
				totalHeight += rowHeight;
				return new Dimension(maxRowWidth + insets.left + insets.right + getHgap() * 2, totalHeight);
			}
		}
	}
}
