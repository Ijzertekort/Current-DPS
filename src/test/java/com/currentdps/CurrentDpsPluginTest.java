package com.currentdps;

import net.runelite.client.RuneLite;
import net.runelite.client.externalplugins.ExternalPluginManager;

public class CurrentDpsPluginTest
{
	public static void main(String[] args) throws Exception
	{
		ExternalPluginManager.loadBuiltin(CurrentDpsPlugin.class);
		RuneLite.main(args);
	}
}
