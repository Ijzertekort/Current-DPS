package com.currentdps;

import net.runelite.client.config.Config;
import net.runelite.client.config.ConfigGroup;
import net.runelite.client.config.ConfigItem;
import net.runelite.client.config.ConfigSection;
import net.runelite.client.config.Keybind;

@ConfigGroup("currentdps")
public interface CurrentDpsConfig extends Config
{
	@ConfigItem(
		keyName = "showTooltip",
		name = "Show Tooltip on Hover",
		description = "Display a DPS tooltip when hovering over an attackable monster",
		position = 0
	)
	default boolean showTooltip()
	{
		return true;
	}

	@ConfigItem(
		keyName = "showRightClickOption",
		name = "Add 'View DPS' to right click menu",
		description = "Add a right-click 'View DPS' option on monsters to open the detailed sidebar calculator",
		position = 1
	)
	default boolean showRightClickOption()
	{
		return true;
	}

	@ConfigSection(
		name = "Tooltip",
		description = "Settings for the mouse-hover DPS tooltip",
		position = 2
	)
	String tooltipSection = "tooltipSection";

	@ConfigItem(
		keyName = "requireHotkey",
		name = "Require Hotkey for Tooltip",
		description = "Only show the hover tooltip while holding or toggling the configured Tooltip Hotkey",
		section = tooltipSection,
		position = 0
	)
	default boolean requireHotkey()
	{
		return false;
	}

	@ConfigItem(
		keyName = "tooltipHotkey",
		name = "Tooltip Hotkey",
		description = "Hotkey used to show or toggle the tooltip when 'Require Hotkey for Tooltip' is enabled",
		section = tooltipSection,
		position = 1
	)
	default Keybind tooltipHotkey()
	{
		return Keybind.SHIFT;
	}

	@ConfigItem(
		keyName = "toggleTooltipHotkey",
		name = "Press to Toggle Hotkey",
		description = "Press the Tooltip Hotkey to toggle the tooltip on/off instead of holding it down",
		section = tooltipSection,
		position = 2
	)
	default boolean toggleTooltipHotkey()
	{
		return false;
	}

	@ConfigItem(
		keyName = "showDps",
		name = "Show DPS",
		description = "Include your DPS value in the hover tooltip",
		section = tooltipSection,
		position = 3
	)
	default boolean showDps()
	{
		return true;
	}

	@ConfigItem(
		keyName = "showMaxHit",
		name = "Show Max Hit",
		description = "Include your max hit in the hover tooltip",
		section = tooltipSection,
		position = 4
	)
	default boolean showMaxHit()
	{
		return true;
	}

	@ConfigItem(
		keyName = "showAccuracy",
		name = "Show Accuracy",
		description = "Include your hit chance (%) in the hover tooltip",
		section = tooltipSection,
		position = 5
	)
	default boolean showAccuracy()
	{
		return true;
	}

	@ConfigItem(
		keyName = "showTtk",
		name = "Show Expected TTK",
		description = "Include average Time-to-Kill in the hover tooltip",
		section = tooltipSection,
		position = 6
	)
	default boolean showTtk()
	{
		return true;
	}

	@ConfigItem(
		keyName = "showTooltipWeaponInfo",
		name = "Show Weapon Info in Tooltip",
		description = "Show detected weapon name and combat style inside the hover tooltip",
		section = tooltipSection,
		position = 7
	)
	default boolean showTooltipWeaponInfo()
	{
		return false;
	}

	@ConfigItem(
		keyName = "showTooltipDebug",
		name = "Show Active Bonuses in Tooltip",
		description = "Show active bonuses and modifiers directly inside the hover tooltip",
		section = tooltipSection,
		position = 8
	)
	default boolean showTooltipDebug()
	{
		return false;
	}
}
