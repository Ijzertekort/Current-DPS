package com.currentdps.ui;

import com.currentdps.data.EquipmentDatabase;
import com.currentdps.data.EquipmentDefinition;
import com.currentdps.model.EquippedItem;
import com.currentdps.model.PlayerState;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.EnumMap;
import java.util.Map;
import java.util.function.BiConsumer;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import net.runelite.api.EquipmentInventorySlot;
import net.runelite.client.game.ItemManager;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.FontManager;
import net.runelite.client.util.AsyncBufferedImage;

/**
 * Renders the classic 5-row x 3-column OSRS Worn Equipment grid with official item sprites.
 * Left-click opens a searchable per-slot item picker; right-click unequips the slot.
 */
public class WornEquipmentGridPanel extends JPanel
{
	private static final Dimension SLOT_SIZE = new Dimension(44, 42);
	private static final Color SLOT_BG = new Color(46, 42, 35);
	private static final Color SLOT_BORDER_DEFAULT = new Color(78, 70, 58);

	private final ItemManager itemManager;
	private final EquipmentDatabase equipmentDatabase;
	private final BiConsumer<EquipmentInventorySlot, EquipmentDefinition> onSlotChanged;
	private final Map<EquipmentInventorySlot, JButton> slotButtons = new EnumMap<>(EquipmentInventorySlot.class);
	private final Map<EquipmentInventorySlot, Integer> renderedItemIds = new EnumMap<>(EquipmentInventorySlot.class);

	public WornEquipmentGridPanel(
		ItemManager itemManager,
		EquipmentDatabase equipmentDatabase,
		BiConsumer<EquipmentInventorySlot, EquipmentDefinition> onSlotChanged)
	{
		this.itemManager = itemManager;
		this.equipmentDatabase = equipmentDatabase;
		this.onSlotChanged = onSlotChanged;

		setBackground(ColorScheme.DARKER_GRAY_COLOR);
		setLayout(new GridBagLayout());

		// Classic OSRS Worn Equipment layout:
		// Row 0:       [HEAD]
		// Row 1: [CAPE][NECK][AMMO]
		// Row 2: [WEAP][BODY][SHLD]
		// Row 3:       [LEGS]
		// Row 4: [HAND][FEET][RING]
		addSlotButton(EquipmentInventorySlot.HEAD, 1, 0, "Head");

		addSlotButton(EquipmentInventorySlot.CAPE, 0, 1, "Cape");
		addSlotButton(EquipmentInventorySlot.AMULET, 1, 1, "Neck");
		addSlotButton(EquipmentInventorySlot.AMMO, 2, 1, "Ammo");

		addSlotButton(EquipmentInventorySlot.WEAPON, 0, 2, "Wep");
		addSlotButton(EquipmentInventorySlot.BODY, 1, 2, "Body");
		addSlotButton(EquipmentInventorySlot.SHIELD, 2, 2, "Shld");

		addSlotButton(EquipmentInventorySlot.LEGS, 1, 3, "Legs");

		addSlotButton(EquipmentInventorySlot.GLOVES, 0, 4, "Hand");
		addSlotButton(EquipmentInventorySlot.BOOTS, 1, 4, "Feet");
		addSlotButton(EquipmentInventorySlot.RING, 2, 4, "Ring");
	}

	private void addSlotButton(EquipmentInventorySlot slot, int gridX, int gridY, String emptyShortLabel)
	{
		JButton btn = new JButton(emptyShortLabel);
		btn.setPreferredSize(SLOT_SIZE);
		btn.setMinimumSize(SLOT_SIZE);
		btn.setMaximumSize(SLOT_SIZE);
		btn.setBackground(SLOT_BG);
		btn.setForeground(ColorScheme.MEDIUM_GRAY_COLOR);
		btn.setFont(FontManager.getRunescapeSmallFont());
		btn.setFocusPainted(false);
		btn.setHorizontalAlignment(SwingConstants.CENTER);
		btn.setVerticalAlignment(SwingConstants.CENTER);
		btn.setBorder(BorderFactory.createLineBorder(SLOT_BORDER_DEFAULT, 1));
		btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		btn.putClientProperty("emptyLabel", emptyShortLabel);

		btn.addMouseListener(new MouseAdapter()
		{
			@Override
			public void mousePressed(MouseEvent e)
			{
				if (SwingUtilities.isRightMouseButton(e))
				{
					onSlotChanged.accept(slot, null);
				}
				else if (SwingUtilities.isLeftMouseButton(e))
				{
					SearchPopupFactory.showEquipmentPicker(
						btn,
						slot,
						equipmentDatabase,
						selectedDef -> onSlotChanged.accept(slot, selectedDef),
						() -> onSlotChanged.accept(slot, null)
					);
				}
			}
		});

		GridBagConstraints gbc = new GridBagConstraints();
		gbc.gridx = gridX;
		gbc.gridy = gridY;
		gbc.insets = new Insets(3, 5, 3, 5);
		add(btn, gbc);
		slotButtons.put(slot, btn);
	}

