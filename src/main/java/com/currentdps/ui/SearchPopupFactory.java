package com.currentdps.ui;

import com.currentdps.data.EquipmentDatabase;
import com.currentdps.data.EquipmentDefinition;
import com.currentdps.data.MonsterDatabase;
import com.currentdps.data.MonsterStats;
import com.currentdps.data.SpellDefinition;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.List;
import java.util.function.Consumer;
import javax.swing.BorderFactory;
import javax.swing.DefaultListCellRenderer;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.SwingUtilities;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import net.runelite.api.EquipmentInventorySlot;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.FontManager;

public final class SearchPopupFactory
{
	private static final int MAX_RESULTS = 60;

	private SearchPopupFactory()
	{
	}

	public static void showMonsterPicker(
		JComponent invoker,
		MonsterDatabase monsterDatabase,
		Consumer<MonsterStats> onSelect)
	{
		JPopupMenu popup = createStyledPopup();
		JPanel content = new JPanel(new BorderLayout(0, 6));
		content.setBackground(ColorScheme.DARKER_GRAY_COLOR);
		content.setBorder(new EmptyBorder(8, 8, 8, 8));
		content.setPreferredSize(new Dimension(240, 290));

		JTextField searchField = createSearchField("Search monster (e.g. Vorkath, Abyssal)...");
		DefaultListModel<MonsterStats> model = new DefaultListModel<>();
		JList<MonsterStats> list = createResultList(model, (value) -> value.getDisplayLabel());

		Runnable refresh = () ->
		{
			model.clear();
			List<MonsterStats> matches = monsterDatabase.searchMonsters(searchField.getText(), MAX_RESULTS);
			for (MonsterStats m : matches)
			{
				model.addElement(m);
			}
			if (!model.isEmpty())
			{
				list.setSelectedIndex(0);
			}
		};

		wireSearchAndSelection(popup, searchField, list, refresh, item ->
		{
			if (item != null)
			{
				onSelect.accept(item);
			}
		});

		JScrollPane scroll = createScrollPane(list);
		content.add(searchField, BorderLayout.NORTH);
		content.add(scroll, BorderLayout.CENTER);
		popup.add(content);

		refresh.run();
		popup.show(invoker, 0, invoker.getHeight());
		SwingUtilities.invokeLater(searchField::requestFocusInWindow);
	}

	public static void showEquipmentPicker(
		JComponent invoker,
		EquipmentInventorySlot slot,
		EquipmentDatabase equipmentDatabase,
		Consumer<EquipmentDefinition> onSelect,
		Runnable onClearSlot)
	{
		JPopupMenu popup = createStyledPopup();
		JPanel content = new JPanel(new BorderLayout(0, 6));
		content.setBackground(ColorScheme.DARKER_GRAY_COLOR);
		content.setBorder(new EmptyBorder(8, 8, 8, 8));
		content.setPreferredSize(new Dimension(245, 310));

		JPanel topPanel = new JPanel(new BorderLayout(0, 4));
		topPanel.setBackground(ColorScheme.DARKER_GRAY_COLOR);

		JLabel headerLabel = new JLabel("Select " + formatSlotName(slot));
		headerLabel.setFont(FontManager.getRunescapeBoldFont());
		headerLabel.setForeground(ColorScheme.BRAND_ORANGE);

		JButton clearBtn = new JButton("Unequip");
		clearBtn.setFont(FontManager.getRunescapeSmallFont());
		clearBtn.setFocusPainted(false);
		clearBtn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		clearBtn.addActionListener(e ->
		{
			popup.setVisible(false);
			onClearSlot.run();
		});

		JPanel titleRow = new JPanel(new BorderLayout());
		titleRow.setBackground(ColorScheme.DARKER_GRAY_COLOR);
		titleRow.add(headerLabel, BorderLayout.WEST);
		titleRow.add(clearBtn, BorderLayout.EAST);

		JTextField searchField = createSearchField("Search " + formatSlotName(slot).toLowerCase() + "...");
		topPanel.add(titleRow, BorderLayout.NORTH);
		topPanel.add(searchField, BorderLayout.SOUTH);

		DefaultListModel<EquipmentDefinition> model = new DefaultListModel<>();
		JList<EquipmentDefinition> list = createResultList(model, EquipmentDefinition::getDisplayLabel);

		Runnable refresh = () ->
		{
			model.clear();
			List<EquipmentDefinition> matches = equipmentDatabase.searchBySlot(slot, searchField.getText(), MAX_RESULTS);
			for (EquipmentDefinition def : matches)
			{
				model.addElement(def);
			}
			if (!model.isEmpty())
			{
				list.setSelectedIndex(0);
			}
		};

		wireSearchAndSelection(popup, searchField, list, refresh, item ->
		{
			if (item != null)
			{
				onSelect.accept(item);
			}
		});

		JScrollPane scroll = createScrollPane(list);
		content.add(topPanel, BorderLayout.NORTH);
		content.add(scroll, BorderLayout.CENTER);
		popup.add(content);

		refresh.run();
		popup.show(invoker, Math.min(0, invoker.getWidth() - 245), invoker.getHeight());
		SwingUtilities.invokeLater(searchField::requestFocusInWindow);
	}

