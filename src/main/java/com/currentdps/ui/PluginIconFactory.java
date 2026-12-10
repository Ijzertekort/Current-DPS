package com.currentdps.ui;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;

public final class PluginIconFactory
{
	private PluginIconFactory()
	{
	}

	public static BufferedImage createSidebarIcon()
	{
		BufferedImage image = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = image.createGraphics();
		g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

		// Target reticle in OSRS orange
		g.setColor(new Color(255, 152, 31));
		g.setStroke(new BasicStroke(1.5f));
		g.drawOval(2, 2, 11, 11);

		// Crosshair ticks
		g.drawLine(8, 0, 8, 4);
		g.drawLine(8, 11, 8, 15);
		g.drawLine(0, 8, 4, 8);
		g.drawLine(11, 8, 15, 8);

		// Center hit dot
		g.setColor(new Color(220, 50, 47));
		g.fillOval(6, 6, 4, 4);

		g.dispose();
		return image;
	}

	public static BufferedImage createSettingsGearIcon(Color color)
	{
		BufferedImage image = new BufferedImage(14, 14, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = image.createGraphics();
		g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		g.setColor(color);

		double cx = 7.0;
		double cy = 7.0;
		g.setStroke(new BasicStroke(2.1f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
		for (int i = 0; i < 8; i++)
		{
			double angle = i * (Math.PI / 4.0);
			int x1 = (int) Math.round(cx + Math.cos(angle) * 4.2);
			int y1 = (int) Math.round(cy + Math.sin(angle) * 4.2);
			int x2 = (int) Math.round(cx + Math.cos(angle) * 5.8);
			int y2 = (int) Math.round(cy + Math.sin(angle) * 5.8);
			g.drawLine(x1, y1, x2, y2);
		}

		g.setStroke(new BasicStroke(2.0f));
		g.drawOval(3, 3, 8, 8);

		g.dispose();
		return image;
	}
}