	public void updateEquipment(PlayerState currentLoadout, PlayerState liveBaseline)
	{
		for (Map.Entry<EquipmentInventorySlot, JButton> entry : slotButtons.entrySet())
		{
			EquipmentInventorySlot slot = entry.getKey();
			JButton btn = entry.getValue();
			String emptyLabel = (String) btn.getClientProperty("emptyLabel");

			EquippedItem item = currentLoadout != null ? currentLoadout.getItem(slot) : null;
			EquippedItem liveItem = liveBaseline != null ? liveBaseline.getItem(slot) : null;

			boolean modifiedFromLive = liveBaseline != null && !sameCanonicalItem(item, liveItem);
			Color borderColor = modifiedFromLive ? ColorScheme.BRAND_ORANGE : SLOT_BORDER_DEFAULT;
			btn.setBorder(BorderFactory.createLineBorder(borderColor, modifiedFromLive ? 2 : 1));

			int newItemId = (item != null && item.getItemId() > 0) ? item.getItemId() : -1;
			Integer prevItemId = renderedItemIds.get(slot);
			boolean itemChanged = prevItemId == null || prevItemId != newItemId;

			if (newItemId > 0)
			{
				if (itemChanged)
				{
					renderedItemIds.put(slot, newItemId);
					btn.setText("");
					btn.setIcon(null);
					if (itemManager != null)
					{
						AsyncBufferedImage sprite = itemManager.getImage(newItemId);
						if (sprite != null)
						{
							sprite.addTo(btn);
						}
					}
				}
				btn.setToolTipText(buildItemTooltip(slot, item, modifiedFromLive));
			}
			else
			{
				if (itemChanged)
				{
					renderedItemIds.put(slot, -1);
					btn.setIcon(null);
					btn.setText(emptyLabel);
					btn.setForeground(ColorScheme.MEDIUM_GRAY_COLOR);
				}
				btn.setToolTipText(
					"<html><b>" + SearchPopupFactory.formatSlotName(slot) + ": Empty</b><br>"
						+ "Left-click to equip an item</html>"
				);
			}
		}
	}

	private static boolean sameCanonicalItem(EquippedItem a, EquippedItem b)
	{
		if (a == null && b == null)
		{
			return true;
		}
		if (a == null || b == null)
		{
			return false;
		}
		return a.getCanonicalId() == b.getCanonicalId();
	}

	private static String buildItemTooltip(EquipmentInventorySlot slot, EquippedItem item, boolean modified)
	{
		StringBuilder sb = new StringBuilder("<html><b>");
		sb.append(item.getName());
		if (item.getVersion() != null && !item.getVersion().isEmpty())
		{
			sb.append(" (").append(item.getVersion()).append(")");
		}
		sb.append("</b>");
		if (modified)
		{
			sb.append(" <font color='#ff981f'>[Modified]</font>");
		}
		sb.append("<br>");
		sb.append("Atk: Stab ").append(signed(item.getAstab()))
			.append(" / Slash ").append(signed(item.getAslash()))
			.append(" / Crush ").append(signed(item.getAcrush()));
		sb.append("<br>Rng Atk ").append(signed(item.getArange()))
			.append(" | Mag Atk ").append(signed(item.getAmagic()));
		sb.append("<br>Str ").append(signed(item.getMeleeStrength()))
			.append(" | Rng Str ").append(signed(item.getRangedStrength()))
			.append(" | Mag Dmg +").append(item.getMagicDamageTenths() / 10.0).append("%");
		sb.append("<br><i>Left-click to swap • Right-click to unequip ")
			.append(SearchPopupFactory.formatSlotName(slot)).append("</i></html>");
		return sb.toString();
	}

	private static String signed(int val)
	{
		return val >= 0 ? ("+" + val) : String.valueOf(val);
	}
}
