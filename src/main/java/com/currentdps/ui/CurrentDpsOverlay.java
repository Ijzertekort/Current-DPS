package com.currentdps.ui;

import com.currentdps.CurrentDpsConfig;
import com.currentdps.CurrentDpsPlugin;
import com.currentdps.model.DpsResult;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.text.DecimalFormat;
import javax.inject.Inject;
import net.runelite.api.Client;
import net.runelite.api.MenuEntry;
import net.runelite.api.NPC;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayPosition;
import net.runelite.client.ui.overlay.tooltip.Tooltip;
import net.runelite.client.ui.overlay.tooltip.TooltipManager;

public class CurrentDpsOverlay extends Overlay
{
	private static final DecimalFormat DPS_FORMAT = new DecimalFormat("0.00");
	private static final DecimalFormat ACC_FORMAT = new DecimalFormat("0.0");
	private static final DecimalFormat TTK_FORMAT = new DecimalFormat("0.0s");

	private final Client client;
	private final CurrentDpsPlugin plugin;
	private final CurrentDpsConfig config;
	private final TooltipManager tooltipManager;

	@Inject
	public CurrentDpsOverlay(
		Client client,
		CurrentDpsPlugin plugin,
		CurrentDpsConfig config,
		TooltipManager tooltipManager)
	{
		super(plugin);
		this.client = client;
		this.plugin = plugin;
		this.config = config;
		this.tooltipManager = tooltipManager;
		setPosition(OverlayPosition.DYNAMIC);
	}

	@Override
	public Dimension render(Graphics2D graphics)
	{
		if (!config.showTooltip() || client.isMenuOpen())
		{
			return null;
		}

		if (config.requireHotkey() && !plugin.isTooltipHotkeyActive())
		{
			return null;
		}

		NPC hoveredNpc = findHoveredAttackableNpc();
		if (hoveredNpc == null)
		{
			return null;
		}

		DpsResult result = plugin.calculateLiveDpsForHoveredNpc(hoveredNpc);
		if (result == null)
		{
			return null;
		}

		String tooltipText = buildTooltipText(result);
		if (tooltipText == null || tooltipText.isEmpty())
		{
			return null;
		}

		tooltipManager.add(new Tooltip(tooltipText));
		return null;
	}

	private NPC findHoveredAttackableNpc()
	{
		MenuEntry[] menuEntries = client.getMenu().getMenuEntries();
		if (menuEntries == null || menuEntries.length == 0)
		{
			return null;
		}

		for (int i = menuEntries.length - 1; i >= 0; i--)
		{
			NPC npc = menuEntries[i].getNpc();
			if (npc != null && plugin.isAttackableNpc(npc))
			{
				return npc;
			}
		}

		return null;
	}

	private String buildTooltipText(DpsResult result)
	{
		if (result.isPlaceholder())
		{
			return "<col=ff6666>Current DPS:</col> Unknown stats for " + result.getTargetName();
		}

		if (result.isImmune())
		{
			return "<col=ff5555>DPS: 0.00 (IMMUNE)</col>";
		}

		StringBuilder sb = new StringBuilder();

		if (config.showDps())
		{
			appendMetric(sb, "DPS:", DPS_FORMAT.format(result.getDps()));
		}

		if (config.showMaxHit())
		{
			String maxStr = result.getMinHit() > 0
				? (result.getMinHit() + "-" + result.getMaxHit())
				: String.valueOf(result.getMaxHit());
			appendMetric(sb, "Max:", maxStr);
		}

		if (config.showAccuracy())
		{
			appendMetric(sb, "Acc:", ACC_FORMAT.format(result.getAccuracy() * 100.0) + "%");
		}

		if (config.showTtk() && result.getExpectedTtkSeconds() > 0.0)
		{
			appendMetric(sb, "TTK:", formatTtk(result.getExpectedTtkSeconds()));
		}

		if (config.showTooltipWeaponInfo() && result.getPlayerState() != null)
		{
			com.currentdps.model.PlayerState ps = result.getPlayerState();
			String styleStr = ps.getCombatStyle() != null ? ps.getCombatStyle().getFormattedSummary() : "?";
			if (sb.length() > 0)
			{
				sb.append("</br>");
			}
			sb.append("<col=cccccc>").append(ps.getWeaponDisplayName()).append(" • ").append(styleStr).append("</col>");
		}

		if (config.showTooltipDebug() && result.getActiveBonuses() != null && !result.getActiveBonuses().isEmpty())
		{
			for (DpsResult.ActiveBonus b : result.getActiveBonuses())
			{
				if (sb.length() > 0)
				{
					sb.append("</br>");
				}
				String label = formatTooltipBonusLabel(b);
				boolean isDrain = b.getSource() != null && b.getSource().endsWith(" Drain");
				if (isDrain)
				{
					sb.append("<col=ff7777>- ").append(label).append("</col>");
				}
				else
				{
					sb.append("<col=77dd77>+ ").append(label).append("</col>");
				}
			}
		}

		return sb.length() > 0 ? sb.toString() : null;
	}

	private static void appendMetric(StringBuilder sb, String label, String value)
	{
		if (sb.length() > 0)
		{
			sb.append(" <col=aaaaaa>|</col> ");
		}
		sb.append("<col=ff981f>").append(label).append("</col> ").append(value);
	}

	private static String formatTooltipBonusLabel(DpsResult.ActiveBonus bonus)
	{
		String source = bonus.getSource() != null ? bonus.getSource() : "";
		String effect = bonus.getEffect();
		if ((source.endsWith(" Boost") || source.endsWith(" Drain") || source.endsWith(" Drained"))
			&& effect != null && !effect.isEmpty())
		{
			int spaceIdx = effect.indexOf(' ');
			String relative = spaceIdx > 0 ? effect.substring(0, spaceIdx) : effect;
			return source + " (" + relative + ")";
		}
		return source;
	}

	private static String formatTtk(double seconds)
	{
		if (seconds < 60.0)
		{
			return TTK_FORMAT.format(seconds);
		}
		int mins = (int) (seconds / 60.0);
		int secs = (int) Math.round(seconds - mins * 60);
		return mins + "m" + secs + "s";
	}
}