	public static void showSpellPicker(
		JComponent invoker,
		EquipmentDatabase equipmentDatabase,
		Consumer<SpellDefinition> onSelect)
	{
		JPopupMenu popup = createStyledPopup();
		JPanel content = new JPanel(new BorderLayout(0, 6));
		content.setBackground(ColorScheme.DARKER_GRAY_COLOR);
		content.setBorder(new EmptyBorder(8, 8, 8, 8));
		content.setPreferredSize(new Dimension(230, 270));

		JTextField searchField = createSearchField("Search spell...");
		DefaultListModel<SpellDefinition> model = new DefaultListModel<>();
		JList<SpellDefinition> list = createResultList(model, s ->
			s.getName() + " (Max " + s.getMaxHit() + (s.getSpellbook() != null ? ", " + s.getSpellbook() : "") + ")"
		);

		List<SpellDefinition> allSpells = equipmentDatabase.getAllSpells();
		Runnable refresh = () ->
		{
			model.clear();
			String q = searchField.getText() != null ? searchField.getText().trim().toLowerCase() : "";
			for (SpellDefinition spell : allSpells)
			{
				if (q.isEmpty() || spell.getName().toLowerCase().contains(q))
				{
					model.addElement(spell);
				}
			}
			if (!model.isEmpty())
			{
				list.setSelectedIndex(0);
			}
		};

		wireSearchAndSelection(popup, searchField, list, refresh, item ->
		{
			if (item != null)
			{
				onSelect.accept(item);
			}
		});

		content.add(searchField, BorderLayout.NORTH);
		content.add(createScrollPane(list), BorderLayout.CENTER);
		popup.add(content);

		refresh.run();
		popup.show(invoker, 0, invoker.getHeight());
		SwingUtilities.invokeLater(searchField::requestFocusInWindow);
	}

	private static JPopupMenu createStyledPopup()
	{
		JPopupMenu popup = new JPopupMenu();
		popup.setBackground(ColorScheme.DARKER_GRAY_COLOR);
		popup.setBorder(BorderFactory.createLineBorder(ColorScheme.BRAND_ORANGE, 1));
		return popup;
	}

	private static JTextField createSearchField(String tooltip)
	{
		JTextField field = new JTextField();
		field.setToolTipText(tooltip);
		field.setFont(FontManager.getRunescapeSmallFont());
		field.setBackground(ColorScheme.DARK_GRAY_COLOR);
		field.setForeground(Color.WHITE);
		field.setCaretColor(Color.WHITE);
		field.setBorder(BorderFactory.createCompoundBorder(
			BorderFactory.createLineBorder(ColorScheme.MEDIUM_GRAY_COLOR),
			new EmptyBorder(4, 6, 4, 6)
		));
		return field;
	}

	private interface LabelFormatter<T>
	{
		String format(T item);
	}

	private static <T> JList<T> createResultList(DefaultListModel<T> model, LabelFormatter<T> formatter)
	{
		JList<T> list = new JList<>(model);
		list.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
		list.setBackground(ColorScheme.DARK_GRAY_COLOR);
		list.setForeground(Color.WHITE);
		list.setFont(FontManager.getRunescapeSmallFont());
		list.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		list.setCellRenderer(new DefaultListCellRenderer()
		{
			@Override
			public Component getListCellRendererComponent(
				JList<?> jList,
				Object value,
				int index,
				boolean isSelected,
				boolean cellHasFocus)
			{
				JLabel label = (JLabel) super.getListCellRendererComponent(jList, value, index, isSelected, cellHasFocus);
				@SuppressWarnings("unchecked")
				T typed = (T) value;
				label.setText(typed != null ? formatter.format(typed) : "");
				label.setFont(FontManager.getRunescapeSmallFont());
				label.setBorder(new EmptyBorder(3, 6, 3, 6));
				label.setBackground(isSelected ? ColorScheme.BRAND_ORANGE : ColorScheme.DARK_GRAY_COLOR);
				label.setForeground(isSelected ? Color.BLACK : Color.WHITE);
				return label;
			}
		});
		return list;
	}

	private static JScrollPane createScrollPane(JList<?> list)
	{
		JScrollPane scroll = new JScrollPane(list);
		scroll.setBorder(BorderFactory.createLineBorder(ColorScheme.MEDIUM_GRAY_COLOR));
		scroll.getViewport().setBackground(ColorScheme.DARK_GRAY_COLOR);
		return scroll;
	}

	private static <T> void wireSearchAndSelection(
		JPopupMenu popup,
		JTextField searchField,
		JList<T> list,
		Runnable refresh,
		Consumer<T> onConfirm)
	{
		searchField.getDocument().addDocumentListener(new DocumentListener()
		{
			@Override
			public void insertUpdate(DocumentEvent e)
			{
				refresh.run();
			}

			@Override
			public void removeUpdate(DocumentEvent e)
			{
				refresh.run();
			}

			@Override
			public void changedUpdate(DocumentEvent e)
			{
				refresh.run();
			}
		});

		searchField.addKeyListener(new KeyAdapter()
		{
			@Override
			public void keyPressed(KeyEvent e)
			{
				if (e.getKeyCode() == KeyEvent.VK_DOWN)
				{
					int next = Math.min(list.getModel().getSize() - 1, list.getSelectedIndex() + 1);
					if (next >= 0)
					{
						list.setSelectedIndex(next);
						list.ensureIndexIsVisible(next);
					}
					e.consume();
				}
				else if (e.getKeyCode() == KeyEvent.VK_UP)
				{
					int prev = Math.max(0, list.getSelectedIndex() - 1);
					if (list.getModel().getSize() > 0)
					{
						list.setSelectedIndex(prev);
						list.ensureIndexIsVisible(prev);
					}
					e.consume();
				}
				else if (e.getKeyCode() == KeyEvent.VK_ENTER)
				{
					T selected = list.getSelectedValue();
					if (selected != null)
					{
						popup.setVisible(false);
						onConfirm.accept(selected);
					}
					e.consume();
				}
				else if (e.getKeyCode() == KeyEvent.VK_ESCAPE)
				{
					popup.setVisible(false);
					e.consume();
				}
			}
		});

		list.addMouseListener(new MouseAdapter()
		{
			@Override
			public void mouseClicked(MouseEvent e)
			{
				if (SwingUtilities.isLeftMouseButton(e))
				{
					int idx = list.locationToIndex(e.getPoint());
					if (idx >= 0)
					{
						T selected = list.getModel().getElementAt(idx);
						popup.setVisible(false);
						onConfirm.accept(selected);
					}
				}
			}
		});
	}

	public static String formatSlotName(EquipmentInventorySlot slot)
	{
		switch (slot)
		{
			case HEAD:
				return "Head";
			case CAPE:
				return "Cape";
			case AMULET:
				return "Neck";
			case AMMO:
				return "Ammo";
			case WEAPON:
				return "Weapon";
			case BODY:
				return "Body";
			case SHIELD:
				return "Shield";
			case LEGS:
				return "Legs";
			case GLOVES:
				return "Hands";
			case BOOTS:
				return "Feet";
			case RING:
				return "Ring";
			default:
				return slot.name();
		}
	}
}
